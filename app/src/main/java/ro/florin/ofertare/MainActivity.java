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

    private static final String[] FURNIZOR_URL = {"https://b2b.telesystem.ro", "https://www.spy-shop.ro"};
    private static final String[] FURNIZOR_NUME = {"Telesystem", "Spy Shop"};

    private WebView b2b;            // furnizorul afisat acum
    private final WebView[] furnizori = new WebView[2];
    private int furnizorCur = 0;
    private WebView oferta;
    private FrameLayout content;
    private Button micBtn;
    private LinearLayout searchBar;
    private EditText searchInput;
    private int pendingQty = 0;
    private static final int REQ_VOICE = 7;
    private Button tabB2b, tabSpy, tabOferta, tabFirma, addBtn;
    private boolean showingB2b = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        WebView.enableSlowWholeDocumentDraw();
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        // Bara de sus cu taburi
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setBackgroundColor(Color.parseColor("#1F2937"));
        tabB2b = makeTab("Telesystem");
        tabSpy = makeTab("Spy Shop");
        tabOferta = makeTab("Oferta");
        tabFirma = makeTab("Firma");
        tabs.addView(tabB2b, new LinearLayout.LayoutParams(0, dp(48), 1));
        tabs.addView(tabSpy, new LinearLayout.LayoutParams(0, dp(48), 1));
        tabs.addView(tabOferta, new LinearLayout.LayoutParams(0, dp(48), 1));
        tabs.addView(tabFirma, new LinearLayout.LayoutParams(0, dp(48), 1));
        root.addView(tabs);

        // Bara de cautare (doar pe taburile furnizorilor)
        searchBar = new LinearLayout(this);
        searchBar.setOrientation(LinearLayout.HORIZONTAL);
        searchBar.setBackgroundColor(Color.parseColor("#F3F4F6"));
        searchBar.setPadding(dp(6), dp(4), dp(6), dp(4));
        searchInput = new EditText(this);
        searchInput.setSingleLine(true);
        searchInput.setHint("Cauta produs sau comanda (ex: adauga 2)");
        searchInput.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        searchInput.setBackgroundColor(Color.WHITE);
        searchInput.setPadding(dp(10), 0, dp(10), 0);
        searchBar.addView(searchInput, new LinearLayout.LayoutParams(0, dp(44), 1));
        Button go = new Button(this);
        go.setText("Cauta");
        go.setAllCaps(false);
        go.setTextColor(Color.WHITE);
        go.setBackgroundColor(Color.parseColor("#DC2626"));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(44));
        glp.setMargins(dp(6), 0, 0, 0);
        searchBar.addView(go, glp);
        Button link = new Button(this);
        link.setText("\uD83D\uDD17");
        link.setBackgroundColor(Color.TRANSPARENT);
        searchBar.addView(link, new LinearLayout.LayoutParams(dp(44), dp(44)));
        // bara de cautare a fost scoasa (nu se mai adauga pe ecran)
        go.setOnClickListener(v -> barSubmit());
        searchInput.setOnEditorActionListener((v, id, ev) -> { barSubmit(); return true; });
        link.setOnClickListener(v -> {
            String u = b2b.getUrl();
            android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("adresa", u));
            say("Adresa paginii a fost copiata: " + u);
        });

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        // Browserul B2B
        CookieManager.getInstance().setAcceptCookie(true);
        for (int i = 0; i < furnizori.length; i++) {
            WebView w = new WebView(this);
            setupWebView(w);
            CookieManager.getInstance().setAcceptThirdPartyCookies(w, true);
            if (i == 0) w.loadUrl(FURNIZOR_URL[i]);   // ceilalti furnizori se incarca la prima deschidere
            content.addView(w);
            furnizori[i] = w;
        }
        b2b = furnizori[0];
        CookieManager.getInstance().setAcceptCookie(true);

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

        // Butonul de comenzi vocale (stanga jos, pe toate taburile)
        Button mic = new Button(this);
        mic.setText("\uD83C\uDFA4 Voce");
        mic.setAllCaps(false);
        mic.setTextColor(Color.WHITE);
        mic.setBackgroundColor(Color.parseColor("#1D4ED8"));
        FrameLayout.LayoutParams mlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(48), Gravity.BOTTOM | Gravity.START);
        mlp.setMargins(dp(16), 0, 0, dp(16));
        // butonul de voce a fost scos (nu se mai adauga pe ecran)
        micBtn = mic;
        mic.setOnClickListener(v -> startVoice());

        tabB2b.setOnClickListener(v -> show(0));
        tabSpy.setOnClickListener(v -> show(1));
        tabOferta.setOnClickListener(v -> show(2));
        tabFirma.setOnClickListener(v -> show(3));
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
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setMediaPlaybackRequiresUserGesture(true);
        w.setWebViewClient(new FastClient());
        w.setWebChromeClient(new WebChromeClient());
    }

    /** Domenii de urmarire / reclame: nu le mai incarcam, ca paginile sa se deschida mai repede. */
    private static final String[] BLOCAT = {
            "google-analytics.com", "googletagmanager.com", "googleadservices.com", "doubleclick.net",
            "googlesyndication.com", "facebook.net", "connect.facebook", "facebook.com/tr", "hotjar.com",
            "clarity.ms", "tiktok.com", "analytics.tiktok", "snap.licdn", "ads.linkedin", "criteo",
            "smartlook", "mouseflow", "yandex.ru/metrika", "mc.yandex", "onesignal.com", "pushengage",
            "tawk.to", "livechatinc", "zopim", "smartsupp", "crisp.chat", "trustpilot", "adform"
    };

    private static class FastClient extends WebViewClient {
        @Override
        public android.webkit.WebResourceResponse shouldInterceptRequest(WebView view, android.webkit.WebResourceRequest req) {
            String u = req.getUrl().toString().toLowerCase(java.util.Locale.ROOT);
            for (String b : BLOCAT) {
                if (u.contains(b)) {
                    return new android.webkit.WebResourceResponse("text/plain", "utf-8",
                            new java.io.ByteArrayInputStream(new byte[0]));
                }
            }
            return null;
        }
    }

    /** 0 = Telesystem, 1 = Spy Shop, 2 = Oferta, 3 = Firma */
    private void show(int tab) {
        showingB2b = tab <= 1;
        if (false && searchBar != null) { searchBar.setVisibility(tab <= 1 ? View.VISIBLE : View.GONE); if (tab <= 1) searchInput.setHint("Cauta la " + FURNIZOR_NUME[tab] + " sau comanda (ex: adauga 2)"); }
        if (showingB2b) {
            furnizorCur = tab; b2b = furnizori[tab];
            if (b2b.getUrl() == null) b2b.loadUrl(FURNIZOR_URL[tab]);   // prima deschidere
        }
        for (int i = 0; i < furnizori.length; i++) {
            boolean activ = showingB2b && i == tab;
            if (android.os.Build.VERSION.SDK_INT >= 26) furnizori[i].setRendererPriorityPolicy(activ ? WebView.RENDERER_PRIORITY_IMPORTANT : WebView.RENDERER_PRIORITY_WAIVED, true);
            furnizori[i].getSettings().setOffscreenPreRaster(activ);
            if (activ) furnizori[i].onResume(); else if (i != tab) furnizori[i].onPause();
        }
        for (int i = 0; i < furnizori.length; i++)
            furnizori[i].setVisibility(showingB2b && i == tab ? View.VISIBLE : View.GONE);
        oferta.setVisibility(showingB2b ? View.GONE : View.VISIBLE);
        addBtn.setVisibility(showingB2b ? View.VISIBLE : View.GONE);
        addBtn.bringToFront();

        int red = Color.parseColor("#DC2626");
        tabB2b.setBackgroundColor(tab == 0 ? red : Color.TRANSPARENT);
        tabSpy.setBackgroundColor(tab == 1 ? red : Color.TRANSPARENT);
        tabOferta.setBackgroundColor(tab == 2 ? red : Color.TRANSPARENT);
        tabFirma.setBackgroundColor(tab == 3 ? red : Color.TRANSPARENT);
        if (tab == 2) oferta.evaluateJavascript("window.showSection && showSection('oferta')", null);
        if (tab == 3) oferta.evaluateJavascript("window.showSection && showSection('firma')", null);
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
        cant.setText(pendingQty > 0 ? String.valueOf(pendingQty) : "1");
        pendingQty = 0;

        new AlertDialog.Builder(this)
                .setTitle("Adauga in oferta – " + FURNIZOR_NUME[furnizorCur])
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
                        o.put("furnizor", FURNIZOR_NUME[furnizorCur]);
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
        public void sharePdf(String html, String fileName) {
            runOnUiThread(() -> makeAndSharePdf(html, fileName));
        }

        @JavascriptInterface
        public void showFirma() {
            runOnUiThread(() -> show(3));
        }

        @JavascriptInterface
        public void openB2b() {
            runOnUiThread(() -> show(furnizorCur));
        }
    }

    /**
     * Randeaza oferta (A4, 794 px latime CSS) intr-un WebView ascuns,
     * o deseneaza in pagini PDF A4 si deschide meniul "Trimite" (WhatsApp, email...).
     */
    private void makeAndSharePdf(String html, String fileName) {
        Toast.makeText(this, "Generez PDF-ul...", Toast.LENGTH_SHORT).show();
        final float density = getResources().getDisplayMetrics().density;
        final int widthPx = Math.round(794 * density);
        final WebView w = new WebView(this);
        WebSettings s = w.getSettings();
        s.setAllowFileAccess(true);
        s.setUseWideViewPort(false);
        s.setLoadWithOverviewMode(false);
        s.setTextZoom(100);
        w.setBackgroundColor(Color.WHITE);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(widthPx, Math.round(1123 * density));
        content.addView(w, 0, lp);   // sub celelalte ecrane, nu se vede
        w.setWebViewClient(new WebViewClient() {
            boolean done = false;
            @Override
            public void onPageFinished(WebView view, String url) {
                if (done) return;
                done = true;
                view.postDelayed(() -> {
                    int hPx = Math.max(Math.round(1123 * density), Math.round(view.getContentHeight() * density) + 4);
                    FrameLayout.LayoutParams l2 = new FrameLayout.LayoutParams(widthPx, hPx);
                    view.setLayoutParams(l2);
                    view.postDelayed(() -> writePdf(view, widthPx, hPx, density, fileName), 500);
                }, 700);
            }
        });
        w.loadDataWithBaseURL("file:///android_asset/", html, "text/html", "UTF-8", null);
    }

    private void writePdf(WebView w, int widthPx, int heightPx, float density, String fileName) {
        try {
            if (w.getWidth() != widthPx || w.getHeight() != heightPx) {
                w.measure(View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY));
                w.layout(0, 0, widthPx, heightPx);
            }
            android.graphics.pdf.PdfDocument doc = new android.graphics.pdf.PdfDocument();
            int pageW = 595, pageH = 842;               // A4 in puncte
            float scale = pageW / (float) widthPx;
            int pagePx = Math.round(pageH / scale);
            // ultima bucata goala nu face pagina noua
            int contentPx = Math.round(w.getContentHeight() * density);
            int total = Math.max(1, (int) Math.ceil(Math.max(contentPx - 8, 1) / (double) pagePx));
            for (int i = 0; i < total; i++) {
                android.graphics.pdf.PdfDocument.Page page = doc.startPage(
                        new android.graphics.pdf.PdfDocument.PageInfo.Builder(pageW, pageH, i + 1).create());
                android.graphics.Canvas c = page.getCanvas();
                c.drawColor(Color.WHITE);
                c.scale(scale, scale);
                c.translate(0, -i * pagePx);
                c.clipRect(0, i * pagePx, widthPx, (i + 1) * pagePx);
                w.draw(c);
                doc.finishPage(page);
            }
            java.io.File f = new java.io.File(PdfProvider.dir(this), safeName(fileName) + ".pdf");
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(f)) {
                doc.writeTo(out);
            }
            doc.close();
            content.removeView(w);
            w.destroy();

            android.net.Uri uri = android.net.Uri.parse("content://" + getPackageName() + ".pdf/" + f.getName());
            android.content.Intent send = new android.content.Intent(android.content.Intent.ACTION_SEND);
            send.setType("application/pdf");
            send.putExtra(android.content.Intent.EXTRA_STREAM, uri);
            send.putExtra(android.content.Intent.EXTRA_SUBJECT, fileName);
            send.setClipData(android.content.ClipData.newRawUri(fileName, uri));
            send.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(android.content.Intent.createChooser(send, "Trimite oferta"));
        } catch (Exception e) {
            content.removeView(w);
            Toast.makeText(this, "Nu am putut face PDF-ul: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private static String safeName(String s) {
        String t = (s == null ? "" : s).replaceAll("[^\\p{L}\\p{N} _.-]", " ").replaceAll("\\s+", " ").trim();
        if (t.isEmpty()) t = "Oferta";
        return t.length() > 80 ? t.substring(0, 80) : t;
    }

    // ---------------- Comenzi vocale ----------------
    private void startVoice() {
        android.content.Intent i = new android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "ro-RO");
        i.putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT,
                "Ex: cauta MC50 la Spy Shop · adauga 2 bucati · manopera 500 · client Popescu · trimite oferta");
        try {
            startActivityForResult(i, REQ_VOICE);
        } catch (Exception e) {
            Toast.makeText(this, "Telefonul nu are recunoastere vocala (instaleaza aplicatia Google).", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int req, int res, android.content.Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_VOICE || res != RESULT_OK || data == null) return;
        java.util.ArrayList<String> r = data.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS);
        if (r == null || r.isEmpty()) { say("Nu am primit nimic de la recunoasterea vocala."); return; }
        // alegem prima varianta auzita care seamana cu o comanda
        String ales = r.get(0);
        for (String v : r) { if (norm(v).matches("^(cauta|cauti|gaseste|arata|adauga|manopera|client|trimite|salveaza).*")) { ales = v; break; } }
        Toast.makeText(this, "Am auzit: " + ales, Toast.LENGTH_SHORT).show();
        runCommand(ales);
    }

    private static String norm(String s) {
        String n = java.text.Normalizer.normalize(s.toLowerCase(java.util.Locale.ROOT), java.text.Normalizer.Form.NFD);
        return n.replaceAll("\\p{M}", "").replaceAll("[.,!?;:\"']", " ").replaceAll("\\s+", " ").trim();
    }

    private static final String[] NUMERE = {"zero", "unu|una|un", "doi|doua", "trei", "patru", "cinci", "sase", "sapte", "opt", "noua", "zece"};

    private static double numar(String t) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+(?:[.,]\\d+)?)").matcher(t.replace(" ", " "));
        if (m.find()) return parseNum(m.group(1));
        for (int i = NUMERE.length - 1; i >= 0; i--)
            if (java.util.regex.Pattern.compile("\\b(" + NUMERE[i] + ")\\b").matcher(t).find()) return i;
        return -1;
    }

    private static String safeGroup(java.util.regex.Matcher m, int g) {
        try { return m.group(g); } catch (Exception e) { return null; }
    }

    private void js(String code) { oferta.evaluateJavascript(code, null); }

    private void say(String msg) { Toast.makeText(this, msg, Toast.LENGTH_LONG).show(); }

    /** Interpreteaza fraza dictata. */
    private void runCommand(String spoken) {
        String t = norm(spoken);
        String orig = spoken.trim();
        java.util.regex.Matcher m;

        // cauta X [la telesystem / spy shop]
        m = java.util.regex.Pattern.compile("^(?:cauta|cauti|cata|gaseste|search|arata(?:-mi| mi)?|vreau)\\s+(?:produsul\\s+)?(.+?)(?:\\s+(?:la|pe|in|de la|din)\\s+(telesystem|tele system|tele sistem|telesistem|spy ?shop|spai ?sop|spy|spai ?shop))?$").matcher(t);
        java.util.regex.Matcher m2 = java.util.regex.Pattern.compile("^(.+?)\\s+(?:la|pe|de la|din)\\s+(telesystem|tele system|tele sistem|telesistem|spy ?shop|spai ?sop|spy|spai ?shop)$").matcher(t);
        boolean gasit = m.find();
        if (!gasit && m2.find()) { m = m2; gasit = true; }
        if (gasit && safeGroup(m, 1) != null && !safeGroup(m, 1).trim().isEmpty()) {
            String q = safeGroup(m, 1).trim();
            String f = safeGroup(m, 2);
            int furn = f == null ? (showingB2b ? furnizorCur : 0) : (f.contains("tele") ? 0 : 1);
            show(furn);
            if (furn == 1) {
                try {
                    furnizori[1].loadUrl("https://www.spy-shop.ro/catalogsearch/result/?q=" + java.net.URLEncoder.encode(q, "UTF-8"));
                } catch (Exception ignored) { }
            } else {
                searchTelesystem(q);
            }
            say("Caut \"" + q + "\" la " + FURNIZOR_NUME[furn]);
            return;
        }

        // adauga [in oferta] [N bucati]
        if (t.matches("^(adauga|adaug|pune).*")) {
            double n = numar(t);
            pendingQty = n > 0 ? (int) Math.round(n) : 0;
            if (!showingB2b) show(furnizorCur);
            grabSelection();
            return;
        }

        // manopera N
        if (t.startsWith("manopera")) {
            double n = numar(t);
            if (n < 0) { say("Spune si suma, ex: manopera 500"); return; }
            js("voiceSet('m_val'," + n + ")");
            show(2);
            say("Manopera: " + n + " lei fara TVA");
            return;
        }

        // adaos N
        if (t.startsWith("adaos")) {
            double n = numar(t);
            if (n < 0) { say("Spune si procentul, ex: adaos 25"); return; }
            js("voiceSet('g_adaos'," + n + ")");
            say("Adaos implicit: " + n + "%");
            return;
        }

        // client / titlu / adresa + text
        String[][] campuri = {{"client", "c_nume"}, {"titlu", "c_titlu"}, {"adresa", "c_adresa"}, {"locatie", "c_adresa"}};
        for (String[] c : campuri) {
            if (t.startsWith(c[0] + " ")) {
                String val = orig.substring(Math.min(orig.length(), c[0].length())).replaceFirst("^[\\s:]+", "");
                js("voiceSet('" + c[1] + "'," + JSONObject.quote(val) + ")");
                show(2);
                say(c[0] + ": " + val);
                return;
            }
        }

        // firma cctv / ceramiche
        if (t.startsWith("firma")) {
            if (t.contains("cctv") || t.contains("brasov")) js("voiceFirma('cctv')");
            else if (t.contains("ceramic") || t.contains("3d")) js("voiceFirma('ceramiche')");
            show(2);
            return;
        }

        if (t.contains("trimite")) { show(2); js("sharePdf()"); return; }
        if (t.contains("previzualiz") || t.contains("preview")) { show(2); js("preview()"); return; }
        if (t.startsWith("salveaza")) { show(2); js("saveOffer()"); return; }
        if (t.contains("oferta noua")) { show(2); js("newOffer()"); return; }
        if (t.contains("spy") || t.contains("spai")) { show(1); return; }
        if (t.contains("telesystem") || t.contains("tele system")) { show(0); return; }
        if (t.contains("oferta")) { show(2); return; }
        if (t.contains("firma")) { show(3); return; }

        say("Nu am inteles: \"" + orig + "\"");
    }

    /** Bara de cautare: daca textul incepe cu o comanda o executa, altfel cauta la furnizorul afisat. */
    private void barSubmit() {
        String txt = searchInput.getText().toString().trim();
        if (txt.isEmpty()) return;
        android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(searchInput.getWindowToken(), 0);
        String t = norm(txt);
        if (t.matches("^(cauta|adauga|adaug|pune|manopera|adaos|client|titlu|adresa|locatie|firma|trimite|salveaza|previzualiz|oferta noua).*")
                || t.matches(".*\\s(la|de la|din)\\s(telesystem|spy ?shop|spai ?shop)$")) {
            runCommand(txt);
            if (!t.startsWith("adauga")) searchInput.setText("");
            return;
        }
        runCommand("cauta " + txt + " la " + FURNIZOR_NUME[showingB2b ? furnizorCur : 0]);
    }

    /** Telesystem B2B: scriem in casuta lor de cautare; daca nu o gasim, deschidem pagina de cautare. */
    private void searchTelesystem(String q) {
        WebView w = furnizori[0];
        String js = readAsset("search.js");
        w.evaluateJavascript("window.__q=" + JSONObject.quote(q) + ";" + js, res -> {
            if (res == null || res.contains("nu")) {
                try {
                    w.loadUrl("https://b2b.telesystem.ro/cautare?search=" + java.net.URLEncoder.encode(q, "UTF-8"));
                } catch (Exception ignored) { }
            }
        });
    }

    private String readAsset(String name) {
        try (java.io.InputStream in = getAssets().open(name)) {
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096]; int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            return bo.toString("UTF-8");
        } catch (Exception e) { return ""; }
    }

    private void searchOnPage(WebView w, String q) {
        try (java.io.InputStream in = getAssets().open("search.js")) {
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096]; int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            w.evaluateJavascript("window.__q=" + JSONObject.quote(q) + ";" + bo.toString("UTF-8"), null);
        } catch (Exception e) {
            say("Nu am putut cauta: " + e.getMessage());
        }
    }

    @Override
    public void onBackPressed() {
        if (showingB2b && b2b.canGoBack()) {
            b2b.goBack();
        } else if (!showingB2b) {
            show(furnizorCur);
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
