# OpsFlow Frontend

OpsFlow'un operasyon paneli: servis sağlığı, alarmlar, incident'lar, post-mortem,
SLO ve yedekleme takibi. Metrik ve loglar için Grafana panellerini gömer.

- React 19, Vite 8, MUI 9 (açık/koyu tema), React Router 7
- TanStack Query: API önbelleği, 30 saniyede bir canlı yenileme
- Vitest ve Testing Library

## Hızlı başlangıç

Backend'in çalışıyor olması gerekir (`backend/` klasöründe `docker compose up -d`).

```bash
npm install
npm run dev          # http://localhost:5173
```

Geliştirme sunucusu `/api` isteklerini backend'e yönlendirir; CORS ayarı gerekmez.
Varsayılan adresler `.env.example` dosyasında; farklıysa `.env` dosyası oluşturun:

| Değişken | Varsayılan | Açıklama |
|---|---|---|
| `VITE_API_PROXY` | `http://localhost:8080` | Geliştirmede `/api` isteklerinin gideceği backend |
| `VITE_GRAFANA_URL` | `http://localhost:3000` (yalnızca `npm run dev`) | Metrikler ve Loglar ekranlarındaki gömülü paneller; derlenmiş sürümde boşsa bu ekranlar "demoda kapalı" açıklaması gösterir |
| `VITE_API_URL` | boş (aynı adres) | Backend ayrı bir adresteyse, ör. canlı demoda Render adresi ([canlıya alma](../docs/DEPLOYMENT.md)) |

| Komut | Ne yapar |
|---|---|
| `npm run dev` | Geliştirme sunucusu (anında yenileme) |
| `npm test` | Testleri bir kez çalıştırır (`npm run test:watch`: izleme modu) |
| `npm run lint` | ESLint |
| `npm run build` | Üretim derlemesi (`dist/`) |

## Ekranlar

Gereksinim belgesindeki ekranlar (§11):

| Ekran | Yol | İçerik |
|---|---|---|
| Genel Bakış | `/` | Erişilemeyen servis, aktif alarm, açık incident, aşılan SLO; son alarmlar, yedekleme |
| Servisler | `/services` | Envanter, filtreler, servis ekleme (Admin); detayda 24 saatlik erişilebilirlik, yanıt süresi grafiği, "Şimdi kontrol et" |
| Metrikler | `/metrics` | Grafana panelleri: servis durumu, istek oranı, gecikme, JVM, sunucu CPU/bellek/disk/ağ |
| Loglar | `/logs` | Loki: servis, seviye, metin ve zaman filtresi; Grafana Explore bağlantısı |
| Alarmlar | `/alerts` | Aktif/çözülmüş alarmlar, onaylama, çözme, alarmdan incident açma |
| Incident'lar | `/incidents` | Liste, filtreler, yeni incident |
| Incident detayı | `/incidents/:id` | Durum, öncelik, sorumlu; zaman çizelgesi ve notlar; **Post-mortem** sekmesi |
| Güvenilirlik | `/reliability` | SLO'lar ve kalan hata bütçesi; yedekleme ve geri yükleme testleri |
| Yönetim | `/admin` | Kullanıcılar ve roller, audit kayıtları (yalnızca Admin) |

**Roller:** Viewer her şeyi görür ama değiştiremez. Operator alarm ve incident işlemlerini yapar.
Admin ayrıca servis, SLO ve kullanıcı yönetir. Yetkisiz düğmeler arayüzde gizlenir; asıl kontrol
backend'dedir (NFR-02).

## Klasör yapısı

```
src/
  api/          client.js (fetch + JWT + hata modeli), queries.js (TanStack Query tanımları)
  auth/         oturum (AuthContext), korumalı yollar (RequireAuth / RequireAdmin)
  components/   ortak parçalar: StatusChip, StatTile, Meter, GrafanaPanel, filtreler, bildirimler
  layout/       sol menü + üst çubuk
  pages/        her ekran; büyük ekranların alt parçaları kendi klasöründe (services/, incidents/ ...)
  utils/        Türkçe etiketler (labels.js), tarih/sayı biçimleri (format.js)
  test/         test kurulumu ve yardımcıları
```

## Kurallar

- **Zamanlar:** Backend zamanları UTC olarak ve saat dilimi eki olmadan gönderir.
  Her zaman `utils/format.js` kullanın (`formatDateTime`, `formatRelative`, `parseDate`);
  `new Date(apiValue)` yazmayın, yoksa saatler kayar. Formdan gönderilen zamanlar
  `fromLocalInputValue` ile UTC'ye çevrilir.
- **Durum renkleri** yalnızca durum içindir (sağlıklı / uyarı / ciddi / kritik) ve her zaman
  ikon ve yazıyla birlikte gösterilir (`StatusChip`); anlam yalnızca renge bırakılmaz.
- **Enum metinleri** `utils/labels.js` içinden gelir; ekrana `OPEN`, `CRITICAL` gibi ham değer yazılmaz.
- Bir işlemden sonra ilgili sorgular geçersiz kılınır
  (`queryClient.invalidateQueries({ queryKey: ['alerts'] })`); dashboard özeti de yenilenir.
- Bir bölüm yüklenemezse yalnızca o bölüm hata gösterir; sayfanın geri kalanı çalışır (NFR-03).

## Docker

```bash
docker build -t opsflow-frontend .
docker run -p 4000:80 -e BACKEND_URL=http://backend:8080 opsflow-frontend
```

nginx derlenmiş dosyaları sunar ve `/api` isteklerini `BACKEND_URL` adresine yönlendirir.
Grafana adresi derleme anında verilir: `--build-arg VITE_GRAFANA_URL=http://localhost:3000`.

Grafana panellerinin gömülebilmesi için Grafana'da `GF_SECURITY_ALLOW_EMBEDDING=true` ve
anonim Viewer erişimi açık olmalıdır (backend `docker-compose.yml` içinde ayarlı; yalnızca
localhost'a açık laboratuvar ortamı için).
