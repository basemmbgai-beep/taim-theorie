# Working rules from the owner

The owner does not want to do anything by hand in this project. Claude does the whole job:

- Make the change, test it as far as possible, then commit and **push it directly to `main`** (the default branch) yourself. Don't leave work only on a side branch and don't ask the owner to upload files, merge, or run commands.
- If the project has a build/release workflow (EXE, APK, site), make sure it runs automatically after the push, and check that it succeeded. If the project has no automatic build yet, set one up.
- Only stop to ask the owner about decisions that are really theirs (what the app should do, look like, or say). Everything technical: decide and do it.
- Reply to the owner in Arabic (Levantine), short and clear.

القاعدة باختصار: صاحب المشروع ما بدو يشتغل يدوي أبداً. Claude بيعمل التعديل وبيجربه وبيرفعه بنفسه على `main` وبيتأكد إن البناء والنشر صار لحاله.

## "ارفع الملف" = this repository only

When the owner says "ارفع الملف" (upload the file) or similar, it means: take this project's program file(s), i.e. the latest version they attached or that was just edited, and push it to `main` of **this repository only**, the one the session is working in. Never change or push to any other repository unless the owner names it explicitly.

لما صاحب المشروع يقول «ارفع الملف»: ارفع ملف البرنامج تبع هالمستودع بس على `main`، وما تلمس أي مستودع تاني إلا إذا سمّاه.
