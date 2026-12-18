# تحميل الفيديو · Video Downloader

تطبيق Android أصلي (Kotlin + Jetpack Compose + Material 3) لتحميل الفيديو والصوت من المواقع التي يدعمها محرك **yt-dlp**.
المطور: **Abdul3ziz95** · الحزمة: `com.abdul3ziz.downloader`

## الحالة الصادقة للمشروع

كُتب الكود بالكامل، لكنه **لم يُبنَ ولم يُختبر على جهاز بعد** (بيئة الكتابة بلا SDK ولا شبكة).
الخطوة الأولى بعد رفعه إلى GitHub هي تشغيل الـ Workflow، وقد تظهر أخطاء ترجمة صغيرة تُصلح بسرعة.
لا يُعدّ المشروع مكتملاً قبل نجاح البناء والتجربة على جهاز حقيقي (انظر قائمة الاختبارات أدناه).

## المميزات
- لصق الرابط أو استقباله من قائمة «مشاركة» (`ACTION_SEND`) دون مراقبة الحافظة.
- استخراج العنوان والصورة والمدة والمنصة والجودات المتاحة فعلياً.
- جودات حتى 4K، صوت فقط (MP3/M4A/OPUS/WAV/FLAC)، فيديو MP4/MKV/WebM، دمج الصوت والفيديو عبر FFmpeg.
- مدير تحميلات: طابور، تزامن قابل للضبط، إيقاف/استئناف (عبر ملفات `.part`)، إلغاء، إعادة محاولة، إشعارات، خدمة أمامية، استعادة الحالة بعد إغلاق التطبيق (Room).
- «ملفاتي»: بحث، ترتيب، تصنيف، تشغيل، مشاركة، إعادة تسمية، حذف. الملفات في `Download/VideoDownloader`.
- عربي/إنجليزي مع RTL، فاتح/داكن/تلقائي، إعدادات محفوظة (DataStore).
- تحديث المحرك (yt-dlp) من داخل التطبيق دون APK جديد.
- بلا حساب، بلا إعلانات، بلا تتبع. الصلاحيات: إنترنت، إشعارات، خدمة أمامية.

## حدود مقصودة
- لا يتجاوز DRM أو تسجيل الدخول أو الحماية. المحتوى الخاص/المحمي يُرفض برسالة واضحة.
- لا يزيل العلامات المائية؛ يحمّل النسخة التي يوفرها المصدر.
- دعم المواقع هو دعم yt-dlp، ويتغير مع الزمن؛ بعض المنصات تحجب التحميل أحياناً. تحديث المحرك يعالج كثيراً من ذلك.
- تحديث المحرك يتم عبر مكتبة youtubedl-android من قناة yt-dlp الرسمية عبر HTTPS؛ المشروع لا يضيف تحقق توقيعات خاصاً به. إن أردت تحققاً صارماً (بصمات SHA-256 مثبتة) فهذا عمل إضافي.
- الحد الأدنى Android 8.0 (API 26). البنى: arm64-v8a وarmeabi-v7a.

## الحصول على APK
1. أنشئ مستودعاً باسم `Video-Downloader` على GitHub وارفع محتوى هذا المجلد:
   ```
   git init && git add . && git commit -m "Initial commit"
   git branch -M main
   git remote add origin https://github.com/Abdul3ziz95/Video-Downloader.git
   git push -u origin main
   ```
2. افتح تبويب **Actions** ← Workflow «Build APK» ← بعد نجاحه نزّل `video-downloader-debug-apk` من **Artifacts**.
3. لإصدار رسمي: `git tag v1.0.0 && git push origin v1.0.0` فيُنشأ Release مع APK وAAB.

### توقيع نسخة Release
أضف في GitHub ← Settings ← Secrets: `SIGNING_KEYSTORE_BASE64` (ملف jks بصيغة base64)، `SIGNING_STORE_PASSWORD`، `SIGNING_KEY_ALIAS`، `SIGNING_KEY_PASSWORD`.
دون هذه الأسرار يُنتج Release غير موقّع (لا يُثبَّت). لا تضع المفاتيح في المستودع أبداً.

## البناء محلياً
Android Studio (Koala أو أحدث) ثم Sync ثم Run. أو: `gradle :app:assembleDebug` (Gradle 8.9 وJDK 17).

## قائمة الاختبار اليدوي المطلوبة قبل الإعلان عن الاكتمال
تحليل رابط · العنوان والصورة · الجودات · تحميل عالي ومنخفض · صوت فقط · دمج · تحميل بالخلفية · إيقاف/استئناف · المشاركة من تطبيق آخر · حفظ وتشغيل · عدة تحميلات · رابط غير مدعوم · قطع الإنترنت · الوضع الداكن · العربية/الإنجليزية · تحديث المحرك.
استخدم محتوى تملكه أو مسموحاً بتنزيله.

## الهيكل
```
app/src/main/java/com/abdul3ziz/downloader/
  App.kt, MainActivity.kt
  data/    Database.kt (Room), SettingsStore.kt (DataStore)
  engine/  Engine.kt (تحليل/تحديث), DownloadService.kt (طابور/خدمة), FileStore.kt (حفظ)
  ui/      Theme.kt, MainVM.kt, Screens.kt
```
