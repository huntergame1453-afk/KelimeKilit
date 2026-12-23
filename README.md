# KelimeKilit (v3.0)

Android telefonunuzun kilit ekranına her ekran açıp kapattığınızda yeni bir İngilizce kelime ve Türkçe karşılığını şık bir duvar kağıdı kartı olarak yerleştiren, tamamen çevrimdışı çalışan açık kaynaklı Android uygulaması.

## Özellikler
- **1.050 Kelimelik 5 Kategorili Veritabanı** (`app/src/main/assets/words.json`):
  - A1–A2 Temel & Günlük (250)
  - B1–B2 Orta Seviye (250)
  - C1–C2 İleri / YDS–YÖKDİL (250)
  - Phrasal Verbs / Deyimsel Fiiller (150)
  - İş & Teknoloji (150)
  - + Kendi özel kelimelerinizi ekleme ve silme
- **Otomatik Kilit Ekranı Güncelleme:** `WordLockService` (`ACTION_SCREEN_OFF`) ile ekran kapandığında bir sonraki kelimeyi duvar kağıdına işler; 7 farklı değişim sıklığı (anında, 1/3/5/15 dk bekleme veya her 2./3. açışta) sunar.
- **4 Sekmeli Modern Arayüz:** Ana Sayfa (canlı önizleme, günlük seri ve 3 günlük görev), Kelime Tarayıcı (anında arama + favoriler), 5 Soruluk Mini Test ve Ayarlar (kategori ilerleme çubukları).
- **Çevrimdışı Sesli Telaffuz (TTS):** Uygulama, kelime listesi, mini test ve kilit ekranı bildiriminden tek dokunuşla İngilizce okunuş.
- **Etkileşimli Ana Ekran Widget'ı:** Kilit ekranıyla senkronize, boyutlandırılabilir 4×2 kelime kartı (`Sonraki` ve `Öğrendim` butonlarıyla).

## PC'de Android Studio ile Açma
1. Bu depoyu bilgisayarınıza klonlayın:
   ```bash
   git clone https://github.com/huntergame1453-afk/KelimeKilit.git
   ```
2. **Android Studio**'yu açın → **Open** seçeneğiyle `KelimeKilit` klasörünü seçin.
3. Gradle senkronizasyonu tamamlandıktan sonra üstten telefonunuzu veya emülatörü seçip **Run (▶)** butonuna basın.
   > Proje harici kütüphane gerektirmez (saf Android SDK + Java 11), bu yüzden çok hızlı derlenir.

## Komut Satırından Hızlı APK Derleme (Linux / macOS)
Android SDK Build-Tools 35 ve Platform 35 kuruluysa doğrudan betikle de imzalı APK üretebilirsiniz:
```bash
./build_apk.sh
```
