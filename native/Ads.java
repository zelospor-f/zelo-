package PKG;

import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.AdListener;
import com.google.android.gms.ads.AdLoader;
import com.google.android.gms.ads.nativead.MediaView;
import com.google.android.gms.ads.nativead.NativeAd;
import com.google.android.gms.ads.nativead.NativeAdView;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.OnUserEarnedRewardListener;
import com.google.android.gms.ads.RequestConfiguration;
import com.google.android.gms.ads.appopen.AppOpenAd;
import com.google.android.gms.ads.initialization.InitializationStatus;
import com.google.android.gms.ads.initialization.OnInitializationCompleteListener;
import com.google.android.gms.ads.rewarded.RewardItem;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;
import com.google.android.gms.ads.rewarded.ServerSideVerificationOptions;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.PixelFormat;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Toast;
import android.widget.VideoView;
import android.widget.MediaController;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONObject;
import com.unity3d.mediation.LevelPlay;
import com.unity3d.mediation.LevelPlayAdError;
import com.unity3d.mediation.LevelPlayAdInfo;
import com.unity3d.mediation.LevelPlayAdSize;
import com.unity3d.mediation.LevelPlayConfiguration;
import com.unity3d.mediation.LevelPlayInitError;
import com.unity3d.mediation.LevelPlayInitListener;
import com.unity3d.mediation.LevelPlayInitRequest;
import com.unity3d.mediation.banner.LevelPlayBannerAdView;
import com.unity3d.mediation.banner.LevelPlayBannerAdViewListener;
import com.unity3d.mediation.interstitial.LevelPlayInterstitialAd;
import com.unity3d.mediation.interstitial.LevelPlayInterstitialAdListener;
import com.unity3d.mediation.rewarded.LevelPlayReward;
import com.unity3d.mediation.rewarded.LevelPlayRewardedAd;
import com.unity3d.mediation.rewarded.LevelPlayRewardedAdListener;


// ============================================================
// Ads.java — محوَّل من ads.js (إعلانات AdMob: المكافأة + البانر)
// يستعمل حزمة Google Mobile Ads مباشرة (play-services-ads). غير مفحوص بالمترجم هنا.
// الإعلان البيني معطّل عمداً كما في الأصل. عند الإطلاق غيّر AD_REAL إلى true فقط.
// ============================================================
abstract class Ads extends Store {
    protected static final boolean AD_REAL = true;   // false = معرّفات جوجل التجريبية
    protected static final String AD_REWARDED = AD_REAL ? "ca-app-pub-3859007520727433/1833553195" : "ca-app-pub-3940256099942544/5224354917";
    protected static final String AD_BANNER = AD_REAL ? "ca-app-pub-3859007520727433/1805633038" : "ca-app-pub-3940256099942544/6300978111";
    protected static final String AD_NATIVE = AD_REAL ? "ca-app-pub-3859007520727433/2955063179" : "ca-app-pub-3940256099942544/2247696110"; // الحقيقي: ضع معرّف وحدة Native من AdMob
    protected final List<NativeAd> adNativeList = new ArrayList<NativeAd>();
    protected static final long AD_COOLDOWN_MS = 30 * 1000L;

    // ---------- LevelPlay (وساطة Unity) — يحل محل Unity Ads المباشر ----------
    protected static final boolean USE_UNITY = true;          // true = LevelPlay بدل AdMob
    protected static final boolean UNITY_TEST = false;
    protected static final boolean UNITY_REWARD_ON = true;
    protected static final String LP_APP_KEY = "2aefe1c1d";
    protected static final String UNITY_REWARDED = "vi6uzjxb0fru10g8";
    protected static final String UNITY_INTERSTITIAL = "2n2uzfekfro3xv1z";
    protected static final String UNITY_BANNER = "sqtsimfxb9p96re7";
    protected static final String UNITY_NATIVE = "412qetkgp7xt5zs7";   // للمرحلة التالية
    protected static boolean lpInitDone = false, lpIniting = false;
    protected static final List<Runnable> unityWaiters = new ArrayList<Runnable>();
    protected boolean unityIniting = false;
    protected long unityInterAt = 0;
    protected final List<LevelPlayBannerAdView> lpBanners = new ArrayList<LevelPlayBannerAdView>();
    protected LevelPlayRewardedAd lpRew;
    protected LevelPlayInterstitialAd lpInter;

    protected void unityApplyPrivacy() { }

    // معرّف المستخدم للمكافأة: أحرف وأرقام فقط (1-64) كما يشترط LevelPlay، أي UUID بلا شرطات
    protected String lpUserId() {
        return uid == null ? "" : String.valueOf(uid).replace("-", "");
    }

    protected void unityInit(final Runnable then) {
        if (lpInitDone) { adInit = true; then.run(); return; }
        synchronized (unityWaiters) { unityWaiters.add(then); }
        if (lpIniting) return;
        lpIniting = true;
        try {
            LevelPlayInitRequest.Builder rb = new LevelPlayInitRequest.Builder(LP_APP_KEY);
            if (uid != null) rb.withUserId(lpUserId());
            LevelPlay.init(getApplicationContext(), rb.build(), new LevelPlayInitListener() {
                @Override public void onInitSuccess(LevelPlayConfiguration configuration) {
                    runOnUiThread(new Runnable() { @Override public void run() {
                        lpInitDone = true; lpIniting = false; adInit = true;
                        List<Runnable> w;
                        synchronized (unityWaiters) { w = new ArrayList<Runnable>(unityWaiters); unityWaiters.clear(); }
                        for (Runnable r : w) { try { r.run(); } catch (Throwable ignore) {} }
                    } });
                }
                @Override public void onInitFailed(LevelPlayInitError error) {
                    runOnUiThread(new Runnable() { @Override public void run() {
                        lpIniting = false;
                        synchronized (unityWaiters) { unityWaiters.clear(); }
                        adStatus(L("تعذّر تهيئة الإعلانات", "Could not start ads"), true);
                        adEnd();
                    } });
                }
            });
        } catch (Throwable e) {
            lpIniting = false;
            synchronized (unityWaiters) { unityWaiters.clear(); }
            adStatus(L("تعذّر تهيئة الإعلانات", "Could not start ads"), true);
            adEnd();
        }
    }

    // بانر: يرجع حاوية ثابتة 320x50 فورًا، ويُنشأ البانر الحقيقي داخلها بعد نجاح التهيئة
    protected View adBannerView() {
        if (USE_UNITY) {
            final FrameLayout holder = new FrameLayout(this);
            holder.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            unityInit(new Runnable() { @Override public void run() {
                try {
                    if (isFinishing()) return;
                    LevelPlayBannerAdView.Config cfg = new LevelPlayBannerAdView.Config.Builder().setAdSize(LevelPlayAdSize.BANNER).build();
                    LevelPlayBannerAdView bv = new LevelPlayBannerAdView(Ads.this, UNITY_BANNER, cfg);
                    bv.setBannerListener(new LevelPlayBannerAdViewListener() {
                        @Override public void onAdLoaded(LevelPlayAdInfo adInfo) {}
                        @Override public void onAdLoadFailed(LevelPlayAdError error) {}
                        @Override public void onAdDisplayed(LevelPlayAdInfo adInfo) {}
                        @Override public void onAdDisplayFailed(LevelPlayAdInfo adInfo, LevelPlayAdError error) {}
                        @Override public void onAdClicked(LevelPlayAdInfo adInfo) {}
                        @Override public void onAdExpanded(LevelPlayAdInfo adInfo) {}
                        @Override public void onAdCollapsed(LevelPlayAdInfo adInfo) {}
                        @Override public void onAdLeftApplication(LevelPlayAdInfo adInfo) {}
                    });
                    lpBanners.add(bv);
                    holder.addView(bv, new FrameLayout.LayoutParams(dp(320), dp(50), Gravity.CENTER));
                    bv.loadAd();
                } catch (Throwable ignore) {}
            } });
            return holder;
        }
        AdView av = new AdView(this);
        av.setAdSize(AdSize.BANNER);
        av.setAdUnitId(AD_BANNER);
        av.loadAd(new AdRequest.Builder().build());
        return av;
    }

    protected void adDestroyAll() {
        for (LevelPlayBannerAdView b : lpBanners) { try { b.destroy(); } catch (Throwable ignore) {} }
        lpBanners.clear();
    }

    // مقاس ثابت وتوسيط للبانر (320x50)
    protected LinearLayout.LayoutParams adBannerLp(View av) {
        LinearLayout.LayoutParams lp;
        if (USE_UNITY) lp = new LinearLayout.LayoutParams(dp(320), dp(50));
        else lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        return lp;
    }

    // مكافأة: يُرسَل معرّف المستخدم (dynamicUserId) ليتحقق الخادم من المشاهدة عبر الاستدعاء من الخادم إلى الخادم
    protected void unityRewarded() {
        adStatus(L("جارٍ تحميل الإعلان...", "Loading ad..."), false);
        adRewardEarned = false;
        final int[] st = { 0 };   // 0 = بانتظار، 1 = عُرض، 2 = انتهى
        final Runnable fail = new Runnable() { @Override public void run() {
            if (st[0] == 2) return;
            st[0] = 2;
            adStatus(L("لا توجد إعلانات متاحة حاليًا، عُد بعد قليل.", "No ads are available right now. Please check back soon."), true);
            adEnd();
        } };
        try {
            LevelPlay.setDynamicUserId(lpUserId());
            lpRew = new LevelPlayRewardedAd(UNITY_REWARDED);
            lpRew.setListener(new LevelPlayRewardedAdListener() {
                @Override public void onAdLoaded(LevelPlayAdInfo adInfo) {
                    runOnUiThread(new Runnable() { @Override public void run() {
                        if (st[0] != 0 || isFinishing()) return;
                        try {
                            if (lpRew != null && lpRew.isAdReady()) { st[0] = 1; lpRew.showAd(Ads.this); }
                            else fail.run();
                        } catch (Throwable t) { fail.run(); }
                    } });
                }
                @Override public void onAdLoadFailed(LevelPlayAdError error) { runOnUiThread(fail); }
                @Override public void onAdDisplayed(LevelPlayAdInfo adInfo) {}
                @Override public void onAdDisplayFailed(LevelPlayAdError error, LevelPlayAdInfo adInfo) { runOnUiThread(fail); }
                @Override public void onAdClicked(LevelPlayAdInfo adInfo) {}
                @Override public void onAdInfoChanged(LevelPlayAdInfo adInfo) {}
                @Override public void onAdRewarded(LevelPlayReward reward, LevelPlayAdInfo adInfo) { adRewardEarned = true; }
                @Override public void onAdClosed(LevelPlayAdInfo adInfo) {
                    // قد تصل المكافأة بعد الإغلاق مباشرة؛ نمهل لحظة قبل الحكم
                    new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() { @Override public void run() {
                        if (st[0] == 2) return;
                        st[0] = 2;
                        adFinished();
                    } }, 900);
                }
            });
            lpRew.loadAd();
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() { @Override public void run() {
                if (st[0] == 0) fail.run();
            } }, 20000);
        } catch (Throwable t) { fail.run(); }
    }

    // مفتاح الإعلان البيني (ملء الشاشة): مغلق في البداية لتجميع الجمهور. غيّره إلى true لاحقًا.
    protected static final boolean INTERSTITIAL_ON = false;
    @Override protected void adInterstitial() {
        if (!INTERSTITIAL_ON) return;
        adInterstitialThen(null);
    }

    // بيني: يعمل مستقلًا عن INTERSTITIAL_ON. يُستدعى done (إن وُجد) دائمًا مرة واحدة.
    @Override protected void adInterstitialThen(final Runnable done) {
        final boolean[] fin = { false };
        final boolean[] shown = { false };
        final Runnable once = new Runnable() { @Override public void run() {
            synchronized (fin) { if (fin[0]) return; fin[0] = true; }
            if (done != null) runOnUiThread(done);
        } };
        if (!USE_UNITY || uid == null || isFinishing() || System.currentTimeMillis() - unityInterAt < 5 * 60 * 1000L) { once.run(); return; }
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() { @Override public void run() { if (!shown[0]) once.run(); } }, 4000);
        fetchTier(new TierCb() { @Override public void on(int tier) {
            if (tier >= 1) { once.run(); return; }
            unityInit(new Runnable() { @Override public void run() {
                try {
                    lpInter = new LevelPlayInterstitialAd(UNITY_INTERSTITIAL);
                    lpInter.setListener(new LevelPlayInterstitialAdListener() {
                        @Override public void onAdLoaded(LevelPlayAdInfo adInfo) {
                            runOnUiThread(new Runnable() { @Override public void run() {
                                if (isFinishing()) { once.run(); return; }
                                try {
                                    if (lpInter != null && lpInter.isAdReady()) { shown[0] = true; unityInterAt = System.currentTimeMillis(); lpInter.showAd(Ads.this); }
                                    else once.run();
                                } catch (Throwable t) { once.run(); }
                            } });
                        }
                        @Override public void onAdLoadFailed(LevelPlayAdError error) { once.run(); }
                        @Override public void onAdDisplayed(LevelPlayAdInfo adInfo) {}
                        @Override public void onAdDisplayFailed(LevelPlayAdError error, LevelPlayAdInfo adInfo) { once.run(); }
                        @Override public void onAdClicked(LevelPlayAdInfo adInfo) {}
                        @Override public void onAdClosed(LevelPlayAdInfo adInfo) { once.run(); }
                        @Override public void onAdInfoChanged(LevelPlayAdInfo adInfo) {}
                    });
                    lpInter.loadAd();
                } catch (Throwable t) { once.run(); }
            } });
        } });
    }

    // ---------- إعلان فتح التطبيق (App Open) ----------
    protected static final String AD_APP_OPEN = "ca-app-pub-3940256099942544/9257395921";
    protected static final long AD_OPEN_GAP_MS = 0L;                    // 0 = في كل فتح (غيّره لعدد ميلي ثانية لتحديد فاصل)
    protected static final long AD_OPEN_WAIT_MS = 6000L;                // إن تأخر التحميل أكثر من هذا لا نعرضه
    protected static final long AD_OPEN_AWAY_MS = 60 * 1000L;           // العودة من الخلفية تُحسب فتحًا جديدًا بعد دقيقة على الأقل
    protected static boolean adOpenTried = false;                       // مرة واحدة لكل تشغيل
    protected long adOpenStopAt = 0;

    // يُستدعى مرة عند بناء الشاشة الرئيسية. لا يظهر في أول فتح بعد التثبيت.
    protected void adOpenStart() {
        if (true) return;   // معطّل: لا توجد وحدة App Open في حساب AdMob الجديد
        if (adOpenTried) return;
        adOpenTried = true;
        try {
            SharedPreferences sp = getSharedPreferences("zn_adopen", MODE_PRIVATE);
            long now = System.currentTimeMillis();
            if (sp.getLong("first", 0) == 0) { sp.edit().putLong("first", now).apply(); return; }
            adOpenLoad();
        } catch (Throwable ignore) {}
    }

    @Override protected void onStop() { super.onStop(); adOpenStopAt = System.currentTimeMillis(); }
    // العودة إلى التطبيق بعد غياب أكثر من دقيقة (وليس من منتقي الصور أو الشراء)
    @Override protected void onRestart() {
        super.onRestart();
        if (adOpenTried && adOpenStopAt > 0 && System.currentTimeMillis() - adOpenStopAt >= AD_OPEN_AWAY_MS) adOpenLoad();
    }

    protected void adOpenLoad() {
        try {
            final SharedPreferences sp = getSharedPreferences("zn_adopen", MODE_PRIVATE);
            final long t0 = System.currentTimeMillis();
            if (t0 - sp.getLong("last", 0) < AD_OPEN_GAP_MS) return;
            adInitSdk(new Runnable() { @Override public void run() {
                try {
                    AppOpenAd.load(Ads.this, AD_APP_OPEN, new AdRequest.Builder().build(), new AppOpenAd.AppOpenAdLoadCallback() {
                        @Override public void onAdLoaded(AppOpenAd ad) {
                            if (System.currentTimeMillis() - t0 > AD_OPEN_WAIT_MS || isFinishing()) return;
                            ad.setFullScreenContentCallback(new FullScreenContentCallback() {
                                @Override public void onAdShowedFullScreenContent() {
                                    sp.edit().putLong("last", System.currentTimeMillis()).apply();
                                }
                            });
                            try { ad.show(Ads.this); } catch (Throwable ignore) {}
                        }
                        @Override public void onAdFailedToLoad(LoadAdError e) { }
                    });
                } catch (Throwable ignore) {}
            } });
        } catch (Throwable ignore) {}
    }

    protected boolean adInit = false, adBusy = false, adBannerOn = false, adRewardEarned = false;
    protected long adLastShown = 0;
    protected Dialog adDlg;
    protected TextView adStatus, adWatchBtn;
    protected LinearLayout adProg;
    protected View adSlot;

    // إعلانات مناسبة للعمر: من هو دون 18 يحصل على إعلانات غير مخصصة وبحد أقصى تصنيف T
    protected void adApplyAudience() {
        if (USE_UNITY) { unityApplyPrivacy(); return; }
        try {
            RequestConfiguration.Builder b = MobileAds.getRequestConfiguration().toBuilder();
            if (Boolean.FALSE.equals(myAdult)) {
                b.setTagForUnderAgeOfConsent(RequestConfiguration.TAG_FOR_UNDER_AGE_OF_CONSENT_TRUE);
                b.setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_T);
            } else {
                b.setTagForUnderAgeOfConsent(RequestConfiguration.TAG_FOR_UNDER_AGE_OF_CONSENT_UNSPECIFIED);
                b.setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_UNSPECIFIED);
            }
            MobileAds.setRequestConfiguration(b.build());
        } catch (Throwable ignore) {}
    }
    @Override protected void onAdultKnown() { adApplyAudience(); }

    protected void adInitSdk(final Runnable then) {
        if (USE_UNITY) { unityInit(then); return; }
        if (adInit) { then.run(); return; }
        adApplyAudience();
        try {
            MobileAds.initialize(this, new OnInitializationCompleteListener() {
                @Override public void onInitializationComplete(InitializationStatus s) { adInit = true; then.run(); }
            });
        } catch (Throwable e) { adStatus(L("تعذّر تهيئة الإعلانات", "Could not start ads"), true); }
    }

    protected void adStatus(String msg, boolean err) {
        if (adStatus == null) { if (msg != null && msg.length() > 0) toast(msg); return; }
        adStatus.setText(msg == null ? "" : msg);
        adStatus.setTextColor(err ? 0xFFFF6B6B : 0xFF94A3B8);
    }

    protected void adButton(boolean disabled, String label) {
        if (adWatchBtn == null) return;
        adWatchBtn.setEnabled(!disabled);
        adWatchBtn.setAlpha(disabled ? 0.6f : 1f);
        if (label != null) adWatchBtn.setText(label);
    }

    // ---------- صفحة «اربح كورة» ----------
    protected TextView adBalTv, adCdTv;
    protected LinearLayout adStats;
    protected android.widget.ScrollView adSv;
    protected long adNextAt = 0;
    protected boolean adTickOn = false;

    // أيقونات خطية بسيطة (بدون إيموجي): 0 = تشغيل، 1 = صح، 2 = كرة، 3 = لهب
    protected View adIcon(final int kind, int sizeDp, final int color) {
        View v = new View(this) {
            @Override protected void onDraw(Canvas cv) {
                float w = getWidth(), h = getHeight(), s = Math.min(w, h);
                Paint pt = new Paint(Paint.ANTI_ALIAS_FLAG);
                pt.setStyle(Paint.Style.STROKE); pt.setColor(color);
                pt.setStrokeWidth(s * 0.09f); pt.setStrokeCap(Paint.Cap.ROUND); pt.setStrokeJoin(Paint.Join.ROUND);
                float ox = (w - s) / 2f, oy = (h - s) / 2f;
                Path p = new Path();
                if (kind == 0) {
                    cv.drawRoundRect(new RectF(ox + s * 0.08f, oy + s * 0.14f, ox + s * 0.92f, oy + s * 0.74f), s * 0.12f, s * 0.12f, pt);
                    p.moveTo(ox + s * 0.42f, oy + s * 0.28f); p.lineTo(ox + s * 0.64f, oy + s * 0.44f); p.lineTo(ox + s * 0.42f, oy + s * 0.60f); p.close();
                    cv.drawPath(p, pt);
                    cv.drawLine(ox + s * 0.34f, oy + s * 0.88f, ox + s * 0.66f, oy + s * 0.88f, pt);
                } else if (kind == 1) {
                    p.moveTo(ox + s * 0.2f, oy + s * 0.52f); p.lineTo(ox + s * 0.42f, oy + s * 0.72f); p.lineTo(ox + s * 0.8f, oy + s * 0.3f);
                    cv.drawPath(p, pt);
                } else if (kind == 2) {
                    cv.drawCircle(ox + s / 2f, oy + s / 2f, s * 0.42f, pt);
                    p.moveTo(ox + s * 0.5f, oy + s * 0.32f); p.lineTo(ox + s * 0.66f, oy + s * 0.44f); p.lineTo(ox + s * 0.6f, oy + s * 0.64f);
                    p.lineTo(ox + s * 0.4f, oy + s * 0.64f); p.lineTo(ox + s * 0.34f, oy + s * 0.44f); p.close();
                    cv.drawPath(p, pt);
                } else {
                    p.moveTo(ox + s * 0.5f, oy + s * 0.08f);
                    p.cubicTo(ox + s * 0.78f, oy + s * 0.3f, ox + s * 0.84f, oy + s * 0.5f, ox + s * 0.78f, oy + s * 0.68f);
                    p.cubicTo(ox + s * 0.72f, oy + s * 0.9f, ox + s * 0.28f, oy + s * 0.9f, ox + s * 0.22f, oy + s * 0.68f);
                    p.cubicTo(ox + s * 0.18f, oy + s * 0.52f, ox + s * 0.34f, oy + s * 0.4f, ox + s * 0.5f, oy + s * 0.08f);
                    cv.drawPath(p, pt);
                }
            }
        };
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        return v;
    }

    protected GradientDrawable adCard(int fill, int stroke, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill); g.setCornerRadius(dp(radiusDp)); g.setStroke(dp(1), stroke);
        return g;
    }

    protected LinearLayout adWatchLabel(String text) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER);
        r.addView(adIcon(0, 22, Color.WHITE));
        TextView t = txt(text, Color.WHITE, 17, true);
        t.setPadding(dp(10), 0, 0, 0);
        r.addView(t);
        return r;
    }

    protected void openAdsPage() {
        if (adDlg != null) return;
        final Dialog d = sheetDialog(true);
        adDlg = d;
        d.getWindow().setBackgroundDrawable(new ColorDrawable(NAVY));
        lbDirection(d);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), statusH() + dp(6), dp(18), navH() + dp(20));
        root.addView(backBtn(new Runnable() { @Override public void run() { d.dismiss(); } }));
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        adSv = sv;
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(0, dp(10), 0, dp(10));
        ImageView coin = lbCoin(72);
        c.addView(coin, new LinearLayout.LayoutParams(dp(72), dp(72)));
        TextView h = txt(L("اجمع كورة مجانية", "Get free Kora"), 0xFFF8FAFC, 22, true);
        h.setGravity(Gravity.CENTER);
        c.addView(h, lpm(0, 8, 0, 4));
        TextView p = txt(L("شاهد إعلانًا قصيرًا واحصل على كورة.", "Watch a short ad and get Kora."), 0xFF94A3B8, 15, false);
        p.setGravity(Gravity.CENTER);
        c.addView(p, lpm(0, 0, 0, 12));
        // شارة الرصيد
        LinearLayout bal = new LinearLayout(this);
        bal.setOrientation(LinearLayout.HORIZONTAL);
        bal.setGravity(Gravity.CENTER_VERTICAL);
        bal.setPadding(dp(18), dp(8), dp(18), dp(8));
        bal.setBackground(adCard(0x24F5C35A, 0x8CF5C35A, 24));
        bal.addView(adIcon(2, 22, 0xFFF5C35A));
        adBalTv = txt(String.format(T("رصيدك: %s كورة"), "..."), 0xFFF5C35A, 16, true);
        adBalTv.setPadding(dp(8), 0, 0, 0);
        bal.addView(adBalTv);
        LinearLayout.LayoutParams balLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        balLp.setMargins(0, 0, 0, dp(14));
        c.addView(bal, balLp);
        adProg = new LinearLayout(this);
        adProg.setOrientation(LinearLayout.VERTICAL);
        adProg.setGravity(Gravity.CENTER_HORIZONTAL);
        c.addView(adProg, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        adCdTv = txt("", 0xFF94A3B8, 14, false);
        adCdTv.setGravity(Gravity.CENTER);
        adCdTv.setBackground(adCard(0x14FFFFFF, 0x26FFFFFF, 16));
        adCdTv.setPadding(dp(12), dp(12), dp(12), dp(12));
        c.addView(adCdTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        adWatchBtn = txt("", Color.WHITE, 17, true);
        adWatchBtn.setGravity(Gravity.CENTER);
        adWatchBtn.setPadding(dp(30), dp(16), dp(30), dp(16));
        adWatchBtn.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] { 0xFF14206B, 0xFF2C4BB5, 0xFFF5C35A }) {{ setCornerRadius(dp(16)); }});
        adWatchBtn.setMinWidth(dp(220));
        adWatchBtn.setText(T("شاهد الإعلان"));
        adWatchBtn.setCompoundDrawablePadding(dp(10));
        adWatchBtn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { adWatch(); } });
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bl.setMargins(0, dp(14), 0, 0);
        c.addView(adWatchBtn, bl);
        adStatus = txt("", 0xFF94A3B8, 14, false);
        adStatus.setGravity(Gravity.CENTER);
        adStatus.setMinHeight(dp(22));
        c.addView(adStatus, lpm(0, 14, 0, 0));
        sv.addView(c);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        d.setContentView(root);
        d.setOnDismissListener(new DialogInterface.OnDismissListener() { @Override public void onDismiss(DialogInterface di) { if (adDlg == d) { adDlg = null; adStatus = null; adWatchBtn = null; adProg = null; adBalTv = null; adCdTv = null; adSv = null; adTickOn = false; } } });
        d.show();
        adInitSdk(new Runnable() { @Override public void run() {} });
        adRenderProgress(null);
    }

    protected JSONObject adGetProgress() {
        try {
            JSONObject o = rmRow(rpc("my_ad_status", "{}"));
            if (o != null) return o;
        } catch (Exception e) {}
        try { return rmRow(rpc("my_ad_progress", "{}")); } catch (Exception e) { return null; }
    }

    protected long adGetPoints() {
        try {
            JSONArray a = new JSONArray(get("users?select=points&user_id=eq." + uid));
            if (a.length() > 0) return a.getJSONObject(0).optLong("points", 0);
        } catch (Exception ignore) {}
        return -1;
    }

    protected View adStatBox(String big, String small, int iconKind) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(8), dp(12), dp(8), dp(12));
        b.setBackground(adCard(0x14FFFFFF, 0x33FFFFFF, 16));
        TextView a = txt(big, 0xFFF5C35A, 24, true);
        a.setGravity(Gravity.CENTER);
        a.setTextDirection(View.TEXT_DIRECTION_LTR);
        TextView s = txt(small, 0xFF94A3B8, 12, false);
        s.setGravity(Gravity.CENTER);
        b.addView(a);
        b.addView(s);
        return b;
    }

    protected void adTick() {
        if (adCdTv == null) return;
        long left = adNextAt - System.currentTimeMillis();
        if (left <= 0) {
            adCdTv.setText(T("الإعلان التالي متاح الآن"));
            adCdTv.setTextColor(0xFF7CE3A1);
            if (!adBusy) adButton(false, null);
            return;
        }
        long s = (left + 999) / 1000;
        String tm = String.format(java.util.Locale.US, "%02d:%02d", s / 60, s % 60);
        adCdTv.setText(String.format(T("الإعلان التالي متاح بعد %s"), tm));
        adCdTv.setTextColor(0xFFF5C35A);
        if (!adBusy) adButton(true, null);
        if (adTickOn) return;
    }

    protected void adStartTicker() {
        if (adTickOn || adProg == null) return;
        adTickOn = true;
        adProg.postDelayed(new Runnable() { @Override public void run() {
            if (!adTickOn || adProg == null) { adTickOn = false; return; }
            adTick();
            adProg.postDelayed(this, 1000);
        } }, 1000);
    }

    protected void adRenderProgress(final JSONObject given) {
        pool.execute(new Runnable() { @Override public void run() {
            final JSONObject p = given != null ? given : adGetProgress();
            final long pts = adGetPoints();
            runOnUiThread(new Runnable() { @Override public void run() {
                if (adProg == null) return;
                adProg.removeAllViews();
                if (adBalTv != null && pts >= 0) adBalTv.setText(String.format(T("رصيدك: %s كورة"), String.valueOf(pts)));
                if (p == null) return;
                int per = p.optInt("per", 5), prog = p.optInt("progress", 0), total = p.optInt("total", 0);
                int hc = p.optInt("hour_count", 0), hl = p.optInt("hour_limit", 0), dc = p.optInt("day_count", 0), dl = p.optInt("day_limit", 0);
                int today = p.optInt("coins_today", 0), streak = p.optInt("streak", 0), nextIn = p.optInt("next_in", 0);
                final boolean hasStatus = p.has("hour_limit");
                // بطاقة التقدّم + الشريط
                LinearLayout card = new LinearLayout(Ads.this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(16), dp(14), dp(16), dp(16));
                card.setBackground(adCard(0x14FFFFFF, 0x33FFFFFF, 18));
                LinearLayout top = new LinearLayout(Ads.this);
                top.setOrientation(LinearLayout.HORIZONTAL);
                TextView t1 = txt(T("التقدّم نحو الكورة القادمة"), 0xFFF8FAFC, 14, false);
                top.addView(t1, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView t2 = txt(prog + " / " + per, 0xFFF5C35A, 15, true);
                t2.setTextDirection(View.TEXT_DIRECTION_LTR);
                top.addView(t2);
                card.addView(top);
                FrameLayout bar = new FrameLayout(Ads.this);
                bar.setBackground(adCard(0x26FFFFFF, 0, 6));
                View fill = new View(Ads.this);
                fill.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] { 0xFF2C4BB5, 0xFFF5C35A }) {{ setCornerRadius(dp(6)); }});
                int pct = per > 0 ? Math.max(prog * 100 / per, prog > 0 ? 4 : 0) : 0;
                final int pctF = pct;
                final FrameLayout barF = bar;
                final View fillF = fill;
                bar.addView(fill, new FrameLayout.LayoutParams(0, dp(10)));
                LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(10));
                bp.setMargins(0, dp(12), 0, 0);
                card.addView(bar, bp);
                bar.post(new Runnable() { @Override public void run() {
                    ViewGroup.LayoutParams fl = fillF.getLayoutParams();
                    fl.width = barF.getWidth() * pctF / 100;
                    fillF.setLayoutParams(fl);
                } });
                TextView t3 = txt(String.format(T("شاهدت %s إعلانًا"), String.valueOf(total)), 0xFF94A3B8, 12, false);
                t3.setPadding(0, dp(8), 0, 0);
                card.addView(t3);
                adProg.addView(card, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                if (hasStatus) {
                    LinearLayout two = new LinearLayout(Ads.this);
                    two.setOrientation(LinearLayout.HORIZONTAL);
                    LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    a.setMargins(dp(5), 0, dp(5), 0);
                    LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    b.setMargins(dp(5), 0, dp(5), 0);
                    two.addView(adStatBox(hc + " / " + hl, T("إعلانات هذه الساعة"), 0), a);
                    two.addView(adStatBox(dc + " / " + dl, T("إعلانات اليوم"), 0), b);
                    LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    tl.setMargins(-dp(5), dp(10), -dp(5), dp(10));
                    adProg.addView(two, tl);
                    // كسبت اليوم + السلسلة
                    LinearLayout two2 = new LinearLayout(Ads.this);
                    two2.setOrientation(LinearLayout.HORIZONTAL);
                    LinearLayout.LayoutParams a2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    a2.setMargins(dp(5), 0, dp(5), 0);
                    LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    b2.setMargins(dp(5), 0, dp(5), 0);
                    two2.addView(adStatBox("+" + today, T("كسبت اليوم (كورة)"), 2), a2);
                    two2.addView(adStatBox(String.valueOf(streak), T("أيام متتالية"), 3), b2);
                    LinearLayout.LayoutParams tl2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    tl2.setMargins(-dp(5), 0, -dp(5), dp(10));
                    adProg.addView(two2, tl2);
                }
                if (adSv != null) adSv.post(new Runnable() { @Override public void run() { if (adSv != null) adSv.scrollTo(0, 0); } });
                adNextAt = System.currentTimeMillis() + nextIn * 1000L;
                adTick();
                adStartTicker();
            } });
        } });
    }

    protected void adWatch() {
        if (adBusy) return;
        if (uid == null) { adStatus(L("سجّل الدخول أولاً.", "Please sign in first."), true); return; }
        if (USE_UNITY && !UNITY_REWARD_ON) { adStatus(L("مكافآت الإعلانات ستتوفر قريبًا.", "Ad rewards will be available soon."), false); return; }
        long wait = AD_COOLDOWN_MS - (System.currentTimeMillis() - adLastShown);
        if (wait > 0) {
            long s = (wait + 999) / 1000;
            adStatus(L("انتظر " + s + T(" ثانية قبل الإعلان التالي."), "Wait " + s + "s before the next ad."), true);
            return;
        }
        adBusy = true;
        adButton(true, L("جارٍ التحضير...", "Preparing..."));
        adStatus("", false);
        adLastShown = System.currentTimeMillis();
        adInitSdk(new Runnable() { @Override public void run() { adLoadAndShow(); } });
    }

    protected void adEnd() {
        adBusy = false;
        adButton(false, T("شاهد الإعلان"));
    }

    protected void adLoadAndShow() {
        if (USE_UNITY) { unityRewarded(); return; }
        adStatus(L("جارٍ تحميل الإعلان...", "Loading ad..."), false);
        adRewardEarned = false;
        try {
            RewardedAd.load(this, AD_REWARDED, new AdRequest.Builder().build(), new RewardedAdLoadCallback() {
                @Override public void onAdFailedToLoad(LoadAdError e) {
                    adStatus(L("لا توجد إعلانات متاحة حاليًا، عُد بعد قليل.", "No ads are available right now. Please check back soon.") + " (" + e.getCode() + ")", true);
                    adEnd();
                }
                @Override public void onAdLoaded(RewardedAd ad) {
                    try {
                        ad.setServerSideVerificationOptions(new ServerSideVerificationOptions.Builder().setUserId(String.valueOf(uid == null ? "guest" : uid)).setCustomData("manual").build());
                        ad.setFullScreenContentCallback(new FullScreenContentCallback() {
                            @Override public void onAdDismissedFullScreenContent() { adFinished(); }
                            @Override public void onAdFailedToShowFullScreenContent(AdError e) {
                                adStatus(L("لا توجد إعلانات متاحة حاليًا، عُد بعد قليل.", "No ads are available right now. Please check back soon."), true);
                                adEnd();
                            }
                        });
                        ad.show(Ads.this, new OnUserEarnedRewardListener() {
                            @Override public void onUserEarnedReward(RewardItem item) { adRewardEarned = true; }
                        });
                    } catch (Throwable t) {
                        adStatus(L("لا توجد إعلانات متاحة حاليًا، عُد بعد قليل.", "No ads are available right now. Please check back soon."), true);
                        adEnd();
                    }
                }
            });
        } catch (Throwable t) {
            adStatus(L("لا توجد إعلانات متاحة حاليًا، عُد بعد قليل.", "No ads are available right now. Please check back soon."), true);
            adEnd();
        }
    }

    protected void adFinished() {
        boolean ok = adRewardEarned;
        adEnd();
        if (ok) { adStatus(L("جارٍ التحقق من المكافأة...", "Verifying reward..."), false); adWaitForPoints(); }
        else adStatus(L("لم تكتمل مشاهدة الإعلان، لذلك لا توجد مكافأة.", "Ad was not completed, no reward."), true);
    }

    // ينتظر تسجيل الإعلان في الخادم ثم يعرض التقدّم نحو الكورة التالية
    protected void adWaitForPoints() {
        pool.execute(new Runnable() { @Override public void run() {
            JSONObject b0 = adGetProgress();
            long t0 = b0 == null ? -1 : b0.optLong("total", 0);
            for (int i = 0; i < 6; i++) {
                try { Thread.sleep(2500); } catch (Exception ignore) {}
                final JSONObject p = adGetProgress();
                if (p != null && t0 >= 0 && p.optLong("total", 0) > t0) {
                    final int prog = p.optInt("progress", 0), per = p.optInt("per", 5);
                    runOnUiThread(new Runnable() { @Override public void run() {
                        loadBalance();
                        adRenderProgress(p);
                        adStatus(prog == 0 ? T("حصلت على +1 كورة") : String.format(T("تم. التقدّم: %1$s من %2$s إعلانات للكورة القادمة"), String.valueOf(prog), String.valueOf(per)), false);
                    } });
                    return;
                }
            }
            runOnUiThread(new Runnable() { @Override public void run() { adStatus(L("إذا لم يُسجَّل الإعلان خلال دقيقة، افتح الصفحة مرة أخرى.", "If the ad is not counted within a minute, reopen this page."), false); } });
        } });
    }

    // ---------- البانر (أسفل الصفحة الرئيسية فوق الشريط السفلي؛ المشترك لا يراه) ----------
    protected final Runnable startBanner = new Runnable() {
        @Override public void run() { adShowBanner(); }
    };

    // زر النشر العائم يرتفع فوق البانر كي لا يغطيه
    protected View adFab;
    protected void adFabShift() {
        if (adFab == null || !(adFab.getLayoutParams() instanceof FrameLayout.LayoutParams)) return;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) adFab.getLayoutParams();
        lp.bottomMargin = dp(18) + (adBannerOn ? dp(80) : 0);
        adFab.setLayoutParams(lp);
    }

    // بانر داخل الخلاصة (بين المنشورات): حاوية ثابتة لكل موضع، والإعلان يُحمَّل بعد تهيئة الـSDK
    protected View adFeedView() {
        final LinearLayout slot = new LinearLayout(this);
        slot.setOrientation(LinearLayout.VERTICAL);
        slot.setGravity(Gravity.CENTER_HORIZONTAL);
        slot.setPadding(dp(14), dp(6), dp(14), dp(6));
        TextView lab = txt(L("إعلان", "Ad"), MUTED, 11, true);
        lab.setGravity(Gravity.CENTER);
        slot.addView(lab);
        adInitSdk(new Runnable() { @Override public void run() {
            try {
                View av = adBannerView();
                slot.addView(av, adBannerLp(av));
                TextView sub = txt(L("اشترك لإزالة الإعلانات", "Subscribe to remove ads"), GOLD, 11, true);
                sub.setGravity(Gravity.CENTER);
                sub.setPadding(dp(10), dp(3), dp(10), dp(3));
                sub.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openSubscriptions(); } });
                slot.addView(sub);
            } catch (Throwable e) { slot.setVisibility(View.GONE); }
        } });
        return slot;
    }

    // إعلان أصلي (Native) داخل الردود: بطاقة بتصميم التطبيق مع شارة «إعلان» واضحة
    protected void adNativeDestroy() {
        for (NativeAd a : adNativeList) { try { a.destroy(); } catch (Throwable ignore) {} }
        adNativeList.clear();
        for (Object a : lpNatives) { try { a.getClass().getMethod("destroyAd").invoke(a); } catch (Throwable ignore) {} }
        lpNatives.clear();
    }
    protected View adNativeView() {
        final LinearLayout slot = new LinearLayout(this);
        slot.setOrientation(LinearLayout.VERTICAL);
        slot.setPadding(dp(14), dp(12), dp(14), dp(8));
        slot.setVisibility(View.GONE);
        if (USE_UNITY) return UNITY_NATIVE_ON ? lpNativeCard(null, 8000) : slot;
        if (AD_NATIVE.length() == 0) return slot;
        adInitSdk(new Runnable() { @Override public void run() {
            try {
                AdLoader loader = new AdLoader.Builder(Ads.this, AD_NATIVE)
                    .forNativeAd(new NativeAd.OnNativeAdLoadedListener() {
                        @Override public void onNativeAdLoaded(NativeAd ad) {
                            if (isDestroyed()) { ad.destroy(); return; }
                            adNativeList.add(ad);
                            slot.removeAllViews();
                            slot.addView(adNativeCard(ad));
                            slot.setVisibility(View.VISIBLE);
                        }
                    })
                    .withAdListener(new AdListener() {
                        @Override public void onAdFailedToLoad(LoadAdError e) { slot.setVisibility(View.GONE); }
                    })
                    .build();
                loader.loadAd(new AdRequest.Builder().build());
            } catch (Throwable e) { slot.setVisibility(View.GONE); }
        } });
        return slot;
    }
    // ---------- إعلان Native عبر LevelPlay (ironSource) ----------
    // يُستدعى بالانعكاس (Reflection) عمدًا: إن اختلف اسم فئة في المكتبة لا ينكسر البناء، فقط لا يظهر الإعلان.
    protected static final boolean UNITY_NATIVE_ON = true;
    protected static int lpNativeFails = 0;
    protected static final boolean LP_DEBUG = false;   // يُظهر سبب غياب إعلان Native على الشاشة (للاختبار فقط)
    protected String lpNativeErr = "no callback in time";
    protected final List<Object> lpNatives = new ArrayList<Object>();
    protected static final String LPN = "com.ironsource.mediationsdk.ads.nativead.";
    protected static final String LPN2 = "com.unity3d.mediation.nativead.";

    protected static Class<?> lpCls(String... names) {
        for (String n : names) { try { return Class.forName(n); } catch (Throwable ignore) {} }
        return null;
    }
    protected static Object lpGet(Object o, String m) {
        try { return o == null ? null : o.getClass().getMethod(m).invoke(o); } catch (Throwable t) { return null; }
    }
    protected static boolean lpSet(Object o, String m, Object arg) {
        try {
            for (java.lang.reflect.Method me : o.getClass().getMethods()) {
                Class<?>[] pt = me.getParameterTypes();
                if (me.getName().equals(m) && pt.length == 1 && (arg == null || pt[0].isInstance(arg))) { me.invoke(o, arg); return true; }
            }
        } catch (Throwable ignore) {}
        return false;
    }

    // يرجع حاوية مخفية، تظهر عند نجاح تحميل الإعلان. onFail (اختياري) يُستدعى مرة واحدة إن فشل أو تأخر.
    protected View lpNativeCard(final Runnable onFail, final long timeoutMs) {
        final LinearLayout slot = new LinearLayout(this);
        slot.setOrientation(LinearLayout.VERTICAL);
        slot.setPadding(dp(14), dp(12), dp(14), dp(8));
        slot.setVisibility(View.GONE);
        final boolean[] ended = { false };
        final boolean[] fb = { false };
        final Runnable finalFail = new Runnable() { @Override public void run() {
            if (ended[0]) return;
            ended[0] = true;
            lpNativeFails++;
            slot.setVisibility(View.GONE);
            if (LP_DEBUG) { try { Toast.makeText(Ads.this, "Native: " + lpNativeErr, Toast.LENGTH_LONG).show(); } catch (Throwable ignore) {} }
            if (onFail != null) onFail.run();
        } };
        // عند فشل الإعلان الأصلي: نجرّب إعلان مربّع كبير (للصفحة الكاملة فقط) ثم بانر عادي، ثم نفشل نهائيًا
        final Runnable fail = new Runnable() { @Override public void run() {
            if (ended[0]) return;
            if (!fb[0]) { fb[0] = true; lpBannerFallback(slot, finalFail, ended, onFail != null ? 1 : 2); }
            else finalFail.run();
        } };
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() { @Override public void run() {
            if (!ended[0] && slot.getVisibility() != View.VISIBLE) finalFail.run();
        } }, timeoutMs);
        fetchTier(new TierCb() { @Override public void on(int tier) {
            if (tier >= 1) { ended[0] = true; if (LP_DEBUG) lpNativeErr = "tier>=1 (subscriber)"; if (onFail != null) runOnUiThread(onFail); return; }
            unityInit(new Runnable() { @Override public void run() {
                runOnUiThread(new Runnable() { @Override public void run() {
                    try { lpNativeLoad(slot, fail, ended); } catch (Throwable t) { lpNativeErr = "load exc " + t; fail.run(); }
                } });
            } });
        } });
        return slot;
    }

    // step 1 = مربّع كبير 300x250 ثم 2 = بانر 320x50 ثم فشل نهائي
    protected void lpBannerFallback(final LinearLayout slot, final Runnable finalFail, final boolean[] ended, final int step) {
        if (ended[0]) return;
        try {
            Object size = LevelPlayAdSize.BANNER;
            int wd = 320, ht = 50;
            if (step == 1) {
                try { size = LevelPlayAdSize.class.getField("MEDIUM_RECTANGLE").get(null); wd = 300; ht = 250; } catch (Throwable t) { size = LevelPlayAdSize.BANNER; }
            }
            if (wd == 320 && step == 1) { lpBannerFallback(slot, finalFail, ended, 2); return; }
            LevelPlayBannerAdView.Config cfg = new LevelPlayBannerAdView.Config.Builder().setAdSize((LevelPlayAdSize) size).build();
            final LevelPlayBannerAdView bv = new LevelPlayBannerAdView(Ads.this, UNITY_BANNER, cfg);
            lpBanners.add(bv);
            slot.removeAllViews();
            slot.setPadding(dp(14), dp(12), dp(14), dp(8));
            slot.setGravity(Gravity.CENTER_HORIZONTAL);
            slot.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            slot.addView(bv, new LinearLayout.LayoutParams(dp(wd), dp(ht)));
            slot.setAlpha(0f);
            slot.setVisibility(View.VISIBLE);
            bv.setBannerListener(new LevelPlayBannerAdViewListener() {
                @Override public void onAdLoaded(LevelPlayAdInfo adInfo) {
                    runOnUiThread(new Runnable() { @Override public void run() {
                        if (ended[0]) return;
                        ended[0] = true; lpNativeFails = 0;
                        slot.setAlpha(1f);
                    } });
                }
                @Override public void onAdLoadFailed(LevelPlayAdError error) {
                    if (LP_DEBUG) lpNativeErr = "fallback" + step + " failed " + String.valueOf(error);
                    runOnUiThread(new Runnable() { @Override public void run() {
                        if (ended[0]) return;
                        try { slot.removeAllViews(); slot.setAlpha(1f); slot.setVisibility(View.GONE); } catch (Throwable ignore) {}
                        if (step == 1) lpBannerFallback(slot, finalFail, ended, 2); else finalFail.run();
                    } });
                }
                @Override public void onAdDisplayed(LevelPlayAdInfo adInfo) {}
                @Override public void onAdDisplayFailed(LevelPlayAdInfo adInfo, LevelPlayAdError error) {}
                @Override public void onAdClicked(LevelPlayAdInfo adInfo) {}
                @Override public void onAdExpanded(LevelPlayAdInfo adInfo) {}
                @Override public void onAdCollapsed(LevelPlayAdInfo adInfo) {}
                @Override public void onAdLeftApplication(LevelPlayAdInfo adInfo) {}
            });
            bv.loadAd();
        } catch (Throwable t) {
            lpNativeErr = "fallback exc " + t;
            if (step == 1) lpBannerFallback(slot, finalFail, ended, 2); else finalFail.run();
        }
    }

    protected void lpNativeLoad(final LinearLayout slot, final Runnable fail, final boolean[] ended) throws Exception {
        Class<?> adC = lpCls(LPN + "LevelPlayNativeAd", LPN2 + "LevelPlayNativeAd");
        Class<?> bC = lpCls(LPN + "LevelPlayNativeAd$Builder", LPN2 + "LevelPlayNativeAd$Builder");
        Class<?> lC = lpCls(LPN + "LevelPlayNativeAdListener", LPN2 + "LevelPlayNativeAdListener");
        if (adC == null || bC == null || lC == null) { lpNativeErr = "class missing ad=" + (adC != null) + " builder=" + (bC != null) + " listener=" + (lC != null); fail.run(); return; }
        Object listener = java.lang.reflect.Proxy.newProxyInstance(lC.getClassLoader(), new Class<?>[] { lC }, new java.lang.reflect.InvocationHandler() {
            @Override public Object invoke(Object proxy, java.lang.reflect.Method m, Object[] args) {
                String n = m.getName();
                if (m.getDeclaringClass() == Object.class) {
                    if (n.equals("equals")) return Boolean.valueOf(args != null && args.length > 0 && proxy == args[0]);
                    if (n.equals("hashCode")) return Integer.valueOf(System.identityHashCode(proxy));
                    return "lpNativeListener";
                }
                if (n.equals("onAdLoaded") && args != null && args.length > 0) {
                    final Object ad = args[0];
                    runOnUiThread(new Runnable() { @Override public void run() {
                        try {
                            if (ended[0] || isFinishing() || isDestroyed()) return;
                            lpNativeShow(slot, ad);
                            ended[0] = true;
                            lpNativeFails = 0;
                        } catch (Throwable t) { lpNativeErr = "show exc " + t; fail.run(); }
                    } });
                } else if (n.equals("onAdLoadFailed")) {
                    try { lpNativeErr = "load failed " + (args != null && args.length > 1 ? String.valueOf(args[1]) : ""); } catch (Throwable ignore) {}
                    runOnUiThread(fail);
                }
                return null;
            }
        });
        Object b = bC.getConstructor().newInstance();
        lpSet(b, "withListener", listener);
        Object ad = bC.getMethod("build").invoke(b);
        lpNatives.add(ad);
        adC.getMethod("loadAd").invoke(ad);
    }

    protected void lpNativeShow(LinearLayout slot, Object ad) throws Exception {
        Class<?> nlC = lpCls(LPN + "NativeAdLayout", LPN2 + "NativeAdLayout");
        Class<?> mvC = lpCls(LPN + "LevelPlayMediaView", LPN2 + "LevelPlayMediaView");
        Object titleO = lpGet(ad, "getTitle");
        if (nlC == null || titleO == null) throw new IllegalStateException("native");
        ViewGroup nl = (ViewGroup) nlC.getConstructor(Context.class).newInstance(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(14), dp(14), dp(12));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] { 0xFF111A4A, 0xFF0D1540 });
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(1), 0x33F5C35A);
        card.setBackground(bg);
        LinearLayout hd = new LinearLayout(this);
        hd.setGravity(Gravity.CENTER_VERTICAL);
        ImageView icon = new ImageView(this);
        icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Object ic = lpGet(ad, "getIcon");
        Object dr = lpGet(ic, "getDrawable");
        if (dr instanceof android.graphics.drawable.Drawable) icon.setImageDrawable((android.graphics.drawable.Drawable) dr);
        else icon.setVisibility(View.GONE);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(44), dp(44));
        ilp.setMarginEnd(dp(10));
        hd.addView(icon, ilp);
        TextView head = tv(Color.WHITE, 15, true);
        head.setText(String.valueOf(titleO));
        head.setMaxLines(2);
        hd.addView(head, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView badge = tv(0xFFC9D1FF, 10, true);
        badge.setText(L("إعلان", "Ad"));
        badge.setPadding(dp(8), dp(2), dp(8), dp(2));
        GradientDrawable bgd = new GradientDrawable();
        bgd.setColor(0xFF2A3258);
        bgd.setCornerRadius(dp(6));
        badge.setBackground(bgd);
        hd.addView(badge);
        card.addView(hd);
        TextView body = tv(0xFFD6DCF5, 13, false);
        Object bodyO = lpGet(ad, "getBody");
        if (bodyO != null) { body.setText(String.valueOf(bodyO)); body.setMaxLines(3); body.setPadding(0, dp(8), 0, 0); card.addView(body); }
        View mv = null;
        if (mvC != null) {
            try {
                mv = (View) mvC.getConstructor(Context.class).newInstance(this);
                LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(170));
                mlp.topMargin = dp(10);
                card.addView(mv, mlp);
            } catch (Throwable t) { mv = null; }
        }
        TextView cta = tv(NAVY, 14, true);
        cta.setGravity(Gravity.CENTER);
        GradientDrawable cg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] { GOLD, 0xFFFDE9A8 });
        cg.setCornerRadius(dp(14));
        cta.setBackground(cg);
        cta.setPadding(0, dp(10), 0, dp(10));
        Object ctaO = lpGet(ad, "getCallToAction");
        if (ctaO != null) {
            cta.setText(String.valueOf(ctaO));
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.topMargin = dp(10);
            card.addView(cta, clp);
        }
        nl.addView(card);
        lpSet(nl, "setTitleView", head);
        lpSet(nl, "setBodyView", body);
        lpSet(nl, "setIconView", icon);
        if (mv != null) lpSet(nl, "setMediaView", mv);
        lpSet(nl, "setCallToActionView", cta);
        lpSet(nl, "registerNativeAdViews", ad);
        LinearLayout out = new LinearLayout(this);
        out.setOrientation(LinearLayout.VERTICAL);
        out.addView(nl);
        TextView sub = tv(GOLD, 11, true);
        sub.setText(L("اشترك لإزالة الإعلانات", "Subscribe to remove ads"));
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(dp(10), dp(8), dp(10), dp(2));
        sub.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openSubscriptions(); } });
        out.addView(sub);
        slot.removeAllViews();
        slot.addView(out);
        slot.setVisibility(View.VISIBLE);
    }

    protected View adNativeCard(NativeAd ad) {
        NativeAdView nav = new NativeAdView(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(14), dp(14), dp(12));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] { 0xFF111A4A, 0xFF0D1540 });
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(1), 0x33F5C35A);
        card.setBackground(bg);
        LinearLayout hd = new LinearLayout(this);
        hd.setGravity(Gravity.CENTER_VERTICAL);
        TextView badge = tv(0xFFC9D1FF, 10, true);
        badge.setText(L("إعلان", "Ad"));
        badge.setPadding(dp(8), dp(2), dp(8), dp(2));
        GradientDrawable bgd = new GradientDrawable();
        bgd.setColor(0xFF2A3258);
        bgd.setCornerRadius(dp(6));
        badge.setBackground(bgd);
        ImageView icon = new ImageView(this);
        icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (ad.getIcon() != null && ad.getIcon().getDrawable() != null) icon.setImageDrawable(ad.getIcon().getDrawable());
        else icon.setVisibility(View.GONE);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(44), dp(44));
        ilp.setMarginEnd(dp(10));
        hd.addView(icon, ilp);
        TextView head = tv(Color.WHITE, 15, true);
        head.setText(ad.getHeadline());
        head.setMaxLines(2);
        hd.addView(head, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        hd.addView(badge);
        card.addView(hd);
        TextView body = tv(0xFFD6DCF5, 13, false);
        if (ad.getBody() != null) { body.setText(ad.getBody()); body.setMaxLines(3); body.setPadding(0, dp(8), 0, 0); card.addView(body); }
        MediaView mv = new MediaView(this);
        if (ad.getMediaContent() != null) {
            mv.setMediaContent(ad.getMediaContent());
            mv.setImageScaleType(ImageView.ScaleType.CENTER_CROP);
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(170));
            mlp.topMargin = dp(10);
            card.addView(mv, mlp);
        }
        TextView cta = tv(NAVY, 14, true);
        cta.setGravity(Gravity.CENTER);
        GradientDrawable cg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] { GOLD, 0xFFFDE9A8 });
        cg.setCornerRadius(dp(14));
        cta.setBackground(cg);
        cta.setPadding(0, dp(10), 0, dp(10));
        if (ad.getCallToAction() != null) {
            cta.setText(ad.getCallToAction());
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.topMargin = dp(10);
            card.addView(cta, clp);
        }
        nav.addView(card);
        nav.setHeadlineView(head);
        nav.setBodyView(body);
        nav.setIconView(icon);
        nav.setMediaView(mv);
        nav.setCallToActionView(cta);
        nav.setNativeAd(ad);
        // رابط إزالة الإعلانات خارج منطقة الإعلان
        LinearLayout out = new LinearLayout(this);
        out.setOrientation(LinearLayout.VERTICAL);
        out.addView(nav);
        TextView sub = tv(GOLD, 11, true);
        sub.setText(L("اشترك لإزالة الإعلانات", "Subscribe to remove ads"));
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(dp(10), dp(8), dp(10), dp(2));
        sub.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openSubscriptions(); } });
        out.addView(sub);
        return out;
    }

    protected void adShowBanner() {
        if (adBannerOn || uid == null) return;
        fetchTier(new TierCb() { @Override public void on(int tier) {
            if (tier >= 1 || adBannerOn) return;
            adInitSdk(new Runnable() { @Override public void run() {
                try {
                    LinearLayout slot = new LinearLayout(Ads.this);
                    slot.setOrientation(LinearLayout.VERTICAL);
                    slot.setGravity(Gravity.CENTER_HORIZONTAL);
                    View av = adBannerView();
                    slot.addView(av, adBannerLp(av));
                    TextView sub = txt(L("اشترك لإزالة الإعلانات", "Subscribe to remove ads"), GOLD, 11, true);
                    sub.setGravity(Gravity.CENTER);
                    sub.setPadding(dp(10), dp(3), dp(10), dp(3));
                    sub.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openSubscriptions(); } });
                    slot.addView(sub);
                    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
                    lp.bottomMargin = dp(64) + navH() - dp(8);
                    addContentView(slot, lp);
                    adSlot = slot;
                    adBannerOn = true;
                    adFabShift();
                } catch (Throwable e) { adBannerOn = false; }
            } });
        } });
    }

    // يُستدعى بعد الاشتراك لإخفاء البانر
    protected void adHideBanner() {
        if (adSlot != null && adSlot.getParent() instanceof ViewGroup) ((ViewGroup) adSlot.getParent()).removeView(adSlot);
        adSlot = null;
        adBannerOn = false;
        adDestroyAll();
        adFabShift();
    }
}
