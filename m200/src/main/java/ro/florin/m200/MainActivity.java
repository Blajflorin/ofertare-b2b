package ro.florin.m200;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * M200 Useri
 *  - tab "Portal": portal.motorline.pt in aplicatie (ramai logat), in mod desktop,
 *    cu o bara jos care pune numele / numarul userului curent in campul selectat din portal
 *  - tab "Useri": lista ta de useri (assets/index.html), adaugare in masa, SMS, CSV
 */
public class MainActivity extends Activity {

    private static final String PORTAL = "https://portal.motorline.pt/";
    private static final String DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36";

    private WebView web;      // pagina locala
    private WebView portal;   // portalul Motorline
    private LinearLayout portalBar, quickBar;
    private android.widget.EditText qTel, qNume;
    private TextView barText;
    private Button tabPortal, tabUseri;
    private boolean onPortal = false;

    private android.webkit.ValueCallback<Uri[]> fileCb;
    private static final int REQ_FILE = 11;
    private String lastCsvName = null;

    private JSONArray coada = new JSONArray();
    private int idx = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        LinearLayout tabs = new LinearLayout(this);
        tabs.setBackgroundColor(Color.parseColor("#1F2937"));
        tabPortal = tab("Portal Motorline");
        tabUseri = tab("Useri");
        tabs.addView(tabPortal, new LinearLayout.LayoutParams(0, dp(46), 1));
        tabs.addView(tabUseri, new LinearLayout.LayoutParams(0, dp(46), 1));
        root.addView(tabs);

        // Bara simpla: numar + nume + Adauga (doar pe tabul Portal)
        quickBar = new LinearLayout(this);
        quickBar.setBackgroundColor(Color.parseColor("#F3F4F6"));
        quickBar.setPadding(dp(6), dp(5), dp(6), dp(5));
        qTel = new android.widget.EditText(this);
        qTel.setHint("Numar telefon");
        qTel.setInputType(android.text.InputType.TYPE_CLASS_PHONE);
        qTel.setSingleLine(true);
        qTel.setBackgroundColor(Color.WHITE);
        qTel.setPadding(dp(8), 0, dp(8), 0);
        qNume = new android.widget.EditText(this);
        qNume.setHint("Nume (optional)");
        qNume.setSingleLine(true);
        qNume.setBackgroundColor(Color.WHITE);
        qNume.setPadding(dp(8), 0, dp(8), 0);
        Button qAdd = small("➕ Adauga", "#16A34A");
        LinearLayout.LayoutParams q1 = new LinearLayout.LayoutParams(0, dp(44), 1.2f); q1.setMargins(0, 0, dp(5), 0);
        LinearLayout.LayoutParams q2 = new LinearLayout.LayoutParams(0, dp(44), 1f); q2.setMargins(0, 0, dp(5), 0);
        quickBar.addView(qTel, q1);
        quickBar.addView(qNume, q2);
        quickBar.addView(qAdd, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(44)));
        root.addView(quickBar);
        qAdd.setOnClickListener(v -> quickAdd());
        qAdd.setOnLongClickListener(v -> { askDevName(); return true; });

        FrameLayout content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        // Portal
        portal = new WebView(this);
        WebSettings ps = portal.getSettings();
        ps.setJavaScriptEnabled(true);
        ps.setDomStorageEnabled(true);
        ps.setDatabaseEnabled(true);
        ps.setUseWideViewPort(true);
        ps.setLoadWithOverviewMode(true);
        ps.setBuiltInZoomControls(true);
        ps.setDisplayZoomControls(false);
        ps.setUserAgentString(DESKTOP_UA);   // ca sa arate tot meniul, ca pe calculator
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(portal, true);
        portal.setWebViewClient(new WebViewClient());
        portal.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView w, android.webkit.ValueCallback<Uri[]> cb, FileChooserParams params) {
                if (fileCb != null) fileCb.onReceiveValue(null);
                fileCb = cb;
                chooseImportFile();
                return true;
            }
        });
        portal.addJavascriptInterface(new PortalBridge(), "AndroidDl");
        portal.setDownloadListener((url, ua, cd, mime, len) -> {
            String name = android.webkit.URLUtil.guessFileName(url, cd, mime);
            if (name == null || name.endsWith(".bin")) name = "export_portal.csv";
            if (url.startsWith("blob:")) {
                final String fn = name;
                portal.evaluateJavascript("(function(){var x=new XMLHttpRequest();x.open('GET'," + JSONObject.quote(url) + ",true);"
                        + "x.responseType='blob';x.onload=function(){var r=new FileReader();r.onloadend=function(){AndroidDl.save("
                        + JSONObject.quote(fn) + ",r.result);};r.readAsDataURL(x.response);};x.send();})()", null);
            } else if (url.startsWith("data:")) {
                saveDownload(name, url);
            } else {
                try {
                    android.app.DownloadManager.Request rq = new android.app.DownloadManager.Request(Uri.parse(url));
                    rq.addRequestHeader("Cookie", CookieManager.getInstance().getCookie(url));
                    rq.setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                    rq.setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, name);
                    ((android.app.DownloadManager) getSystemService(DOWNLOAD_SERVICE)).enqueue(rq);
                    say("Descarc " + name + " in Descarcari");
                } catch (Exception e) { say("Nu am putut descarca: " + e.getMessage()); }
            }
        });
        portal.loadUrl(PORTAL);
        content.addView(portal);

        // Pagina locala
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient());
        web.addJavascriptInterface(new Bridge(), "Android");
        web.loadUrl("file:///android_asset/index.html");
        content.addView(web);

        // Bara de jos din portal
        portalBar = new LinearLayout(this);
        portalBar.setOrientation(LinearLayout.VERTICAL);
        portalBar.setBackgroundColor(Color.parseColor("#111827"));
        portalBar.setPadding(dp(8), dp(6), dp(8), dp(6));
        barText = new TextView(this);
        barText.setTextColor(Color.WHITE);
        barText.setTextSize(14);
        portalBar.addView(barText);
        LinearLayout btns = new LinearLayout(this);
        Button bNume = small("Nume", "#DC2626");
        Button bNr = small("Numar", "#DC2626");
        Button bPrev = small("◀", "#374151");
        Button bNext = small("Urmatorul ▶", "#374151");
        Button bAuto = small("⚡ Add automat (deschide Add + pune numarul)", "#16A34A");
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        alp.setMargins(dp(3), dp(4), dp(3), 0);
        portalBar.addView(bAuto, alp);
        bAuto.setOnClickListener(v -> autoAdd());
        btns.addView(bPrev, lp(0.6f));
        btns.addView(bNume, lp(1));
        btns.addView(bNr, lp(1));
        btns.addView(bNext, lp(1.4f));
        portalBar.addView(btns);
        root.addView(portalBar);

        bNume.setOnClickListener(v -> put("nume"));
        bNr.setOnClickListener(v -> put("tel"));
        bPrev.setOnClickListener(v -> { if (idx > 0) idx--; updateBar(); });
        bNext.setOnClickListener(v -> { if (idx < coada.length() - 1) idx++; else say("Ai ajuns la ultimul user din lista."); updateBar(); });

        tabPortal.setOnClickListener(v -> show(true));
        tabUseri.setOnClickListener(v -> show(false));
        setContentView(root);
        show(true);
        updateBar();
    }

    private Button tab(String t) {
        Button b = new Button(this);
        b.setText(t); b.setAllCaps(false); b.setTextColor(Color.WHITE); b.setBackgroundColor(Color.TRANSPARENT);
        return b;
    }

    private Button small(String t, String color) {
        Button b = new Button(this);
        b.setText(t); b.setAllCaps(false); b.setTextColor(Color.WHITE);
        b.setBackgroundColor(Color.parseColor(color));
        return b;
    }

    private LinearLayout.LayoutParams lp(float w) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(42), w);
        p.setMargins(dp(3), dp(4), dp(3), 0);
        return p;
    }

    private void show(boolean p) {
        onPortal = p;
        portal.setVisibility(p ? View.VISIBLE : View.GONE);
        web.setVisibility(p ? View.GONE : View.VISIBLE);
        portalBar.setVisibility(p && coada.length() > 0 ? View.VISIBLE : View.GONE);
        if (quickBar != null) quickBar.setVisibility(p ? View.VISIBLE : View.GONE);
        int red = Color.parseColor("#DC2626");
        tabPortal.setBackgroundColor(p ? red : Color.TRANSPARENT);
        tabUseri.setBackgroundColor(p ? Color.TRANSPARENT : red);
        if (!p) web.evaluateJavascript("window.renderList && renderList()", null);
    }

    private JSONObject cur() {
        return coada.length() == 0 ? null : coada.optJSONObject(Math.min(idx, coada.length() - 1));
    }

    private void updateBar() {
        JSONObject u = cur();
        if (u == null) { portalBar.setVisibility(View.GONE); return; }
        barText.setText((idx + 1) + "/" + coada.length() + "  ·  " + u.optString("nume", "(fara nume)") + "  ·  " + u.optString("tel", "")
                + "\nIntra pe Users al M200, apoi ⚡ Add automat (sau manual: Nume / Numar)");
        if (onPortal) portalBar.setVisibility(View.VISIBLE);
    }

    /** Pune valoarea in campul activ din portal (Flutter) si o copiaza si in clipboard. */
    private void put(String key) {
        JSONObject u = cur();
        if (u == null) return;
        String val = u.optString(key, "");
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText(key, val));
        String js = "(function(v){"
                + "var el=document.activeElement;"
                + "if(!el||!(el.tagName==='INPUT'||el.tagName==='TEXTAREA')){"
                + "  var c=document.querySelectorAll('flt-text-editing-host input, flt-text-editing-host textarea, input, textarea');"
                + "  el=c.length?c[c.length-1]:null;}"
                + "if(!el)return 'nu';"
                + "var proto=el.tagName==='TEXTAREA'?HTMLTextAreaElement.prototype:HTMLInputElement.prototype;"
                + "Object.getOwnPropertyDescriptor(proto,'value').set.call(el,v);"
                + "try{el.setSelectionRange(v.length,v.length);}catch(e){}"
                + "el.dispatchEvent(new InputEvent('input',{bubbles:true,data:v,inputType:'insertText'}));"
                + "el.dispatchEvent(new Event('change',{bubbles:true}));"
                + "el.focus();return 'ok';})(" + JSONObject.quote(val) + ")";
        portal.requestFocus();
        portal.evaluateJavascript(js, r -> {
            if (r != null && r.contains("ok")) say("Am pus: " + val);
            else say("Nu am gasit campul. Am copiat \"" + val + "\" – tine apasat in camp si alege Lipire.");
        });
    }

    /** La "Import from .csv": folosesc lista din aplicatie sau aleg un fisier de pe telefon. */
    private void chooseImportFile() {
        java.io.File dir = CsvProvider.dir(this);
        final java.io.File last = lastCsvName == null ? null : new java.io.File(dir, lastCsvName);
        java.util.ArrayList<String> opt = new java.util.ArrayList<>();
        if (last != null && last.exists()) opt.add("Fisierul facut acum in aplicatie (" + last.getName() + ")");
        opt.add("Aleg un fisier de pe telefon");
        new android.app.AlertDialog.Builder(this)
                .setTitle("Import CSV")
                .setItems(opt.toArray(new String[0]), (d, which) -> {
                    if (last != null && last.exists() && which == 0) {
                        Uri u = Uri.parse("content://" + getPackageName() + ".csv/" + last.getName());
                        if (fileCb != null) fileCb.onReceiveValue(new Uri[]{u});
                        fileCb = null;
                    } else {
                        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                        i.setType("*/*");
                        i.addCategory(Intent.CATEGORY_OPENABLE);
                        try { startActivityForResult(Intent.createChooser(i, "Alege fisierul CSV"), REQ_FILE); }
                        catch (Exception e) { if (fileCb != null) fileCb.onReceiveValue(null); fileCb = null; }
                    }
                })
                .setOnCancelListener(d -> { if (fileCb != null) fileCb.onReceiveValue(null); fileCb = null; })
                .show();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_FILE && fileCb != null) {
            Uri u = (res == RESULT_OK && data != null) ? data.getData() : null;
            fileCb.onReceiveValue(u == null ? null : new Uri[]{u});
            fileCb = null;
        }
    }

    /** Salveaza un fisier descarcat din portal (data: URL) in cache si il deschide in meniul Trimite. */
    private void saveDownload(String name, String dataUrl) {
        try {
            String b64 = dataUrl.substring(dataUrl.indexOf(',') + 1);
            byte[] bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT);
            java.io.File f = new java.io.File(CsvProvider.dir(this), name.replaceAll("[^A-Za-z0-9._-]", "_"));
            try (java.io.FileOutputStream o = new java.io.FileOutputStream(f)) { o.write(bytes); }
            Uri uri = Uri.parse("content://" + getPackageName() + ".csv/" + f.getName());
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/csv");
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.setClipData(ClipData.newRawUri(f.getName(), uri));
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(send, "Fisierul exportat din portal"));
        } catch (Exception e) { say("Nu am putut salva: " + e.getMessage()); }
    }

    private String readAsset(String n) {
        try (java.io.InputStream in = getAssets().open(n)) {
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] b = new byte[4096]; int k;
            while ((k = in.read(b)) > 0) bo.write(b, 0, k);
            return bo.toString("UTF-8");
        } catch (Exception e) { return ""; }
    }

    private String devName() { return getSharedPreferences("m200", MODE_PRIVATE).getString("dev", "turnului"); }

    private void askDevName() {
        android.widget.EditText e = new android.widget.EditText(this);
        e.setText(devName());
        new android.app.AlertDialog.Builder(this).setTitle("Numele dispozitivului din portal")
                .setView(e)
                .setPositiveButton("Salveaza", (d, w) -> getSharedPreferences("m200", MODE_PRIVATE).edit().putString("dev", e.getText().toString().trim()).apply())
                .setNegativeButton("Renunta", null).show();
    }

    /** Atingere reala pe portal, in dp fata de coltul de sus al portalului. */
    private void touch(float xPx, float yPx) {
        long t = android.os.SystemClock.uptimeMillis();
        android.view.MotionEvent d = android.view.MotionEvent.obtain(t, t, android.view.MotionEvent.ACTION_DOWN, xPx, yPx, 0);
        android.view.MotionEvent u = android.view.MotionEvent.obtain(t, t + 80, android.view.MotionEvent.ACTION_UP, xPx, yPx, 0);
        d.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
        u.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
        portal.dispatchTouchEvent(d);
        portal.postDelayed(() -> { portal.dispatchTouchEvent(u); u.recycle(); }, 80);
        d.recycle();
    }

    private void typeKeysNative(String text) {
        portal.requestFocus();
        android.view.KeyCharacterMap km = android.view.KeyCharacterMap.load(android.view.KeyCharacterMap.VIRTUAL_KEYBOARD);
        android.view.KeyEvent[] evs = km.getEvents(text.toCharArray());
        if (evs != null) for (android.view.KeyEvent ev : evs) portal.dispatchKeyEvent(ev);
    }

    /** Numarul fara prefix: portalul pune deja +40. */
    private static String local(String t) {
        t = t.replaceAll("[^0-9+]", "");
        if (t.startsWith("+40")) t = t.substring(3);
        else if (t.startsWith("0040")) t = t.substring(4);
        if (t.startsWith("0")) t = t.substring(1);
        return t;
    }

    /**
     * Un singur buton, de pe lista Users a dispozitivului:
     * atinge "+ Add", apoi campul Number si tasteaza numarul, apoi Name si tasteaza numele.
     * Pozitiile sunt cele din portal pe telefon (Add jos la mijloc, campurile sus in formular).
     */
    private void quickAdd() {
        String t = local(qTel.getText().toString());
        if (t.length() < 6) { say("Scrie numarul de telefon."); return; }
        final String nume = qNume.getText().toString().trim();
        try {
            JSONObject u = new JSONObject();
            u.put("tel", "0" + t);
            u.put("nume", nume);
            web.evaluateJavascript("window.rememberExt && rememberExt(" + u.toString() + ")", null);
        } catch (Exception ignored) { }
        android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(qTel.getWindowToken(), 0);
        qTel.clearFocus(); qNume.clearFocus();
        portalBar.setVisibility(View.GONE);
        final float dn = getResources().getDisplayMetrics().density;
        final android.content.SharedPreferences sp = getSharedPreferences("m200", MODE_PRIVATE);
        say("Adaug +40 " + t + " ...");
        // 1. asteptam sa se inchida tastatura, apoi "+ Add" (centrat, deasupra barei de jos a portalului)
        portal.postDelayed(() -> {
            float w = portal.getWidth(), h = portal.getHeight();
            touch(w / 2f, h - sp.getFloat("addFromBottom", 0.3014f) * w);
            // 2. campul Number
            portal.postDelayed(() -> {
                touch(w * 0.79f, sp.getFloat("numberTop", 0.7038f) * w);
                portal.postDelayed(() -> {
                    typeKeysNative(t);
                    if (!nume.isEmpty()) {
                        // 3. campul Name
                        portal.postDelayed(() -> {
                            touch(w * 0.74f, sp.getFloat("nameTop", 0.5634f) * w);
                            portal.postDelayed(() -> {
                                typeKeysNative(nume);
                                done();
                            }, 700);
                        }, 500);
                    } else done();
                }, 700);
            }, 1800);
        }, 700);
        qTel.setText(""); qNume.setText("");
    }

    private void done() {
        android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(portal.getWindowToken(), 0);
        Toast.makeText(this, "Verifica numarul si apasa SAVE", Toast.LENGTH_LONG).show();
    }

    /** Apasa "+ Add" in portal si completeaza numarul (si numele) userului curent. */
    private void autoAdd() {
        JSONObject u = cur();
        if (u == null) return;
        say("Deschid Add si pun " + u.optString("tel"));
        portal.evaluateJavascript("window.__u=" + u.toString() + ";" + readAsset("auto_add.js"), null);
    }

    private class PortalBridge {
        /** Tasteaza textul in campul activ din portal, ca de la tastatura. */
        @JavascriptInterface
        public void typeKeys(String text) {
            runOnUiThread(() -> {
                portal.requestFocus();
                android.view.KeyCharacterMap km = android.view.KeyCharacterMap.load(android.view.KeyCharacterMap.VIRTUAL_KEYBOARD);
                android.view.KeyEvent[] evs = km.getEvents(text.toCharArray());
                if (evs != null) for (android.view.KeyEvent ev : evs) portal.dispatchKeyEvent(ev);
            });
        }

        @JavascriptInterface
        public void report(String t) {
            runOnUiThread(() -> Toast.makeText(MainActivity.this, t, Toast.LENGTH_LONG).show());
        }

        @JavascriptInterface
        public void save(String name, String dataUrl) { runOnUiThread(() -> saveDownload(name, dataUrl)); }
    }

    private void say(String m) { Toast.makeText(this, m, Toast.LENGTH_SHORT).show(); }

    private class Bridge {
        @JavascriptInterface
        public void sms(String number, String body) {
            runOnUiThread(() -> {
                try {
                    Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number)));
                    i.putExtra("sms_body", body);
                    startActivity(i);
                } catch (Exception e) {
                    say("Nu am gasit aplicatia de mesaje.");
                }
            });
        }

        @JavascriptInterface
        public void shareCsv(String fileName, String content) {
            runOnUiThread(() -> {
                try {
                    java.io.File f = new java.io.File(CsvProvider.dir(MainActivity.this), fileName);
                    lastCsvName = fileName;
                    try (java.io.OutputStreamWriter w = new java.io.OutputStreamWriter(
                            new java.io.FileOutputStream(f), java.nio.charset.StandardCharsets.UTF_8)) {
                        w.write('\uFEFF');
                        w.write(content);
                    }
                    Uri uri = Uri.parse("content://" + getPackageName() + ".csv/" + f.getName());
                    Intent send = new Intent(Intent.ACTION_SEND);
                    send.setType("text/csv");
                    send.putExtra(Intent.EXTRA_STREAM, uri);
                    send.putExtra(Intent.EXTRA_SUBJECT, fileName);
                    send.setClipData(ClipData.newRawUri(fileName, uri));
                    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(send, "Trimite fisierul CSV"));
                } catch (Exception e) {
                    say("Eroare CSV: " + e.getMessage());
                }
            });
        }

        /** Primeste lista de useri de adaugat in portal si deschide portalul. */
        @JavascriptInterface
        public void toPortal(String json) {
            runOnUiThread(() -> {
                try { coada = new JSONArray(json); } catch (Exception e) { coada = new JSONArray(); }
                idx = 0;
                show(true);
                updateBar();
            });
        }

        @JavascriptInterface
        public void openPortal() {
            runOnUiThread(() -> show(true));
        }
    }

    @Override
    public void onBackPressed() {
        if (onPortal && portal.canGoBack()) { portal.goBack(); return; }
        if (onPortal) { show(false); return; }
        web.evaluateJavascript("window.back && back()", v -> {
            if (!"true".equals(v)) MainActivity.super.onBackPressed();
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        CookieManager.getInstance().flush();
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
