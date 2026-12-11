# Ürün Sayım AI

**Yapımcı:** Mehmet Cengiz Akdağ  
**Sürüm:** 1.0.0

Türkçe, koyu lacivert-altın temalı Android uygulaması ve görüntü analiz servisi.

## Özellikler
- Galeriden fotoğraf seçme ve kamera ile çekim
- Fotoğrafı analiz API'sine gönderme
- YOLO-World nesne algılama, SAHI dilimleme ve EasyOCR metin okuma
- Algılama boşsa isteğe bağlı Gemini 2.5 Flash yedek analizi
- Sonuçlarda toplam adet, sınıf bazında adet ve OCR metinleri
- GitHub Actions ile Android debug APK derleme

## Sınırlamalar
Model ağırlıkları depoda değildir; backend ilk çalışmada indirir. YOLO genel ambalaj türlerini algılar; tek başına marka/SKU doğruluğu sağlamaz. Barkod okuma, video sayımı, stok veritabanı ve katalog eşleştirmesi bu sürümde tamamlanmış değildir. Gemini için `GEMINI_API_KEY` gerekir. Model, OCR, Gemini ve APK canlı testleri henüz yapılmamıştır.

## Backend
`backend/` dizininde FastAPI servisi bulunur. `pip install -r requirements.txt` sonrası `uvicorn main:app --host 0.0.0.0 --port 8000` ile çalıştırılır. Gemini yedeği için `GEMINI_API_KEY` ortam değişkeni verilir.

## Android derleme
Android Studio ile projeyi açın; JDK 17 ve Android SDK 35 gerekir. GitHub Actions > Android APK iş akışını çalıştırarak `app-debug.apk` artifact'ini alın. Başarılı derleme, gerçek model/API testinin yerine geçmez.
