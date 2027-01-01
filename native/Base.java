package com.zelosport.app;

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


abstract class Base extends Activity {
    // --- أساسيات مشتركة: إعلان دوال تُنفَّذ في طبقات لاحقة ---
    protected abstract void loadBalance();
    protected abstract void openProfile(String targetIn);

    // ===== من app.js: التنقل بين الصفحات (showPage) وتحديث الشريط العلوي (updateTopBar) =====
    // الصفحة الأصلية تفتح أصليًا، وما لم يُحوَّل بعد يفتح من الويب
    protected void showPage(String pageId) {
        if ("home".equals(pageId)) return;
        if ("videos".equals(pageId)) { openVideosTab(); return; }
        if ("profile".equals(pageId)) { openProfile(null); return; }
        if ("matches".equals(pageId)) { openMatchesPage(); return; }
        if ("messages".equals(pageId)) { openMessagesPage(); return; }
        if ("notifications".equals(pageId)) { openNotificationsPage(); return; }
        if ("points".equals(pageId)) { openPointsPage(); return; }
        goWeb("nav:" + pageId);
    }

    protected void updateTopBar() { loadBalance(); }

    protected abstract void goWeb(String action);
    protected abstract void openMatchesPage();
    protected abstract String referralLink();
    protected abstract void openStorePage();
    protected abstract void openMessagesPage();
    protected abstract void openNotificationsPage();
    protected abstract void openRoomsHub();
    protected abstract void bpBuy(String productId, boolean sub, boolean upgrade);
    protected abstract void bpRestore();
    protected abstract String bpPrice(String id);
    protected abstract void bpPreload();
    protected abstract void doLogout();
    protected abstract void openFollowList(String tab);
    protected abstract void openPostById(String arg);
    protected abstract void openPointsPage();
    protected abstract void joinRoomByCode(String code);
    protected abstract void acceptRoomInvite(String roomId);
    protected abstract void openVideosTab();
    protected abstract View makeRow();
    protected void openTag(String tag) {}
    // خلفية مسطحة بلا بطاقة: لون الصفحة مع خط رفيع في الأسفل (اختياري)
    protected android.graphics.drawable.Drawable flatBg(boolean divider) {
        if (!divider) return new android.graphics.drawable.ColorDrawable(0xFF0A1033);
        android.graphics.drawable.LayerDrawable ld = new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[] {
            new android.graphics.drawable.ColorDrawable(0x80F5C35A), new android.graphics.drawable.ColorDrawable(0xFF0A1033) });
        ld.setLayerInset(1, 0, 0, 0, 1);
        return ld;
    }
    protected abstract void toggleFollowUser(final String target);
    protected abstract void bindPost(View cv, int i);
    protected abstract void bindPost(View cv, JSONObject o);
    protected abstract void bindAuthor(TextView nameV, TextView metaV, JSONObject o, boolean withTime);
    protected abstract View rpAvatar(String name, String photo, int sz);
    protected abstract View rpNewRowView();
    protected abstract void rpBindView(View r, JSONObject o, JSONObject post, Runnable redraw);
    protected abstract void rpProfLoad(java.util.List<JSONObject> replies);
    protected abstract View navItem(int icon, String label, final String action, boolean active);

    // يضبطها هذا الشاشة عند الرجوع إلى صفحة من صفحات الويب (يقرؤها NativeFeedPlugin)
    public static String pendingAction = null;
    // إشعارات تنتظر الرجوع إلى الويب لإرسالها: {kind, target, postId, text, amount}
    public static final List<String[]> pendingNotify = new ArrayList<String[]>();
    protected String leagueNameAr(String n) {
        if (n == null) return "";
        if ("Primera Division".equals(n)) return L("الدوري الإسباني", "La Liga");
        if ("Premier League".equals(n)) return L("الدوري الإنجليزي الممتاز", "Premier League");
        if ("Serie A".equals(n)) return L("الدوري الإيطالي", "Serie A");
        if ("Bundesliga".equals(n)) return L("الدوري الألماني", "Bundesliga");
        if ("Ligue 1".equals(n)) return L("الدوري الفرنسي", "Ligue 1");
        if ("UEFA Champions League".equals(n)) return L("دوري أبطال أوروبا", "Champions League");
        if ("Championship".equals(n)) return L("الدوري الإنجليزي (تشامبيونشيب)", "Championship");
        if ("Eredivisie".equals(n)) return L("الدوري الهولندي", "Eredivisie");
        if (n.startsWith("Campeonato Brasileiro")) return L("الدوري البرازيلي", "Brasileirão");
        if ("Primeira Liga".equals(n)) return L("الدوري البرتغالي", "Primeira Liga");
        if ("European Championship".equals(n)) return L("كأس أمم أوروبا", "Euro");
        if ("FIFA World Cup".equals(n)) return L("كأس العالم", "World Cup");
        if ("Copa Libertadores".equals(n)) return L("كأس ليبرتادوريس", "Copa Libertadores");
        if ("Copa Sudamericana".equals(n)) return L("كأس سودأمريكانا", "Copa Sudamericana");
        return n;
    }
    protected Boolean myAdult = null;
    protected void loadAdult() {
        if (uid == null) return;
        myAdult = null;
        pool.execute(new Runnable() {
            @Override public void run() {
                try {
                    String r = rpc("my_is_adult", "{}").trim();
                    if (r.startsWith("true")) myAdult = Boolean.TRUE;
                    else if (r.startsWith("false")) myAdult = Boolean.FALSE;
                    runOnUiThread(new Runnable() { @Override public void run() { onAdultKnown(); } });
                } catch (Exception ignore) {}
            }
        });
    }
    protected void onAdultKnown() {}
    protected boolean adultGate() {
        if (myAdult == null) {
            loadAdult();
            toast(L("جارٍ التحقق من العمر، أعد المحاولة بعد لحظات", "Checking your age, try again in a moment"));
            return false;
        }
        if (Boolean.FALSE.equals(myAdult)) {
            toast(L("هذه الميزة لمن عمره 18 سنة فأكثر", "This feature is for users 18 and over"));
            return false;
        }
        return true;
    }
    protected String myNickCache = null;
    protected final java.util.Set<String> sentNotify = new java.util.HashSet<String>();
    protected void queueNotify(final String kind, final String target, final String postId, final String text, final String amount) {
        if (target == null || target.length() == 0 || target.equals(uid) || uid == null) return;
        final String dk = kind + "|" + target + "|" + (postId == null ? "" : postId) + ("support".equals(kind) ? "|" + System.currentTimeMillis() : "");
        synchronized (sentNotify) { if (!sentNotify.add(dk)) return; }
        pool.execute(new Runnable() {
            @Override public void run() {
                try {
                    if (myNickCache == null) {
                        String nm = uname == null ? "" : uname;
                        try {
                            org.json.JSONArray a = new org.json.JSONArray(get("public_profiles?select=nickname,username&user_id=eq." + uid));
                            if (a.length() > 0) { String nk = a.getJSONObject(0).isNull("nickname") ? "" : a.getJSONObject(0).optString("nickname"); if (nk.length() > 0) nm = nk; }
                        } catch (Exception ignore) {}
                        myNickCache = nm.length() > 0 ? nm : "ZELO";
                    }
                    String n = myNickCache, ta, te, act = postId != null && postId.length() > 0 ? "post:" + postId : "user:" + uid;
                    String b = text == null ? "" : text;
                    if (b.length() > 120) b = b.substring(0, 120);
                    String ba = b, be = b;
                    if ("like".equals(kind)) { ta = n + " أعجب بمنشورك"; te = n + " liked your post"; }
                    else if ("repost".equals(kind)) { ta = n + " أعاد نشر منشورك"; te = n + " reposted your post"; }
                    else if ("comment".equals(kind)) { ta = n + " علّق على منشورك"; te = n + " commented on your post"; }
                    else if ("storylike".equals(kind)) { ta = n + " أعجب بستوريك"; te = n + " liked your story"; ba = ""; be = ""; act = "user:" + uid; }
                    else if ("follow".equals(kind)) { ta = n + " بدأ بمتابعتك"; te = n + " started following you"; ba = ""; be = ""; act = "user:" + uid; }
                    else if ("support".equals(kind)) { ta = n + " دعم منشورك"; te = n + " supported your post"; ba = "🎁 " + (amount == null ? "" : amount) + " كورة"; be = "🎁 " + (amount == null ? "" : amount) + " Kora"; }
                    else return;
                    org.json.JSONObject o = new org.json.JSONObject();
                    o.put("user_id", target); o.put("type", "social"); o.put("actor_id", uid);
                    o.put("title_ar", ta); o.put("title_en", te); o.put("body_ar", ba); o.put("body_en", be);
                    o.put("action", act); o.put("is_read", false);
                    // قاعدة البيانات ترفض الإشعار كله إن كانت الصورة من مصدر غير مسموح أو أكبر من 30000، فنرسلها فقط حين تكون مقبولة
                    if (uavatar != null && uavatar.length() > 0 && uavatar.length() <= 30000
                            && (uavatar.startsWith("data:image/") || uavatar.startsWith("https://mvbolnxjiqhlphxkuogn.supabase.co/storage/") || uavatar.startsWith("https://media.zelosport.net/i/"))) o.put("actor_avatar", uavatar);
                    send("POST", "notifications", o.toString());
                } catch (Exception ignore) {}
            }
        });
    }
    protected final Map<String, long[]> sup = new HashMap<String, long[]>(); // {net, supporters}

    protected static final int GOLD = 0xFFF5C35A;
    protected static final int NAVY = 0xFF0A1033;
    protected static final int CARD = 0xFF111A4A;
    protected static final int MUTED = 0xFF9AA6D8;
    protected static final int PAGE = 20;

    protected final List<JSONObject> homeItems = new ArrayList<JSONObject>();
    protected List<JSONObject> items = homeItems;
    protected String profShown = null;
    protected int profTabNow = 0;
    // ختم التوثيق: دائرة متموّجة (مثل X) مع إشارة صح. ذهبي للباقة العليا، أزرق لبقية الباقات
    protected static class Seal extends Drawable {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), ck = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path body = new Path(), tick = new Path();
        private final int sz;
        Seal(int color, int size, int tickColor) {
            sz = size;
            fill.setColor(color); fill.setStyle(Paint.Style.FILL);
            ck.setColor(tickColor); ck.setStyle(Paint.Style.STROKE); ck.setStrokeCap(Paint.Cap.ROUND); ck.setStrokeJoin(Paint.Join.ROUND);
            ck.setStrokeWidth(size * 0.12f);
            float c = size / 2f, R = size / 2f * 0.94f;
            for (int i = 0; i <= 120; i++) {
                double a = Math.PI * 2 * i / 120;
                float r = (float) (R * (0.93 + 0.07 * Math.cos(8 * a)));
                float x = c + r * (float) Math.cos(a), y = c + r * (float) Math.sin(a);
                if (i == 0) body.moveTo(x, y); else body.lineTo(x, y);
            }
            body.close();
            tick.moveTo(size * 0.29f, size * 0.52f);
            tick.lineTo(size * 0.44f, size * 0.66f);
            tick.lineTo(size * 0.72f, size * 0.36f);
            setBounds(0, 0, size, size);
        }
        @Override public void draw(Canvas cv) { cv.drawPath(body, fill); cv.drawPath(tick, ck); }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public int getIntrinsicWidth() { return sz; }
        @Override public int getIntrinsicHeight() { return sz; }
    }

    protected Seal sealFor(int tier, int px) { return new Seal(verColor(tier), px, tier >= 3 ? 0xFF0A1033 : 0xFFFFFFFF); }

    // علامة التوثيق: الباقة العليا (3) ذهبية، وبقية الباقات زرقاء
    protected final Map<String, Integer> tierMap = new HashMap<String, Integer>();
    protected int verColor(int tier) { return tier >= 3 ? 0xFFF5C35A : 0xFF1D9BF0; }
    // شارة النادي النصية (للمشتركين فقط): اسم النادي المفضل كنص ذهبي بحواف، بدون أي شعار
    protected final Map<String, String> badgeMap = new HashMap<String, String>();
    protected static class ClubPill extends Drawable {
        private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG), st = new Paint(Paint.ANTI_ALIAS_FLAG), tx = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String label; private final int w, h; private final float stroke;
        ClubPill(String label, float density) {
            this.label = label;
            float ts = 11f * density;
            tx.setTextSize(ts); tx.setColor(0xFFF5C35A); tx.setFakeBoldText(true); tx.setTextAlign(Paint.Align.CENTER);
            bg.setColor(0x1AF5C35A); bg.setStyle(Paint.Style.FILL);
            stroke = Math.max(1f, density);
            st.setColor(0xB3F5C35A); st.setStyle(Paint.Style.STROKE); st.setStrokeWidth(stroke);
            w = (int) (tx.measureText(label) + 14f * density);
            h = (int) (ts + 7f * density);
            setBounds(0, 0, w, h);
        }
        @Override public void draw(Canvas cv) {
            RectF r = new RectF(stroke, stroke, w - stroke, h - stroke);
            float rad = h / 2f;
            cv.drawRoundRect(r, rad, rad, bg); cv.drawRoundRect(r, rad, rad, st);
            Paint.FontMetrics fm = tx.getFontMetrics();
            cv.drawText(label, w / 2f, h / 2f - (fm.ascent + fm.descent) / 2f, tx);
        }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public int getIntrinsicWidth() { return w; }
        @Override public int getIntrinsicHeight() { return h; }
    }
    protected ClubPill pillFor(String uid2) {
        if ("eb880283-f32e-4fb5-a84a-e6007b633352".equals(uid2))
            return new ClubPill(isAr() ? "المطوّر" : "Developer", getResources().getDisplayMetrics().density);
        String id = uid2 == null ? null : badgeMap.get(uid2);
        if (id == null || id.length() == 0) return null;
        String nm = ClubsData.name(id, isAr());
        if (nm == null || nm.length() == 0) return null;
        if (nm.length() > 16) nm = nm.substring(0, 15) + "…";
        return new ClubPill(nm, getResources().getDisplayMetrics().density);
    }
    protected void setNameSeal(TextView v, String name, String uid2) {
        Integer t = uid2 == null ? null : tierMap.get(uid2);
        if (t == null || t < 1) { v.setText(name); v.setCompoundDrawables(null, null, null, null); return; }
        v.setCompoundDrawables(null, null, null, null);
        ClubPill pill = pillFor(uid2);
        String base = name == null ? "" : name;
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder(base);
        int a = sb.length();
        sb.append(" \uFFFC");
        sb.setSpan(new android.text.style.ImageSpan(sealFor(t, dp(18)), android.text.style.ImageSpan.ALIGN_BOTTOM), a + 1, a + 2, 0);
        if (pill != null) {
            int b = sb.length();
            sb.append(" \uFFFC");
            sb.setSpan(new android.text.style.ImageSpan(pill, android.text.style.ImageSpan.ALIGN_BOTTOM), b + 1, b + 2, 0);
        }
        v.setTextDirection(tDir());
        v.setText(sb);
    }
    protected CharSequence nameChk(String name, String uid2) {
        Integer t = uid2 == null ? null : tierMap.get(uid2);
        if (t == null || t < 1) return name;
        android.text.SpannableString sp = new android.text.SpannableString("\u200F\u2066\uFFFC " + name + "\u2069");
        sp.setSpan(new android.text.style.ImageSpan(sealFor(t, dp(18)), android.text.style.ImageSpan.ALIGN_BOTTOM), 2, 3, 0);
        return sp;
    }
    protected void loadTiers(java.util.Collection<String> ids) {
        try {
            StringBuilder b = new StringBuilder();
            for (String u : ids) { if (u == null || u.length() == 0) continue; if (b.length() > 0) b.append(","); b.append("\"").append(u).append("\""); }
            if (b.length() == 0) return;
            JSONArray a = new JSONArray(rpc("tier_among", "{\"p_ids\":[" + b + "]}"));
            for (int i = 0; i < a.length(); i++) tierMap.put(a.getJSONObject(i).optString("user_id"), a.getJSONObject(i).optInt("tier", 0));
            try {
                StringBuilder ib = new StringBuilder();
                for (int i = 0; i < a.length(); i++) { if (ib.length() > 0) ib.append(","); ib.append(a.getJSONObject(i).optString("user_id")); }
                if (ib.length() > 0) {
                    JSONArray bj = new JSONArray(get("public_profiles?select=user_id,badge_club,selected_clubs&user_id=in.(" + ib + ")"));
                    for (int i = 0; i < bj.length(); i++) {
                        JSONObject bo = bj.getJSONObject(i);
                        String cid = bo.isNull("badge_club") ? "" : bo.optString("badge_club", "");
                        if (cid.length() == 0) { JSONArray sc = bo.optJSONArray("selected_clubs"); if (sc != null && sc.length() > 0) cid = sc.optString(0, ""); }
                        if (cid.length() > 0) badgeMap.put(bo.optString("user_id"), cid);
                    }
                }
            } catch (Exception ignore) {}
            runOnUiThread(new Runnable() { @Override public void run() { refreshUi(); } });
        } catch (Exception ignore) {}
    }
    protected final Map<String, int[]> stats = new HashMap<String, int[]>();
    protected final Map<String, String> unames = new HashMap<String, String>();
    protected final Map<String, String> nicks = new HashMap<String, String>();
    protected final Map<String, String> photos = new HashMap<String, String>();
    protected final Set<String> liked = new HashSet<String>();
    protected final ExecutorService pool = new java.util.concurrent.ThreadPoolExecutor(4, 4, 0L, java.util.concurrent.TimeUnit.MILLISECONDS, new java.util.concurrent.LinkedBlockingQueue<Runnable>(), new java.util.concurrent.ThreadPoolExecutor.DiscardPolicy());
    protected final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(24 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap v) { return v.getByteCount(); }
    };
    protected final Set<String> reposted = new HashSet<String>();
    protected final Set<String> saved = new HashSet<String>();
    protected final Set<String> viewedMine = new HashSet<String>();
    protected final Set<String> viewedSession = new HashSet<String>();
    protected final Set<String> followSet = new HashSet<String>();
    protected final Set<String> muteSet = new HashSet<String>();
    protected final Set<String> blockSet = new HashSet<String>();
    protected final Set<String> hiddenSet = new HashSet<String>();
    protected final Map<String, JSONObject> preds = new HashMap<String, JSONObject>();
    protected final Map<String, long[]> ropes = new HashMap<String, long[]>(); // {n0, n1, mine}
    protected boolean metaLoaded = false;
    protected static final Map<String, String[]> TOPICS = new HashMap<String, String[]>();
    static {
        TOPICS.put("player", new String[] { "لاعب", "يستحق", "لا يستحق" });
        TOPICS.put("coach", new String[] { "مدرب", "أبقوه", "أقيلوه" });
        TOPICS.put("referee", new String[] { "حكم", "قرار صحيح", "قرار خاطئ" });
        TOPICS.put("club", new String[] { "نادٍ", "أفخر به", "أنتقده" });
        TOPICS.put("league", new String[] { "دوري", "قوي", "مبالغ فيه" });
        TOPICS.put("national", new String[] { "منتخب", "جاهز", "غير جاهز" });
        TOPICS.put("match", new String[] { "مباراة", "عادلة", "ظالمة" });
        TOPICS.put("transfer", new String[] { "صفقة", "ناجحة", "فاشلة" });
        TOPICS.put("compare", new String[] { "مقارنة", "", "" });
        TOPICS.put("prediction", new String[] { "توقع", "سيحدث", "لن يحدث" });
    }
    protected BaseAdapter adapter;
    protected Runnable tierHook; // يُستدعى بعد الشراء لتحديث شارة التوثيق فورًا
    protected TextView status, balance;
    protected String url, key, token, uid, uname, uavatar, linkTpl;
    protected String pjson = "";
    protected boolean loading = false, endReached = false;
    protected int offset = 0;
    protected long t0;

    protected abstract boolean isRtlLang();
    // اتجاه الواجهة يتبع اللغة: يمين لليسار للعربية والفارسية، ويسار لليمين لغيرها
    protected int lDir() { return isRtlLang() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR; }
    protected int tDir() { return isRtlLang() ? View.TEXT_DIRECTION_RTL : View.TEXT_DIRECTION_FIRST_STRONG; }
    protected abstract boolean isAr();
    protected abstract String L(String ar, String en);
    protected abstract String T(String ar);

    // ارتفاع شريط الحالة (يُستعمل لهامش أعلى كل شاشة بسبب العرض حتى حافة الشاشة)
    protected int statusH() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        int h = id > 0 ? getResources().getDimensionPixelSize(id) : dp(28);
        return h;
    }

    // زر الرجوع الموحّد: مربع مدوّر بسهم ذهبي، نفسه في كل الصفحات
    protected TextView backBtn(final Runnable onClick) {
        TextView b = tv(GOLD, 20, false);
        b.setText(isRtlLang() ? "›" : "‹");
        b.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x332C4BB5);
        g.setCornerRadius(dp(12));
        g.setStroke(dp(1), 0x59F5C35A);
        b.setBackground(g);
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        b.setContentDescription(L("رجوع", "Back"));
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (onClick != null) onClick.run(); }
        });
        return b;
    }

    protected int navH() {
        int id = getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        int h = id > 0 ? getResources().getDimensionPixelSize(id) : dp(48);
        return h + dp(8);
    }

    protected Runnable vRefresh = null;
    protected Runnable cardRefresh = null; // يعيد رسم بطاقة المنشور داخل صفحة المنشور
    protected void refreshUi() {
        if (adapter != null) adapter.notifyDataSetChanged();
        if (cardRefresh != null) cardRefresh.run();
        if (vRefresh != null) vRefresh.run();
    }

    protected int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    // ===== أيقونات خطية بدل الإيموجي (توحيد التصميم) =====
    protected static final String[] LI_EMO = { "✅", "🏆", "⚽", "👥", "⏳", "🎁", "🚫", "🎬", "🔥", "💬", "⚡", "👑", "🔒", "🔔", "🚩", "🌐", "📌", "🔗", "👤", "✉", "📋", "🌙", "🪙", "🔖", "📢", "🔕", "⭐", "🎯", "⚠", "🔑", "🛡", "📅", "🗑", "🖼", "✍", "❓", "✨" };
    protected static class LineIc extends Drawable {
        final int t, color, px; final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        LineIc(int t, int color, int px) { this.t = t; this.color = color; this.px = px; }
        @Override public int getIntrinsicWidth() { return px; }
        @Override public int getIntrinsicHeight() { return px; }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        private Path poly(float... v) { Path q = new Path(); q.moveTo(v[0], v[1]); for (int i = 2; i < v.length; i += 2) q.lineTo(v[i], v[i + 1]); return q; }
        @Override public void draw(Canvas c) {
            c.save(); c.translate(getBounds().left, getBounds().top); float sc = px / 24f; c.scale(sc, sc);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.7f); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); p.setColor(color);
            switch (t) {
                case 0: c.drawCircle(12, 12, 9, p); c.drawPath(poly(8, 12.5f, 11, 15.5f, 16, 9.5f), p); break;
                case 1: { Path q = new Path(); q.moveTo(8, 4); q.lineTo(16, 4); q.lineTo(16, 10); q.arcTo(new RectF(8, 6, 16, 14), 0, 180, false); q.close(); c.drawPath(q, p);
                    c.drawPath(poly(8, 6, 5, 6, 5, 8, 8, 11), p); c.drawPath(poly(16, 6, 19, 6, 19, 8, 16, 11), p); c.drawLine(12, 14, 12, 18, p); c.drawLine(8, 20, 16, 20, p); break; }
                case 2: { c.drawCircle(12, 12, 9, p); Path q = poly(12, 8, 15.5f, 10.5f, 14.2f, 14.5f, 9.8f, 14.5f, 8.5f, 10.5f); q.close(); c.drawPath(q, p);
                    c.drawLine(12, 3, 12, 8, p); c.drawLine(3.5f, 9.5f, 8.5f, 10.5f, p); c.drawLine(20.5f, 9.5f, 15.5f, 10.5f, p); c.drawLine(7, 19, 9.8f, 14.5f, p); c.drawLine(17, 19, 14.2f, 14.5f, p); break; }
                case 3: { c.drawCircle(9, 9, 3.2f, p); Path a = new Path(); a.moveTo(3, 19); a.quadTo(3.8f, 14, 9, 14); a.quadTo(14.2f, 14, 15, 19); c.drawPath(a, p);
                    c.drawCircle(17, 9.5f, 2.5f, p); Path b = new Path(); b.moveTo(16.5f, 14); b.quadTo(20.5f, 14.1f, 21, 18); c.drawPath(b, p); break; }
                case 4: { c.drawLine(6, 3, 18, 3, p); c.drawLine(6, 21, 18, 21, p);
                    Path a = new Path(); a.moveTo(7, 3); a.cubicTo(7, 8, 12, 8, 12, 12); a.cubicTo(12, 16, 7, 16, 7, 21); c.drawPath(a, p);
                    Path b = new Path(); b.moveTo(17, 3); b.cubicTo(17, 8, 12, 8, 12, 12); b.cubicTo(12, 16, 17, 16, 17, 21); c.drawPath(b, p); break; }
                case 5: { c.drawRoundRect(new RectF(4, 9, 20, 20), 2, 2, p); c.drawRect(new RectF(3, 6, 21, 9), p); c.drawLine(12, 6, 12, 20, p);
                    Path a = new Path(); a.moveTo(12, 6); a.cubicTo(11, 3, 7, 3, 8, 5); a.cubicTo(9, 6.5f, 11, 6, 12, 6); c.drawPath(a, p);
                    Path b = new Path(); b.moveTo(12, 6); b.cubicTo(13, 3, 17, 3, 16, 5); b.cubicTo(15, 6.5f, 13, 6, 12, 6); c.drawPath(b, p); break; }
                case 6: c.drawCircle(12, 12, 9, p); c.drawLine(5.6f, 5.6f, 18.4f, 18.4f, p); break;
                case 7: c.drawRoundRect(new RectF(3, 6, 21, 20), 2.5f, 2.5f, p); c.drawLine(3, 10, 21, 10, p); c.drawLine(7, 6, 9, 10, p); c.drawLine(12, 6, 14, 10, p); c.drawLine(17, 6, 19, 10, p); break;
                case 8: { Path q = new Path(); q.moveTo(12, 3); q.cubicTo(13, 6, 17, 8, 17, 13); q.arcTo(new RectF(7, 8, 17, 18), 0, 180, false);
                    q.cubicTo(7, 11, 8, 10, 9, 9); q.cubicTo(9, 11, 10, 12, 11, 12); q.cubicTo(12, 9, 11, 6, 12, 3); q.close(); c.drawPath(q, p); break; }
                case 9: { Path q = poly(4, 5, 20, 5, 20, 16, 9, 16, 4, 20); q.close(); c.drawPath(q, p); break; }
                case 10: { Path q = poly(13, 2, 5, 13, 11, 13, 10, 22, 18, 10, 12, 10); q.close(); c.drawPath(q, p); break; }
                case 11: { Path q = poly(3, 17, 2, 7, 7, 11, 12, 3, 17, 11, 22, 7, 21, 17); q.close(); c.drawPath(q, p); c.drawLine(4, 20, 20, 20, p); break; }
                case 12: { c.drawRoundRect(new RectF(5, 11, 19, 20), 2.5f, 2.5f, p); Path a = new Path(); a.moveTo(8, 11); a.lineTo(8, 8); a.cubicTo(8, 2.5f, 16, 2.5f, 16, 8); a.lineTo(16, 11); c.drawPath(a, p); break; }
                case 13: { Path q = new Path(); q.moveTo(6, 16); q.lineTo(6, 11); q.arcTo(new RectF(6, 5, 18, 17), 180, 180, false); q.lineTo(18, 16); q.lineTo(20, 18); q.lineTo(4, 18); q.close(); c.drawPath(q, p); c.drawLine(10, 21, 14, 21, p); break; }
                case 14: c.drawLine(5, 21, 5, 4, p); c.drawPath(poly(5, 4, 16, 4, 14, 8, 16, 12, 5, 12), p); break;
                case 15: c.drawCircle(12, 12, 9, p); c.drawLine(3, 12, 21, 12, p); c.drawOval(new RectF(8.5f, 3, 15.5f, 21), p); break;
                case 16: c.drawCircle(12, 8, 4.5f, p); c.drawLine(12, 12.5f, 12, 21, p); break;
                case 17: c.drawRoundRect(new RectF(2.5f, 9, 13.5f, 15), 3, 3, p); c.drawRoundRect(new RectF(10.5f, 9, 21.5f, 15), 3, 3, p); break;
                case 18: c.drawCircle(12, 8, 4, p); { Path a = new Path(); a.moveTo(4, 21); a.quadTo(4, 14, 12, 14); a.quadTo(20, 14, 20, 21); c.drawPath(a, p); } break;
                case 19: c.drawRoundRect(new RectF(3, 5, 21, 19), 2.5f, 2.5f, p); c.drawPath(poly(3, 7, 12, 14, 21, 7), p); break;
                case 20: c.drawRoundRect(new RectF(5, 4, 19, 21), 2, 2, p); c.drawRoundRect(new RectF(9, 2, 15, 6), 1.5f, 1.5f, p); c.drawLine(8, 11, 16, 11, p); c.drawLine(8, 15, 16, 15, p); break;
                case 21: { Path q = new Path(); q.moveTo(20, 14); q.cubicTo(11, 20, 4, 12, 10, 4); q.cubicTo(10, 11, 15, 15, 20, 14); q.close(); c.drawPath(q, p); break; }
                case 22: c.drawCircle(12, 12, 9, p); c.drawCircle(12, 12, 5.5f, p); break;
                case 23: { Path q = poly(6, 3, 18, 3, 18, 21, 12, 16.5f, 6, 21); q.close(); c.drawPath(q, p); break; }
                case 24: { Path q = poly(3, 10, 7, 10, 15, 5, 15, 19, 7, 14, 3, 14); q.close(); c.drawPath(q, p); c.drawLine(18, 10, 21, 10, p); c.drawLine(18, 14, 21, 14, p); break; }
                case 25: { Path q = new Path(); q.moveTo(6, 16); q.lineTo(6, 11); q.arcTo(new RectF(6, 5, 18, 17), 180, 180, false); q.lineTo(18, 16); q.lineTo(20, 18); q.lineTo(4, 18); q.close(); c.drawPath(q, p); c.drawLine(10, 21, 14, 21, p); c.drawLine(3.5f, 3.5f, 20.5f, 20.5f, p); break; }
                case 26: { Path q = poly(12, 3, 14.6f, 9, 21, 9.5f, 16, 13.8f, 17.6f, 20.5f, 12, 17, 6.4f, 20.5f, 8, 13.8f, 3, 9.5f, 9.4f, 9); q.close(); c.drawPath(q, p); break; }
                case 27: c.drawCircle(12, 12, 9, p); c.drawCircle(12, 12, 5, p); c.drawCircle(12, 12, 1.2f, p); break;
                case 28: { Path q = poly(12, 3, 22, 20, 2, 20); q.close(); c.drawPath(q, p); c.drawLine(12, 9, 12, 14, p); c.drawLine(12, 17, 12, 17.1f, p); break; }
                case 29: c.drawCircle(8, 15, 4, p); c.drawLine(11, 12, 20, 3, p); c.drawLine(17, 6, 19.5f, 8.5f, p); break;
                case 30: { Path q = new Path(); q.moveTo(12, 3); q.lineTo(20, 6); q.lineTo(20, 12); q.cubicTo(20, 17, 16, 20, 12, 21); q.cubicTo(8, 20, 4, 17, 4, 12); q.lineTo(4, 6); q.close(); c.drawPath(q, p); break; }
                case 31: c.drawRoundRect(new RectF(4, 5, 20, 20), 2.5f, 2.5f, p); c.drawLine(4, 10, 20, 10, p); c.drawLine(8, 3, 8, 7, p); c.drawLine(16, 3, 16, 7, p); break;
                case 32: c.drawLine(4, 7, 20, 7, p); c.drawPath(poly(6.5f, 7, 7.5f, 21, 16.5f, 21, 17.5f, 7), p); c.drawPath(poly(9, 7, 9, 4, 15, 4, 15, 7), p); c.drawLine(10.5f, 11, 10.5f, 17, p); c.drawLine(13.5f, 11, 13.5f, 17, p); break;
                case 33: c.drawRoundRect(new RectF(3, 5, 21, 19), 2.5f, 2.5f, p); c.drawCircle(8.5f, 10, 1.8f, p); c.drawPath(poly(3, 17, 9, 12, 13, 16, 16, 13, 21, 18), p); break;
                case 34: { Path q = poly(4, 20, 5, 15, 16, 4, 20, 8, 9, 19); q.close(); c.drawPath(q, p); c.drawLine(14, 6, 18, 10, p); break; }
                case 35: { c.drawCircle(12, 12, 9, p); Path a = new Path(); a.moveTo(9, 9.5f); a.cubicTo(9, 6, 15, 6, 15, 9.5f); a.cubicTo(15, 12, 12, 12, 12, 14.5f); c.drawPath(a, p); c.drawLine(12, 17.5f, 12, 17.6f, p); break; }
                case 36: { Path q = poly(12, 3, 14, 10, 21, 12, 14, 14, 12, 21, 10, 14, 3, 12, 10, 10); q.close(); c.drawPath(q, p); break; }
                case 37: { Path q = poly(4, 9, 8, 9, 13, 5, 13, 19, 8, 15, 4, 15); q.close(); c.drawPath(q, p); Path a = new Path(); a.moveTo(16, 9); a.cubicTo(17.5f, 10.5f, 17.5f, 13.5f, 16, 15); c.drawPath(a, p); Path b = new Path(); b.moveTo(18.5f, 6.5f); b.cubicTo(21.5f, 9.5f, 21.5f, 14.5f, 18.5f, 17.5f); c.drawPath(b, p); break; }
                case 38: { Path q = poly(4, 9, 8, 9, 13, 5, 13, 19, 8, 15, 4, 15); q.close(); c.drawPath(q, p); c.drawLine(16.5f, 9.5f, 21, 14.5f, p); c.drawLine(21, 9.5f, 16.5f, 14.5f, p); break; }
                case 39: c.drawRoundRect(new RectF(3, 6, 21, 19), 3, 3, p); c.drawLine(3, 10, 21, 10, p); c.drawCircle(16.5f, 14.5f, 1.2f, p); break;
                case 40: c.drawRoundRect(new RectF(7, 3, 17, 21), 2.5f, 2.5f, p); c.drawLine(11, 18, 13, 18, p); break;
                default: c.drawCircle(12, 12, 9, p); c.drawLine(3, 12, 21, 12, p); c.drawOval(new RectF(8.5f, 3, 15.5f, 21), p); break;
            }
            c.restore();
        }
    }

    // إعلان بيني عند نقطة انتقال طبيعية (يُعاد تعريفه في Ads؛ هنا افتراضي فارغ)
    protected void adInterstitial() {}
    // إعلان بيني (فيديو بملء الشاشة) ثم يُنفَّذ done مرة واحدة دائمًا (حتى لو لم يتوفر إعلان)
    protected void adInterstitialThen(Runnable done) { if (done != null) done.run(); }

    // يضع أيقونة خطية وحدها (بدون نص) في منتصف TextView
    protected void iconOnly(TextView t, int type, int color, int iconDp, int boxDp) {
        t.setText("");
        LineIc ic = new LineIc(type, color, dp(iconDp));
        t.setCompoundDrawablesWithIntrinsicBounds(null, ic, null, null);
        t.setPadding(0, dp(Math.max(0, (boxDp - iconDp) / 2)), 0, 0);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
    }

    // إن بدأ النص بإيموجي معروف يليه فراغ: نستبدله بأيقونة خطية داخل النص
    protected CharSequence liText(String s, int color, int sizeSp) {
        if (s == null || s.length() < 3) return s;
        for (int i = 0; i < LI_EMO.length; i++) {
            String e = LI_EMO[i];
            if (s.startsWith(e)) {
                int k = e.length();
                if (k < s.length() && s.charAt(k) == '\uFE0F') k++;
                if (k >= s.length() || s.charAt(k) != ' ') return s;
                String rest = s.substring(k + 1);
                if (rest.length() == 0 || rest.matches("\\d+")) return s;
                int px = (int) (sizeSp * getResources().getDisplayMetrics().scaledDensity * 1.15f);
                LineIc ic = new LineIc(i, color, px);
                ic.setBounds(0, -(int) (px * 0.82f), px, (int) (px * 0.18f));
                android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder("\uFFFC " + rest);
                sb.setSpan(new android.text.style.ImageSpan(ic, android.text.style.ImageSpan.ALIGN_BASELINE), 0, 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                return sb;
            }
        }
        return s;
    }

    // أيقونات مرسومة بنفس أشكال الصفحة القديمة (0 تعليق، 1 تمريرة، 2 هدف، 3 مشاهدات، 4 حفظ، 5 مشاركة)
    protected static class Ic extends Drawable {
        final int type, color, px;
        final boolean on;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Ic(int type, int color, boolean on, int px) { this.type = type; this.color = color; this.on = on; this.px = px; }
        @Override public int getIntrinsicWidth() { return px; }
        @Override public int getIntrinsicHeight() { return px; }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public void draw(Canvas c) {
            c.save();
            c.translate(getBounds().left, getBounds().top);
            float sc = px / 24f;
            c.scale(sc, sc);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(type == 2 ? 1.7f : 1.8f);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setColor(color);
            Path a = new Path();
            if (type == 0) {
                a.moveTo(21, 11.5f); a.cubicTo(21, 15.64f, 17.2f, 19, 12.5f, 19);
                a.cubicTo(11.6f, 19, 10.7f, 18.88f, 9.9f, 18.65f); a.lineTo(5, 21); a.lineTo(6.4f, 17.4f);
                a.cubicTo(5.5f, 16.3f, 4.5f, 14.5f, 4.5f, 12.5f); a.cubicTo(4.5f, 8.36f, 8.3f, 5, 13, 5);
                a.cubicTo(17.7f, 5, 21, 8.36f, 21, 11.5f); a.close();
                c.drawPath(a, p);
            } else if (type == 1) {
                RectF ov = new RectF(4, 4, 20, 20);
                a.arcTo(ov, 180, 133.5f);
                c.drawPath(a, p);
                Path h1 = new Path();
                h1.moveTo(18, 3); h1.lineTo(18, 7); h1.lineTo(14, 7);
                c.drawPath(h1, p);
                c.drawCircle(12, 12, 2.6f, p);
                Path a2 = new Path();
                a2.arcTo(ov, 0, 133.5f);
                c.drawPath(a2, p);
                Path h2 = new Path();
                h2.moveTo(6, 21); h2.lineTo(6, 17); h2.lineTo(10, 17);
                c.drawPath(h2, p);
            } else if (type == 2) {
                if (on) { p.setStyle(Paint.Style.FILL_AND_STROKE); }
                c.drawCircle(12, 12, 9, p);
                p.setStyle(Paint.Style.STROKE);
                p.setColor(on ? 0xFF0A1033 : color);
                a.moveTo(12, 8.2f); a.lineTo(15.2f, 10.5f); a.lineTo(14, 14.2f); a.lineTo(10, 14.2f); a.lineTo(8.8f, 10.5f); a.close();
                c.drawPath(a, p);
                c.drawLine(12, 8.2f, 12, 3.2f, p); c.drawLine(15.2f, 10.5f, 19.8f, 9, p);
                c.drawLine(14, 14.2f, 16.8f, 18.1f, p); c.drawLine(10, 14.2f, 7.2f, 18.1f, p);
                c.drawLine(8.8f, 10.5f, 4.2f, 9, p);
            } else if (type == 3) {
                c.drawLine(18, 20, 18, 10, p); c.drawLine(12, 20, 12, 4, p); c.drawLine(6, 20, 6, 14, p);
            } else if (type == 4) {
                a.moveTo(19, 21); a.lineTo(12, 16); a.lineTo(5, 21); a.lineTo(5, 5); a.quadTo(5, 3, 7, 3);
                a.lineTo(17, 3); a.quadTo(19, 3, 19, 5); a.close();
                if (on) p.setStyle(Paint.Style.FILL_AND_STROKE);
                c.drawPath(a, p);
            } else if (type == 6) {
                a.moveTo(3, 10.5f); a.lineTo(12, 3); a.lineTo(21, 10.5f); a.lineTo(21, 20); a.quadTo(21, 21, 20, 21);
                a.lineTo(15, 21); a.lineTo(15, 15); a.lineTo(9, 15); a.lineTo(9, 21); a.lineTo(4, 21); a.quadTo(3, 21, 3, 20); a.close();
                if (on) p.setStyle(Paint.Style.FILL_AND_STROKE);
                c.drawPath(a, p);
            } else if (type == 7) {
                c.drawCircle(12, 12, 9, p);
                a.moveTo(12, 8.2f); a.lineTo(15.2f, 10.5f); a.lineTo(14, 14.2f); a.lineTo(10, 14.2f); a.lineTo(8.8f, 10.5f); a.close();
                if (on) p.setStyle(Paint.Style.FILL_AND_STROKE);
                c.drawPath(a, p);
                p.setStyle(Paint.Style.STROKE);
                c.drawLine(12, 8.2f, 12, 3.2f, p); c.drawLine(15.2f, 10.5f, 19.8f, 9, p);
                c.drawLine(14, 14.2f, 16.8f, 18.1f, p); c.drawLine(10, 14.2f, 7.2f, 18.1f, p);
                c.drawLine(8.8f, 10.5f, 4.2f, 9, p);
            } else if (type == 8) {
                c.drawRoundRect(new RectF(3, 5, 21, 19), 4, 4, p);
                a.moveTo(10.2f, 9.4f); a.lineTo(10.2f, 14.6f); a.lineTo(14.6f, 12); a.close();
                if (on) p.setStyle(Paint.Style.FILL_AND_STROKE);
                c.drawPath(a, p);
            } else if (type == 9) {
                if (on) { p.setStyle(Paint.Style.FILL_AND_STROKE); }
                c.drawRoundRect(new RectF(3, 5, 21, 19), 2.5f, 2.5f, p);
                a.moveTo(3.8f, 7.2f); a.lineTo(12, 13.5f); a.lineTo(20.2f, 7.2f);
                p.setStyle(Paint.Style.STROKE);
                if (on) p.setColor(0xFF0A1033);
                c.drawPath(a, p);
            } else if (type == 10) {
                c.drawCircle(12, 8, 3.6f, p);
                a.moveTo(4.5f, 20); a.cubicTo(5.1f, 16, 8.1f, 14, 12, 14); a.cubicTo(15.9f, 14, 18.9f, 16, 19.5f, 20); a.close();
                if (on) p.setStyle(Paint.Style.FILL_AND_STROKE);
                c.drawPath(a, p);
            } else if (type == 11) {
                p.setStyle(Paint.Style.FILL);
                a.moveTo(7, 4); a.lineTo(17, 4); a.lineTo(21.5f, 9.2f); a.lineTo(12, 20.5f); a.lineTo(2.5f, 9.2f); a.close();
                c.drawPath(a, p);
            } else if (type == 14) {
                a.moveTo(4, 20); a.lineTo(8, 19); a.lineTo(19, 8); a.lineTo(16, 5); a.lineTo(5, 16); a.close();
                c.drawPath(a, p);
                c.drawLine(14, 7, 17, 10, p);
            } else if (type == 15) {
                c.drawLine(4, 7, 20, 7, p);
                a.moveTo(6, 7); a.lineTo(7, 20); a.lineTo(17, 20); a.lineTo(18, 7);
                c.drawPath(a, p);
                Path hd = new Path();
                hd.moveTo(9, 7); hd.lineTo(9, 4); hd.lineTo(15, 4); hd.lineTo(15, 7);
                c.drawPath(hd, p);
                c.drawLine(10, 11, 10, 16, p); c.drawLine(14, 11, 14, 16, p);
            } else if (type == 16) {
                c.drawLine(5, 21, 5, 4, p);
                a.moveTo(5, 4); a.lineTo(18, 4); a.lineTo(15, 8); a.lineTo(18, 12); a.lineTo(5, 12);
                c.drawPath(a, p);
            } else if (type == 17) {
                a.moveTo(13, 2); a.lineTo(5, 13); a.lineTo(11, 13); a.lineTo(10, 22); a.lineTo(19, 10); a.lineTo(13, 10); a.close();
                c.drawPath(a, p);
            } else if (type == 18 || type == 19) {
                c.drawCircle(9, 8, 3.5f, p);
                a.moveTo(3, 20); a.cubicTo(3.5f, 16, 6, 14, 9, 14); a.cubicTo(12, 14, 14.5f, 16, 15, 20);
                c.drawPath(a, p);
                c.drawLine(16, 10, 22, 10, p);
                if (type == 18) c.drawLine(19, 7, 19, 13, p);
            } else if (type == 20) {
                a.moveTo(4, 9); a.lineTo(8, 9); a.lineTo(13, 5); a.lineTo(13, 19); a.lineTo(8, 15); a.lineTo(4, 15); a.close();
                c.drawPath(a, p);
                c.drawLine(17, 9, 22, 15, p); c.drawLine(22, 9, 17, 15, p);
            } else if (type == 60) {
                c.drawLine(12, 4, 12, 15, p); c.drawLine(7.5f, 10.8f, 12, 15.2f, p); c.drawLine(16.5f, 10.8f, 12, 15.2f, p);
                a.moveTo(4.5f, 15.5f); a.lineTo(4.5f, 19); a.quadTo(4.5f, 20, 5.5f, 20); a.lineTo(18.5f, 20); a.quadTo(19.5f, 20, 19.5f, 19); a.lineTo(19.5f, 15.5f);
                c.drawPath(a, p);
            } else if (type == 61) {
                c.drawRoundRect(new RectF(3, 9, 12, 15), 3, 3, p);
                c.drawRoundRect(new RectF(12, 9, 21, 15), 3, 3, p);
                c.drawLine(9, 12, 15, 12, p);
            } else if (type == 21) {
                c.drawCircle(12, 12, 9, p);
                c.drawLine(5.6f, 5.6f, 18.4f, 18.4f, p);
            } else if (type == 22) {
                c.drawCircle(12, 12, 9, p);
                c.drawLine(9, 9, 15, 15, p); c.drawLine(15, 9, 9, 15, p);
            } else if (type == 23) {
                a.moveTo(5, 8); a.lineTo(19, 8); a.lineTo(18, 20); a.lineTo(6, 20); a.close();
                c.drawPath(a, p);
                Path b2 = new Path(); b2.moveTo(9, 8); b2.lineTo(9, 7); b2.cubicTo(9, 3.5f, 15, 3.5f, 15, 7); b2.lineTo(15, 8);
                c.drawPath(b2, p);
            } else if (type == 24) {
                c.drawRoundRect(new RectF(3, 7, 21, 19), 3, 3, p);
                a.moveTo(3, 10); a.lineTo(3, 8); a.quadTo(3, 6, 5, 6); a.lineTo(16, 6);
                c.drawPath(a, p);
                p.setStyle(Paint.Style.FILL); c.drawCircle(16.5f, 13, 1.4f, p);
            } else if (type == 25) {
                a.moveTo(12, 3); a.lineTo(14.6f, 8.6f); a.lineTo(20.6f, 9.3f); a.lineTo(16.1f, 13.4f);
                a.lineTo(17.3f, 19.4f); a.lineTo(12, 16.4f); a.lineTo(6.7f, 19.4f); a.lineTo(7.9f, 13.4f);
                a.lineTo(3.4f, 9.3f); a.lineTo(9.4f, 8.6f); a.close();
                c.drawPath(a, p);
            } else if (type == 26) {
                c.drawRoundRect(new RectF(5, 3, 19, 21), 3, 3, p);
                p.setStyle(Paint.Style.FILL); c.drawCircle(12, 12, 2.4f, p);
            } else if (type == 30) {
                // مشبك إرفاق
                a.moveTo(21.44f, 11.05f); a.lineTo(12.25f, 20.24f);
                a.arcTo(new RectF(2.005f, 9.995f, 14.005f, 21.995f), 45, 180);
                a.lineTo(12.95f, 2.56f);
                a.arcTo(new RectF(11.78f, 1.39f, 19.78f, 9.39f), 225, 180);
                a.lineTo(9.41f, 17.41f);
                a.arcTo(new RectF(6, 14, 10, 18), 45, 180);
                a.lineTo(15.07f, 6.10f);
                c.drawPath(a, p);
            } else if (type == 31) {
                // كاميرا
                c.drawRoundRect(new RectF(2.5f, 7, 21.5f, 20), 3, 3, p);
                a.moveTo(8.5f, 7); a.lineTo(10, 4.5f); a.lineTo(14, 4.5f); a.lineTo(15.5f, 7);
                c.drawPath(a, p);
                c.drawCircle(12, 13.5f, 3.6f, p);
            } else if (type == 33) {
                // كاميرا فيديو
                c.drawRoundRect(new RectF(2, 6.5f, 16, 17.5f), 3, 3, p);
                a.moveTo(16, 10.5f); a.lineTo(22, 7.5f); a.lineTo(22, 16.5f); a.lineTo(16, 13.5f); a.close();
                c.drawPath(a, p);
            } else if (type == 34) {
                // نسخ
                c.drawRoundRect(new RectF(8.5f, 8.5f, 20.5f, 20.5f), 3, 3, p);
                a.moveTo(15.5f, 8.5f); a.lineTo(15.5f, 6); a.quadTo(15.5f, 3.5f, 13, 3.5f); a.lineTo(6, 3.5f);
                a.quadTo(3.5f, 3.5f, 3.5f, 6); a.lineTo(3.5f, 13); a.quadTo(3.5f, 15.5f, 6, 15.5f); a.lineTo(8.5f, 15.5f);
                c.drawPath(a, p);
            } else if (type == 35) {
                // إحصائيات
                c.drawRoundRect(new RectF(3.5f, 3.5f, 20.5f, 20.5f), 3.5f, 3.5f, p);
                c.drawLine(8, 17, 8, 12, p); c.drawLine(12, 17, 12, 7.5f, p); c.drawLine(16, 17, 16, 10.5f, p);
            } else if (type == 36) {
                // مكافآت (ورقة نقدية)
                c.drawRoundRect(new RectF(2.5f, 6, 21.5f, 18), 2.5f, 2.5f, p);
                c.drawCircle(12, 12, 3, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(6, 12, 1.1f, p); c.drawCircle(18, 12, 1.1f, p);
            } else if (type == 37) {
                // إعدادات
                c.drawCircle(12, 12, 3.2f, p);
                for (int k = 0; k < 8; k++) {
                    double an = Math.PI / 4 * k;
                    c.drawLine((float) (12 + 6.4 * Math.cos(an)), (float) (12 + 6.4 * Math.sin(an)), (float) (12 + 9.4 * Math.cos(an)), (float) (12 + 9.4 * Math.sin(an)), p);
                }
                c.drawCircle(12, 12, 6.4f, p);
            } else if (type == 38) {
                // هدية
                c.drawRoundRect(new RectF(4, 11, 20, 21), 2.5f, 2.5f, p);
                c.drawRoundRect(new RectF(2.5f, 7, 21.5f, 11), 2, 2, p);
                c.drawLine(12, 7, 12, 21, p);
                c.drawCircle(8.8f, 4.8f, 2.2f, p); c.drawCircle(15.2f, 4.8f, 2.2f, p);
            } else if (type == 39) {
                // رابط
                c.save(); c.rotate(-45, 12, 12);
                c.drawRoundRect(new RectF(1.5f, 8.5f, 13, 15.5f), 3.5f, 3.5f, p);
                c.drawRoundRect(new RectF(11, 8.5f, 22.5f, 15.5f), 3.5f, 3.5f, p);
                c.restore();
            } else if (type == 40) {
                // هدف
                c.drawCircle(12, 12, 9, p); c.drawCircle(12, 12, 5.2f, p);
                p.setStyle(Paint.Style.FILL); c.drawCircle(12, 12, 1.8f, p);
            } else if (type == 41) {
                // كأس
                a.moveTo(7, 4); a.lineTo(17, 4); a.lineTo(17, 9); a.cubicTo(17, 12, 14.5f, 14, 12, 14); a.cubicTo(9.5f, 14, 7, 12, 7, 9); a.close();
                c.drawPath(a, p);
                c.drawArc(new RectF(3, 5, 9, 11), 90, 180, false, p);
                c.drawArc(new RectF(15, 5, 21, 11), -90, 180, false, p);
                c.drawLine(12, 14, 12, 18, p); c.drawLine(8, 20.5f, 16, 20.5f, p);
            } else if (type == 42) {
                // منحنى
                a.moveTo(3, 17); a.lineTo(9, 11); a.lineTo(13, 15); a.lineTo(21, 6);
                c.drawPath(a, p);
                Path hd2 = new Path(); hd2.moveTo(16, 6); hd2.lineTo(21, 6); hd2.lineTo(21, 11);
                c.drawPath(hd2, p);
            } else if (type == 43) {
                // عين
                a.moveTo(2, 12); a.quadTo(12, 3, 22, 12); a.quadTo(12, 21, 2, 12); a.close();
                c.drawPath(a, p);
                c.drawCircle(12, 12, 3, p);
            } else if (type == 44) {
                // صاروخ
                a.moveTo(12, 2.5f); a.cubicTo(16.5f, 5.5f, 17.5f, 11, 15.5f, 16); a.lineTo(8.5f, 16); a.cubicTo(6.5f, 11, 7.5f, 5.5f, 12, 2.5f); a.close();
                c.drawPath(a, p);
                c.drawCircle(12, 9.5f, 1.8f, p);
                c.drawLine(8.5f, 13.5f, 5.5f, 17, p); c.drawLine(15.5f, 13.5f, 18.5f, 17, p);
                c.drawLine(12, 18, 12, 21.5f, p);
            } else if (type == 45) {
                // تاج
                a.moveTo(3.5f, 18.5f); a.lineTo(3.5f, 8); a.lineTo(8.5f, 12.5f); a.lineTo(12, 6); a.lineTo(15.5f, 12.5f); a.lineTo(20.5f, 8); a.lineTo(20.5f, 18.5f); a.close();
                c.drawPath(a, p);
            } else if (type == 46) {
                // مجموعة أشخاص
                c.drawCircle(9, 8, 3.2f, p);
                a.moveTo(3, 19); a.cubicTo(3.5f, 15.5f, 6, 14, 9, 14); a.cubicTo(12, 14, 14.5f, 15.5f, 15, 19);
                c.drawPath(a, p);
                c.drawCircle(16.5f, 9, 2.4f, p);
                Path a3 = new Path(); a3.moveTo(16, 14.3f); a3.cubicTo(18.8f, 14.4f, 20.5f, 15.8f, 21, 19);
                c.drawPath(a3, p);
            } else if (type == 51) {
                // برق
                a.moveTo(13.5f, 2.5f); a.lineTo(5.5f, 13.5f); a.lineTo(11.5f, 13.5f); a.lineTo(10.5f, 21.5f); a.lineTo(18.5f, 10.5f); a.lineTo(12.5f, 10.5f); a.close();
                c.drawPath(a, p);
            } else if (type == 52) {
                // سهم للأسفل
                c.drawLine(12, 4, 12, 19, p); c.drawLine(5.5f, 12.5f, 12, 19, p); c.drawLine(18.5f, 12.5f, 12, 19, p);
            } else if (type == 53) {
                // ساعة / سجل
                c.drawCircle(12, 12, 9, p); c.drawLine(12, 7, 12, 12, p); c.drawLine(12, 12, 15.5f, 14, p);
            } else if (type == 56) {
                // بحث
                p.setStrokeWidth(2.8f);
                c.drawCircle(10, 10, 6.2f, p); c.drawLine(14.8f, 14.8f, 20, 20, p);
            } else if (type == 57) {
                // جرس
                a.moveTo(5.5f, 17.5f); a.lineTo(18.5f, 17.5f); a.cubicTo(17f, 16f, 16.5f, 14.5f, 16.5f, 11.5f); a.cubicTo(16.5f, 8.5f, 14.5f, 6.5f, 12, 6.5f); a.cubicTo(9.5f, 6.5f, 7.5f, 8.5f, 7.5f, 11.5f); a.cubicTo(7.5f, 14.5f, 7f, 16f, 5.5f, 17.5f);
                p.setStyle(Paint.Style.FILL_AND_STROKE); p.setStrokeWidth(1.6f);
                c.drawPath(a, p); c.drawLine(12, 3.8f, 12, 6.5f, p);
                p.setStyle(Paint.Style.FILL); c.drawCircle(12, 20, 2.1f, p);
            } else if (type == 55) {
                // دائرة بعلامة ×
                c.drawCircle(12, 12, 9, p); c.drawLine(8.8f, 8.8f, 15.2f, 15.2f, p); c.drawLine(15.2f, 8.8f, 8.8f, 15.2f, p);
            } else if (type == 54) {
                // علامة صح داخل دائرة
                c.drawCircle(12, 12, 9, p); c.drawLine(8, 12.3f, 11, 15.3f, p); c.drawLine(11, 15.3f, 16.3f, 9, p);
            } else if (type == 47) {
                // زائد
                c.drawLine(12, 5, 12, 19, p); c.drawLine(5, 12, 19, 12, p);
            } else if (type == 48) {
                // تقويم
                c.drawRoundRect(new RectF(3.5f, 5, 20.5f, 20.5f), 3, 3, p);
                c.drawLine(3.5f, 10, 20.5f, 10, p); c.drawLine(8, 3, 8, 6.5f, p); c.drawLine(16, 3, 16, 6.5f, p);
            } else if (type == 49) {
                // استفهام
                c.drawCircle(12, 12, 9, p);
                a.moveTo(9.3f, 9.5f); a.cubicTo(9.3f, 6.8f, 14.7f, 6.8f, 14.7f, 9.6f); a.cubicTo(14.7f, 11.4f, 12, 11.7f, 12, 13.6f);
                c.drawPath(a, p);
                p.setStyle(Paint.Style.FILL); c.drawCircle(12, 17, 1.1f, p);
            } else if (type == 50) {
                // شبكة
                p.setStyle(Paint.Style.FILL);
                c.drawRoundRect(new RectF(3.5f, 3.5f, 10.8f, 10.8f), 1.6f, 1.6f, p); c.drawRoundRect(new RectF(13.2f, 3.5f, 20.5f, 10.8f), 1.6f, 1.6f, p);
                c.drawRoundRect(new RectF(3.5f, 13.2f, 10.8f, 20.5f), 1.6f, 1.6f, p); c.drawRoundRect(new RectF(13.2f, 13.2f, 20.5f, 20.5f), 1.6f, 1.6f, p);
            } else if (type == 12) {
                p.setStyle(Paint.Style.FILL);
                c.drawRoundRect(new RectF(6, 4, 10, 20), 1, 1, p);
                c.drawRoundRect(new RectF(14, 4, 18, 20), 1, 1, p);
            } else if (type == 13) {
                p.setStyle(Paint.Style.FILL);
                a.moveTo(7, 4); a.lineTo(20, 12); a.lineTo(7, 20); a.close();
                c.drawPath(a, p);
            } else {
                a.moveTo(4, 12); a.lineTo(4, 20); a.quadTo(4, 22, 6, 22); a.lineTo(18, 22); a.quadTo(20, 22, 20, 20); a.lineTo(20, 12);
                c.drawPath(a, p);
                Path b = new Path();
                b.moveTo(16, 6); b.lineTo(12, 2); b.lineTo(8, 6);
                c.drawPath(b, p);
                c.drawLine(12, 2, 12, 15, p);
            }
            c.restore();
        }
    }

    protected void setIc(TextView t, int type, int color, boolean on) {
        // الأيقونة والرقم بجانبها في صف واحد: كل الخلايا بنفس الشكل والمحاذاة
        t.setCompoundDrawablesRelativeWithIntrinsicBounds(new Ic(type, color, on, dp(20)), null, null, null);
        t.setCompoundDrawablePadding(t.getText().toString().trim().length() == 0 ? 0 : dp(5));
        t.setMinHeight(dp(44));
        t.setTextSize(13);
        t.setGravity(t.getText().toString().trim().length() == 0 ? Gravity.CENTER : (Gravity.CENTER_VERTICAL | Gravity.START));
        t.setTextColor(color);
    }

    protected static class Holder {
        TextView avatar, name, time, body, video, heart, cm, rp, vw, sv, sh, more, supBtn;
        LinearLayout rope, pred, supbar, boostBox;
        TextView boostPill;
        ImageView avImg, img;
    }

    protected static class Wrap extends FrameLayout {
        final Holder h = new Holder();
        Wrap(Context c) { super(c); }
    }

    // TextView يحوّل الإيموجي المعروف في أول النص إلى أيقونة خطية تلقائيًا (إلا إن كان raw للنصوص التي يكتبها المستخدمون)
    protected class LiTv extends TextView {
        boolean raw;
        LiTv(android.content.Context c) { super(c); }
        @Override public void setText(CharSequence text, BufferType type) {
            if (!raw && text instanceof String && text.length() >= 3 && text.charAt(0) >= 0x2000) {
                float sp = getTextSize() / getResources().getDisplayMetrics().scaledDensity;
                CharSequence c2 = liText((String) text, getCurrentTextColor(), Math.round(sp));
                if (c2 != text) { super.setText(c2, BufferType.SPANNABLE); return; }
            }
            super.setText(text, type);
        }
    }
    protected TextView rawText(TextView t) { if (t instanceof LiTv) ((LiTv) t).raw = true; return t; }

    protected TextView tv(int color, int size, boolean bold) {
        TextView t = new LiTv(this);
        t.setTextColor(color);
        t.setTextSize(size);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    protected GradientDrawable oval(int fill, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(fill);
        if (stroke != 0) g.setStroke(dp(2), stroke);
        return g;
    }

    protected void toast(String m) { Toast.makeText(this, m, Toast.LENGTH_SHORT).show(); }

    protected String ago(String iso) {
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss");
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date d = f.parse(iso.substring(0, 19));
            long s = (System.currentTimeMillis() - d.getTime()) / 1000;
            if (s < 60) return L("الآن", "Now");
            if (s < 3600) return L("منذ ", " ago ") + (s / 60) + T(" د");
            if (s < 86400) return L("منذ ", " ago ") + (s / 3600) + T(" س");
            return L("منذ ", " ago ") + (s / 86400) + T(" يوم");
        } catch (Exception e) {
            return "";
        }
    }

    // ---------------- الشبكة ----------------
    // يجدّد الجلسة تلقائيًا عند 401 (انتهاء الرمز) ثم يُعاد الطلب مرة واحدة. تُعاد Auth تعريفها.
    protected boolean refreshSession() { return false; }
    private long authRefreshAt = 0;
    protected synchronized boolean refreshOn401() {
        long now = System.currentTimeMillis();
        if (now - authRefreshAt < 15000) return true; // جُدّد للتو (طلب آخر) فأعد المحاولة بالرمز الجديد
        boolean ok = false;
        try { ok = refreshSession(); } catch (Exception ignore) {}
        if (ok) authRefreshAt = now;
        return ok;
    }

    protected String get(String path) throws Exception { return get(path, true); }

    private String get(String path, boolean retry) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url + "/rest/v1/" + path).openConnection();
        c.setRequestProperty("apikey", key);
        c.setRequestProperty("Authorization", "Bearer " + token);
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        int code = c.getResponseCode();
        if (code == 401 && retry && refreshOn401()) return get(path, false);
        BufferedReader r = new BufferedReader(new InputStreamReader(code >= 400 ? c.getErrorStream() : c.getInputStream(), "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String ln;
        while ((ln = r.readLine()) != null) sb.append(ln);
        r.close();
        if (code >= 400) { banCheck(sb.toString()); throw new Exception("HTTP " + code + " " + sb); }
        return sb.toString();
    }

    protected void send(String method, String path, String body) throws Exception {
        sendUrl(method, url + "/rest/v1/" + path, body, "return=minimal");
    }

    protected void sendUrl(String method, String full, String body) throws Exception {
        sendUrl(method, full, body, "return=minimal");
    }

    // يرسل طلبًا ويعيد نص الرد (لاستدعاء دوال القاعدة rpc)
    // من admin-reports.js: رسالة مفهومة بدل account_banned عند التفاعل وأنت محظور
    protected void banCheck(final String t) {
        if (t != null && t.indexOf("account_banned") >= 0) {
            runOnUiThread(new Runnable() {
                @Override public void run() { Toast.makeText(Base.this, L("حسابك موقوف حاليًا عن النشر والتفاعل، يمكنك التصفح فقط. تفاصيل الإيقاف في ملفك الشخصي.", "Your account is currently suspended from posting and interacting; you can only browse. Details are in your profile."), Toast.LENGTH_LONG).show(); }
            });
        }
    }

    protected String rpc(String fn, String body) throws Exception { return rpc(fn, body, true); }

    private String rpc(String fn, String body, boolean retry) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url + "/rest/v1/rpc/" + fn).openConnection();
        c.setRequestMethod("POST");
        c.setRequestProperty("apikey", key);
        c.setRequestProperty("Authorization", "Bearer " + token);
        c.setRequestProperty("Content-Type", "application/json");
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setDoOutput(true);
        c.getOutputStream().write(body.getBytes("UTF-8"));
        int code = c.getResponseCode();
        if (code == 401 && retry && refreshOn401()) return rpc(fn, body, false);
        BufferedReader r = new BufferedReader(new InputStreamReader(code >= 400 ? c.getErrorStream() : c.getInputStream(), "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String ln;
        while ((ln = r.readLine()) != null) sb.append(ln);
        r.close();
        if (code >= 400) { banCheck(sb.toString()); throw new Exception(sb.toString().length() > 0 ? sb.toString() : ("HTTP " + code)); }
        return sb.toString();
    }

    protected void sendUrl(String method, String full, String body, String prefer) throws Exception { sendUrl(method, full, body, prefer, true); }

    private void sendUrl(String method, String full, String body, String prefer, boolean retry) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(full).openConnection();
        c.setRequestMethod(method);
        c.setRequestProperty("apikey", key);
        c.setRequestProperty("Authorization", "Bearer " + token);
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestProperty("Prefer", prefer);
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        if (body != null) {
            c.setDoOutput(true);
            c.getOutputStream().write(body.getBytes("UTF-8"));
        }
        int code = c.getResponseCode();
        if (code == 401 && retry && refreshOn401()) { sendUrl(method, full, body, prefer, false); return; }
        if (code >= 300) {
            String msg = "";
            try {
                BufferedReader r = new BufferedReader(new InputStreamReader(c.getErrorStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String ln;
                while ((ln = r.readLine()) != null) sb.append(ln);
                msg = sb.toString();
            } catch (Exception ignore) {}
            banCheck(msg);
            throw new Exception("HTTP " + code + " " + msg);
        }
    }

    protected void count(String table, String ids, int slot) {
        try {
            JSONArray a = new JSONArray(get(table + "?select=post_id&post_id=in.(" + ids + ")"));
            HashMap<String, Integer> cnt = new HashMap<String, Integer>();
            for (int i = 0; i < a.length(); i++) {
                String k = String.valueOf(a.getJSONObject(i).optLong("post_id"));
                Integer c0 = cnt.get(k);
                cnt.put(k, c0 == null ? 1 : c0 + 1);
            }
            for (String k : ids.split(",")) {
                int[] s = stats.get(k.trim());
                if (s != null) { Integer c1 = cnt.get(k.trim()); s[slot] = c1 == null ? 0 : c1; }
            }
        } catch (Exception ignore) {}
    }

    // ---------------- الصور ----------------
    // رابط صورة صالح: http(s) أو بطاقة NFT مخزّنة كـ SVG داخل الرابط (data:image/svg+xml)
    protected static boolean isImg(String u) {
        return u != null && (u.startsWith("http") || u.startsWith("data:image/svg+xml"));
    }

    private static int svgColor(String s, int def) {
        try {
            if (s == null) return def;
            s = s.trim();
            if (s.startsWith("rgba")) {
                String[] p = s.substring(s.indexOf('(') + 1, s.indexOf(')')).split(",");
                int a = (int) Math.round(Float.parseFloat(p[3].trim()) * 255);
                return Color.argb(a, Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim()), Integer.parseInt(p[2].trim()));
            }
            if (s.startsWith("rgb")) {
                String[] p = s.substring(s.indexOf('(') + 1, s.indexOf(')')).split(",");
                return Color.rgb(Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim()), Integer.parseInt(p[2].trim()));
            }
            return Color.parseColor(s);
        } catch (Exception e) { return def; }
    }

    private static String svgAttr(String tag, String name) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?:^|\\s)" + name + "=\"([^\"]*)\"").matcher(tag);
        return m.find() ? m.group(1) : null;
    }

    // يرسم بطاقة NFT (SVG بسيط: خلفية متدرجة + دائرة + نصوص) إلى صورة
    protected Bitmap svgCardBitmap(String uri) {
        try {
            String svg = java.net.URLDecoder.decode(uri.substring(uri.indexOf(',') + 1), "UTF-8");
            int W = 256;
            Bitmap bm = Bitmap.createBitmap(W, W, Bitmap.Config.ARGB_8888);
            Canvas cv = new Canvas(bm);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            // الخلفية
            java.util.regex.Matcher st = java.util.regex.Pattern.compile("stop-color=\"([^\"]*)\"").matcher(svg);
            int c1 = 0xFF1B2766, c2 = 0xFF050A26;
            if (st.find()) c1 = svgColor(st.group(1), c1);
            if (st.find()) c2 = svgColor(st.group(1), c2);
            java.util.regex.Matcher rc = java.util.regex.Pattern.compile("<rect ([^>]*)>").matcher(svg);
            float rx = 28;
            if (rc.find()) { String r = svgAttr(rc.group(1), "rx"); if (r != null) rx = Float.parseFloat(r); }
            p.setShader(new android.graphics.LinearGradient(0, 0, W, W, c1, c2, android.graphics.Shader.TileMode.CLAMP));
            cv.drawRoundRect(new RectF(0, 0, W, W), rx, rx, p);
            p.setShader(null);
            // الدوائر
            java.util.regex.Matcher cm = java.util.regex.Pattern.compile("<circle ([^>]*)>").matcher(svg);
            while (cm.find()) {
                String t = cm.group(1);
                p.setColor(svgColor(svgAttr(t, "fill"), 0x2E000000));
                cv.drawCircle(Float.parseFloat(svgAttr(t, "cx")), Float.parseFloat(svgAttr(t, "cy")), Float.parseFloat(svgAttr(t, "r")), p);
            }
            // النصوص
            java.util.regex.Matcher tm = java.util.regex.Pattern.compile("<text ([^>]*)>(.*?)</text>", java.util.regex.Pattern.DOTALL).matcher(svg);
            while (tm.find()) {
                String t = tm.group(1);
                String txt = tm.group(2);
                Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
                String fs = svgAttr(t, "font-size");
                tp.setTextSize(fs == null ? 16 : Float.parseFloat(fs));
                String fw = svgAttr(t, "font-weight");
                tp.setTypeface(Typeface.create(Typeface.SANS_SERIF, fw != null && Integer.parseInt(fw) >= 600 ? Typeface.BOLD : Typeface.NORMAL));
                int col = svgColor(svgAttr(t, "fill"), Color.WHITE);
                String fo = svgAttr(t, "fill-opacity");
                if (fo != null) col = Color.argb((int) Math.round(Float.parseFloat(fo) * 255), Color.red(col), Color.green(col), Color.blue(col));
                tp.setColor(col);
                if ("middle".equals(svgAttr(t, "text-anchor"))) tp.setTextAlign(Paint.Align.CENTER);
                String ls = svgAttr(t, "letter-spacing");
                if (ls != null && android.os.Build.VERSION.SDK_INT >= 21) tp.setLetterSpacing(Float.parseFloat(ls) / tp.getTextSize());
                float x = Float.parseFloat(svgAttr(t, "x")), y = Float.parseFloat(svgAttr(t, "y"));
                cv.drawText(android.text.Html.fromHtml(txt).toString(), x, y, tp);
            }
            return bm;
        } catch (Throwable e) { return null; }
    }

    // ---------- تخزين الصور على الهاتف (يبقى بعد إغلاق التطبيق) ----------
    protected static boolean imgTrimmed = false;
    protected java.io.File imgDisk(String u) {
        try {
            if (u == null || !u.startsWith("http")) return null;
            java.io.File d = new java.io.File(getCacheDir(), "imgc");
            if (!d.exists()) d.mkdirs();
            byte[] h = java.security.MessageDigest.getInstance("MD5").digest(u.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte b : h) sb.append(String.format("%02x", b));
            return new java.io.File(d, sb.toString());
        } catch (Exception e) { return null; }
    }
    protected byte[] imgReadFile(java.io.File f) {
        try {
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            return bo.toByteArray();
        } catch (Exception e) { return null; }
    }
    protected Bitmap imgDecode(byte[] bytes) {
        try {
            if (bytes == null || bytes.length == 0) return null;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
            int ss = 1;
            while (o.outWidth / (ss * 2) >= 1080) ss *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = ss;
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o2);
        } catch (Throwable e) { return null; }
    }
    // يحذف الصور الأقدم من 30 يومًا، وإن زاد الحجم عن 80MB يحذف الأقدم حتى 60MB
    protected void imgTrim() {
        try {
            java.io.File[] fs = new java.io.File(getCacheDir(), "imgc").listFiles();
            if (fs == null) return;
            long now = System.currentTimeMillis(), total = 0;
            List<java.io.File> keep = new ArrayList<java.io.File>();
            for (java.io.File f : fs) {
                if (now - f.lastModified() > 30L * 24 * 3600 * 1000) { f.delete(); continue; }
                total += f.length();
                keep.add(f);
            }
            if (total <= 80L * 1024 * 1024) return;
            java.util.Collections.sort(keep, new java.util.Comparator<java.io.File>() {
                @Override public int compare(java.io.File x, java.io.File y) { return Long.compare(x.lastModified(), y.lastModified()); }
            });
            for (java.io.File f : keep) {
                if (total <= 60L * 1024 * 1024) break;
                total -= f.length();
                f.delete();
            }
        } catch (Exception ignore) {}
    }

    protected void loadImage(final String u, final ImageView iv) {
        iv.setTag(u);
        Bitmap hit = cache.get(u);
        if (hit != null) { iv.setImageBitmap(hit); return; }
        if (!imgTrimmed) { imgTrimmed = true; pool.execute(new Runnable() { @Override public void run() { imgTrim(); } }); }
        final java.io.File df = imgDisk(u);
        // صورة صغيرة محفوظة على الهاتف: نعرضها فورًا بلا مربع مؤقت
        if (df != null && df.exists() && df.length() > 0 && df.length() <= 150 * 1024
                && System.currentTimeMillis() - df.lastModified() < 30L * 24 * 3600 * 1000) {
            Bitmap sb0 = imgDecode(imgReadFile(df));
            if (sb0 != null) { cache.put(u, sb0); iv.setImageBitmap(sb0); return; }
        }
        iv.setImageDrawable(new ColorDrawable(0xFF1B2766));
        if (u != null && u.startsWith("data:image/svg+xml")) {
            final Bitmap sb = svgCardBitmap(u);
            if (sb != null) { cache.put(u, sb); iv.setImageBitmap(sb); }
            return;
        }
        pool.execute(new Runnable() {
            @Override public void run() {
                try {
                    byte[] bytes = null;
                    if (df != null && df.exists() && df.length() > 0 && System.currentTimeMillis() - df.lastModified() < 30L * 24 * 3600 * 1000) bytes = imgReadFile(df);
                    Bitmap fromDisk = bytes == null ? null : imgDecode(bytes);
                    if (fromDisk == null) {
                        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
                        c.setConnectTimeout(15000);
                        c.setReadTimeout(20000);
                        InputStream in = c.getInputStream();
                        ByteArrayOutputStream bo = new ByteArrayOutputStream();
                        byte[] buf = new byte[16384];
                        int n;
                        while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
                        in.close();
                        bytes = bo.toByteArray();
                    }
                    final Bitmap bm = fromDisk != null ? fromDisk : imgDecode(bytes);
                    if (bm == null) { loadImageFailed(u, iv); return; }
                    if (fromDisk == null && df != null) {
                        try {
                            java.io.File tmp = new java.io.File(df.getParentFile(), df.getName() + ".tmp");
                            java.io.FileOutputStream fo = new java.io.FileOutputStream(tmp);
                            fo.write(bytes);
                            fo.close();
                            if (!tmp.renameTo(df)) tmp.delete();
                        } catch (Exception ignore) {}
                    }
                    cache.put(u, bm);
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (u.equals(iv.getTag())) iv.setImageBitmap(bm);
                        }
                    });
                } catch (Exception ignore) { loadImageFailed(u, iv); }
            }
        });
    }

    // عند فشل تحميل الصورة: نزيل المربع الكحلي المؤقت ليظهر الحرف الاحتياطي تحته
    protected void loadImageFailed(final String u, final ImageView iv) {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                if (u != null && u.equals(iv.getTag())) iv.setImageDrawable(null);
            }
        });
    }

    protected void showImage(String u) {
        Bitmap b = cache.get(u);
        if (b == null) return;
        final Dialog d = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        ImageView iv = new ImageView(this);
        iv.setBackgroundColor(Color.BLACK);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setImageBitmap(b);
        iv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        d.setContentView(iv);
        d.show();
    }

    protected void playVideo(String u) {
        if (u == null || u.length() < 5) return;
        final Dialog d = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        FrameLayout fl = new FrameLayout(this);
        fl.setBackgroundColor(Color.BLACK);
        final VideoView vv = new VideoView(this);
        fl.addView(vv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        vv.setMediaController(new MediaController(this));
        vv.setOnPreparedListener(new android.media.MediaPlayer.OnPreparedListener() {
            @Override public void onPrepared(android.media.MediaPlayer mp) { mp.setLooping(true); vv.start(); }
        });
        vv.setVideoURI(android.net.Uri.parse(u));
        TextView x = tv(Color.WHITE, 26, false);
        x.setText("✕");
        x.setPadding(dp(18), statusH() + dp(6), dp(18), dp(18));
        x.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { d.dismiss(); }
        });
        fl.addView(x, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END));
        d.setContentView(fl);
        d.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface di) { vv.stopPlayback(); }
        });
        d.show();
    }


    // يرفع المحتوى فوق الكيبورد (targetSdk 36 يتجاهل adjustResize)
    protected void keyboardLift(Dialog d, final View v) {
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        if (android.os.Build.VERSION.SDK_INT < 30) return;
        v.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View view, WindowInsets ins) {
                int ime = ins.getInsets(WindowInsets.Type.ime()).bottom;
                view.setPadding(0, 0, 0, ime);
                return ins;
            }
        });
        v.requestApplyInsets();
    }

    // شريط أزرار الهاتف كحلي مثل التطبيق بدل الرمادي
    protected void navBarNavy(android.view.Window w) {
        try {
            if (w == null) return;
            w.setNavigationBarColor(NAVY);
            if (android.os.Build.VERSION.SDK_INT >= 29) w.setNavigationBarContrastEnforced(false);
        } catch (Exception ignoreNb) {}
    }

    // خط ذهبي رفيع فوق/تحت شريط التبويبات
    protected View goldLine() {
        View v = new View(this);
        v.setBackgroundColor(GOLD);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        return v;
    }

    protected Dialog sheetDialog(boolean full) {
        Dialog d = new Dialog(this, android.R.style.Theme_Material_NoActionBar);
        if (full) navBarNavy(d.getWindow());
        d.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, full ? ViewGroup.LayoutParams.MATCH_PARENT : ViewGroup.LayoutParams.WRAP_CONTENT);
        d.getWindow().setGravity(full ? Gravity.TOP : Gravity.BOTTOM);
        d.getWindow().setBackgroundDrawable(new ColorDrawable(full ? NAVY : 0xCC000000));
        d.getWindow().getDecorView().setLayoutDirection(lDir());
        return d;
    }

    protected TextView pill(String text, int fg, int bgc, int stroke) {
        TextView b = tv(fg, 15, true);
        b.setText(text);
        b.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setColor(bgc);
        g.setCornerRadius(dp(14));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        b.setBackground(g);
        b.setPadding(dp(12), dp(12), dp(12), dp(12));
        return b;
    }

}
