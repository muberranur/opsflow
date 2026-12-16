# Ücretsiz canlıya alma (Render + Vercel + Neon)

OpsFlow'un canlı demosu üç ücretsiz servisle çalışır. Hiçbirinde kredi kartı gerekmez; hepsine GitHub hesabıyla girilir.

| Parça | Nerede | Neden |
|---|---|---|
| Veritabanı (PostgreSQL) | [Neon](https://neon.tech) | Ücretsiz plan süresizdir. Render'ın ücretsiz veritabanı 30 gün sonra silinir. |
| Backend (Spring Boot API) | [Render](https://render.com) | Docker image'ını doğrudan çalıştırır. Ayarlar repodaki [`render.yaml`](../render.yaml) dosyasında. |
| Frontend (React) | [Vercel](https://vercel.com) | Statik siteyi CDN'den anında sunar. Ayarlar [`frontend/vercel.json`](../frontend/vercel.json) dosyasında. |

```
Tarayıcı ──▶ Vercel (React)  ──HTTPS + JWT──▶  Render (Spring Boot)  ──▶  Neon (PostgreSQL)
```

Canlı demoda Prometheus, Grafana ve Loki yoktur, çünkü ücretsiz sunucuya sığmazlar. Metrikler ve Loglar ekranları bunu açıklayan bir mesaj gösterir. Tam kurulum yerelde `docker compose` ile açılır.

`DEMO_MODE=true` olduğu için backend ilk açılışta örnek veri yükler: servisler, alarmlar, incident'lar, post-mortem'ler, SLO'lar ve yedekler. Giriş ekranında **"Demo hesabıyla gir"** düğmesi çıkar.

---

## 1. Veritabanı: Neon

1. https://neon.tech → **Sign up** → **Continue with GitHub**.
2. Yeni proje: ad `opsflow`, Postgres sürümü **17**, bölge **AWS Europe Central 1 (Frankfurt)**. Render'la aynı bölgede olması gecikmeyi azaltır.
3. Proje panelinde **Connect** düğmesine basın. Açılan pencerede:
   - **Connection pooling** seçeneğini **kapatın**. Flyway migration'ları doğrudan bağlantı ister.
   - Bağlantı dizesi şuna benzer: `postgresql://neondb_owner:ABC123@ep-cool-name-123456.eu-central-1.aws.neon.tech/neondb?sslmode=require`
4. Bu dizeden üç değer çıkarın ve bir kenara not edin:

   | Render'daki ad | Değer (örneğe göre) |
   |---|---|
   | `DB_URL` | `jdbc:postgresql://ep-cool-name-123456.eu-central-1.aws.neon.tech/neondb?sslmode=require` |
   | `DB_USERNAME` | `neondb_owner` |
   | `DB_PASSWORD` | `ABC123` |

   `DB_URL` değeri `jdbc:` ile başlar. Kullanıcı adı ve şifre adresin içinde değil, ayrı değişkenlerde durur.

## 2. Backend: Render

1. https://render.com → **Get Started** → **GitHub** ile giriş yapın. Render'ın `opsflow` reposunu görmesine izin verin.
2. Panelde **New +** → **Blueprint** → `muberranur/opsflow` reposunu seçin. Render `render.yaml` dosyasını okur ve `opsflow-api` servisini listeler.
3. Sizden değeri istenen ortam değişkenlerini doldurun:

   | Değişken | Ne yazılacak |
   |---|---|
   | `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | 1. adımda not ettikleriniz |
   | `ADMIN_EMAIL`, `ADMIN_PASSWORD` | Kendi yönetici hesabınız (demo hesabından ayrı). Şifre en az 8 karakter. |
   | `CORS_ALLOWED_ORIGINS` | Şimdilik `https://opsflow.vercel.app` yazın. 4. adımda gerçek adresle değiştireceksiniz. |

   `JWT_SECRET` değerini Render kendisi üretir; diğer ayarlar dosyada hazırdır.
4. **Apply** deyin. İlk derleme 5-10 dakika sürer: Maven bağımlılıkları indirilir ve Docker image'ı oluşturulur. **Logs** sekmesinde `Demo verisi yüklendi` ve `Started BackendApplication` satırlarını görünce hazırdır.
5. Servisin adresini kopyalayın (sayfanın üstünde, ör. `https://opsflow-api.onrender.com`). Tarayıcıda `<adres>/api/health` açın. `{"status":"UP","demo":true}` görmelisiniz.

## 3. Frontend: Vercel

1. https://vercel.com → **Sign Up** → **Continue with GitHub**.
2. **Add New…** → **Project** → `opsflow` reposunu **Import** edin.
3. Ayarlar:
   - **Root Directory:** `frontend` (Edit'e basıp seçin)
   - **Framework Preset:** Vite (otomatik algılanır)
   - **Environment Variables:** `VITE_API_URL` = 2. adımdaki Render adresi (sonunda `/` olmadan)
4. **Deploy**. Bir dakika içinde biter. Adres `https://opsflow-xxxx.vercel.app` gibi olur. İsterseniz **Settings → Domains** bölümünden daha kısa bir `*.vercel.app` adı seçebilirsiniz.

## 4. İkisini bağlama (CORS)

Tarayıcı, backend'in yalnızca izin verdiği adreslerden gelen isteklere yanıt verir.

1. Render → `opsflow-api` → **Environment** → `CORS_ALLOWED_ORIGINS` değerini Vercel adresinizle değiştirin, ör. `https://opsflow-xxxx.vercel.app`. Sonda `/` olmamalı. Birden fazla adres varsa virgülle ayırın.
2. **Save Changes**. Render servisi kendiliğinden yeniden başlatır.
3. Vercel adresini açın → **Demo hesabıyla gir**. Genel Bakış ekranı açılıyorsa her şey hazır. 🎉

Bundan sonra `main` dalına her push'ta Render (yalnızca `backend/` değiştiyse) ve Vercel kendiliğinden yeniden deploy eder.

---

## Ücretsiz planın sınırları

- **Render uyku modu:** 15 dakika istek gelmezse servis uyur. İlk istekte yaklaşık 1 dakikada uyanır. Bu sırada giriş ekranında "Sunucu uyanıyor..." mesajı görünür.
- **Render:** ayda 750 saat ücretsiz çalışma süresi var, tek servis için yeterli. Bellek 512 MB; JVM ayarları `render.yaml` dosyasında buna göre yapıldı.
- **Neon:** 0.5 GB depolama. Kullanılmayınca veritabanı da uyur ve ilk sorguda birkaç saniyede açılır.

## Sorun giderme

| Belirti | Olası neden ve çözüm |
|---|---|
| Giriş ekranında "Sunucuya şu anda ulaşılamıyor" | Render'da **Logs** sekmesine bakın. Deploy bitmemiş veya hata vermiş olabilir. |
| Tarayıcı konsolunda `CORS` hatası, giriş yapılamıyor | `CORS_ALLOWED_ORIGINS` değeri Vercel adresiyle birebir aynı olmalı: `https://` ile başlamalı, sonunda `/` olmamalı. |
| Render loglarında `Connection refused`, `password authentication failed` veya `FlywayException` | `DB_URL` `jdbc:postgresql://` ile başlamalı, sonunda `?sslmode=require` olmalı. Neon'da connection pooling kapalı adres kullanılmalı. Kullanıcı adı ve şifreyi kontrol edin. |
| Render loglarında `OutOfMemoryError` | `JAVA_TOOL_OPTIONS` değişkeninin `render.yaml` dosyasındaki gibi tanımlı olduğunu kontrol edin. |
| Vercel'de sayfa yenileyince 404 | `frontend/vercel.json` dosyasının repoda olduğunu ve Root Directory'nin `frontend` seçildiğini kontrol edin. |

## Demo verisini sıfırlama

Ziyaretçiler demo hesabıyla incident açıp kapatabilir. Veriyi baştan yüklemek için:

1. Neon → **SQL Editor** → şunu çalıştırın:
   ```sql
   DROP SCHEMA public CASCADE;
   CREATE SCHEMA public;
   ```
2. Render → `opsflow-api` → **Manual Deploy** → **Restart service**. Uygulama tabloları yeniden kurar ve örnek veriyi yükler.
