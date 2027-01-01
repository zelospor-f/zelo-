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
    // صف مهمة: اسم + تقدّم + علامة
    private View jRow(String name, String sub, boolean done, String trail) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(jbg(0xB3141E5A, done ? 0xCCF5C35A : 0x40FFFFFF, 14));
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setLayoutParams(jlp(0, 0, 0, 8));
        TextView dot = tv(done ? NAVY : 0x99FFFFFF, 14, true);
        dot.setGravity(Gravity.CENTER);
        dot.setText(done ? "✓" : "");
        dot.setBackground(done ? oval(GOLD, 0) : oval(0x00000000, 0x66FFFFFF));
        row.addView(dot, new LinearLayout.LayoutParams(dp(26), dp(26)));
        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        ml.setMarginStart(dp(10)); ml.setMarginEnd(dp(10));
        TextView a = tv(0xFFFFFFFF, 14, true); a.setText(name);
        mid.addView(a);
        if (sub != null && sub.length() > 0) { TextView b = tv(0xB3FFFFFF, 12, false); b.setText(sub); mid.addView(b); }
        row.addView(mid, ml);
        if (trail != null && trail.length() > 0) { TextView t = tv(GOLD, 13, true); t.setText(trail); row.addView(t); }
        return row;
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
            FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(dp(240), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
            tl.setMargins(dp(12), statusH() + dp(58), dp(12), 0);
            tip.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { cov.removeView(tip); } });
            cov.addView(tip, tl);
            tip.postDelayed(new Runnable() { @Override public void run() { try { cov.removeView(tip); } catch (Throwable ignore) {} } }, 7000);
        } catch (Throwable ignore) {}
    }

    // ---------- الصفحة ----------
    protected void openJourney() {
        final Dialog d = sheetDialog(true);
        final LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(NAVY);
        root.setPadding(dp(16), statusH() + dp(8), dp(16), 0);
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(backBtn(new Runnable() { @Override public void run() { d.dismiss(); } }));
        TextView title = tv(0xFFFFFFFF, 20, true);
        title.setText(L("مهام اليوم", "Today's tasks"));
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tl.setMarginStart(dp(12));
        top.addView(title, tl);
        root.addView(top, jlp(0, 0, 0, 8));
        final ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        final LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, 0, 0, dp(24));
        sv.addView(body, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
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
                    final boolean prev = isAdmin() && !"running".equals(st0.optString("state"));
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

    private void jFail(LinearLayout body) {
        body.removeAllViews();
        TextView t = tv(0xB3FFFFFF, 14, false);
        t.setText(L("تعذّر التحميل. حاول لاحقًا.", "Could not load. Try again later."));
        t.setGravity(Gravity.CENTER);
        body.addView(t, jlp(0, 40, 0, 0));
    }

    private void fillJourney(LinearLayout body, JSONObject st) {
        String state = st.optString("state", "none");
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
        boolean dLogin = running, dComment = tComment >= 3, dPost = tPost >= 1, dPred = tPred >= 1, dInv = tInv >= 1;
        int done = (dLogin ? 1 : 0) + (dComment ? 1 : 0) + (dPost ? 1 : 0) + (dPred ? 1 : 0) + (dInv ? 1 : 0);

        // بطاقة الملخص
        LinearLayout sum = jCard();
        LinearLayout sr = new LinearLayout(this);
        sr.setOrientation(LinearLayout.HORIZONTAL);
        sr.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout st1 = new LinearLayout(this);
        st1.setOrientation(LinearLayout.VERTICAL);
        TextView s1 = tv(0xFFFFFFFF, 17, true);
        s1.setText(L("أنجزت", "Done") + " " + done + " " + L("من أصل", "out of") + " 5 " + L("مهام", "tasks"));
        st1.addView(s1);
        TextView s2 = tv(0xCCFFFFFF, 13, false);
        s2.setText(L("يوم", "Day") + " " + day + " " + L("من أصل", "out of") + " " + (round == null ? 30 : round.optInt("days", 30)) + "  ·  " + L("الأسبوع", "Week") + " " + wk);
        st1.addView(s2, jlp(0, 2, 0, 0));
        sr.addView(st1, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        sr.addView(new JRing(done / 5f, (done * 100 / 5) + "%"), new LinearLayout.LayoutParams(dp(72), dp(72)));
        sum.addView(sr);
        // أيام الأسبوع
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
            sum.addView(dr, jlp(0, 12, 0, 0));
        }
        body.addView(sum, jlp(0, 0, 0, 4));

        body.addView(jHead(L("ماذا فعلت اليوم", "What you did today")));
        body.addView(jRow(L("دخول يومي", "Daily check-in"), null, dLogin, "+2"));
        body.addView(jRow(L("علّق على منشورات", "Comment on posts"), tComment + " / 3", dComment, "+1"));
        body.addView(jRow(L("توقّع مباراة", "Predict a match"), tPred + " / 1", dPred, "+3"));
        body.addView(jRow(L("انشر منشورًا أو فيديو", "Post something"), tPost + " / 1", dPost, "+5"));
        body.addView(jRow(L("ادعُ صديقًا", "Invite a friend"), tInv + " / 1", dInv, "+20"));

        // شروط هذا الأسبوع
        if (req != null && have != null) {
            body.addView(jHead(L("شروط الأسبوع", "This week's goals") + " " + wk));
            body.addView(jRow(L("أيام الدخول", "Login days"), null, have.optInt("login") >= req.optInt("login"), have.optInt("login") + " / " + req.optInt("login")));
            body.addView(jRow(L("توقّعات", "Predictions"), null, have.optInt("pred") >= req.optInt("pred"), have.optInt("pred") + " / " + req.optInt("pred")));
            body.addView(jRow(L("منشورات", "Posts"), null, have.optInt("post") >= req.optInt("post"), have.optInt("post") + " / " + req.optInt("post")));
            body.addView(jRow(L("تعليقات على منشورات مختلفة", "Comments on different posts"), null, have.optInt("comment") >= req.optInt("comment"), have.optInt("comment") + " / " + req.optInt("comment")));
            body.addView(jRow(L("دعوات ناجحة (تراكمية)", "Successful invites (cumulative)"), null, have.optInt("invites") >= req.optInt("invites"), have.optInt("invites") + " / " + req.optInt("invites")));
        }

        // جوائز الأسابيع
        body.addView(jHead(L("تقدّمك هذا الأسبوع", "Your progress")));
        JSONArray weeks = st.optJSONArray("weeks");
        LinearLayout wc = jCard();
        if (weeks != null) {
            for (int i = 0; i < weeks.length(); i++) {
                JSONObject w = weeks.optJSONObject(i);
                boolean cl = w.optBoolean("claimed");
                LinearLayout r = new LinearLayout(this);
                r.setOrientation(LinearLayout.HORIZONTAL);
                r.setGravity(Gravity.CENTER_VERTICAL);
                TextView a = tv(cl ? GOLD : 0xCCFFFFFF, 14, true);
                a.setText(L("جائزة الأسبوع", "Week prize") + " " + w.optInt("n"));
                r.addView(a, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView b = tv(cl ? GOLD : 0xB3FFFFFF, 14, true);
                b.setText((cl ? "✓ " : "") + w.optInt("prize") + " " + L("كورة", "Kora"));
                r.addView(b);
                wc.addView(r, jlp(0, 3, 0, 3));
            }
        }
        TextView note = tv(0xB3FFFFFF, 12, false);
        note.setText(L("تُصرف جائزة الأسبوع تلقائيًا عند اكتمال كل شروطه، ولا تُعوَّض إن فاتت", "A week's prize is paid automatically when all its goals are met, and can't be made up later"));
        wc.addView(note, jlp(0, 8, 0, 0));
        body.addView(wc, jlp(0, 0, 0, 4));

        jPrizes(body, st);
    }

    private void jPrizes(LinearLayout body, JSONObject st) {
        body.addView(jHead(L("الجائزة الكبرى", "Grand prize")));
        LinearLayout c = jCard();
        TextView n = tv(0xCCFFFFFF, 13, false);
        n.setText(L("لأول ثلاثة يكملون الأسابيع الأربعة بكل شروطها، وتُدفع على أربع دفعات أسبوعية فوق ما جمعوه", "For the first three to complete all four weeks, paid in four weekly parts on top of what they earned"));
        c.addView(n, jlp(0, 0, 0, 8));
        JSONObject p = st.optJSONObject("prizes");
        String[] lab = { L("المركز الأول", "1st place"), L("المركز الثاني", "2nd place"), L("المركز الثالث", "3rd place") };
        String[] ks = { "p1", "p2", "p3" };
        for (int i = 0; i < 3; i++) {
            LinearLayout r = new LinearLayout(this);
            r.setOrientation(LinearLayout.HORIZONTAL);
            TextView a = tv(0xFFFFFFFF, 14, true); a.setText(lab[i]);
            r.addView(a, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView b = tv(GOLD, 14, true); b.setText((p == null ? 0 : p.optInt(ks[i])) + " " + L("كورة", "Kora"));
            r.addView(b);
            c.addView(r, jlp(0, 3, 0, 3));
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
                ? L("مبروك! أنت من الفائزين. تُصرف الدفعات أسبوعيًا", "Congrats! You're a winner. Parts are paid weekly")
                : L("مبروك! أنت من الفائزين. جارٍ اعتماد جائزتك", "Congrats! You're a winner. Your prize is being approved"));
            m.setBackground(jbg(0x22F5C35A, GOLD, 12));
            m.setPadding(dp(10), dp(8), dp(10), dp(8));
            c.addView(m, jlp(0, 10, 0, 0));
        }
        body.addView(c, jlp(0, 0, 0, 4));
    }
}
