package br.com.grilinhofalante.secretaria;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.print.PrintAttributes;
import android.print.PrintManager;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.core.content.FileProvider;
import com.getcapacitor.BridgeActivity;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.json.JSONObject;

/**
 * Atividade principal. Expõe "AndroidBridge" ao JavaScript para:
 *  - imprimir/salvar PDF de documentos e compartilhar arquivos (backup, documentos);
 *  - atualizar o app sozinho: baixa a versão web nova (zip publicado no site) e a usa a partir da
 *    próxima abertura, ou na hora se a pessoa tocar em "Atualizar agora";
 *  - baixar e abrir o instalador de um APK novo quando a parte nativa muda.
 * Proteção: a primeira abertura com uma versão web nova fica "em teste"; se ela não confirmar que
 * abriu (webOk), na abertura seguinte o app volta para a versão que veio dentro do APK.
 */
public class MainActivity extends BridgeActivity {
    private static final String PREFS = "grilinho_atualizacao";
    private WebView printView;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        SharedPreferences p = getSharedPreferences(PREFS, MODE_PRIVATE);
        String web = p.getString("web", "");
        if (p.getBoolean("tentando", false)) {
            // A última versão web baixada não confirmou que abriu: volta para a embutida no APK.
            getSharedPreferences(com.getcapacitor.plugin.WebView.WEBVIEW_PREFS_NAME, MODE_PRIVATE)
                .edit().remove(com.getcapacitor.plugin.WebView.CAP_SERVER_PATH).apply();
            p.edit().putBoolean("tentando", false).remove("web").remove("caminho").apply();
        } else if (!web.isEmpty() && !web.equals(p.getString("confirmada", ""))) {
            // Primeira abertura com a versão web nova: fica "em teste" até o app confirmar (webOk).
            p.edit().putBoolean("tentando", true).apply();
        }
        super.onCreate(savedInstanceState);
        getBridge().getWebView().addJavascriptInterface(new AndroidBridge(), "AndroidBridge");
    }

    private void js(final String code) {
        runOnUiThread(() -> getBridge().getWebView().evaluateJavascript(code, null));
    }

    private static String q(String s) {
        return JSONObject.quote(s == null ? "" : s);
    }

    private File baixar(String url, File destino) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(20000);
        c.setReadTimeout(60000);
        c.setInstanceFollowRedirects(true);
        int code = c.getResponseCode();
        if (code >= 300 && code < 400) {
            String loc = c.getHeaderField("Location");
            c.disconnect();
            c = (HttpURLConnection) new URL(loc).openConnection();
            code = c.getResponseCode();
        }
        if (code != 200) throw new Exception("HTTP " + code);
        destino.getParentFile().mkdirs();
        try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(destino)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } finally {
            c.disconnect();
        }
        return destino;
    }

    private static void apagar(File f) {
        if (f == null || !f.exists()) return;
        File[] filhos = f.listFiles();
        if (filhos != null) for (File x : filhos) apagar(x);
        f.delete();
    }

    private class AndroidBridge {
        @JavascriptInterface
        public void print(final String html, final String title) {
            runOnUiThread(() -> {
                printView = new WebView(MainActivity.this);
                printView.setWebViewClient(new WebViewClient() {
                    @Override
                    public void onPageFinished(WebView view, String url) {
                        PrintManager pm = (PrintManager) getSystemService(Context.PRINT_SERVICE);
                        pm.print(title, view.createPrintDocumentAdapter(title),
                                new PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build());
                    }
                });
                printView.loadDataWithBaseURL("https://localhost/", html, "text/html", "UTF-8", null);
            });
        }

        @JavascriptInterface
        public boolean saveFile(String name, String content, String mime) {
            try {
                File dir = new File(getCacheDir(), "compartilhar");
                dir.mkdirs();
                File f = new File(dir, name.replaceAll("[^\\w.\\- ]", "_"));
                try (FileOutputStream out = new FileOutputStream(f)) {
                    out.write(content.getBytes(StandardCharsets.UTF_8));
                }
                Uri uri = FileProvider.getUriForFile(MainActivity.this, getPackageName() + ".fileprovider", f);
                Intent send = new Intent(Intent.ACTION_SEND);
                send.setType(mime);
                send.putExtra(Intent.EXTRA_STREAM, uri);
                send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(send, "Salvar ou enviar arquivo"));
                return true;
            } catch (Exception e) {
                return false;
            }
        }

        /** Versão do APK instalado e da versão web em uso. */
        @JavascriptInterface
        public String info() {
            try {
                PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
                JSONObject o = new JSONObject();
                o.put("versionCode", Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode);
                o.put("versionName", pi.versionName);
                o.put("nativo", BuildConfig.NATIVO);
                o.put("web", getSharedPreferences(PREFS, MODE_PRIVATE).getString("web", ""));
                return o.toString();
            } catch (Exception e) {
                return "{}";
            }
        }

        /** A versão web abriu sem erro: confirma e cancela a volta automática. */
        @JavascriptInterface
        public void webOk() {
            SharedPreferences p = getSharedPreferences(PREFS, MODE_PRIVATE);
            p.edit().putBoolean("tentando", false).putString("confirmada", p.getString("web", "")).apply();
        }

        /** Baixa e prepara a versão web nova; ela passa a valer na próxima abertura. */
        @JavascriptInterface
        public void atualizarWeb(final String url, final String versao) {
            new Thread(() -> {
                File base = new File(getFilesDir(), "web");
                File zip = new File(getCacheDir(), "web.zip");
                File alvo = new File(base, versao.replaceAll("[^A-Za-z0-9_-]", ""));
                try {
                    baixar(url, zip);
                    apagar(alvo);
                    alvo.mkdirs();
                    String raiz = alvo.getCanonicalPath() + File.separator;
                    try (ZipInputStream zin = new ZipInputStream(new java.io.FileInputStream(zip))) {
                        ZipEntry e;
                        byte[] buf = new byte[65536];
                        while ((e = zin.getNextEntry()) != null) {
                            File f = new File(alvo, e.getName());
                            if (!f.getCanonicalPath().startsWith(raiz)) throw new Exception("zip inválido");
                            if (e.isDirectory()) { f.mkdirs(); continue; }
                            f.getParentFile().mkdirs();
                            try (OutputStream out = new FileOutputStream(f)) {
                                int n;
                                while ((n = zin.read(buf)) > 0) out.write(buf, 0, n);
                            }
                        }
                    }
                    zip.delete();
                    if (!new File(alvo, "index.html").exists()) throw new Exception("sem index.html");
                    // Apaga versões antigas baixadas, menos a nova e a que está em uso.
                    String emUso = getSharedPreferences(com.getcapacitor.plugin.WebView.WEBVIEW_PREFS_NAME, MODE_PRIVATE)
                        .getString(com.getcapacitor.plugin.WebView.CAP_SERVER_PATH, "");
                    File[] velhas = base.listFiles();
                    if (velhas != null) for (File v : velhas) {
                        if (!v.equals(alvo) && !v.getAbsolutePath().equals(emUso)) apagar(v);
                    }
                    getSharedPreferences(com.getcapacitor.plugin.WebView.WEBVIEW_PREFS_NAME, MODE_PRIVATE)
                        .edit().putString(com.getcapacitor.plugin.WebView.CAP_SERVER_PATH, alvo.getAbsolutePath()).apply();
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                        .putString("web", versao).putString("caminho", alvo.getAbsolutePath()).apply();
                    js("window.__webPronta&&window.__webPronta(true," + q(versao) + ")");
                } catch (Exception ex) {
                    apagar(alvo);
                    js("window.__webPronta&&window.__webPronta(false," + q(ex.getMessage()) + ")");
                }
            }).start();
        }

        /** Troca para a versão web já baixada agora mesmo (recarrega a tela). */
        @JavascriptInterface
        public void aplicarWeb() {
            final String caminho = getSharedPreferences(PREFS, MODE_PRIVATE).getString("caminho", "");
            if (caminho.isEmpty() || !new File(caminho).exists()) return;
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean("tentando", true).apply();
            runOnUiThread(() -> getBridge().setServerBasePath(caminho));
        }

        /** Baixa o APK novo e abre o instalador do Android. */
        @JavascriptInterface
        public void instalarApk(final String url) {
            if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
                js("window.__apk&&window.__apk('permissao')");
                Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName()));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
                return;
            }
            new Thread(() -> {
                try {
                    js("window.__apk&&window.__apk('baixando')");
                    File apk = baixar(url, new File(new File(getCacheDir(), "apk"), "Grilinho-Secretaria.apk"));
                    Uri uri = FileProvider.getUriForFile(MainActivity.this, getPackageName() + ".fileprovider", apk);
                    Intent i = new Intent(Intent.ACTION_VIEW);
                    i.setDataAndType(uri, "application/vnd.android.package-archive");
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                    js("window.__apk&&window.__apk('pronto')");
                } catch (Exception ex) {
                    js("window.__apk&&window.__apk('erro'," + q(ex.getMessage()) + ")");
                }
            }).start();
        }
    }
}
