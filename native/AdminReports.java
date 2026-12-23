package PKG;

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


abstract class AdminReports extends Boost {
    // ===== من admin-reports.js: لوحة البلاغات للإدارة + حالة الحظر والطعن للمستخدم =====
    protected static final String ADMIN_ID = "eb880283-f32e-4fb5-a84a-e6007b633352";
    protected static final String[][] REASONS = {
        { "spam", "محتوى مزعج أو إعلاني" }, { "abuse", "إساءة أو تحرّش" }, { "hate", "خطاب كراهية" },
        { "violence", "عنف أو محتوى صادم" }, { "adult", "محتوى للبالغين" }, { "misinfo", "معلومات مضللة" }, { "other", "سبب آخر" }
    };
    protected JSONObject myBan = null;
    protected JSONObject myAppeal = null;
    protected boolean banShown = false;
    protected LinearLayout admBody;
    protected TextView[] admTabs;
    protected int admTab = 0;
    protected Dialog admDlg;

    protected boolean isAdmin() { return ADMIN_ID.equals(uid); }

    protected String reasonText(String r) {
        if (r == null) return "";
        if (r.startsWith("other:")) return "سبب آخر: " + r.substring(6).trim();
        for (String[] x : REASONS) if (x[0].equals(r)) return x[1];
        return r;
    }

    protected boolean isFuture(String iso) {
        try {
            if (iso == null || iso.length() < 19 || "null".equals(iso)) return true; // بلا تاريخ = دائم
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss");
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            return f.parse(iso.substring(0, 19)).getTime() > System.currentTimeMillis();
        } catch (Exception e) { return true; }
    }

    protected GradientDrawable box(int fill, int stroke, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radius));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    protected TextView admBtn(String text, int fg, int bg, int stroke) {
        TextView b = tv(fg, 14, true);
        b.setText(text);
        b.setGravity(Gravity.CENTER);
        b.setBackground(box(bg, stroke, 12));
        b.setPadding(dp(6), dp(11), dp(6), dp(11));
        return b;
    }

    // أيقونات خطية للوحة الإدارة: 0 درع، 1 حذف، 2 إغلاق، 3 حظر، 4 علم، 5 قلم، 6 مستخدم، 7 جهاز، 8 تراجع، 9 فيديو، 10 صح
    protected static class AdIc extends Drawable {
        final int t, color, px; final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        AdIc(int t, int color, int px) { this.t = t; this.color = color; this.px = px; }
        @Override public int getIntrinsicWidth() { return px; }
        @Override public int getIntrinsicHeight() { return px; }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        private Path poly(float... v) { Path q = new Path(); q.moveTo(v[0], v[1]); for (int i = 2; i < v.length; i += 2) q.lineTo(v[i], v[i + 1]); return q; }
        @Override public void draw(Canvas c) {
            c.save(); c.translate(getBounds().left, getBounds().top); float sc = px / 24f; c.scale(sc, sc);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.8f); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); p.setColor(color);
            switch (t) {
                case 0: { Path q = new Path(); q.moveTo(12, 3); q.lineTo(20, 6); q.lineTo(20, 12); q.cubicTo(20, 17, 16.5f, 20, 12, 21); q.cubicTo(7.5f, 20, 4, 17, 4, 12); q.lineTo(4, 6); q.close(); c.drawPath(q, p); break; }
                case 1: c.drawLine(4, 7, 20, 7, p); c.drawPath(poly(9, 7, 9, 4, 15, 4, 15, 7), p); c.drawPath(poly(6, 7, 7, 20, 17, 20, 18, 7), p); break;
                case 2: c.drawLine(6, 6, 18, 18, p); c.drawLine(18, 6, 6, 18, p); break;
                case 3: c.drawCircle(12, 12, 9, p); c.drawLine(5.6f, 5.6f, 18.4f, 18.4f, p); break;
                case 4: c.drawLine(5, 21, 5, 4, p); c.drawPath(poly(5, 4, 16, 4, 14, 8, 16, 12, 5, 12), p); break;
                case 5: c.drawPath(poly(4, 20, 5, 15, 16, 4, 20, 8, 9, 19, 4, 20), p); c.drawLine(14, 6, 18, 10, p); break;
                case 6: c.drawCircle(12, 8, 4, p); { Path q = new Path(); q.moveTo(4, 21); q.quadTo(5, 15, 12, 15); q.quadTo(19, 15, 20, 21); c.drawPath(q, p); } break;
                case 7: c.drawRoundRect(new RectF(7, 2, 17, 22), 2.5f, 2.5f, p); c.drawLine(11, 18, 13, 18, p); break;
                case 8: c.drawPath(poly(9, 14, 4, 9, 9, 4), p); { Path q = new Path(); q.moveTo(4, 9); q.lineTo(14, 9); q.quadTo(20, 9, 20, 15); q.quadTo(20, 21, 14, 21); q.lineTo(11, 21); c.drawPath(q, p); } break;
                case 9: c.drawRoundRect(new RectF(3, 5, 21, 19), 2.5f, 2.5f, p); c.drawPath(poly(10, 9, 15, 12, 10, 15, 10, 9), p); break;
                case 11: { Path q = new Path(); q.moveTo(12, 21); q.cubicTo(12, 21, 19, 15, 19, 10); q.cubicTo(19, 6, 16, 3, 12, 3); q.cubicTo(8, 3, 5, 6, 5, 10); q.cubicTo(5, 15, 12, 21, 12, 21); c.drawPath(q, p); c.drawCircle(12, 10, 2.5f, p); break; }
                case 12: c.drawCircle(12, 12, 9, p); c.drawPath(poly(12, 7, 12, 12, 15, 14), p); break;
                case 13: c.drawPath(poly(10, 4, 5, 4, 5, 20, 10, 20), p); c.drawPath(poly(15, 8, 19, 12, 15, 16), p); c.drawLine(19, 12, 9, 12, p); break;
                case 14: c.drawRoundRect(new RectF(5, 11, 19, 20), 2.5f, 2.5f, p); { Path q = new Path(); q.moveTo(8, 11); q.lineTo(8, 8); q.cubicTo(8, 2.5f, 16, 2.5f, 16, 8); q.lineTo(16, 11); c.drawPath(q, p); } break;
                default: c.drawPath(poly(5, 12, 10, 17, 19, 7), p); break;
            }
            c.restore();
        }
    }

    protected CharSequence adTxt(int icon, int color, int sizeSp, String text) {
        int px = (int) (sizeSp * getResources().getDisplayMetrics().scaledDensity * 1.2f);
        AdIc ic = new AdIc(icon, color, px);
        ic.setBounds(0, -(int) (px * 0.82f), px, (int) (px * 0.18f));
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder("\uFFFC  " + text);
        sb.setSpan(new android.text.style.ImageSpan(ic, android.text.style.ImageSpan.ALIGN_BASELINE), 0, 1, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return sb;
    }

    protected TextView admBtnI(String text, int icon, int fg, int bg, int stroke) {
        TextView b = admBtn(text, fg, bg, stroke);
        b.setTextSize(13);
        b.setText(adTxt(icon, fg, 13, text));
        return b;
    }

    protected TextView adChip(String text, int icon, int fg, int bg, int stroke) {
        TextView c = tv(fg, 12, true);
        c.setText(adTxt(icon, fg, 12, text));
        c.setBackground(box(bg, stroke, 12));
        c.setPadding(dp(10), dp(4), dp(10), dp(4));
        return c;
    }

    // زر الدرع في أعلى الملف الشخصي (للأدمن فقط): عدّاد أحمر بما يحتاج مراجعة
    protected View adminShieldButton() {
        FrameLayout f = new FrameLayout(this);
        f.setContentDescription(L("لوحة الإدارة", "Admin panel"));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(new AdIc(0, GOLD, dp(20)));
        iv.setBackground(oval(0x99000000, GOLD));
        iv.setPadding(dp(11), dp(11), dp(11), dp(11));
        f.addView(iv, new FrameLayout.LayoutParams(dp(42), dp(42)));
        final TextView bd = tv(Color.WHITE, 10, true);
        bd.setGravity(Gravity.CENTER);
        bd.setMinWidth(dp(18));
        bd.setPadding(dp(4), 0, dp(4), 0);
        bd.setBackground(box(0xFFE5383B, 0xFF0A1033, 9));
        bd.setVisibility(View.GONE);
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(18), Gravity.TOP | Gravity.END);
        f.addView(bd, bp);
        f.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openReportsPanel(); } });
        pool.execute(new Runnable() { @Override public void run() {
            int tot = 0;
            try { tot += new JSONArray(rpc("admin_list_reports", "{}")).length(); } catch (Exception ignore) {}
            try { tot += new JSONArray(rpc("admin_list_appeals", "{}")).length(); } catch (Exception ignore) {}
            try { tot += new JSONArray(rpc("admin_list_room_reports", "{}")).length(); } catch (Exception ignore) {}
            final int n = tot;
            runOnUiThread(new Runnable() { @Override public void run() {
                if (n > 0) { bd.setText(n > 99 ? "99+" : String.valueOf(n)); bd.setVisibility(View.VISIBLE); }
            } });
        } });
        return f;
    }

    protected int[] admCnt = new int[7];
    protected static final String[] ADM_TN = { "البلاغات", "الغرف", "المحظورون", "الطعون", "السحب", "المستخدمون", "السجل" };
    protected void admBadges() {
        pool.execute(new Runnable() { @Override public void run() {
            final int[] n = new int[7];
            String[] fns = { "admin_list_reports", "admin_list_room_reports", null, "admin_list_appeals", null, null, null };
            for (int q = 0; q < 7; q++) {
                if (fns[q] == null) continue;
                try { n[q] = new JSONArray(rpc(fns[q], "{}")).length(); } catch (Exception ignore) {}
            }
            runOnUiThread(new Runnable() { @Override public void run() {
                try {
                    if (admTabs == null) return;
                    for (int q = 0; q < 7; q++) { admCnt[q] = n[q]; if (admTabs[q] != null) admTabs[q].setText(ADM_TN[q] + (n[q] > 0 ? "  " + n[q] : "")); }
                } catch (Exception ignore) {}
            } });
        } });
    }

    // ---------------- لوحة الإدارة ----------------
    protected void openReportsPanel() {
        if (!isAdmin()) return;
        final Dialog d = sheetDialog(true);
        admDlg = d;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(14), statusH() + dp(8), dp(14), dp(12));
        bar.addView(backBtn(new Runnable() { @Override public void run() { d.dismiss(); } }));
        View bsp = new View(this);
        bar.addView(bsp, new LinearLayout.LayoutParams(dp(12), 1));
        TextView title = tv(GOLD, 18, true);
        title.setText(adTxt(0, GOLD, 18, "الإدارة"));
        bar.addView(title);
        root.addView(bar);
        HorizontalScrollView tabsSv = new HorizontalScrollView(this);
        tabsSv.setHorizontalScrollBarEnabled(false);
        LinearLayout tabs = new LinearLayout(this);
        tabs.setPadding(dp(10), 0, dp(10), dp(8));
        String[] tn = ADM_TN;
        admTabs = new TextView[tn.length];
        for (int q = 0; q < tn.length; q++) {
            final int qi = q;
            TextView t = tv(0xFFCBD5E1, 13, true);
            t.setText(tn[q]);
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(16), dp(10), dp(16), dp(10));
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { admTab = qi; admLoad(); }
            });
            admTabs[q] = t;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(dp(3), 0, dp(3), 0);
            tabs.addView(t, lp);
        }
        tabsSv.addView(tabs);
        root.addView(tabsSv);
        ScrollView sc = new ScrollView(this);
        admBody = new LinearLayout(this);
        admBody.setOrientation(LinearLayout.VERTICAL);
        admBody.setPadding(dp(14), dp(4), dp(14), navH() + dp(20));
        sc.addView(admBody);
        root.addView(sc, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        d.setContentView(root);
        d.show();
        admTab = 0;
        admLoad();
        admBadges();
    }

    protected void admMsg(String text) {
        admBody.removeAllViews();
        TextView e = tv(MUTED, 15, false);
        e.setText(text);
        e.setGravity(Gravity.CENTER);
        e.setPadding(dp(10), dp(60), dp(10), dp(60));
        admBody.addView(e);
    }

    protected void admLoad() {
        final int tab = admTab;
        for (int q = 0; q < admTabs.length; q++) {
            admTabs[q].setBackground(q == tab ? box(GOLD, 0, 16) : box(0x0DFFFFFF, 0x30FFFFFF, 16));
            admTabs[q].setTextColor(q == tab ? NAVY : 0xFFCBD5E1);
        }
        if (tab == 5) { admUsersTab(); return; }
        admMsg("");
        final String fn = tab == 6 ? "admin_recent_log" : tab == 0 ? "admin_list_reports" : tab == 1 ? "admin_list_room_reports" : tab == 2 ? "admin_list_bans" : tab == 3 ? "admin_list_appeals" : "admin_list_usdt_withdrawals";
        pool.execute(new Runnable() {
            @Override public void run() {
                try {
                    final JSONArray a = new JSONArray(rpc(fn, "{}"));
                    final Map<String, String> ph = new HashMap<String, String>();
                    if (tab < 2 && a.length() > 0) {
                        try {
                            Set<String> ids = new HashSet<String>();
                            for (int i = 0; i < a.length(); i++) { String x = a.getJSONObject(i).optString("author_id", ""); if (x.length() > 0 && !"null".equals(x)) ids.add(x); }
                            if (!ids.isEmpty()) {
                                StringBuilder sb = new StringBuilder();
                                for (String x : ids) { if (sb.length() > 0) sb.append(","); sb.append(x); }
                                JSONArray pa = new JSONArray(get("public_profiles?select=user_id,photo_url&user_id=in.(" + sb + ")"));
                                for (int i = 0; i < pa.length(); i++) {
                                    JSONObject po = pa.getJSONObject(i);
                                    String p = po.isNull("photo_url") ? "" : po.optString("photo_url", "");
                                    if (isImg(p)) ph.put(po.optString("user_id"), p);
                                }
                            }
                        } catch (Exception ignore) {}
                    }
                    runOnUiThread(new Runnable() {
                        @Override public void run() { if (tab == admTab) admRender(tab, a, ph); }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() { admMsg(String.valueOf(e.getMessage())); }
                    });
                }
            }
        });
    }

    protected LinearLayout admCard() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable cg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] { 0x2BFFFFFF, 0x0FFFFFFF });
        cg.setCornerRadius(dp(22)); cg.setStroke(dp(1), 0x2EFFFFFF);
        c.setBackground(cg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(12));
        admBody.addView(c, lp);
        return c;
    }

    protected void admRender(final int tab, JSONArray a, Map<String, String> photos) {
        admBody.removeAllViews();
        if (a.length() == 0) {
            admMsg(tab == 0 ? "لا توجد بلاغات جديدة" : tab == 1 ? "لا توجد بلاغات على رسائل الغرف" : tab == 2 ? "لا توجد حسابات محظورة" : tab == 3 ? "لا توجد طعون" : tab == 6 ? "السجل فارغ" : "لا توجد طلبات سحب");
            return;
        }
        for (int i = 0; i < a.length(); i++) {
            JSONObject r;
            try { r = a.getJSONObject(i); } catch (Exception e) { continue; }
            LinearLayout card = admCard();
            if (tab <= 1) admReportCard(tab, card, r, photos);
            else if (tab == 2) admBanCard(card, r);
            else if (tab == 3) admAppealCard(card, r);
            else if (tab == 6) admLogCard(card, r);
            else admWithdrawCard(card, r);
        }
    }

    protected void admReportCard(final int tab, LinearLayout card, JSONObject r, Map<String, String> photos) {
        final long rid = r.optLong("report_id");
        LinearLayout head = new LinearLayout(this);
        TextView h1 = tv(MUTED, 12, false);
        if (tab == 0) h1.setText(("comment".equals(r.optString("target_type")) ? "رد" : "منشور") + " #" + r.optLong("target_id"));
        else h1.setText("رسالة غرفة #" + r.optLong("message_id"));
        head.addView(h1, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        int cnt = r.optInt("report_count", 1);
        if (cnt > 1) {
            TextView bd = tv(0xFFFF9B9B, 12, true);
            bd.setText(cnt + " بلاغات");
            bd.setBackground(box(0x26FF6B6B, 0, 12));
            bd.setPadding(dp(10), dp(2), dp(10), dp(2));
            head.addView(bd);
        }
        card.addView(head);
        TextView rs = adChip(reasonText(r.optString("reason", "")), 4, GOLD, 0x26F5C35A, 0x80F5C35A);
        LinearLayout.LayoutParams rsl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rsl.setMargins(0, dp(10), 0, dp(10));
        card.addView(rs, rsl);
        String dt = r.isNull("details") ? "" : r.optString("details", "");
        if (dt.length() > 0) {
            TextView dtv = tv(0xFFCBD5E1, 13, false);
            dtv.setText("ملاحظة المبلِّغ: " + dt);
            dtv.setPadding(0, 0, 0, dp(8));
            card.addView(dtv);
        }
        LinearLayout cb = new LinearLayout(this);
        cb.setOrientation(LinearLayout.VERTICAL);
        cb.setPadding(dp(12), dp(10), dp(12), dp(10));
        cb.setBackground(box(0x40000000, 0, 14));
        String content = r.isNull("content") ? "" : r.optString("content", "");
        JSONObject sn = r.isNull("snapshot") ? null : r.optJSONObject("snapshot");
        boolean fromSnap = false;
        if (content.length() == 0 && sn != null && sn.optString("content", "").length() > 0) { content = sn.optString("content", ""); fromSnap = true; }
        if (fromSnap) {
            TextView sl = tv(MUTED, 11, false);
            sl.setText("نسخة محفوظة وقت البلاغ (المحتوى حُذف أو غُيّر)");
            sl.setPadding(0, 0, 0, dp(6));
            cb.addView(sl);
        }
        TextView ct = tv(0xFFE8ECFF, 15, false);
        ct.setText(content.length() > 0 ? content : (tab == 0 ? "(بلا نص)" : "(الرسالة محذوفة أو منتهية)"));
        cb.addView(ct);
        String im = r.isNull("image_url") ? "" : r.optString("image_url", "");
        if (!im.startsWith("http") && sn != null) im = sn.optString("image_url", "");
        final String vu = sn != null ? sn.optString("video_url", "") : "";
        if (vu.startsWith("http")) {
            TextView vt = tv(GOLD, 13, true);
            vt.setText(adTxt(9, GOLD, 13, "فيديو مرفق (اضغط للتشغيل)"));
            vt.setPadding(0, dp(8), 0, 0);
            vt.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { playVideo(vu); } });
            cb.addView(vt);
        }
        if (im.startsWith("http")) {
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            loadImage(im, iv);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(190));
            ilp.setMargins(0, dp(8), 0, 0);
            cb.addView(iv, ilp);
        }
        card.addView(cb);
        final String au = r.isNull("author_id") ? "" : r.optString("author_id", "");
        final String an = r.optString("author_name", "");
        LinearLayout ar = new LinearLayout(this);
        ar.setGravity(Gravity.CENTER_VERTICAL);
        ar.setPadding(0, dp(10), 0, dp(4));
        FrameLayout av = new FrameLayout(this);
        TextView l = tv(NAVY, 15, true);
        l.setText(an.length() > 0 ? an.substring(0, 1).toUpperCase() : "?");
        l.setGravity(Gravity.CENTER);
        l.setBackground(oval(0xFF2C4BB5, 0));
        l.setTextColor(Color.WHITE);
        av.addView(l, new FrameLayout.LayoutParams(dp(34), dp(34)));
        String p = photos.get(au);
        if (p != null) {
            ImageView pi = new ImageView(this);
            pi.setScaleType(ImageView.ScaleType.CENTER_CROP);
            pi.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View v, Outline o) { o.setOval(0, 0, v.getWidth(), v.getHeight()); }
            });
            pi.setClipToOutline(true);
            loadImage(p, pi);
            av.addView(pi, new FrameLayout.LayoutParams(dp(34), dp(34)));
        }
        ar.addView(av, new LinearLayout.LayoutParams(dp(34), dp(34)));
        LinearLayout nm = new LinearLayout(this);
        nm.setOrientation(LinearLayout.VERTICAL);
        nm.setPadding(dp(10), 0, dp(10), 0);
        TextView n1 = tv(Color.WHITE, 15, true);
        n1.setText(an);
        nm.addView(n1);
        TextView n2 = tv(MUTED, 11, false);
        n2.setText("الكاتب" + (au.length() > 0 ? " · اضغط لفتح الملف الشخصي" : ""));
        nm.addView(n2);
        ar.addView(nm);
        if (au.length() > 0) ar.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openProfile(au); }
        });
        card.addView(ar);
        TextView rep = tv(MUTED, 12, false);
        rep.setText("المبلِّغ: " + r.optString("reporter_name", ""));
        rep.setPadding(0, dp(4), 0, dp(6));
        card.addView(rep);
        LinearLayout btns = new LinearLayout(this);
        TextView del = admBtnI("حذف المحتوى", 1, NAVY, GOLD, 0);
        TextView ban = admBtnI("حظر", 3, 0xFFFF9B9B, 0x2EFF4D4D, 0x80FF4D4D);
        TextView dis = admBtnI("تجاهل", 2, Color.WHITE, 0x00000000, 0x30FFFFFF);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        bl.setMargins(dp(3), 0, dp(3), 0);
        btns.addView(del, bl);
        btns.addView(dis, bl);
        btns.addView(ban, bl);
        card.addView(btns);
        del.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(AdminReports.this).setMessage(tab == 0 ? "حذف هذا المحتوى نهائيًا؟" : "حذف هذه الرسالة نهائيًا؟")
                    .setPositiveButton("حذف", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface di, int w) { admResolve(tab, rid, "delete"); }
                    }).setNegativeButton("إلغاء", null).show();
            }
        });
        dis.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { admResolve(tab, rid, "dismiss"); }
        });
        ban.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (au.length() == 0) { toast("لا يوجد كاتب لهذا المحتوى (ربما حُذف)"); return; }
                pickBan(au, an);
            }
        });
    }

    protected void admResolve(final int tab, final long rid, final String act) {
        pool.execute(new Runnable() {
            @Override public void run() {
                try {
                    JSONObject b = new JSONObject();
                    b.put("p_report_id", rid);
                    b.put("p_action", act);
                    rpc(tab == 0 ? "admin_resolve_report" : "admin_resolve_room_report", b.toString());
                    runOnUiThread(new Runnable() { @Override public void run() { admLoad(); admBadges(); } });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() { @Override public void run() { toast("تعذّر: " + e.getMessage()); } });
                }
            }
        });
    }

    protected void pickBan(final String target, String name) {
        final Dialog d = sheetDialog(false);
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(16), dp(16), dp(16), navH() + dp(8));
        b.setBackground(box(0xFF0F1A5C, 0, 22));
        TextView t = tv(Color.WHITE, 17, true);
        t.setText(name);
        b.addView(t);
        TextView s1 = tv(MUTED, 13, false);
        s1.setText("حظر من النشر (يتصفح فقط)");
        s1.setPadding(0, dp(8), 0, dp(2));
        b.addView(s1);
        addBanOpt(b, d, target, "7 أيام", "post", 7, false, false);
        addBanOpt(b, d, target, "30 يومًا", "post", 30, false, false);
        TextView s2 = tv(0xFFFF9B9B, 13, false);
        s2.setText("حظر الحساب (دائم) — الحساب فقط، الجهاز غير محظور");
        s2.setPadding(0, dp(12), 0, dp(2));
        b.addView(s2);
        addBanOpt(b, d, target, "حظر الحساب نهائيًا", "full", 0, true, false);
        TextView s3 = tv(0xFFFF6B6B, 13, true);
        s3.setText("تلاعب أو اختراق (أقصى درجة)");
        s3.setPadding(0, dp(12), 0, dp(2));
        b.addView(s3);
        addBanOpt(b, d, target, "حظر الحساب + الجهاز", "full", 0, true, true);
        TextView cn = admBtn("إلغاء", Color.WHITE, 0x00000000, 0x30FFFFFF);
        cn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); } });
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cl.setMargins(0, dp(8), 0, 0);
        b.addView(cn, cl);
        d.setContentView(b);
        d.show();
    }

    protected void addBanOpt(LinearLayout b, final Dialog d, final String target, String label, final String kind, final int days, boolean red, final boolean dev) {
        TextView o = admBtn(label, red ? 0xFFFF9B9B : Color.WHITE, 0x0FFFFFFF, red ? 0x80FF4D4D : 0x30FFFFFF);
        o.setPadding(dp(6), dp(13), dp(6), dp(13));
        o.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                d.dismiss();
                new AlertDialog.Builder(AdminReports.this).setMessage(dev ? "سيُحظر الحساب وجهازه، وأي حساب جديد من هذا الجهاز يُحظر فورًا. تأكيد؟" : "تأكيد الحظر؟")
                    .setPositiveButton("تأكيد", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface di, int w) {
                            if (!dev) { doBan(target, kind, days, false); return; }
                            new AlertDialog.Builder(AdminReports.this).setMessage("تأكيد أخير: حظر الحساب والجهاز لا يُفكّ إلا بإلغاء الحظر عن الحساب. متابعة؟")
                                .setPositiveButton("حظر نهائي", new DialogInterface.OnClickListener() {
                                    @Override public void onClick(DialogInterface di2, int w2) { doBan(target, kind, days, true); }
                                }).setNegativeButton("إلغاء", null).show();
                        }
                    }).setNegativeButton("إلغاء", null).show();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(8), 0, 0);
        b.addView(o, lp);
    }

    protected void doBan(final String target, final String kind, final int days, final boolean dev) {
        pool.execute(new Runnable() {
            @Override public void run() {
                try {
                    JSONObject b = new JSONObject();
                    b.put("p_user_id", target);
                    b.put("p_kind", kind);
                    if (days > 0) b.put("p_days", days); else b.put("p_days", JSONObject.NULL);
                    b.put("p_reason", dev ? "admin:fraud" : ("full".equals(kind) ? "admin:serious" : "admin:post"));
                    b.put("p_ban_device", dev);
                    rpc("admin_ban_user", b.toString());
                    runOnUiThread(new Runnable() { @Override public void run() { toast(dev ? "تم حظر الحساب والجهاز" : "تم الحظر"); try { if (admTabs != null && admTabs[0] != null && admTabs[0].isAttachedToWindow()) admLoad(); } catch (Exception ignore) {} } });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() { @Override public void run() { toast("تعذّر: " + e.getMessage()); } });
                }
            }
        });
    }

    protected void admBanCard(LinearLayout card, JSONObject b) {
        final String target = b.optString("user_id", "");
        TextView n = tv(GOLD, 15, true);
        String un = b.isNull("username") ? "" : b.optString("username", "");
        n.setText(b.optString("name", "") + (un.length() > 0 ? "  @" + un : ""));
        card.addView(n);
        String rsn = b.optString("reason", "");
        boolean fraud = "admin:fraud".equals(rsn) || "banned_device".equals(rsn);
        TextView chip;
        String sub = "";
        if ("full".equals(b.optString("kind"))) {
            chip = fraud ? adChip("حساب + جهاز", 7, 0xFFFFB4B4, 0x2EFF4D4D, 0x99FF6B6B) : adChip("حساب (دائم)", 6, 0xFFFFB4B4, 0x2EFF4D4D, 0x99FF6B6B);
            sub = fraud ? "السبب: تلاعب أو اختراق" : ("admin:serious".equals(rsn) ? "السبب: مخالفة جسيمة" : "");
        } else {
            chip = adChip("منع نشر", 5, 0xFFA9C6FF, 0x263C78FF, 0x996AA0FF);
            sub = "حتى " + (b.isNull("banned_until") ? "" : b.optString("banned_until", "").replace("T", " ").replaceAll("\\..*$", ""));
        }
        LinearLayout.LayoutParams chl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        chl.setMargins(0, dp(10), 0, dp(6));
        card.addView(chip, chl);
        if (sub.length() > 0) {
            TextView m = tv(MUTED, 13, false);
            m.setPadding(0, 0, 0, dp(8));
            m.setText(sub);
            card.addView(m);
        }
        TextView un2 = admBtnI("إلغاء الحظر", 8, Color.WHITE, 0x00000000, 0x30FFFFFF);
        un2.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                pool.execute(new Runnable() {
                    @Override public void run() {
                        try {
                            rpc("admin_unban_user", new JSONObject().put("p_user_id", target).toString());
                            runOnUiThread(new Runnable() { @Override public void run() { admLoad(); admBadges(); } });
                        } catch (final Exception e) {
                            runOnUiThread(new Runnable() { @Override public void run() { toast("تعذّر: " + e.getMessage()); } });
                        }
                    }
                });
            }
        });
        card.addView(un2);
    }

    // ---------------- المستخدمون والأجهزة المشبوهة والسجل ----------------
    protected String admActLabel(String a) {
        if ("ban_post".equals(a)) return "منع نشر";
        if ("ban_account".equals(a)) return "حظر حساب";
        if ("ban_account_device".equals(a)) return "حظر حساب + جهاز";
        if ("unban".equals(a)) return "إلغاء حظر";
        if ("delete_post".equals(a)) return "حذف منشور";
        if ("delete_comment".equals(a)) return "حذف رد";
        if ("delete_story".equals(a)) return "حذف قصة";
        if (a != null && a.startsWith("dismiss_")) return "تجاهل بلاغ";
        return a == null ? "" : a;
    }

    protected void admLogCard(LinearLayout card, JSONObject r) {
        String act = r.optString("action", "");
        boolean danger = act.startsWith("ban") || act.startsWith("delete");
        TextView chip = danger ? adChip(admActLabel(act), act.startsWith("delete") ? 1 : 3, 0xFFFFB4B4, 0x2EFF4D4D, 0x99FF6B6B) : adChip(admActLabel(act), act.equals("unban") ? 8 : 10, 0xFFA9C6FF, 0x263C78FF, 0x996AA0FF);
        card.addView(chip, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView n = tv(Color.WHITE, 15, true);
        n.setText(r.optString("target_name", "—"));
        n.setPadding(0, dp(8), 0, 0);
        card.addView(n);
        String dt = r.isNull("details") ? "" : r.optString("details", "");
        TextView m = tv(MUTED, 12, false);
        m.setText((dt.length() > 0 ? dt + " · " : "") + r.optString("created_at", "").replace("T", " ").replaceAll("\\..*$", ""));
        card.addView(m);
    }

    protected void admUsersTab() {
        admBody.removeAllViews();
        final EditText q = new EditText(this);
        q.setHint("ابحث باسم المستخدم (حرفان على الأقل)");
        q.setHintTextColor(MUTED);
        q.setTextColor(Color.WHITE);
        q.setSingleLine(true);
        q.setBackground(box(0x40000000, 0x40FFFFFF, 14));
        q.setPadding(dp(14), dp(12), dp(14), dp(12));
        admBody.addView(q, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView go = admBtn("بحث", NAVY, GOLD, 0);
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gl.setMargins(0, dp(8), 0, dp(12));
        admBody.addView(go, gl);
        final LinearLayout res = new LinearLayout(this);
        res.setOrientation(LinearLayout.VERTICAL);
        admBody.addView(res, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        go.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            final String t = q.getText().toString().trim();
            if (t.length() < 2) { toast("اكتب حرفين على الأقل"); return; }
            pool.execute(new Runnable() { @Override public void run() {
                try {
                    final JSONArray a = new JSONArray(rpc("admin_user_search", new JSONObject().put("p_q", t).toString()));
                    runOnUiThread(new Runnable() { @Override public void run() { admUserResults(res, a); } });
                } catch (final Exception e) { runOnUiThread(new Runnable() { @Override public void run() { toast("تعذّر: " + e.getMessage()); } }); }
            } });
        } });
        admSuspicious(res);
    }

    protected LinearLayout admSubCard(LinearLayout parent) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable cg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] { 0x2BFFFFFF, 0x0FFFFFFF });
        cg.setCornerRadius(dp(22)); cg.setStroke(dp(1), 0x2EFFFFFF);
        c.setBackground(cg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(12));
        parent.addView(c, lp);
        return c;
    }

    protected void admUserResults(LinearLayout res, JSONArray a) {
        res.removeAllViews();
        if (a.length() == 0) { TextView e = tv(MUTED, 14, false); e.setText("لا توجد نتائج"); e.setGravity(Gravity.CENTER); e.setPadding(0, dp(20), 0, dp(20)); res.addView(e); return; }
        for (int i = 0; i < a.length(); i++) {
            JSONObject r = a.optJSONObject(i);
            if (r == null) continue;
            final String uid2 = r.optString("user_id", "");
            final String nm = r.optString("name", "");
            LinearLayout c = admSubCard(res);
            TextView n = tv(GOLD, 16, true);
            String un = r.isNull("username") ? "" : r.optString("username", "");
            n.setText(nm + (un.length() > 0 ? "  @" + un : ""));
            c.addView(n);
            LinearLayout chips = new LinearLayout(this);
            chips.setPadding(0, dp(8), 0, dp(8));
            int st = r.optInt("strikes", 0);
            String bk = r.isNull("ban_kind") ? "" : r.optString("ban_kind", "");
            if (bk.length() > 0) addChip(chips, adChip("full".equals(bk) ? "محظور" : "منع نشر", 3, 0xFFFFB4B4, 0x2EFF4D4D, 0x99FF6B6B));
            addChip(chips, adChip("إنذارات " + st, 4, st > 0 ? GOLD : MUTED, 0x1AFFFFFF, 0x40FFFFFF));
            addChip(chips, adChip("أجهزة " + r.optInt("devices", 0), 7, MUTED, 0x1AFFFFFF, 0x40FFFFFF));
            if (r.optInt("shared_accounts", 0) > 0) addChip(chips, adChip("يشارك جهازه " + r.optInt("shared_accounts", 0) + " حساب", 6, 0xFFFFB4B4, 0x2EFF4D4D, 0x99FF6B6B));
            c.addView(chips);
            LinearLayout btns = new LinearLayout(this);
            TextView pf = admBtnI("الملف", 6, Color.WHITE, 0x00000000, 0x30FFFFFF);
            TextView bn = admBtnI("حظر", 3, 0xFFFF9B9B, 0x2EFF4D4D, 0x80FF4D4D);
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            bl.setMargins(dp(3), 0, dp(3), 0);
            btns.addView(pf, bl); btns.addView(bn, bl);
            c.addView(btns);
            pf.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openProfile(uid2); } });
            bn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { pickBan(uid2, nm); } });
        }
    }

    protected void addChip(LinearLayout row, TextView chip) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, dp(6), 0);
        row.addView(chip, lp);
    }

    protected void admSuspicious(final LinearLayout res) {
        pool.execute(new Runnable() { @Override public void run() {
            try {
                final JSONArray a = new JSONArray(rpc("admin_suspicious_devices", "{}"));
                runOnUiThread(new Runnable() { @Override public void run() {
                    if (a.length() == 0) return;
                    TextView h = tv(MUTED, 13, false);
                    h.setText("أجهزة مشبوهة: جهاز واحد دخلت منه 3 حسابات أو أكثر");
                    h.setPadding(dp(4), 0, 0, dp(8));
                    res.addView(h);
                    for (int i = 0; i < a.length(); i++) {
                        JSONObject r = a.optJSONObject(i);
                        if (r == null) continue;
                        LinearLayout c = admSubCard(res);
                        TextView chip = adChip(r.optInt("accounts", 0) + " حسابات على جهاز واحد", 7, 0xFFFFB4B4, 0x2EFF4D4D, 0x99FF6B6B);
                        c.addView(chip, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                        JSONArray pe = r.optJSONArray("people");
                        if (pe == null) continue;
                        for (int k = 0; k < pe.length() && k < 6; k++) {
                            JSONObject po = pe.optJSONObject(k);
                            if (po == null) continue;
                            final String pid2 = po.optString("id", "");
                            final String pn = po.optString("name", "");
                            LinearLayout line = new LinearLayout(AdminReports.this);
                            line.setGravity(Gravity.CENTER_VERTICAL);
                            line.setPadding(0, dp(8), 0, 0);
                            TextView nm = tv(Color.WHITE, 14, false);
                            nm.setText(pn);
                            line.addView(nm, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                            TextView bn = admBtnI("حظر", 3, 0xFFFF9B9B, 0x2EFF4D4D, 0x80FF4D4D);
                            bn.setPadding(dp(14), dp(7), dp(14), dp(7));
                            bn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { pickBan(pid2, pn); } });
                            line.addView(bn);
                            c.addView(line);
                        }
                    }
                } });
            } catch (Exception ignore) {}
        } });
    }

    // ---------------- تنبيه الدخول الجديد + الأجهزة المسجّلة ----------------
    protected String adFmtTime(String iso) {
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss");
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            java.util.Date dt = f.parse(iso.substring(0, 19));
            return new SimpleDateFormat("d MMM · HH:mm", java.util.Locale.getDefault()).format(dt);
        } catch (Exception e) { return ""; }
    }

    protected String adPlace(JSONObject r) {
        String c = r.isNull("country") ? "" : r.optString("country", "");
        if (c.length() == 0) return L("موقع غير معروف", "Unknown location");
        String car = r.isNull("country_ar") ? c : r.optString("country_ar", c);
        String ci = r.isNull("city") ? "" : r.optString("city", "");
        return ci.length() == 0 ? L(car, c) : L(car + " · قرب " + ci, c + " · near " + ci);
    }

    protected LinearLayout adInfoRow(int icon, String text) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(8), 0, dp(8));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(new AdIc(icon, GOLD, dp(22)));
        row.addView(iv, new LinearLayout.LayoutParams(dp(22), dp(22)));
        TextView t = tv(Color.WHITE, 15, false);
        t.setText(text);
        t.setPadding(dp(12), 0, 0, 0);
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    protected void openLoginAlert(final String id) {
        final Dialog d = sheetDialog(false);
        final LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(18), dp(18), dp(18), navH() + dp(12));
        b.setBackground(box(0xFF0F1A5C, 0, 22));
        TextView t = tv(GOLD, 20, true);
        t.setText(adTxt(0, GOLD, 20, L("هل هذا أنت؟", "Was this you?")));
        b.addView(t);
        TextView s1 = tv(MUTED, 13, false);
        s1.setText(L("سُجّل الدخول إلى حسابك من جهاز جديد", "Your account was signed in from a new device"));
        s1.setPadding(0, dp(4), 0, dp(10));
        b.addView(s1);
        final LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        TextView ld = tv(MUTED, 14, false);
        ld.setText(L("جارٍ التحميل…", "Loading…"));
        info.addView(ld);
        b.addView(info);
        final TextView yes = admBtnI(L("نعم، هذا أنا", "Yes, it was me"), 10, NAVY, GOLD, 0);
        final TextView no = admBtnI(L("ليس أنا، أمّن حسابي", "Not me, secure my account"), 14, 0xFFFF9B9B, 0x2EFF4D4D, 0x80FF4D4D);
        yes.setPadding(dp(6), dp(15), dp(6), dp(15)); no.setPadding(dp(6), dp(15), dp(6), dp(15));
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bl.setMargins(0, dp(14), 0, 0);
        b.addView(yes, bl);
        LinearLayout.LayoutParams bl2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bl2.setMargins(0, dp(8), 0, 0);
        b.addView(no, bl2);
        TextView hint = tv(MUTED, 12, false);
        hint.setText(L("«ليس أنا» يُخرج حسابك من كل الأجهزة الأخرى فورًا. بعدها غيّر كلمة السر من الإعدادات.", "“Not me” signs your account out of all other devices right away. Then change your password in Settings."));
        hint.setPadding(0, dp(12), 0, 0);
        b.addView(hint);
        d.setContentView(b);
        d.show();
        yes.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { adAnswerLogin(d, id, true); } });
        no.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { adAnswerLogin(d, id, false); } });
        pool.execute(new Runnable() { @Override public void run() {
            JSONArray a = null;
            try { a = new JSONArray(rpc("my_login_event", new JSONObject().put("p_id", Long.parseLong(id)).toString())); } catch (Exception ignore) {}
            final JSONArray fa = a;
            runOnUiThread(new Runnable() { @Override public void run() {
                info.removeAllViews();
                JSONObject r = fa == null ? null : fa.optJSONObject(0);
                if (r == null) { TextView e = tv(MUTED, 14, false); e.setText(L("تعذّر تحميل التفاصيل", "Could not load the details")); info.addView(e); return; }
                String dn = r.isNull("device_name") ? "" : r.optString("device_name", "");
                info.addView(adInfoRow(7, dn.length() > 0 ? dn : L("جهاز جديد", "New device")));
                info.addView(adInfoRow(11, adPlace(r)));
                TextView note = tv(MUTED, 11, false);
                note.setText(L("الموقع تقريبي ومن عنوان الشبكة", "Location is approximate, from the network address"));
                note.setPadding(dp(34), 0, 0, dp(4));
                info.addView(note);
                info.addView(adInfoRow(12, adFmtTime(r.optString("created_at", ""))));
            } });
        } });
    }

    protected void adAnswerLogin(final Dialog d, final String id, final boolean mine) {
        pool.execute(new Runnable() { @Override public void run() {
            String err = null; int n = 0;
            try { n = Integer.parseInt(rpc("login_event_answer", new JSONObject().put("p_id", Long.parseLong(id)).put("p_mine", mine).toString()).trim()); }
            catch (Exception e) { err = String.valueOf(e.getMessage()); }
            final String fe = err; final int fn = n;
            runOnUiThread(new Runnable() { @Override public void run() {
                if (fe != null) { toast(L("تعذّر: ", "Failed: ") + fe); return; }
                d.dismiss();
                toast(mine ? L("شكرًا، تم التأكيد", "Thanks, confirmed") : L("تم إخراج حسابك من الأجهزة الأخرى (" + fn + ")، غيّر كلمة السر الآن", "Signed out of other devices (" + fn + "). Please change your password now"));
            } });
        } });
    }

    protected void openDevicesScreen() {
        final Dialog d = sheetDialog(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(14), statusH() + dp(8), dp(14), dp(12));
        bar.addView(backBtn(new Runnable() { @Override public void run() { d.dismiss(); } }));
        View bsp = new View(this);
        bar.addView(bsp, new LinearLayout.LayoutParams(dp(12), 1));
        TextView title = tv(GOLD, 18, true);
        title.setText(L("الأجهزة المسجّلة", "Signed-in devices"));
        bar.addView(title);
        root.addView(bar);
        ScrollView sc = new ScrollView(this);
        final LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(14), dp(4), dp(14), navH() + dp(20));
        sc.addView(body);
        root.addView(sc, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        d.setContentView(root);
        d.show();
        adLoadDevices(d, body);
    }

    protected void adLoadDevices(final Dialog d, final LinearLayout body) {
        body.removeAllViews();
        TextView ld = tv(MUTED, 14, false);
        ld.setText(L("جارٍ التحميل…", "Loading…"));
        ld.setPadding(0, dp(30), 0, dp(30));
        ld.setGravity(Gravity.CENTER);
        body.addView(ld);
        pool.execute(new Runnable() { @Override public void run() {
            JSONArray a = null;
            try { a = new JSONArray(rpc("my_sessions", "{}")); } catch (Exception ignore) {}
            final JSONArray fa = a;
            runOnUiThread(new Runnable() { @Override public void run() {
                body.removeAllViews();
                if (fa == null) { TextView e = tv(MUTED, 14, false); e.setText(L("تعذّر التحميل", "Could not load")); e.setGravity(Gravity.CENTER); e.setPadding(0, dp(30), 0, dp(30)); body.addView(e); return; }
                TextView h = tv(MUTED, 13, false);
                h.setText(L("الأجهزة التي دخلت منها إلى حسابك", "Devices signed in to your account"));
                h.setPadding(dp(4), 0, 0, dp(8));
                body.addView(h);
                int others = 0;
                for (int i = 0; i < fa.length(); i++) {
                    JSONObject r = fa.optJSONObject(i);
                    if (r == null) continue;
                    final String sid = r.optString("session_id", "");
                    boolean cur = r.optBoolean("is_current", false);
                    if (!cur) others++;
                    LinearLayout c = new LinearLayout(AdminReports.this);
                    c.setGravity(Gravity.CENTER_VERTICAL);
                    c.setPadding(dp(16), dp(14), dp(16), dp(14));
                    GradientDrawable cg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] { 0x2BFFFFFF, 0x0FFFFFFF });
                    cg.setCornerRadius(dp(20)); cg.setStroke(dp(1), 0x2EFFFFFF);
                    c.setBackground(cg);
                    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    clp.setMargins(0, 0, 0, dp(10));
                    body.addView(c, clp);
                    ImageView ic = new ImageView(AdminReports.this);
                    ic.setImageDrawable(new AdIc(7, cur ? GOLD : 0xFFCBD5E1, dp(26)));
                    c.addView(ic, new LinearLayout.LayoutParams(dp(26), dp(26)));
                    LinearLayout mid = new LinearLayout(AdminReports.this);
                    mid.setOrientation(LinearLayout.VERTICAL);
                    mid.setPadding(dp(12), 0, dp(8), 0);
                    String dn = r.isNull("device_name") ? "" : r.optString("device_name", "");
                    TextView n1 = tv(Color.WHITE, 15, true);
                    n1.setText((dn.length() > 0 ? dn : L("جهاز", "Device")) + (cur ? "  ·  " + L("هذا الجهاز", "This device") : ""));
                    mid.addView(n1);
                    TextView n2 = tv(MUTED, 12, false);
                    String pl = r.isNull("country") ? "" : adPlace(r);
                    n2.setText((pl.length() > 0 ? pl + " · " : "") + adFmtTime(r.optString("last_active", "")));
                    mid.addView(n2);
                    c.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    if (!cur) {
                        TextView out = admBtnI(L("خروج", "Sign out"), 13, 0xFFCBD5E1, 0x00000000, 0x40FFFFFF);
                        out.setPadding(dp(12), dp(8), dp(12), dp(8));
                        out.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
                            pool.execute(new Runnable() { @Override public void run() {
                                try { rpc("signout_session", new JSONObject().put("p_id", sid).toString()); } catch (Exception ignore) {}
                                runOnUiThread(new Runnable() { @Override public void run() { adLoadDevices(d, body); } });
                            } });
                        } });
                        c.addView(out);
                    }
                }
                if (others > 0) {
                    TextView all = admBtnI(L("تسجيل الخروج من كل الأجهزة الأخرى", "Sign out of all other devices"), 13, 0xFFFF9B9B, 0x2EFF4D4D, 0x80FF4D4D);
                    all.setPadding(dp(6), dp(15), dp(6), dp(15));
                    LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    al.setMargins(0, dp(10), 0, 0);
                    body.addView(all, al);
                    all.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
                        new AlertDialog.Builder(AdminReports.this).setMessage(L("تسجيل الخروج من كل الأجهزة الأخرى؟", "Sign out of all other devices?"))
                            .setPositiveButton(L("نعم", "Yes"), new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface di, int w) {
                                pool.execute(new Runnable() { @Override public void run() {
                                    try { rpc("signout_other_sessions", "{}"); } catch (Exception ignore) {}
                                    runOnUiThread(new Runnable() { @Override public void run() { adLoadDevices(d, body); } });
                                } });
                            } }).setNegativeButton(L("إلغاء", "Cancel"), null).show();
                    } });
                }
            } });
        } });
    }

    // ---------------- طلبات سحب USDT ----------------
    protected void admWdAct(final String fn, final JSONObject args, String confirmMsg) {
        AlertDialog cd = new AlertDialog.Builder(AdminReports.this).setMessage(confirmMsg)
            .setPositiveButton("نعم", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface di, int w) {
                    pool.execute(new Runnable() {
                        @Override public void run() {
                            try {
                                rpc(fn, args.toString());
                                runOnUiThread(new Runnable() { @Override public void run() { toast("تم"); admLoad(); } });
                            } catch (final Exception e) {
                                runOnUiThread(new Runnable() { @Override public void run() { toast("تعذّر: " + e.getMessage()); } });
                            }
                        }
                    });
                }
            }).setNegativeButton("إلغاء", null).create();
        cd.show();
        admStyle(cd);
    }

    protected String admDate(JSONObject j, String k) {
        if (j.isNull(k)) return "—";
        String d = j.optString(k, "");
        if (d.length() >= 10) d = d.substring(0, 10);
        return "\u200E" + d + "\u200E";
    }

    // تنسيق نوافذ التنبيه بألوان التطبيق
    protected void admStyle(AlertDialog d) {
        try {
            d.getWindow().setBackgroundDrawable(box(0xFF101748, 0x55F5C35A, 22));
            int[] bs = { AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL };
            for (int q = 0; q < 3; q++) { TextView t = d.getButton(bs[q]); if (t != null) t.setTextColor(GOLD); }
        } catch (Exception ignore) {}
    }

    protected TextView admDlgTitle(String text) {
        TextView t = tv(GOLD, 17, true);
        t.setText(text);
        t.setPadding(dp(22), dp(18), dp(22), dp(6));
        return t;
    }

    protected void admWdDetails(final long id, final String wuid, final String wtitle) {
        toast("جارٍ التحميل...");
        pool.execute(new Runnable() {
            @Override public void run() {
                try {
                    final JSONObject j = new JSONObject(rpc("admin_usdt_withdrawal_details", new JSONObject().put("p_id", id).toString()));
                    final StringBuilder sb = new StringBuilder();
                    sb.append("الحساب\n");
                    int tr = j.optInt("tier");
                    sb.append("• التوثيق (علامة الاشتراك): ").append(tr >= 3 ? "موثّق - علامة ذهبية" : tr >= 1 ? "موثّق - علامة زرقاء" : "غير موثّق").append(tr >= 1 ? " حتى " + admDate(j, "tier_until") : "").append("\n");
                    sb.append("• تاريخ الميلاد: ").append(admDate(j, "dob")).append("\n");
                    sb.append("• تاريخ الدخول: ").append(admDate(j, "joined")).append(" (منذ ").append(j.optInt("age_days")).append(" يوم)\n");
                    sb.append("• آخر مكافأة يومية: ").append(admDate(j, "last_daily_claim")).append("\n");
                    sb.append("• الرصيد الحالي: ").append(j.optLong("points")).append(" كورة\n");
                    sb.append("• المتابعون: ").append(j.optInt("followers")).append(" · المنشورات: ").append(j.optInt("posts")).append("\n");
                    sb.append("• محظور: ").append(j.optBoolean("banned") ? "نعم" : "لا").append("\n");
                    JSONArray fl = j.optJSONArray("open_flags");
                    if (fl != null && fl.length() > 0) sb.append("• تنبيهات مفتوحة: ").append(fl.toString()).append("\n");
                    sb.append("\nالدعوات\n");
                    sb.append("• الدعوات: ").append(j.optInt("refs_total")).append(" (ناجحة: ").append(j.optInt("refs_rewarded")).append(")\n");
                    String rb = j.isNull("referred_by") ? "" : j.optString("referred_by", "");
                    sb.append("• جاء عن طريق: ").append(rb.length() > 0 ? "@" + rb : "—").append("\n");
                    sb.append("\nالدعم\n");
                    sb.append("• استلم: ").append(j.optInt("tips_in_count")).append(" دعم، المجموع ").append(j.optLong("tips_in_sum")).append(" كورة\n");
                    sb.append("• أرسل: ").append(j.optInt("tips_out_count")).append(" دعم، المجموع ").append(j.optLong("tips_out_sum")).append(" كورة\n");
                    JSONArray ts = j.optJSONArray("supporters");
                    if (ts != null && ts.length() > 0) {
                        sb.append("• من دعمه:\n");
                        for (int i = 0; i < ts.length() && i < 3; i++) {
                            JSONObject t = ts.getJSONObject(i);
                            sb.append("   - ").append(t.optString("name")).append(": ").append(t.optInt("n")).append(" مرات، ").append(t.optLong("total")).append(" كورة، آخرها ").append(admDate(t, "last_at")).append("\n");
                        }
                    }
                    sb.append("\nالتوقعات\n");
                    sb.append("• عدد التوقعات: ").append(j.optInt("pred_total")).append(" (صحيحة: ").append(j.optInt("pred_correct")).append("، خاطئة: ").append(j.optInt("pred_wrong")).append(")\n");
                    sb.append("• كورة من التوقعات: ").append(j.optLong("pred_points")).append("\n");
                    sb.append("\nالإعلانات والمكافآت\n");
                    sb.append("• مكافآت مشاهدة الإعلانات: ").append(j.optInt("ads_count")).append(" مرة، ").append(j.optLong("ads_points")).append(" كورة (آخر 24 ساعة: ").append(j.optInt("ads_last_day")).append(")\n");
                    sb.append("• إجمالي ما كسبه من كورة: ").append(j.optLong("coin_earned")).append("\n");
                    sb.append("\nالسحب\n");
                    sb.append("• سحوبات سابقة ناجحة: ").append(j.optInt("wd_sent_count")).append(" (").append(j.optString("wd_sent_usdt", "0")).append(" USDT)\n");
                    sb.append("• طلبات مرفوضة: ").append(j.optInt("wd_rejected_count")).append("\n");
                    int same = j.optInt("same_address_users");
                    int dsh = j.optInt("device_shared");
                    sb.append("• حسابات أخرى على نفس الجهاز: ").append(dsh).append(dsh > 0 ? "  (تنبيه)" : "").append("\n");
                    sb.append("• حسابات أخرى استخدمت نفس المحفظة: ").append(same).append(same > 0 ? "  (تنبيه)" : "").append("\n");
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            TextView tvd = tv(Color.WHITE, 14, false);
                            android.text.SpannableString sp = new android.text.SpannableString(sb.toString());
                            int pos = 0;
                            for (String ln : sb.toString().split("\n", -1)) {
                                if (ln.length() > 0 && !ln.startsWith("•") && !ln.startsWith(" ")) {
                                    sp.setSpan(new android.text.style.ForegroundColorSpan(GOLD), pos, pos + ln.length(), 0);
                                    sp.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), pos, pos + ln.length(), 0);
                                }
                                pos += ln.length() + 1;
                            }
                            tvd.setText(sp);
                            tvd.setPadding(dp(20), dp(14), dp(20), dp(8));
                            tvd.setTextIsSelectable(true);
                            ScrollView sv = new ScrollView(AdminReports.this);
                            sv.addView(tvd);
                            AlertDialog dd = new AlertDialog.Builder(AdminReports.this).setCustomTitle(admDlgTitle("تفاصيل صاحب الطلب")).setView(sv)
                                .setPositiveButton("إغلاق", null)
                                .setNeutralButton("كل الداعمين", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface di, int w) { openWdLists(wuid, wtitle, 0); } })
                                .setNegativeButton("كل الدعوات", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface di, int w) { openWdLists(wuid, wtitle, 1); } })
                                .create();
                            dd.show();
                            admStyle(dd);
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() { @Override public void run() { toast("تعذّر: " + e.getMessage()); } });
                }
            }
        });
    }

    // ---------------- قوائم الداعمين والدعوات (تمرير + تحميل على دفعات) ----------------
    protected Dialog wlDlg;
    protected LinearLayout wlBody, wlSum, wlChips;
    protected ScrollView wlSv;
    protected EditText wlSearch;
    protected TextView[] wlTabs, wlChipV;
    protected String wlUser = "", wlFilter = "all", wlQuery = "";
    protected int wlTab = 0, wlOff = 0, wlGen = 0;
    protected boolean wlBusy = false, wlEnd = false;

    protected void openWdLists(String userId, String title, int tab) {
        wlUser = userId;
        wlTab = tab;
        wlFilter = "all";
        wlQuery = "";
        final Dialog d = sheetDialog(true);
        wlDlg = d;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(14), statusH() + dp(8), dp(14), dp(8));
        bar.addView(backBtn(new Runnable() { @Override public void run() { d.dismiss(); } }));
        View bsp = new View(this);
        bar.addView(bsp, new LinearLayout.LayoutParams(dp(12), 1));
        TextView tt = tv(GOLD, 16, true);
        tt.setText(title);
        bar.addView(tt);
        root.addView(bar);
        LinearLayout tabs = new LinearLayout(this);
        tabs.setPadding(dp(14), 0, dp(14), dp(8));
        String[] tn = { "الداعمون", "الدعوات" };
        wlTabs = new TextView[2];
        for (int q = 0; q < 2; q++) {
            final int qi = q;
            TextView t = tv(0xFFCBD5E1, 14, true);
            t.setText(tn[q]);
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(4), dp(10), dp(4), dp(10));
            t.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { wlTab = qi; wlFilter = "all"; wlReload(); } });
            wlTabs[q] = t;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(3), 0, dp(3), 0);
            tabs.addView(t, lp);
        }
        root.addView(tabs);
        wlSearch = new EditText(this);
        wlSearch.setHint("ابحث بالاسم");
        wlSearch.setHintTextColor(MUTED);
        wlSearch.setTextColor(Color.WHITE);
        wlSearch.setTextSize(14);
        wlSearch.setSingleLine(true);
        wlSearch.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        wlSearch.setBackground(box(0x00000000, 0x30FFFFFF, 12));
        wlSearch.setPadding(dp(14), dp(10), dp(14), dp(10));
        wlSearch.setOnEditorActionListener(new android.widget.TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent ev) {
                wlQuery = wlSearch.getText().toString().trim();
                wlReload();
                return true;
            }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.setMargins(dp(14), 0, dp(14), dp(8));
        root.addView(wlSearch, slp);
        wlSum = new LinearLayout(this);
        wlSum.setPadding(dp(11), 0, dp(11), dp(6));
        root.addView(wlSum);
        wlChips = new LinearLayout(this);
        wlChips.setPadding(dp(14), 0, dp(14), dp(6));
        String[] cn = { "الكل", "ناجحة", "لم تكتمل", "بلا نشاط" };
        final String[] cf = { "all", "ok", "inc", "none" };
        wlChipV = new TextView[4];
        for (int q = 0; q < 4; q++) {
            final int qi = q;
            TextView c = tv(0xFFCBD5E1, 12, true);
            c.setText(cn[q]);
            c.setPadding(dp(12), dp(7), dp(12), dp(7));
            c.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { wlFilter = cf[qi]; wlReload(); } });
            wlChipV[q] = c;
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cl.setMargins(dp(3), 0, dp(3), 0);
            wlChips.addView(c, cl);
        }
        root.addView(wlChips);
        wlSv = new ScrollView(this);
        wlBody = new LinearLayout(this);
        wlBody.setOrientation(LinearLayout.VERTICAL);
        wlBody.setPadding(dp(14), dp(4), dp(14), navH() + dp(20));
        wlSv.addView(wlBody);
        wlSv.getViewTreeObserver().addOnScrollChangedListener(new android.view.ViewTreeObserver.OnScrollChangedListener() {
            @Override public void onScrollChanged() {
                View c = wlSv.getChildAt(0);
                if (c != null && c.getBottom() - (wlSv.getHeight() + wlSv.getScrollY()) < dp(400)) wlMore();
            }
        });
        root.addView(wlSv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        d.setContentView(root);
        d.show();
        wlReload();
    }

    protected void wlReload() {
        wlGen++;
        wlOff = 0;
        wlEnd = false;
        wlBusy = false;
        wlBody.removeAllViews();
        for (int q = 0; q < 2; q++) {
            wlTabs[q].setBackground(q == wlTab ? box(GOLD, 0, 12) : box(0x00000000, 0x30FFFFFF, 12));
            wlTabs[q].setTextColor(q == wlTab ? NAVY : 0xFFCBD5E1);
        }
        String[] cf = { "all", "ok", "inc", "none" };
        for (int q = 0; q < 4; q++) {
            boolean on = cf[q].equals(wlFilter);
            wlChipV[q].setBackground(on ? box(GOLD, 0, 16) : box(0x00000000, 0x30FFFFFF, 16));
            wlChipV[q].setTextColor(on ? NAVY : 0xFFCBD5E1);
        }
        wlChips.setVisibility(wlTab == 1 ? View.VISIBLE : View.GONE);
        wlSum.setVisibility(wlTab == 1 ? View.VISIBLE : View.GONE);
        wlSum.removeAllViews();
        if (wlTab == 1) wlLoadSummary();
        wlMore();
    }

    protected void wlLoadSummary() {
        final int gen = wlGen;
        pool.execute(new Runnable() {
            @Override public void run() {
                try {
                    final JSONObject j = new JSONObject(rpc("admin_wd_invites_summary", new JSONObject().put("p_user", wlUser).toString()));
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (gen != wlGen) return;
                            wlSum.removeAllViews();
                            String[] lb = { "ناجحة", "لم تكتمل", "بلا نشاط" };
                            int[] vl = { j.optInt("ok"), j.optInt("inc"), j.optInt("none") };
                            int[] cl = { 0xFF6FE3A6, 0xFFFFC857, 0xFFFF9B9B };
                            for (int q = 0; q < 3; q++) {
                                LinearLayout b = new LinearLayout(AdminReports.this);
                                b.setOrientation(LinearLayout.VERTICAL);
                                b.setGravity(Gravity.CENTER);
                                b.setPadding(dp(4), dp(9), dp(4), dp(9));
                                b.setBackground(box(0xB3111A4A, 0x38F5C35A, 14));
                                TextView a = tv(cl[q], 18, true);
                                a.setText(String.valueOf(vl[q]));
                                a.setGravity(Gravity.CENTER);
                                TextView c = tv(MUTED, 11, false);
                                c.setText(lb[q]);
                                c.setGravity(Gravity.CENTER);
                                b.addView(a);
                                b.addView(c);
                                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                                lp.setMargins(dp(3), 0, dp(3), 0);
                                wlSum.addView(b, lp);
                            }
                        }
                    });
                } catch (Exception ignore) {}
            }
        });
    }

    protected void wlMore() {
        if (wlBusy || wlEnd) return;
        wlBusy = true;
        final int gen = wlGen, tab = wlTab, off = wlOff;
        pool.execute(new Runnable() {
            @Override public void run() {
                try {
                    JSONObject p = new JSONObject().put("p_user", wlUser).put("p_q", wlQuery).put("p_off", off);
                    if (tab == 1) p.put("p_filter", wlFilter);
                    final JSONArray a = new JSONArray(rpc(tab == 0 ? "admin_wd_supporters" : "admin_wd_invites", p.toString()));
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (gen != wlGen) return;
                            for (int i = 0; i < a.length(); i++) {
                                try { wlBody.addView(tab == 0 ? wlSupporterRow(a.getJSONObject(i)) : wlInviteRow(a.getJSONObject(i))); } catch (Exception ignore) {}
                            }
                            wlOff += a.length();
                            if (a.length() < 50) wlEnd = true;
                            if (wlOff == 0) admWlEmpty(tab);
                            wlBusy = false;
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() { @Override public void run() { if (gen == wlGen) { toast("تعذّر: " + e.getMessage()); wlBusy = false; wlEnd = true; } } });
                }
            }
        });
    }

    protected void admWlEmpty(int tab) {
        TextView e = tv(MUTED, 14, false);
        e.setText(tab == 0 ? "لا يوجد داعمون" : "لا توجد دعوات");
        e.setGravity(Gravity.CENTER);
        e.setPadding(dp(10), dp(40), dp(10), dp(40));
        wlBody.addView(e);
    }

    protected LinearLayout wlHead(String name, String sub, View end) {
        LinearLayout h = new LinearLayout(this);
        h.setGravity(Gravity.CENTER_VERTICAL);
        TextView l = tv(Color.WHITE, 15, true);
        l.setText(name.length() > 0 ? name.substring(0, 1).toUpperCase() : "?");
        l.setGravity(Gravity.CENTER);
        l.setBackground(oval(0xFF2C4BB5, 0));
        h.addView(l, new LinearLayout.LayoutParams(dp(36), dp(36)));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(10), 0, dp(10), 0);
        TextView n = tv(Color.WHITE, 14, true);
        n.setText(name);
        TextView s = tv(MUTED, 11, false);
        s.setText(sub);
        col.addView(n);
        col.addView(s);
        h.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        h.addView(end);
        return h;
    }

    protected LinearLayout wlRowBox() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(4), dp(11), dp(4), dp(11));
        c.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return c;
    }

    protected View wlSupporterRow(JSONObject j) {
        LinearLayout c = wlRowBox();
        String un = j.isNull("username") ? "" : j.optString("username", "");
        TextView v = tv(GOLD, 13, true);
        v.setText(j.optLong("total") + " كورة");
        c.addView(wlHead(j.optString("name", "؟") + (un.length() > 0 ? "  @" + un : ""), j.optInt("n") + " مرات · آخرها " + admDate(j, "last_at"), v));
        View line = new View(this);
        line.setBackgroundColor(0x12FFFFFF);
        LinearLayout w = new LinearLayout(this);
        w.setOrientation(LinearLayout.VERTICAL);
        w.addView(c);
        w.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
        return w;
    }

    protected View wlInviteRow(JSONObject j) {
        LinearLayout c = wlRowBox();
        boolean ok = "rewarded".equals(j.optString("status"));
        boolean blk = "blocked_device".equals(j.optString("status"));
        int age = j.optInt("age_days"), last = j.optInt("last_days"), minAge = j.optInt("min_age"), act = j.optInt("active_days");
        long posts = j.optLong("posts"), preds = j.optLong("preds");
        String un = j.isNull("username") ? "" : j.optString("username", "");
        TextView badge = tv(ok ? 0xFF6FE3A6 : 0xFF9AA5CF, 11, true);
        badge.setText(ok ? "ناجحة" : blk ? "نفس الجهاز" : "لم تكتمل");
        if (blk) badge.setTextColor(0xFFFF9B9B);
        badge.setBackground(box(ok ? 0x266FE3A6 : blk ? 0x26FF6B6B : 0x14FFFFFF, 0, 10));
        badge.setPadding(dp(9), dp(2), dp(9), dp(2));
        c.addView(wlHead(j.optString("name", "؟") + (un.length() > 0 ? "  @" + un : ""), "انضم " + admDate(j, "joined") + " · منذ " + age + " يوم", badge));
        TextView a = tv(0xFF9FB0E0, 12, false);
        a.setText("منشورات " + posts + "   ·   توقعات " + preds + "   ·   آخر نشاط " + (posts == 0 && preds == 0 ? "—" : last <= 0 ? "اليوم" : "منذ " + last + " يوم"));
        a.setPadding(dp(46), dp(6), 0, 0);
        c.addView(a);
        String why = "";
        int wc = 0xFFFFC857;
        if (blk) { why = "مرفوضة: نفس جهاز الداعي أو جهاز عليه حسابات كثيرة"; wc = 0xFFFF9B9B; }
        else if (posts == 0 && preds == 0) { why = "لا نشاط إطلاقًا، احتمال حساب وهمي"; wc = 0xFFFF9B9B; }
        else if (!ok && age < minAge) why = "عمر الحساب " + age + " أيام من " + minAge;
        else if (!ok && last > act) why = "غير نشط منذ " + last + " يومًا (المطلوب خلال " + act + ")";
        if (why.length() > 0) {
            TextView w = tv(wc, 12, false);
            w.setText(why);
            w.setPadding(dp(46), dp(4), 0, 0);
            c.addView(w);
        }
        View line = new View(this);
        line.setBackgroundColor(0x12FFFFFF);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.addView(c);
        wrap.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
        return wrap;
    }

    protected void admWdReject(final long id) {
        final EditText et = new EditText(this);
        et.setHint("سبب الرفض (يصل للمستخدم كإشعار)");
        et.setHintTextColor(MUTED);
        et.setTextColor(Color.WHITE);
        et.setMinLines(2);
        et.setPadding(dp(20), dp(14), dp(20), dp(14));
        AlertDialog rd = new AlertDialog.Builder(AdminReports.this).setCustomTitle(admDlgTitle("رفض الطلب وإرجاع الكورة")).setView(et)
            .setPositiveButton("رفض وإرسال السبب", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface di, int w) {
                    final String why = et.getText().toString().trim();
                    if (why.length() < 3) { toast("اكتب سبب الرفض"); return; }
                    pool.execute(new Runnable() {
                        @Override public void run() {
                            try {
                                rpc("admin_reject_usdt_withdrawal", new JSONObject().put("p_id", id).put("p_reason", why).toString());
                                runOnUiThread(new Runnable() { @Override public void run() { toast("تم الرفض وأُرسل السبب للمستخدم"); admLoad(); } });
                            } catch (final Exception e) {
                                runOnUiThread(new Runnable() { @Override public void run() { toast("تعذّر: " + e.getMessage()); } });
                            }
                        }
                    });
                }
            }).setNegativeButton("إلغاء", null).create();
        rd.show();
        admStyle(rd);
    }

    protected void admWithdrawCard(LinearLayout card, JSONObject w) {
        final long id = w.optLong("id");
        final String st = w.optString("status", "");
        String un = w.isNull("username") ? "" : w.optString("username", "");
        TextView n = tv(GOLD, 15, true);
        n.setText(w.optString("name", "") + (un.length() > 0 ? "  @" + un : ""));
        card.addView(n);
        TextView amt = tv(Color.WHITE, 20, true);
        amt.setText("USDT " + w.optString("amount_usdt", "") + "  ·  " + w.optInt("diamonds") + " كورة");
        amt.setPadding(0, dp(6), 0, dp(4));
        card.addView(amt);
        String stAr = "review".equals(st) ? "بانتظار قرارك" : "pending".equals(st) ? "جاهز للإرسال" : "sending".equals(st) ? "قيد الإرسال" : "sent".equals(st) ? "تم الإرسال" : "rejected".equals(st) ? "مرفوض" : st;
        TextView s1 = tv(MUTED, 12, false);
        s1.setText("الحالة: " + stAr + " · " + w.optString("created_at", "").replace("T", " ").replaceAll("\\..*$", "") + " · " + w.optString("network", ""));
        card.addView(s1);
        String ad = w.optString("address", "");
        TextView a1 = tv(0xFFCBD5E1, 12, false);
        a1.setText("المحفظة: " + ad);
        a1.setPadding(0, dp(4), 0, 0);
        a1.setTextIsSelectable(true);
        card.addView(a1);
        String nt = w.isNull("note") ? "" : w.optString("note", "");
        if (nt.length() > 0) {
            TextView n1 = tv(0xFFFFC857, 12, false);
            n1.setText("ملاحظة: " + nt);
            n1.setPadding(0, dp(4), 0, 0);
            card.addView(n1);
        }
        String tx = w.isNull("tx_hash") ? "" : w.optString("tx_hash", "");
        if (tx.length() > 0) {
            TextView t1 = tv(MUTED, 11, false);
            t1.setText("TX: " + tx);
            t1.setTextIsSelectable(true);
            t1.setPadding(0, dp(4), 0, 0);
            card.addView(t1);
        }
        TextView det = admBtn("عرض تفاصيل صاحب الطلب", GOLD, 0x00000000, 0x80F5C35A);
        final String wuid = w.optString("user_id", "");
        final String wtitle = w.optString("name", "") + (un.length() > 0 ? "  @" + un : "");
        det.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { admWdDetails(id, wuid, wtitle); } });
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dl.setMargins(0, dp(10), 0, 0);
        card.addView(det, dl);
        if (!"review".equals(st) && !"pending".equals(st)) return;
        LinearLayout btns = new LinearLayout(this);
        btns.setPadding(0, dp(10), 0, 0);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        bl.setMargins(dp(3), 0, dp(3), 0);
        if ("review".equals(st)) {
            TextView ok = admBtn("قبول", NAVY, GOLD, 0);
            ok.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
                try { admWdAct("admin_approve_usdt_withdrawal", new JSONObject().put("p_id", id), "قبول هذا الطلب؟ سيُرسل تلقائيًا إذا كانت محفظة الدفع تحوي رصيدًا كافيًا."); } catch (Exception ignore) {}
            } });
            btns.addView(ok, bl);
        }
        TextView no = admBtn("رفض وإرجاع الكورة", 0xFFFF9B9B, 0x2EFF4D4D, 0x80FF4D4D);
        no.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            admWdReject(id);
        } });
        btns.addView(no, bl);
        card.addView(btns);
    }

    protected void admAppealCard(LinearLayout card, JSONObject a) {
        final long aid = a.optLong("appeal_id");
        TextView n = tv(GOLD, 15, true);
        String un = a.isNull("username") ? "" : a.optString("username", "");
        n.setText(a.optString("name", "") + (un.length() > 0 ? "  @" + un : ""));
        card.addView(n);
        TextView m = tv(MUTED, 12, false);
        m.setPadding(0, dp(6), 0, dp(6));
        m.setText(("full".equals(a.optString("kind")) ? "حظر الحساب" : "حظر من النشر") + " · " + a.optString("created_at", "").replace("T", " ").replaceAll("\\..*$", ""));
        card.addView(m);
        TextView msg = tv(0xFFE8ECFF, 15, false);
        msg.setPadding(dp(12), dp(10), dp(12), dp(10));
        msg.setBackground(box(0x0DFFFFFF, 0, 12));
        msg.setText(a.optString("message", ""));
        card.addView(msg);
        LinearLayout btns = new LinearLayout(this);
        btns.setPadding(0, dp(10), 0, 0);
        TextView ok = admBtn("قبول وفك الحظر", Color.WHITE, 0x00000000, 0x30FFFFFF);
        TextView no = admBtn("رفض", 0xFFFF9B9B, 0x2EFF4D4D, 0x80FF4D4D);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        bl.setMargins(dp(3), 0, dp(3), 0);
        btns.addView(ok, bl);
        btns.addView(no, bl);
        card.addView(btns);
        ok.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { askReply(aid, "unban"); } });
        no.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { askReply(aid, "reject"); } });
    }

    protected void askReply(final long aid, final String act) {
        final Dialog d = sheetDialog(false);
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(16), dp(16), dp(16), navH() + dp(8));
        b.setBackground(box(0xFF0F1A5C, 0, 22));
        TextView t = tv(Color.WHITE, 16, true);
        t.setText("unban".equals(act) ? "قبول الطعن — رسالة للمستخدم" : "رفض الطعن — رسالة للمستخدم");
        b.addView(t);
        final EditText et = new EditText(this);
        et.setText("unban".equals(act) ? "تمت مراجعة طعنك وتم رفع الحظر. التزم بشروط الاستخدام." : "تمت مراجعة طعنك وتم رفضه. الحظر باقٍ.");
        et.setTextColor(Color.WHITE);
        et.setMinLines(4);
        et.setGravity(Gravity.TOP | Gravity.START);
        et.setBackground(box(NAVY, 0x59F5C35A, 14));
        et.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams el = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        el.setMargins(0, dp(10), 0, dp(10));
        b.addView(et, el);
        LinearLayout row = new LinearLayout(this);
        TextView c = admBtn("إلغاء", Color.WHITE, 0x00000000, 0x30FFFFFF);
        TextView s = admBtn("إرسال", NAVY, GOLD, 0);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        bl.setMargins(dp(4), 0, dp(4), 0);
        row.addView(c, bl);
        row.addView(s, bl);
        b.addView(row);
        c.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); } });
        s.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final String reply = et.getText().toString().trim();
                d.dismiss();
                pool.execute(new Runnable() {
                    @Override public void run() {
                        try {
                            JSONObject jb = new JSONObject();
                            jb.put("p_appeal_id", aid);
                            jb.put("p_action", act);
                            jb.put("p_reply", reply);
                            rpc("admin_resolve_appeal", jb.toString());
                            runOnUiThread(new Runnable() { @Override public void run() { admLoad(); } });
                        } catch (final Exception e) {
                            runOnUiThread(new Runnable() { @Override public void run() { toast("تعذّر: " + e.getMessage()); } });
                        }
                    }
                });
            }
        });
        d.setContentView(b);
        d.show();
    }

    // ---------------- حالة الحظر للمستخدم ----------------
    protected String appealStatusText() {
        if (myAppeal == null) return "";
        String st = myAppeal.optString("status", "");
        if ("open".equals(st)) return "⏳ طعنك قيد المراجعة.";
        if ("rejected".equals(st)) {
            String rp = myAppeal.isNull("reply") ? "" : myAppeal.optString("reply", "");
            return "ردّ الإدارة: " + (rp.length() > 0 ? rp : "تم رفض الطعن.");
        }
        return "";
    }

    protected void checkMyBan() {
        if (uid == null) return;
        pool.execute(new Runnable() {
            @Override public void run() {
                JSONObject ban = null;
                JSONObject ap = null;
                try {
                    JSONArray a = new JSONArray(get("user_bans?select=banned_until,kind&user_id=eq." + uid + "&limit=1"));
                    if (a.length() > 0) {
                        JSONObject b = a.getJSONObject(0);
                        String until = b.isNull("banned_until") ? "" : b.optString("banned_until", "");
                        if (until.length() == 0 || isFuture(until)) ban = b;
                    }
                } catch (Exception ignore) {}
                if (ban != null) {
                    try {
                        JSONArray x = new JSONArray(rpc("get_my_appeal", "{}"));
                        if (x.length() > 0) ap = x.getJSONObject(0);
                    } catch (Exception ignore) {}
                }
                final JSONObject fb = ban, fa = ap;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        myBan = fb;
                        myAppeal = fa;
                        if (fb != null && "full".equals(fb.optString("kind")) && !banShown) { banShown = true; showFullBan(); }
                    }
                });
            }
        });
    }

    protected void showFullBan() {
        final Dialog d = sheetDialog(true);
        d.setCancelable(false);
        d.getWindow().setBackgroundDrawable(new ColorDrawable(NAVY));
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(30), dp(30), dp(30), dp(30));
        ImageView ic = new ImageView(this);
        ic.setImageDrawable(new AdIc(3, 0xFFFF6B6B, dp(72)));
        b.addView(ic, new LinearLayout.LayoutParams(dp(72), dp(72)));
        TextView t = tv(GOLD, 22, true);
        t.setText("تم إيقاف حسابك");
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(12), 0, dp(8));
        b.addView(t);
        TextView p = tv(0xFFC9D1F5, 15, false);
        p.setText("لمخالفة شروط الاستخدام.\nللاستفسار راسلنا على support@zelosport.net");
        p.setGravity(Gravity.CENTER);
        b.addView(p);
        final TextView st = tv(0xFFC9D1F5, 14, false);
        st.setGravity(Gravity.CENTER);
        st.setPadding(0, dp(12), 0, 0);
        st.setText(appealStatusText());
        b.addView(st);
        TextView ap = admBtn("طعن", NAVY, GOLD, 0);
        ap.setTextSize(16);
        ap.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { appealSheet(); } });
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(dp(220), ViewGroup.LayoutParams.WRAP_CONTENT);
        al.setMargins(0, dp(20), 0, 0);
        b.addView(ap, al);
        TextView lo = admBtn("تسجيل الخروج", Color.WHITE, 0x00000000, 0x40FFFFFF);
        lo.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); doLogout(); } });
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(dp(220), ViewGroup.LayoutParams.WRAP_CONTENT);
        ll.setMargins(0, dp(12), 0, 0);
        b.addView(lo, ll);
        d.setContentView(b);
        d.show();
    }

    protected void appealSheet() {
        final Dialog d = sheetDialog(false);
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(16), dp(16), dp(16), navH() + dp(8));
        b.setBackground(box(0xFF0F1A5C, 0, 22));
        TextView t = tv(Color.WHITE, 16, true);
        t.setText("اكتب رسالة الطعن");
        b.addView(t);
        final EditText et = new EditText(this);
        et.setHint("اشرح لماذا تعتقد أن الحظر خاطئ…");
        et.setHintTextColor(MUTED);
        et.setTextColor(Color.WHITE);
        et.setMinLines(5);
        et.setGravity(Gravity.TOP | Gravity.START);
        et.setBackground(box(NAVY, 0x59F5C35A, 14));
        et.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams el = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        el.setMargins(0, dp(10), 0, dp(6));
        b.addView(et, el);
        final TextView msg = tv(0xFFFF9B9B, 13, false);
        b.addView(msg);
        LinearLayout row = new LinearLayout(this);
        TextView c = admBtn("إلغاء", Color.WHITE, 0x00000000, 0x30FFFFFF);
        TextView s = admBtn("إرسال", NAVY, GOLD, 0);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        bl.setMargins(dp(4), dp(6), dp(4), 0);
        row.addView(c, bl);
        row.addView(s, bl);
        b.addView(row);
        c.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); } });
        s.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                final String txt = et.getText().toString().trim();
                if (txt.length() < 5) { msg.setText("اكتب 5 أحرف على الأقل"); return; }
                pool.execute(new Runnable() {
                    @Override public void run() {
                        try {
                            rpc("submit_ban_appeal", new JSONObject().put("p_message", txt).toString());
                            try { sendUrl("POST", url + "/functions/v1/notify-appeal", "{}"); } catch (Exception ignore) {}
                            runOnUiThread(new Runnable() {
                                @Override public void run() { d.dismiss(); toast("تم إرسال طعنك. سنراجعه ونرد عليك"); checkMyBan(); }
                            });
                        } catch (final Exception e) {
                            final String em = String.valueOf(e.getMessage());
                            runOnUiThread(new Runnable() {
                                @Override public void run() { msg.setText(em.indexOf("one appeal") >= 0 ? "أرسلت طعنًا اليوم، حاول غدًا" : em); }
                            });
                        }
                    }
                });
            }
        });
        d.setContentView(b);
        d.show();
    }

    // بطاقة تظهر في الملف الشخصي للمحظور من النشر (فقط)
    protected View banNoteView() {
        if (myBan == null || "full".equals(myBan.optString("kind"))) return null;
        String until = myBan.isNull("banned_until") ? "" : myBan.optString("banned_until", "");
        if (until.length() > 0 && !isFuture(until)) return null;
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(14), dp(14), dp(14));
        c.setBackground(box(0x59781F1F, 0x73FF6B6B, 16));
        TextView t = tv(0xFFFF9B9B, 15, true);
        t.setText(adTxt(3, 0xFFFF9B9B, 15, "حسابك موقوف عن النشر والتفاعل"));
        c.addView(t);
        TextView m = tv(Color.WHITE, 13, false);
        m.setPadding(0, dp(6), 0, dp(6));
        m.setText((until.length() >= 10 ? "حتى: " + until.substring(0, 10) + " — " : "") + "يمكنك التصفح فقط.");
        c.addView(m);
        TextView ap = admBtn("طعن", Color.WHITE, 0x00000000, 0x59FFFFFF);
        ap.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { appealSheet(); } });
        c.addView(ap, new LinearLayout.LayoutParams(dp(110), ViewGroup.LayoutParams.WRAP_CONTENT));
        String as = appealStatusText();
        if (as.length() > 0) {
            TextView s = tv(0xFFC9D1F5, 13, false);
            s.setPadding(0, dp(8), 0, 0);
            s.setText(as);
            c.addView(s);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(14), dp(10), dp(14), 0);
        c.setLayoutParams(lp);
        return c;
    }
}
