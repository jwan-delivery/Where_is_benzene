# البنزين وين؟ — Where Is The Benzene?

تطبيق مجتمعي لمتابعة توفر البنزين في مدينة بورتسودان مع قابلية التوسع الجغرافي لبقية المدن.

## معلومات المشروع على Firebase
- **Application ID**: `com.aistudio.benzene.wibzpk`
- **Firebase Project ID**: `gen-lang-client-0899825922`
- **Firestore Database ID**: `ai-studio-android-539492bb-32a9-4305-bde6-38812ebc40cf`
- **المشرف الافتراضي الأولي**: `msbfki115@gmail.com`

## إعداد Firebase لتطبيق Android
ملف `app/google-services.json` غير مرفق بالمستودع لأنه يخص إعدادات تطبيق Firebase. قبل تشغيل التطبيق على جهاز أو إصدار نسخة اختبار:
1. افتح Firebase Console للمشروع `gen-lang-client-0899825922`، ثم إعدادات المشروع وأضف تطبيق Android بمعرّف الحزمة `com.aistudio.benzene.wibzpk` (أو اختر التطبيق المسجل بهذا المعرّف).
2. نزّل ملف `google-services.json` وضعه داخل مجلد `app/` بجانب `app/build.gradle.kts`.
3. تأكد من تفعيل طرق تسجيل الدخول المطلوبة ووجود إعدادات Cloud Functions المنشورة.

عند غياب ملف الإعداد، يعرض التطبيق شاشة توضح المطلوب بدلاً من الانهيار عند بدء التشغيل. كما أن تسجيل الدخول عبر Google اختياري؛ المسار الأساسي هو رقم الهاتف وكلمة المرور.

## المزايا المنفذة (الأجزاء 1–5)
1. **المصادقة والملف الشخصي**: تسجيل الدخول برقم الهاتف وكلمة المرور، مع خيار Google عبر Credential Manager، ومعرف فريد ثابت بصيغة `BW-123456`، سجل نشاط، وتنسيق عربي كامل من اليمين لليسار (`RTL`).
2. **النطاق الجغرافي والطرمبات والتقارير**: البدء بمدينة بورتسودان مع دعم إضافة المدن والطرمبات حصرياً من لوحة الإدارة، نشر تقارير التوفر وحالة الصف، وحساب صلاحية التقارير وحداثتها تلقائياً.
3. **المحادثات والمحفظة**:
   - محادثة عامة دائمة واحدة لكل طرمبة تنزل فيها رسالة تلقائية عند كل تقرير جديد.
   - تواصل خاص مدفوع (`1,500 ج.س`: `1,000 ج.س` لناشر التقرير + `500 ج.س` عمولة التطبيق، قابل للتعديل من الإدارة) مع إعفاء من العمولة لمدة `7` أيام بعد التقرير الصالح، وموافقة متبادلة صريحة قبل مشاركة رقم الهاتف.
   - محفظة بسجل عمليات غير قابل للتعديل وطلب شحن عبر واتساب الإدارة (`0964499266`).
4. **الإعلانات ولوحة الإدارة والإشعارات**:
   - قسم «اكتشف مع البنزين وين؟» بمعرض أفقي يدعم الصور والفيديو (`Media3 ExoPlayer`) بكتم افتراضي، إيقاف تلقائي عند التمرير أو الخلفية، احترام وضع توفير البيانات، وتبويب مستقل للعروض والفعاليات.
   - مسار «أعلن معانا» لتقديم طلب إعلان (`PENDING`) وفتح واتساب الإدارة دون نشر تلقائي ودون أسعار ثابتة.
   - لوحة إدارة محمية عبر Custom Claims / `/admins/{uid}` لإدارة المستخدمين (مع حفظ كامل الرصيد والسجل المالي عند الإيقاف)، الطرمبات، المدن، الإعلانات، طلبات الإعلانات، البلاغات المصنفة (6 فئات) بمساعدة استشارية من Gemini AI (دون حظر تلقائي)، الإعدادات المالية، وسجل تدقيق إداري غير قابل للتعديل.
   - متابعة الطرمبات وتنبيهات FCM (`BenzeneMessagingService`) مع صلاحية `POST_NOTIFICATIONS` على Android 13+.
5. **العمل بدون إنترنت والواجهات التكيفية**: طابور محلي (`DataStore`) للتقارير غير المرسلة يُرفع تلقائياً عند عودة الشبكة، مع شريط تنقّل سفلي متكامل، قائمة جانبية، وواجهات متجاوبة للأجهزة اللوحية.

## خطوات النشر الخارجي المطلوبة عبر Firebase CLI / Console
1. سجّل الدخول وحدد مشروع Firebase الصحيح:
   ```bash
   firebase login
   firebase use gen-lang-client-0899825922
   ```
2. انشر الدوال السحابية وقواعد أمان Firestore وفهارسه المركّبة وقواعد Storage والموقع:
   ```bash
   firebase deploy --only functions,firestore:rules,firestore:indexes,storage,hosting
   ```
3. تأكد من تفعيل **Firebase Storage** في Firebase Console للمشروع `gen-lang-client-0899825922`. وسائط الإعلانات تُرفع تحت المسار `ads/` فقط:
   - القراءة العامة مسموحة لملفات الإعلانات حتى تظهر للزوار.
   - الرفع والاستبدال والحذف للمشرف الموثق فقط: بريد المشرف الأولي الموثق أو حساب يحمل Custom Claim باسم `admin=true`.
   - الحد الأقصى للصورة 10 MiB، وللفيديو 50 MiB، مع السماح بصيغ JPEG/PNG/WebP وMP4/WebM/QuickTime فقط.
   - بقية مسارات Storage مقفلة افتراضياً. لا ترفع صور المستخدمين أو ملفاتهم إلى `ads/`.

## التحقق والاختبار المحلي
- اختبارات قواعد Firestore وStorage عبر المحاكيات (الأمر يشغّل المحاكيات تلقائياً):
  ```bash
  npm install
  npm run test:rules
  ```
- اختبارات الوحدة وبناء التطبيق:
  ```bash
  gradle :app:testDebugUnitTest :app:assembleDebug
  ```

## إعداد Google Play / App Check
- نسخة Release تستخدم Firebase App Check مع Play Integrity. سجّل تطبيق Android في Firebase App Check واربطه بمشروع Google Cloud، ثم أضف بصمة SHA-256 لشهادة التطبيق/Play App Signing.
- نزّل `google-services.json` للتطبيق ذي المعرّف `com.aistudio.benzene.wibzpk` وضعه داخل مجلد `app/` محلياً؛ لا ترفعه إلى المستودع العام.
- لنشر سياسة الخصوصية وحذف الحساب على Firebase Hosting: `firebase deploy --only hosting`. الروابط بعد النشر تكون `/privacy-policy` و`/account-deletion`.
- ملف رفع Google Play يجب حفظه وكلمات مروره خارج Git. إعدادات CI تدعم الأسرار `ANDROID_UPLOAD_KEYSTORE_BASE64` و`ANDROID_UPLOAD_KEYSTORE_PASSWORD` و`ANDROID_UPLOAD_KEY_PASSWORD` لبناء AAB عند توفرها.
- For a signed release build in GitHub Actions, also add the secret `GOOGLE_SERVICES_JSON_BASE64` containing the Base64 encoding of the Android `google-services.json`. CI will only build the signed AAB when both Firebase configuration and all upload-signing secrets are present.
