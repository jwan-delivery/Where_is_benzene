# Google Play Release Checklist — البنزين وين؟

آخر مراجعة للمشروع: 3 ديسمبر 2026.

## ما تم ضبطه داخل المستودع
- إعداد CI لاختبارات Android وبناء APK تجريبي، مع إنشاء debug keystore مؤقت داخل GitHub Actions بدلاً من الاعتماد على ملف مستبعد من Git.
- إضافة بناء AAB موقّع اختيارياً في CI عند توفير أسرار مفتاح الرفع.
- تحديث اختبارات Android (Robolectric API 36) واختبارات قواعد Firestore لاستخدام Java 21 أو أحدث وNode.js 24.12 أو أحدث بما يتوافق مع متطلبات Firebase CLI ونسخة rules-unit-testing المثبتة.
- ضبط Firebase Functions على Node.js 22 بدلاً من Node.js 20.
- استخدام Firebase App Check مع Play Integrity في نسخ Release، والإبقاء على Debug provider لنسخ Debug.
- إعداد Firebase Hosting لنشر صفحات السياسات والحذف الموجودة داخل مجلد docs.
- توصيل رفع صور المركبات والإعلانات بـ Cloudinary (JPG/PNG/WebP حتى 10 MiB) بدلاً من Firebase Storage لتجنب الحاجة إلى تفعيل فوترة Storage.
- تعطيل Android Auto Backup لتفادي نسخ بيانات التطبيق الحساسة تلقائياً إلى نسخ احتياطية النظام.
- تجهيز صفحات سياسة الخصوصية وحذف الحساب للنشر عبر Firebase Hosting.

## إعدادات التطبيق
- Application ID: `com.aistudio.benzene.wibzpk` — يجب عدم تغييره بعد إنشاء التطبيق في Play Console.
- App name: `البنزين وين؟`.
- minSdk: 24.
- compileSdk / targetSdk: 36.
- الأذونات: INTERNET وACCESS_NETWORK_STATE وPOST_NOTIFICATIONS فقط في Manifest الحالي؛ لا توجد أذونات تخزين واسعة.
- اختيار الصور يستخدم Android Photo Picker.
- رقم الإصدار الحالي 1 / 1.0؛ يجب رفع versionCode لكل إصدار لاحق.

## خطوات لازمة في Firebase Console قبل اختبار النسخة الحقيقية
1. تنزيل `google-services.json` لتطبيق Android ذي package name `com.aistudio.benzene.wibzpk` ووضعه في `app/google-services.json`. لا ترفع هذا الملف إلى مستودع عام.
2. تفعيل طرق المصادقة المستخدمة، والتحقق من إعدادات Cloud Functions وFirestore وFCM. صور المركبات تُرفع عبر Cloudinary ولا تتطلب Firebase Storage.
3. في Firebase App Check: تسجيل تطبيق Android مع Play Integrity، وربط مشروع Google Cloud المناسب وتسجيل SHA-256 لشهادة Play App Signing / شهادة الرفع حسب تعليمات Firebase.
4. نشر الدوال والقواعد والفهارس والاستضافة بعد مراجعة المشروع الصحيح:
   ```bash
   firebase use gen-lang-client-0899825922
   firebase deploy --only functions,firestore:rules,firestore:indexes,hosting
   ```
5. راقب مقاييس App Check أولاً، ثم فعّل Enforcement للخدمات واحدة تلو الأخرى بعد التأكد من أن طلبات التطبيق الحقيقية تحمل رموزاً صالحة.

## إعداد Cloudinary للصور\n- أنشئ Upload Preset باسم `benzene_vehicles_unsigned` واجعله Unsigned، مع مجلد `benzene/vehicles` وصيغ JPG/JPEG/PNG/WebP وحد أقصى 10 MB وأسماء فريدة وتعطيل overwrite.\n- لا تضع Cloudinary API Secret في التطبيق. اسم السحابة الافتراضي `wksrx23n` واسم الـ preset الافتراضي `benzene_vehicles_unsigned`.\n- صور السائقين غير مفعّلة؛ لا تستخدم preset الصور العامة لها قبل بناء رفع خاص وروابط موقعة.\n\n## مفتاح رفع Google Play
- أنشئ Upload key محفوظاً خارج المستودع مع نسخة احتياطية آمنة. لا ترسل المفتاح أو كلمات مروره في المحادثة ولا ترفعها إلى Git.
- لبناء AAB محلياً استخدم المتغيرات `KEYSTORE_PATH`, `STORE_PASSWORD`, و`KEY_PASSWORD` ثم نفّذ:
  ```bash
  gradle :app:bundleRelease
  ```
- لتفعيل بناء AAB في GitHub Actions أضف Secrets التالية إلى المستودع (ويجب توفير إعداد Firebase أيضاً):
  - `GOOGLE_SERVICES_JSON_BASE64` — محتوى ملف `app/google-services.json` بعد تحويله إلى Base64.
  - `ANDROID_UPLOAD_KEYSTORE_BASE64`
  - `ANDROID_UPLOAD_KEYSTORE_PASSWORD`
  - `ANDROID_UPLOAD_KEY_PASSWORD`
- يعتمد إعداد Gradle الحالي على alias باسم `upload`. يجب أن يطابق alias الموجود داخل ملف JKS.

## مراجعة سياسة الدفع
- نسخة Release تعطل شحن المحفظة عبر WhatsApp داخل التطبيق.
- لا تضف في إصدار Play Store رابطاً أو تعليمات توجه المستخدم إلى دفع خارجي مقابل رصيد رقمي أو فتح محادثة رقمية داخل التطبيق.
- إذا قررت بيع أرصدة رقمية أو مزايا رقمية لاحقاً، راجع سياسة Google Play Billing الحالية وادمج Google Play Billing حيث ينطبق قبل تفعيل البيع.
- لا تختبر إطلاقاً بإظهار أزرار شحن خارجي في نسخة الإنتاج.

## تجهيز صفحة المتجر والمراجعة
- استضافة سياسة الخصوصية من `/privacy-policy` وصفحة حذف الحساب من `/account-deletion`، ثم إدخال رابط HTTPS لكل صفحة في Play Console.
- إكمال Data safety حسب البيانات الفعلية، بما فيها بيانات الحساب والهاتف والتقارير والمحادثات وبيانات المحفظة ورموز الإشعارات ومعالجة البلاغات عبر Firebase / Gemini.
- إكمال Content rating وTarget audience وApp access وتعليمات حساب المراجع إن احتاجت المراجعة تسجيل الدخول.
- تجهيز أيقونة المتجر وFeature graphic ولقطات شاشة حقيقية من التطبيق ووصف عربي دقيق.
- تشغيل اختبارات داخلية على أجهزة فعلية، خصوصاً إنشاء الحساب، تسجيل الدخول، النشر، التأكيدات، الحجز/المحادثات، الإشعارات، المحفظة، حذف الحساب والعمل عند انقطاع الشبكة.
- إذا كان حساب المطور شخصياً وخاضعاً لشرط الاختبار المغلق، أكمل فترة الاختبار وعدد المختبرين المطلوبين في Play Console قبل التقديم للإنتاج.

## أشياء لا يمكن إكمالها من المستودع وحده
- ملف `google-services.json` وإعدادات Firebase الفعلية.
- تفعيل Play Integrity وSHA-256 في Firebase وGoogle Cloud.
- مفتاح الرفع الخاص وكلمات مروره.
- نشر Firebase على المشروع الفعلي.
- إنشاء قائمة التطبيق وبيانات المطور في Play Console وإتمام النماذج.
- صور المتجر والاختبار على أجهزة فعلية ومجموعة المختبرين المطلوبة.
