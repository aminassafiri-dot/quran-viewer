package com.amin.quranreader;

import android.app.Activity;
import android.os.Bundle;
import android.content.SharedPreferences;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import androidx.webkit.WebViewAssetLoader;
import androidx.webkit.WebViewClientCompat;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    // HTML-only updates: edit app/src/main/assets/index.html in the main branch.
    // IMPORTANT: Anyone who can modify this repository file can run code with
    // access to the app's native storage bridge. Secure your GitHub account.
    private static final String UPDATE_URL =
        "https://raw.githubusercontent.com/aminassafiri-dot/quran-viewer/main/app/src/main/assets/index.html";
    private static final String HOME = "https://appassets.androidplatform.net/assets/index.html";
    private static final int MAX_HTML_BYTES = 512 * 1024;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private WebView web;
    private File cachedHtml;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        cachedHtml = new File(getFilesDir(), "reader-updated.html");
        web = new WebView(this);
        // Hide Android's native scrollbars; HTML draws its own reading-progress indicator.
        web.setVerticalScrollBarEnabled(false);
        web.setHorizontalScrollBarEnabled(false);
        setContentView(web);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        web.setWebChromeClient(new WebChromeClient());

        // The cached HTML and bundled PDF/scripts are served from ONE trusted
        // local HTTPS origin, preserving relative resource paths and offline use.
        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", path -> {
                if ("index.html".equals(path) && cachedHtml.isFile()) {
                    try {
                        return new WebResourceResponse("text/html", "UTF-8",
                            new FileInputStream(cachedHtml));
                    } catch (Exception ignored) { /* fall back to bundled HTML */ }
                }
                try {
                    String mime = "text/html";
                    if (path.endsWith(".js")) mime = "text/javascript";
                    else if (path.endsWith(".pdf")) mime = "application/pdf";
                    else if (path.endsWith(".png")) mime = "image/png";
                    else if (path.endsWith(".webmanifest")) mime = "application/manifest+json";
                    return new WebResourceResponse(mime, null,
                        getAssets().open(path));
                } catch (Exception e) { return null; }
            }).build();
        web.setWebViewClient(new WebViewClientCompat() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return loader.shouldInterceptRequest(request.getUrl());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return !"appassets.androidplatform.net".equals(request.getUrl().getHost());
            }
        });
        web.addJavascriptInterface(new Store(), "QuranNative");
        // Load instantly offline, then fetch the latest HTML in the background.
        web.loadUrl(HOME);
        executor.execute(this::downloadUpdate);
    }

    private void downloadUpdate() {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(UPDATE_URL).openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(10000);
            conn.setInstanceFollowRedirects(true);
            if (conn.getResponseCode() != 200) return;
            try (InputStream in = conn.getInputStream();
                 ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
                byte[] chunk = new byte[8192]; int n;
                while ((n = in.read(chunk)) != -1) {
                    if (bytes.size() + n > MAX_HTML_BYTES) return;
                    bytes.write(chunk, 0, n);
                }
                byte[] data = bytes.toByteArray();
                String html = new String(data, StandardCharsets.UTF_8);
                // Avoid replacing the working reader with an error page or
                // unrelated HTML. This is a sanity check, NOT a signature.
                if (!html.contains("quran_pages_1-604.pdf") ||
                    !html.contains("pdf.min.js") || !html.contains("</html>")) return;
                if (cachedHtml.isFile()) {
                    try (FileInputStream old = new FileInputStream(cachedHtml)) {
                        byte[] existing = new byte[(int) cachedHtml.length()];
                        int count = 0, r;
                        while (count < existing.length && (r = old.read(existing, count, existing.length-count)) > 0) count += r;
                        if (java.util.Arrays.equals(existing, data)) return;
                    }
                }
                File tmp = new File(getFilesDir(), "reader-updated.tmp");
                try (FileOutputStream out = new FileOutputStream(tmp)) {
                    out.write(data); out.getFD().sync();
                }
                if (!tmp.renameTo(cachedHtml)) {
                    // Some devices require deleting the old destination first.
                    if (cachedHtml.exists() && !cachedHtml.delete()) { tmp.delete(); return; }
                    if (!tmp.renameTo(cachedHtml)) { tmp.delete(); return; }
                }
                // Apply on next launch to avoid disrupting a reading session.
            }
        } catch (Exception ignored) {
            // Offline or download failure: keep the last working HTML.
        } finally { if (conn != null) conn.disconnect(); }
    }

    public class Store {
        private final SharedPreferences prefs = getSharedPreferences("quran_data", MODE_PRIVATE);
        @JavascriptInterface public String read(String key) { return prefs.getString(key, null); }
        @JavascriptInterface public void write(String key, String value) { prefs.edit().putString(key, value).commit(); }
        @JavascriptInterface public void remove(String key) { prefs.edit().remove(key).commit(); }
    }
    @Override public void onBackPressed() { if (web.canGoBack()) web.goBack(); else super.onBackPressed(); }
    @Override protected void onDestroy() { executor.shutdownNow(); if (web != null) web.destroy(); super.onDestroy(); }
}
