package nl.taxiquiz.app;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.CancellationSignal;
import android.webkit.WebResourceRequest;
import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;
import java.util.HashMap;
import java.util.Map;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Locale;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private static final int PICK_FILE = 41;
    private WebView web;
    private ValueCallback<Uri[]> fileCallback;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private final Map<String, Translator> translators = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        DailyReminderReceiver.scheduleDaily(this);
        if (Build.VERSION.SDK_INT >= 33) {
            try {
                if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 71);
                }
            } catch (Exception ignored) { }
        }
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);       // scores + PIN
        s.setDatabaseEnabled(true);         // IndexedDB: edited questions and images
        s.setAllowFileAccess(true);
        s.setTextZoom(100);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                String sc = u.getScheme();
                if (sc == null || sc.equals("file") || sc.equals("about") || sc.equals("data") || sc.equals("javascript")) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) { }
                return true;   // links, phone numbers and e-mail open in the phone's own apps
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                try {
                    startActivityForResult(params.createIntent(), PICK_FILE);
                } catch (Exception e) {
                    fileCallback = null;
                    return false;
                }
                return true;
            }
        });
        web.addJavascriptInterface(new Bridge(), "AndroidBridge");
        // Dutch text-to-speech (uses the phone's voices, e.g. Google Speech Services)
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(new Locale("nl", "NL"));
                ttsReady = true;
            }
        });
        setContentView(web);
        if (savedInstanceState != null) web.restoreState(savedInstanceState);
        else web.loadUrl("file:///android_asset/index.html");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == PICK_FILE && fileCallback != null) {
            fileCallback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode, data));
            fileCallback = null;
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    /** Lets the page save files, and read questions aloud in Dutch. */
    private class Bridge {
        @JavascriptInterface
        public String ttsVoices() {
            JSONArray arr = new JSONArray();
            if (!ttsReady) return arr.toString();
            try {
                for (Voice v : tts.getVoices()) {
                    if (v.getLocale() == null || !"nl".equals(v.getLocale().getLanguage())) continue;
                    if (v.getFeatures() != null && v.getFeatures().contains("notInstalled")) continue;
                    JSONObject o = new JSONObject();
                    o.put("id", v.getName());
                    o.put("name", v.getName());
                    o.put("net", v.isNetworkConnectionRequired());
                    arr.put(o);
                }
            } catch (Exception ignored) { }
            return arr.toString();
        }

        @JavascriptInterface
        public void ttsSpeak(String text, String voiceName, double rate) {
            runOnUiThread(() -> {
                if (!ttsReady) return;
                try {
                    if (voiceName != null && voiceName.length() > 0) {
                        for (Voice v : tts.getVoices()) { if (v.getName().equals(voiceName)) { tts.setVoice(v); break; } }
                    } else {
                        tts.setLanguage(new Locale("nl", "NL"));
                    }
                    tts.setSpeechRate((float) rate);
                    tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "q");
                } catch (Exception ignored) { }
            });
        }

        /** Voices for any language, e.g. "ar", "tr", "de". */
        @JavascriptInterface
        public String ttsVoicesFor(String lang) {
            JSONArray arr = new JSONArray();
            if (!ttsReady) return arr.toString();
            try {
                for (Voice v : tts.getVoices()) {
                    if (v.getLocale() == null || !lang.equals(v.getLocale().getLanguage())) continue;
                    if (v.getFeatures() != null && v.getFeatures().contains("notInstalled")) continue;
                    JSONObject o = new JSONObject();
                    o.put("id", v.getName());
                    o.put("name", v.getName());
                    o.put("net", v.isNetworkConnectionRequired());
                    arr.put(o);
                }
            } catch (Exception ignored) { }
            return arr.toString();
        }

        @JavascriptInterface
        public void ttsSpeakLang(String text, String voiceName, double rate, String localeTag) {
            runOnUiThread(() -> {
                if (!ttsReady) return;
                try {
                    boolean set = false;
                    if (voiceName != null && voiceName.length() > 0) {
                        for (Voice v : tts.getVoices()) { if (v.getName().equals(voiceName)) { tts.setVoice(v); set = true; break; } }
                    }
                    if (!set) tts.setLanguage(Locale.forLanguageTag(localeTag));
                    tts.setSpeechRate((float) rate);
                    tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "q");
                } catch (Exception ignored) { }
            });
        }

        /** Fingerprint / face login (Android 9 and newer). */
        @JavascriptInterface
        public String bioAvailable() {
            try {
                if (Build.VERSION.SDK_INT >= 30) {
                    BiometricManager bm = getSystemService(BiometricManager.class);
                    return bm != null && bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS ? "1" : "0";
                }
                if (Build.VERSION.SDK_INT >= 29) {
                    BiometricManager bm = getSystemService(BiometricManager.class);
                    return bm != null && bm.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS ? "1" : "0";
                }
                if (Build.VERSION.SDK_INT >= 28) return getPackageManager().hasSystemFeature(PackageManager.FEATURE_FINGERPRINT) ? "1" : "0";
            } catch (Exception ignored) { }
            return "0";
        }

        @JavascriptInterface
        public void bioAuth(String title, String cb) {
            runOnUiThread(() -> startBio(title, cb));
        }

        /** Translate Dutch texts on the phone (Google ML Kit, works offline after the first download). */
        @JavascriptInterface
        public void mtTranslate(String lang, String json, String cb) {
            runOnUiThread(() -> {
                try {
                    String tgt = TranslateLanguage.fromLanguageTag(lang);
                    if (tgt == null) { mtDone(cb, null); return; }
                    Translator tr = translators.get(tgt);
                    if (tr == null) {
                        tr = Translation.getClient(new TranslatorOptions.Builder()
                                .setSourceLanguage(TranslateLanguage.DUTCH).setTargetLanguage(tgt).build());
                        translators.put(tgt, tr);
                    }
                    final Translator t = tr;
                    final JSONArray in = new JSONArray(json);
                    t.downloadModelIfNeeded(new DownloadConditions.Builder().build())
                            .addOnSuccessListener(v -> translateNext(t, in, new JSONArray(), 0, cb))
                            .addOnFailureListener(e -> mtDone(cb, null));
                } catch (Exception e) { mtDone(cb, null); }
            });
        }

        /** Home-screen widget "my daily lesson". */
        @JavascriptInterface
        public String widgetSupported() {
            if (Build.VERSION.SDK_INT < 26) return "0";
            try { return AppWidgetManager.getInstance(MainActivity.this).isRequestPinAppWidgetSupported() ? "1" : "0"; }
            catch (Exception e) { return "0"; }
        }

        @JavascriptInterface
        public void widgetUpdate(String json) {
            try {
                JSONObject o = new JSONObject(json);
                SharedPreferences.Editor ed = getSharedPreferences("widget", MODE_PRIVATE).edit();
                ed.putString("title", o.optString("title", "Taim Theorie"));
                ed.putString("line", o.optString("line", ""));
                ed.putString("sub", o.optString("sub", ""));
                boolean doneNow = o.optBoolean("done", false);
                ed.putBoolean("done", doneNow);
                ed.putString("mood", o.optString("mood", doneNow ? "happy" : "neutral"));
                if (doneNow) ed.putString("doneDate", new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(new java.util.Date()));
                ed.apply();
                DailyWidget.updateAll(MainActivity.this);
            } catch (Exception ignored) { }
        }

        @JavascriptInterface
        public void widgetPin() {
            runOnUiThread(() -> {
                try {
                    if (Build.VERSION.SDK_INT >= 26) {
                        AppWidgetManager.getInstance(MainActivity.this)
                                .requestPinAppWidget(new ComponentName(MainActivity.this, DailyWidget.class), null, null);
                    }
                } catch (Exception ignored) { }
            });
        }

        @JavascriptInterface
        public void openUrl(String url) {
            runOnUiThread(() -> { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception ignored) { } });
        }

        @JavascriptInterface
        public void ttsStop() {
            runOnUiThread(() -> { if (tts != null) tts.stop(); });
        }

        @JavascriptInterface
        public String saveFile(String name, String content) {
            byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.Downloads.DISPLAY_NAME, name);
                    v.put(MediaStore.Downloads.MIME_TYPE, "application/json");
                    v.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                    Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                    try (OutputStream os = getContentResolver().openOutputStream(uri)) { os.write(bytes); }
                    return "تم الحفظ في مجلد التنزيلات (Download): " + name;
                } else {
                    File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                    File f = new File(dir, name);
                    try (FileOutputStream os = new FileOutputStream(f)) { os.write(bytes); }
                    return "تم الحفظ في: " + f.getAbsolutePath();
                }
            } catch (Exception e) {
                return "تعذّر حفظ الملف: " + e.getMessage();
            }
        }

        /** Saves a binary file (e.g. a PDF made by the page) into Downloads. */
        @JavascriptInterface
        public String saveBase64(String name, String b64, String mime) {
            byte[] bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT);
            try {
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.Downloads.DISPLAY_NAME, name);
                    v.put(MediaStore.Downloads.MIME_TYPE, mime);
                    v.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                    Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                    try (OutputStream os = getContentResolver().openOutputStream(uri)) { os.write(bytes); }
                    return "تم الحفظ في مجلد التنزيلات (Download): " + name;
                } else {
                    File f = new File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), name);
                    try (FileOutputStream os = new FileOutputStream(f)) { os.write(bytes); }
                    return "تم الحفظ في: " + f.getAbsolutePath();
                }
            } catch (Exception e) {
                return "تعذّر حفظ الملف: " + e.getMessage();
            }
        }
    }

    private void startBio(String title, String cb) {
        if (Build.VERSION.SDK_INT < 28) { bioDone(cb, false); return; }
        try {
            BiometricPrompt.Builder b = new BiometricPrompt.Builder(this).setTitle(title);
            if (Build.VERSION.SDK_INT >= 30) b.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK);
            b.setNegativeButton("✕", getMainExecutor(), (d, w) -> bioDone(cb, false));
            b.build().authenticate(new CancellationSignal(), getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {
                @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r) { bioDone(cb, true); }
                @Override public void onAuthenticationError(int code, CharSequence msg) { bioDone(cb, false); }
            });
        } catch (Exception e) { bioDone(cb, false); }
    }

    private void bioDone(String cb, boolean ok) {
        String js = "window.__bio&&window.__bio(" + JSONObject.quote(cb) + "," + ok + ")";
        web.post(() -> web.evaluateJavascript(js, null));
    }

    private void translateNext(Translator t, JSONArray in, JSONArray out, int i, String cb) {
        if (i >= in.length()) { mtDone(cb, out.toString()); return; }
        t.translate(in.optString(i, ""))
                .addOnSuccessListener(r -> { out.put(r); translateNext(t, in, out, i + 1, cb); })
                .addOnFailureListener(e -> { out.put(JSONObject.NULL); translateNext(t, in, out, i + 1, cb); });
    }

    private void mtDone(String cb, String arr) {
        String data = arr == null ? "null" : arr.replace("\u2028", "\\u2028").replace("\u2029", "\\u2029");
        String js = "window.__mt&&window.__mt(" + JSONObject.quote(cb) + "," + data + ")";
        web.post(() -> web.evaluateJavascript(js, null));
    }

    // Pause the exam timer when a call comes in or the screen turns off, and continue when back.
    @Override
    protected void onPause() {
        super.onPause();
        if (tts != null) tts.stop();
        web.evaluateJavascript("window.__appPause && window.__appPause()", null);
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.evaluateJavascript("window.__appResume && window.__appResume()", null);
    }

    @Override
    protected void onDestroy() {
        if (tts != null) tts.shutdown();
        for (Translator t : translators.values()) { try { t.close(); } catch (Exception ignored) { } }
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("window.__back && window.__back()", v -> {
            if (!"true".equals(v)) MainActivity.super.onBackPressed();
        });
    }
}
