# VidFetch 3.3

تطبيق تنزيل عربي لأندرويد 10 فأحدث على معمارية arm64-v8a. رمز الحزمة app.marsa. شغّل restore.py من جذر المشروع قبل البناء لاستعادة الاعتمادات. لا يتضمّن مفتاح التوقيع الخاص.

## الاستخدام

عند مشاركة رابط نصي يفتح VidFetch نافذة عائمة مؤقتة فوق التطبيق المرسل. اضغط زر التنزيل أو أغلق النافذة للعودة. في شبكة الصور تكون العناصر محددة مسبقًا. تظهر أماكن الصور فورًا أثناء تحميل المعاينات. يدعم التطبيق مشاركة رابط صورة داخل الألبوم. إذا لم تظهر القصة، اختر «عرض القصة هنا» ثم «تسجيل الدخول إلى إنستغرام» عند الحاجة، وبعد ذلك «فتح القصة» و«اختيار الوسائط». لم يُؤكد تنزيل القصص التي تتطلب تسجيل الدخول. لا يدعم ذلك كل القصص أو تدفقات blob.

- اختر مشاركة رابط نصي، ثم اختر «VidFetch». قد تجده ضمن «المزيد» في سامسونج. يمكنك أيضًا لصق الرابط داخل التطبيق أو كتابة عبارة بحث في YouTube.
- بعد التحليل اضغط الدقة أو الصيغة المطلوبة ليبدأ التنزيل. يعرض الملف المباشر نسخته الأصلية. عند تحويل الصوت أو الصورة، لا يعني اختيار معدل أعلى أن تفاصيل المصدر ستتحسن.
- استخدم «قائمة تشغيل» لعرض أول 60 عنصرًا متاحًا من رابط قائمة. للروابط المتعددة يعالج التطبيق حتى 100 رابط من النص. اضغط «تنزيل مجموعة» إذا ظهر الخيار وحدد الصيغة والعناصر. قد تفشل عناصر لا تتيح الصيغة المحددة.
- افتح «مكتبتي» لمتابعة المهام أو استئنافها أو فتح الملفات ومشاركتها. اضغط مطولًا على ملف مكتمل أو اختر «تحديد» لنقل الملفات داخل Download أو مشاركتها أو حذفها. يقتصر «تحديد الكل» على النتائج المطابقة. افتح «السجل» لإعادة التنزيل أو مسح البيانات بشكل مستقل. تضبط مدة الاحتفاظ من الإعدادات. اضغط «نافذة عائمة» داخل مشغّل الفيديو لتصغيره على الأجهزة المتوافقة.
- المجلد هو Download/VidFetch. يتطلّب التنزيل مساحة مؤقتة إضافية للدمج أو التحويل والحفظ. قد يتطلب الاستئناف البدء من جديد عندما لا يسمح الخادم باستكمال التنزيل.
- لا يحتاج إلى اشتراك أو خدمة خلفية خاصة. يتصل بمواقع المصادر ويرسل كلمات البحث إلى YouTube. يُحفَظ سجل الروابط محليًا، بما في ذلك معلمات الروابط. تجنّب مشاركة الروابط الحساسة. استخدم HTTPS عندما يكون متاحًا. يتوفّر ضبط الإشعارات من الإعدادات.

## اختيار الجودة

- يختار «أفضل جودة» أكبر عدد بكسلات ضمن المسارات المعلنة التي يستطيع محرك الاستخراج عرضها. عند التعادل يستخدم معدل الإطارات ثم معدل البت. لا يرفع دقة الفيديو اصطناعيًا. يرتبط التوفر بالرابط والمنطقة والشبكة والوقت.
- يحتفظ التطبيق بمعرّفات المسارات المتكافئة عند وجودها ويجرب مصدرًا آخر بنفس الدقة ومعدل الإطارات والبت عند فشل التنزيل. في TikTok تُستخدم فئة الدقة المعلنة في معرّف المسار عند وجودها، لأن أبعاد العرض التقديرية قد تختلف عن أبعاد الملف. تُقارن أحجام مسارات الفيديو المباشرة من TikTok بالحجم المعلن عند توفره. تعرض المكتبة الأبعاد المقروءة من الملف إذا دعمها النظام. قد لا يعلن الموقع أبعاد بعض الصيغ أصلًا.
- إذا اخترت «مشاركة الرابط» من قائمة أي ملف فستفتح واجهة مشاركة النصوص في أندرويد. استخدم «مشاركة الملف» عندما تريد مشاركة نسخة الوسائط نفسها.

## المشغّل

- انقر مرة لإظهار الأدوات أو إخفائها. النقر المزدوج على الجانبين يقدّم أو يؤخر عشر ثوانٍ، وفي الوسط يبدّل التشغيل والإيقاف.
- اسحب أفقيًا للتنقل. اسحب رأسيًا في اليسار لتغيير سطوع نافذة التطبيق أو في اليمين للتحكم في مستوى صوت المشغل ضمن مستوى صوت النظام.
- قرّب بإصبعين ثم اسحب لتحريك الصورة. زر أبعاد العرض يُبدّل بين الملاءمة والملء والتمديد. زر التدوير يغيّر الاتجاه.
- اضغط مؤشر السرعة لاختيار سرعة من 0.5× إلى 2×. يتوفر التكرار وقفل اللمس والنافذة العائمة على الأجهزة الداعمة. اضغط الشاشة لإظهار زر فتح القفل.
- رمز الترجمة يفتح منتقي ملفات أندرويد. اختر ملف SRT بترميز UTF-8. الضغط مرة ثانية يزيل الترجمة. هذه قراءة أساسية للتوقيت والنص. لا يُحفظ اختيار ملف الترجمة بعد إغلاق المشغل.
- يحفظ المشغل آخر موضع عند المغادرة ويستأنف منه إذا تجاوز ثانيتين وكان قبل آخر ثلاث ثوانٍ. تتحكم قدرات الجهاز في دعم الترميزات.

## المتصفح والاستكشاف

- عند التحديث يحتفظ التطبيق بمعرّف الحزمة والتوقيع. تبقى الملفات السابقة في مجلدها، ويستخدم الإصدار الجديد Download/VidFetch. اسم ملف البناء الداخلي Marsa.apk.
- اضغط أيقونة المنصة في الشاشة الرئيسية أو افتح «المتصفح». اكتب عنوان الصفحة، أو عبارة للبحث عبر DuckDuckGo، ثم اضغط زر التنزيل في الشريط السفلي. اضغط مطولًا على رابط أو صورة لعرض الخيارات. زر الرقم يفتح إدارة التبويبات بحد أقصى ثمانية. يتيح رمز الدرع تعطيل الحجب وإعادة تشغيله أو مسح بيانات التصفح.
- يعرض المتصفح صفحات حية عبر Android System WebView ويمنع النوافذ المنبثقة وملفات الارتباط الخارجية. قد يؤثر هذا في بعض المواقع. يتعرّف زر التنزيل على الرابط العام للصفحة، ولا ينقل جلسات الدخول من المتصفح.
- من «استكشف» اضغط موضوعًا لعرض نتائج YouTube. يمكنك تفعيل الاقتراحات في الإعدادات. تُحفظ حتى 36 نتيجة من عمليات بحث سابقة محليًا ويُختار منها ما لم يُنزّل من قبل. تعطيلها يمسح سجل الاقتراحات.
- قد تحفظ أداة التحليل بيانات تقنية مؤقتة في مجلد ذاكرة التخزين المؤقت الخاص بالتطبيق لتجنب تحليل الرابط مرتين. تنتهي صلاحيتها للاستخدام بعد 10 دقائق، ويجري تنظيف القديم عند إجراء تحليل فيديو مؤهل لاحق.
- تُظهر الواجهة مدة المصدر المتوفرة. عند اكتشاف ملف بث أقصر كثيرًا من مدته المعلنة، يرفض التطبيق اعتباره مكتملًا. لا تدعم كل الملفات أو الأجهزة قراءة المدة.

## حدود الإصدار

الواجهة عربية. يحجب المتصفح نطاقات إعلانية محددة وبعض عناصر الصفحات. لا يضمن حجب كل إعلان أو الإعلانات المضمّنة في الوسائط. لا تنتقل بيانات تسجيل الدخول من المتصفح إلى محرك التنزيل. يعتمد على المصادر العامة والمستخرجات المتاحة والصفحات التي تتضمّن وسائط قابلة للاكتشاف. لا يفك حماية DRM. قد تفشل مواقع تتطلّب حسابًا أو تحقّقًا، أو تتغير بعد إصدار التطبيق. محرك الاستخراج مضمّن ويتطلّب تحديث الحزمة لتحديثه. حد البحث 12 نتيجة. مشغل الجهاز لا يدعم كل الترميزات، ويمكن فتح الملف خارجيًا. استخدم التطبيق فقط عندما تملك الإذن اللازم.

## Windows build

Use JDK 17, Android SDK platform 36 and Build Tools 36.0.0. Set JAVA_HOME and ANDROID_HOME to those local installations. From PowerShell in this directory, generate your own local signing key once. The following PowerShell 7 example writes the password separately, beside the project. Keep both files private.

~~~powershell
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
if ((Test-Path ..\key.txt) -or (Test-Path ..\marsa.p12)) { throw "Existing signing files found" }
[Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32)) | Set-Content ..\key.txt -Encoding ascii
keytool -genkeypair -keystore ..\marsa.p12 -storepass:file ..\key.txt -alias marsa -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Marsa Android"
.\build.ps1
~~~

Output is build\Marsa.apk. For an existing keystore, supply paths with -Key and -Pass. A different signing key cannot update an installed APK signed with the original key.

## Components

VidFetch application source is supplied under GPL-3.0. See ../LICENSE. The third-party components retain their own licenses. The project uses native Android APIs, aapt2, javac, D8, zipalign and apksigner. No cloud build, analytics SDK or ad SDK is included.

- Native ARM64 runtime files from [youtubedl-android 0.18.1](https://github.com/yausername/youtubedl-android), Maven Central [library](https://repo.maven.apache.org/maven2/io/github/junkfood02/youtubedl-android/library/0.18.1/) and [ffmpeg](https://repo.maven.apache.org/maven2/io/github/junkfood02/youtubedl-android/ffmpeg/0.18.1/). Python 3.12, FFmpeg and FFprobe. The standalone QuickJS command is now compiled from source. See ../compliance/3.3.md. The Kotlin wrapper is not compiled into the application. Native runtime libraries are stored in assets/runtime.zip with symbolic link targets represented as .link entries.
- [yt-dlp](https://github.com/yt-dlp/yt-dlp) 2026.12.12, yt-dlp-ejs 0.9.0, certifi 2026.11.20, idna 3.32 and mutagen 1.48.1 are included as Python sources in assets/runtime.zip under modules. Distribution metadata and licenses accompany those sources.
- [jsoup](https://jsoup.org/) 1.21.2 is bundled in deps. Additional notices in licenses. Upstream sources include [Python](https://github.com/python/cpython/tree/3.12), [FFmpeg](https://ffmpeg.org/download.html), and [QuickJS](https://bellard.org/quickjs/).


## VidFetch 3.3 third-party notices

- [AdGuard DNS filter](https://github.com/AdguardTeam/AdguardSDNSFilter), GPL-3.0, upstream filter revision dated 2026-12-20 16:12 UTC. The local text files contain simple host rules and host exceptions only, extracted from the [combined filter](https://adguardteam.github.io/AdGuardSDNSFilter/Filters/filter.txt). The app matches host suffixes on WebView subrequests, without sending the browsing history to a filter service. The list is bundled, not automatically updated. See licenses/AdGuard.txt.
- [IBM Plex Sans Arabic](https://github.com/google/fonts/tree/main/ofl/ibmplexsansarabic), Regular and SemiBold, SIL Open Font License. See licenses/IBM-OFL.txt.
- Platform shortcut glyphs converted from [Simple Icons v14.15.0](https://github.com/simple-icons/simple-icons/tree/14.15.0/icons). Logos and names belong to their respective owners. There is no affiliation with the platforms.
