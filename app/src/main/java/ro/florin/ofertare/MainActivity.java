package ro.florin.ofertare;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.os.Bundle;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintManager;
import android.text.InputType;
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
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;


/**
 * Doua taburi:
 *  - B2B: platforma Telesystem intr-un browser inclus (sesiunea ramane salvata)
 *  - Oferta: pagina locala de ofertare (assets/oferta.html), cu PDF prin Print
 * Butonul "+ In oferta" citeste produsul de pe pagina deschisa (denumire, cod, descriere, pret fara TVA).
 */
public class MainActivity extends Activity {

    private static final String B2B_URL = "https://b2b.telesystem.ro";

    private WebView b2b;
    private WebView oferta;
    private Button tabB2b, tabOferta, tabFirma, addBtn;
    private boolean showingB2b = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        // Bara de sus cu taburi
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setBackgroundColor(Color.parseColor("#1F2937"));
        tabB2b = makeTab("B2B Telesystem");
        tabOferta = makeTab("Oferta");
        tabFirma = makeTab("Firma");
        tabs.addView(tabB2b, new LinearLayout.LayoutParams(0, dp(48), 1));
        tabs.addView(tabOferta, new LinearLayout.LayoutParams(0, dp(48), 1));
        tabs.addView(tabFirma, new LinearLayout.LayoutParams(0, dp(48), 1));
        root.addView(tabs);

        FrameLayout content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        // Browserul B2B
        b2b = new WebView(this);
        setupWebView(b2b);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(b2b, true);
        b2b.loadUrl(B2B_URL);
        content.addView(b2b);

        // Pagina de oferta
        oferta = new WebView(this);
        setupWebView(oferta);
        oferta.getSettings().setAllowFileAccess(true);
        oferta.addJavascriptInterface(new OfertaBridge(), "Android");
        oferta.loadUrl("file:///android_asset/oferta.html");
        oferta.setVisibility(View.GONE);
        content.addView(oferta);

        // Butonul plutitor "+ In oferta"
        addBtn = new Button(this);
        addBtn.setText("+ In oferta");
        addBtn.setTextColor(Color.WHITE);
        addBtn.setAllCaps(false);
        addBtn.setBackgroundColor(Color.parseColor("#DC2626"));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(48), Gravity.BOTTOM | Gravity.END);
        lp.setMargins(0, 0, dp(16), dp(16));
        content.addView(addBtn, lp);
        addBtn.setOnClickListener(v -> grabSelection());

        tabB2b.setOnClickListener(v -> show(0));
        tabOferta.setOnClickListener(v -> show(1));
        tabFirma.setOnClickListener(v -> show(2));
        show(0);

        setContentView(root);
    }

    private Button makeTab(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(Color.TRANSPARENT);
        return b;
    }

    private void setupWebView(WebView w) {
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        w.setWebViewClient(new WebViewClient());
        w.setWebChromeClient(new WebChromeClient());
    }

    /** 0 = B2B, 1 = Oferta, 2 = Firma */
    private void show(int tab) {
        showingB2b = tab == 0;
        b2b.setVisibility(tab == 0 ? View.VISIBLE : View.GONE);
        oferta.setVisibility(tab == 0 ? View.GONE : View.VISIBLE);
        addBtn.setVisibility(tab == 0 ? View.VISIBLE : View.GONE);
        int red = Color.parseColor("#DC2626");
        tabB2b.setBackgroundColor(tab == 0 ? red : Color.TRANSPARENT);
        tabOferta.setBackgroundColor(tab == 1 ? red : Color.TRANSPARENT);
        tabFirma.setBackgroundColor(tab == 2 ? red : Color.TRANSPARENT);
        if (tab == 1) oferta.evaluateJavascript("window.showSection && showSection('oferta')", null);
        if (tab == 2) oferta.evaluateJavascript("window.showSection && showSection('firma')", null);
    }

    /** Citeste produsul de pe pagina B2B deschisa (assets/extract.js). */
    private void grabSelection() {
        Toast.makeText(this, "Citesc produsul de pe pagina...", Toast.LENGTH_SHORT).show();
        String js;
        try (java.io.InputStream in = getAssets().open("extract.js")) {
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096]; int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            js = bo.toString("UTF-8");
        } catch (Exception e) {
            Toast.makeText(this, "Eroare extract.js", Toast.LENGTH_LONG).show();
            return;
        }
        b2b.evaluateJavascript(js, value -> {
            JSONObject p = new JSONObject();
            try {
                if (value != null && !value.equals("null")) {
                    String json = new org.json.JSONArray("[" + value + "]").getString(0);
                    p = new JSONObject(json);
                }
            } catch (Exception e) {
                Toast.makeText(this, "Nu am putut citi pagina, completeaza manual.", Toast.LENGTH_LONG).show();
            }
            openAddDialog(p);
        });
    }

    private void openAddDialog(JSONObject p) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.addView(box);

        EditText den = field(box, "Denumire", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        EditText cod = field(box, "Cod produs", InputType.TYPE_CLASS_TEXT);
        EditText desc = field(box, "Descriere scurta", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        String sursa = p.optString("pretSursa", "");
        EditText pret = field(box, "Pret achizitie fara TVA (lei)" + (sursa.isEmpty() ? "" : " – " + sursa),
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText cant = field(box, "Cantitate", InputType.TYPE_CLASS_NUMBER);
        android.widget.CheckBox cuPoza = new android.widget.CheckBox(this);
        cuPoza.setText("Pune poza produsului in oferta");
        boolean arePoza = !p.optString("poza", "").isEmpty();
        cuPoza.setChecked(arePoza);
        cuPoza.setEnabled(arePoza);
        if (!arePoza) cuPoza.setText("Nu am gasit poza pe pagina");
        box.addView(cuPoza);

        den.setText(p.optString("denumire", ""));
        cod.setText(p.optString("cod", ""));
        desc.setText(p.optString("descriere", ""));
        double pv = p.optDouble("pretFaraTva", 0);
        if (pv > 0) pret.setText(String.valueOf(pv));
        cant.setText("1");

        new AlertDialog.Builder(this)
                .setTitle("Adauga in oferta")
                .setView(sv)
                .setPositiveButton("Adauga", (d, w) -> {
                    try {
                        JSONObject o = new JSONObject();
                        o.put("cod", cod.getText().toString().trim());
                        o.put("denumire", den.getText().toString().trim());
                        o.put("descriere", desc.getText().toString().trim());
                        if (cuPoza.isChecked()) o.put("poza", p.optString("poza", ""));
                        o.put("achizitie", parseNum(pret.getText().toString()));
                        o.put("cant", Math.max(1, parseNum(cant.getText().toString())));
                        oferta.evaluateJavascript("addItem(" + o + ")", null);
                        Toast.makeText(this, "Adaugat in oferta", Toast.LENGTH_SHORT).show();
                    } catch (Exception e) {
                        Toast.makeText(this, "Eroare: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Renunta", null)
                .show();
    }

    private EditText field(LinearLayout box, String label, int type) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setPadding(0, dp(8), 0, 0);
        box.addView(t);
        EditText e = new EditText(this);
        e.setInputType(type);
        box.addView(e);
        return e;
    }

    static double parseNum(String s) {
        if (s == null) return 0;
        String t = s.replace("lei", "").replace("RON", "").replace(" ", "").trim();
        if (t.contains(",") && t.contains(".")) {
            t = t.replace(".", "").replace(",", ".");   // 1.234,56
        } else if (t.contains(",")) {
            t = t.replace(",", ".");                     // 123,45
        }
        try { return Double.parseDouble(t); } catch (Exception e) { return 0; }
    }

    /** Functii apelate din oferta.html */
    private class OfertaBridge {
        @JavascriptInterface
        public void printPdf(String jobName) {
            runOnUiThread(() -> {
                PrintManager pm = (PrintManager) getSystemService(PRINT_SERVICE);
                PrintDocumentAdapter adapter = oferta.createPrintDocumentAdapter(jobName);
                pm.print(jobName, adapter, new PrintAttributes.Builder()
                        .setMediaSize(PrintAttributes.MediaSize.ISO_A4).build());
            });
        }

        @JavascriptInterface
        public void showFirma() {
            runOnUiThread(() -> show(2));
        }

        @JavascriptInterface
        public void openB2b() {
            runOnUiThread(() -> show(0));
        }
    }

    @Override
    public void onBackPressed() {
        if (showingB2b && b2b.canGoBack()) {
            b2b.goBack();
        } else if (!showingB2b) {
            show(0);
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        CookieManager.getInstance().flush();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
