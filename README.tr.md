# OpsFlow

**Küçük yazılım ekipleri için operasyon ve güvenilirlik platformu.** Servis sağlık izleme, alarm,
incident yönetimi, post-mortem, SLO / hata bütçesi ve yedek doğrulamayı tek bir web panelinde toplar.
Altında tam bir Prometheus + Grafana + Loki gözlemlenebilirlik yığını çalışır.

> **▶ Canlı demo: [opsflow-muberranur.vercel.app](https://opsflow-muberranur.vercel.app)**. Giriş ekranında **"Demo hesabıyla gir"**
> düğmesine tıklamanız yeterli, kayıt gerekmez. Demo ücretsiz bir sunucuda çalışıyor; bir süre kullanılmazsa
> uyku moduna geçer, bu yüzden ilk açılış yaklaşık bir dakika sürebilir.

🇬🇧 [English README](README.md)

## Neler yapılabilir?

- **Servis envanteri ve sağlık kontrolleri:** servisler 30 saniyede bir kontrol edilir; `HEALTHY`, `DEGRADED` (yavaş) veya `DOWN` olarak işaretlenir.
- **Alarmlar:** iki kaynaktan gelir: OpsFlow'un kendi sağlık kuralları ve Prometheus/Alertmanager (webhook). Aynı sorun tek alarmda birleşir, servis düzelince alarm kendiliğinden çözülür.
- **Incident yönetimi:** alarmdan veya elle incident açılır, sorumlu atanır, durum adımları ve notlar değiştirilemez bir zaman çizelgesine yazılır.
- **Post-mortem:** çözülen incident için etki, kök neden, çözüm, çıkarılan dersler ve takip aksiyonları kaydedilir.
- **SLO ve hata bütçesi:** servis başına erişilebilirlik ve gecikme hedefleri, kalan bütçe ve `MET` / `AT_RISK` / `BREACHED` durumu izlenir.
- **Yedekleme:** periyodik `pg_dump` alınır; otomatik geri yükleme tatbikatı yapılır, 26 saat başarılı yedek olmazsa alarm üretilir.
- **Metrik ve loglar:** Grafana panelleri arayüze gömülüdür.
- **Yetki ve denetim:** JWT ile giriş yapılır; `ADMIN` / `OPERATOR` / `VIEWER` rolleri backend'de denetlenir ve kritik işlemler audit kaydına yazılır.

## Teknolojiler

Java 21, Spring Boot 4, Spring Security (JWT), JPA, Flyway, PostgreSQL 17, React 19, Vite, MUI,
TanStack Query, Prometheus, Alertmanager, Grafana, Loki, Alloy, Docker Compose, GitHub Actions.
Backend'de 79, frontend'de 22 otomatik test bulunur.

## Yerelde çalıştırma

```bash
git clone https://github.com/muberranur/opsflow.git
cd opsflow/backend
cp .env.example .env          # şifreleri ve anahtarları doldurun
docker compose up -d --build  # panel: http://localhost:4000
```

## Dokümantasyon

- [Backend: API, alarm kuralları, SLO hesabı, yedekleme, runbook'lar](backend/README.md)
- [Frontend](frontend/README.md)
- [Ücretsiz canlıya alma rehberi](docs/DEPLOYMENT.md)

**Geliştirenler:** Müberra Açık (backend, gözlemlenebilirlik, DevOps) ve Südem Şanlı (frontend).
