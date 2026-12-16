# OpsFlow Backend

OpsFlow'un API'si ve operasyon iş akışı katmanı: servis envanteri, sağlık kontrolleri,
alarmlar, incident yönetimi, post-mortem, SLO ve yedekleme takibi.

> Bu bir öğrenme/portföy projesidir. Metrikler ve SLO hedefleri laboratuvar ortamına aittir;
> gerçek üretim verisi veya SLA taahhüdü değildir.

- Java 21, Spring Boot 4, Spring Security (JWT), Spring Data JPA, Flyway, PostgreSQL 17
- Micrometer + Prometheus, yapılandırılmış (ECS JSON) loglar
- Docker Compose ile Prometheus, Alertmanager, Grafana, Loki, Alloy, node-exporter

## İçindekiler

1. [Hızlı başlangıç](#hızlı-başlangıç)
2. [Mimari](#mimari)
3. [Roller ve yetkiler](#roller-ve-yetkiler)
4. [API](#api)
5. [Alarmlar](#alarmlar)
6. [SLO hesabı](#slo-hesabı)
7. [Yedekleme ve geri yükleme](#yedekleme-ve-geri-yükleme)
8. [Runbook'lar](#runbooklar)
9. [Geliştirme](#geliştirme)
10. [Bilinen kısıtlar](#bilinen-kısıtlar)

## Hızlı başlangıç

```bash
cp .env.example .env        # değerleri doldurun (DB_PASSWORD, JWT_SECRET, INTEGRATION_TOKEN ...)
docker compose up -d --build
```

| Arayüz | Adres | Not |
|---|---|---|
| OpsFlow arayüzü | http://localhost:4000 | React paneli (nginx) |
| OpsFlow API | http://localhost:8080 | `POST /api/auth/login` ile token alın |
| Grafana | http://localhost:3000 | `admin` / `GRAFANA_ADMIN_PASSWORD`; "OpsFlow - Genel Bakış" panosu |
| Prometheus | http://localhost:9090 | Alerts sekmesinde kurallar |
| Alertmanager | http://localhost:9093 | |
| Actuator | http://localhost:8081/actuator/health | Yalnızca localhost |
| pgAdmin | http://localhost:5050 | Yalnızca yerel geliştirme |

İlk giriş: `.env` içindeki `ADMIN_EMAIL` / `ADMIN_PASSWORD` (sistemde hiç kullanıcı yoksa oluşturulur).

```bash
TOKEN=$(curl -s localhost:8080/api/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"admin@opsflow.dev","password":"..."}' | jq -r .accessToken)

# Örnek servis: Prometheus'un kendisini izle
curl -s localhost:8080/api/services -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"name":"prometheus","environment":"DEVELOPMENT","healthUrl":"http://prometheus:9090/-/healthy","ownerTeam":"Platform"}'
```

## Mimari

```
                 ┌──────────────┐  JWT   ┌───────────────────────────────┐
  React panel ──▶│  :8080 API   │◀──────▶│ OpsFlow backend (Spring Boot) │──▶ PostgreSQL
                 └──────────────┘        │  - sağlık kontrolleri (30 sn) │     (envanter, alarm,
                                         │  - alarm / incident / SLO     │      incident, SLO,
  Alertmanager ──Token──▶ /api/integrations  - yedek kayıtları           │      yedek, audit)
  backup betiği ─Token──▶                └──────────────┬────────────────┘
                                                        │ :8081 /actuator/prometheus
        node-exporter ──┐                               ▼
                        └────────────────────────▶ Prometheus ──alert──▶ Alertmanager
                                                        │
  container logları ──▶ Alloy ──▶ Loki ─────────┐       │
                                                ▼       ▼
                                                 Grafana
```

Sorumluluklar ayrıdır: **Prometheus** metrik, **Loki** log, **Grafana** görselleştirme,
**OpsFlow** ise operasyon iş akışı ve kayıt katmanıdır (kim, ne zaman, ne yaptı).
Zaman serisi verisi OpsFlow veritabanına kopyalanmaz; yalnızca sağlık kontrolü sonuçları
SLO hesabı için 30 gün saklanır.

Kod düzeni (`src/main/java/com/opsflow/backend`):

| Paket | İçerik |
|---|---|
| `controller` | REST uç noktaları |
| `service` | İş kuralları; `service.health` sağlık kontrolleri, `service.alert` alarmlar |
| `entity`, `repository` | JPA varlıkları ve sorgular |
| `dto` | İstek/yanıt modelleri ve doğrulama |
| `config`, `security` | Güvenlik, metrikler, zamanlayıcılar, entegrasyon token'ı |

Veritabanı şeması yalnızca Flyway migration'larıyla değişir (`src/main/resources/db/migration`);
Hibernate şemayı doğrular (`ddl-auto=validate`).

## Roller ve yetkiler

Yetki kontrolü backend'de yapılır (NFR-02); arayüzde gizlenen bir işlem API'de de reddedilir.

| İşlem | ADMIN | OPERATOR | VIEWER |
|---|:-:|:-:|:-:|
| Tüm GET istekleri (dashboard, servis, alarm, incident, SLO, yedek) | ✓ | ✓ | ✓ |
| Alarm onaylama/çözme, alarmdan incident açma | ✓ | ✓ | |
| Incident açma/güncelleme, not, post-mortem | ✓ | ✓ | |
| Manuel sağlık kontrolü, yedek kaydı | ✓ | ✓ | |
| Incident silme | ✓ | | |
| Servis ekleme/düzenleme, SLO tanımları | ✓ | | |
| Kullanıcı yönetimi, audit kayıtları | ✓ | | |

## API

Tüm istekler `Authorization: Bearer <JWT>` ister (giriş ve entegrasyonlar hariç).
Listeler sayfalıdır: `?page=0&size=20` → `{content, page, size, totalElements, totalPages}`.
Hatalar: `{"status": 409, "message": "..."}`; doğrulama hatalarında ayrıca `errors` alanı.
Zamanlar **UTC**'dir ve saat dilimi eki olmadan gönderilir (`2026-12-10T09:30:00`); istemci yerel saate çevirir.
İsteklerde gönderilen zamanlar da UTC olmalıdır.

| Method | Uç nokta | Açıklama |
|---|---|---|
| POST | `/api/auth/login` | Giriş, JWT döner |
| GET | `/api/auth/me` | Oturumdaki kullanıcı |
| GET | `/api/dashboard/summary` | Overview: servis durumları, aktif alarmlar, açık incident'lar, SLO ve yedek özeti |
| GET/POST | `/api/services` | Envanter (`?environment=&status=&enabled=&q=`) |
| GET/PATCH | `/api/services/{id}` | Detay / güncelleme (`enabled:false` → pasife alma) |
| GET | `/api/services/{id}/health` | Son durum, 24 saatlik kullanılabilirlik, son kontroller |
| POST | `/api/services/{id}/health-check` | Hemen kontrol et |
| GET | `/api/alerts` | `?status=&severity=&source=&serviceId=&active=true&q=` |
| GET/PATCH | `/api/alerts/{id}` | `{"status":"ACKNOWLEDGED"}` veya `{"status":"RESOLVED"}` |
| POST | `/api/alerts/{id}/incident` | Alarmdan incident aç (gövde isteğe bağlı: `title, priority, assigneeId`) |
| GET/POST | `/api/incidents` | `?status=&priority=&assigneeId=&q=` |
| GET/PATCH/DELETE | `/api/incidents/{id}` | PATCH'te isteğe bağlı `note` zaman çizelgesine eklenir (çözüm notu) |
| GET/POST | `/api/incidents/{id}/updates` | Zaman çizelgesi / not ekleme |
| GET/PUT | `/api/incidents/{id}/postmortem` | RCA (yalnızca çözülmüş incident; POST da kabul edilir) |
| GET/POST | `/api/slo` | SLO'lar ve güncel ölçüm (`?serviceId=`) |
| GET/PATCH/DELETE | `/api/slo/{id}` | |
| GET/POST | `/api/backups` | Yedek çalışmaları (`?target=&status=`) |
| GET | `/api/backups/summary` | Hedef başına son çalışma, son başarılı yedek, son geri yükleme testi |
| PATCH | `/api/backups/{id}` | Sonuçlandırma veya `{"restoreSucceeded":true,"restoreNotes":"..."}` |
| GET/POST/PATCH | `/api/users`, `/api/users/{id}` | Kullanıcı yönetimi |
| GET | `/api/audit-events` | `?actorId=&action=&entityType=&entityId=&from=&to=` |

**Entegrasyon uç noktaları** (`Authorization: Token <INTEGRATION_TOKEN>`; token tanımlı değilse kapalı):

| Method | Uç nokta | Kullanan |
|---|---|---|
| POST | `/api/integrations/alertmanager` | Alertmanager `webhook_config` |
| POST | `/api/integrations/backups` | `scripts/backup-postgres.sh` |
| POST | `/api/integrations/backups/{id}/restore-test` | `scripts/restore-test.sh` |

Örnek istekler: [`incidents.http`](incidents.http).

### İş kuralları

- Servis durumları: `HEALTHY` (2xx, hızlı), `DEGRADED` (2xx ama 1 sn'den yavaş), `DOWN`, `UNKNOWN` (kontrol edilmedi / pasif).
- Alarm seviyeleri `INFO`, `WARNING`, `CRITICAL`; durumları `OPEN → ACKNOWLEDGED → RESOLVED` (`OPEN → RESOLVED` de olur; çözülen alarm yeniden açılmaz).
- Incident durumları `OPEN, ACKNOWLEDGED, IN_PROGRESS, RESOLVED, CLOSED`; `resolvedAt` otomatik yönetilir.
- Alarm bir **sinyaldir**, incident **müdahale kaydıdır**: her alarm incident olmaz; gerekiyorsa alarmdan incident açılır ve ikisi birbirine bağlanır.
- Kritik işlemler audit kaydına yazılır (FR-13).

## Alarmlar

İki kaynaktan gelir, aynı listede görünür:

1. **Sağlık kontrolleri** (`source=HEALTH_CHECK`), OpsFlow'un kendi kuralları:
   - `failure-threshold` (varsayılan 2) kadar ardışık DOWN → `CRITICAL`. Tek bir başarısız kontrol alarm üretmez.
   - DEGRADED → `WARNING`.
   - Servis düzelince ilgili alarm otomatik çözülür; servis pasife alınınca alarmları kapanır.
2. **Prometheus** (`source=PROMETHEUS`), [`observability/prometheus/alerts.yml`](observability/prometheus/alerts.yml):
   backend erişilemez, 5xx oranı > %5, p95 > 2 sn, heap > %90, host CPU/bellek/disk, 26 saattir yedek yok.
   Alertmanager `firing` ve `resolved` bildirimlerini OpsFlow'a iletir. `labels.service`, envanterdeki bir servis adıyla eşleşirse alarm o servise bağlanır.

Aynı sorun için (aynı *fingerprint*) aynı anda tek aktif alarm bulunur; tekrar gelen sinyaller yeni kayıt açmaz.

## SLO hesabı

SLI, OpsFlow'un sağlık kontrollerinden ölçülür (gerçek kullanıcı trafiğinden değil):

| SLI | İyi kontrol |
|---|---|
| `AVAILABILITY` | Servis yanıt verdi (HEALTHY veya DEGRADED) |
| `LATENCY` | Yanıt verdi **ve** süre ≤ `latencyThresholdMs` |

```
SLI          = iyi kontrol / toplam kontrol           (son windowDays gün)
hata bütçesi = %(100 - hedef) kötü kontrole izin
kalan bütçe  = 1 - (gerçek kötü oran / izin verilen kötü oran)
```

Durum: `NO_DATA` (kontrol yok), `MET`, `AT_RISK` (bütçenin %25'inden azı kaldı), `BREACHED` (SLI < hedef).
Pencere, kontrol geçmişinin saklanma süresini (`HEALTH_CHECK_RETENTION`, varsayılan 30 gün) aşamaz.

## Yedekleme ve geri yükleme

- `backup` container'ı her `BACKUP_INTERVAL_SECONDS` saniyede (varsayılan 24 saat) `pg_dump` alır,
  `backup-data` volume'üne yazar, `BACKUP_KEEP_DAYS` günden eskileri siler ve sonucu OpsFlow'a bildirir.
- **Hedefler (laboratuvar):** RPO 24 saat (en fazla bir günlük veri kaybı), RTO 30 dakika.
- Son başarılı yedek Prometheus'ta `opsflow_backup_last_success_timestamp_seconds{target}` olarak yayınlanır;
  26 saati geçerse `BackupTooOld` alarmı oluşur.

```bash
docker compose exec backup /scripts/backup-postgres.sh --once   # hemen yedek al
docker compose exec backup /scripts/restore-test.sh             # geri yükleme tatbikatı
```

`restore-test.sh` en son yedeği **geçici** bir veritabanına (`opsflow_restore_test`) geri yükler,
tablo/migration/kayıt sayılarını doğrular, süreyi ölçer, veritabanını siler ve sonucu yedek kaydına yazar.
Gerçek veritabanına dokunmaz. Tatbikatı en az ayda bir çalıştırın; sonuç `GET /api/backups/summary` → `lastRestoreTest`.

## Runbook'lar

### Servis DOWN alarmı (`<servis> servisi erişilemiyor`)

1. Alarmı **onaylayın** (`ACKNOWLEDGED`): ekip ilgilendiğini görsün.
2. `GET /api/services/{id}/health`: hata mesajı (`HTTP 503`, zaman aşımı, bağlantı reddi) ve ne zamandan beri sürdüğü.
3. Grafana → "Servis durumu" ve "Backend logları" panellerinde aynı zaman aralığına bakın.
   Loki: `{service="backend", level="ERROR"}` veya `{container="<servis>"}`.
4. Kullanıcı etkisi varsa alarmdan **incident açın** (`POST /api/alerts/{id}/incident`), sorumlu atayın.
   Müdahale adımlarını not olarak ekleyin (`POST /api/incidents/{id}/updates`).
5. Servis düzelince alarm kendiliğinden çözülür. Incident'ı `RESOLVED` yapın ve çözüm notunu yazın;
   ardından post-mortem'i doldurun.

### `OpsFlowBackendDown`

1. `docker compose ps backend` ve `docker compose logs --tail=200 backend`.
2. Veritabanı: `docker compose ps postgres` (healthy mi?). Flyway hatası varsa loglarda `FlywayException` görünür.
3. `curl -s localhost:8081/actuator/health`: `{"status":"UP"}` beklenir.
4. Backend kapalıyken OpsFlow alarm kaydedemez; durum Prometheus/Alertmanager arayüzünden izlenir.

### `BackupTooOld`

1. `docker compose logs --tail=100 backup`: `pg_dump başarısız` veya `OpsFlow'a bildirilemedi` satırları.
2. Elle deneyin: `docker compose exec backup /scripts/backup-postgres.sh --once`.
3. Disk: Grafana → "Disk kullanımı" (`HostLowDisk` alarmı da var mı?).

### Veritabanını yedekten geri yükleme (felaket kurtarma)

```bash
docker compose stop backend                                     # yazmaları durdur
docker compose exec backup sh -c 'ls -lt /backups/*.dump | head' # yedeği seç
docker compose exec backup sh -c \
  'dropdb --if-exists "$PGDATABASE" && createdb "$PGDATABASE" && pg_restore --no-owner -d "$PGDATABASE" /backups/<dosya>.dump'
docker compose start backend
```

Son yedekten sonraki değişiklikler kaybolur (RPO). Süreyi incident zaman çizelgesine not edin.

## Geliştirme

```bash
./mvnw test                     # 79 birim/entegrasyon testi (H2, Flyway migration'ları dahil)
./mvnw spring-boot:run          # yerel çalıştırma (PostgreSQL gerekli: docker compose up -d postgres)
```

- Windows'ta Maven `PKIX path building failed` hatası verirse (antivirüs/proxy TLS denetimi):
  `MAVEN_OPTS=-Djavax.net.ssl.trustStoreType=Windows-ROOT`.
- CI: [`.github/workflows/backend.yml`](../.github/workflows/backend.yml): test, yapılandırma doğrulama
  (promtool, amtool, loki, shellcheck) ve Docker image (main'de GHCR'a yayınlanır).

Önemli ortam değişkenleri:

| Değişken | Varsayılan | Açıklama |
|---|---|---|
| `JWT_SECRET` | (zorunlu) | En az 32 karakter |
| `INTEGRATION_TOKEN` | boş = entegrasyonlar kapalı | En az 16 karakter |
| `HEALTH_CHECK_INTERVAL` | `30s` | Sağlık kontrolü aralığı |
| `HEALTH_CHECK_RETENTION` | `30d` | Kontrol geçmişi (en uzun SLO penceresi) |
| `JWT_TTL` | `PT1H` | Token ömrü |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | Frontend adresleri |
| `DATABASE_URL` | boş | Tek satırlık bağlantı adresi (`postgresql://kullanici:sifre@host/db?sslmode=require`, ör. Neon). `DB_URL` tanımlı değilse kullanılır |
| `DEMO_MODE` | `false` | Canlı demo: ilk açılışta örnek veri ve `POST /api/auth/demo` ile şifresiz OPERATOR girişi |
| `PORT` | `8080` | API portu (Render gibi platformlar kendisi verir) |
| `DB_POOL_SIZE` | `10` | Veritabanı bağlantı havuzu (ücretsiz sunucuda 3 yeterli) |

Herkese açık `GET /api/health` uç noktası `{"status":"UP","demo":false}` döner; hosting platformunun
sağlık kontrolü ve arayüzün "sunucu uyanıyor" göstergesi bunu kullanır. Canlıya alma: [docs/DEPLOYMENT.md](../docs/DEPLOYMENT.md).

## Bilinen kısıtlar

- **Çıkış (logout)** sunucu tarafında değildir: JWT durumsuzdur, istemci token'ı siler; token süresi dolana kadar geçerlidir (varsayılan 1 saat).
- SLI, sentetik sağlık kontrollerinden ölçülür; gerçek kullanıcı isteklerinin başarı oranını yansıtmaz.
- node-exporter, Docker Desktop'ta Windows/macOS makinesini değil Docker'ın Linux sanal makinesini ölçer.
- Tek backend örneği varsayılır: birden fazla örnek çalışırsa her biri sağlık kontrollerini ayrı yapar (dağıtık kilit yok).
- Yedekler aynı makinedeki bir Docker volume'ündedir; gerçek DR için uzak/ayrı bir depolamaya kopyalanmalıdır.
- Kubernetes, AWS, Terraform/Ansible ileri aşama kapsamındadır (gereksinim belgesi §4.2).
