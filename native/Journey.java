package com.zelosport.app;

import android.app.Dialog;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;

// رحلة 30 يومًا: مهام يومية وأسبوعية وجوائز بالكورة وجائزة كبرى لأول ثلاثة
abstract class Journey extends Base {
    protected abstract boolean isAdmin();
    protected abstract void pgClose();
    protected abstract void openCompose();
    protected abstract void openLeaders(String which);
    private Dialog jDlg;
    private long jLastSync = 0;
    protected boolean jHasUnclaimed = false;
    private JSONObject jLast = null;

    // دائرة تقدّم ذهبية
    private class JRing extends View {
        final float frac; final String label; final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        JRing(float frac, String label) { super(Journey.this); this.frac = frac; this.label = label; }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), s = dp(7);
            RectF r = new RectF(s, s, w - s, h - s);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s); p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(0x33FFFFFF); c.drawArc(r, 0, 360, false, p);
            p.setColor(GOLD); c.drawArc(r, -90, 360f * Math.max(0f, Math.min(1f, frac)), false, p);
            p.setStyle(Paint.Style.FILL); p.setTextAlign(Paint.Align.CENTER); p.setColor(0xFFFFFFFF);
            p.setTextSize(dp(16)); p.setFakeBoldText(true);
            c.drawText(label, w / 2f, h / 2f + dp(6), p);
        }
    }

    // تاج بخطوط للزر
    protected static class JCrown extends android.graphics.drawable.Drawable {
        final int px, color; final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        JCrown(int px, int color) { this.px = px; this.color = color; }
        @Override public int getIntrinsicWidth() { return px; }
        @Override public int getIntrinsicHeight() { return px; }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(android.graphics.ColorFilter f) {}
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
        @Override public void draw(Canvas c) {
            c.save(); c.translate(getBounds().left, getBounds().top); float sc = px / 24f; c.scale(sc, sc);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f); p.setStrokeJoin(Paint.Join.ROUND); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(color);
            android.graphics.Path a = new android.graphics.Path();
            a.moveTo(3, 18.5f); a.lineTo(2, 7); a.lineTo(8, 12); a.lineTo(12, 4.5f); a.lineTo(16, 12); a.lineTo(22, 7); a.lineTo(21, 18.5f); a.close();
            c.drawPath(a, p); c.restore();
        }
    }

    // نجمة ذهبية للزر
    protected static class JStar extends android.graphics.drawable.Drawable {
        final int px, color; final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        JStar(int px, int color) { this.px = px; this.color = color; }
        @Override public int getIntrinsicWidth() { return px; }
        @Override public int getIntrinsicHeight() { return px; }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(android.graphics.ColorFilter f) {}
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
        @Override public void draw(Canvas c) {
            c.save(); c.translate(getBounds().left, getBounds().top); float sc = px / 24f; c.scale(sc, sc);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.8f); p.setStrokeJoin(Paint.Join.ROUND); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(color);
            android.graphics.Path a = new android.graphics.Path();
            a.moveTo(12, 3.2f); a.lineTo(14.6f, 9.0f); a.lineTo(20.9f, 9.7f); a.lineTo(16.2f, 14.0f);
            a.lineTo(17.5f, 20.2f); a.lineTo(12, 17.1f); a.lineTo(6.5f, 20.2f); a.lineTo(7.8f, 14.0f);
            a.lineTo(3.1f, 9.7f); a.lineTo(9.4f, 9.0f); a.close();
            c.drawPath(a, p); c.restore();
        }
    }

    // ---------- أدوات صغيرة ----------
    private GradientDrawable jbg(int fill, int stroke, int rDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill); g.setCornerRadius(dp(rDp));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }
    private LinearLayout.LayoutParams jlp(int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }
    private LinearLayout jCard() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(jbg(0xCC141E5A, 0x99F5C35A, 16));
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        return c;
    }
    private TextView jHead(String s) {
        TextView t = tv(GOLD, 16, true);
        t.setText(s);
        t.setLayoutParams(jlp(4, 14, 4, 6));
        return t;
    }
    // صف مهمة: دائرة/علامة على اليمين، اسم ووصف، وكبسولة ذهبية على اليسار
    private View jRow(String name, String sub, boolean done, String trail) { return jRow(name, sub, done, trail, null); }
    private View jRow(String name, String sub, boolean done, String trail, final Runnable go) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(jbg(done ? 0x33F5C35A : 0xB3141E5A, done ? 0xCCF5C35A : 0x40FFFFFF, 14));
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setLayoutParams(jlp(0, 0, 0, 8));
        TextView dot = tv(NAVY, 15, true);
        dot.setGravity(Gravity.CENTER);
        dot.setText(done ? "✓" : "");
        dot.setBackground(done ? oval(GOLD, 0) : oval(0x00000000, 0x99F5C35A));
        row.addView(dot, new LinearLayout.LayoutParams(dp(28), dp(28)));
        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        ml.setMarginStart(dp(12)); ml.setMarginEnd(dp(10));
        TextView a = tv(0xFFFFFFFF, 15, true); a.setText(name);
        mid.addView(a);
        if (sub != null && sub.length() > 0) { TextView b = tv(0x99FFFFFF, 12, false); b.setText(sub); mid.addView(b); }
        row.addView(mid, ml);
        if (trail != null && trail.length() > 0) {
            TextView t = tv(GOLD, 13, true); t.setText("\u2066" + trail + "\u2069"); t.setGravity(Gravity.CENTER);
            t.setBackground(jbg(0x00000000, 0xAAF5C35A, 12));
            t.setPadding(dp(10), dp(3), dp(10), dp(3));
            row.addView(t);
        }
        if (go != null && !done) {
            TextView g = tv(GOLD, 24, true);
            g.setText(isRtlLang() ? "‹" : "›");
            g.setGravity(Gravity.CENTER);
            g.setBackground(oval(0xFF141E5A, GOLD));
            g.setContentDescription(L("اذهب", "Go"));
            g.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
                try { if (jDlg != null) jDlg.dismiss(); } catch (Throwable ignore) {}
                try { go.run(); } catch (Throwable ignore) {}
            } });
            LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(dp(40), dp(40));
            gl.setMarginStart(dp(10));
            row.addView(g, gl);
        }
        return row;
    }
    // بطاقة «ترتيبك في المسابقة» تفتح المتصدرين
    private View jRankCard(JSONObject st) {
        JSONObject rk = st.optJSONObject("rank");
        boolean el = rk != null && rk.optBoolean("eligible") && rk.optInt("place", 0) > 0;
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] { 0xFF14206B, 0xFF1B2A86 });
        g.setCornerRadius(dp(18)); g.setStroke(dp(2), GOLD);
        r.setBackground(g);
        r.setPadding(dp(14), dp(12), dp(14), dp(12));
        TextView n = tv(GOLD, 24, true);
        n.setText("\u2066" + (el ? "#" + rk.optInt("place") : "\u2013") + "\u2069");
        n.setGravity(Gravity.CENTER);
        r.addView(n, new LinearLayout.LayoutParams(dp(62), ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        TextView t1 = tv(0xFFFFFFFF, 15, true); t1.setText(L("ترتيبك في المسابقة", "Your contest rank"));
        mid.addView(t1);
        TextView t2 = tv(0xCCFFFFFF, 12, false);
        t2.setText(el ? L("اضغط لفتح المتصدرين", "Tap to open the leaders") : L("أكمل مهام أسبوع لتدخل الترتيب", "Finish one week's tasks to enter the ranking"));
        mid.addView(t2);
        r.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (el) {
            TextView sc = tv(GOLD, 14, true);
            sc.setText("\u2066" + rk.optInt("score") + " " + L("كورة", "Kora") + "\u2069");
            r.addView(sc);
        }
        TextView ar = tv(NAVY, 24, true);
        ar.setText(isRtlLang() ? "‹" : "›");
        ar.setGravity(Gravity.CENTER);
        ar.setBackground(oval(GOLD, 0));
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(dp(38), dp(38));
        al.setMarginStart(dp(10));
        r.addView(ar, al);
        r.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { try { openLeaders("journey"); } catch (Throwable ignore) {} } });
        return r;
    }
    private View jStat(int n, String label) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER);
        b.setBackground(jbg(0x33000000, 0x55F5C35A, 10));
        b.setPadding(dp(4), dp(8), dp(4), dp(8));
        TextView x = tv(0xFFFFFFFF, 20, true); x.setText(String.valueOf(n)); x.setGravity(Gravity.CENTER);
        TextView y = tv(0xB3FFFFFF, 12, false); y.setText(label); y.setGravity(Gravity.CENTER);
        b.addView(x); b.addView(y);
        return b;
    }
    private String jn(JSONObject o, String k) { return String.valueOf(o == null ? 0 : o.optInt(k, 0)); }

    // ---------- المزامنة ----------
    protected void journeyTick() {
        try {
            if (uid == null) return;
            long now = System.currentTimeMillis();
            if (now - jLastSync < 20 * 60 * 1000L) return;
            jLastSync = now;
            pool.execute(new Runnable() {
                @Override public void run() {
                    try {
                        final JSONObject st = new JSONObject(rpc("journey_sync", "{}"));
                        jLast = st;
                        runOnUiThread(new Runnable() { @Override public void run() { try { loadBalance(); } catch (Throwable ignore) {} } });
                    } catch (Throwable ignore) {}
                }
            });
        } catch (Throwable ignore) {}
    }

    // هل هناك جائزة أسبوع جاهزة أو مهمة اليوم لم تكتمل؟ (لنقطة الزر)
    protected boolean journeyDot() {
        try {
            if (jLast == null || !"running".equals(jLast.optString("state"))) return false;
            JSONObject t = jLast.optJSONObject("today");
            return t != null && t.optInt("comment") < 1 && t.optInt("post") < 1 && t.optInt("pred") < 1;
        } catch (Throwable e) { return false; }
    }

    // زر النجمة في الملف الشخصي
    protected View journeyStarButton() {
        TextView b = new TextView(this);
        GradientDrawable ng = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] { 0xFF1A266E, 0xFF0E1440 });
        ng.setShape(GradientDrawable.OVAL); ng.setStroke(dp(1) + 1, GOLD);
        b.setBackground(ng);
        b.setCompoundDrawablesWithIntrinsicBounds(new JStar(dp(20), GOLD), null, null, null);
        b.setPadding(dp(11), dp(11), dp(11), dp(11));
        b.setContentDescription(L("رحلة 30 يومًا", "30-day journey"));
        b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openJourney(); } });
        return b;
    }

    // تلميح يظهر مرة واحدة فقط تحت زر النجمة
    protected void journeyTip(final FrameLayout cov) {
        try {
            final android.content.SharedPreferences sp = getSharedPreferences("zn_journey", MODE_PRIVATE);
            if (sp.getBoolean("tip", false)) return;
            sp.edit().putBoolean("tip", true).apply();
            final LinearLayout tip = new LinearLayout(this);
            tip.setOrientation(LinearLayout.VERTICAL);
            tip.setBackground(jbg(0xF20E1440, GOLD, 14));
            tip.setPadding(dp(14), dp(10), dp(14), dp(10));
            TextView a = tv(GOLD, 14, true);
            a.setText(L("رحلة 30 يومًا", "30-day journey"));
            tip.addView(a);
            TextView b = tv(0xFFFFFFFF, 12, false);
            b.setText(L("أنجز مهامك اليومية واجمع الكورة، وتنافس على الجائزة الكبرى", "Finish daily tasks, collect Kora and compete for the grand prize"));
            tip.addView(b, jlp(0, 3, 0, 0));
            FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(dp(280), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
            tl.setMargins(dp(12), statusH() + dp(58), dp(12), 0);
            // يُضاف فوق كل شيء (حتى فوق صورة الملف الشخصي)
            final ViewGroup top = (ViewGroup) getWindow().getDecorView().findViewById(android.R.id.content);
            tip.setElevation(dp(24));
            tip.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { try { top.removeView(tip); } catch (Throwable ignore) {} } });
            top.addView(tip, tl);
            tip.postDelayed(new Runnable() { @Override public void run() { try { top.removeView(tip); } catch (Throwable ignore) {} } }, 7000);
        } catch (Throwable ignore) {}
    }

    // ---------- الصفحة ----------
    protected void openJourney() {
        final Dialog d = sheetDialog(true);
        jDlg = d;
        final LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(NAVY);
        root.setPadding(dp(16), statusH() + dp(8), dp(16), 0);
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(backBtn(new Runnable() { @Override public void run() { d.dismiss(); } }));
        TextView title = tv(GOLD, 22, true);
        title.setText(L("مهام اليوم", "Today's tasks"));
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tl.setMarginStart(dp(12));
        top.addView(title, tl);
        TextView lb = tv(NAVY, 14, true);
        lb.setText(L("المتصدرون", "Leaders"));
        lb.setGravity(Gravity.CENTER);
        lb.setCompoundDrawablePadding(dp(6));
        lb.setCompoundDrawablesRelativeWithIntrinsicBounds(new JCrown(dp(18), NAVY), null, null, null);
        lb.setBackground(new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] { 0xFFF5C35A, 0xFFFFE7AD }));
        ((GradientDrawable) lb.getBackground()).setCornerRadius(dp(22));
        lb.setPadding(dp(14), dp(8), dp(14), dp(8));
        lb.setContentDescription(L("المتصدرون", "Leaders"));
        lb.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { try { openLeaders("journey"); } catch (Throwable ignore) {} } });
        top.addView(lb, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(top, jlp(0, 0, 0, 8));
        final ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        final LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, 0, 0, dp(40) + navH());
        sv.addView(body, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        title.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                try {
                    body.removeAllViews();
                    TextView pv = tv(GOLD, 12, true);
                    pv.setText(L("معاينة — أرقام تجريبية", "Preview — sample numbers"));
                    pv.setGravity(Gravity.CENTER);
                    body.addView(pv, jlp(0, 0, 0, 8));
                    fillJourney(body, jSample());
                } catch (Throwable ignore) {}
                return true;
            }
        });
        TextView ld = tv(0xB3FFFFFF, 14, false);
        ld.setText(L("جارٍ التحميل…", "Loading…"));
        ld.setGravity(Gravity.CENTER);
        body.addView(ld, jlp(0, 40, 0, 0));
        d.setContentView(root);
        d.show();
        pool.execute(new Runnable() {
            @Override public void run() {
                try {
                    JSONObject st0 = new JSONObject(rpc("journey_sync", "{}"));
                    final boolean prev = false;
                    if (prev) st0 = jSample();
                    final JSONObject st = st0;
                    if (!prev) { jLast = st; jLastSync = System.currentTimeMillis(); }
                    runOnUiThread(new Runnable() { @Override public void run() {
                        try {
                            body.removeAllViews();
                            if (prev) {
                                TextView pv = tv(GOLD, 12, true);
                                pv.setText(L("معاينة للمدير فقط — أرقام تجريبية", "Admin-only preview — sample numbers"));
                                pv.setGravity(Gravity.CENTER);
                                body.addView(pv, jlp(0, 0, 0, 8));
                            }
                            fillJourney(body, st); loadBalance();
                        } catch (Throwable e) { jFail(body); }
                    } });
                } catch (Throwable e) {
                    runOnUiThread(new Runnable() { @Override public void run() { jFail(body); } });
                }
            }
        });
    }

    private JSONObject jSample() throws Exception {
        return new JSONObject("{\"state\":\"running\",\"round\":{\"day\":3,\"days\":30,\"week\":1},"
            + "\"today\":{\"comment\":3,\"post\":0,\"pred\":2,\"invites\":1},"
            + "\"week\":{\"n\":1,\"req\":{\"login\":5,\"pred\":3,\"post\":1,\"comment\":3,\"invites\":3},\"have\":{\"login\":3,\"pred\":2,\"post\":0,\"comment\":3,\"invites\":1}},"
            + "\"weeks\":[{\"n\":1,\"claimed\":false,\"prize\":100},{\"n\":2,\"claimed\":false,\"prize\":150},{\"n\":3,\"claimed\":false,\"prize\":200},{\"n\":4,\"claimed\":false,\"prize\":250}],"
            + "\"days\":[\"done\",\"done\",\"today\",\"future\",\"future\",\"future\",\"future\"],"
            + "\"prizes\":{\"p1\":5000,\"p2\":3000,\"p3\":2000},\"winners\":[]}");
    }

    private void jShareInvite() {
        try {
            String lk = referralLink();
            if (lk == null || lk.length() == 0) { toast(L("أكمل إنشاء حسابك أولاً", "Finish creating your account first")); return; }
            android.content.Intent it = new android.content.Intent(android.content.Intent.ACTION_SEND);
            it.setType("text/plain");
            it.putExtra(android.content.Intent.EXTRA_TEXT, L("انضم إلي في ZELO Sport", "Join me on ZELO Sport") + "\n" + lk);
            startActivity(android.content.Intent.createChooser(it, L("ادعُ صديقًا", "Invite a friend")));
        } catch (Throwable ignore) {}
    }

    // قفل ذهبي
    protected static class JLock extends android.graphics.drawable.Drawable {
        final int px, color; final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        JLock(int px, int color) { this.px = px; this.color = color; }
        @Override public int getIntrinsicWidth() { return px; }
        @Override public int getIntrinsicHeight() { return px; }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(android.graphics.ColorFilter f) {}
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
        @Override public void draw(Canvas c) {
            c.save(); c.translate(getBounds().left, getBounds().top); float sc = px / 24f; c.scale(sc, sc);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.8f); p.setStrokeJoin(Paint.Join.ROUND); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(color);
            c.drawRoundRect(new RectF(5, 11, 19, 20), 2, 2, p);
            android.graphics.Path a = new android.graphics.Path();
            a.moveTo(8, 11); a.lineTo(8, 8); a.cubicTo(8, 5.8f, 9.8f, 4, 12, 4); a.cubicTo(14.2f, 4, 16, 5.8f, 16, 8); a.lineTo(16, 11);
            c.drawPath(a, p); c.restore();
        }
    }

    private void jReload(final LinearLayout body) {
        body.removeAllViews();
        TextView ld = tv(0xB3FFFFFF, 14, false);
        ld.setText(L("جارٍ التحميل…", "Loading…"));
        ld.setGravity(Gravity.CENTER);
        body.addView(ld, jlp(0, 40, 0, 0));
        pool.execute(new Runnable() { @Override public void run() {
            try {
                final JSONObject st = new JSONObject(rpc("journey_sync", "{}"));
                jLast = st; jLastSync = System.currentTimeMillis();
                runOnUiThread(new Runnable() { @Override public void run() { try { body.removeAllViews(); fillJourney(body, st); loadBalance(); } catch (Throwable e) { jFail(body); } } });
            } catch (Throwable e) { runOnUiThread(new Runnable() { @Override public void run() { jFail(body); } }); }
        } });
    }

    // عدّ تنازلي قبل بدء الرحلة
    private void jCountdown(final LinearLayout body, JSONObject st) {
        final long startMs = st.optJSONObject("round").optLong("start_ts", 0) * 1000L;
        LinearLayout c = jCard();
        c.setBackground(jbg(0xFF141E5A, GOLD, 18));
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView lock = new TextView(this);
        lock.setBackground(oval(0x00000000, GOLD));
        lock.setCompoundDrawablesWithIntrinsicBounds(new JLock(dp(36), GOLD), null, null, null);
        lock.setPadding(dp(21), dp(21), dp(21), dp(21));
        c.addView(lock, new LinearLayout.LayoutParams(dp(78), dp(78)));
        TextView a = tv(GOLD, 20, true);
        a.setText(L("الرحلة ستبدأ قريبًا", "The journey starts soon"));
        a.setGravity(Gravity.CENTER);
        c.addView(a, jlp(0, 10, 0, 0));
        TextView dt = tv(0xCCFFFFFF, 15, false);
        try {
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("EEEE d MMMM", new java.util.Locale(isRtlLang() ? "ar" : "en"));
            f.setTimeZone(java.util.TimeZone.getTimeZone("Asia/Riyadh"));
            dt.setText(f.format(new java.util.Date(startMs)));
        } catch (Throwable ignore) {}
        dt.setGravity(Gravity.CENTER);
        c.addView(dt, jlp(0, 2, 0, 10));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        final TextView[] nums = new TextView[4];
        String[] lab = { L("ثانية", "Seconds"), L("دقيقة", "Minutes"), L("ساعة", "Hours"), L("أيام", "Days") };
        for (int i = 0; i < 4; i++) {
            LinearLayout u = new LinearLayout(this);
            u.setOrientation(LinearLayout.VERTICAL);
            u.setGravity(Gravity.CENTER);
            u.setBackground(jbg(0x33000000, 0x88F5C35A, 14));
            u.setPadding(dp(2), dp(10), dp(2), dp(8));
            nums[i] = tv(0xFFFFFFFF, 26, true); nums[i].setGravity(Gravity.CENTER); nums[i].setText("00");
            TextView l = tv(0xB3FFFFFF, 11, false); l.setText(lab[i]); l.setGravity(Gravity.CENTER);
            u.addView(nums[i]); u.addView(l);
            LinearLayout.LayoutParams up = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            up.setMargins(dp(3), 0, dp(3), 0);
            row.addView(u, up);
        }
        c.addView(row, jlp(0, 0, 0, 0));
        TextView n = tv(0xB3FFFFFF, 12, false);
        n.setText(L("تفتح صفحة المهام تلقائيًا عند انتهاء العدّ التنازلي", "The tasks page opens automatically when the countdown ends"));
        n.setGravity(Gravity.CENTER);
        c.addView(n, jlp(0, 10, 0, 0));
        body.addView(c, jlp(0, 0, 0, 4));
        final Runnable[] tick = new Runnable[1];
        tick[0] = new Runnable() { @Override public void run() {
            try {
                if (!body.isAttachedToWindow()) return;
                long left = (startMs - System.currentTimeMillis()) / 1000L;
                if (left <= 0) { jReload(body); return; }
                nums[0].setText(String.format(java.util.Locale.US, "%02d", left % 60));
                nums[1].setText(String.format(java.util.Locale.US, "%02d", (left / 60) % 60));
                nums[2].setText(String.format(java.util.Locale.US, "%02d", (left / 3600) % 24));
                nums[3].setText(String.format(java.util.Locale.US, "%02d", left / 86400));
                body.postDelayed(tick[0], 1000);
            } catch (Throwable ignore) {}
        } };
        body.post(tick[0]);
    }

    private void jFail(LinearLayout body) {
        body.removeAllViews();
        TextView t = tv(0xB3FFFFFF, 14, false);
        t.setText(L("تعذّر التحميل. حاول لاحقًا.", "Could not load. Try again later."));
        t.setGravity(Gravity.CENTER);
        body.addView(t, jlp(0, 40, 0, 0));
    }

    private void fillJourney(LinearLayout body, JSONObject st) {
        String state = st.optString("state", "none");
        if ("upcoming".equals(state) && st.optJSONObject("round") != null && st.optJSONObject("round").optLong("start_ts", 0) > 0) {
            jCountdown(body, st);
            jEarn(body, st);
            return;
        }
        if (!"running".equals(state) && !"ended".equals(state)) {
            LinearLayout c = jCard();
            TextView a = tv(GOLD, 17, true);
            a.setText("upcoming".equals(state) ? L("الرحلة ستبدأ قريبًا", "The journey starts soon") : L("لا توجد رحلة الآن", "No journey right now"));
            c.addView(a);
            TextView b = tv(0xCCFFFFFF, 13, false);
            b.setText(L("أنجز مهامك اليومية واجمع الكورة، وتنافس على الجائزة الكبرى", "Finish daily tasks, collect Kora and compete for the grand prize"));
            c.addView(b, jlp(0, 6, 0, 0));
            body.addView(c, jlp(0, 0, 0, 8));
            if (st.optJSONObject("prizes") != null) jPrizes(body, st);
            return;
        }
        JSONObject today = st.optJSONObject("today");
        JSONObject week = st.optJSONObject("week");
        JSONObject req = week == null ? null : week.optJSONObject("req");
        JSONObject have = week == null ? null : week.optJSONObject("have");
        JSONObject round = st.optJSONObject("round");
        int day = round == null ? 1 : round.optInt("day", 1);
        int wk = round == null ? 1 : round.optInt("week", 1);
        boolean running = "running".equals(state);

        // مهام اليوم
        int tComment = today.optInt("comment"), tPost = today.optInt("post"), tPred = today.optInt("pred"), tInv = today.optInt("invites");
        boolean dLogin = running, dComment = tComment >= 3, dPost = tPost >= 1, dPred = tPred >= 2, dInv = tInv >= 1;
        int done = (dLogin ? 1 : 0) + (dComment ? 1 : 0) + (dPost ? 1 : 0) + (dPred ? 1 : 0) + (dInv ? 1 : 0);
        int wDay = ((day - 1) % 7) + 1;

        // بطاقة الملخص
        LinearLayout sum = jCard();
        sum.setBackground(jbg(0xFF141E5A, GOLD, 18));
        LinearLayout sr = new LinearLayout(this);
        sr.setOrientation(LinearLayout.HORIZONTAL);
        sr.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout st1 = new LinearLayout(this);
        st1.setOrientation(LinearLayout.VERTICAL);
        TextView s1 = tv(GOLD, 21, true);
        s1.setText(L("أنجزت", "Done") + " " + done + " " + L("من أصل", "out of") + " 5 " + L("مهام", "tasks"));
        st1.addView(s1);
        TextView s2 = tv(0xCCFFFFFF, 13, false);
        s2.setText(L("الأسبوع", "Week") + " " + wk + "  ·  " + L("يوم", "Day") + " " + day + " " + L("من أصل", "out of") + " " + (round == null ? 30 : round.optInt("days", 30)));
        st1.addView(s2, jlp(0, 2, 0, 0));
        sr.addView(st1, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        sr.addView(new JRing(done / 5f, (done * 100 / 5) + "%"), new LinearLayout.LayoutParams(dp(72), dp(72)));
        sum.addView(sr);
        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        int[] sv = { tComment, tPred, tPost, tInv };
        String[] sl = { L("تعليقات", "Comments"), L("توقّعات", "Predictions"), L("منشورات", "Posts"), L("دعوات", "Invites") };
        for (int i = 0; i < 4; i++) {
            LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            q.setMargins(dp(3), 0, dp(3), 0);
            stats.addView(jStat(sv[i], sl[i]), q);
        }
        sum.addView(stats, jlp(0, 12, 0, 0));
        body.addView(sum, jlp(0, 0, 0, 4));
        body.addView(jRankCard(st), jlp(0, 6, 0, 4));

        body.addView(jHead(L("ماذا فعلت اليوم", "What you did today")));
        body.addView(jRow(L("دخول يومي", "Daily check-in"), L("تم احتسابه", "Counted"), dLogin, ""));
        body.addView(jRow(L("علّق على 3 منشورات", "Comment on 3 posts"), L("أنجزت", "Done") + " " + Math.min(tComment, 3) + " " + L("من أصل", "out of") + " 3", dComment, Math.min(tComment, 3) + "/3", new Runnable() { @Override public void run() { pgClose(); } }));
        body.addView(jRow(L("توقّع مباراتين", "Predict 2 matches"), L("أنجزت", "Done") + " " + Math.min(tPred, 2) + " " + L("من أصل", "out of") + " 2", dPred, Math.min(tPred, 2) + "/2", new Runnable() { @Override public void run() { openMatchesPage(); } }));
        body.addView(jRow(L("انشر منشورًا أو فيديو", "Post something or a video"), dPost ? L("نشرت اليوم", "You posted today") : L("لم تنشر اليوم بعد", "You haven't posted yet"), dPost, Math.min(tPost, 1) + "/1", new Runnable() { @Override public void run() { openCompose(); } }));
        body.addView(jRow(L("ادعُ صديقًا", "Invite a friend"), L("تُحتسب عندما يشارك فعلًا", "Counts once they really take part"), dInv,
            have == null || req == null ? "" : L("هذا الأسبوع", "This week") + " " + have.optInt("invites") + "/" + req.optInt("invites"),
            new Runnable() { @Override public void run() { jShareInvite(); } }));

        // تقدّمك هذا الأسبوع
        body.addView(jHead(L("تقدّمك هذا الأسبوع", "Your progress this week")));
        LinearLayout pc = jCard();
        pc.setBackground(jbg(0xFF141E5A, GOLD, 16));
        LinearLayout pr = new LinearLayout(this);
        pr.setOrientation(LinearLayout.HORIZONTAL);
        TextView p1 = tv(0xFFFFFFFF, 14, true);
        p1.setText(L("جائزة الأسبوع", "Week prize") + " " + wk + " " + L("عند اليوم", "at day") + " " + (wk * 7));
        pr.addView(p1, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView p2 = tv(GOLD, 13, true);
        p2.setText(L("بقي", "Left") + " " + Math.max(0, 7 - wDay) + " " + L("أيام", "days"));
        pr.addView(p2);
        pc.addView(pr);
        FrameLayout bar = new FrameLayout(this);
        bar.setBackground(jbg(0x33FFFFFF, 0, 5));
        View fill = new View(this);
        fill.setBackground(jbg(GOLD, 0, 5));
        bar.addView(fill, new FrameLayout.LayoutParams(0, dp(10), Gravity.START));
        final View fillF = fill; final int frac = wDay;
        bar.post(new Runnable() { @Override public void run() {
            try { ViewGroup.LayoutParams lp = fillF.getLayoutParams(); lp.width = ((View) fillF.getParent()).getWidth() * frac / 7; fillF.setLayoutParams(lp); } catch (Throwable ignore) {}
        } });
        pc.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(10)));
        ((LinearLayout.LayoutParams) bar.getLayoutParams()).setMargins(0, dp(10), 0, dp(8));
        if (req != null) {
            TextView cap = tv(0xB3FFFFFF, 12, false);
            cap.setText(L("تكتمل عندما تُنجز كل البنود ويصل عدد دعواتك إلى", "Completes when every goal is done and your invites reach") + " " + req.optInt("invites"));
            pc.addView(cap);
        }
        JSONArray days = st.optJSONArray("days");
        if (days != null) {
            LinearLayout dr = new LinearLayout(this);
            dr.setOrientation(LinearLayout.HORIZONTAL);
            for (int i = 0; i < days.length(); i++) {
                String ds = days.optString(i);
                TextView c = tv("done".equals(ds) ? NAVY : ("today".equals(ds) ? GOLD : 0x80F5C35A), 13, true);
                c.setGravity(Gravity.CENTER);
                c.setText("done".equals(ds) ? "✓" : ("missed".equals(ds) ? "✕" : String.valueOf(i + 1)));
                if ("done".equals(ds)) c.setBackground(oval(GOLD, 0));
                else if ("today".equals(ds)) c.setBackground(oval(0x33F5C35A, GOLD));
                else c.setBackground(oval(0x00000000, 0x55F5C35A));
                LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, dp(32), 1f);
                cl.setMargins(dp(3), 0, dp(3), 0);
                dr.addView(c, cl);
            }
            pc.addView(dr, jlp(0, 12, 0, 0));
        }
        body.addView(pc, jlp(0, 0, 0, 4));

        // شروط هذا الأسبوع
        if (req != null && have != null) {
            body.addView(jHead(L("شروط الأسبوع", "This week's goals") + " " + wk));
            body.addView(jRow(L("أيام الدخول", "Login days"), null, have.optInt("login") >= req.optInt("login"), have.optInt("login") + " / " + req.optInt("login")));
            body.addView(jRow(L("توقّعات", "Predictions"), null, have.optInt("pred") >= req.optInt("pred"), have.optInt("pred") + " / " + req.optInt("pred")));
            body.addView(jRow(L("منشورات", "Posts"), null, have.optInt("post") >= req.optInt("post"), have.optInt("post") + " / " + req.optInt("post")));
            body.addView(jRow(L("تعليقات على منشورات مختلفة", "Comments on different posts"), null, have.optInt("comment") >= req.optInt("comment"), have.optInt("comment") + " / " + req.optInt("comment")));
            body.addView(jRow(L("دعوات ناجحة (تراكمية)", "Successful invites (cumulative)"), null, have.optInt("invites") >= req.optInt("invites"), have.optInt("invites") + " / " + req.optInt("invites")));
        }

        jPrizes(body, st);
    }

    private View jLine() {
        View v = new View(this);
        v.setBackgroundColor(0x40F5C35A);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
        return v;
    }
    private void jPair(LinearLayout c, String a, String b, boolean bold, int col) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        TextView x = tv(bold ? col : 0xD9FFFFFF, bold ? 15 : 13, bold); x.setText(a);
        r.addView(x, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView y = tv(bold ? col : 0xFFFFFFFF, bold ? 15 : 13, bold); y.setText("\u2066" + b + "\u2069");
        r.addView(y);
        c.addView(r, jlp(bold ? 0 : 10, bold ? 6 : 2, bold ? 0 : 10, bold ? 2 : 2));
    }

    // ماذا ستكسب: جوائز الأسابيع + المراكز + الدعوات
    private void jEarn(LinearLayout body, JSONObject st) {
        body.addView(jHead(L("ماذا ستكسب في 30 يومًا", "What you can earn in 30 days")));
        LinearLayout c = jCard();
        c.setBackground(jbg(0xFF141E5A, GOLD, 18));
        TextView n = tv(0xCCFFFFFF, 12, false);
        n.setText(L("أكمل مهام كل أسبوع لتأخذ جائزته", "Finish each week's tasks to earn its prize"));
        c.addView(n, jlp(0, 0, 0, 4));
        JSONArray weeks = st.optJSONArray("weeks");
        int[] wp = { 100, 150, 200, 250 };
        for (int i = 0; i < 4; i++) {
            boolean cl = false;
            if (weeks != null && i < weeks.length()) { JSONObject w = weeks.optJSONObject(i); cl = w != null && w.optBoolean("claimed"); }
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            r.setGravity(Gravity.CENTER_VERTICAL);
            TextView dot = new TextView(this);
            dot.setBackground(cl ? oval(GOLD, 0) : oval(0x00000000, 0x99F5C35A));
            r.addView(dot, new LinearLayout.LayoutParams(dp(14), dp(14)));
            TextView a = tv(0xFFFFFFFF, 14, false); a.setText(L("الأسبوع", "Week") + " " + (i + 1));
            LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            al.setMarginStart(dp(10));
            r.addView(a, al);
            TextView b = tv(GOLD, 14, false); b.setText(wp[i] + " " + L("كورة", "Kora"));
            r.addView(b);
            c.addView(r, jlp(0, 7, 0, 7));
            c.addView(jLine());
        }
        jPair(c, L("مجموع جوائز الأسابيع", "Weekly prizes total"), "700 " + L("كورة", "Kora"), true, 0xFFFFFFFF);
        TextView sub = tv(GOLD, 14, true);
        sub.setText(L("بعد نهاية الأسبوع الرابع، حسب مركزك", "After week 4, by your place"));
        c.addView(sub, jlp(0, 12, 0, 2));
        String[] pl = { L("المركز الأول", "1st place"), L("المركز الثاني", "2nd place"), L("المركز الثالث", "3rd place") };
        int[] tot = { 5000, 3000, 2000 };
        int[] inv = { 50, 40, 30 };
        JSONObject pz = st.optJSONObject("prizes");
        if (pz != null) { tot[0] = pz.optInt("p1", 5000); tot[1] = pz.optInt("p2", 3000); tot[2] = pz.optInt("p3", 2000); }
        for (int i = 0; i < 3; i++) {
            jPair(c, pl[i], L("الإجمالي", "Total") + " " + tot[i], true, GOLD);
            jPair(c, L("جوائز الأسابيع", "Weekly prizes"), "700", false, 0);
            jPair(c, inv[i] + " " + L("دعوة ناجحة", "successful invites"), String.valueOf(inv[i] * 20), false, 0);
            jPair(c, L("جائزة النهاية", "Final prize"), String.valueOf(Math.max(0, tot[i] - 700 - inv[i] * 20)), false, 0);
            if (i < 2) c.addView(jLine());
        }
        TextView e1 = tv(GOLD, 12, false);
        e1.setText(L("وكل دعوة ناجحة زائدة عن 50 تُضاف إلى إجمالي مركزك (20 كورة للدعوة)", "Every successful invite above 50 is added to your place's total (20 Kora each)"));
        c.addView(e1, jlp(0, 10, 0, 0));
        TextView e2 = tv(0xFFFFFFFF, 12, false);
        e2.setText(L("المركز يعتمد على عدد الدعوات: من دعا أكثر يأخذ مركزًا أعلى، حتى لو تجاوز 50 دعوة. والأرقام أعلاه أمثلة.", "Your place depends on your invites: more invites means a higher place, even above 50. The numbers above are examples."));
        e2.setBackground(jbg(0x22F5C35A, 0x80F5C35A, 12));
        e2.setPadding(dp(12), dp(10), dp(12), dp(10));
        c.addView(e2, jlp(0, 8, 0, 0));
        body.addView(c, jlp(0, 0, 0, 4));

        body.addView(jHead(L("الدعوات تزيد كسبك", "Invites boost your earnings")));
        LinearLayout ic = jCard();
        ic.setBackground(jbg(0xFF141E5A, GOLD, 18));
        TextView it = tv(0xCCFFFFFF, 13, false);
        it.setText(L("كل دعوة ناجحة 20 كورة، بلا حد أقصى، وليست قيمة ثابتة", "Each successful invite is 20 Kora, with no maximum - it's not a fixed amount"));
        ic.addView(it, jlp(0, 0, 0, 8));
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        int[] cn = { 10, 50, 200 };
        for (int i = 0; i < 3; i++) {
            LinearLayout ch = new LinearLayout(this);
            ch.setOrientation(LinearLayout.VERTICAL);
            ch.setGravity(Gravity.CENTER);
            ch.setBackground(jbg(0x33000000, 0x88F5C35A, 12));
            ch.setPadding(dp(4), dp(10), dp(4), dp(10));
            TextView x = tv(GOLD, 19, true); x.setText(String.valueOf(cn[i] * 20)); x.setGravity(Gravity.CENTER);
            TextView y = tv(0xCCFFFFFF, 11, false); y.setText(L("كورة", "Kora")); y.setGravity(Gravity.CENTER);
            TextView z = tv(0xCCFFFFFF, 11, false); z.setText(L("لـ", "for") + " " + cn[i] + " " + L("دعوات", "invites")); z.setGravity(Gravity.CENTER);
            ch.addView(x); ch.addView(y); ch.addView(z);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            cp.setMargins(dp(3), 0, dp(3), 0);
            chips.addView(ch, cp);
        }
        ic.addView(chips);
        body.addView(ic, jlp(0, 0, 0, 4));
    }

    private void jPrizes(LinearLayout body, JSONObject st) {
        jEarn(body, st);
        body.addView(jHead(L("الجائزة الكبرى", "Grand prize")));
        LinearLayout c = jCard();
        JSONArray bd = st.optJSONArray("board");
        if (bd != null && bd.length() > 0) {
            TextView h0 = tv(GOLD, 13, true);
            h0.setText(L("الترتيب الآن", "Current ranking"));
            c.addView(h0, jlp(0, 10, 0, 2));
            for (int i = 0; i < bd.length(); i++) {
                JSONObject w = bd.optJSONObject(i);
                LinearLayout r = new LinearLayout(this);
                r.setOrientation(LinearLayout.HORIZONTAL);
                TextView a = tv(0xFFFFFFFF, 13, false); a.setText(w.optInt("place") + ".  " + w.optString("name", ""));
                r.addView(a, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView b = tv(GOLD, 13, true); b.setText(w.optInt("score") + " " + L("كورة", "Kora"));
                r.addView(b);
                c.addView(r, jlp(0, 2, 0, 2));
            }
        }
        JSONObject rk = st.optJSONObject("rank");
        if (rk != null) {
            TextView mr = tv(GOLD, 13, true);
            mr.setText(rk.optBoolean("eligible")
                ? L("ترتيبك", "Your rank") + " " + rk.optInt("place") + "  ·  " + rk.optInt("score") + " " + L("كورة", "Kora")
                : L("لم تدخل الترتيب بعد. أكمل شروط أسبوع واحد", "You're not ranked yet. Complete one week's goals"));
            c.addView(mr, jlp(0, 8, 0, 0));
        }
        JSONArray ws = st.optJSONArray("winners");
        if (ws != null && ws.length() > 0) {
            TextView h = tv(GOLD, 13, true);
            h.setText(L("الفائزون", "Winners"));
            c.addView(h, jlp(0, 10, 0, 2));
            for (int i = 0; i < ws.length(); i++) {
                JSONObject w = ws.optJSONObject(i);
                TextView t = tv(0xFFFFFFFF, 13, false);
                t.setText(w.optInt("place") + ".  " + w.optString("name", ""));
                c.addView(t, jlp(0, 2, 0, 2));
            }
        }
        JSONObject me = st.optJSONObject("me");
        if (me != null) {
            TextView m = tv(GOLD, 14, true);
            m.setText(me.optBoolean("approved")
                ? L("مبروك! أنت من الفائزين. ستُضاف جائزتك إلى رصيدك", "Congrats! You're a winner. Your prize will be added to your balance")
                : L("مبروك! أنت من الفائزين. جارٍ اعتماد جائزتك", "Congrats! You're a winner. Your prize is being approved"));
            m.setBackground(jbg(0x22F5C35A, GOLD, 12));
            m.setPadding(dp(10), dp(8), dp(10), dp(8));
            c.addView(m, jlp(0, 10, 0, 0));
        }
        body.addView(c, jlp(0, 0, 0, 4));
    }
}
