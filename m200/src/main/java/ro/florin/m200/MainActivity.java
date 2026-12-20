package ro.florin.m200;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

/**
 * M200 Useri: pagina locala (assets/index.html) care compune comenzile SMS pentru
 * Motorline M200 si le deschide in aplicatia de mesaje, gata de trimis.
 */
public class MainActivity extends Activity {

    private WebView web;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient());
        web.addJavascriptInterface(new Bridge(), "Android");
        web.loadUrl("file:///android_asset/index.html");
        setContentView(web);
    }

    private class Bridge {
        /** Deschide aplicatia de mesaje cu destinatarul si textul completate. */
        @JavascriptInterface
        public void sms(String number, String body) {
            runOnUiThread(() -> {
                try {
                    Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number)));
                    i.putExtra("sms_body", body);
                    startActivity(i);
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Nu am gasit aplicatia de mesaje.", Toast.LENGTH_LONG).show();
                }
            });
        }

        /** Salveaza un CSV si deschide meniul de trimitere (email, WhatsApp, Drive...). */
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
                    send.setClipData(android.content.ClipData.newRawUri(fileName, uri));
                    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(send, "Trimite fisierul CSV"));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Eroare CSV: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            });
        }

        @JavascriptInterface
        public void openPortal() {
            runOnUiThread(() -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://portal.motorline.pt/"))));
        }
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("window.back && back()", v -> {
            if (!"true".equals(v)) MainActivity.super.onBackPressed();
        });
    }
}
