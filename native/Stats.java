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

abstract class Stats extends Settings {
    protected Dialog sxDlg;
    protected FrameLayout sxRoot;
    protected int sxDays = 7;
    protected JSONObject sxData;
    protected static final int SX_GREEN = 0xFF14F195;
    protected static final int SX_RED = 0xFFFF5A6E;

    protected void openStats() {
        if (sxDlg != null) { try { sxDlg.dismiss(); } catch (Exception ignore) {} }
        sxDlg = sheetDialog(true);
        sxDlg.getWindow().setBackgroundDrawable(new ColorDrawable(NAVY));
        lbDirection(sxDlg);
        sxRoot = new FrameLayout(this);
        sxDlg.setContentView(sxRoot);
        sxDlg.setOnDismissListener(new DialogInterface.OnDismissListener() { @Override public void onDismiss(DialogInterface d) { sxDlg = null; } });
        sxDlg.show();
        sxDays = 7;
        sxLoad();
    }

    protected void sxLoad() {
        sxRoot.removeAllViews();
        TextView ld = txt(L("جارٍ التحميل...", "Loading..."), MUTED, 15, false);
        ld.setGravity(Gravity.CENTER);
        sxRoot.addView(ld, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        final int days = sxDays;
        pool.execute(new Runnable() {
            @Override public void run() {
                JSONObject o = null;
                try { o = new JSONObject(rpc("my_stats", new JSONObject().put("p_days", days).toString())); } catch (Exception ignore) {}
                if (o != null) { try { o.put("inv_list", new JSONArray(rpc("my_invited_list", "{\"p_limit\":100}"))); } catch (Exception ignore) {} }
                final JSONObject fo = o;
                runOnUiThread(new Runnable() { @Override public void run() {
                    if (sxDlg == null) return;
                    sxData = fo;
                    if (fo == null || fo.length() == 0) {
                        sxRoot.removeAllViews();
                        TextView e = txt(L("تعذّر تحميل الإحصائيات", "Could not load stats"), MUTED, 15, false);
                        e.setGravity(Gravity.CENTER);
                        e.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { sxLoad(); } });
                        sxRoot.addView(e, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                        return;
                    }
                    sxBuild();
                } });
            }
        });
    }

    protected String sxNum(double v) {
        long n = Math.round(v);
        if (n >= 1000000) return String.format(java.util.Locale.US, "%.1fM", n / 1000000.0);
        if (n >= 10000) return String.format(java.util.Locale.US, "%.1fK", n / 1000.0);
        return String.format(java.util.Locale.US, "%,d", n);
    }

    protected LinearLayout sxCard() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(glassBg(22, 0x47FFFFFF));
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(12));
        c.setLayoutParams(lp);
        return c;
    }

    protected int sxIconType(String e) {
        if (e == null) return -1;
        if (e.startsWith("\uD83D\uDC65")) return 46;
        if (e.startsWith("\uD83C\uDF81")) return 38;
        if (e.startsWith("\uD83D\uDD17")) return 39;
        if (e.startsWith("\uD83C\uDFAF")) return 40;
        if (e.startsWith("\uD83C\uDFC6")) return 41;
        if (e.startsWith("\uD83D\uDCC8")) return 42;
        if (e.startsWith("\uD83D\uDC41")) return 43;
        if (e.startsWith("\uD83D\uDE80")) return 44;
        if (e.startsWith("\uD83D\uDC51")) return 45;
        if (e.startsWith("\uD83D\uDCB0")) return 36;
        return -1;
    }

    protected View sxIcon(String emoji) {
        int ty = sxIconType(emoji);
        if (ty >= 0) {
            FrameLayout f = new FrameLayout(this);
            f.setBackground(rbg(0x29F5C35A, 0x66F5C35A, 14));
            ImageView iv = new ImageView(this);
            iv.setImageDrawable(new Ic(ty, GOLD, false, dp(22)));
            f.addView(iv, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
            f.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
            return f;
        }
        TextView ic = txt(emoji, Color.WHITE, 18, false);
        ic.setGravity(Gravity.CENTER);
        ic.setBackground(rbg(0x29F5C35A, 0x66F5C35A, 14));
        ic.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        return ic;
    }

    // حلقة الترتيب
    protected View sxRankRing(final long rank) {
        final float stroke = dp(8);
        final double fr = rank <= 0 ? 0.08 : Math.max(0.08, Math.min(1.0, 1.0 / Math.sqrt((double) rank)));
        View v = new View(this) {
            @Override protected void onDraw(Canvas cv) {
                float w = getWidth(), h = getHeight();
                float r = Math.min(w, h) / 2f - stroke;
                RectF rc = new RectF(w / 2f - r, h / 2f - r, w / 2f + r, h / 2f + r);
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(stroke);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setColor(0x24FFFFFF);
                cv.drawArc(rc, 0, 360, false, p);
                p.setColor(GOLD);
                cv.drawArc(rc, -90, (float) (360 * fr), false, p);
                Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
                t.setColor(GOLD);
                t.setTextAlign(Paint.Align.CENTER);
                t.setTextSize(dp(rank >= 1000 ? 17 : 22));
                t.setFakeBoldText(true);
                cv.drawText("#" + rank, w / 2f, h / 2f + dp(8), t);
            }
        };
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(84), dp(84)));
        v.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        return v;
    }

    // بطاقة صغيرة (أيقونة + رقم + عنوان) للصف الثلاثي
    protected LinearLayout sxMini(String icon, String value, String label, int vcolor) {
        LinearLayout c = sxCard();
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(dp(8), dp(12), dp(8), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dp(4), 0, dp(4), dp(12));
        c.setLayoutParams(lp);
        int mt = sxIconType(icon);
        if (mt >= 0) {
            ImageView mi = new ImageView(this);
            mi.setImageDrawable(new Ic(mt, GOLD, false, dp(26)));
            c.addView(mi, new LinearLayout.LayoutParams(dp(26), dp(26)));
        } else c.addView(txt(icon, Color.WHITE, 22, false));
        TextView v = txt(value, vcolor, 22, true);
        v.setGravity(Gravity.CENTER);
        c.addView(v);
        TextView l = txt(label, MUTED, 11, false);
        l.setGravity(Gravity.CENTER);
        c.addView(l);
        return c;
    }

    // بطاقة نصف عرض (أيقونة + عنوان + رقم كبير + سطرا ملاحظة)
    protected LinearLayout sxHalf(String icon, String label, String value, int vcolor, String note) {
        LinearLayout c = sxCard();
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dp(4), 0, dp(4), dp(12));
        c.setLayoutParams(lp);
        c.addView(sxIcon(icon));
        TextView l = txt(label, Color.WHITE, 14, true);
        l.setPadding(0, dp(10), 0, 0);
        c.addView(l);
        c.addView(txt(value, vcolor, 28, true));
        if (note != null) c.addView(txt(note, MUTED, 11, false));
        return c;
    }

    protected View sxDelta(double cur, double prev) {
        double d = cur - prev;
        String s = d == 0 ? "" : ((d > 0 ? "\u25B2 " : "\u25BC ") + sxNum(Math.abs(d)));
        TextView t = txt(s, d >= 0 ? SX_GREEN : SX_RED, 12, true);
        if (sxDays <= 0) t.setText("");
        return t;
    }

    protected LinearLayout sxTile(String label, String value, int vcolor, View delta) {
        LinearLayout c = sxCard();
        c.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        c.addView(txt(label, MUTED, 12, true));
        c.addView(txt(value, vcolor, 26, true));
        if (delta != null) c.addView(delta);
        return c;
    }

    protected LinearLayout sxRow(View a, View b) {
        LinearLayout r = new LinearLayout(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, 0);
        r.setLayoutParams(lp);
        LinearLayout.LayoutParams a1 = (LinearLayout.LayoutParams) a.getLayoutParams(); a1.setMarginEnd(dp(6));
        LinearLayout.LayoutParams b1 = (LinearLayout.LayoutParams) b.getLayoutParams(); b1.setMarginStart(dp(6));
        r.addView(a); r.addView(b);
        return r;
    }

    protected LinearLayout sxHead(String icon, String title, String right, int rcolor) {
        LinearLayout h = new LinearLayout(this);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.addView(sxIcon(icon));
        TextView t = txt(title, Color.WHITE, 16, true);
        t.setPaddingRelative(dp(12), 0, 0, 0);
        h.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (right != null) h.addView(txt(right, rcolor, 18, true));
        return h;
    }

    protected View sxBar(double frac) {
        FrameLayout f = new FrameLayout(this);
        f.setBackground(rbg(0x1AFFFFFF, 0x00000000, 6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(8));
        lp.setMargins(0, dp(10), 0, dp(6));
        f.setLayoutParams(lp);
        final double fr = Math.max(0.02, Math.min(1.0, frac));
        final View in = new View(this);
        in.setBackground(rbg(GOLD, 0x00000000, 6));
        f.addView(in, new FrameLayout.LayoutParams(1, ViewGroup.LayoutParams.MATCH_PARENT));
        final FrameLayout ff = f;
        f.post(new Runnable() { @Override public void run() {
            ViewGroup.LayoutParams p = in.getLayoutParams();
            p.width = (int) (ff.getWidth() * fr);
            in.setLayoutParams(p);
        } });
        return f;
    }

    protected View sxChart(JSONArray a) {
        final int n = a.length();
        final double[] v = new double[n];
        double mx = 1;
        for (int i = 0; i < n; i++) { v[i] = a.optDouble(i, 0); mx = Math.max(mx, v[i]); }
        final double fmx = mx;
        View c = new View(this) {
            @Override protected void onDraw(Canvas cv) {
                if (n < 2) return;
                int w = getWidth(), h = getHeight();
                float pad = dp(8);
                Path line = new Path(), fill = new Path();
                for (int i = 0; i < n; i++) {
                    float x = pad + (w - 2 * pad) * i / (n - 1f);
                    float y = (float) (h - pad - (h - 2 * pad) * (v[i] / fmx));
                    if (i == 0) { line.moveTo(x, y); fill.moveTo(x, h); fill.lineTo(x, y); } else { line.lineTo(x, y); fill.lineTo(x, y); }
                    if (i == n - 1) fill.lineTo(x, h);
                }
                fill.close();
                Paint pf = new Paint(Paint.ANTI_ALIAS_FLAG);
                pf.setShader(new android.graphics.LinearGradient(0, 0, 0, h, 0x70F5C35A, 0x00F5C35A, android.graphics.Shader.TileMode.CLAMP));
                cv.drawPath(fill, pf);
                Paint pl = new Paint(Paint.ANTI_ALIAS_FLAG);
                pl.setColor(GOLD); pl.setStyle(Paint.Style.STROKE); pl.setStrokeWidth(dp(3));
                pl.setStrokeCap(Paint.Cap.ROUND); pl.setStrokeJoin(Paint.Join.ROUND);
                Paint pg = new Paint(pl); pg.setStrokeWidth(dp(8)); pg.setColor(0x33F5C35A);
                cv.drawPath(line, pg);
                cv.drawPath(line, pl);
                Paint pd = new Paint(Paint.ANTI_ALIAS_FLAG);
                pd.setColor(GOLD);
                float lx = w - pad;
                float ly = (float) (h - pad - (h - 2 * pad) * (v[n - 1] / fmx));
                cv.drawCircle(lx, ly, dp(5), pd);
            }
        };
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(110));
        lp.setMargins(0, dp(8), 0, 0);
        c.setLayoutParams(lp);
        // الرسم يُرسم من اليسار لليمين دائماً (التاريخ الأحدث في النهاية)
        c.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        return c;
    }

    protected void sxBuild() {
        final JSONObject d = sxData;
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(0, statusH() + dp(6), 0, 0);
        LinearLayout h = new LinearLayout(this);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setPadding(dp(16), dp(12), dp(16), dp(8));
        h.addView(backBtn(new Runnable() { @Override public void run() { if (sxDlg != null) sxDlg.dismiss(); } }));
        TextView ti = txt(L("إحصائياتي", "My stats"), GOLD, 18, true);
        ti.setPaddingRelative(dp(14), 0, 0, 0);
        h.addView(ti, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        p.addView(h);

        LinearLayout chips = new LinearLayout(this);
        chips.setPadding(dp(16), 0, dp(16), dp(8));
        final int[] ds = { 7, 30, 0 };
        String[] nm = { L("أسبوع", "Week"), L("شهر", "Month"), L("الكل", "All") };
        for (int i = 0; i < 3; i++) {
            final int dv = ds[i];
            boolean on = sxDays == dv;
            TextView c = txt(nm[i], on ? NAVY : MUTED, 14, true);
            c.setGravity(Gravity.CENTER);
            c.setPadding(dp(18), dp(8), dp(18), dp(8));
            c.setBackground(rbg(on ? GOLD : 0x00000000, on ? GOLD : 0xFF2A3258, 20));
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cl.setMarginEnd(dp(8));
            c.setLayoutParams(cl);
            c.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { sxDays = dv; sxLoad(); } });
            chips.addView(c);
        }
        p.addView(chips);

        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(16), dp(6), dp(16), navH() + dp(40));

        long rank = d.optLong("rank", 0);
        long fnew = d.optLong("foll_new"), fprev = d.optLong("foll_prev");
        long views = d.optLong("views"), vprev = d.optLong("views_prev");
        double sup = d.optDouble("sup_total"), sprev = d.optDouble("sup_prev");

        // بطاقة الترتيب (حلقة)
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(16), dp(14), dp(16), dp(14));
        top.setBackground(glassBg(22, 0xB3F5C35A));
        top.addView(sxRankRing(rank));
        LinearLayout tl = new LinearLayout(this);
        tl.setOrientation(LinearLayout.VERTICAL);
        tl.setPaddingRelative(dp(16), 0, 0, 0);
        tl.addView(txt(L("ترتيبك بين المشجعين", "Your rank among fans"), Color.WHITE, 16, true));
        tl.addView(txt(sxNum(d.optLong("followers")) + " " + L("متابِع", "followers"), MUTED, 13, false));
        if (views > vprev && sxDays > 0) {
            TextView vc = txt("\u25B2 " + sxNum(views - vprev) + " " + L("مشاهدات جديدة", "new views"), SX_GREEN, 12, true);
            vc.setPadding(dp(10), dp(3), dp(10), dp(3));
            vc.setBackground(rbg(0x2914F195, 0x8014F195, 12));
            LinearLayout.LayoutParams vl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            vl.topMargin = dp(8);
            tl.addView(vc, vl);
        }
        top.addView(tl, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.setMargins(0, 0, 0, dp(12));
        b.addView(top, tlp);

        // ثلاث بطاقات صغيرة
        LinearLayout mini = new LinearLayout(this);
        mini.addView(sxMini("\uD83D\uDC65", "\u200E+" + sxNum(fnew), L("متابعون جدد", "New followers"), GOLD));
        mini.addView(sxMini("\uD83C\uDF81", sxNum(sup), L("دعم وصلك", "Support"), GOLD));
        mini.addView(sxMini("\uD83D\uDD17", sxNum(d.optLong("ref_total")), L("دعوات نجحت", "Invites"), GOLD));
        b.addView(mini, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // رسم المشاهدات
        LinearLayout cc = sxCard();
        LinearLayout ch = sxHead("📈", L("المشاهدات يومياً", "Daily views"), sxNum(views), GOLD);
        cc.addView(ch);
        cc.addView(sxChart(d.optJSONArray("daily") == null ? new JSONArray() : d.optJSONArray("daily")));
        b.addView(cc);

        // التوقع + التعزيز (بطاقتان بنصف العرض)
        long pt = d.optLong("pred_total"), pok = d.optLong("pred_ok");
        LinearLayout half = new LinearLayout(this);
        half.addView(sxHalf("\uD83C\uDFAF", L("التوقع", "Predictions"), pt > 0 ? (Math.round(100.0 * pok / pt) + "%") : "\u2014", GOLD,
                pok + " " + L("صحيح من", "correct of") + " " + pt + "\n" + L("أطول سلسلة ", "Best streak ") + " " + d.optLong("pred_streak")));
        half.addView(sxHalf("\uD83D\uDE80", L("التعزيز", "Boost"), "\u200E" + sxNum(d.optLong("boost_n")) + "\u200E", SX_GREEN,
                L("منشور معزَّز", "Boosted posts") + "\n" + L("مشاهدة إضافية ", "Extra views ") + "\u200E+" + sxNum(d.optLong("boost_views")) + "\u200E\n" + L("نقطة صُرفت ", "Points spent ") + sxNum(d.optDouble("boost_spent"))));
        b.addView(half, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        JSONArray pl = d.optJSONArray("pred_last");
        if (pl != null && pl.length() > 0) {
            LinearLayout pc = sxCard();
            pc.addView(txt(L("آخر توقعاتك", "Your recent predictions"), MUTED, 12, true));
            LinearLayout dots = new LinearLayout(this);
            dots.setPadding(0, dp(6), 0, 0);
            for (int i = 0; i < pl.length(); i++) {
                dots.addView(txt("\u25CF ", "correct".equals(pl.optString(i)) ? SX_GREEN : SX_RED, 20, false));
            }
            pc.addView(dots);
            b.addView(pc);
        }

        // الدعوات
        long rt = d.optLong("ref_total");
        long goalN = rt < 3 ? 3 : rt < 10 ? 10 : rt < 50 ? 50 : rt < 100 ? 100 : rt < 1000 ? 1000 : 10000;
        LinearLayout rc = sxCard();
        rc.addView(sxHead("🔗", L("الدعوات", "Invites"), "\u200E" + rt + " / " + goalN + "\u200E", Color.WHITE));
        final long[] ms = { 3, 10, 50, 100, 1000, 10000 };
        final long cntF = rt;
        // شريط مرتبط بالمستويات: علامة متحركة بين نقاط المستويات وفوقها فقاعة ذهبية بالعدد
        View markerBar = new View(this) {
            final Paint pt = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onMeasure(int wSpec, int hSpec) {
                setMeasuredDimension(MeasureSpec.getSize(wSpec), dp(66));
            }
            @Override protected void onDraw(Canvas c) {
                int W = getWidth();
                boolean rtl = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
                float seg = W / (float) ms.length;
                float cy = dp(54);
                float x;
                if (cntF <= ms[0]) {
                    x = seg * 0.5f * (cntF / (float) ms[0]);
                } else if (cntF >= ms[ms.length - 1]) {
                    x = seg * (ms.length - 0.5f);
                } else {
                    x = seg * 0.5f;
                    for (int i = 0; i < ms.length - 1; i++) {
                        if (cntF <= ms[i + 1]) { x = seg * (0.5f + i) + seg * ((cntF - ms[i]) / (float) (ms[i + 1] - ms[i])); break; }
                    }
                }
                float px = rtl ? W - x : x;
                float pad = dp(9);
                float pk = Math.max(pad, Math.min(W - pad, px));
                // المسار
                pt.setStyle(Paint.Style.FILL);
                pt.setColor(0x26FFFFFF);
                c.drawRoundRect(new RectF(0, cy - dp(4), W, cy + dp(4)), dp(4), dp(4), pt);
                // الجزء المملوء من جهة البداية
                pt.setColor(GOLD);
                if (rtl) c.drawRoundRect(new RectF(pk, cy - dp(4), W, cy + dp(4)), dp(4), dp(4), pt);
                else c.drawRoundRect(new RectF(0, cy - dp(4), pk, cy + dp(4)), dp(4), dp(4), pt);
                // نقاط المستويات
                for (int i = 0; i < ms.length; i++) {
                    float tx = seg * (i + 0.5f);
                    if (rtl) tx = W - tx;
                    boolean on = cntF >= ms[i];
                    pt.setStyle(Paint.Style.FILL);
                    pt.setColor(on ? GOLD : 0xFF101A4A);
                    c.drawCircle(tx, cy, dp(7), pt);
                    if (!on) {
                        pt.setStyle(Paint.Style.STROKE);
                        pt.setStrokeWidth(dp(2));
                        pt.setColor(0xFF5A6090);
                        c.drawCircle(tx, cy, dp(6), pt);
                    }
                }
                // العلامة
                pt.setStyle(Paint.Style.FILL);
                pt.setColor(Color.WHITE);
                c.drawCircle(pk, cy, dp(8), pt);
                pt.setStyle(Paint.Style.STROKE);
                pt.setStrokeWidth(dp(3));
                pt.setColor(GOLD);
                c.drawCircle(pk, cy, dp(6), pt);
                // الفقاعة الذهبية بالعدد
                String s = String.valueOf(cntF);
                pt.setStyle(Paint.Style.FILL);
                pt.setTypeface(Typeface.DEFAULT_BOLD);
                pt.setTextSize(dp(15));
                pt.setTextAlign(Paint.Align.CENTER);
                float bw = pt.measureText(s) + dp(22);
                float bh = dp(28);
                float bl = Math.max(0, Math.min(W - bw, pk - bw / 2));
                pt.setColor(GOLD);
                c.drawRoundRect(new RectF(bl, 0, bl + bw, bh), dp(8), dp(8), pt);
                Path tri = new Path();
                tri.moveTo(pk - dp(6), bh - 1);
                tri.lineTo(pk + dp(6), bh - 1);
                tri.lineTo(pk, bh + dp(7));
                tri.close();
                c.drawPath(tri, pt);
                pt.setColor(0xFF0A1033);
                c.drawText(s, bl + bw / 2, bh / 2 + dp(5), pt);
            }
        };
        LinearLayout.LayoutParams mbl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(66));
        mbl.topMargin = dp(14);
        rc.addView(markerBar, mbl);
        String[] mn = { L("المشجع", "Fan"), L("المؤثر", "Influencer"), L("السفير", "Ambassador"), L("الأسطورة", "Legend"), L("النجم", "Star"), L("الإمبراطور", "Emperor") };
        int[] medalCol = { 0xFFCD7F32, 0xFFC0C8D8, GOLD, 0xFFA678FF, 0xFF4DD0E1, GOLD };
        int[] medalIc = { 25, 25, 25, 45, 51, 41 };
        LinearLayout tr = new LinearLayout(this);
        tr.setPadding(0, dp(8), 0, 0);
        for (int i = 0; i < ms.length; i++) {
            boolean done = rt >= ms[i];
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            FrameLayout medal = new FrameLayout(this);
            medal.setBackground(rbg(done ? (medalCol[i] & 0x00FFFFFF) | 0x33000000 : 0x14FFFFFF, done ? (medalCol[i] & 0x00FFFFFF) | 0xCC000000 : 0x40FFFFFF, 28));
            ImageView mi = new ImageView(this);
            mi.setImageDrawable(new Ic(medalIc[i], done ? medalCol[i] : 0x88FFFFFF, false, dp(20)));
            medal.addView(mi, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
            cell.addView(medal, new LinearLayout.LayoutParams(dp(40), dp(40)));
            TextView nmv = txt(mn[i], done ? SX_GREEN : Color.WHITE, 11, true);
            nmv.setGravity(Gravity.CENTER);
            nmv.setPadding(0, dp(4), 0, 0);
            cell.addView(nmv);
            TextView cv2 = txt(done ? ms[i] + " \u2713" : String.valueOf(ms[i]), done ? SX_GREEN : MUTED, 11, false);
            cv2.setGravity(Gravity.CENTER);
            cell.addView(cv2);
            tr.addView(cell, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        rc.addView(tr);
        JSONArray il = d.optJSONArray("inv_list");
        if (il != null && il.length() > 0) {
            TextView rh = txt(L("آخر من دعوتهم", "Recently invited"), Color.WHITE, 14, true);
            rh.setPadding(0, dp(14), 0, dp(4));
            rc.addView(rh);
            ScrollView invSv = new ScrollView(this);
            invSv.setVerticalScrollBarEnabled(false);
            invSv.setOverScrollMode(View.OVER_SCROLL_NEVER);
            invSv.setOnTouchListener(new View.OnTouchListener() { @Override public boolean onTouch(View v, android.view.MotionEvent ev) { v.getParent().requestDisallowInterceptTouchEvent(true); return false; } });
            LinearLayout invBox = new LinearLayout(this);
            invBox.setOrientation(LinearLayout.VERTICAL);
            for (int i = 0; i < il.length(); i++) {
                JSONObject o = il.optJSONObject(i);
                if (o == null) continue;
                String un = o.isNull("username") ? "" : o.optString("username", "");
                String ph = o.isNull("photo_url") ? "" : o.optString("photo_url", "");
                boolean ok = "rewarded".equals(o.optString("status", ""));
                LinearLayout row = new LinearLayout(this);
                row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, dp(6), 0, dp(6));
                FrameLayout av = new FrameLayout(this);
                av.setBackground(rbg(0xFF1B2766, 0, 18));
                if (ph.startsWith("http")) {
                    ImageView iv = new ImageView(this);
                    iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    loadImage(ph, iv);
                    av.addView(iv, new FrameLayout.LayoutParams(dp(36), dp(36)));
                } else {
                    TextView ini = txt(un.length() > 0 ? un.substring(0, 1).toUpperCase() : "?", GOLD, 15, true);
                    ini.setGravity(Gravity.CENTER);
                    av.addView(ini, new FrameLayout.LayoutParams(dp(36), dp(36)));
                }
                av.setOutlineProvider(new android.view.ViewOutlineProvider() { @Override public void getOutline(View v, android.graphics.Outline ol) { ol.setOval(0, 0, v.getWidth(), v.getHeight()); } });
                av.setClipToOutline(true);
                LinearLayout.LayoutParams avl = new LinearLayout.LayoutParams(dp(36), dp(36));
                avl.setMarginEnd(dp(10));
                row.addView(av, avl);
                TextView nmT = txt("@" + (un.length() > 0 ? un : "\u2014"), Color.WHITE, 14, false);
                nmT.setTextDirection(View.TEXT_DIRECTION_LTR);
                nmT.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                nmT.setSingleLine(true);
                nmT.setEllipsize(android.text.TextUtils.TruncateAt.END);
                row.addView(nmT, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView st = txt(ok ? T("مؤكَّدة") : T("قيد التأكيد"), ok ? SX_GREEN : MUTED, 12, false);
                st.setPaddingRelative(dp(8), 0, 0, 0);
                row.addView(st);
                invBox.addView(row);
            }
            invSv.addView(invBox);
            rc.addView(invSv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, il.length() > 5 ? dp(264) : ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            JSONArray rl = d.optJSONArray("ref_list");
            if (rl != null && rl.length() > 0) {
                TextView rh = txt(L("آخر من دعوتهم", "Recently invited"), Color.WHITE, 14, true);
                rh.setPadding(0, dp(14), 0, 0);
                rc.addView(rh);
                for (int i = 0; i < rl.length(); i++) {
                    JSONObject o = rl.optJSONObject(i);
                    if (o == null) continue;
                    TextView rr = txt("\u2022 " + o.optString("name", ""), MUTED, 14, false);
                    rr.setPadding(0, dp(6), 0, 0);
                    rc.addView(rr);
                }
            }
        }
        rc.addView(txt("\uD83D\uDD17  " + L("ادعُ صديقاً", "Invite a friend"), GOLD, 14, true));
        ((TextView) rc.getChildAt(rc.getChildCount() - 1)).setPadding(0, dp(14), 0, 0);
        rc.getChildAt(rc.getChildCount() - 1).setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            try { Intent i = new Intent(Intent.ACTION_SEND); i.setType("text/plain"); i.putExtra(Intent.EXTRA_TEXT, "ZELO Sport\n" + referralLink()); startActivity(Intent.createChooser(i, L("مشاركة", "Share"))); } catch (Exception ignore) {}
        } });
        b.addView(rc);

        // الداعمون
        JSONArray ts = d.optJSONArray("top_sup");
        LinearLayout sc2 = sxCard();
        sc2.addView(sxHead("🎁", L("الداعمون", "Supporters"), sxNum(d.optDouble("sup_all")), GOLD));
        if (ts != null && ts.length() > 0) {
            int[] medalC = { GOLD, 0xFFC0C8D8, 0xFFCD7F32 };
            for (int i = 0; i < ts.length(); i++) {
                JSONObject o = ts.optJSONObject(i);
                if (o == null) continue;
                LinearLayout r = new LinearLayout(this);
                r.setGravity(Gravity.CENTER_VERTICAL);
                r.setPadding(0, dp(10), 0, 0);
                TextView mnum = txt(String.valueOf(i + 1), medalC[Math.min(i, 2)], 16, true);
                mnum.setGravity(Gravity.CENTER);
                mnum.setBackground(rbg((medalC[Math.min(i, 2)] & 0x00FFFFFF) | 0x26000000, (medalC[Math.min(i, 2)] & 0x00FFFFFF) | 0x99000000, 14));
                LinearLayout.LayoutParams mnl = new LinearLayout.LayoutParams(dp(28), dp(28));
                mnl.setMarginEnd(dp(10));
                r.addView(mnum, mnl);
                TextView nmT = txt(o.optString("name", ""), Color.WHITE, 15, true);
                nmT.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
                nmT.setGravity(Gravity.START);
                nmT.setSingleLine(true);
                nmT.setEllipsize(android.text.TextUtils.TruncateAt.END);
                r.addView(nmT, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView amT = txt(sxNum(o.optDouble("amt")), GOLD, 15, true);
                amT.setPaddingRelative(dp(12), 0, 0, 0);
                r.addView(amT);
                sc2.addView(r);
            }
            sc2.addView(txt(L("داعمك الأول: ", "Top supporter: ") + ts.optJSONObject(0).optString("name", "") + "  ·  " + d.optLong("sup_people") + " " + L("داعم", "supporters"), MUTED, 13, false));
        } else {
            sc2.addView(txt(L("لم يصلك دعم بعد", "No support yet"), MUTED, 13, false));
        }
        b.addView(sc2);

        // أفضل منشور
        JSONObject best = d.optJSONObject("best");
        if (best != null) {
            LinearLayout bp = sxCard();
            bp.addView(sxHead("🏆", L("أفضل منشور", "Best post"), sxNum(best.optLong("views")) + " " + L("مشاهدة", "views"), Color.WHITE));
            TextView bc2 = txt(best.optString("content", ""), MUTED, 14, false);
            bc2.setPadding(0, dp(8), 0, dp(8));
            bp.addView(bc2);
            bp.addView(txt("♥ " + best.optLong("likes") + "   ↻ " + best.optLong("reposts") + "   " + L("دعم ", "Support ") + sxNum(best.optDouble("support")), Color.WHITE, 14, true));
            b.addView(bp);
        }

        // مشاركة
        TextView sh = txt(L("شارك إحصائياتي", "Share my stats"), NAVY, 16, true);
        sh.setCompoundDrawablePadding(dp(10));
        sh.setCompoundDrawablesRelativeWithIntrinsicBounds(new Ic(5, NAVY, false, dp(22)), null, null, null);
        sh.setGravity(Gravity.CENTER);
        GradientDrawable sg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] { GOLD, 0xFFFDE9A8 });
        sg.setCornerRadius(dp(24));
        sh.setBackground(sg);
        sh.setPadding(0, dp(14), 0, dp(14));
        sh.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { sxShare(); } });
        b.addView(sh, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView s = new ScrollView(this);
        s.addView(b);
        p.addView(s, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        sxRoot.removeAllViews();
        sxRoot.addView(p, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    protected void sxShare() {
        final JSONObject d = sxData;
        toast(L("جارٍ تجهيز البطاقة...", "Preparing card..."));
        pool.execute(new Runnable() { @Override public void run() {
            try {
                Bitmap ball = fetchBitmap("https://raw.githubusercontent.com/zelospor-f/zelo-/main/zelo-coin.png");
                Bitmap crest = null, avatar = null;
                String nick = uname == null ? "" : uname, handle = "";
                try {
                    JSONObject pj = pjson != null && pjson.length() > 0 ? new JSONObject(pjson) : new JSONObject();
                    String n1 = pj.optString("nickname", "");
                    if (n1.length() > 0) nick = n1;
                    handle = pj.optString("username", "");
                    String cid = pj.optString("badgeClub", "");
                    if (cid.length() == 0) { JSONArray sc = pj.optJSONArray("selected_clubs"); if (sc != null && sc.length() > 0) cid = sc.optString(0, ""); }
                    String cu = cid.length() > 0 ? ClubsData.logo(cid) : "";
                    if (cu.startsWith("http")) crest = fetchBitmap(cu);
                    String au = pj.optString("photoUrl", "");
                    if (!isImg(au) && isImg(uavatar)) au = uavatar;
                    if (isImg(au)) avatar = fetchBitmap(au);
                } catch (Exception ignore) {}
                Bitmap bmp = sxDrawCard(d, ball, crest, avatar, nick, handle);
                java.io.File f = new java.io.File(getCacheDir(), "zelo_season.png");
                java.io.FileOutputStream fo = new java.io.FileOutputStream(f);
                bmp.compress(Bitmap.CompressFormat.PNG, 100, fo);
                fo.close();
                final java.io.File ff = f;
                runOnUiThread(new Runnable() { @Override public void run() { shareImageFile(ff); } });
            } catch (Exception e) {
                runOnUiThread(new Runnable() { @Override public void run() { toast(L("تعذّر إنشاء البطاقة", "Could not create card")); } });
            }
        } });
    }

    protected Bitmap sxDrawCard(JSONObject d, Bitmap ball, Bitmap crest, Bitmap avatar, String nick, String handle) {
        int W = 1080, H = 1920;
        final int BG = 0xFF0A0F2E;
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        c.drawColor(BG);
        // شعار النادي كبيراً في الأعلى ويتلاشى
        Bitmap big = crest != null ? crest : ball;
        if (big != null) {
            Paint cp = new Paint(Paint.ANTI_ALIAS_FLAG);
            cp.setAlpha(crest != null ? 70 : 40);
            float bw = big.getWidth(), bh = big.getHeight();
            float sc = Math.min(900f / bw, 900f / bh);
            float dw = bw * sc, dh = bh * sc;
            c.drawBitmap(big, null, new RectF(W / 2f - dw / 2f, 40, W / 2f + dw / 2f, 40 + dh), cp);
        }
        p.setShader(new android.graphics.LinearGradient(0, 380, 0, 960, 0x000A0F2E, BG, android.graphics.Shader.TileMode.CLAMP));
        c.drawRect(0, 380, W, 960, p);
        p.setShader(null);
        // توهجات
        p.setShader(new android.graphics.RadialGradient(930, 120, 900, 0x663C78FF, 0x003C78FF, android.graphics.Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, p);
        p.setShader(new android.graphics.RadialGradient(0, 960, 800, 0x3A9650FF, 0x009650FF, android.graphics.Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, p);
        p.setShader(new android.graphics.RadialGradient(W / 2f, H + 80, 1000, 0x55F5C35A, 0x00F5C35A, android.graphics.Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, p);
        p.setShader(null);
        p.setTypeface(Typeface.DEFAULT_BOLD);

        // الشعار
        p.setTextAlign(Paint.Align.LEFT);
        p.setTextSize(64);
        String z1 = "ZELO ", z2 = "Sport";
        float w1 = p.measureText(z1), w2 = p.measureText(z2);
        float zx = (W - (w1 + w2)) / 2f;
        p.setColor(Color.WHITE); c.drawText(z1, zx, 150, p);
        p.setColor(GOLD); c.drawText(z2, zx + w1, 150, p);
        p.setTextAlign(Paint.Align.CENTER);

        // الصورة الشخصية
        float ax = W / 2f, ay = 340, ar = 78;
        Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG);
        halo.setColor(0x24F5C35A);
        c.drawCircle(ax, ay, ar + 22, halo);
        Paint disc = new Paint(Paint.ANTI_ALIAS_FLAG);
        disc.setColor(0xFF141C5C);
        c.drawCircle(ax, ay, ar, disc);
        if (avatar != null) {
            Bitmap sq = Bitmap.createScaledBitmap(avatar, (int) (ar * 2), (int) (ar * 2), true);
            Bitmap rd = Bitmap.createBitmap(sq.getWidth(), sq.getHeight(), Bitmap.Config.ARGB_8888);
            Canvas rc2 = new Canvas(rd);
            Paint rp2 = new Paint(Paint.ANTI_ALIAS_FLAG);
            rc2.drawCircle(ar, ar, ar, rp2);
            rp2.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN));
            rc2.drawBitmap(sq, 0, 0, rp2);
            c.drawBitmap(rd, ax - ar, ay - ar, p);
        } else {
            p.setColor(GOLD); p.setTextSize(86);
            String lt = nick != null && nick.length() > 0 ? nick.substring(0, 1).toUpperCase() : "?";
            c.drawText(lt, ax, ay + 30, p);
        }
        Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        ring.setStyle(Paint.Style.STROKE); ring.setStrokeWidth(6); ring.setColor(GOLD);
        c.drawCircle(ax, ay, ar, ring);
        p.setColor(Color.WHITE); p.setTextSize(62);
        c.drawText(nick == null ? "" : nick, W / 2f, 500, p);
        String per = sxDays == 7 ? L("هذا الأسبوع", "this week") : sxDays == 30 ? L("آخر 30 يوماً", "last 30 days") : L("كل الوقت", "all time");
        p.setColor(0xFF9AA6D8); p.setTextSize(36);
        c.drawText((handle != null && handle.length() > 0 ? "@" + handle + "  ·  " : "") + L("إحصائيات ", "Stats ") + per, W / 2f, 560, p);

        // الترتيب
        p.setColor(0xFF9AA6D8); p.setTextSize(44);
        c.drawText(L("ترتيبك بين المشجعين", "Your fan rank"), W / 2f, 700, p);
        p.setColor(GOLD); p.setTextSize(290);
        c.drawText("#" + d.optLong("rank"), W / 2f, 960, p);

        // شريط الإحصائيات
        long pt = d.optLong("pred_total"), pok = d.optLong("pred_ok");
        RectF sb = new RectF(70, 1060, 1010, 1290);
        Paint gp = new Paint(Paint.ANTI_ALIAS_FLAG);
        gp.setShader(new android.graphics.LinearGradient(sb.left, sb.top, sb.right, sb.bottom, 0x38FFFFFF, 0x0DFFFFFF, android.graphics.Shader.TileMode.CLAMP));
        c.drawRoundRect(sb, 44, 44, gp);
        Paint gs = new Paint(Paint.ANTI_ALIAS_FLAG);
        gs.setStyle(Paint.Style.STROKE); gs.setStrokeWidth(3); gs.setColor(0x47FFFFFF);
        c.drawRoundRect(sb, 44, 44, gs);
        String[] sv = { pt > 0 ? (Math.round(100.0 * pok / pt) + "%") : "—", sxNum(d.optLong("views")), sxNum(d.optDouble("sup_total")), sxNum(d.optLong("followers")) };
        String[] sl = { L("دقة التوقع", "Accuracy"), L("مشاهدات", "Views"), L("دعم وصلك", "Support"), L("متابِعون", "Followers") };
        int[] st = { 7, 3, 36, 10 };
        for (int i = 0; i < 4; i++) {
            float cx2 = 70 + 940f / 8f + i * 940f / 4f;
            Ic ic = new Ic(st[i], GOLD, false, 48);
            ic.setBounds((int) cx2 - 24, 1086, (int) cx2 + 24, 1134);
            ic.draw(c);
            p.setColor(Color.WHITE); p.setTextSize(64);
            c.drawText(sv[i], cx2, 1210, p);
            p.setColor(0xFF9AA6D8); p.setTextSize(30);
            c.drawText(sl[i], cx2, 1260, p);
            if (i < 3) {
                Paint dv = new Paint(Paint.ANTI_ALIAS_FLAG);
                dv.setColor(0x26FFFFFF); dv.setStrokeWidth(2);
                float lx = 70 + (i + 1) * 940f / 4f;
                c.drawLine(lx, 1100, lx, 1250, dv);
            }
        }

        // رسم المشاهدات اليومية
        RectF cb = new RectF(70, 1330, 1010, 1660);
        c.drawRoundRect(cb, 44, 44, gp);
        c.drawRoundRect(cb, 44, 44, gs);
        p.setTextAlign(Paint.Align.RIGHT);
        p.setColor(Color.WHITE); p.setTextSize(38);
        c.drawText(L("المشاهدات يومياً", "Daily views"), 1010 - 34, 1394, p);
        p.setTextAlign(Paint.Align.LEFT);
        p.setColor(0xFF9AA6D8); p.setTextSize(30);
        c.drawText(L("آخر 7 أيام", "Last 7 days"), 70 + 34, 1394, p);
        p.setTextAlign(Paint.Align.CENTER);
        JSONArray da = d.optJSONArray("daily");
        if (da != null && da.length() > 1) {
            int n = da.length();
            double mx = 1;
            for (int i = 0; i < n; i++) mx = Math.max(mx, da.optDouble(i, 0));
            float l0 = 70 + 50, r0 = 1010 - 50, t0 = 1430, b0 = 1630;
            Path line = new Path(), fill = new Path();
            float lx2 = 0, ly2 = 0;
            for (int i = 0; i < n; i++) {
                float x = l0 + (r0 - l0) * i / (n - 1f);
                float y = (float) (b0 - (b0 - t0) * (da.optDouble(i, 0) / mx));
                if (i == 0) { line.moveTo(x, y); fill.moveTo(x, b0); fill.lineTo(x, y); } else { line.lineTo(x, y); fill.lineTo(x, y); }
                if (i == n - 1) { fill.lineTo(x, b0); lx2 = x; ly2 = y; }
            }
            fill.close();
            Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
            fp.setShader(new android.graphics.LinearGradient(0, t0, 0, b0, 0x66F5C35A, 0x00F5C35A, android.graphics.Shader.TileMode.CLAMP));
            c.drawPath(fill, fp);
            Paint lp2 = new Paint(Paint.ANTI_ALIAS_FLAG);
            lp2.setStyle(Paint.Style.STROKE); lp2.setStrokeWidth(14); lp2.setColor(0x44F5C35A);
            lp2.setStrokeCap(Paint.Cap.ROUND); lp2.setStrokeJoin(Paint.Join.ROUND);
            c.drawPath(line, lp2);
            lp2.setStrokeWidth(7); lp2.setColor(GOLD);
            c.drawPath(line, lp2);
            Paint dp2 = new Paint(Paint.ANTI_ALIAS_FLAG);
            dp2.setColor(GOLD);
            c.drawCircle(lx2, ly2, 12, dp2);
        }

        // زر التحميل
        Paint bp2 = new Paint(Paint.ANTI_ALIAS_FLAG);
        bp2.setShader(new android.graphics.LinearGradient(70, 0, 1010, 0, GOLD, 0xFFFDE9A8, android.graphics.Shader.TileMode.CLAMP));
        c.drawRoundRect(new RectF(70, 1700, 1010, 1824), 62, 62, bp2);
        p.setColor(NAVY); p.setTextSize(52);
        c.drawText(L("حمّل ZELO Sport وتحدّاني", "Download ZELO Sport & challenge me"), W / 2f, 1778, p);
        p.setColor(0xFF9AA6D8); p.setTextSize(34);
        c.drawText("zelosport.net", W / 2f, 1876, p);
        return bmp;
    }

    // ===== برنامج المبدعين / مكافآت المحتوى الأصلي =====
    protected Dialog crDlg;
    protected LinearLayout crBody;
    protected void crOpenWallet() {}
    protected double crSupVal = -1;
    protected double crRateVal = 200;

    protected void openCreator() {
        if (uid == null) return;
        if (crDlg != null) { try { crDlg.dismiss(); } catch (Exception ignore) {} }
        crDlg = sheetDialog(true);
        crDlg.getWindow().setBackgroundDrawable(new ColorDrawable(NAVY));
        lbDirection(crDlg);
        FrameLayout root = new FrameLayout(this);
        crDlg.setContentView(root);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, statusH(), 0, 0);
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(8), dp(8), dp(16), dp(8));
        top.addView(backBtn(new Runnable() { @Override public void run() { if (crDlg != null) crDlg.dismiss(); } }));
        TextView tt = txt(L("مكافآت المحتوى الأصلي", "Original content rewards"), Color.WHITE, 18, true);
        tt.setPadding(dp(12), 0, dp(12), 0);
        top.addView(tt, new LinearLayout.LayoutParams(0, -2, 1f));
        col.addView(top, new LinearLayout.LayoutParams(-1, -2));
        ScrollView sv = new ScrollView(this);
        crBody = new LinearLayout(this);
        crBody.setOrientation(LinearLayout.VERTICAL);
        crBody.setPadding(dp(16), dp(8), dp(16), dp(40) + navH());
        sv.addView(crBody, new ViewGroup.LayoutParams(-1, -2));
        col.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
        crDlg.setOnDismissListener(new DialogInterface.OnDismissListener() { @Override public void onDismiss(DialogInterface d) { crDlg = null; } });
        crDlg.show();
        crLoad();
    }

    protected void crLoad() {
        crBody.removeAllViews();
        TextView ld = txt(L("جارٍ التحميل...", "Loading..."), MUTED, 15, false);
        ld.setGravity(Gravity.CENTER);
        ld.setPadding(0, dp(60), 0, 0);
        crBody.addView(ld);
        pool.execute(new Runnable() { @Override public void run() {
            JSONObject o = null;
            try { o = new JSONObject(rpc("creator_status", "{}")); } catch (Exception ignore) {}
            crSupVal = -1;
            try { crSupVal = new JSONObject(rpc("my_stats", "{\"p_days\":30}")).optDouble("sup_total", 0); } catch (Exception ignore) {}
            try { JSONArray rc = new JSONArray(get("usdt_withdraw_config?select=diamonds_per_usdt&limit=1")); if (rc.length() > 0) crRateVal = Math.max(1, rc.getJSONObject(0).optDouble("diamonds_per_usdt", 200)); } catch (Exception ignore) {}
            final JSONObject fo = o;
            runOnUiThread(new Runnable() { @Override public void run() {
                if (crDlg == null) return;
                if (fo == null || fo.optJSONObject("check") == null) {
                    crBody.removeAllViews();
                    TextView e = txt(L("تعذّر التحميل، اضغط للمحاولة", "Could not load, tap to retry"), MUTED, 15, false);
                    e.setGravity(Gravity.CENTER);
                    e.setPadding(0, dp(60), 0, 0);
                    e.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { crLoad(); } });
                    crBody.addView(e);
                    return;
                }
                crBuild(fo);
            } });
        } });
    }

    protected String crN(double v) { return "‎" + String.format(java.util.Locale.US, "%,d", Math.round(v)); }
    protected String crUsd(double v) { return "‎$" + String.format(java.util.Locale.US, "%.2f", v); }

    protected View crReq(boolean ok, String label, String val, double frac, boolean bar, String note) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(0, dp(8), 0, dp(8));
        LinearLayout h = new LinearLayout(this);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.addView(txt(ok ? "✅  " : "❌  ", Color.WHITE, 16, false));
        h.addView(txt(label, Color.WHITE, 15, true), new LinearLayout.LayoutParams(0, -2, 1f));
        h.addView(txt(val, ok ? SX_GREEN : GOLD, 14, true));
        r.addView(h);
        if (bar) r.addView(sxBar(frac));
        if (note != null) r.addView(txt(note, MUTED, 12, false));
        return r;
    }


    // ---- تصميم زجاجي لشروط البرنامج (حلقة تقدم + بطاقات بعمودين) ----
    protected View crRing(final int done, final int total) {
        final float stroke = dp(7);
        View v = new View(this) {
            @Override protected void onDraw(Canvas cv) {
                float w = getWidth(), h = getHeight();
                float r = Math.min(w, h) / 2f - stroke;
                RectF rc = new RectF(w / 2f - r, h / 2f - r, w / 2f + r, h / 2f + r);
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(stroke);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setColor(0x24FFFFFF);
                cv.drawArc(rc, 0, 360, false, p);
                if (done > 0) {
                    p.setColor(done >= total ? SX_GREEN : GOLD);
                    cv.drawArc(rc, -90, 360f * done / Math.max(1, total), false, p);
                }
                Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
                t.setColor(done >= total ? SX_GREEN : GOLD);
                t.setTextAlign(Paint.Align.CENTER);
                t.setTextSize(dp(18));
                t.setFakeBoldText(true);
                cv.drawText(done + "/" + total, w / 2f, h / 2f + dp(6), t);
            }
        };
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(76), dp(76)));
        return v;
    }

    protected View crTile(boolean ok, String icon, String label, String val, double frac, boolean bar, String note, boolean action, View.OnClickListener click) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(glassBg(20, ok ? 0x9914F195 : 0x47FFFFFF));
        c.setPadding(dp(14), dp(14), dp(14), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dp(5), dp(5), dp(5), dp(5));
        c.setLayoutParams(lp);
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView ic = txt(icon, Color.WHITE, 18, false);
        ic.setGravity(Gravity.CENTER);
        ic.setBackground(rbg(ok ? 0x2914F195 : 0x29F5C35A, ok ? 0x8014F195 : 0x66F5C35A, 14));
        top.addView(ic, new LinearLayout.LayoutParams(dp(40), dp(40)));
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        String st = ok ? L("مكتمل", "Done") : (action ? L("مطلوب", "Required") : L("قيد الإنجاز", "In progress"));
        TextView chip = txt(st, ok ? SX_GREEN : (action ? GOLD : 0xCCFFFFFF), 11, true);
        chip.setPadding(dp(8), dp(2), dp(8), dp(2));
        chip.setBackground(rbg(ok ? 0x2914F195 : (action ? 0x26F5C35A : 0x1AFFFFFF), ok ? 0x8014F195 : (action ? 0x80F5C35A : 0x40FFFFFF), 10));
        top.addView(chip);
        c.addView(top);
        TextView lb = txt(label, Color.WHITE, 14, true);
        lb.setPadding(0, dp(10), 0, 0);
        c.addView(lb);
        if (ok) {
            c.addView(txt("\u2713", SX_GREEN, 26, true));
        } else if (action) {
            TextView b = txt(L("+ إضافة", "+ Add"), 0xFF1A1200, 13, true);
            b.setGravity(Gravity.CENTER);
            b.setPadding(dp(14), dp(7), dp(14), dp(7));
            b.setBackground(rbg(GOLD, 0x00000000, 16));
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bl.topMargin = dp(10);
            c.addView(b, bl);
        } else {
            c.addView(txt(val, GOLD, 24, true));
            if (bar) c.addView(sxBar(frac));
        }
        if (note != null) {
            TextView n = txt(note, MUTED, 11, false);
            n.setPadding(0, dp(4), 0, 0);
            c.addView(n);
        }
        if (click != null) c.setOnClickListener(click);
        return c;
    }

    protected LinearLayout crPair(View a, View b) {
        LinearLayout r = new LinearLayout(this);
        r.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        r.addView(a);
        if (b != null) r.addView(b);
        else { View sp = new View(this); LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, 1, 1f); l.setMargins(dp(5), 0, dp(5), 0); r.addView(sp, l); }
        return r;
    }

    protected void crBuild(final JSONObject d) {
        crBody.removeAllViews();
        JSONObject c = d.optJSONObject("check");
        boolean elig = c.optBoolean("eligible");
        // الحالة
        LinearLayout hero = sxCard();
        hero.setGravity(Gravity.CENTER_HORIZONTAL);
        int crDone = (c.optBoolean("age_ok") ? 1 : 0) + (c.optBoolean("days_ok") ? 1 : 0) + (c.optBoolean("vf_ok") ? 1 : 0) + (c.optBoolean("views_ok") ? 1 : 0) + (c.optBoolean("wallet_ok") ? 1 : 0);
        if (elig) {
            hero.addView(txt("💰", Color.WHITE, 36, false));
            hero.addView(txt(L("أنت ضمن البرنامج ✓", "You are in the program ✓"), SX_GREEN, 17, true));
            hero.addView(txt(L("أرباحك التقديرية هذا الشهر", "Your estimated earnings this month"), MUTED, 13, false));
            hero.addView(txt(crUsd(d.optDouble("est", 0)), GOLD, 34, true));
        } else {
            hero.setBackground(rbg(0x1FF5C35A, 0x73F5C35A, 22));
            LinearLayout hrow = new LinearLayout(this);
            hrow.setGravity(Gravity.CENTER_VERTICAL);
            hrow.addView(crRing(crDone, 5));
            LinearLayout htx = new LinearLayout(this);
            htx.setOrientation(LinearLayout.VERTICAL);
            htx.setPadding(dp(14), 0, dp(14), 0);
            htx.addView(txt(L("لم تتأهل بعد", "Not eligible yet"), GOLD, 20, true));
            htx.addView(txt(L("أكمل الشروط الخمسة للانضمام إلى مكافآت المحتوى الأصلي", "Complete the five requirements to join original content rewards"), 0xCCFFFFFF, 13, false));
            hrow.addView(htx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            hero.addView(hrow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        crBody.addView(hero);
        // دعم المشجعين (يعمل لكل المستخدمين دون تأهل)
        if (crSupVal >= 0) {
            LinearLayout sup = sxCard();
            sup.addView(sxHead("🎁", L("دعم المشجعين (آخر 30 يوماً)", "Fan support (last 30 days)"), crN(crSupVal) + L(" كورة", " Kora"), GOLD));
            sup.addView(txt(L("يعادل تقريباً ", "About ") + crUsd(crSupVal / crRateVal) + " USDT", MUTED, 13, false));
            TextView sl = txt(L("تفاصيل الداعمين في إحصائياتي ›", "Supporter details in My stats ›"), GOLD, 13, true);
            sl.setPadding(0, dp(8), 0, 0);
            sl.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openStats(); } });
            sup.addView(sl);
            crBody.addView(sup);
        }
        // الشروط (بطاقات زجاجية بعمودين)
        TextView rqt = txt(L("الشروط", "Requirements"), Color.WHITE, 16, true);
        rqt.setPadding(dp(6), dp(2), dp(6), dp(6));
        crBody.addView(rqt);
        double vfReq = c.optDouble("vf_req", 500), vwReq = c.optDouble("views_req", 20000);
        double vf = c.optDouble("vf", 0), vw = c.optDouble("views", 0);
        boolean wOk = c.optBoolean("wallet_ok");
        View tAge = crTile(c.optBoolean("age_ok"), "🎂", L("العمر ", "Age ") + crN(c.optDouble("age_req", 18)) + L(" فأكثر", "+"), crN(c.optDouble("age", 0)), 0, false, null, false, null);
        View tDays = crTile(c.optBoolean("days_ok"), "📅", L("مدة الحساب (يوم)", "Account age (days)"), crN(c.optDouble("days", 0)) + " / " + crN(c.optDouble("days_req", 30)), c.optDouble("days", 0) / Math.max(1, c.optDouble("days_req", 30)), true, null, false, null);
        View tVf = crTile(c.optBoolean("vf_ok"), "👥", L("متابعون موثّقون", "Verified followers"), crN(vf) + " / " + crN(vfReq), vf / Math.max(1, vfReq), true,
            L("المتابع الموثّق = مشترك باشتراك فعّال", "Verified follower = active subscriber"), false, null);
        View tVw = crTile(c.optBoolean("views_ok"), "👀", L("مشاهدات آخر 90 يوماً", "Views, last 90 days"), crN(vw) + " / " + crN(vwReq), vw / Math.max(1, vwReq), true,
            L("لا يشمل الردود ولا مشاهداتك", "Excludes replies and your own views"), false, null);
        View tWl = crTile(wOk, "👛", L("عنوان السحب", "Withdrawal address"), "", 0, false, null, !wOk,
            wOk ? null : new View.OnClickListener() { @Override public void onClick(View v) { crOpenWallet(); } });
        crBody.addView(crPair(tAge, tDays));
        crBody.addView(crPair(tVf, tVw));
        crBody.addView(crPair(tWl, null));
        if (!elig && !wOk) {
            LinearLayout tip = new LinearLayout(this);
            tip.setGravity(Gravity.CENTER_VERTICAL);
            tip.setBackground(rbg(0x24508CFF, 0x66789CFF, 16));
            tip.setPadding(dp(14), dp(12), dp(14), dp(12));
            tip.addView(txt(L("أسهل خطوة الآن: أضف عنوان السحب لتصبح ", "Easiest step now: add a withdrawal address to reach ") + (crDone + 1) + L(" من 5.", " of 5."), 0xDDFFFFFF, 13, false));
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tl.setMargins(dp(5), dp(8), dp(5), dp(12));
            tip.setLayoutParams(tl);
            tip.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { crOpenWallet(); } });
            crBody.addView(tip);
        }
        if (elig) {
            JSONObject p = d.optJSONObject("pts");
            LinearLayout pc = sxCard();
            pc.addView(sxHead("📈", L("نقاط هذا الشهر", "This month's points"), crN(p == null ? 0 : p.optDouble("points")), GOLD));
            if (p != null) {
                pc.addView(txt(L("مشاهدات: ", "Views: ") + crN(p.optDouble("views")) + "   " + L("متابعون: ", "Follows: ") + crN(p.optDouble("follows")), MUTED, 13, false));
                pc.addView(txt(L("إعادة نشر: ", "Reposts: ") + crN(p.optDouble("reposts")) + "   " + L("إعجابات: ", "Likes: ") + crN(p.optDouble("likes")), MUTED, 13, false));
            }
            pc.addView(txt(L("ترتيبك: ", "Rank: ") + crN(d.optDouble("rank", 1)) + (d.isNull("pool") ? "" : "   " + L("مجموع الجائزة: ", "Pool: ") + crUsd(d.optDouble("pool"))), MUTED, 13, false));
            crBody.addView(pc);
            JSONArray h = d.optJSONArray("history");
            if (h != null && h.length() > 0) {
                LinearLayout hc = sxCard();
                hc.addView(txt(L("السجل", "History"), Color.WHITE, 16, true));
                for (int i = 0; i < h.length(); i++) {
                    JSONObject it = h.optJSONObject(i);
                    if (it == null) continue;
                    String st = it.optString("status");
                    String sl = "paid".equals(st) ? L("أُضيف للمحفظة", "Added to wallet") : "requested".equals(st) ? L("قيد الدفع", "Pending") : L("متراكم", "Accrued");
                    LinearLayout row = new LinearLayout(this);
                    row.setPadding(0, dp(6), 0, dp(6));
                    String m = it.optString("month");
                    row.addView(txt(m.length() >= 7 ? m.substring(0, 7) : m, Color.WHITE, 14, false), new LinearLayout.LayoutParams(0, -2, 1f));
                    row.addView(txt(sl + "  ", MUTED, 13, false));
                    row.addView(txt(crUsd(it.optDouble("amount_usd")), GOLD, 14, true));
                    hc.addView(row);
                }
                crBody.addView(hc);
            }
        }
        // كيف يعمل
        LinearLayout how = sxCard();
        how.addView(txt(L("كيف يعمل البرنامج؟", "How it works"), Color.WHITE, 16, true));
        TextView ht = txt(L("تُوزَّع نسبة من صافي إيرادات الاشتراكات كل شهر على المبدعين المؤهلين بحسب تفاعل الناس مع محتواهم الأصلي (مشاهدات، متابعون جدد، إعادة نشر، إعجابات). لا تُحتسب تفاعلاتك مع نفسك. الأرباح تقديرية وتتأكد بعد إغلاق الشهر ومراجعة الإدارة.",
            "A share of net subscription revenue is distributed monthly to eligible creators based on engagement with their original content. Self-interactions don't count. Estimates are confirmed after the month closes and admin review."), MUTED, 13, false);
        ht.setLineSpacing(dp(3), 1f);
        how.addView(ht);
        crBody.addView(how);
        // الأرباح تُضاف تلقائياً إلى المحفظة أول كل شهر
        LinearLayout au = sxCard();
        au.addView(txt(L("الدفع تلقائي", "Automatic payout"), Color.WHITE, 16, true));
        TextView at = txt(L("تُضاف أرباح الشهر تلقائياً إلى محفظتك (كورة) في أول الشهر التالي، وتسحبها من المحفظة بشروط السحب المعتادة.",
            "Your monthly earnings are added to your wallet (coins) on the 1st of next month, and you withdraw from the wallet under the usual rules."), MUTED, 13, false);
        at.setLineSpacing(dp(3), 1f);
        au.addView(at);
        crBody.addView(au);
        TextView btn = txt(L("فتح المحفظة", "Open wallet"), 0xFF1A1200, 15, true);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(0, dp(14), 0, dp(14));
        btn.setBackground(rbg(GOLD, 0x00000000, 24));
        btn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { crOpenWallet(); } });
        crBody.addView(btn, new LinearLayout.LayoutParams(-1, -2));
    }

    // ================= صفحة «إحصائيات التعزيز» =================
    protected Dialog bsDlg;

    @Override
    protected void openBoostStats() {
        if (uid == null) return;
        bsDlg = sheetDialog(true);
        bsDlg.getWindow().setBackgroundDrawable(new ColorDrawable(NAVY));
        lbDirection(bsDlg);
        FrameLayout root = new FrameLayout(this);
        bsDlg.setContentView(root);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, statusH(), 0, 0);
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(8), dp(8), dp(16), dp(8));
        top.addView(backBtn(new Runnable() { @Override public void run() { if (bsDlg != null) bsDlg.dismiss(); } }));
        TextView ti = tv(Color.WHITE, 18, true);
        ti.setText("⚡ " + L("إحصائيات التعزيز", "Boost stats"));
        ti.setPadding(dp(8), 0, 0, 0);
        top.addView(ti);
        col.addView(top);
        ScrollView sv = new ScrollView(this);
        final LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(8), dp(16), navH() + dp(20));
        sv.addView(body);
        col.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
        TextView ld = tv(MUTED, 14, false);
        ld.setText(L("جارٍ التحميل…", "Loading…"));
        ld.setGravity(Gravity.CENTER);
        ld.setPadding(0, dp(30), 0, 0);
        body.addView(ld);
        bsDlg.show();
        pool.execute(new Runnable() {
            @Override public void run() {
                try {
                    JSONArray a = new JSONArray(rpc("my_boost_stats", "{}"));
                    myBoost.clear(); myBoostList.clear();
                    for (int i = 0; i < a.length(); i++) {
                        JSONObject o = a.getJSONObject(i);
                        myBoostList.add(o);
                        String k = String.valueOf(o.optLong("post_id"));
                        if (!myBoost.containsKey(k)) myBoost.put(k, o);
                    }
                    everBoosted = myBoostList.size() > 0;
                } catch (Exception ignore) {}
                runOnUiThread(new Runnable() { @Override public void run() { bsFill(body); } });
            }
        });
    }

    protected void bsFill(LinearLayout body) {
        body.removeAllViews();
        if (myBoostList.isEmpty()) {
            TextView e = tv(MUTED, 14, false);
            e.setText(L("لم تعزّز أي منشور بعد.", "You haven't boosted any post yet."));
            e.setGravity(Gravity.CENTER);
            e.setPadding(0, dp(30), 0, 0);
            body.addView(e);
            return;
        }
        long imp = 0, cm = 0, fl = 0, tp = 0;
        for (JSONObject b : myBoostList) {
            imp += b.optLong("impressions", 0); cm += b.optLong("comments", 0);
            fl += b.optLong("followers", 0); tp += b.optLong("tips_net", 0);
        }
        TextView h1 = tv(MUTED, 13, true);
        h1.setText(L("المجموع", "Totals"));
        h1.setPadding(0, dp(4), 0, dp(6));
        body.addView(h1);
        LinearLayout tot = new LinearLayout(this);
        bxChip(nfmt(imp), L("ظهور كلي", "Total reach"), tot);
        bxChip(nfmt(cm), L("تعليقات", "Comments"), tot);
        bxChip(nfmt(fl), L("متابعون جدد", "New followers"), tot);
        bxChip(nfmt(tp), L("دعم كورة", "Kora support"), tot);
        body.addView(tot);
        TextView h2 = tv(MUTED, 13, true);
        h2.setText(L("منشوراتك المعزَّزة", "Your boosted posts"));
        h2.setPadding(0, dp(16), 0, dp(6));
        body.addView(h2);
        for (final JSONObject b : myBoostList) {
            boolean live = "active".equals(b.optString("status"));
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            card.setBackground(bxBg(0xFF111A4A, live ? 0x55F5C35A : 0x22FFFFFF, 14));
            LinearLayout hd = new LinearLayout(this);
            hd.setGravity(Gravity.CENTER_VERTICAL);
            TextView sn = tv(Color.WHITE, 14, true);
            String snip = b.optString("snippet", "").trim();
            sn.setText(snip.length() > 0 ? snip : L("منشور", "Post"));
            sn.setMaxLines(1);
            sn.setEllipsize(android.text.TextUtils.TruncateAt.END);
            hd.addView(sn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView st = tv(live ? NAVY : MUTED, 11, true);
            st.setText(live ? "⚡ " + L("نشط", "Active") : L("منتهٍ", "Ended"));
            st.setPadding(dp(8), dp(2), dp(8), dp(2));
            st.setBackground(bxBg(live ? GOLD : 0x22FFFFFF, 0, 10));
            hd.addView(st);
            card.addView(hd);
            TextView lf = tv(MUTED, 12, false);
            lf.setText(bxLeft(b));
            lf.setPadding(0, dp(4), 0, dp(4));
            card.addView(lf);
            card.addView(bxBar(bxPct(b), live));
            TextView rc = tv(MUTED, 12, false);
            rc.setText(L("وصل إلى ", "Reached ") + nfmt(b.optLong("impressions", 0)) + L(" من ", " of ") + nfmt(b.optLong("target", 0)) + L(" ظهوراً", " impressions"));
            rc.setPadding(0, dp(4), 0, dp(8));
            card.addView(rc);
            LinearLayout chips = new LinearLayout(this);
            bxChips4(chips, b);
            card.addView(chips);
            View sp = bxSupport(b);
            sp.setPadding(0, dp(8), 0, 0);
            card.addView(sp);
            TextView sp2 = tv(MUTED, 11, false);
            sp2.setText(L("أُنفق ", "Spent ") + (b.optLong("spent_tenths", 0) / 10) + L(" من ", " of ") + nfmt(b.optLong("total_points", 0)) + L(" كورة", " Kora"));
            sp2.setPadding(0, dp(4), 0, 0);
            card.addView(sp2);
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
            cl.bottomMargin = dp(10);
            body.addView(card, cl);
        }
    }
}
