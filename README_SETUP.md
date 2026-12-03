# البنزين وين؟ — Where Is The Benzene?

تطبيق مجتمعي لمتابعة توفر البنزين في مدينة بورتسودان مع قابلية التوسع الجغرافي لبقية المدن.

## معلومات المشروع على Firebase
- **Application ID**: `com.aistudio.benzene.wibzpk`
- **Firebase Project ID**: `gen-lang-client-0899825922`
- **Firestore Database ID**: `ai-studio-android-539492bb-32a9-4305-bde6-38812ebc40cf`
- **المشرف الافتراضي الأولي**: `msbfki115@gmail.com`

## تنبيه مهم بخصوص التكلفة (يجب حسمه قبل النشر)
المشروع الحالي مضبوط على قاعدة Firestore مسماة باسم `ai-studio-android-539492bb-32a9-4305-bde6-38812ebc40cf` بدلاً من `(default)`. **كونها مسماة لا يعني وحده أنها مدفوعة**: توضح Firebase أن قاعدة واحدة فقط في المشروع تستفيد من الحصة المجانية، وأن أول قاعدة أُنشئت تستحق الحصة المجانية بغض النظر عن اسمها. إنشاء قواعد إضافية يتطلب ترقية خطة الفوترة. لا نملك حالياً تأكيداً من Firebase Console بأن هذه هي القاعدة الوحيدة/المؤهلة، لذلك يجب فحص ذلك قبل أي تغيير. لا تحذف القاعدة ولا تنقل البيانات عشوائياً.

العائق المؤكد مع شرط صفر تكلفة هو أن التطبيق يعتمد على Firebase Cloud Functions لعمليات أساسية مثل المصادقة برقم الهاتف وكلمة المرور والاستعادة، حذف الحساب، فتح المحادثة الخاصة، وتسوية المحفظة. نشر Cloud Functions يتطلب خطة Blaze وربط حساب فوترة. قد توجد حصة استخدام بلا تكلفة على Blaze، لكن الربط نفسه يخالف شرط عدم إضافة بطاقة/حساب فوترة.

**لم يتم تفعيل أي فوترة أو ربط بطاقة.** إذا كان شرطك عدم ربط وسيلة دفع نهائياً، يلزم إعادة تصميم الوظائف الخادمية واستبدال Cloud Functions بخلفية لا تتطلب Blaze قبل اعتبار المشروع جاهزاً. أما إذا كانت هذه القاعدة هي الأولى/الوحيدة، فيمكن أن تبقى Firestore على الحصة المجانية دون نقلها لمجرد أنها قاعدة مسماة.

روابط التوثيق: [Firebase Cloud Functions billing](https://firebase.google.com/docs/functions/faq-and-troubleshooting) و[Firestore pricing and free database](https://firebase.google.com/docs/firestore/pricing).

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
2. بعد حسم قاعدة البيانات والخطة، انشر القواعد والفهارس والاستضافة. لا تنشر Functions قبل قبول شرط Blaze والفوترة صراحةً:
   ```bash
   firebase deploy --only firestore:rules,firestore:indexes,hosting
   ```
3. نشر Cloud Functions الحالي منفصل ويتطلب Blaze وحساب فوترة؛ لا تنفّذ `firebase deploy --only functions` ما دام شرط المشروع هو صفر تكلفة.
4. **تخزين صور المركبات عبر Cloudinary (بدون Firebase Storage):**
   - أنشئ Upload Preset باسم `benzene_vehicles_unsigned` في Cloudinary واجعله **Unsigned**. التطبيق مضبوط مسبقاً على هذا الاسم.
   - اضبط المجلد الافتراضي على `benzene/vehicles`، والصيغ المسموحة JPG/JPEG وPNG وWebP فقط، والحد الأقصى 10 MB.
   - فعّل أسماء ملفات فريدة، عطّل استخدام اسم الملف الأصلي، وعطّل overwrite. لا تضف API Secret إلى التطبيق مطلقاً.
   - اسم السحابة مضبوط افتراضياً إلى `wksrx23n`. إذا غيّرت اسم الـ preset أو حساب Cloudinary، يمكن ضبط المتغيرين `CLOUDINARY_UPLOAD_PRESET` و`CLOUDINARY_CLOUD_NAME` في GitHub Actions Variables.
   - بعد ضبط المتغير، أعد تشغيل Android build workflow. رفع الصور في التطبيق يستخدم رابط HTTPS من Cloudinary.
   - مجلد `benzene/drivers` محجوز حالياً؛ لا ترفع إليه صور السائقين قبل إضافة رفع خاص بروابط موقعة وسياسة وصول تمنع العرض العام.
   - التطبيق يرفض رفع الفيديو من مسار رفع الملفات حالياً، ولا يحتاج Firebase Storage لرفع الصور.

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
