package com.consumoemdias.app;

import android.graphics.Color;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.view.View;
import android.view.Window;
import android.webkit.CookieManager;
import android.provider.Settings;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import androidx.webkit.JavaScriptReplyProxy;
import java.util.HashSet;
import java.util.Set;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.content.Intent;
import android.content.SharedPreferences;

import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;

import org.json.JSONObject;

import java.security.KeyStore;
import java.security.SecureRandom;
import java.util.concurrent.Executor;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public class MainActivity extends FragmentActivity {
    private static final String APP_URL =
        "https://script.google.com/macros/s/AKfycbx_j1aSiIxxZqy7qq4JHvso6mY3Xcpa9laHcyzeQ49N6GYQgY1iCXxPzS4TE7jBEm3U/exec";
    private static final String KEY_ALIAS = "MeuConsumoBiometricKeyV1";
    private static final String PREFS_NAME = "meuconsumo_biometric_secure";
    private static final int AUTHENTICATORS = BiometricManager.Authenticators.BIOMETRIC_STRONG;

    private WebView webView;
    private ProgressBar progressBar;
    private TextView errorView;
    private SharedPreferences biometricPrefs;
    private boolean biometricPromptRunning = false;
    private BiometricPrompt activeBiometricPrompt;
    private JavaScriptReplyProxy biometricReply;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        biometricPrefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        Window window = getWindow();
        window.setStatusBarColor(Color.rgb(5, 5, 5));
        window.setNavigationBarColor(Color.rgb(5, 5, 5));

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(5, 5, 5));

        webView = new WebView(this);
        webView.setBackgroundColor(Color.rgb(5, 5, 5));

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setLoadsImagesAutomatically(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(false);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setSupportZoom(false);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(webView, true);

        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            Set<String> allowed = new HashSet<>();
            allowed.add("https://script.google.com");
            allowed.add("https://*.googleusercontent.com");
            WebViewCompat.addWebMessageListener(webView, "MeuConsumoChannel", allowed,
                (view, message, origin, isMainFrame, reply) -> {
                    String host = origin.getHost() == null ? "" : origin.getHost().toLowerCase(java.util.Locale.ROOT);
                    String top = view.getUrl();
                    if (!"https".equals(origin.getScheme()) || !trustedScriptHost(host) || !trustedAppPage(top)) return;
                    String command = message.getData();
                    if ("status".equals(command)) { sendBiometricStatus(reply); return; }
                    if (biometricPromptRunning) return;
                    if ("clear".equals(command)) { clearLocalBiometric(); sendBiometricStatus(reply); return; }
                    if ("enroll".equals(command)) { openAndroidEnrollment(reply); return; }
                    if ("enable".equals(command) || "authenticate".equals(command)) {
                        biometricReply=reply;
                        if ("enable".equals(command)) beginBiometricEnrollment(); else beginBiometricUnlock();
                    }
                });
        }

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setIndeterminate(false);
        progressBar.setProgressTintList(android.content.res.ColorStateList.valueOf(Color.rgb(241, 45, 53)));
        progressBar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.DKGRAY));

        errorView = new TextView(this);
        errorView.setTextColor(Color.WHITE);
        errorView.setTextSize(16);
        errorView.setText("Não foi possível carregar o MeuConsumo. Verifique sua internet e toque para tentar novamente.");
        errorView.setGravity(android.view.Gravity.CENTER);
        errorView.setPadding(32, 32, 32, 32);
        errorView.setVisibility(View.GONE);
        errorView.setOnClickListener(v -> loadApp());

        root.addView(webView, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ));
        FrameLayout.LayoutParams progressParams = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, 6
        );
        root.addView(progressBar, progressParams);
        root.addView(errorView, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ));
        setContentView(root);

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progressBar.setProgress(newProgress);
                progressBar.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
            }
        });

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase();
                if (!request.isForMainFrame()) return !"https".equalsIgnoreCase(uri.getScheme());
                if (trustedAppPage(uri.toString()) || host.equals("accounts.google.com")) {
                    return false;
                }
                if ("https".equalsIgnoreCase(uri.getScheme())) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, uri));
                    } catch (Exception ignored) { }
                    return true;
                }
                return true;
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                biometricReply = null;
                if (activeBiometricPrompt != null) activeBiometricPrompt.cancelAuthentication();
                errorView.setVisibility(View.GONE);
                progressBar.setVisibility(View.VISIBLE);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                progressBar.setVisibility(View.GONE);
                CookieManager.getInstance().flush();
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                        android.webkit.WebResourceError error) {
                if (request.isForMainFrame()) {
                    progressBar.setVisibility(View.GONE);
                    errorView.setVisibility(View.VISIBLE);
                }
            }
        });

        loadApp();
    }

    private void loadApp() {
        errorView.setVisibility(View.GONE);
        progressBar.setVisibility(View.VISIBLE);
        webView.loadUrl(APP_URL);
    }

    private int biometricStatus() {
        return BiometricManager.from(this).canAuthenticate(AUTHENTICATORS);
    }

    private boolean isBiometricAvailable() {
        return biometricStatus() == BiometricManager.BIOMETRIC_SUCCESS;
    }

    private String biometricAvailabilityMessage() {
        int status = biometricStatus();
        if (status == BiometricManager.BIOMETRIC_SUCCESS) {
            return "Leitor de impressão digital pronto para uso.";
        }
        if (status == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED) {
            return "Nenhuma digital está cadastrada no celular. Cadastre uma em Configurações > Segurança > Impressão digital e tente novamente.";
        }
        if (status == BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE) {
            return "Este celular não possui um leitor de impressão digital compatível.";
        }
        if (status == BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE) {
            return "O leitor de impressão digital está temporariamente indisponível. Tente novamente.";
        }
        return "A impressão digital não está disponível neste aparelho.";
    }

    private SecretKey getOrCreateBiometricKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        if (keyStore.containsAlias(KEY_ALIAS)) {
            return (SecretKey) keyStore.getKey(KEY_ALIAS, null);
        }

        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        KeyGenParameterSpec.Builder builder = new KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setUserAuthenticationRequired(true)
            .setUserAuthenticationValidityDurationSeconds(-1);

        if (Build.VERSION.SDK_INT >= 30) builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            builder.setInvalidatedByBiometricEnrollment(true);
        }
        generator.init(builder.build());
        return generator.generateKey();
    }

    private Cipher newCipher(int mode, byte[] iv) throws Exception {
        SecretKey key = getOrCreateBiometricKey();
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        if (mode == Cipher.ENCRYPT_MODE) {
            cipher.init(Cipher.ENCRYPT_MODE, key);
        } else {
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, iv));
        }
        return cipher;
    }

    private void createAndShowPrompt(String title, Cipher cipher, BiometricPrompt.AuthenticationCallback callback) {
        Executor executor = ContextCompat.getMainExecutor(this);
        activeBiometricPrompt = new BiometricPrompt(this, executor, callback);
        BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle("Confirme usando a impressão digital cadastrada neste celular.")
            .setNegativeButtonText("Usar senha do aplicativo")
            .setAllowedAuthenticators(AUTHENTICATORS)
            .build();
        activeBiometricPrompt.authenticate(info, new BiometricPrompt.CryptoObject(cipher));
    }

    private void beginBiometricEnrollment() {
        if (biometricPromptRunning) return;
        if (!isBiometricAvailable()) {
            notifyJavascript("onNativeBiometricError", biometricAvailabilityMessage());
            return;
        }

        try {
            byte[] secret = new byte[32];
            new SecureRandom().nextBytes(secret);
            final String secretText = Base64.encodeToString(secret, Base64.NO_WRAP);
            final Cipher cipher = newCipher(Cipher.ENCRYPT_MODE, null);
            biometricPromptRunning = true;

            createAndShowPrompt("Ativar impressão digital", cipher, new BiometricPrompt.AuthenticationCallback() {
                @Override
                public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                    biometricPromptRunning = false;
                    activeBiometricPrompt = null;
                    try {
                        Cipher authenticatedCipher = result.getCryptoObject().getCipher();
                        byte[] encrypted = authenticatedCipher.doFinal(secret);
                        biometricPrefs.edit()
                            .putString("secret_iv", Base64.encodeToString(authenticatedCipher.getIV(), Base64.NO_WRAP))
                            .putString("secret_data", Base64.encodeToString(encrypted, Base64.NO_WRAP))
                            .putBoolean("enabled", true)
                            .apply();
                        notifyJavascript("onNativeBiometricSecretCreated", secretText);
                    } catch (Exception e) {
                        clearLocalBiometric();
                        notifyJavascript("onNativeBiometricError", "Não foi possível proteger a autorização biométrica. Tente novamente.");
                    }
                }

                @Override
                public void onAuthenticationError(int errorCode, CharSequence errString) {
                    biometricPromptRunning = false;
                    activeBiometricPrompt = null;
                    notifyJavascript("onNativeBiometricError", errString == null ? "Autenticação cancelada." : errString.toString());
                }
            });
        } catch (Exception e) {
            biometricPromptRunning = false;
            activeBiometricPrompt = null;
            notifyJavascript("onNativeBiometricError", "Não foi possível preparar a impressão digital neste aparelho.");
        }
    }

    private void beginBiometricUnlock() {
        if (biometricPromptRunning) return;
        if (!isBiometricAvailable()) {
            notifyJavascript("onNativeBiometricError", biometricAvailabilityMessage());
            return;
        }

        String ivText = biometricPrefs.getString("secret_iv", "");
        String dataText = biometricPrefs.getString("secret_data", "");
        if (!biometricPrefs.getBoolean("enabled", false) || ivText.isEmpty() || dataText.isEmpty()) {
            notifyJavascript("onNativeBiometricError", "A digital ainda não foi ativada. Entre com sua senha e cadastre-a em Segurança.");
            return;
        }

        try {
            final byte[] iv = Base64.decode(ivText, Base64.NO_WRAP);
            final byte[] encrypted = Base64.decode(dataText, Base64.NO_WRAP);
            final Cipher cipher = newCipher(Cipher.DECRYPT_MODE, iv);
            biometricPromptRunning = true;

            createAndShowPrompt("Desbloquear MeuConsumo", cipher, new BiometricPrompt.AuthenticationCallback() {
                @Override
                public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                    biometricPromptRunning = false;
                    activeBiometricPrompt = null;
                    try {
                        Cipher authenticatedCipher = result.getCryptoObject().getCipher();
                        byte[] secret = authenticatedCipher.doFinal(encrypted);
                        notifyJavascript("onNativeBiometricSecret", Base64.encodeToString(secret, Base64.NO_WRAP));
                    } catch (Exception e) {
                        clearLocalBiometric();
                        notifyJavascript("onNativeBiometricError", "A digital cadastrada foi alterada. Entre com sua senha e ative a digital novamente.");
                    }
                }

                @Override
                public void onAuthenticationError(int errorCode, CharSequence errString) {
                    biometricPromptRunning = false;
                    activeBiometricPrompt = null;
                    notifyJavascript("onNativeBiometricError", errString == null ? "Autenticação cancelada." : errString.toString());
                }
            });
        } catch (android.security.keystore.KeyPermanentlyInvalidatedException e) {
            clearLocalBiometric();
            notifyJavascript("onNativeBiometricError", "A digital cadastrada no celular foi alterada. Entre com sua senha e ative-a novamente.");
        } catch (Exception e) {
            clearLocalBiometric();
            notifyJavascript("onNativeBiometricError", "Não foi possível usar a digital. Entre com sua senha e cadastre-a novamente.");
        }
    }

    private void clearLocalBiometric() {
        biometricPrefs.edit().clear().apply();
        try {
            KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
            keyStore.load(null);
            if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS);
        } catch (Exception ignored) { }
    }

    private boolean trustedScriptHost(String host) {
        return host.equals("script.google.com") || host.equals("script.googleusercontent.com")
            || host.endsWith(".script.googleusercontent.com") || host.endsWith("-script.googleusercontent.com");
    }

    private boolean trustedAppPage(String url) {
        if (url == null) return false;
        Uri uri=Uri.parse(url);
        if (!"https".equals(uri.getScheme())) return false;
        String host=uri.getHost()==null?"":uri.getHost().toLowerCase(java.util.Locale.ROOT);
        return (host.equals("script.google.com") && Uri.parse(APP_URL).getPath().equals(uri.getPath()))
            || (host.equals("script.googleusercontent.com") && uri.getPath()!=null && uri.getPath().startsWith("/macros/echo"));
    }

    private void replyMessage(JavaScriptReplyProxy reply, String type, Object value) {
        if (reply==null) return;
        try {
            JSONObject msg=new JSONObject();
            msg.put("type",type);
            msg.put("value",value);
            reply.postMessage(msg.toString());
        } catch(Exception ignored) {}
    }

    private void sendBiometricStatus(JavaScriptReplyProxy reply) {
        try {
            int status=biometricStatus();
            JSONObject data=new JSONObject();
            data.put("available",status==BiometricManager.BIOMETRIC_SUCCESS);
            data.put("enabled",biometricPrefs.getBoolean("enabled",false)&&!biometricPrefs.getString("secret_data","").isEmpty());
            data.put("canEnroll",status==BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED);
            data.put("message",biometricAvailabilityMessage());
            replyMessage(reply,"status",data);
        } catch(Exception e) { replyMessage(reply,"onNativeBiometricError","Não foi possível verificar a digital."); }
    }

    private void openAndroidEnrollment(JavaScriptReplyProxy reply) {
        try {
            Intent intent;
            if(Build.VERSION.SDK_INT>=30) {
                intent=new Intent(Settings.ACTION_BIOMETRIC_ENROLL);
                intent.putExtra(Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG);
            } else { intent=new Intent(Settings.ACTION_SECURITY_SETTINGS); }
            startActivity(intent);
        } catch(Exception e) {
            replyMessage(reply,"onNativeBiometricError","Abra as configurações de Segurança do Android e cadastre sua digital.");
        }
    }

    private void notifyJavascript(String callback, String value) {
        runOnUiThread(() -> {
            JavaScriptReplyProxy reply=biometricReply;
            biometricReply=null;
            if (webView==null || !trustedAppPage(webView.getUrl())) return;
            replyMessage(reply,callback,value==null?"":value);
            sendBiometricStatus(reply);
        });
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.stopLoading();
            if(WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) WebViewCompat.removeWebMessageListener(webView,"MeuConsumoChannel");
            webView.setWebViewClient(null);
            webView.destroy();
            webView = null;
        }
        activeBiometricPrompt = null;
        super.onDestroy();
    }
}
