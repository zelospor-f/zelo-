package com.zelosport.app;

import android.view.Window;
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

abstract class Settings extends ShareCard {
    // ===== من settings.js: شاشة الإعدادات =====
    protected static final String SUPPORT_EMAIL = "support@zelosport.net";
    protected static final String SITE = "https://zelosport.net/";
    protected static final String APP_VERSION = "1.0";
    protected Dialog helpDlg;
    protected Dialog stDlg;
    protected FrameLayout stRoot;
    protected final android.os.Handler stH = new android.os.Handler();
    protected Runnable stDebounce, stCountdown;
    protected TextView stNote, stIco;

    protected String stJs(String k) { try { return pjson.length() > 0 ? new JSONObject(pjson).optString(k, "") : ""; } catch (Exception e) { return ""; } }
    protected String stNick() {
        String n = isAr() ? stJs("nickname_ar") : stJs("nickname_en");
        if (n.length() == 0 || "null".equals(n)) n = stJs("nickname_ar").length() > 0 && !"null".equals(stJs("nickname_ar")) ? stJs("nickname_ar") : stJs("nickname_en");
        if ("null".equals(n)) n = "";
        return n.length() > 0 ? n : (stEmail().split("@")[0]);
    }
    protected String stUser() { String u = stJs("username"); return u.length() > 0 && !"null".equals(u) ? u : (uname == null ? "" : uname); }
    protected String stEmail() { return getSharedPreferences("zn_auth", MODE_PRIVATE).getString("email", ""); }
    protected String maskEmail(String e) {
        String[] p = String.valueOf(e).split("@");
        if (p.length != 2) return e;
        StringBuilder st = new StringBuilder();
        for (int i = 0; i < Math.max(3, p[0].length() - 2); i++) st.append('*');
        return p[0].substring(0, Math.min(2, p[0].length())) + st + "@" + p[1];
    }

    // ---------- هيكل الشاشة ----------
    protected void openSettings() {
        if (stDlg != null) { try { stDlg.dismiss(); } catch (Exception ignore) {} }
        stDlg = sheetDialog(true);
        stDlg.getWindow().setBackgroundDrawable(new ColorDrawable(NAVY));
        stDlg.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        lbDirection(stDlg);
        stRoot = new FrameLayout(this);
        stDlg.setContentView(stRoot);
        stDlg.setOnDismissListener(new DialogInterface.OnDismissListener() { @Override public void onDismiss(DialogInterface d) { stClear(); stDlg = null; } });
        stDlg.show();
        stMain();
    }
    protected void stClear() { if (stDebounce != null) stH.removeCallbacks(stDebounce); if (stCountdown != null) stH.removeCallbacks(stCountdown); }
    protected void stShow(View v) { stClear(); stRoot.removeAllViews(); stRoot.addView(v, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)); }

    // صفحة: رأس + محتوى قابل للتمرير + تذييل اختياري
    protected LinearLayout stPage(String title, String sub, final Runnable back, boolean line, LinearLayout body, View foot) {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(0, statusH() + dp(6), 0, 0);
        LinearLayout h = new LinearLayout(this);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setPadding(dp(16), dp(14), dp(16), dp(14));
        if (line) h.setBackground(rbg(0xB3111A4A, 0x00000000, 0));
        h.addView(backBtn(new Runnable() { @Override public void run() { back.run(); } }));
        if (title != null) {
            LinearLayout t = new LinearLayout(this);
            t.setOrientation(LinearLayout.VERTICAL);
            t.setPadding(dp(14), 0, 0, 0);
            t.addView(txt(title, GOLD, 17, true));
            if (sub != null && sub.length() > 0) t.addView(txt(sub, MUTED, 13, false));
            h.addView(t);
        }
        p.addView(h);
        ScrollView sc = new ScrollView(this);
        body.setPadding(dp(16), dp(14), dp(16), navH() + dp(40));
        sc.addView(body);
        p.addView(sc, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        if (foot != null) p.addView(foot);
        return p;
    }
    protected LinearLayout stBody() { LinearLayout b = new LinearLayout(this); b.setOrientation(LinearLayout.VERTICAL); return b; }
    protected boolean stInAccount = false;
    protected Runnable stBackMain = new Runnable() { @Override public void run() { if (stInAccount) stAccount(); else stMain(); } };
    protected LinearLayout stFoot(View... btns) {
        LinearLayout f = new LinearLayout(this);
        f.setGravity(Gravity.END);
        f.setBackground(rbg(0xB3111A4A, 0x00000000, 0));
        f.setPadding(dp(16), dp(12), dp(16), navH() + dp(14));
        for (int i = 0; i < btns.length; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(btns.length > 1 ? 0 : ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, btns.length > 1 ? 1f : 0f);
            if (i > 0) lp.setMargins(dp(10), 0, 0, 0);
            f.addView(btns[i], lp);
        }
        return f;
    }
    protected TextView stPill(String s, boolean enabled) {
        TextView b = txt(s, Color.WHITE, 15, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(28), dp(14), dp(28), dp(14));
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] { 0xFF14206B, 0xFF2C4BB5, GOLD });
        g.setCornerRadius(dp(16));
        b.setBackground(g);
        stEnable(b, enabled);
        return b;
    }
    protected TextView stOutline(String s) {
        TextView b = txt(s, GOLD, 15, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(28), dp(14), dp(28), dp(14));
        b.setBackground(rbg(0x00000000, 0x73F5C35A, 16));
        return b;
    }
    protected void stEnable(TextView b, boolean on) { b.setEnabled(on); b.setAlpha(on ? 1f : 0.4f); }
    protected EditText stEdit(String text, String hint, int maxLen, boolean ltr) {
        EditText e = new EditText(this);
        e.setText(text); e.setHint(hint); e.setHintTextColor(0xB39AA6D6);
        e.setTextColor(Color.WHITE); e.setTextSize(16); e.setSingleLine(true);
        e.setFilters(new android.text.InputFilter[] { new android.text.InputFilter.LengthFilter(maxLen) });
        if (ltr) { e.setTextDirection(View.TEXT_DIRECTION_LTR); e.setGravity(Gravity.START); }
        e.setBackground(null);
        return e;
    }
    protected LinearLayout stBox(String label, View input, boolean off, View trailing) {
        FrameLayout fl = new FrameLayout(this);
        fl.setClipChildren(false);
        LinearLayout bx = new LinearLayout(this);
        bx.setGravity(Gravity.CENTER_VERTICAL);
        bx.setPadding(dp(14), dp(6), dp(14), dp(6));
        bx.setBackground(rbg(0xFF111A4A, 0x40F5C35A, 14));
        bx.setAlpha(off ? 0.6f : 1f);
        bx.addView(input, lpw(1f));
        if (trailing != null) bx.addView(trailing);
        fl.addView(bx, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout w = new LinearLayout(this);
        w.setOrientation(LinearLayout.VERTICAL);
        w.setClipChildren(false);
        if (label != null) {
            TextView l = txt(label, GOLD, 12, true);
            l.setPadding(dp(4), 0, dp(4), dp(4));
            w.addView(l);
        }
        w.addView(fl);
        w.setPadding(0, dp(10), 0, dp(6));
        return w;
    }
    protected TextView stNoteNew() { TextView n = txt("", MUTED, 12, true); n.setPadding(dp(2), dp(4), dp(2), 0); stNote = n; return n; }
    protected void stSetNote(String cls, String text) {
        if (stNote == null) return;
        stNote.setText(text);
        stNote.setTextColor("ok".equals(cls) ? 0xFF14F195 : "bad".equals(cls) ? 0xFFFF6B6B : MUTED);
    }
    protected void stSetIco(String cls, String g) { if (stIco == null) return; stIco.setText(g); stIco.setTextColor("ok".equals(cls) ? 0xFF14F195 : "bad".equals(cls) ? 0xFFFF6B6B : MUTED); }
    protected TextView stIcoNew() { TextView t = txt("", MUTED, 19, true); t.setGravity(Gravity.CENTER); t.setMinWidth(dp(24)); stIco = t; return t; }
    protected void stOnText(EditText e, final Runnable r) {
        e.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { r.run(); }
            @Override public void afterTextChanged(android.text.Editable s) {}
        });
    }
    protected void stDebounce(Runnable r, long ms) { if (stDebounce != null) stH.removeCallbacks(stDebounce); stDebounce = r; stH.postDelayed(r, ms); }
    protected void stBg(final Runnable work) { pool.execute(work); }

    // ---------- الشاشة الرئيسية ----------
    protected int stIconType(String e) {
        if (e == null) return -1;
        e = e.replace("\uFE0F", "");
        if (e.equals("👤")) return 18; if (e.equals("⭐")) return 26; if (e.equals("🌍") || e.equals("🌐")) return 15;
        if (e.equals("🚫")) return 6; if (e.equals("🔒")) return 12; if (e.equals("❓")) return 35; if (e.equals("🚩")) return 14;
        if (e.equals("✉")) return 19; if (e.equals("📱")) return 40; if (e.equals("⬇")) return 60;
        return -1;
    }
    protected String appBuildSuffix() {
        return "";
    }
    protected View stRow(String icon, String label, String val, View.OnClickListener ck) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(14), dp(13), dp(14), dp(13));
        int lt = stIconType(icon);
        TextView ic = txt(lt >= 0 ? "" : icon, GOLD, 18, false);
        ic.setGravity(Gravity.CENTER);
        if (lt >= 0) iconOnly(ic, lt, GOLD, 20, 38);
        ic.setBackground(rbg(0x1AF5C35A, 0x40F5C35A, 12));
        r.addView(ic, new LinearLayout.LayoutParams(dp(38), dp(38)));
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dp(12), 0, dp(12), 0);
        t.addView(txt(label, Color.WHITE, 14, true));
        TextView s = txt(val, MUTED, 12, false); s.setSingleLine(true); s.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.addView(s);
        r.addView(t, lpw(1f));
        r.addView(txt(isRtlLang() ? "‹" : "›", 0xFF6F7BB8, 20, true));
        r.setOnClickListener(ck);
        return r;
    }
    protected LinearLayout stCard() { LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL); c.setBackground(rbg(0x0DFFFFFF, 0x17FFFFFF, 20)); return c; }

    // ---------- قسم «تابعنا»: أيقونات خطية للمنصات ----------
    class SocialIcon extends View {
        final int kind; final Paint pt = new Paint(Paint.ANTI_ALIAS_FLAG);
        SocialIcon(Context c, int kind) { super(c); this.kind = kind; }
        @Override protected void onDraw(Canvas cv) {
            float u = Math.min(getWidth(), getHeight()) / 24f;
            pt.setColor(GOLD); pt.setStyle(Paint.Style.STROKE); pt.setStrokeWidth(1.7f * u);
            pt.setStrokeCap(Paint.Cap.ROUND); pt.setStrokeJoin(Paint.Join.ROUND);
            cv.save(); cv.scale(u, u);
            Path q = new Path();
            if (kind == 0) { // يوتيوب
                cv.drawRoundRect(new RectF(3, 6, 21, 18), 3.5f, 3.5f, pt);
                q.moveTo(10, 9.6f); q.lineTo(10, 14.4f); q.lineTo(14.4f, 12); q.close(); cv.drawPath(q, pt);
            } else if (kind == 1) { // تيك توك
                q.moveTo(14, 3); q.lineTo(14, 15); q.arcTo(new RectF(6, 11, 14, 19), 0, 270); cv.drawPath(q, pt);
                Path q2 = new Path(); q2.moveTo(14, 3); q2.rCubicTo(0, 3, 2, 5, 5, 5); cv.drawPath(q2, pt);
            } else if (kind == 2) { // إنستغرام
                cv.drawRoundRect(new RectF(3, 3, 21, 21), 5, 5, pt);
                cv.drawCircle(12, 12, 4, pt);
                pt.setStyle(Paint.Style.FILL); cv.drawCircle(17.2f, 6.8f, 0.9f, pt);
            } else if (kind == 3) { // فيسبوك
                q.moveTo(14, 8); q.lineTo(17, 8); q.lineTo(17, 4); q.lineTo(14, 4);
                q.cubicTo(11.79f, 4, 10, 5.79f, 10, 8); q.lineTo(10, 11); q.lineTo(7, 11); q.lineTo(7, 15); q.lineTo(10, 15);
                q.lineTo(10, 21); q.lineTo(14, 21); q.lineTo(14, 15); q.lineTo(17, 15); q.lineTo(18, 11); q.lineTo(14, 11); q.close();
                cv.drawPath(q, pt);
            } else if (kind == 4) { // إكس
                cv.drawLine(4, 4, 20, 20, pt); cv.drawLine(20, 4, 4, 20, pt);
            } else { // تيليجرام
                q.moveTo(21, 4); q.lineTo(3, 11); q.lineTo(9, 13); q.lineTo(11, 19); q.lineTo(14, 15); q.lineTo(19, 18); q.close();
                cv.drawPath(q, pt); cv.drawLine(9, 13, 17, 7, pt);
            }
            cv.restore();
        }
    }
    protected View socialCell(int kind, String name, final String url) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(0, dp(6), 0, dp(6));
        FrameLayout box = new FrameLayout(this);
        box.setBackground(rbg(0x1AF5C35A, 0x40F5C35A, 16));
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(dp(26), dp(26));
        ilp.gravity = Gravity.CENTER;
        box.addView(new SocialIcon(this, kind), ilp);
        c.addView(box, new LinearLayout.LayoutParams(dp(52), dp(52)));
        TextView t = txt(name, Color.WHITE, 12, false);
        t.setGravity(Gravity.CENTER); t.setSingleLine(true);
        c.addView(t, lpm(0, 6, 0, 0));
        c.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openExternal(url); } });
        return c;
    }
    protected View socialRow(View a, View b2, View c) {
        LinearLayout r = new LinearLayout(this);
        r.setPadding(dp(6), dp(8), dp(6), dp(8));
        r.addView(a, lpw(1f)); r.addView(b2, lpw(1f)); r.addView(c, lpw(1f));
        return r;
    }

    // ---------- الإعدادات الجديدة (تضم محتوى القائمة الجانبية) ----------
    protected void stMain() {
        stInAccount = false;
        LinearLayout b = stBody();
        if (LINK_YT_GUIDE.length() > 0) {
            LinearLayout gc = stCard();
            gc.setBackground(rbg(0x1AF5C35A, 0xB3F5C35A, 20));
            gc.addView(stRow("▶", L("كيف تستخدم التطبيق؟", "How do I use the app?"), L("شاهد فيديو شرح الأقسام والأزرار", "Watch a video guide to sections and buttons"), new View.OnClickListener() { @Override public void onClick(View v) { openExternal(LINK_YT_GUIDE); } }));
            b.addView(gc, lpm(0, 14, 0, 0));
        }
        b.addView(txt(L("الحساب", "Account"), MUTED, 12, true), lpm(4, 18, 4, 8));
        LinearLayout c1 = stCard();
        c1.addView(stRow("👤", L("الحساب", "Account"), L("الاسم، كلمة المرور، حذف الحساب", "Name, password, delete account"), new View.OnClickListener() { @Override public void onClick(View v) { stAccount(); } }));
        c1.addView(stRow("⭐", L("الاشتراك", "Subscription"), L("باقاتك وإزالة الإعلانات", "Your plans and ad-free"), new View.OnClickListener() { @Override public void onClick(View v) { openSubscriptions(); } }));
        b.addView(c1);

        b.addView(txt(L("التطبيق", "App"), MUTED, 12, true), lpm(4, 18, 4, 8));
        LinearLayout c2 = stCard();
        c2.addView(stRow("🌍", L("اللغة", "Language"), langMeta(getCurrentLang())[2], new View.OnClickListener() { @Override public void onClick(View v) {
            openLangPicker(new LangPick() { @Override public void on(String code) { zeloSetLang(code); } });
        } }));
        c2.addView(stRow("🔒", L("الخصوصية", "Privacy"), L("التحكم في تنزيل فيديوهاتك", "Control downloads of your videos"), new View.OnClickListener() { @Override public void onClick(View v) { stPrivacy(); } }));
        c2.addView(stRow("▶", L("الفيديو", "Video"), L("توفير البيانات والتشغيل صامتًا", "Data saver and start muted"), new View.OnClickListener() { @Override public void onClick(View v) { stVideoPrefs(); } }));
        c2.addView(stRow("🚫", L("المحظورون", "Blocked users"), L("إدارة من حظرتهم", "Manage people you blocked"), new View.OnClickListener() { @Override public void onClick(View v) { stBlocked(); } }));
        c2.addView(stRow("📱", L("الأجهزة المسجّلة", "Signed-in devices"), L("الأجهزة التي دخلت منها إلى حسابك", "Devices signed in to your account"), new View.OnClickListener() { @Override public void onClick(View v) { openDevicesScreen(); } }));
        b.addView(c2);

        b.addView(txt(L("المساعدة", "Help"), MUTED, 12, true), lpm(4, 18, 4, 8));
        LinearLayout c3 = stCard();
        c3.addView(stRow("❓", L("مركز المساعدة", "Help center"), "", new View.OnClickListener() { @Override public void onClick(View v) { openHelpCenter(); } }));
        c3.addView(stRow("🌐", L("الموقع الرسمي", "Official website"), "", new View.OnClickListener() { @Override public void onClick(View v) { openExternal(SITE); } }));
        if (isAdmin()) c3.addView(stRow("🚩", L("البلاغات (للإدارة)", "Reports (admin)"), L("تظهر لمشرفي التطبيق فقط", "Visible to app admins only"), new View.OnClickListener() { @Override public void onClick(View v) { openReportsPanel(); } }));
        b.addView(c3);

        b.addView(txt(L("تابعنا", "Follow us"), MUTED, 12, true), lpm(4, 18, 4, 8));
        LinearLayout c4 = stCard();
        c4.addView(socialRow(socialCell(0, L("يوتيوب", "YouTube"), LINK_YT), socialCell(1, L("تيك توك", "TikTok"), LINK_TT), socialCell(2, L("إنستغرام", "Instagram"), LINK_IG)));
        c4.addView(socialRow(socialCell(3, L("فيسبوك", "Facebook"), LINK_FB), socialCell(4, L("إكس", "X"), LINK_X), socialCell(5, L("تيليجرام", "Telegram"), LINK_TG)));
        b.addView(c4);

        TextView out = txt("⎋  " + L("تسجيل الخروج", "Log out"), GOLD, 15, true);
        out.setGravity(Gravity.CENTER);
        out.setBackground(rbg(0x14F5C35A, 0x80F5C35A, 16));
        out.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            new AlertDialog.Builder(Settings.this).setMessage(L("هل تريد تسجيل الخروج؟", "Log out?"))
                .setPositiveButton(L("خروج", "Log out"), new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int w) { doLogout(); } })
                .setNegativeButton(L("إلغاء", "Cancel"), null).show();
        } });
        b.addView(out, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50)));
        ((LinearLayout.LayoutParams) out.getLayoutParams()).setMargins(0, dp(22), 0, 0);
        TextView inv = txt("🔗  " + L("ادعُ أصدقاءك", "Invite friends"), NAVY, 16, true);
        inv.setGravity(Gravity.CENTER);
        GradientDrawable ig = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] { GOLD, 0xFFFDE9A8 });
        ig.setCornerRadius(dp(18));
        inv.setBackground(ig);
        inv.setPadding(dp(16), dp(15), dp(16), dp(15));
        inv.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { drInvite(); } });
        LinearLayout.LayoutParams invLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        invLp.setMargins(0, dp(16), 0, 0);
        b.addView(inv, invLp);

        TextView ver = txt("ZELO Sport v" + APP_VERSION + appBuildSuffix(), 0xFF5B6697, 12, false);
        ver.setGravity(Gravity.CENTER);
        b.addView(ver, lpm(0, 16, 0, 0));
        stShow(stPage(L("الإعدادات", "Settings"), null, new Runnable() { @Override public void run() { if (stDlg != null) stDlg.dismiss(); } }, true, b, null));
    }

    // شاشة «الحساب»: الاسم، اسم المستخدم، البريد، كلمة المرور، وحذف الحساب
    protected void stAccount() {
        stInAccount = true;
        LinearLayout b = stBody();
        b.addView(txt(L("المعلومات", "Info"), MUTED, 12, true), lpm(4, 4, 4, 8));
        LinearLayout c1 = stCard();
        c1.addView(stRow("👤", L("تغيير الاسم المستعار", "Change nickname"), stNick(), new View.OnClickListener() { @Override public void onClick(View v) { stNickScreen(); } }));
        c1.addView(stRow("@", L("اسم المستخدم", "Username"), stUser().length() > 0 ? "@" + stUser() : "—", new View.OnClickListener() { @Override public void onClick(View v) { stUserScreen(); } }));
        c1.addView(stRow("✉️", L("البريد الإلكتروني", "Email"), stEmail().length() > 0 ? stEmail() : "—", new View.OnClickListener() { @Override public void onClick(View v) { stStartEmail(); } }));
        b.addView(c1);
        b.addView(txt(L("الأمان", "Security"), MUTED, 12, true), lpm(4, 18, 4, 8));
        LinearLayout c2 = stCard();
        c2.addView(stRow("🔒", L("تغيير كلمة المرور", "Change password"), "••••••••", new View.OnClickListener() { @Override public void onClick(View v) { stPassScreen(false); } }));
        b.addView(c2);
        b.addView(txt(L("منطقة الخطر", "Danger zone"), MUTED, 12, true), lpm(4, 18, 4, 8));
        LinearLayout del = new LinearLayout(this);
        del.setGravity(Gravity.CENTER_VERTICAL);
        del.setPadding(dp(14), dp(12), dp(14), dp(12));
        del.setBackground(rbg(0x0FFF4D5E, 0x4DFF6B6B, 18));
        TextView dic = txt("", 0xFFFF7B86, 18, false); dic.setGravity(Gravity.CENTER); iconOnly(dic, 32, 0xFFFF7B86, 20, 38);
        del.addView(dic, new LinearLayout.LayoutParams(dp(38), dp(38)));
        LinearLayout dt = new LinearLayout(this);
        dt.setOrientation(LinearLayout.VERTICAL);
        dt.setPadding(dp(12), 0, dp(12), 0);
        dt.addView(txt(L("حذف الحساب", "Delete account"), 0xFFFF9B9B, 14, true));
        dt.addView(txt(L("يحذف بياناتك نهائيًا · لا يمكن التراجع", "Deletes your data permanently · Cannot be undone"), MUTED, 12, false));
        del.addView(dt, lpw(1f));
        del.addView(txt(isRtlLang() ? "‹" : "›", 0xFFFF9B9B, 20, true));
        del.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { stDeleteScreen(); } });
        b.addView(del, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        b.addView(txt(L("حذف الحساب لا يلغي اشتراكك في Google Play، فألغِه بنفسك من متجر Play.", "Deleting your account does not cancel your Google Play subscription. Cancel it yourself in Play Store."), MUTED, 12, false), lpm(4, 8, 4, 0));
        stShow(stPage(L("الحساب", "Account"), null, new Runnable() { @Override public void run() { stInAccount = false; stMain(); } }, true, b, null));
    }


    // ---------- إشعارات المباريات حسب الدوري ----------
    protected final java.util.Set<String> stLeagueOn = new java.util.HashSet<String>();
    protected void stLeagueNotifs() {
        final LinearLayout b = stBody();
        b.addView(txt(L("فعّل الدوريات التي تريد إشعارات مبارياتها: تذكير قبل البداية بساعة، كل هدف، والنتيجة النهائية. لن يصلك شيء من الدوريات غير المفعّلة.", "Turn on the leagues you want: a reminder 1 hour before kick-off, every goal and the final score. You get nothing from leagues that are off."), MUTED, 13, false), lpm(4, 4, 4, 12));
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        b.addView(list);
        stShow(stPage("🔔 " + L("إشعارات المباريات", "Match notifications"), null, stBackMain, true, b, null));
        stBg(new Runnable() { @Override public void run() {
            final java.util.TreeSet<String> comps = new java.util.TreeSet<String>();
            stLeagueOn.clear();
            try {
                JSONArray a = new JSONArray(get("matches?select=competition_name&limit=1000"));
                for (int i = 0; i < a.length(); i++) { JSONObject jo = a.getJSONObject(i); if (jo.isNull("competition_name")) continue; String c = jo.optString("competition_name"); if (c.length() > 0 && !c.equals("null")) comps.add(c); }
            } catch (Exception ignore) {}
            try {
                JSONArray a = new JSONArray(get("league_notif_prefs?select=competition&user_id=eq." + uid));
                for (int i = 0; i < a.length(); i++) { String c = a.getJSONObject(i).optString("competition"); stLeagueOn.add(c); comps.add(c); }
            } catch (Exception ignore) {}
            runOnUiThread(new Runnable() { @Override public void run() {
                list.removeAllViews();
                if (comps.isEmpty()) { list.addView(txt(L("لا توجد دوريات حالياً", "No leagues right now"), MUTED, 14, false)); return; }
                LinearLayout card = stCard();
                for (final String c : comps) card.addView(stLeagueRow(c));
                list.addView(card);
            } });
        } });
    }
    // تُفتح من ⚙ داخل شاشة الإشعارات
    @Override protected void ntOpenPrefs() {
        final Dialog d = sheetDialog(true);
        d.getWindow().setBackgroundDrawable(new ColorDrawable(NAVY));
        lbDirection(d);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), statusH() + dp(6), dp(14), 0);
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(backBtn(new Runnable() { @Override public void run() { d.dismiss(); } }));
        head.addView(txt("🔔 " + L("إعدادات الإشعارات", "Notification settings"), GOLD, 20, true), lpw(1f));
        root.addView(head, lpm(0, 0, 0, 14));
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(0, 0, 0, navH() + dp(30));
        b.addView(txt(L("إشعارات المباريات: فعّل الدوريات التي تريدها لتصلك تذكير قبل البداية بساعة، كل هدف، والنتيجة النهائية. لن يصلك شيء من الدوريات غير المفعّلة.", "Match notifications: turn on the leagues you want to get a reminder 1 hour before kick-off, every goal and the final score. You get nothing from leagues that are off."), MUTED, 13, false), lpm(4, 4, 4, 12));
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        b.addView(list);
        ScrollView sc = new ScrollView(this);
        sc.addView(b);
        root.addView(sc, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        d.setContentView(root);
        d.show();
        pool.execute(new Runnable() { @Override public void run() {
            final java.util.TreeSet<String> comps = new java.util.TreeSet<String>();
            stLeagueOn.clear();
            try {
                JSONArray a = new JSONArray(get("matches?select=competition_name&limit=1000"));
                for (int i = 0; i < a.length(); i++) { JSONObject jo = a.getJSONObject(i); if (jo.isNull("competition_name")) continue; String c = jo.optString("competition_name"); if (c.length() > 0 && !c.equals("null")) comps.add(c); }
            } catch (Exception ignore) {}
            try {
                JSONArray a = new JSONArray(get("league_notif_prefs?select=competition&user_id=eq." + uid));
                for (int i = 0; i < a.length(); i++) { String c = a.getJSONObject(i).optString("competition"); stLeagueOn.add(c); comps.add(c); }
            } catch (Exception ignore) {}
            runOnUiThread(new Runnable() { @Override public void run() {
                list.removeAllViews();
                if (comps.isEmpty()) { list.addView(txt(L("لا توجد دوريات حالياً", "No leagues right now"), MUTED, 14, false)); return; }
                LinearLayout card = stCard();
                for (final String c : comps) card.addView(stLeagueRow(c));
                list.addView(card);
            } });
        } });
    }

    protected View stLeagueRow(final String comp) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(16), dp(14), dp(16), dp(14));
        r.addView(txt(leagueNameAr(comp), Color.WHITE, 15, true), lpw(1f));
        final FrameLayout sw = new FrameLayout(this);
        final View th = new View(this);
        sw.addView(th);
        r.addView(sw, new LinearLayout.LayoutParams(dp(46), dp(26)));
        stLeagueDraw(sw, th, stLeagueOn.contains(comp));
        r.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            final boolean on = !stLeagueOn.contains(comp);
            if (on) stLeagueOn.add(comp); else stLeagueOn.remove(comp);
            stLeagueDraw(sw, th, on);
            pool.execute(new Runnable() { @Override public void run() {
                try {
                    String enc = java.net.URLEncoder.encode(comp, "UTF-8");
                    if (on) send("POST", "league_notif_prefs", new JSONObject().put("user_id", uid).put("competition", comp).toString());
                    else send("DELETE", "league_notif_prefs?user_id=eq." + uid + "&competition=eq." + enc, null);
                } catch (Exception e) {
                    runOnUiThread(new Runnable() { @Override public void run() { toast(L("تعذّر الحفظ، حاول لاحقاً", "Could not save, try again")); } });
                }
            } });
        } });
        return r;
    }
    protected void stLeagueDraw(FrameLayout sw, View th, boolean on) {
        sw.setBackground(rbg(on ? 0xFF2C4BB5 : 0xFF2A3470, 0, 13));
        th.setBackground(oval(on ? GOLD : MUTED, 0));
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(dp(20), dp(20), (on ? Gravity.END : Gravity.START) | Gravity.CENTER_VERTICAL);
        tlp.setMargins(dp(3), 0, dp(3), 0);
        th.setLayoutParams(tlp);
    }

    // ---------- المحظورون ----------
    // مفتاح تشغيل/إطفاء بهوية ذهبية/كحلية
    protected static class StToggle extends View {
        private boolean on = true;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        StToggle(Context c) { super(c); }
        void set(boolean v) { on = v; invalidate(); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), st = h * 0.06f;
            r.set(st, st, w - st, h - st);
            if (on) { p.setStyle(Paint.Style.FILL); p.setColor(0xFFF5C35A); c.drawRoundRect(r, h / 2, h / 2, p); }
            else {
                p.setStyle(Paint.Style.FILL); p.setColor(0xFF182056); c.drawRoundRect(r, h / 2, h / 2, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(st); p.setColor(0xFF7882BE); c.drawRoundRect(r, h / 2, h / 2, p);
            }
            p.setStyle(Paint.Style.FILL);
            p.setColor(on ? 0xFF0A1033 : 0xFF96A0D7);
            float kr = h * 0.36f;
            float cx = on ? w - h / 2f : h / 2f;
            c.drawCircle(cx, h / 2f, kr, p);
        }
    }

    // ===== إعدادات الفيديو (محلية على الهاتف) =====
    protected boolean vidPref(String k) { try { return getSharedPreferences("zn_video", MODE_PRIVATE).getBoolean(k, false); } catch (Throwable e) { return false; } }
    protected void vidPrefSet(String k, boolean v) { try { getSharedPreferences("zn_video", MODE_PRIVATE).edit().putBoolean(k, v).apply(); } catch (Throwable ignore) {} }
    protected boolean onMobileData() {
        try {
            if (android.os.Build.VERSION.SDK_INT < 23) return false;
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            android.net.Network n = cm.getActiveNetwork();
            if (n == null) return false;
            android.net.NetworkCapabilities nc = cm.getNetworkCapabilities(n);
            if (nc == null) return false;
            return nc.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) && !nc.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) && !nc.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET);
        } catch (Throwable e) { return false; }
    }
    // توفير البيانات: لا تحميل مسبق للفيديوهات التالية على بيانات الجوال
    protected boolean vidSaveData() { return vidPref("saver") && onMobileData(); }

    protected View stSwitchRow(int icType, String title, final String subOn, final String subOff, final String key) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(16), dp(14), dp(16));
        GradientDrawable cg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] { 0xFF1A266E, 0xFF0E1440 });
        cg.setCornerRadius(dp(20));
        cg.setStroke(dp(1) + 1, GOLD);
        row.setBackground(cg);
        FrameLayout ib = new FrameLayout(this);
        GradientDrawable ig = new GradientDrawable();
        ig.setColor(0xFF0A103C); ig.setCornerRadius(dp(14)); ig.setStroke(dp(1) + 1, GOLD);
        ib.setBackground(ig);
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(new Ic(icType, GOLD, false, dp(26)));
        ib.addView(iv, new FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER));
        row.addView(ib, new LinearLayout.LayoutParams(dp(52), dp(52)));
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dp(12), 0, dp(12), 0);
        t.addView(txt(title, Color.WHITE, 15, true));
        final TextView sub = txt("", MUTED, 12, false);
        t.addView(sub);
        row.addView(t, lpw(1f));
        final StToggle tg = new StToggle(this);
        row.addView(tg, new LinearLayout.LayoutParams(dp(58), dp(32)));
        final boolean[] on = { vidPref(key) };
        final Runnable paint = new Runnable() { @Override public void run() { tg.set(on[0]); sub.setText(on[0] ? subOn : subOff); } };
        paint.run();
        row.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { on[0] = !on[0]; vidPrefSet(key, on[0]); paint.run(); } });
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rl.setMargins(0, dp(6), 0, 0);
        row.setLayoutParams(rl);
        return row;
    }

    protected void stVideoPrefs() {
        stInAccount = false;
        LinearLayout b = stBody();
        b.addView(stSwitchRow(3, L("توفير البيانات", "Data saver"),
            L("مفعّل: لا يحمّل الفيديوهات التالية مسبقًا عند استخدام بيانات الجوال", "On: does not preload next videos on mobile data"),
            L("متوقف: يحمّل الفيديوهات التالية مسبقًا لتمرير أسرع", "Off: preloads next videos for faster swiping"), "saver"));
        b.addView(stSwitchRow(8, L("تشغيل الفيديو صامتًا", "Start videos muted"),
            L("مفعّل: يبدأ كل فيديو بلا صوت، ويمكنك تشغيله", "On: every video starts muted; you can unmute"),
            L("متوقف: يبدأ كل فيديو بصوت", "Off: every video starts with sound"), "muted"));
        stShow(stPage(L("الفيديو", "Video"), null, stBackMain, true, b, null));
    }

    protected void stPrivacy() {
        stInAccount = false;
        LinearLayout b = stBody();
        final boolean[] dlOn = { true };
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(16), dp(14), dp(16));
        GradientDrawable cg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] { 0xFF1A266E, 0xFF0E1440 });
        cg.setCornerRadius(dp(20));
        cg.setStroke(dp(1) + 1, GOLD);
        row.setBackground(cg);
        FrameLayout ib = new FrameLayout(this);
        GradientDrawable ig = new GradientDrawable();
        ig.setColor(0xFF0A103C); ig.setCornerRadius(dp(14)); ig.setStroke(dp(1) + 1, GOLD);
        ib.setBackground(ig);
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(new Ic(60, GOLD, false, dp(26)));
        ib.addView(iv, new FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER));
        row.addView(ib, new LinearLayout.LayoutParams(dp(52), dp(52)));
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(dp(12), 0, dp(12), 0);
        t.addView(txt(L("السماح بتنزيل فيديوهاتي", "Allow downloads of my videos"), Color.WHITE, 15, true));
        final TextView dlSub = txt("", MUTED, 12, false);
        t.addView(dlSub);
        row.addView(t, lpw(1f));
        final StToggle tg = new StToggle(this);
        row.addView(tg, new LinearLayout.LayoutParams(dp(58), dp(32)));
        final Runnable paint = new Runnable() { @Override public void run() {
            tg.set(dlOn[0]);
            dlSub.setText(dlOn[0] ? L("مفعّل: يستطيع الآخرون حفظها", "On: others can save them") : L("متوقف: لا يظهر زر الحفظ", "Off: no save button"));
        } };
        paint.run();
        new Thread(new Runnable() { @Override public void run() {
            try {
                org.json.JSONArray a = new org.json.JSONArray(get("video_download_prefs?select=allow&user_id=eq." + uid));
                if (a.length() > 0) dlOn[0] = a.getJSONObject(0).optBoolean("allow", true);
                runOnUiThread(paint);
            } catch (Throwable ignore) {}
        } }).start();
        row.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            final boolean nv = !dlOn[0];
            dlOn[0] = nv;
            paint.run();
            new Thread(new Runnable() { @Override public void run() {
                try { rpc("set_allow_download", "{\"p_allow\":" + nv + "}"); }
                catch (Throwable e) { runOnUiThread(new Runnable() { @Override public void run() { dlOn[0] = !nv; paint.run(); toast(L("تعذّر الحفظ", "Could not save")); } }); }
            } }).start();
        } });
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rl.setMargins(0, dp(6), 0, 0);
        b.addView(row, rl);
        stShow(stPage(L("الخصوصية", "Privacy"), null, stBackMain, true, b, null));
    }

    protected void stBlocked() {
        final LinearLayout b = stBody();
        b.addView(txt("", MUTED, 13, true));
        stShow(stPage("🚫 " + L("المحظورون", "Blocked users"), null, stBackMain, true, b, null));
        stBg(new Runnable() { @Override public void run() {
            final List<String[]> list = new ArrayList<String[]>();
            try {
                JSONArray a = new JSONArray(get("user_blocks?select=blocked_id&user_id=eq." + uid + "&order=created_at.desc"));
                List<String> ids = new ArrayList<String>();
                for (int i = 0; i < a.length(); i++) ids.add(a.getJSONObject(i).optString("blocked_id"));
                Map<String, JSONObject> m = new HashMap<String, JSONObject>();
                if (!ids.isEmpty()) {
                    try { JSONArray u = new JSONArray(get("public_profiles?select=user_id,nickname_ar,nickname_en,nickname,username,photo_url&user_id=in.(" + android.text.TextUtils.join(",", ids) + ")")); for (int i = 0; i < u.length(); i++) m.put(u.getJSONObject(i).optString("user_id"), u.getJSONObject(i)); } catch (Exception ignore) {}
                }
                for (String id : ids) {
                    JSONObject u = m.get(id);
                    String nm = "", un = "", ph = "";
                    if (u != null) {
                        String[] ks = { "nickname_ar", "nickname_en", "nickname", "username" };
                        for (String k : ks) if (nm.length() == 0 && !u.isNull(k)) nm = u.optString(k);
                        un = u.isNull("username") ? "" : u.optString("username"); ph = u.isNull("photo_url") ? "" : u.optString("photo_url");
                    }
                    list.add(new String[] { id, nm, un, ph });
                }
            } catch (Exception ignore) {}
            runOnUiThread(new Runnable() { @Override public void run() { stBlockedRender(b, list); } });
        } });
    }
    protected void stBlockedRender(final LinearLayout b, List<String[]> list) {
        b.removeAllViews();
        if (list.isEmpty()) { TextView e = txt(L("لا يوجد مستخدمون محظورون", "No blocked users"), MUTED, 13, true); e.setGravity(Gravity.CENTER); e.setPadding(0, dp(30), 0, dp(30)); b.addView(e); return; }
        for (final String[] u : list) {
            final LinearLayout r = new LinearLayout(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(14), dp(12), dp(14), dp(12));
            r.setBackground(rbg(0xFF111A4A, 0x1FF5C35A, 18));
            String label = u[1].length() > 0 ? u[1] : L("حساب غير متاح", "Unavailable account");
            r.addView(lbAvatar(u[3], initial(label), 44, 0x00000000, false, 1), new LinearLayout.LayoutParams(dp(44), dp(44)));
            LinearLayout t = new LinearLayout(this);
            t.setOrientation(LinearLayout.VERTICAL);
            t.setPadding(dp(12), 0, dp(12), 0);
            t.addView(txt(label, Color.WHITE, 14, true));
            if (u[2].length() > 0) t.addView(txt("@" + u[2], MUTED, 12, false));
            r.addView(t, lpw(1f));
            final TextView ub = stPill(L("إلغاء الحظر", "Unblock"), true);
            ub.setPadding(dp(14), dp(8), dp(14), dp(8)); ub.setTextSize(13);
            ub.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
                stEnable(ub, false);
                final String id = u[0];
                stBg(new Runnable() { @Override public void run() {
                    boolean ok = true;
                    try { send("DELETE", "user_blocks?user_id=eq." + uid + "&blocked_id=eq." + id, null); } catch (Exception e) { ok = false; }
                    final boolean fo = ok;
                    runOnUiThread(new Runnable() { @Override public void run() {
                        if (!fo) { stEnable(ub, true); return; }
                        b.removeView(r);
                        if (b.getChildCount() == 0) { TextView e = txt(L("لا يوجد مستخدمون محظورون", "No blocked users"), MUTED, 13, true); e.setGravity(Gravity.CENTER); e.setPadding(0, dp(30), 0, dp(30)); b.addView(e); }
                    } });
                } });
            } });
            r.addView(ub);
            b.addView(r, lpm(0, 0, 0, 10));
        }
    }

    // ---------- اسم المستخدم ----------
    protected static final String ST_RESERVED = "admin,administrator,support,official,moderator,zelosport,zelo_sport,zelo";
    protected void stUserScreen() {
        final String cur = stUser();
        LinearLayout b = stBody();
        EditText curE = stEdit(cur.length() > 0 ? "@" + cur : "", "", 21, true);
        curE.setEnabled(false);
        b.addView(stBox(L("الحالي", "Current"), curE, true, null));
        final EditText in = stEdit(cur, "", 20, true);
        in.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        b.addView(stBox(L("جديد", "New"), in, false, stIcoNew()));
        b.addView(stNoteNew());
        stSetNote("", L("حروف إنجليزية وأرقام و _ فقط، من 3 إلى 20 حرفًا. يُستخدم هذا الاسم لتسجيل الدخول أيضًا.", "English letters, numbers and _ only, 3–20 characters. This name is also used to sign in."));
        final TextView done = stPill(L("تمّ", "Done"), false);
        final LinearLayout sg = new LinearLayout(this);
        sg.setPadding(0, dp(10), 0, 0);
        b.addView(sg);
        final boolean[] lock = { false };
        stBg(new Runnable() { @Override public void run() {
            try {
                final int dl = new JSONObject(rpc("my_name_cooldowns", "{}")).optInt("username_days");
                if (dl > 0) runOnUiThread(new Runnable() { @Override public void run() {
                    lock[0] = true; in.setEnabled(false); stEnable(done, false);
                    stSetNote("bad", L("لقد غيّرت اسم المستخدم مؤخرًا. يمكنك تغييره مرة أخرى بعد %d يوم.", "You changed your username recently. You can change it again in %d days.").replace("%d", String.valueOf(dl)));
                } });
            } catch (Exception ignore) {}
        } });
        stOnText(in, new Runnable() { @Override public void run() {
            if (lock[0]) return;
            sg.removeAllViews();
            final String n = in.getText().toString().trim();
            stEnable(done, false);
            if (n.length() == 0) { stSetIco("", ""); return; }
            if (!n.matches("^[A-Za-z0-9_]{3,20}$")) { stSetIco("bad", "✖"); stSetNote("bad", L("حروف إنجليزية وأرقام و _ فقط، من 3 إلى 20", "English letters, numbers and _ only, 3–20 chars")); return; }
            if (n.equals(cur)) { stSetIco("ok", "✔"); stSetNote("ok", L("هذا اسمك الحالي", "This is your current username")); return; }
            if (ST_RESERVED.contains(n.toLowerCase()) && !n.equalsIgnoreCase(cur) && !isAdmin()) { stSetIco("bad", "✖"); stSetNote("bad", L("هذا الاسم محجوز", "This name is reserved")); return; }
            stSetIco("", "…"); stSetNote("", L("جارٍ الفحص...", "Checking..."));
            stDebounce(new Runnable() { @Override public void run() {
                stBg(new Runnable() { @Override public void run() {
                    Boolean taken = n.equalsIgnoreCase(cur) ? Boolean.FALSE : stTaken("is_username_available", "p_username", n);
                    final Boolean ft = taken;
                    runOnUiThread(new Runnable() { @Override public void run() {
                        if (!n.equals(in.getText().toString().trim())) return;
                        if (ft == null) { stSetIco("", "⚠"); stSetNote("bad", L("تعذر فحص الاسم، حاول مرة أخرى", "Could not check the name, try again")); }
                        else if (ft) { stSetIco("bad", "✖"); stSetNote("bad", L("الاسم مأخوذ، جرّب أحد هذه:", "Name is taken, try one of these:")); stLoadSuggest(n, sg, in); }
                        else { stSetIco("ok", "✔"); stSetNote("ok", L("الاسم متاح", "Name is available")); stEnable(done, true); }
                    } });
                } });
            } }, 400);
        } });
        done.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            final String n = in.getText().toString().trim();
            if (!n.matches("^[A-Za-z0-9_]{3,20}$")) return;
            stEnable(done, false);
            stBg(new Runnable() { @Override public void run() {
                String err = null; boolean dup = false;
                try {
                    if (!n.equalsIgnoreCase(cur)) { Boolean t = stTaken("is_username_available", "p_username", n); if (t == null || t) { err = t == null ? L("تعذر فحص الاسم", "Could not check the name") : L("الاسم مأخوذ", "Name is taken"); } }
                    if (err == null) send("PATCH", "users?user_id=eq." + uid, new JSONObject().put("username", n).toString());
                } catch (Exception e) { err = String.valueOf(e.getMessage()); if (err.contains("23505")) { err = L("الاسم مأخوذ", "Name is taken"); } String cm = stCooldownMsg(err); if (cm != null) err = cm; }
                final String fe = err;
                runOnUiThread(new Runnable() { @Override public void run() {
                    if (fe != null) { stEnable(done, true); stSetNote("bad", fe); return; }
                    uname = n; stPut("username", n);
                    toast(L("تم حفظ اسم المستخدم", "Username saved"));
                    stMain();
                } });
            } });
        } });
        stShow(stPage(L("اسم المستخدم", "Username"), cur.length() > 0 ? "@" + cur : "", stBackMain, true, b, stFoot(done)));
    }
    // رسالة الانتظار القادمة من السيرفر (username_cooldown:N / nickname_cooldown:N)
    protected String stCooldownMsg(String err) {
        if (err == null) return null;
        String[] keys = { "username_cooldown", "nickname_cooldown" };
        for (String k : keys) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile(k + ":(\\d+)").matcher(err);
            if (m.find()) {
                String d = m.group(1);
                return k.startsWith("user")
                    ? L("يمكنك تغيير اسم المستخدم بعد %d يوم", "You can change your username in %d days").replace("%d", String.valueOf(d))
                    : L("يمكنك تغيير الاسم المستعار بعد %d يوم", "You can change your nickname in %d days").replace("%d", String.valueOf(d));
            }
        }
        return null;
    }

    // اقتراحات أسماء مستخدم متاحة عندما يكون الاسم مأخوذًا
    protected void stLoadSuggest(final String base, final LinearLayout sg, final EditText in) {
        stBg(new Runnable() { @Override public void run() {
            try {
                final JSONArray a = new JSONArray(rpc("suggest_usernames", new JSONObject().put("p_base", base).toString()));
                runOnUiThread(new Runnable() { @Override public void run() {
                    if (!base.equals(in.getText().toString().trim())) return;
                    sg.removeAllViews();
                    for (int i = 0; i < a.length(); i++) {
                        final String nm = a.optString(i, "");
                        if (nm.length() == 0) continue;
                        TextView c = txt(nm, GOLD, 14, true);
                        c.setTextDirection(View.TEXT_DIRECTION_LTR);
                        c.setBackground(rbg(0x00000000, 0x99F5C35A, 18));
                        c.setPadding(dp(14), dp(8), dp(14), dp(8));
                        c.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { in.setText(nm); in.setSelection(nm.length()); } });
                        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                        lp.setMargins(dp(4), 0, dp(4), 0);
                        sg.addView(c, lp);
                    }
                } });
            } catch (Exception ignore) {}
        } });
    }

    protected void stPut(String k, Object v) { try { JSONObject o = pjson.length() > 0 ? new JSONObject(pjson) : new JSONObject(); o.put(k, v); pjson = o.toString(); } catch (Exception ignore) {} }
    // true = مأخوذ، false = متاح، null = تعذر الفحص
    protected Boolean stTaken(String fn, String arg, String val) {
        try { String r = rpc(fn, new JSONObject().put(arg, val).toString()).trim(); if ("false".equals(r)) return Boolean.TRUE; if ("true".equals(r)) return Boolean.FALSE; return null; } catch (Exception e) { return null; }
    }

    // ---------- الاسم المستعار ----------
    protected void stNickScreen() {
        final String cur = stNick();
        LinearLayout b = stBody();
        EditText curE = stEdit(cur, "", 30, false);
        curE.setEnabled(false);
        b.addView(stBox(L("الحالي", "Current"), curE, true, null));
        final EditText in = stEdit(cur, "", 30, false);
        b.addView(stBox(L("جديد", "New"), in, false, stIcoNew()));
        b.addView(stNoteNew());
        final TextView done = stPill(L("تمّ", "Done"), false);
        final boolean[] lock = { false };
        stBg(new Runnable() { @Override public void run() {
            try {
                final int dl = new JSONObject(rpc("my_name_cooldowns", "{}")).optInt("nickname_days");
                if (dl > 0) runOnUiThread(new Runnable() { @Override public void run() {
                    lock[0] = true; in.setEnabled(false); stEnable(done, false);
                    stSetNote("bad", L("يمكنك تغيير الاسم المستعار مرة كل 7 أيام. المتبقي: %d يوم.", "You can change your nickname once every 7 days. Remaining: %d days.").replace("%d", String.valueOf(dl)));
                } });
            } catch (Exception ignore) {}
        } });
        stOnText(in, new Runnable() { @Override public void run() {
            if (lock[0]) return;
            final String n = in.getText().toString().trim();
            stEnable(done, false);
            if (n.length() < 2) { stSetIco("", ""); stSetNote("", ""); return; }
            if (n.equalsIgnoreCase(cur)) { stSetIco("ok", "✔"); stSetNote("ok", L("هذا اسمك الحالي", "This is your current name")); return; }
            stSetIco("", "…"); stSetNote("", L("جارٍ الفحص...", "Checking..."));
            stDebounce(new Runnable() { @Override public void run() {
                stBg(new Runnable() { @Override public void run() {
                    final Boolean t = stTaken("is_nickname_available", "p_nick", n);
                    runOnUiThread(new Runnable() { @Override public void run() {
                        if (!n.equals(in.getText().toString().trim())) return;
                        if (t == null) { stSetIco("", "⚠"); stSetNote("bad", L("تعذر فحص الاسم، حاول مرة أخرى", "Could not check the name, try again")); }
                        else if (t) { stSetIco("bad", "✖"); stSetNote("bad", L("الاسم مأخوذ", "Name is taken")); }
                        else { stSetIco("ok", "✔"); stSetNote("ok", L("الاسم متاح", "Name is available")); stEnable(done, true); }
                    } });
                } });
            } }, 400);
        } });
        done.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            final String n = in.getText().toString().trim();
            if (n.length() < 2) return;
            stEnable(done, false);
            stBg(new Runnable() { @Override public void run() {
                String err = null;
                final boolean ar = n.matches(".*[؀-ۿ].*");
                try {
                    Boolean t = stTaken("is_nickname_available", "p_nick", n);
                    if (t == null || t) err = t == null ? L("تعذر فحص الاسم", "Could not check the name") : L("الاسم مأخوذ", "Name is taken");
                    else upsertUser(new JSONObject().put("user_id", uid).put("nickname_ar", ar ? n : JSONObject.NULL).put("nickname_en", ar ? JSONObject.NULL : n));
                } catch (Exception e) { err = String.valueOf(e.getMessage()); if (err.contains("23505")) err = L("الاسم مأخوذ", "Name is taken"); String cm = stCooldownMsg(err); if (cm != null) err = cm; }
                final String fe = err;
                runOnUiThread(new Runnable() { @Override public void run() {
                    if (fe != null) { stEnable(done, true); stSetNote("bad", fe); return; }
                    stPut("nickname_ar", ar ? n : ""); stPut("nickname_en", ar ? "" : n);
                    toast(L("تم حفظ الاسم المستعار", "Nickname saved"));
                    stMain();
                } });
            } });
        } });
        stShow(stPage(L("الاسم المستعار", "Nickname"), cur, stBackMain, true, b, stFoot(done)));
    }

    // ---------- رمز التحقق (يُستخدم للبريد الحالي ثم الجديد) ----------
    protected interface StOk { void ok(); }
    protected void stCodeScreen(final String email, final String type, final StOk onOk, final Runnable onBack) {
        LinearLayout b = stBody();
        TextView big = txt(L("لقد أرسلنا لك رمزاً", "We sent you a code"), Color.WHITE, 24, true);
        b.addView(big, lpm(0, 20, 0, 10));
        b.addView(txt(L("أدخل رمز التحقق المرسل إلى ", "Enter the verification code sent to ") + maskEmail(email), MUTED, 14, false), lpm(0, 0, 0, 16));
        final EditText code = stEdit("", L("إدخال رمز التحقق", "Enter verification code"), 8, true);
        code.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        code.setGravity(Gravity.CENTER);
        b.addView(stBox(null, code, false, null));
        b.addView(stNoteNew());
        final TextView rs = txt("", MUTED, 14, true);
        rs.setPadding(0, dp(14), 0, 0);
        b.addView(rs);
        final TextView ok = stPill(L("تأكيد", "Confirm"), false);
        stOnText(code, new Runnable() { @Override public void run() { stEnable(ok, code.getText().length() >= 6); if (code.getText().length() > 0) stSetNote("", ""); } });
        final int[] left = { 60 };
        stCountdown = new Runnable() { @Override public void run() {
            if (left[0] > 0) { rs.setTextColor(MUTED); rs.setText(L("ألم تستلم الرمز؟ أعد المحاولة بعد " + left[0] + L("ث", "s"), "Didn't get a code? Retry in " + left[0] + "s")); left[0]--; stH.postDelayed(this, 1000); }
            else { rs.setTextColor(GOLD); rs.setText(L("ألم تستلم الرمز؟", "Didn't receive the code?")); }
        } };
        stH.post(stCountdown);
        rs.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            if (left[0] > 0) return;
            stSetNote("", L("جارٍ الإرسال...", "Sending..."));
            stBg(new Runnable() { @Override public void run() {
                String err = null;
                try {
                    if (type.equals("email")) authCall("POST", "/auth/v1/otp", new JSONObject().put("email", email).put("create_user", false).toString(), null);
                    else authCall("POST", "/auth/v1/resend", new JSONObject().put("type", "email_change").put("email", email).toString(), token);
                } catch (Exception e) { err = String.valueOf(e.getMessage()); }
                final String fe = err;
                runOnUiThread(new Runnable() { @Override public void run() {
                    if (fe != null) { stSetNote("bad", fe); return; }
                    stSetNote("ok", L("تم إرسال رمز جديد", "New code sent"));
                    left[0] = 60; stH.removeCallbacks(stCountdown); stH.post(stCountdown);
                } });
            } });
        } });
        ok.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            final String tk = code.getText().toString().trim();
            if (tk.length() < 6) return;
            stEnable(ok, false);
            stSetNote("", L("جارٍ التحقق...", "Verifying..."));
            stBg(new Runnable() { @Override public void run() {
                boolean good = true;
                try {
                    JSONObject r = authCall("POST", "/auth/v1/verify", new JSONObject().put("email", email).put("token", tk).put("type", type).toString(), null);
                    // الرد يحمل جلسة جديدة: نحفظها حتى لا تنتهي الجلسة الحالية
                    if (r.optString("access_token").length() > 0 && r.optJSONObject("user") != null)
                        saveSession(r.optString("access_token"), r.optString("refresh_token"), r.optJSONObject("user").optString("id", uid), r.optJSONObject("user").optString("email", stEmail()));
                } catch (Exception e) { good = false; }
                final boolean fg = good;
                runOnUiThread(new Runnable() { @Override public void run() {
                    if (!fg) { stEnable(ok, true); stSetNote("bad", L("الرمز خطأ", "Incorrect code")); return; }
                    stClear(); onOk.ok();
                } });
            } });
        } });
        stShow(stPage(null, null, onBack, false, b, stFoot(ok)));
    }

    // ---------- تغيير البريد ----------
    protected void stStartEmail() {
        final String cur = stEmail();
        if (cur.length() == 0) { stEmailChange(); return; }
        toast(L("جارٍ إرسال الرمز...", "Sending code..."));
        stBg(new Runnable() { @Override public void run() {
            String err = null;
            try { authCall("POST", "/auth/v1/otp", new JSONObject().put("email", cur).put("create_user", false).toString(), null); } catch (Exception e) { err = String.valueOf(e.getMessage()); }
            final String fe = err;
            runOnUiThread(new Runnable() { @Override public void run() {
                if (fe != null) { toast(fe); return; }
                stCodeScreen(cur, "email", new StOk() { @Override public void ok() { stEmailChange(); } }, stBackMain);
            } });
        } });
    }
    protected void stEmailChange() {
        final String cur = stEmail();
        LinearLayout b = stBody();
        b.addView(txt(L("تغيير البريد الإلكتروني", "Change email"), Color.WHITE, 24, true), lpm(0, 20, 0, 10));
        if (cur.length() > 0) b.addView(txt(L("بريدك الإلكتروني الحالي هو ", "Your current email is ") + cur + ".", MUTED, 14, false), lpm(0, 0, 0, 16));
        final EditText in = stEdit("", L("عنوان البريد الإلكتروني", "Email address"), 80, true);
        in.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        b.addView(stBox(null, in, false, null));
        b.addView(stNoteNew());
        final TextView next = stPill(L("التالي", "Next"), false);
        TextView cancel = stOutline(L("إلغاء", "Cancel"));
        cancel.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { stMain(); } });
        stOnText(in, new Runnable() { @Override public void run() { stEnable(next, android.util.Patterns.EMAIL_ADDRESS.matcher(in.getText().toString().trim()).matches()); stSetNote("", ""); } });
        next.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            final String e = in.getText().toString().trim().toLowerCase();
            if (e.equalsIgnoreCase(cur)) { stSetNote("bad", L("هذا بريدك الحالي", "This is your current email")); return; }
            stEnable(next, false); stSetNote("", L("جارٍ الإرسال...", "Sending..."));
            stBg(new Runnable() { @Override public void run() {
                String err = null;
                try { authCall("PUT", "/auth/v1/user", new JSONObject().put("email", e).toString(), token); } catch (Exception ex) { err = String.valueOf(ex.getMessage()); }
                final String fe = err;
                runOnUiThread(new Runnable() { @Override public void run() {
                    if (fe != null) { stEnable(next, true); stSetNote("bad", fe); return; }
                    stCodeScreen(e, "email_change", new StOk() { @Override public void ok() { stFinishEmail(e); } }, new Runnable() { @Override public void run() { stEmailChange(); } });
                } });
            } });
        } });
        stShow(stPage(null, null, stBackMain, false, b, stFoot(cancel, next)));
    }
    protected void stFinishEmail(final String e) {
        stBg(new Runnable() { @Override public void run() {
            try { send("PATCH", "users?user_id=eq." + uid, new JSONObject().put("email", e).toString()); } catch (Exception ignore) {}
            getSharedPreferences("zn_auth", MODE_PRIVATE).edit().putString("email", e).apply();
            runOnUiThread(new Runnable() { @Override public void run() { toast(L("تم تغيير البريد", "Email changed")); stMain(); } });
        } });
    }

    // ---------- كلمة المرور ----------
    protected View stPassBox(String hint, EditText[] out, int idx) {
        final EditText e = stEdit("", hint, 64, true);
        e.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        out[idx] = e;
        final TextView eye = txt("👁", MUTED, 20, false);
        eye.setPadding(dp(6), 0, dp(6), 0);
        eye.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            boolean hidden = (e.getInputType() & android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD) != 0;
            e.setInputType(android.text.InputType.TYPE_CLASS_TEXT | (hidden ? android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD : android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD));
            e.setSelection(e.getText().length());
        } });
        return stBox(null, e, false, eye);
    }
    protected void stPassScreen(final boolean reset) {
        final EditText[] f = new EditText[3];
        LinearLayout b = stBody();
        if (!reset) b.addView(stPassBox(L("كلمة المرور الحالية", "Current password"), f, 0));
        b.addView(stPassBox(L("كلمة المرور الجديدة", "New password"), f, 1));
        b.addView(txt(L("8 أحرف على الأقل", "8 characters minimum"), MUTED, 12, true), lpm(2, 2, 2, 0));
        b.addView(stPassBox(L("تأكيد كلمة المرور", "Confirm password"), f, 2));
        b.addView(stNoteNew());
        final TextView btn = stPill(L("تحديث كلمة المرور", "Update password"), false);
        btn.setGravity(Gravity.CENTER);
        b.addView(btn, lpm(0, 22, 0, 0));
        Runnable check = new Runnable() { @Override public void run() {
            boolean ok = (reset || f[0].getText().length() > 0) && f[1].getText().length() >= 8 && f[1].getText().toString().equals(f[2].getText().toString());
            stEnable(btn, ok);
            if (f[2].getText().length() > 0 && !f[1].getText().toString().equals(f[2].getText().toString())) stSetNote("bad", L("كلمتا المرور غير متطابقتين", "Passwords do not match")); else stSetNote("", "");
        } };
        for (EditText e : f) if (e != null) stOnText(e, check);
        if (!reset) {
            TextView fg = txt(L("هل نسيت كلمة المرور؟", "Forgot your password?"), GOLD, 14, true);
            fg.setGravity(Gravity.CENTER); fg.setPadding(0, dp(16), 0, 0);
            fg.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { stRecover(); } });
            b.addView(fg);
        }
        btn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            stEnable(btn, false); stSetNote("", L("جارٍ التحديث...", "Updating..."));
            final String cur = reset ? "" : f[0].getText().toString(), np = f[1].getText().toString();
            stBg(new Runnable() { @Override public void run() {
                String err = null;
                try {
                    if (!reset) {
                        try { authCall("POST", "/auth/v1/token?grant_type=password", new JSONObject().put("email", stEmail()).put("password", cur).toString(), null); }
                        catch (Exception e) { throw new Exception(L("كلمة المرور الحالية غير صحيحة. إن لم تعيّن كلمة مرور من قبل فاستخدم «هل نسيت كلمة المرور؟»", "Current password is incorrect. If you have never set one, use “Forgot your password?”")); }
                    }
                    authCall("PUT", "/auth/v1/user", new JSONObject().put("password", np).toString(), token);
                } catch (Exception e) { err = String.valueOf(e.getMessage()); }
                final String fe = err;
                runOnUiThread(new Runnable() { @Override public void run() {
                    if (fe != null) { stEnable(btn, true); stSetNote("bad", fe); return; }
                    toast(L("تم تحديث كلمة المرور", "Password updated")); stMain();
                } });
            } });
        } });
        stShow(stPage(L("تغيير كلمة المرور", "Change password"), stUser().length() > 0 ? "@" + stUser() : "", stBackMain, true, b, null));
    }
    protected void stRecover() {
        LinearLayout b = stBody();
        b.addView(txt(L("اختر طريقة لاستعادة حسابك", "Choose a way to recover your account"), Color.WHITE, 24, true), lpm(0, 20, 0, 10));
        b.addView(txt(L("سنرسل لك رمزاً لتسجيل الدخول", "We'll send you a code to sign in"), MUTED, 14, false));
        b.addView(stNoteNew());
        final TextView mail = stOutline("✉️  " + L("رمز البريد الإلكتروني", "Email code"));
        mail.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            final String cur = stEmail();
            if (cur.length() == 0) { stSetNote("bad", L("لا يوجد بريد مرتبط بحسابك", "No email linked to your account")); return; }
            stEnable(mail, false); stSetNote("", L("جارٍ الإرسال...", "Sending..."));
            stBg(new Runnable() { @Override public void run() {
                String err = null;
                try { authCall("POST", "/auth/v1/otp", new JSONObject().put("email", cur).put("create_user", false).toString(), null); } catch (Exception e) { err = String.valueOf(e.getMessage()); }
                final String fe = err;
                runOnUiThread(new Runnable() { @Override public void run() {
                    if (fe != null) { stEnable(mail, true); stSetNote("bad", fe); return; }
                    stCodeScreen(cur, "email", new StOk() { @Override public void ok() { stPassScreen(true); } }, new Runnable() { @Override public void run() { stRecover(); } });
                } });
            } });
        } });
        stShow(stPage(null, null, new Runnable() { @Override public void run() { stPassScreen(false); } }, false, b, stFoot(mail)));
    }

    // ---------- حذف الحساب ----------
    protected void stDeleteScreen() {
        final String word = L("حذف", "DELETE");
        LinearLayout b = stBody();
        b.addView(txt(L("سيُحذف حسابك نهائياً مع توقعاتك ورصيد الكورة، ولا يمكن التراجع عن ذلك.", "Your account, predictions and Kora balance will be permanently deleted. This cannot be undone."), 0xFFFF9B9B, 13, true));
        b.addView(txt(L("حذف الحساب لا يلغي اشتراكك في Google Play. ألغِه بنفسك من Play Store ← الاشتراكات حتى لا يستمر الخصم. وتأكد من إنهاء أي سحب USDT معلّق قبل الحذف، فالرصيد والكورة لا يمكن استرجاعهما.", "Deleting your account does not cancel your Google Play subscription. Cancel it yourself in Play Store → Subscriptions to avoid further charges. Also finish any pending USDT withdrawal first: balances and Kora cannot be recovered."), 0xFFFFD98A, 13, true), lpm(0, 10, 0, 0));
        TextView cw = txt(L("للتأكيد اكتب هذه الكلمة في الخانة:", "To confirm, type this word in the box:") + "  " + word, GOLD, 15, true);
        cw.setPadding(0, dp(14), 0, dp(6));
        b.addView(cw);
        final EditText in = stEdit("", word, 12, false);
        b.addView(stBox(L("التأكيد", "Confirm"), in, false, null));
        final TextView btn = stPill(L("حذف نهائي", "Delete permanently"), false);
        btn.setBackground(rbg(0xFFE5484D, 0, 16));
        stOnText(in, new Runnable() { @Override public void run() { stEnable(btn, in.getText().toString().trim().equals(word)); } });
        btn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            stEnable(btn, false); btn.setText("…");
            stBg(new Runnable() { @Override public void run() {
                String err = null;
                try { JSONObject r = authCall("POST", "/functions/v1/delete-account", "{}", token); if (!r.optBoolean("success")) throw new Exception(r.optString("error", "failed")); }
                catch (Exception e) { err = String.valueOf(e.getMessage()); }
                final String fe = err;
                runOnUiThread(new Runnable() { @Override public void run() {
                    if (fe != null) {
                        stEnable(btn, true); btn.setText(L("حذف نهائي", "Delete permanently"));
                        toast(fe.contains("pending_withdrawal") ? L("عندك سحب معلّق، انتظر حتى ينتهي ثم احذف حسابك", "You have a pending withdrawal. Wait until it finishes, then delete your account") : L("تعذر حذف الحساب، حاول لاحقاً", "Could not delete the account, try later"));
                        return;
                    }
                    doLogout();
                } });
            } });
        } });
        stShow(stPage(L("حذف الحساب", "Delete account"), null, stBackMain, true, b, stFoot(btn)));
    }

    // دعوة الأصدقاء: نافذة المشاركة (share.js لم يُحوَّل بعد) ← نشارك رابط الدعوة نصياً
    protected void drInvite() {
        String link = referralLink();
        if (link.length() == 0) { toast(L("أكمل إنشاء حسابك أولاً", "Finish creating your account first")); return; }
        Intent it = new Intent(Intent.ACTION_SEND);
        it.setType("text/plain");
        it.putExtra(Intent.EXTRA_TEXT, L("انضم إليّ في ZELO Sport ⚽\n", "Join me on ZELO Sport ⚽\n") + link);
        startActivity(Intent.createChooser(it, "ZELO Sport"));
    }

    // ---------- مركز المساعدة ----------
    protected String[][] faqItems() {
        return new String[][] {
            { L("نسيت كلمة السر", "I forgot my password"), L("من شاشة تسجيل الدخول اختر «نسيت كلمة السر» وسيصلك رمز تحقق على بريدك. إن لم يصل خلال دقائق فافحص الرسائل غير المرغوب فيها.", "On the sign-in screen choose “Forgot password” and a verification code will be sent to your email. If it does not arrive within a few minutes, check your spam folder.") },
            { L("كيف أحذف حسابي؟", "How do I delete my account?"), L("من الإعدادات ← حذف الحساب. الحذف لا يلغي اشتراك Google Play، فألغِه من المتجر بنفسك. وأنهِ أي طلب سحب معلّق قبل الحذف.", "Go to Settings → Delete account. Deleting does not cancel your Google Play subscription, so cancel it in the store yourself. Finish any pending withdrawal before deleting.") },
            { L("كيف ألغي اشتراكي؟", "How do I cancel my subscription?"), L("افتح متجر Google Play ← الملف الشخصي ← المدفوعات والاشتراكات ← الاشتراكات ← ZELO Sport ← إلغاء.", "Open Google Play → Profile → Payments & subscriptions → Subscriptions → ZELO Sport → Cancel.") },
            { L("كيف يعمل سحب الكورة؟", "How do Kora withdrawals work?"), L("من «محفظتي». يشترط توثيق الحساب وعدداً من الدعوات الناجحة، والحد الأدنى 2000 كورة (200 كورة = 1 USDT)، وتُعلَّق الكورة الجديدة 7 أيام. الحد الأدنى والرسوم ومدة المعالجة تظهر لك قبل تأكيد الطلب، وقد يُطلب منك تحقق إضافي. تأكد من عنوان المحفظة (USDT على شبكة BEP20) لأن العمليات لا تُلغى بعد التنفيذ.", "From “My Wallet”. Withdrawals need a verified account and some successful invites, the minimum is 2,000 Kora (200 Kora = 1 USDT), and new Kora is held for 7 days. The minimum, fees and processing time are shown before you confirm, and extra verification may be required. Double-check the wallet address (USDT on BEP20) because transactions cannot be reversed once sent.") },
            { L("كيف أبلّغ عن منشور أو أحظر مستخدماً؟", "How do I report a post or block a user?"), L("من قائمة المنشور (النقاط الثلاث) اختر «بلاغ» أو «حظر».", "From the post menu (three dots) choose “Report” or “Block”.") }
        };
    }
    protected View helpLinkRow(String label, final String url) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(14), dp(13), dp(14), dp(13));
        r.setBackground(rbg(0x08FFFFFF, 0x17FFFFFF, 14));
        r.addView(txt(label, 0xFFE8ECFF, 15, true), lpw(1f));
        r.addView(txt(isRtlLang() ? "‹" : "›", 0xFF55608F, 18, true));
        r.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openExternal(url); } });
        return r;
    }
    protected void openHelpCenter() {
        if (helpDlg != null) { try { helpDlg.dismiss(); } catch (Exception ignore) {} }
        final Dialog d = sheetDialog(true);
        helpDlg = d;
        d.getWindow().setBackgroundDrawable(new ColorDrawable(0xFF0A1033));
        lbDirection(d);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, statusH() + dp(6), 0, 0);
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(14), dp(12), dp(14), dp(12));
        bar.addView(backBtn(new Runnable() { @Override public void run() { d.dismiss(); } }));
        TextView ti = txt(L("مركز المساعدة", "Help center"), Color.WHITE, 18, true);
        ti.setPadding(dp(10), 0, 0, 0);
        bar.addView(ti);
        root.addView(bar);
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(16), dp(10), dp(16), navH() + dp(28));
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable cg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] { 0x4D2C4BB5, 0x8014206B });
        cg.setCornerRadius(dp(18)); cg.setStroke(dp(1), 0x47F5C35A);
        card.setBackground(cg);
        card.addView(txt(L("تواصل مع الدعم", "Contact support"), GOLD, 17, true));
        card.addView(txt(L("اكتب لنا مشكلتك أو اقتراحك وسنرد عليك على بريدك.", "Tell us about your problem or idea and we will reply by email."), 0xFFC9D1F5, 14, false), lpm(0, 4, 0, 10));
        TextView em = txt(SUPPORT_EMAIL, Color.WHITE, 15, true);
        em.setTextDirection(View.TEXT_DIRECTION_LTR);
        card.addView(em, lpm(0, 0, 0, 12));
        LinearLayout acts = new LinearLayout(this);
        TextView mail = txt("✉️  " + L("راسلنا", "Email us"), NAVY, 15, true), copy = txt(L("نسخ البريد", "Copy email"), Color.WHITE, 15, true);
        for (TextView t : new TextView[] { mail, copy }) { t.setGravity(Gravity.CENTER); t.setPadding(dp(8), dp(12), dp(8), dp(12)); }
        GradientDrawable mg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] { GOLD, 0xFFFDE9A8 });
        mg.setCornerRadius(dp(14));
        mail.setBackground(mg);
        copy.setBackground(rbg(0x14FFFFFF, 0x24FFFFFF, 14));
        mail.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            String who = (uname != null && uname.length() > 0 ? "@" + uname + "  " : "") + (uid != null ? "ID: " + uid : "");
            String body = "\n\n---\n" + L("بيانات حسابي (لتسهيل المساعدة):", "My account info (to help us assist you):") + "\n" + who + "\nApp v" + APP_VERSION;
            Intent it = new Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("mailto:"));
            it.putExtra(Intent.EXTRA_EMAIL, new String[] { SUPPORT_EMAIL });
            it.putExtra(Intent.EXTRA_SUBJECT, L("دعم ZELO Sport", "ZELO Sport support"));
            it.putExtra(Intent.EXTRA_TEXT, body);
            try { startActivity(it); } catch (Exception e) { toast(SUPPORT_EMAIL); }
        } });
        copy.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            ((android.content.ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("email", SUPPORT_EMAIL));
            toast(L("تم نسخ البريد", "Email copied"));
        } });
        acts.addView(mail, lpw(1f));
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cl.setMargins(dp(10), 0, 0, 0);
        acts.addView(copy, cl);
        card.addView(acts);
        b.addView(card, lpm(0, 0, 0, 18));
        b.addView(txt(L("شروحات وفيديوهات", "Guides & videos"), 0xFF6F7BB3, 13, true), lpm(4, 6, 4, 8));
        if (LINK_YT_GUIDE.length() > 0) b.addView(helpLinkRow(L("شرح استخدام التطبيق", "How to use the app"), LINK_YT_GUIDE), lpm(0, 0, 0, 8));
        b.addView(helpLinkRow(L("قناتنا على يوتيوب", "Our YouTube channel"), LINK_YT), lpm(0, 0, 0, 18));
        b.addView(txt(L("أسئلة شائعة", "FAQ"), 0xFF6F7BB3, 13, true), lpm(4, 6, 4, 8));
        for (final String[] q : faqItems()) {
            final LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setBackground(rbg(0x08FFFFFF, 0x17FFFFFF, 14));
            LinearLayout hd = new LinearLayout(this);
            hd.setGravity(Gravity.CENTER_VERTICAL);
            hd.setPadding(dp(14), dp(14), dp(14), dp(14));
            hd.addView(txt(q[0], Color.WHITE, 15, true), lpw(1f));
            final TextView pl = txt("+", GOLD, 22, false);
            hd.addView(pl);
            final TextView ans = txt(q[1], 0xFFC9D1F5, 14, false);
            ans.setPadding(dp(14), 0, dp(14), dp(14));
            ans.setVisibility(View.GONE);
            hd.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { boolean open = ans.getVisibility() == View.VISIBLE; ans.setVisibility(open ? View.GONE : View.VISIBLE); pl.setText(open ? "+" : "−"); } });
            item.addView(hd); item.addView(ans);
            b.addView(item, lpm(0, 0, 0, 8));
        }
        b.addView(txt(L("معلومات قانونية", "Legal"), 0xFF6F7BB3, 13, true), lpm(4, 18, 4, 8));
        String[][] legal = { { "privacy", L("سياسة الخصوصية", "Privacy Policy") }, { "terms", L("شروط الاستخدام", "Terms of Use") }, { "refunds", L("الدفع والاسترداد", "Payments & Refunds") }, { "delete-account", L("حذف الحساب والبيانات", "Delete account & data") } };
        for (final String[] l : legal) {
            LinearLayout r = new LinearLayout(this);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(14), dp(13), dp(14), dp(13));
            r.setBackground(rbg(0x08FFFFFF, 0x17FFFFFF, 14));
            r.addView(txt(l[1], 0xFFE8ECFF, 15, true), lpw(1f));
            r.addView(txt(isRtlLang() ? "‹" : "›", 0xFF55608F, 18, true));
            r.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openExternal(SITE + l[0] + (isAr() ? ".html" : "-en.html")); } });
            b.addView(r, lpm(0, 0, 0, 8));
        }
        TextView ft = txt("ZELO Sport v" + APP_VERSION + appBuildSuffix(), 0xFF5B6697, 12, false);
        ft.setGravity(Gravity.CENTER);
        b.addView(ft, lpm(0, 18, 0, 0));
        ScrollView sc = new ScrollView(this);
        sc.addView(b);
        root.addView(sc, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        d.setContentView(root);
        d.setOnDismissListener(new DialogInterface.OnDismissListener() { @Override public void onDismiss(DialogInterface di) { helpDlg = null; } });
        d.show();
    }
}
