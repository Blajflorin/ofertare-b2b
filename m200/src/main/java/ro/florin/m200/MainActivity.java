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
    private LinearLayout portalBar;
    private TextView barText;
    private Button tabPortal, tabUseri;
    private boolean onPortal = false;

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
        portal.setWebChromeClient(new WebChromeClient());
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
        show(false);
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
                + "\nApasa in campul din portal, apoi pe Nume / Numar");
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
