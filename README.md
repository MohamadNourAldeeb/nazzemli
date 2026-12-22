<div dir="rtl">

# نظّملي

تطبيق مجاني ومفتوح المصدر لتنظيم الأفكار والمهام والأخطاء ومتابعة الفريق، للموبايل (Android) وللكمبيوتر (Windows). بيحكي عربي، وبيفهم «بكرا الساعة خمسة ونص»، وبياناتك بتضل على أجهزتك.

**تصميم وتطوير: المهندس محمد نور الديب**

## التحميل

نزّل آخر نسخة من صفحة [الإصدارات (Releases)](../../releases/latest):

- **الموبايل:** ملف `nazzemli-2.1.apk`. افتحه على الموبايل ووافق على «التثبيت من مصادر غير معروفة».
- **الكمبيوتر:** ملف `Nazzemli-Setup-1.2.1.exe`. إذا طلع تحذير Windows SmartScreen اضغط «More info» ثم «Run anyway» (المثبّت لسا مو موقّع).

## محتوى المستودع

| المجلد | شو فيه |
|---|---|
| `android/` | تطبيق الموبايل (Kotlin وJetpack Compose). طريقة البناء بـ [`android/README.md`](android/README.md) |
| `desktop/` | تطبيق الكمبيوتر (Kotlin وCompose Multiplatform) |
| `docs/` | الصفحة الرئيسية وسياسة الخصوصية (GitHub Pages) |

## البناء

**الموبايل:** افتح مجلد `android` بـ Android Studio واضغط Run. للتوقيع بمفتاحك انسخ `android/keystore.properties.example` لـ `keystore.properties`.

**الكمبيوتر:** بتحتاج JDK 21.

```bash
cd desktop
./gradlew run        # تشغيل مباشر (على ويندوز: gradlew.bat run)
./gradlew test       # الاختبارات
```

مزامنة Google Drive على الكمبيوتر بدها ملف `desktop/src/main/resources/google.properties` فيه OAuth client من نوع Desktop app:

```properties
client_id=...apps.googleusercontent.com
client_secret=...
```

الملف مو بالمستودع. بدونه التطبيق بيشتغل عادي والمزامنة عبر Drive بتكون مطفية. المزامنة على نفس الشبكة (رمز QR) بتشتغل بدونه.

## الخصوصية

ما في سيرفر ولا حساب ولا تتبّع. التفاصيل بـ [سياسة الخصوصية](docs/privacy.html).

## الرخصة

الكود تحت رخصة [MIT](LICENSE). خط Cairo والمقاطع الصوتية المسجّلة إلها رخص مختلفة، شوف [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

</div>

---

## Nazzemli (English)

A free, open-source app for tasks, ideas, bugs and team follow-ups, for Android and Windows. Arabic-first, with voice input that understands natural dates. Data stays on your devices; optional Google Drive sync is end-to-end encrypted.

- **Download:** see [Releases](../../releases/latest).
- **Build Android:** open `android/` in Android Studio. To sign, copy `android/keystore.properties.example` to `keystore.properties`.
- **Build Windows:** JDK 21, then `cd desktop && ./gradlew run`. Drive sync needs your own `desktop/src/main/resources/google.properties` (Desktop-app OAuth client); without it Drive sync is off.
- **License:** MIT for the code. The Cairo font (OFL 1.1) and the recorded voice clips are excluded; see `THIRD_PARTY_NOTICES.md`.
