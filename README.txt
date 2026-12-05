Taim Taxi Theorie - Android app
================================

بناء ملف APK عن طريق GitHub (مجاني، من المتصفح، بدون تثبيت برامج):

1. افتح github.com وسجّل حساب (أو ادخل بحسابك).
2. اضغط + فوق يمين ← New repository ← اكتب اسم مثل taim-taxi ← Create repository.
3. اضغط "uploading an existing file".
4. فك ضغط ملف ZIP على الكمبيوتر، وافتح مجلد TaxiQuiz، وحدّد كل ما بداخله
   (المجلدات app و .github والملفات) واسحبها إلى صفحة GitHub ← Commit changes.
5. افتح تبويب Actions. سيبدأ "Build APK" تلقائيًا (حوالي 5 دقائق).
   إذا لم يظهر: Actions ← "set up a workflow yourself" والصق محتوى الملف
   .github/workflows/build-apk.yml ثم Commit.
6. عند ظهور العلامة الخضراء ✓ افتح التشغيل، وفي الأسفل تحت Artifacts
   نزّل "Taim-Taxi-Theorie-apk". داخله ملف app-release.apk.
7. انقل الملف إلى الموبايل وافتحه. إذا طلب الإذن: اسمح بالتثبيت من مصادر غير معروفة.

Building with Android Studio instead: File > Open > this folder, then Build > Build APK(s).
