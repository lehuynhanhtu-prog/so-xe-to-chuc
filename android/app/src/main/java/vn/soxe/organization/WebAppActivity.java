package vn.soxe.organization;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.print.PrintAttributes;
import android.print.PrintManager;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

/**
 * Sổ Xe Tổ Chức cho Android từ 4.8.7: mở ứng dụng web (GitHub Pages) trong một khung riêng.
 * Giao diện và chức năng nằm ở bản web, nên cập nhật web là Android có ngay, không cần cài lại APK.
 * Phần Android chỉ lo những việc trình duyệt nhúng không tự làm được: lưu tệp, in, mở PDF,
 * chọn tệp đính kèm, nút Thoát, nút Quay lại và màn hình mất mạng.
 */
public final class WebAppActivity extends Activity {
    static final String HOST = "lehuynhanhtu-prog.github.io", PATH = "/so-xe-to-chuc/";
    static final String APP_URL = "https://" + HOST + PATH + "app/";
    private static final int PICK_FILES = 41, SAVE_FILE = 42;
    private static final int INK = Color.rgb(19, 41, 61), TEAL = Color.rgb(23, 106, 101), MUTED = Color.rgb(93, 113, 132), PAPER = Color.rgb(242, 245, 247);

    private WebView web;
    private LinearLayout offline;
    private ProgressBar loading;
    private ValueCallback<Uri[]> fileCallback;
    private byte[] pendingBytes;
    private String pendingName;

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    static boolean isAppUrl(Uri uri) {
        return uri != null && "https".equals(uri.getScheme()) && HOST.equalsIgnoreCase(uri.getHost())
                && uri.getPath() != null && uri.getPath().startsWith(PATH);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.WHITE);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);

        FrameLayout root = new FrameLayout(this);
        root.setFitsSystemWindows(true);
        root.setBackgroundColor(PAPER);
        setContentView(root);

        web = new WebView(this);
        web.setBackgroundColor(PAPER);
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));
        loading = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        loading.setIndeterminate(true);
        root.addView(loading, new FrameLayout.LayoutParams(-1, dp(4), Gravity.TOP));
        offline = offlineView();
        offline.setVisibility(View.GONE);
        root.addView(offline, new FrameLayout.LayoutParams(-1, -1));

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);       // ghi nhớ đăng nhập (localStorage + IndexedDB)
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(true);
        s.setSupportMultipleWindows(false);
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setTextZoom(100);                 // cỡ chữ do trang web tự co giãn, tránh phóng chữ hai lần
        s.setUserAgentString(s.getUserAgentString() + " SoXeAndroid/" + BuildConfig.VERSION_NAME);
        CookieManager.getInstance().setAcceptCookie(true);

        web.addJavascriptInterface(new Bridge(), "SoXeAndroid");
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (isAppUrl(uri)) return false;
                openOutside(uri);
                return true;
            }
            @Override public void onPageFinished(WebView view, String url) { loading.setVisibility(View.GONE); }
            @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) showOffline();
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView view, int progress) { loading.setVisibility(progress < 100 ? View.VISIBLE : View.GONE); }
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                Intent intent = params.createIntent();
                if (params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
                try { startActivityForResult(Intent.createChooser(intent, "Chọn tệp"), PICK_FILES); }
                catch (ActivityNotFoundException e) { fileCallback = null; toast("Máy không có ứng dụng chọn tệp."); return false; }
                return true;
            }
        });

        if (state != null) web.restoreState(state);
        else web.loadUrl(APP_URL + "?app=android-" + BuildConfig.VERSION_NAME);
    }

    private LinearLayout offlineView() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(28), dp(28), dp(28), dp(28));
        box.setBackgroundColor(PAPER);
        TextView title = new TextView(this);
        title.setText("Chưa kết nối được");
        title.setTextSize(22); title.setTypeface(Typeface.DEFAULT_BOLD); title.setTextColor(INK); title.setGravity(Gravity.CENTER);
        TextView note = new TextView(this);
        note.setText("Kiểm tra Wi-Fi hoặc 4G rồi bấm Thử lại. Dữ liệu của bạn vẫn an toàn trên máy chủ.");
        note.setTextSize(16); note.setTextColor(MUTED); note.setGravity(Gravity.CENTER); note.setPadding(0, dp(8), 0, dp(20));
        Button retry = new Button(this);
        retry.setText("Thử lại"); retry.setAllCaps(false); retry.setTextSize(17); retry.setTextColor(Color.WHITE);
        GradientDrawable bg = new GradientDrawable(); bg.setColor(TEAL); bg.setCornerRadius(dp(10)); retry.setBackground(bg);
        retry.setOnClickListener(v -> { offline.setVisibility(View.GONE); loading.setVisibility(View.VISIBLE); web.reload(); });
        box.addView(title);
        box.addView(note);
        box.addView(retry, new LinearLayout.LayoutParams(dp(200), dp(52)));
        return box;
    }

    private void showOffline() { runOnUiThread(() -> { offline.setVisibility(View.VISIBLE); loading.setVisibility(View.GONE); }); }

    private void openOutside(Uri uri) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
        catch (ActivityNotFoundException e) { toast("Không mở được liên kết."); }
    }

    private void toast(String message) { runOnUiThread(() -> Toast.makeText(this, message, Toast.LENGTH_LONG).show()); }

    private void confirmExit() {
        new AlertDialog.Builder(this).setTitle("Thoát Sổ Xe Tổ Chức")
                .setMessage("Bạn có muốn thoát khỏi chương trình không?")
                .setNegativeButton("Ở lại", null)
                .setPositiveButton("Thoát", (d, w) -> finishAndRemoveTask()).show();
    }

    @Override public void onBackPressed() {
        if (offline.getVisibility() == View.VISIBLE) { confirmExit(); return; }
        // Trang web đóng hộp thoại đang mở trước; không còn gì để đóng thì hỏi thoát.
        web.evaluateJavascript("(function(){var d=document.querySelector('dialog[open]');if(d){d.close();return 'closed';}return '';})()",
                value -> { if (!"\"closed\"".equals(value)) { if (web.canGoBack()) web.goBack(); else confirmExit(); } });
    }

    @Override protected void onSaveInstanceState(Bundle out) { super.onSaveInstanceState(out); web.saveState(out); }
    @Override protected void onResume() { super.onResume(); web.onResume(); }
    @Override protected void onPause() { web.onPause(); CookieManager.getInstance().flush(); super.onPause(); }
    @Override protected void onDestroy() { if (web != null) { web.destroy(); } super.onDestroy(); }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == PICK_FILES) {
            if (fileCallback != null) fileCallback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result, data));
            fileCallback = null;
        } else if (request == SAVE_FILE) {
            byte[] bytes = pendingBytes; String name = pendingName;
            pendingBytes = null; pendingName = null;
            if (result != RESULT_OK || data == null || data.getData() == null || bytes == null) return;
            try (OutputStream out = getContentResolver().openOutputStream(data.getData())) {
                out.write(bytes);
                toast("Đã lưu " + name);
            } catch (Exception e) { toast("Không lưu được tệp: " + e.getMessage()); }
        }
    }

    /** Cầu nối gọi từ trang web: window.SoXeAndroid.* */
    private final class Bridge {
        @JavascriptInterface public String version() { return BuildConfig.VERSION_NAME; }

        @JavascriptInterface public void exit() { runOnUiThread(WebAppActivity.this::finishAndRemoveTask); }

        @JavascriptInterface public void saveFile(String name, String mime, String base64) {
            runOnUiThread(() -> {
                pendingBytes = Base64.decode(base64, Base64.DEFAULT);
                pendingName = name;
                Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType(mime == null || mime.isEmpty() ? "application/octet-stream" : mime)
                        .putExtra(Intent.EXTRA_TITLE, name);
                try { startActivityForResult(intent, SAVE_FILE); }
                catch (ActivityNotFoundException e) { pendingBytes = null; toast("Máy không có ứng dụng lưu tệp."); }
            });
        }

        @JavascriptInterface public void openFile(String name, String mime, String base64) {
            runOnUiThread(() -> {
                try {
                    File dir = new File(getCacheDir(), "attachments");
                    if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("cache");
                    File file = new File(dir, name.replaceAll("[\\\\/:*?\"<>|]", "_"));
                    try (FileOutputStream out = new FileOutputStream(file)) { out.write(Base64.decode(base64, Base64.DEFAULT)); }
                    Uri uri = FileProvider.getUriForFile(WebAppActivity.this, getPackageName() + ".files", file);
                    startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                } catch (ActivityNotFoundException e) {
                    toast("Máy chưa có ứng dụng mở loại tệp này. Hãy bấm Tải về.");
                } catch (Exception e) {
                    toast("Không mở được tệp: " + e.getMessage());
                }
            });
        }

        @JavascriptInterface public void print(String title) {
            runOnUiThread(() -> {
                PrintManager printer = (PrintManager) getSystemService(Context.PRINT_SERVICE);
                String job = title == null || title.isEmpty() ? "Sổ Xe Tổ Chức" : title;
                printer.print(job, web.createPrintDocumentAdapter(job), new PrintAttributes.Builder().build());
            });
        }
    }
}
