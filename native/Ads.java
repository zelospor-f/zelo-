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
import com.unity3d.ads.IUnityAdsInitializationListener;
import com.unity3d.ads.IUnityAdsLoadListener;
import com.unity3d.ads.IUnityAdsShowListener;
import com.unity3d.ads.UnityAds;
import com.unity3d.ads.UnityAdsShowOptions;
import com.unity3d.ads.metadata.MetaData;
import com.unity3d.ads.metadata.PlayerMetaData;
import com.unity3d.services.banners.BannerView;
import com.unity3d.services.banners.UnityBannerSize;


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

    // ---------- Unity Ads (بديل AdMob المعلّق) ----------
    protected static final boolean USE_UNITY = true;          // true = إعلانات Unity بدل AdMob
    protected static final boolean UNITY_TEST = false;        // false = إعلانات حقيقية (سجّل هاتفك في Unity: Settings > Test device)
    protected static final boolean UNITY_REWARD_ON = false;   // لا تجعلها true قبل نشر دالة ad-reward-unity ووصول سرّ Unity
    protected static final String UNITY_GAME_ID = "800543232";
    protected static final String UNITY_REWARDED = "BP_Rewarded_Android";
    protected static final String UNITY_INTERSTITIAL = "BP_Interstitial_Android";
    protected static final String UNITY_BANNER = "BP_Banner_Android";
    protected boolean unityIniting = false;
    protected final List<Runnable> unityWaiters = new ArrayList<Runnable>();
    protected long unityInterAt = 0;

    protected void unityApplyPrivacy() {
        try {
            MetaData md = new MetaData(this);
            md.set("user.nonbehavioral", Boolean.FALSE.equals(myAdult));
            md.commit();
        } catch (Throwable ignore) {}
    }

    protected void unityInit(final Runnable then) {
        if (adInit) { then.run(); return; }
        unityWaiters.add(then);
        if (unityIniting) return;
        unityIniting = true;
        try {
            unityApplyPrivacy();
            UnityAds.initialize(getApplicationContext(), UNITY_GAME_ID, UNITY_TEST, new IUnityAdsInitializationListener() {
                @Override public void onInitializationComplete() {
                    runOnUiThread(new Runnable() { @Override public void run() {
                        adInit = true; unityIniting = false;
                        List<Runnable> w = new ArrayList<Runnable>(unityWaiters);
                        unityWaiters.clear();
                        for (Runnable r : w) { try { r.run(); } catch (Throwable ignore) {} }
                    } });
                }
                @Override public void onInitializationFailed(UnityAds.UnityAdsInitializationError error, String message) {
                    runOnUiThread(new Runnable() { @Override public void run() {
                        unityIniting = false; unityWaiters.clear();
                        adStatus(L("تعذّر تهيئة الإعلانات", "Could not start ads"), true);
                        adEnd();
                    } });
                }
            });
        } catch (Throwable e) {
            unityIniting = false; unityWaiters.clear();
            adStatus(L("تعذّر تهيئة الإعلانات", "Could not start ads"), true);
            adEnd();
        }
    }

    // بانر: يرجع View جاهزاً (Unity أو AdMob حسب USE_UNITY) ويبدأ تحميله
    protected View adBannerView() {
        if (USE_UNITY) {
            BannerView bv = new BannerView(this, UNITY_BANNER, new UnityBannerSize(320, 50));
            bv.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            bv.load();
            return bv;
        }
        AdView av = new AdView(this);
        av.setAdSize(AdSize.BANNER);
        av.setAdUnitId(AD_BANNER);
        av.loadAd(new AdRequest.Builder().build());
        return av;
    }

    // مقاس ثابت وتوسيط لبانر Unity (320x50) كي لا ينزاح أو ينقطع
    protected LinearLayout.LayoutParams adBannerLp(View av) {
        LinearLayout.LayoutParams lp;
        if (USE_UNITY) lp = new LinearLayout.LayoutParams(dp(320), dp(50));
        else lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        return lp;
    }

    // مكافأة: يُرسَل معرّف المستخدم (sid) ليتحقق الخادم من المشاهدة عبر ad-reward-unity
    protected void unityRewarded() {
        adStatus(L("جارٍ تحميل الإعلان...", "Loading ad..."), false);
        adRewardEarned = false;
        try {
            PlayerMetaData pm = new PlayerMetaData(this);
            pm.setServerId(String.valueOf(uid));
            pm.commit();
            UnityAds.load(UNITY_REWARDED, new IUnityAdsLoadListener() {
                @Override public void onUnityAdsAdLoaded(String placementId) {
                    runOnUiThread(new Runnable() { @Override public void run() {
                        try {
                            UnityAds.show(Ads.this, UNITY_REWARDED, new UnityAdsShowOptions(), new IUnityAdsShowListener() {
                                @Override public void onUnityAdsShowFailure(String id, UnityAds.UnityAdsShowError error, String message) {
                                    runOnUiThread(new Runnable() { @Override public void run() {
                                        adStatus(L("لا توجد إعلانات متاحة حاليًا، عُد بعد قليل.", "No ads are available right now. Please check back soon."), true);
                                        adEnd();
                                    } });
                                }
                                @Override public void onUnityAdsShowStart(String id) {}
                                @Override public void onUnityAdsShowClick(String id) {}
                                @Override public void onUnityAdsShowComplete(String id, final UnityAds.UnityAdsShowCompletionState state) {
                                    runOnUiThread(new Runnable() { @Override public void run() {
                                        adRewardEarned = state == UnityAds.UnityAdsShowCompletionState.COMPLETED;
                                        adFinished();
                                    } });
                                }
                            });
                        } catch (Throwable t) {
                            adStatus(L("لا توجد إعلانات متاحة حاليًا، عُد بعد قليل.", "No ads are available right now. Please check back soon."), true);
                            adEnd();
                        }
                    } });
                }
                @Override public void onUnityAdsFailedToLoad(String placementId, UnityAds.UnityAdsLoadError error, String message) {
                    runOnUiThread(new Runnable() { @Override public void run() {
                        adStatus(L("لا توجد إعلانات متاحة حاليًا، عُد بعد قليل.", "No ads are available right now. Please check back soon."), true);
                        adEnd();
                    } });
                }
            });
        } catch (Throwable t) {
            adStatus(L("لا توجد إعلانات متاحة حاليًا، عُد بعد قليل.", "No ads are available right now. Please check back soon."), true);
            adEnd();
        }
    }

    // إعلان بيني: لا يظهر للمشترك، وبفاصل 5 دقائق على الأقل. استدعِه عند نقطة انتقال طبيعية (لا أثناء كتابة أو مباراة).
    protected void adInterstitial() {
        if (!USE_UNITY || uid == null || isFinishing()) return;
        if (System.currentTimeMillis() - unityInterAt < 5 * 60 * 1000L) return;
        fetchTier(new TierCb() { @Override public void on(int tier) {
            if (tier >= 1) return;
            unityInit(new Runnable() { @Override public void run() {
                try {
                    UnityAds.load(UNITY_INTERSTITIAL, new IUnityAdsLoadListener() {
                        @Override public void onUnityAdsAdLoaded(String placementId) {
                            runOnUiThread(new Runnable() { @Override public void run() {
                                if (isFinishing()) return;
                                try {
                                    UnityAds.show(Ads.this, UNITY_INTERSTITIAL, new UnityAdsShowOptions(), new IUnityAdsShowListener() {
                                        @Override public void onUnityAdsShowFailure(String id, UnityAds.UnityAdsShowError error, String message) {}
                                        @Override public void onUnityAdsShowStart(String id) { unityInterAt = System.currentTimeMillis(); }
                                        @Override public void onUnityAdsShowClick(String id) {}
                                        @Override public void onUnityAdsShowComplete(String id, UnityAds.UnityAdsShowCompletionState state) {}
                                    });
                                } catch (Throwable ignore) {}
                            } });
                        }
                        @Override public void onUnityAdsFailedToLoad(String placementId, UnityAds.UnityAdsLoadError error, String message) {}
                    });
                } catch (Throwable ignore) {}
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
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(0, dp(16), 0, 0);
        ImageView coin = lbCoin(84);
        c.addView(coin, new LinearLayout.LayoutParams(dp(84), dp(84)));
        TextView h = txt(L("اجمع كورة مجانية", "Get free Kora"), 0xFFF8FAFC, 22, true);
        h.setGravity(Gravity.CENTER);
        c.addView(h, lpm(0, 10, 0, 8));
        TextView p = txt(L("شاهد إعلانًا قصيرًا واحصل على كورة.", "Watch a short ad and get Kora."), 0xFF94A3B8, 15, false);
        p.setGravity(Gravity.CENTER);
        c.addView(p, lpm(0, 0, 0, 22));
        adProg = new LinearLayout(this);
        adProg.setOrientation(LinearLayout.VERTICAL);
        adProg.setGravity(Gravity.CENTER_HORIZONTAL);
        c.addView(adProg, lpm(0, 0, 0, 18));
        adWatchBtn = txt(L("📺 شاهد الإعلان", "📺 Watch ad"), Color.WHITE, 17, true);
        adWatchBtn.setGravity(Gravity.CENTER);
        adWatchBtn.setPadding(dp(30), dp(16), dp(30), dp(16));
        adWatchBtn.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] { 0xFF14206B, 0xFF2C4BB5, 0xFFF5C35A }) {{ setCornerRadius(dp(16)); }});
        adWatchBtn.setMinWidth(dp(220));
        adWatchBtn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { adWatch(); } });
        c.addView(adWatchBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        adStatus = txt("", 0xFF94A3B8, 14, false);
        adStatus.setGravity(Gravity.CENTER);
        adStatus.setMinHeight(dp(22));
        c.addView(adStatus, lpm(0, 16, 0, 0));
        root.addView(c);
        d.setContentView(root);
        d.setOnDismissListener(new DialogInterface.OnDismissListener() { @Override public void onDismiss(DialogInterface di) { if (adDlg == d) { adDlg = null; adStatus = null; adWatchBtn = null; adProg = null; } } });
        d.show();
        adInitSdk(new Runnable() { @Override public void run() {} });
        adRenderProgress(null);
    }

    protected JSONObject adGetProgress() {
        try { return rmRow(rpc("my_ad_progress", "{}")); } catch (Exception e) { return null; }
    }

    protected void adRenderProgress(final JSONObject given) {
        pool.execute(new Runnable() { @Override public void run() {
            final JSONObject p = given != null ? given : adGetProgress();
            runOnUiThread(new Runnable() { @Override public void run() {
                if (adProg == null) return;
                adProg.removeAllViews();
                if (p == null) return;
                int per = p.optInt("per", 5), prog = p.optInt("progress", 0), total = p.optInt("total", 0);
                LinearLayout dots = new LinearLayout(Ads.this);
                for (int i = 0; i < per; i++) {
                    View dv = new View(Ads.this);
                    dv.setBackground(oval(i < prog ? 0xFFFCB045 : 0x26FFFFFF, 0));
                    LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(dp(16), dp(16));
                    dl.setMargins(dp(4), 0, dp(4), 0);
                    dots.addView(dv, dl);
                }
                adProg.addView(dots);
                TextView t = txt(L(prog + T(" من ") + per + T(" للكورة القادمة · شاهدت ") + total + T(" إعلانًا"), prog + " of " + per + " to next Kora · " + total + " ads watched"), 0xFF94A3B8, 13, false);
                t.setPadding(0, dp(8), 0, 0);
                adProg.addView(t);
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
        adButton(false, L("📺 شاهد الإعلان", "📺 Watch ad"));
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
                        adStatus(prog == 0 ? L("🎉 حصلت على +1 كورة", "🎉 You got +1 Kora") : L("تم ✅ التقدّم: " + prog + T(" من ") + per + T(" إعلانات للكورة القادمة"), "Done ✅ Progress: " + prog + " of " + per + " ads for the next Kora"), false);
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
    }
    protected View adNativeView() {
        final LinearLayout slot = new LinearLayout(this);
        slot.setOrientation(LinearLayout.VERTICAL);
        slot.setPadding(dp(14), dp(12), dp(14), dp(8));
        slot.setVisibility(View.GONE);
        if (AD_NATIVE.length() == 0 || USE_UNITY) return slot;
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
        adFabShift();
    }
}
