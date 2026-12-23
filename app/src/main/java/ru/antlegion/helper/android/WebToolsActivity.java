package ru.antlegion.helper.android;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Встроенные разделы сайта Proba: сохраняют оригинальную логику и интерфейс инструментов. */
public final class WebToolsActivity extends Activity {
    public static final String EXTRA_URL = "proba_url";
    private static final String BASE = "https://michmail.github.io/Proba/";
    private static final int PICK_IMAGE = 904;
    private WebView web;
    private ValueCallback<Uri[]> uploadCallback;

    private static final String[][] TOOLS = {
        {"Главная", ""}, {"Наследия", "legacy/"}, {"Приключения", "adventures/"},
        {"Сортировка колб", "sortirovka/"}, {"Уничтожение блоков", "hex/"},
        {"Кузница янтаря", "amber-forge/"}
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF17130F);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(8), dp(6), dp(8), dp(6));
        Button back = new Button(this);
        back.setText("‹");
        back.setOnClickListener(v -> { if (web != null && web.canGoBack()) web.goBack(); else finish(); });
        bar.addView(back, new LinearLayout.LayoutParams(dp(48), dp(44)));
        TextView title = new TextView(this);
        title.setText("Ant Legion Helper · инструменты");
        title.setTextColor(0xFFFFF3DF);
        title.setTextSize(15);
        title.setPadding(dp(8), 0, 0, 0);
        bar.addView(title, new LinearLayout.LayoutParams(0, dp(44), 1));
        Button ai = new Button(this);
        ai.setText("ИИ");
        ai.setAllCaps(false);
        ai.setOnClickListener(v -> {
            Intent intent = new Intent(this, MainActivity.class);
            intent.putExtra(MainActivity.EXTRA_OPEN_AI, true);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
        });
        bar.addView(ai, new LinearLayout.LayoutParams(dp(56), dp(44)));
        root.addView(bar);

        HorizontalScrollView navScroll = new HorizontalScrollView(this);
        navScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout nav = new LinearLayout(this);
        nav.setPadding(dp(8), 0, dp(8), dp(6));
        for (String[] item : TOOLS) {
            Button b = new Button(this);
            b.setText(item[0]);
            b.setAllCaps(false);
            b.setTextSize(12);
            b.setOnClickListener(v -> load(BASE + item[1]));
            nav.addView(b, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(42)));
        }
        navScroll.addView(nav);
        root.addView(navScroll);

        web = new WebView(this);
        web.setBackgroundColor(0xFF17130F);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(true);
        web.getSettings().setLoadsImagesAutomatically(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                String host = u.getHost();
                String path = u.getPath() == null ? "" : u.getPath();
                if ("michmail.github.io".equals(host) && path.startsWith("/Proba/")) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) {}
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (uploadCallback != null) uploadCallback.onReceiveValue(null);
                uploadCallback = callback;
                Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
                pick.addCategory(Intent.CATEGORY_OPENABLE);
                pick.setType("image/*");
                try { startActivityForResult(Intent.createChooser(pick, "Выберите скриншот"), PICK_IMAGE); }
                catch (Exception e) { uploadCallback = null; callback.onReceiveValue(null); return false; }
                return true;
            }
        });
        root.addView(web, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);

        String initial = getIntent().getStringExtra(EXTRA_URL);
        load(initial == null || !initial.startsWith(BASE) ? BASE : initial);
    }

    private void load(String url) {
        if (web != null) web.loadUrl(url);
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    @Override @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_IMAGE && uploadCallback != null) {
            Uri[] result = null;
            if (resultCode == RESULT_OK && data != null && data.getData() != null) result = new Uri[] {data.getData()};
            uploadCallback.onReceiveValue(result);
            uploadCallback = null;
        }
    }

    @Override public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack(); else super.onBackPressed();
    }

    @Override protected void onDestroy() {
        if (uploadCallback != null) uploadCallback.onReceiveValue(null);
        if (web != null) { web.stopLoading(); web.destroy(); web = null; }
        super.onDestroy();
    }
}
