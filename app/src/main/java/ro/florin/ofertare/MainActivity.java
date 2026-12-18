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

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Doua taburi:
 *  - B2B: platforma Telesystem intr-un browser inclus (sesiunea ramane salvata)
 *  - Oferta: pagina locala de ofertare (assets/oferta.html), cu PDF prin Print
 * Butonul "+ In oferta" din tabul B2B preia textul selectat (denumire / cod / pret).
 */
public class MainActivity extends Activity {

    private static final String B2B_URL = "https://b2b.telesystem.ro";

    private WebView b2b;
    private WebView oferta;
    private Button tabB2b, tabOferta, addBtn;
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
        tabs.addView(tabB2b, new LinearLayout.LayoutParams(0, dp(48), 1));
        tabs.addView(tabOferta, new LinearLayout.LayoutParams(0, dp(48), 1));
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

        tabB2b.setOnClickListener(v -> show(true));
        tabOferta.setOnClickListener(v -> show(false));
        show(true);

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

    private void show(boolean b2bTab) {
        showingB2b = b2bTab;
        b2b.setVisibility(b2bTab ? View.VISIBLE : View.GONE);
        oferta.setVisibility(b2bTab ? View.GONE : View.VISIBLE);
        addBtn.setVisibility(b2bTab ? View.VISIBLE : View.GONE);
        tabB2b.setBackgroundColor(b2bTab ? Color.parseColor("#DC2626") : Color.TRANSPARENT);
        tabOferta.setBackgroundColor(b2bTab ? Color.TRANSPARENT : Color.parseColor("#DC2626"));
        if (!b2bTab) oferta.evaluateJavascript("window.render && render()", null);
    }

    /** Ia textul selectat pe pagina B2B si deschide fereastra de adaugare. */
    private void grabSelection() {
        b2b.evaluateJavascript("(window.getSelection()||'').toString()", value -> {
            String sel = "";
            try {
                if (value != null && !value.equals("null")) {
                    sel = new org.json.JSONArray("[" + value + "]").getString(0);
                }
            } catch (Exception ignored) { }
            openAddDialog(sel.trim());
        });
    }

    private void openAddDialog(String selection) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);

        EditText cod = field(box, "Cod produs", InputType.TYPE_CLASS_TEXT);
        EditText den = field(box, "Denumire", InputType.TYPE_CLASS_TEXT);
        EditText pret = field(box, "Pret achizitie fara TVA (lei)",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText cant = field(box, "Cantitate", InputType.TYPE_CLASS_NUMBER);
        cant.setText("1");

        if (!selection.isEmpty()) {
            String firstLine = selection.split("\\n")[0].trim();
            den.setText(firstLine.length() > 120 ? firstLine.substring(0, 120) : firstLine);
            String p = findPrice(selection);
            if (p != null) pret.setText(p);
            String c = findCode(selection);
            if (c != null) cod.setText(c);
        } else {
            Toast.makeText(this,
                    "Sfat: selecteaza intai textul produsului (denumire + pret), apoi apasa butonul.",
                    Toast.LENGTH_LONG).show();
        }

        new AlertDialog.Builder(this)
                .setTitle("Adauga in oferta")
                .setView(box)
                .setPositiveButton("Adauga", (d, w) -> {
                    try {
                        JSONObject o = new JSONObject();
                        o.put("cod", cod.getText().toString().trim());
                        o.put("denumire", den.getText().toString().trim());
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

    /** Cauta un pret de forma 1.234,56 / 1234.56 / 179 lei in textul selectat. */
    private static String findPrice(String s) {
        Matcher m = Pattern.compile("(\\d{1,3}(?:[.\\s]\\d{3})*(?:[.,]\\d{1,2})?|\\d+(?:[.,]\\d{1,2})?)\\s*(?:lei|ron|RON|Lei)")
                .matcher(s);
        String last = null;
        while (m.find()) last = m.group(1);
        if (last == null) return null;
        return String.valueOf(parseNum(last));
    }

    /** Cauta un cod de produs (ex. "Cod produs: IPC2122LB" sau un cuvant cu litere+cifre). */
    private static String findCode(String s) {
        Matcher m = Pattern.compile("(?i)cod(?:\\s*produs)?\\s*[:#]?\\s*([A-Z0-9][A-Z0-9\\-./]{3,})").matcher(s);
        if (m.find()) return m.group(1);
        return null;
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
        public void openB2b() {
            runOnUiThread(() -> show(true));
        }
    }

    @Override
    public void onBackPressed() {
        if (showingB2b && b2b.canGoBack()) {
            b2b.goBack();
        } else if (!showingB2b) {
            show(true);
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
