package net.smalltalkapps.tolerance;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.webkit.WebViewAssetLoader;

public class MainActivity extends AppCompatActivity {

    public static final String LOCAL_URL = "https://appassets.androidplatform.net/assets/www/index.html";
    public static final String LOCAL_DOMAIN = "appassets.androidplatform.net";
    public static final String TARGET_URL = "https://lsd-tolerance-calc.onrender.com";
    public static final String HOST_DOMAIN = "lsd-tolerance-calc.onrender.com";

    private WebView mWebView;
    private ProgressBar mProgressBar;
    private LinearLayout mOfflineLayout;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this, SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT));
        super.onCreate(savedInstanceState);
        RateHelper rateHelper = new RateHelper(this);
        rateHelper.notifyAppLaunch();
        setContentView(R.layout.activity_main);

        com.google.android.material.appbar.MaterialToolbar topToolbar = findViewById(R.id.topToolbar);
        if (topToolbar != null) {
            topToolbar.inflateMenu(R.menu.menu_rate_us);
            topToolbar.setOnMenuItemClickListener(item -> {
                if (item.getItemId() == R.id.action_rate_us) {
                    rateHelper.launchDirectly();
                    return true;
                }
                return false;
            });
        }

        View coordinator = findViewById(R.id.coordinatorLayout);
        View appBar = findViewById(R.id.appBarLayout);
        View content = findViewById(R.id.contentContainer);
        if (coordinator != null) {
            ViewCompat.setOnApplyWindowInsetsListener(coordinator, (v, windowInsets) -> {
                Insets insets = windowInsets.getInsets(
                        WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout()
                );
                if (appBar != null) {
                    appBar.setPadding(insets.left, insets.top, insets.right, 0);
                }
                if (content != null) {
                    content.setPadding(insets.left, 0, insets.right, insets.bottom);
                }
                return WindowInsetsCompat.CONSUMED;
            });
        }

        mWebView = findViewById(R.id.webview);
        mProgressBar = findViewById(R.id.progressBar);
        mOfflineLayout = findViewById(R.id.offlineLayout);
        Button retryButton = findViewById(R.id.retryButton);

        // Retry Button
        retryButton.setOnClickListener(v -> {
            mOfflineLayout.setVisibility(View.GONE);
            mWebView.setVisibility(View.VISIBLE);
            mWebView.loadUrl(LOCAL_URL);
        });

        // Setup WebSettings for performance, storage and instant loading
        WebSettings webSettings = mWebView.getSettings();
        webSettings.setJavaScriptEnabled(true);
        webSettings.setDomStorageEnabled(true);
        webSettings.setDatabaseEnabled(true);
        webSettings.setLoadWithOverviewMode(true);
        webSettings.setUseWideViewPort(true);
        webSettings.setBuiltInZoomControls(false);
        webSettings.setDisplayZoomControls(false);
        webSettings.setCacheMode(isNetworkAvailable() ? WebSettings.LOAD_DEFAULT : WebSettings.LOAD_CACHE_ELSE_NETWORK);
        webSettings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);

        // Enable smooth native touch scrolling & nested scrolling with AppBarLayout
        mWebView.setNestedScrollingEnabled(true);
        mWebView.setOverScrollMode(View.OVER_SCROLL_ALWAYS);
        mWebView.setVerticalScrollBarEnabled(true);
        mWebView.setHorizontalScrollBarEnabled(false);
        mWebView.setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);
        mWebView.setHapticFeedbackEnabled(true);

        // Instant Loading via Jetpack WebViewAssetLoader
        final WebViewAssetLoader assetLoader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();

        // WebChromeClient for Progress
        mWebView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (newProgress < 100) {
                    mProgressBar.setVisibility(View.VISIBLE);
                    mProgressBar.setProgress(newProgress);
                } else {
                    mProgressBar.setVisibility(View.GONE);
                }
            }
        });

        // WebViewClient with asset interception and external link redirection
        mWebView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (uri != null && LOCAL_DOMAIN.equals(uri.getHost())) {
                    return assetLoader.shouldInterceptRequest(uri);
                }
                return super.shouldInterceptRequest(view, request);
            }

            private boolean handleUrl(Uri uri) {
                String scheme = uri != null ? uri.getScheme() : null;
                String host = uri != null ? uri.getHost() : null;
                if ("https".equalsIgnoreCase(scheme) && (LOCAL_DOMAIN.equalsIgnoreCase(host) || HOST_DOMAIN.equalsIgnoreCase(host))) {
                    return false; // Stay in WebView
                }
                // Open safe external links (https, http, mailto, tel) in default browser
                if ("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme)
                        || "mailto".equalsIgnoreCase(scheme) || "tel".equalsIgnoreCase(scheme)) {
                    try {
                        Intent intent = new Intent(Intent.ACTION_VIEW, uri);
                        startActivity(intent);
                    } catch (Exception ignored) {}
                }
                return true;
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handleUrl(request.getUrl());
            }

            @SuppressWarnings("deprecation")
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleUrl(url != null ? Uri.parse(url) : null);
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && request.isForMainFrame()) {
                    // If local loading fails for any reason, try remote URL if connected
                    if (isNetworkAvailable()) {
                        mWebView.loadUrl(TARGET_URL);
                    } else {
                        showOfflineScreen();
                    }
                }
            }

            @SuppressWarnings("deprecation")
            @Override
            public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
                    if (isNetworkAvailable()) {
                        mWebView.loadUrl(TARGET_URL);
                    } else {
                        showOfflineScreen();
                    }
                }
            }
        });

        // Modern OnBackPressed handling
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (mWebView.canGoBack()) {
                    mWebView.goBack();
                } else {
                    finish();
                }
            }
        });

        // Instant launch from bundled assets or HTTPS deep link!
        mWebView.loadUrl(resolveDeepLinkUrl(getIntent()));
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (mWebView != null) {
            mWebView.loadUrl(resolveDeepLinkUrl(intent));
        }
    }

    private String resolveDeepLinkUrl(Intent intent) {
        if (intent == null || !Intent.ACTION_VIEW.equals(intent.getAction()) || intent.getData() == null) {
            return LOCAL_URL;
        }
        Uri data = intent.getData();
        String scheme = data.getScheme();
        String host = data.getHost();
        if ("https".equalsIgnoreCase(scheme) && HOST_DOMAIN.equalsIgnoreCase(host)) {
            return data.toString();
        }
        if ("tolerance".equalsIgnoreCase(scheme) || ("smalltalk".equalsIgnoreCase(scheme) && "tolerance".equalsIgnoreCase(host))) {
            String query = data.getEncodedQuery();
            if (query != null && !query.isEmpty()) {
                return LOCAL_URL + "?" + query;
            }
        }
        return LOCAL_URL;
    }

    private boolean isNetworkAvailable() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        if (cm != null) {
            NetworkInfo activeNetwork = cm.getActiveNetworkInfo();
            return activeNetwork != null && activeNetwork.isConnected();
        }
        return false;
    }

    private void showOfflineScreen() {
        mWebView.setVisibility(View.GONE);
        mOfflineLayout.setVisibility(View.VISIBLE);
    }

    @Override
    protected void onPause() {
        if (mWebView != null) mWebView.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mWebView != null) mWebView.onResume();
    }

    @Override
    protected void onDestroy() {
        if (mWebView != null) {
            mWebView.stopLoading();
            mWebView.destroy();
            mWebView = null;
        }
        super.onDestroy();
    }
}
