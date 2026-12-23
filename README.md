# أذان الموصل

**تحميل التطبيق ومواقيت اليوم:** [https://dwzr6kgm5k-coder.github.io/mosul-adhan/](https://dwzr6kgm5k-coder.github.io/mosul-adhan/)

تطبيق أندرويد بسيط يحسب مواقيت الصلاة للموصل يومياً ويشغّل الأذان بوقته حتى والشاشة مطفية أو بعد إعادة تشغيل التلفون.

## وين أعدّل شنو

| تريد تغيّر | الملف |
|---|---|
| المدينة، زوايا الفجر والعشاء، العصر شافعي/حنفي | `app/src/main/java/com/mosul/adhan/PrayerTimes.java` (الثوابت بأول الملف) |
| الألوان والخطوط وصيغة الوقت والتاريخ | `Ui.java` |
| الشاشة الرئيسية | `MainActivity.java` |
| شاشة الإعدادات (الدقائق والأصوات) | `SettingsActivity.java` |
| جدولة المنبه | `AlarmScheduler.java` |
| تشغيل الصوت والإشعار | `AdhanService.java` |
| اسم التطبيق | `app/src/main/res/values/strings.xml` |
| الأيقونة | `tools/make_icon.py` ثم شغّله |

## طريقة الحساب
- الفجر 18°، العشاء 17° (رابطة العالم الإسلامي)، العصر شافعي.
- الشروق والغروب مصححة لارتفاع الموصل (223 م)، وهذا يطابق شروق 6:53 المنشور بصفحة "مواقيت الصلاة لمدينة الموصل" يوم 26 تشرين الثاني 2026.
- أي فرق ثابت يتعدل من الإعدادات بـ + و − لكل صلاة.

## البناء
- **الأسهل:** افتح المجلد بـ Android Studio، وانتظر Gradle، ثم Build > Build APK(s).
- **بدون Android Studio:** `tools/build_apk.sh` (التفاصيل داخل الملف).

مفتاح التوقيع `keystore/adhan.jks` مو مرفوع هنا حتى محد يگدر يوقّع نسخة مزيفة. هو محفوظ عند صاحب التطبيق، وكلمة السر تنحط بمتغير `ADHAN_KS_PASS` وقت البناء. خلّه نفس المفتاح حتى أي نسخة جديدة تنصب فوك القديمة.

## التحميل
- الموقع: https://dwzr6kgm5k-coder.github.io/mosul-adhan/
- ملف التطبيق: https://dwzr6kgm5k-coder.github.io/mosul-adhan/MosulAdhan.apk (موجود بـ `docs/MosulAdhan.apk`، بدّله بأي نسخة جديدة)

## إطلاق نسخة جديدة (التحديث التلقائي)
1. زيد `versionCode` و `versionName` بـ `AndroidManifest.xml` و `app/build.gradle`.
2. ابنِ الـ APK بنفس مفتاح التوقيع وحطه بـ `docs/MosulAdhan-<الإصدار>.apk` (اسم جديد لكل نسخة حتى المتصفح ما ينزّل نسخة قديمة من الذاكرة)، وبدّل الرابط بـ `docs/index.html`.
3. حدّث `docs/version.json` بنفس الرقم وارفع.
التطبيقات المنصّبة (من 1.2 وطالع) تشيك على `version.json` كل يوم وتنزّل التحديث وحدها.
