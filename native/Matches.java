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

abstract class Matches extends Leaderboard {
    // ===== من matches.js: التحديات الأسبوعية + نافذة التوقع + تحدّي الأصدقاء + مباريات الليلة/المباشرة =====
    protected final Set<String> predSet = new HashSet<String>();
    protected final Map<String, JSONObject> predMap = new HashMap<String, JSONObject>();
    protected JSONArray fcList = new JSONArray();
    protected String fcFilter = "all", fcFocus = null;
    protected Dialog fcDialog, chDialog, tmDialog, pgDialog;
    protected LinearLayout fcBody;
    protected TextView fcBadgeTv;
    protected Runnable afterPredict = null;
    protected String tmMode = "tonight";
    protected final android.os.Handler timerH = new android.os.Handler();

    // ---------- أدوات واجهة مشتركة (تستعملها الملفات اللاحقة) ----------
    protected GradientDrawable rbg(int fill, int stroke, int rDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(rDp));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }
    // ===== أسلوب زجاجي: خلفية شفافة متدرجة + حافة لامعة، ووهج ملوّن خلف الصفحة ليظهر الزجاج =====
    protected GradientDrawable glassBg(int rDp, int stroke) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] { 0x4D283C96, 0x47141E5A });
        g.setCornerRadius(dp(rDp));
        g.setStroke(Math.max(1, dp(1)), stroke);
        return g;
    }
    protected GradientDrawable glowLayer(int color, float cx, float cy, int rDp) {
        GradientDrawable g = new GradientDrawable();
        g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        g.setGradientCenter(cx, cy);
        g.setGradientRadius(dp(rDp));
        g.setColors(new int[] { color, color & 0x00FFFFFF });
        return g;
    }
    protected Drawable glowBg() {
        return new android.graphics.drawable.LayerDrawable(new Drawable[] {
            new ColorDrawable(0xFF070A26),
            glowLayer(0x2E3C64FF, 0.98f, 0.02f, 360),
            glowLayer(0x1A3C64FF, 0.10f, 0.75f, 320)
        });
    }

    protected String lqName(String code, String fallback) { return fallback; } // تعيد Leagues تعريفها بالأسماء العربية

    // زر زجاجي كحلي بحافة ذهبية (للأزرار على البطاقات الزجاجية)
    protected GradientDrawable btnGlass(int rDp, int strokeColor, int strokeDp) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] { 0x66466EFF, 0x33283CA0 });
        g.setCornerRadius(dp(rDp));
        g.setStroke(Math.max(1, dp(strokeDp)), strokeColor);
        return g;
    }
    protected LinearLayout.LayoutParams lpm(int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }
    protected LinearLayout.LayoutParams lpw(float w) { return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w); }
    protected TextView txt(String s, int color, int size, boolean bold) {
        TextView t = tv(color, size, bold);
        t.setText(liText(s, color, size));
        return t;
    }
    protected LinearLayout uRoot() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(dp(14), statusH() + dp(6), dp(14), navH() + dp(24));
        return r;
    }
    protected View uHeader(String title, int color, Runnable back) {
        LinearLayout h = new LinearLayout(this);
        h.setGravity(Gravity.CENTER_VERTICAL);
        if (back != null) h.addView(backBtn(back));
        TextView t = txt(title, color, 19, true);
        t.setPadding(dp(12), 0, dp(12), 0);
        h.addView(t, lpw(1f));
        h.setLayoutParams(lpm(0, 0, 0, 14));
        return h;
    }
    protected Dialog uFull(LinearLayout root) {
        Dialog d = sheetDialog(true);
        lbDirection(d);
        ScrollView sc = new ScrollView(this);
        sc.addView(root);
        d.setContentView(sc);
        d.show();
        return d;
    }
    protected View uEmpty(String s) { return lbEmpty(s); }
    protected View uLoading() { View v = new View(this); v.setMinimumHeight(dp(80)); return v; } // لا علامة تحميل ظاهرة: مساحة فارغة حتى تصل البيانات

    protected long isoMs(String iso) {
        try {
            if (iso == null || iso.length() < 19) return 0;
            String s = iso.replace(' ', 'T');
            String base = s.substring(0, 19);
            long off = 0;
            String rest = s.substring(19);
            int ti = Math.max(rest.lastIndexOf('+'), rest.lastIndexOf('-'));
            if (ti >= 0 && rest.length() >= ti + 3) {
                int sign = rest.charAt(ti) == '+' ? 1 : -1;
                String z = rest.substring(ti + 1).replace(":", "");
                int hh = Integer.parseInt(z.substring(0, 2));
                int mm = z.length() >= 4 ? Integer.parseInt(z.substring(2, 4)) : 0;
                off = sign * (hh * 60L + mm) * 60000L;
            }
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            return f.parse(base).getTime() - off;
        } catch (Exception e) { return 0; }
    }
    protected java.util.Locale dateLoc() { return isAr() ? new java.util.Locale("ar", "EG") : java.util.Locale.US; }
    protected String fmtTime(long ms) { return new SimpleDateFormat("HH:mm", dateLoc()).format(new Date(ms)); }
    protected String fmtDay(long ms) { return new SimpleDateFormat("EEEE d MMMM", dateLoc()).format(new Date(ms)); }
    protected String fmtDate(long ms) { return new SimpleDateFormat("d/M/yyyy", dateLoc()).format(new Date(ms)); }

    // ---------- مضيف الصفحات (المباريات/الرسائل) مع الشريط السفلي ----------
    protected void pgClose() {
        if (pgDialog != null) { try { pgDialog.dismiss(); } catch (Exception ignore) {} }
        pgDialog = null;
    }
    protected void pgOpen(View content, int active) {
        pgClose();
        final Dialog d = sheetDialog(true);
        lbDirection(d);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        View line = new View(this);
        line.setBackgroundColor(0x2EF5C35A);
        root.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        LinearLayout nav = new LinearLayout(this);
        nav.setBackgroundColor(NAVY);
        nav.setLayoutDirection(lDir());
        nav.setPadding(0, 0, 0, navH() - dp(8));
        String[] lb = { L("الرئيسية", "Home"), L("المباريات", "Matches"), L("فيديو", "Video"), L("الرسائل", "Messages"), L("الملف الشخصي", "Profile") };
        for (int i = 0; i < 5; i++) {
            final int k = i;
            View it = navItem(6 + i, lb[i], null, (6 + i) == active);
            it.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (k == 0) pgClose();
                    else if (k == 1) { if (active() != 7) showPage("matches"); }
                    else if (k == 2) openVideosTab();
                    else if (k == 3) { if (active() != 9) showPage("messages"); }
                    else showPage("profile");
                }
            });
            nav.addView(it, new LinearLayout.LayoutParams(0, dp(64), 1f));
        }
        root.addView(nav);
        pgActive = active;
        d.setContentView(root);
        pgDialog = d;
        d.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface di) { if (pgDialog == d) { pgDialog = null; onPageClosed(); } }
        });
        d.show();
    }
    protected int pgActive = 0;
    protected int active() { return pgActive; }
    protected void onPageClosed() {}

    protected void openMatchRoom(String id) { goWeb("room:" + id); }
    protected void createMatchRoom(String id) { goWeb("createroom:" + id); }

    // ---------- التوقعات ----------
    protected void loadPredictions() throws Exception {
        if (uid == null) return;
        JSONArray a = new JSONArray(get("match_predictions?select=*&user_id=eq." + uid));
        predSet.clear(); predMap.clear();
        for (int i = 0; i < a.length(); i++) {
            JSONObject p = a.getJSONObject(i);
            String k = String.valueOf(p.optLong("match_id"));
            predSet.add(k);
            predMap.put(k, p);
        }
    }

    // نافذة إدخال التوقع (showPredictionModal)
    protected void showPredictionModal(final long matchId, final String team1, final String team2) {
        final Dialog d = sheetDialog(false);
        lbDirection(d);
        ScrollView sc = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(22), dp(20), navH() + dp(16));
        GradientDrawable pbg = rbg(CARD, 0x1AFFFFFF, 0);
        pbg.setCornerRadii(new float[] { dp(22), dp(22), dp(22), dp(22), 0, 0, 0, 0 });
        box.setBackground(pbg);
        TextView ti = txt(tr("enterPredictionTitle", "أدخل توقعك للنتيجة", "Enter your score prediction"), GOLD, 18, true);
        ti.setGravity(Gravity.CENTER);
        box.addView(ti, lpm(0, 0, 0, 16));
        LinearLayout grp = new LinearLayout(this);
        grp.setOrientation(LinearLayout.VERTICAL);
        grp.setPadding(dp(16), dp(16), dp(16), dp(16));
        grp.setBackground(rbg(0x33000000, 0x0DFFFFFF, 16));
        final EditText[] in = new EditText[2];
        String[] names = { teamName(team1), teamName(team2) };
        for (int i = 0; i < 2; i++) {
            TextView l = txt("⚽ " + tr("goalsLabel", "أهداف", "Goals") + " " + names[i], Color.WHITE, 14, true);
            l.setPadding(0, i == 0 ? 0 : dp(14), 0, dp(8));
            grp.addView(l);
            in[i] = new EditText(this);
            in[i].setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            in[i].setFilters(new android.text.InputFilter[] { new android.text.InputFilter.LengthFilter(2) });
            in[i].setHint("0");
            in[i].setHintTextColor(MUTED);
            in[i].setTextColor(Color.WHITE);
            in[i].setTextSize(21);
            in[i].setTypeface(Typeface.DEFAULT_BOLD);
            in[i].setGravity(Gravity.CENTER);
            in[i].setBackground(rbg(NAVY, 0x1AFFFFFF, 12));
            in[i].setPadding(dp(10), dp(12), dp(10), dp(12));
            grp.addView(in[i], lpm(0, 0, 0, 0));
        }
        box.addView(grp, lpm(0, 0, 0, 18));
        final TextView sub = gpBtn(tr("submitPredictionBtn", "تأكيد التوقع", "Confirm prediction"), false, true);
        sub.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String s1 = in[0].getText().toString().trim(), s2 = in[1].getText().toString().trim();
                if (s1.length() == 0 || s2.length() == 0) { toast(tr("enterGoalsError", "أدخل عدد الأهداف للفريقين", "Enter goals for both teams")); return; }
                submitPrediction(d, sub, matchId, team1, team2, Integer.parseInt(s1), Integer.parseInt(s2));
            }
        });
        box.addView(sub, lpm(0, 0, 0, 10));
        TextView cn = gpBtn(tr("cancelBtn", "إلغاء", "Cancel"), true, true);
        cn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); } });
        box.addView(cn, lpm(0, 0, 0, 0));
        sc.addView(box);
        d.setContentView(sc);
        keyboardLift(d, sc);
        d.show();
    }

    protected void submitPrediction(final Dialog d, final TextView btn, final long matchId, final String t1, final String t2, final int s1, final int s2) {
        btn.setEnabled(false);
        btn.setText("⏳...");
        pool.execute(new Runnable() {
            @Override public void run() {
                String err = null;
                try {
                    String winner = s1 > s2 ? t1 : (s2 > s1 ? t2 : "draw");
                    String ps = t1 + " " + s1 + " - " + s2 + " " + t2 + " | " + tr("winnerLabel", "الفائز:", "Winner:") + " " + (winner.equals("draw") ? tr("drawMatch", "تعادل", "Draw") : winner);
                    JSONObject b = new JSONObject().put("user_id", uid).put("match_id", matchId).put("predicted_score", ps)
                        .put("predicted_home", s1).put("predicted_away", s2).put("points_awarded", 0);
                    send("POST", "match_predictions", new JSONArray().put(b).toString());
                } catch (Exception e) { err = String.valueOf(e.getMessage()); }
                final String fe = err;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (fe != null) {
                            btn.setEnabled(true);
                            btn.setText(tr("submitPredictionBtn", "تأكيد التوقع", "Confirm prediction"));
                            if (fe.indexOf("account_banned") >= 0) return;
                            toast((fe.indexOf("Tampering rejected") >= 0 || fe.indexOf("التلاعب") >= 0) ? tr("matchStartedError", "بدأت المباراة، لا يمكن التوقع", "The match has started") : tr("connectionError", "تعذّر الاتصال", "Connection error"));
                            return;
                        }
                        try {
                            String k = String.valueOf(matchId);
                            predSet.add(k);
                            predMap.put(k, new JSONObject().put("match_id", matchId).put("predicted_home", s1).put("predicted_away", s2));
                        } catch (Exception ignore) {}
                        d.dismiss();
                        toast(tr("predictionSuccess", "تم تسجيل توقعك ✅", "Prediction saved ✅"));
                        Runnable r = afterPredict;
                        afterPredict = null;
                        if (r != null) r.run();
                        refreshMatchViews();
                    }
                });
            }
        });
    }

    // يعيد رسم الشاشات المفتوحة بعد التوقع (تُملأ في Leagues)
    protected void refreshMatchViews() {
        if (chDialog != null) openChallengesScreen();
    }

    // ---------- التحديات الأسبوعية (openChallengesScreen) ----------
    protected void openChallengesScreen() {
        if (chDialog != null) { try { chDialog.dismiss(); } catch (Exception ignore) {} }
        final LinearLayout root = uRoot();
        root.addView(uHeader("🏆 " + tr("weeklyChallenges", "التحديات الأسبوعية", "Weekly challenges"), GOLD, new Runnable() { @Override public void run() { if (chDialog != null) chDialog.dismiss(); chDialog = null; } }));
        root.addView(uLoading());
        chDialog = uFull(root);
        pool.execute(new Runnable() {
            @Override public void run() {
                JSONArray ms = null;
                try { loadPredictions(); ms = new JSONArray(get("matches?select=*&status=neq.FINISHED&order=match_date.asc")); } catch (Exception ignore) {}
                final JSONArray fm = ms;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (chDialog == null) return;
                        root.removeAllViews();
                        root.addView(uHeader("🏆 " + tr("weeklyChallenges", "التحديات الأسبوعية", "Weekly challenges"), GOLD, new Runnable() { @Override public void run() { if (chDialog != null) chDialog.dismiss(); chDialog = null; } }));
                        root.addView(fcEntryView());
                        fcRefreshBadge();
                        int shown = 0;
                        if (fm != null) {
                            List<JSONObject> up = new ArrayList<JSONObject>();
                            for (int i = 0; i < fm.length(); i++) {
                                JSONObject m = fm.optJSONObject(i);
                                if (m == null || !"NOT_STARTED".equals(m.optString("status", "").trim().toUpperCase())) continue;
                                if ((System.currentTimeMillis() - isoMs(m.optString("match_date"))) / 3600000.0 > 4) continue;
                                up.add(m);
                            }
                            for (JSONObject m : up) { root.addView(challengeCard(m)); shown++; }
                        }
                        if (shown == 0) root.addView(uEmpty(tr("noMatchesAvailable", "لا توجد مباريات متاحة الآن", "No matches available now")));
                    }
                });
            }
        });
    }

    protected View challengeCard(final JSONObject m) {
        final long id = m.optLong("id");
        final String a = m.optString("team_a", ""), b = m.optString("team_b", "");
        long when = isoMs(m.optString("match_date"));
        boolean started = System.currentTimeMillis() + 3600000 >= when;
        boolean has = predSet.contains(String.valueOf(id));
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rbg(CARD, 0x0DFFFFFF, 12));
        LinearLayout top = new LinearLayout(this);
        top.setPadding(dp(15), dp(8), dp(15), dp(8));
        top.setBackgroundColor(0x0DFFFFFF);
        top.addView(txt(tr("matchStatus", "حالة المباراة:", "Status:") + " " + tr("statusNotStarted", "لم تبدأ", "Not started"), GOLD, 12, true), lpw(1f));
        top.addView(txt("📅 " + fmtDate(when) + " | 🕒 " + fmtTime(when), MUTED, 12, false));
        card.addView(top);
        LinearLayout teams = new LinearLayout(this);
        teams.setGravity(Gravity.CENTER_VERTICAL);
        teams.setPadding(dp(15), dp(15), dp(15), dp(10));
        TextView ta = txt(teamName(a), Color.WHITE, 16, true); ta.setGravity(Gravity.CENTER);
        TextView tb = txt(teamName(b), Color.WHITE, 16, true); tb.setGravity(Gravity.CENTER);
        TextView vs = txt("VS", GOLD, 18, true); vs.setPadding(dp(15), 0, dp(15), 0);
        teams.addView(ta, lpw(1f)); teams.addView(vs); teams.addView(tb, lpw(1f));
        card.addView(teams);
        LinearLayout acts = new LinearLayout(this);
        acts.setPadding(dp(15), 0, dp(15), dp(10));
        acts.addView(predictButton(id, a, b, has, started), lpw(1f));
        if (!started) { View fc = fcMatchButton(id); LinearLayout.LayoutParams fl = lpw(1f); fl.setMargins(dp(10), 0, 0, 0); acts.addView(fc, fl); }
        card.addView(acts);
        LinearLayout rooms = new LinearLayout(this);
        rooms.setOrientation(LinearLayout.VERTICAL);
        rooms.setPadding(dp(15), 0, dp(15), dp(15));
        TextView r1 = txt("💬 " + L("غرفة المباراة", "Match room"), GOLD, 14, true);
        r1.setGravity(Gravity.CENTER); r1.setBackground(rbg(0x0DFFFFFF, 0x59F5C35A, 12)); r1.setPadding(0, dp(11), 0, dp(11));
        r1.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openRoomsHub(); } });
        final TextView r2 = txt("➕ " + L("إنشاء غرفة", "Create room"), 0xFFCBD5E1, 13, true);
        r2.setGravity(Gravity.CENTER); r2.setBackground(rbg(0, 0x40FFFFFF, 12)); r2.setPadding(0, dp(10), 0, dp(10));
        applyCreateLock(r2, when - 60L * 60000L, "➕ " + L("إنشاء غرفة", "Create room"), new Runnable() { @Override public void run() { r2.setTextColor(0xFFCBD5E1); r2.setBackground(rbg(0, 0x40FFFFFF, 12)); } });
        r2.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { createMatchRoom(String.valueOf(id)); } });
        rooms.addView(r1, lpm(0, 0, 0, 0)); rooms.addView(r2, lpm(0, 8, 0, 0));
        card.addView(rooms);
        card.setLayoutParams(lpm(0, 0, 0, 15));
        return card;
    }


    // ===== قفل وعدّاد زر «إنشاء غرفة» قبل فتح الغرفة =====
    protected static class LockIc extends Drawable {
        final int px, color; final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        LockIc(int px, int color) { this.px = px; this.color = color; }
        @Override public int getIntrinsicWidth() { return px; }
        @Override public int getIntrinsicHeight() { return px; }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public void draw(Canvas c) {
            c.save(); c.translate(getBounds().left, getBounds().top); float sc = px / 24f; c.scale(sc, sc);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.8f); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); p.setColor(color);
            c.drawRoundRect(new RectF(5, 11, 19, 20), 2.5f, 2.5f, p);
            Path sh = new Path(); sh.moveTo(8, 11); sh.lineTo(8, 8); sh.cubicTo(8, 2.5f, 16, 2.5f, 16, 8); sh.lineTo(16, 11);
            c.drawPath(sh, p);
            c.restore();
        }
    }

    protected String roomCountdownText(long openMs) {
        long diff = openMs - System.currentTimeMillis();
        if (diff <= 0) return null;
        long mins = (diff + 59999L) / 60000L;
        if (mins >= 1440) return String.format(T("بعد %s يوم"), String.valueOf(mins / 1440));
        if (mins >= 60) {
            long h = mins / 60, m = mins % 60;
            if (m == 0) return String.format(T("بعد %s س"), String.valueOf(h));
            return String.format(T("بعد %1$s س و%2$s د"), String.valueOf(h), String.valueOf(m));
        }
        return String.format(T("بعد %s د"), String.valueOf(mins));
    }

    // يطبّق الشكل المقفل مع العدّاد، أو الشكل العادي عند حلول الموعد؛ ويتجدّد كل دقيقة
    protected void applyCreateLock(final TextView btn, final long openMs, final String normalText, final Runnable normalStyle) {
        String cd = roomCountdownText(openMs);
        if (cd == null) {
            btn.setCompoundDrawables(null, null, null, null);
            btn.setText(normalText);
            normalStyle.run();
            return;
        }
        btn.setText(L("إنشاء غرفة", "Create room") + "  |  " + cd);
        btn.setTextColor(GOLD);
        LockIc ic = new LockIc(dp(16), GOLD); ic.setBounds(0, 0, dp(16), dp(16));
        btn.setCompoundDrawablesRelative(ic, null, null, null);
        btn.setCompoundDrawablePadding(dp(6));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(20)); g.setColor(0x14F5C35A); g.setStroke(dp(1), 0x99F5C35A, dp(4), dp(3));
        btn.setBackground(g);
        btn.postDelayed(new Runnable() { @Override public void run() {
            if (btn.isAttachedToWindow()) applyCreateLock(btn, openMs, normalText, normalStyle);
        } }, 30000);
    }

    // زر التوقع: توقّع واكسب / تم التوقع / مغلق
    protected TextView predictButton(final long id, final String a, final String b, boolean has, boolean started) {
        TextView btn;
        if (has) {
            btn = txt(tr("btnPredicted", "تم التوقع", "Predicted"), GOLD, 15, true);
            btn.setBackground(rbg(0x33F5C35A, GOLD, 12));
        } else if (started) {
            btn = txt(tr("btnClosed", "مغلق", "Closed"), MUTED, 14, false);
            btn.setBackground(rbg(0x0DFFFFFF, 0xFF14206B, 12));
        } else {
            btn = txt(L("توقّع واكسب", "Predict & win"), Color.WHITE, 15, true);
            btn.setBackground(gpBtnBg(false));
            btn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { showPredictionModal(id, a, b); } });
        }
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(dp(8), dp(12), dp(8), dp(12));
        return btn;
    }

    // ---------- تحدّي الأصدقاء ----------
    protected void fcLoad() {
        try { fcList = new JSONArray(rpc("get_my_challenges", "{}")); } catch (Exception ignore) {}
    }
    protected int fcPending() {
        int n = 0;
        for (int i = 0; i < fcList.length(); i++) { JSONObject c = fcList.optJSONObject(i); if (c != null && "invited".equals(c.optString("my_status")) && "open".equals(c.optString("state"))) n++; }
        return n;
    }
    protected View fcEntryView() {
        LinearLayout b = new LinearLayout(this);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable fg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] { 0xFFE8A93A, 0xFFF5C35A });
        fg.setCornerRadius(dp(16));
        b.setBackground(fg);
        b.setElevation(dp(3));
        ImageView fi = new ImageView(this);
        fi.setImageDrawable(new Ic(46, 0xFF2A1D00, false, dp(24)));
        b.addView(fi, new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView ft = txt(L("تحدّياتي مع الأصدقاء", "My challenges with friends"), 0xFF2A1D00, 16, true);
        ft.setPaddingRelative(dp(10), 0, 0, 0);
        b.addView(ft, lpw(1f));
        fcBadgeTv = txt("", Color.WHITE, 13, true);
        fcBadgeTv.setGravity(Gravity.CENTER);
        fcBadgeTv.setMinWidth(dp(22));
        fcBadgeTv.setPadding(dp(6), 0, dp(6), 0);
        fcBadgeTv.setBackground(rbg(NAVY, 0, 11));
        fcBadgeTv.setVisibility(View.GONE);
        b.addView(fcBadgeTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(22)));
        b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openFriendChallenges(null); } });
        b.setLayoutParams(lpm(0, 0, 0, 14));
        return b;
    }
    protected void fcRefreshBadge() {
        pool.execute(new Runnable() {
            @Override public void run() {
                fcLoad();
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (fcBadgeTv == null) return;
                        int n = fcPending();
                        fcBadgeTv.setVisibility(n > 0 ? View.VISIBLE : View.GONE);
                        fcBadgeTv.setText(n > 0 ? String.valueOf(n) : "");
                    }
                });
            }
        });
    }
    protected View fcMatchButton(final long matchId) {
        TextView b = txt("👥 " + L("تحدَّ أصدقاءك", "Challenge friends"), GOLD, 14, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(8), dp(12), dp(8), dp(12));
        b.setBackground(btnGlass(14, GOLD, 2));
        b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { fcPicker(matchId); } });
        return b;
    }
    protected String fcNameOf(JSONObject u) {
        String a = u.optString("nickname_ar", ""), e = u.optString("nickname_en", "");
        String n = isAr() ? (a.length() > 0 ? a : e) : (e.length() > 0 ? e : a);
        return n.length() > 0 ? n : u.optString("username", "");
    }

    protected void fcPicker(final long matchId) {
        final Dialog d = sheetDialog(false);
        lbDirection(d);
        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(18), dp(16), navH() + dp(16));
        GradientDrawable pbg = rbg(NAVY, 0x4DF5C35A, 0);
        pbg.setCornerRadii(new float[] { dp(20), dp(20), dp(20), dp(20), 0, 0, 0, 0 });
        box.setBackground(pbg);
        box.addView(uLoading());
        ScrollView sc = new ScrollView(this);
        sc.addView(box);
        d.setContentView(sc);
        d.show();
        pool.execute(new Runnable() {
            @Override public void run() {
                final List<JSONObject> users = new ArrayList<JSONObject>();
                try {
                    JSONArray f = new JSONArray(get("user_follows?select=following_id&follower_id=eq." + uid + "&limit=200"));
                    StringBuilder ids = new StringBuilder();
                    for (int i = 0; i < f.length(); i++) { if (ids.length() > 0) ids.append(","); ids.append(f.getJSONObject(i).optString("following_id")); }
                    if (ids.length() > 0) {
                        JSONArray r = new JSONArray(get("public_profiles?select=user_id,nickname_ar,nickname_en,username,photo_url&user_id=in.(" + ids + ")"));
                        for (int i = 0; i < r.length(); i++) users.add(r.getJSONObject(i));
                    }
                } catch (Exception ignore) {}
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        box.removeAllViews();
                        if (users.isEmpty()) {
                            TextView e = txt(L("لا تتابع أحداً بعد. تابع أصدقاءك أولاً لتتمكن من تحدّيهم.", "You do not follow anyone yet. Follow your friends first to challenge them."), Color.WHITE, 15, true);
                            e.setGravity(Gravity.CENTER); e.setPadding(dp(10), dp(24), dp(10), dp(24));
                            box.addView(e);
                            TextView c = gpBtn(L("إغلاق", "Close"), true, true);
                            c.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); } });
                            box.addView(c);
                            return;
                        }
                        final Set<String> chosen = new HashSet<String>();
                        box.addView(txt(L("اختر أصدقاءك", "Pick your friends"), Color.WHITE, 17, true));
                        final TextView cnt = txt("", MUTED, 12, true);
                        cnt.setPadding(0, dp(4), 0, dp(12));
                        box.addView(cnt);
                        final TextView send = gpBtn(L("أرسل التحدي", "Send challenge"), false, false);
                        final Runnable sync = new Runnable() {
                            @Override public void run() {
                                cnt.setText(L("اخترت " + chosen.size() + T(" من 9"), chosen.size() + " of 9 selected"));
                                send.setEnabled(chosen.size() > 0);
                                send.setAlpha(chosen.size() > 0 ? 1f : 0.5f);
                            }
                        };
                        for (final JSONObject u : users) {
                            final String id = u.optString("user_id");
                            LinearLayout row = new LinearLayout(this_());
                            row.setGravity(Gravity.CENTER_VERTICAL);
                            row.setPadding(dp(10), dp(10), dp(10), dp(10));
                            row.setBackground(rbg(0x0DFFFFFF, 0x14FFFFFF, 14));
                            row.addView(lbAvatar(u.isNull("photo_url") ? "" : u.optString("photo_url"), initial(fcNameOf(u)), 40, 0xFF2C4BB5, false, 1));
                            LinearLayout nm = new LinearLayout(this_());
                            nm.setOrientation(LinearLayout.VERTICAL);
                            nm.setPadding(dp(12), 0, dp(12), 0);
                            nm.addView(txt(fcNameOf(u), Color.WHITE, 14, true));
                            nm.addView(txt("@" + u.optString("username", ""), 0xFFFFD98A, 12, false));
                            row.addView(nm, lpw(1f));
                            final TextView chk = txt("", NAVY, 14, true);
                            chk.setGravity(Gravity.CENTER);
                            chk.setBackground(oval(0x00000000, 0x4DFFFFFF));
                            row.addView(chk, new LinearLayout.LayoutParams(dp(24), dp(24)));
                            final LinearLayout frow = row;
                            row.setOnClickListener(new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    if (chosen.contains(id)) { chosen.remove(id); chk.setText(""); chk.setBackground(oval(0x00000000, 0x4DFFFFFF)); frow.setBackground(rbg(0x0DFFFFFF, 0x14FFFFFF, 14)); }
                                    else {
                                        if (chosen.size() >= 9) { toast(L("الحد الأقصى 9 أصدقاء", "Maximum 9 friends")); return; }
                                        chosen.add(id); chk.setText("✓"); chk.setBackground(oval(GOLD, GOLD)); frow.setBackground(rbg(0x0DFFFFFF, GOLD, 14));
                                    }
                                    sync.run();
                                }
                            });
                            box.addView(row, lpm(0, 0, 0, 8));
                        }
                        send.setOnClickListener(new View.OnClickListener() {
                            @Override public void onClick(View v) { fcSend(d, send, matchId, chosen); }
                        });
                        box.addView(send, lpm(0, 8, 0, 0));
                        sync.run();
                    }
                });
            }
        });
    }

    protected void fcSend(final Dialog d, final TextView send, final long matchId, final Set<String> chosen) {
        send.setEnabled(false);
        send.setText("⏳");
        pool.execute(new Runnable() {
            @Override public void run() {
                JSONObject res = null;
                try { res = new JSONObject(rpc("create_challenge", new JSONObject().put("p_match_id", matchId).put("p_invitees", new JSONArray(new ArrayList<String>(chosen))).toString())); } catch (Exception ignore) {}
                final JSONObject fr = res;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        send.setEnabled(true);
                        send.setText(L("أرسل التحدي", "Send challenge"));
                        if (fr == null) { toast(L("تعذّر الإرسال، حاول لاحقاً", "Could not send, try later")); return; }
                        String st = fr.optString("status", "");
                        if (st.equals("ok")) { d.dismiss(); toast(L("تم إرسال التحدي", "Challenge sent")); openFriendChallenges(fr.optString("id", null)); return; }
                        String msg;
                        if (st.equals("match_started")) msg = L("بدأت المباراة، لا يمكن إنشاء تحدٍّ", "The match has started");
                        else if (st.equals("predict_first")) msg = L("توقّع المباراة أولاً", "Predict the match first");
                        else if (st.equals("daily_limit")) msg = L("وصلت إلى حد 5 تحدّيات اليوم", "You reached 5 challenges today");
                        else if (st.equals("too_many")) msg = L("الحد الأقصى 9 أصدقاء", "Maximum 9 friends");
                        else if (st.equals("no_invitees")) msg = L("لا يمكن دعوة هؤلاء الأصدقاء", "These friends cannot be invited");
                        else msg = L("تعذّر الإرسال", "Could not send");
                        toast(msg);
                    }
                });
            }
        });
    }

    // صفحة تحدّياتي
    protected void openFriendChallenges(String focus) {
        fcFocus = focus;
        if (fcDialog != null) { try { fcDialog.dismiss(); } catch (Exception ignore) {} }
        fcBody = uRoot();
        fcBody.addView(uLoading());
        fcDialog = uFull(fcBody);
        fcDialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface di) { fcDialog = null; timerH.removeCallbacks(fcTick); fcRefreshBadge(); }
        });
        fcReload();
        timerH.removeCallbacks(fcTick);
        timerH.postDelayed(fcTick, 30000);
    }
    protected final Runnable fcTick = new Runnable() {
        @Override public void run() {
            if (fcDialog == null) return;
            fcReload();
            timerH.postDelayed(this, 30000);
        }
    };
    protected void fcReload() {
        pool.execute(new Runnable() {
            @Override public void run() {
                fcLoad();
                runOnUiThread(new Runnable() { @Override public void run() { fcRender(); } });
            }
        });
    }

    protected TextView fcChip(final String key, String label) {
        boolean on = fcFilter.equals(key);
        TextView c = txt(label, on ? 0xFFFFD98A : 0xFFA9B4E6, 14, on);
        c.setPadding(dp(16), dp(8), dp(16), dp(8));
        c.setBackground(rbg(on ? 0x29F5C35A : 0, on ? 0x73F5C35A : 0x24FFFFFF, 20));
        c.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { fcFilter = key; fcRender(); } });
        return c;
    }

    protected void fcRender() {
        if (fcBody == null || fcDialog == null) return;
        fcBody.removeAllViews();
        fcBody.addView(uHeader(L("تحدّياتي مع الأصدقاء", "My challenges with friends"), Color.WHITE, new Runnable() { @Override public void run() { if (fcDialog != null) fcDialog.dismiss(); } }));
        LinearLayout chips = new LinearLayout(this);
        chips.addView(fcChip("all", L("الكل", "All")));
        TextView c2 = fcChip("live", L("الجارية", "Active")), c3 = fcChip("done", L("المنتهية", "Finished"));
        chips.addView(c2, lpm(8, 0, 0, 0)); chips.addView(c3, lpm(8, 0, 0, 0));
        ((LinearLayout.LayoutParams) c2.getLayoutParams()).width = ViewGroup.LayoutParams.WRAP_CONTENT;
        ((LinearLayout.LayoutParams) c3.getLayoutParams()).width = ViewGroup.LayoutParams.WRAP_CONTENT;
        fcBody.addView(chips, lpm(0, 0, 0, 14));
        int shown = 0;
        for (int i = 0; i < fcList.length(); i++) {
            JSONObject c = fcList.optJSONObject(i);
            if (c == null) continue;
            String st = c.optString("state", "");
            if (!(fcFilter.equals("all") || (fcFilter.equals("live") ? !st.equals("settled") : st.equals("settled")))) continue;
            fcBody.addView(fcCard(c));
            shown++;
        }
        if (shown == 0) fcBody.addView(uEmpty(L("لا توجد تحدّيات هنا بعد. اضغط \"تحدَّ أصدقاءك\" على أي مباراة لتبدأ.", "No challenges yet. Tap \"Challenge friends\" on any match to start.")));
        TextView foot = txt(L("تتحدث الصفحة وحدها أثناء فتحها، والتحدّيات المنتهية تبقى هنا.", "This page updates by itself while open; finished challenges stay here."), 0xFF8D99CF, 12, false);
        foot.setGravity(Gravity.CENTER); foot.setPadding(dp(10), dp(6), dp(10), dp(6));
        fcBody.addView(foot);
    }

    protected String memberName(JSONObject m) {
        String a = m.isNull("name_ar") ? "" : m.optString("name_ar", ""), e = m.isNull("name_en") ? "" : m.optString("name_en", "");
        String n = isAr() ? (a.length() > 0 ? a : e) : (e.length() > 0 ? e : a);
        return n.length() > 0 ? n : (m.isNull("username") ? "" : m.optString("username", ""));
    }

    // ---------- تصميم بطاقة التحدّي (كحلي وذهبي) ----------
    protected LinearLayout.LayoutParams fcLp(int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }
    protected View fcCrest(String team, int sz) {
        String ck = team == null ? "" : team.trim().toLowerCase();
        String u = TEAM_CREST.get(ck);
        return lbAvatar(u == null ? "" : u, initial(teamName(team)), sz, 0x40FFFFFF, true, 1);
    }
    // أرقام النتيجة: كل رقم في خانة، وصاحب الأرض أولًا مهما كان اتجاه اللغة
    protected View fcScoreBoxes(int h, int a, int sp, boolean gold) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER);
        TextView t1 = txt(String.valueOf(h), gold ? GOLD : Color.WHITE, sp, true);
        TextView t2 = txt(String.valueOf(a), gold ? GOLD : Color.WHITE, sp, true);
        TextView d = txt("-", 0xFF6F7BB8, Math.max(12, sp - 4), false);
        t1.setGravity(Gravity.CENTER); t2.setGravity(Gravity.CENTER);
        if (!gold) {
            t1.setBackground(rbg(0xFF1D2766, 0xFF39448A, 8)); t2.setBackground(rbg(0xFF1D2766, 0xFF39448A, 8));
            t1.setPadding(dp(8), dp(3), dp(8), dp(3)); t2.setPadding(dp(8), dp(3), dp(8), dp(3));
            t1.setMinWidth(dp(26)); t2.setMinWidth(dp(26));
            r.addView(t1, fcLp(0, 0, 0, 0)); r.addView(d, fcLp(5, 0, 5, 0)); r.addView(t2, fcLp(0, 0, 0, 0));
        } else {
            r.addView(t1, fcLp(0, 0, 0, 0)); r.addView(d, fcLp(8, 0, 8, 0)); r.addView(t2, fcLp(0, 0, 0, 0));
        }
        return r;
    }
    protected TextView fcBadgeTv;
    protected Runnable afterPredict = null;
    protected String tmMode = "tonight";
    protected final android.os.Handler timerH = new android.os.Handler();

    // ---------- أدوات واجهة مشتركة (تستعملها الملفات اللاحقة) ----------
    protected GradientDrawable rbg(int fill, int stroke, int rDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(rDp));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }
    // ===== أسلوب زجاجي: خلفية شفافة متدرجة + حافة لامعة، ووهج ملوّن خلف الصفحة ليظهر الزجاج =====
    protected GradientDrawable glassBg(int rDp, int stroke) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] { 0x4D283C96, 0x47141E5A });
        g.setCornerRadius(dp(rDp));
        g.setStroke(Math.max(1, dp(1)), stroke);
        return g;
    }
    protected GradientDrawable glowLayer(int color, float cx, float cy, int rDp) {
        GradientDrawable g = new GradientDrawable();
        g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        g.setGradientCenter(cx, cy);
        g.setGradientRadius(dp(rDp));
        g.setColors(new int[] { color, color & 0x00FFFFFF });
        return g;
    }
    protected Drawable glowBg() {
        return new android.graphics.drawable.LayerDrawable(new Drawable[] {
            new ColorDrawable(0xFF070A26),
            glowLayer(0x2E3C64FF, 0.98f, 0.02f, 360),
            glowLayer(0x1A3C64FF, 0.10f, 0.75f, 320)
        });
    }

    protected String lqName(String code, String fallback) { return fallback; } // تعيد Leagues تعريفها بالأسماء العربية

    // زر زجاجي كحلي بحافة ذهبية (للأزرار على البطاقات الزجاجية)
    protected GradientDrawable btnGlass(int rDp, int strokeColor, int strokeDp) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] { 0x66466EFF, 0x33283CA0 });
        g.setCornerRadius(dp(rDp));
        g.setStroke(Math.max(1, dp(strokeDp)), strokeColor);
        return g;
    }
    protected LinearLayout.LayoutParams lpm(int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }
    protected LinearLayout.LayoutParams lpw(float w) { return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w); }
    protected TextView txt(String s, int color, int size, boolean bold) {
        TextView t = tv(color, size, bold);
        t.setText(liText(s, color, size));
        return t;
    }
    protected LinearLayout uRoot() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(dp(14), statusH() + dp(6), dp(14), navH() + dp(24));
        return r;
    }
    protected View uHeader(String title, int color, Runnable back) {
        LinearLayout h = new LinearLayout(this);
        h.setGravity(Gravity.CENTER_VERTICAL);
        if (back != null) h.addView(backBtn(back));
        TextView t = txt(title, color, 19, true);
        t.setPadding(dp(12), 0, dp(12), 0);
        h.addView(t, lpw(1f));
        h.setLayoutParams(lpm(0, 0, 0, 14));
        return h;
    }
    protected Dialog uFull(LinearLayout root) {
        Dialog d = sheetDialog(true);
        lbDirection(d);
        ScrollView sc = new ScrollView(this);
        sc.addView(root);
        d.setContentView(sc);
        d.show();
        return d;
    }
    protected View uEmpty(String s) { return lbEmpty(s); }
    protected View uLoading() { View v = new View(this); v.setMinimumHeight(dp(80)); return v; } // لا علامة تحميل ظاهرة: مساحة فارغة حتى تصل البيانات

    protected long isoMs(String iso) {
        try {
            if (iso == null || iso.length() < 19) return 0;
            String s = iso.replace(' ', 'T');
            String base = s.substring(0, 19);
            long off = 0;
            String rest = s.substring(19);
            int ti = Math.max(rest.lastIndexOf('+'), rest.lastIndexOf('-'));
            if (ti >= 0 && rest.length() >= ti + 3) {
                int sign = rest.charAt(ti) == '+' ? 1 : -1;
                String z = rest.substring(ti + 1).replace(":", "");
                int hh = Integer.parseInt(z.substring(0, 2));
                int mm = z.length() >= 4 ? Integer.parseInt(z.substring(2, 4)) : 0;
                off = sign * (hh * 60L + mm) * 60000L;
            }
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            return f.parse(base).getTime() - off;
        } catch (Exception e) { return 0; }
    }
    protected java.util.Locale dateLoc() { return isAr() ? new java.util.Locale("ar", "EG") : java.util.Locale.US; }
    protected String fmtTime(long ms) { return new SimpleDateFormat("HH:mm", dateLoc()).format(new Date(ms)); }
    protected String fmtDay(long ms) { return new SimpleDateFormat("EEEE d MMMM", dateLoc()).format(new Date(ms)); }
    protected String fmtDate(long ms) { return new SimpleDateFormat("d/M/yyyy", dateLoc()).format(new Date(ms)); }

    // ---------- مضيف الصفحات (المباريات/الرسائل) مع الشريط السفلي ----------
    protected void pgClose() {
        if (pgDialog != null) { try { pgDialog.dismiss(); } catch (Exception ignore) {} }
        pgDialog = null;
    }
    protected void pgOpen(View content, int active) {
        pgClose();
        final Dialog d = sheetDialog(true);
        lbDirection(d);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        View line = new View(this);
        line.setBackgroundColor(0x2EF5C35A);
        root.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        LinearLayout nav = new LinearLayout(this);
        nav.setBackgroundColor(NAVY);
        nav.setLayoutDirection(lDir());
        nav.setPadding(0, 0, 0, navH() - dp(8));
        String[] lb = { L("الرئيسية", "Home"), L("المباريات", "Matches"), L("فيديو", "Video"), L("الرسائل", "Messages"), L("الملف الشخصي", "Profile") };
        for (int i = 0; i < 5; i++) {
            final int k = i;
            View it = navItem(6 + i, lb[i], null, (6 + i) == active);
            it.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (k == 0) pgClose();
                    else if (k == 1) { if (active() != 7) showPage("matches"); }
                    else if (k == 2) openVideosTab();
                    else if (k == 3) { if (active() != 9) showPage("messages"); }
                    else showPage("profile");
                }
            });
            nav.addView(it, new LinearLayout.LayoutParams(0, dp(64), 1f));
        }
        root.addView(nav);
        pgActive = active;
        d.setContentView(root);
        pgDialog = d;
        d.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface di) { if (pgDialog == d) { pgDialog = null; onPageClosed(); } }
        });
        d.show();
    }
    protected int pgActive = 0;
    protected int active() { return pgActive; }
    protected void onPageClosed() {}

    protected void openMatchRoom(String id) { goWeb("room:" + id); }
    protected void createMatchRoom(String id) { goWeb("createroom:" + id); }

    // ---------- التوقعات ----------
    protected void loadPredictions() throws Exception {
        if (uid == null) return;
        JSONArray a = new JSONArray(get("match_predictions?select=*&user_id=eq." + uid));
        predSet.clear(); predMap.clear();
        for (int i = 0; i < a.length(); i++) {
            JSONObject p = a.getJSONObject(i);
            String k = String.valueOf(p.optLong("match_id"));
            predSet.add(k);
            predMap.put(k, p);
        }
    }

    // نافذة إدخال التوقع (showPredictionModal)
    protected void showPredictionModal(final long matchId, final String team1, final String team2) {
        final Dialog d = sheetDialog(false);
        lbDirection(d);
        ScrollView sc = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(22), dp(20), navH() + dp(16));
        GradientDrawable pbg = rbg(CARD, 0x1AFFFFFF, 0);
        pbg.setCornerRadii(new float[] { dp(22), dp(22), dp(22), dp(22), 0, 0, 0, 0 });
        box.setBackground(pbg);
        TextView ti = txt(tr("enterPredictionTitle", "أدخل توقعك للنتيجة", "Enter your score prediction"), GOLD, 18, true);
        ti.setGravity(Gravity.CENTER);
        box.addView(ti, lpm(0, 0, 0, 16));
        LinearLayout grp = new LinearLayout(this);
        grp.setOrientation(LinearLayout.VERTICAL);
        grp.setPadding(dp(16), dp(16), dp(16), dp(16));
        grp.setBackground(rbg(0x33000000, 0x0DFFFFFF, 16));
        final EditText[] in = new EditText[2];
        String[] names = { teamName(team1), teamName(team2) };
        for (int i = 0; i < 2; i++) {
            TextView l = txt("⚽ " + tr("goalsLabel", "أهداف", "Goals") + " " + names[i], Color.WHITE, 14, true);
            l.setPadding(0, i == 0 ? 0 : dp(14), 0, dp(8));
            grp.addView(l);
            in[i] = new EditText(this);
            in[i].setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            in[i].setFilters(new android.text.InputFilter[] { new android.text.InputFilter.LengthFilter(2) });
            in[i].setHint("0");
            in[i].setHintTextColor(MUTED);
            in[i].setTextColor(Color.WHITE);
            in[i].setTextSize(21);
            in[i].setTypeface(Typeface.DEFAULT_BOLD);
            in[i].setGravity(Gravity.CENTER);
            in[i].setBackground(rbg(NAVY, 0x1AFFFFFF, 12));
            in[i].setPadding(dp(10), dp(12), dp(10), dp(12));
            grp.addView(in[i], lpm(0, 0, 0, 0));
        }
        box.addView(grp, lpm(0, 0, 0, 18));
        final TextView sub = gpBtn(tr("submitPredictionBtn", "تأكيد التوقع", "Confirm prediction"), false, true);
        sub.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String s1 = in[0].getText().toString().trim(), s2 = in[1].getText().toString().trim();
                if (s1.length() == 0 || s2.length() == 0) { toast(tr("enterGoalsError", "أدخل عدد الأهداف للفريقين", "Enter goals for both teams")); return; }
                submitPrediction(d, sub, matchId, team1, team2, Integer.parseInt(s1), Integer.parseInt(s2));
            }
        });
        box.addView(sub, lpm(0, 0, 0, 10));
        TextView cn = gpBtn(tr("cancelBtn", "إلغاء", "Cancel"), true, true);
        cn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); } });
        box.addView(cn, lpm(0, 0, 0, 0));
        sc.addView(box);
        d.setContentView(sc);
        keyboardLift(d, sc);
        d.show();
    }

    protected void submitPrediction(final Dialog d, final TextView btn, final long matchId, final String t1, final String t2, final int s1, final int s2) {
        btn.setEnabled(false);
        btn.setText("⏳...");
        pool.execute(new Runnable() {
            @Override public void run() {
                String err = null;
                try {
                    String winner = s1 > s2 ? t1 : (s2 > s1 ? t2 : "draw");
                    String ps = t1 + " " + s1 + " - " + s2 + " " + t2 + " | " + tr("winnerLabel", "الفائز:", "Winner:") + " " + (winner.equals("draw") ? tr("drawMatch", "تعادل", "Draw") : winner);
                    JSONObject b = new JSONObject().put("user_id", uid).put("match_id", matchId).put("predicted_score", ps)
                        .put("predicted_home", s1).put("predicted_away", s2).put("points_awarded", 0);
                    send("POST", "match_predictions", new JSONArray().put(b).toString());
                } catch (Exception e) { err = String.valueOf(e.getMessage()); }
                final String fe = err;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (fe != null) {
                            btn.setEnabled(true);
                            btn.setText(tr("submitPredictionBtn", "تأكيد التوقع", "Confirm prediction"));
                            if (fe.indexOf("account_banned") >= 0) return;
                            toast((fe.indexOf("Tampering rejected") >= 0 || fe.indexOf("التلاعب") >= 0) ? tr("matchStartedError", "بدأت المباراة، لا يمكن التوقع", "The match has started") : tr("connectionError", "تعذّر الاتصال", "Connection error"));
                            return;
                        }
                        try {
                            String k = String.valueOf(matchId);
                            predSet.add(k);
                            predMap.put(k, new JSONObject().put("match_id", matchId).put("predicted_home", s1).put("predicted_away", s2));
                        } catch (Exception ignore) {}
                        d.dismiss();
                        toast(tr("predictionSuccess", "تم تسجيل توقعك ✅", "Prediction saved ✅"));
                        Runnable r = afterPredict;
                        afterPredict = null;
                        if (r != null) r.run();
                        refreshMatchViews();
                    }
                });
            }
        });
    }

    // يعيد رسم الشاشات المفتوحة بعد التوقع (تُملأ في Leagues)
    protected void refreshMatchViews() {
        if (chDialog != null) openChallengesScreen();
    }

    // ---------- التحديات الأسبوعية (openChallengesScreen) ----------
    protected void openChallengesScreen() {
        if (chDialog != null) { try { chDialog.dismiss(); } catch (Exception ignore) {} }
        final LinearLayout root = uRoot();
        root.addView(uHeader("🏆 " + tr("weeklyChallenges", "التحديات الأسبوعية", "Weekly challenges"), GOLD, new Runnable() { @Override public void run() { if (chDialog != null) chDialog.dismiss(); chDialog = null; } }));
        root.addView(uLoading());
        chDialog = uFull(root);
        pool.execute(new Runnable() {
            @Override public void run() {
                JSONArray ms = null;
                try { loadPredictions(); ms = new JSONArray(get("matches?select=*&status=neq.FINISHED&order=match_date.asc")); } catch (Exception ignore) {}
                final JSONArray fm = ms;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (chDialog == null) return;
                        root.removeAllViews();
                        root.addView(uHeader("🏆 " + tr("weeklyChallenges", "التحديات الأسبوعية", "Weekly challenges"), GOLD, new Runnable() { @Override public void run() { if (chDialog != null) chDialog.dismiss(); chDialog = null; } }));
                        root.addView(fcEntryView());
                        fcRefreshBadge();
                        int shown = 0;
                        if (fm != null) {
                            List<JSONObject> up = new ArrayList<JSONObject>();
                            for (int i = 0; i < fm.length(); i++) {
                                JSONObject m = fm.optJSONObject(i);
                                if (m == null || !"NOT_STARTED".equals(m.optString("status", "").trim().toUpperCase())) continue;
                                if ((System.currentTimeMillis() - isoMs(m.optString("match_date"))) / 3600000.0 > 4) continue;
                                up.add(m);
                            }
                            for (JSONObject m : up) { root.addView(challengeCard(m)); shown++; }
                        }
                        if (shown == 0) root.addView(uEmpty(tr("noMatchesAvailable", "لا توجد مباريات متاحة الآن", "No matches available now")));
                    }
                });
            }
        });
    }

    protected View challengeCard(final JSONObject m) {
        final long id = m.optLong("id");
        final String a = m.optString("team_a", ""), b = m.optString("team_b", "");
        long when = isoMs(m.optString("match_date"));
        boolean started = System.currentTimeMillis() + 3600000 >= when;
        boolean has = predSet.contains(String.valueOf(id));
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rbg(CARD, 0x0DFFFFFF, 12));
        LinearLayout top = new LinearLayout(this);
        top.setPadding(dp(15), dp(8), dp(15), dp(8));
        top.setBackgroundColor(0x0DFFFFFF);
        top.addView(txt(tr("matchStatus", "حالة المباراة:", "Status:") + " " + tr("statusNotStarted", "لم تبدأ", "Not started"), GOLD, 12, true), lpw(1f));
        top.addView(txt("📅 " + fmtDate(when) + " | 🕒 " + fmtTime(when), MUTED, 12, false));
        card.addView(top);
        LinearLayout teams = new LinearLayout(this);
        teams.setGravity(Gravity.CENTER_VERTICAL);
        teams.setPadding(dp(15), dp(15), dp(15), dp(10));
        TextView ta = txt(teamName(a), Color.WHITE, 16, true); ta.setGravity(Gravity.CENTER);
        TextView tb = txt(teamName(b), Color.WHITE, 16, true); tb.setGravity(Gravity.CENTER);
        TextView vs = txt("VS", GOLD, 18, true); vs.setPadding(dp(15), 0, dp(15), 0);
        teams.addView(ta, lpw(1f)); teams.addView(vs); teams.addView(tb, lpw(1f));
        card.addView(teams);
        LinearLayout acts = new LinearLayout(this);
        acts.setPadding(dp(15), 0, dp(15), dp(10));
        acts.addView(predictButton(id, a, b, has, started), lpw(1f));
        if (!started) { View fc = fcMatchButton(id); LinearLayout.LayoutParams fl = lpw(1f); fl.setMargins(dp(10), 0, 0, 0); acts.addView(fc, fl); }
        card.addView(acts);
        LinearLayout rooms = new LinearLayout(this);
        rooms.setOrientation(LinearLayout.VERTICAL);
        rooms.setPadding(dp(15), 0, dp(15), dp(15));
        TextView r1 = txt("💬 " + L("غرفة المباراة", "Match room"), GOLD, 14, true);
        r1.setGravity(Gravity.CENTER); r1.setBackground(rbg(0x0DFFFFFF, 0x59F5C35A, 12)); r1.setPadding(0, dp(11), 0, dp(11));
        r1.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openRoomsHub(); } });
        final TextView r2 = txt("➕ " + L("إنشاء غرفة", "Create room"), 0xFFCBD5E1, 13, true);
        r2.setGravity(Gravity.CENTER); r2.setBackground(rbg(0, 0x40FFFFFF, 12)); r2.setPadding(0, dp(10), 0, dp(10));
        applyCreateLock(r2, when - 60L * 60000L, "➕ " + L("إنشاء غرفة", "Create room"), new Runnable() { @Override public void run() { r2.setTextColor(0xFFCBD5E1); r2.setBackground(rbg(0, 0x40FFFFFF, 12)); } });
        r2.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { createMatchRoom(String.valueOf(id)); } });
        rooms.addView(r1, lpm(0, 0, 0, 0)); rooms.addView(r2, lpm(0, 8, 0, 0));
        card.addView(rooms);
        card.setLayoutParams(lpm(0, 0, 0, 15));
        return card;
    }


    // ===== قفل وعدّاد زر «إنشاء غرفة» قبل فتح الغرفة =====
    protected static class LockIc extends Drawable {
        final int px, color; final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        LockIc(int px, int color) { this.px = px; this.color = color; }
        @Override public int getIntrinsicWidth() { return px; }
        @Override public int getIntrinsicHeight() { return px; }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public void draw(Canvas c) {
            c.save(); c.translate(getBounds().left, getBounds().top); float sc = px / 24f; c.scale(sc, sc);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.8f); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); p.setColor(color);
            c.drawRoundRect(new RectF(5, 11, 19, 20), 2.5f, 2.5f, p);
            Path sh = new Path(); sh.moveTo(8, 11); sh.lineTo(8, 8); sh.cubicTo(8, 2.5f, 16, 2.5f, 16, 8); sh.lineTo(16, 11);
            c.drawPath(sh, p);
            c.restore();
        }
    }

    protected String roomCountdownText(long openMs) {
        long diff = openMs - System.currentTimeMillis();
        if (diff <= 0) return null;
        long mins = (diff + 59999L) / 60000L;
        if (mins >= 1440) return String.format(T("بعد %s يوم"), String.valueOf(mins / 1440));
        if (mins >= 60) {
            long h = mins / 60, m = mins % 60;
            if (m == 0) return String.format(T("بعد %s س"), String.valueOf(h));
            return String.format(T("بعد %1$s س و%2$s د"), String.valueOf(h), String.valueOf(m));
        }
        return String.format(T("بعد %s د"), String.valueOf(mins));
    }

    // يطبّق الشكل المقفل مع العدّاد، أو الشكل العادي عند حلول الموعد؛ ويتجدّد كل دقيقة
    protected void applyCreateLock(final TextView btn, final long openMs, final String normalText, final Runnable normalStyle) {
        String cd = roomCountdownText(openMs);
        if (cd == null) {
            btn.setCompoundDrawables(null, null, null, null);
            btn.setText(normalText);
            normalStyle.run();
            return;
        }
        btn.setText(L("إنشاء غرفة", "Create room") + "  |  " + cd);
        btn.setTextColor(GOLD);
        LockIc ic = new LockIc(dp(16), GOLD); ic.setBounds(0, 0, dp(16), dp(16));
        btn.setCompoundDrawablesRelative(ic, null, null, null);
        btn.setCompoundDrawablePadding(dp(6));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(20)); g.setColor(0x14F5C35A); g.setStroke(dp(1), 0x99F5C35A, dp(4), dp(3));
        btn.setBackground(g);
        btn.postDelayed(new Runnable() { @Override public void run() {
            if (btn.isAttachedToWindow()) applyCreateLock(btn, openMs, normalText, normalStyle);
        } }, 30000);
    }

    // زر التوقع: توقّع واكسب / تم التوقع / مغلق
    protected TextView predictButton(final long id, final String a, final String b, boolean has, boolean started) {
        TextView btn;
        if (has) {
            btn = txt(tr("btnPredicted", "تم التوقع", "Predicted"), GOLD, 15, true);
            btn.setBackground(rbg(0x33F5C35A, GOLD, 12));
        } else if (started) {
            btn = txt(tr("btnClosed", "مغلق", "Closed"), MUTED, 14, false);
            btn.setBackground(rbg(0x0DFFFFFF, 0xFF14206B, 12));
        } else {
            btn = txt(L("توقّع واكسب", "Predict & win"), Color.WHITE, 15, true);
            btn.setBackground(gpBtnBg(false));
            btn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { showPredictionModal(id, a, b); } });
        }
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(dp(8), dp(12), dp(8), dp(12));
        return btn;
    }

    // ---------- تحدّي الأصدقاء ----------
    protected void fcLoad() {
        try { fcList = new JSONArray(rpc("get_my_challenges", "{}")); } catch (Exception ignore) {}
    }
    protected int fcPending() {
        int n = 0;
        for (int i = 0; i < fcList.length(); i++) { JSONObject c = fcList.optJSONObject(i); if (c != null && "invited".equals(c.optString("my_status")) && "open".equals(c.optString("state"))) n++; }
        return n;
    }
    protected View fcEntryView() {
        LinearLayout b = new LinearLayout(this);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable fg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] { 0xFFE8A93A, 0xFFF5C35A });
        fg.setCornerRadius(dp(16));
        b.setBackground(fg);
        b.setElevation(dp(3));
        ImageView fi = new ImageView(this);
        fi.setImageDrawable(new Ic(46, 0xFF2A1D00, false, dp(24)));
        b.addView(fi, new LinearLayout.LayoutParams(dp(24), dp(24)));
        TextView ft = txt(L("تحدّياتي مع الأصدقاء", "My challenges with friends"), 0xFF2A1D00, 16, true);
        ft.setPaddingRelative(dp(10), 0, 0, 0);
        b.addView(ft, lpw(1f));
        fcBadgeTv = txt("", Color.WHITE, 13, true);
        fcBadgeTv.setGravity(Gravity.CENTER);
        fcBadgeTv.setMinWidth(dp(22));
        fcBadgeTv.setPadding(dp(6), 0, dp(6), 0);
        fcBadgeTv.setBackground(rbg(NAVY, 0, 11));
        fcBadgeTv.setVisibility(View.GONE);
        b.addView(fcBadgeTv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(22)));
        b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openFriendChallenges(null); } });
        b.setLayoutParams(lpm(0, 0, 0, 14));
        return b;
    }
    protected void fcRefreshBadge() {
        pool.execute(new Runnable() {
            @Override public void run() {
                fcLoad();
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (fcBadgeTv == null) return;
                        int n = fcPending();
                        fcBadgeTv.setVisibility(n > 0 ? View.VISIBLE : View.GONE);
                        fcBadgeTv.setText(n > 0 ? String.valueOf(n) : "");
                    }
                });
            }
        });
    }
    protected View fcMatchButton(final long matchId) {
        TextView b = txt("👥 " + L("تحدَّ أصدقاءك", "Challenge friends"), GOLD, 14, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(8), dp(12), dp(8), dp(12));
        b.setBackground(btnGlass(14, GOLD, 2));
        b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { fcPicker(matchId); } });
        return b;
    }
    protected String fcNameOf(JSONObject u) {
        String a = u.optString("nickname_ar", ""), e = u.optString("nickname_en", "");
        String n = isAr() ? (a.length() > 0 ? a : e) : (e.length() > 0 ? e : a);
        return n.length() > 0 ? n : u.optString("username", "");
    }

    protected void fcPicker(final long matchId) {
        final Dialog d = sheetDialog(false);
        lbDirection(d);
        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(18), dp(16), navH() + dp(16));
        GradientDrawable pbg = rbg(NAVY, 0x4DF5C35A, 0);
        pbg.setCornerRadii(new float[] { dp(20), dp(20), dp(20), dp(20), 0, 0, 0, 0 });
        box.setBackground(pbg);
        box.addView(uLoading());
        ScrollView sc = new ScrollView(this);
        sc.addView(box);
        d.setContentView(sc);
        d.show();
        pool.execute(new Runnable() {
            @Override public void run() {
                final List<JSONObject> users = new ArrayList<JSONObject>();
                try {
                    JSONArray f = new JSONArray(get("user_follows?select=following_id&follower_id=eq." + uid + "&limit=200"));
                    StringBuilder ids = new StringBuilder();
                    for (int i = 0; i < f.length(); i++) { if (ids.length() > 0) ids.append(","); ids.append(f.getJSONObject(i).optString("following_id")); }
                    if (ids.length() > 0) {
                        JSONArray r = new JSONArray(get("public_profiles?select=user_id,nickname_ar,nickname_en,username,photo_url&user_id=in.(" + ids + ")"));
                        for (int i = 0; i < r.length(); i++) users.add(r.getJSONObject(i));
                    }
                } catch (Exception ignore) {}
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        box.removeAllViews();
                        if (users.isEmpty()) {
                            TextView e = txt(L("لا تتابع أحداً بعد. تابع أصدقاءك أولاً لتتمكن من تحدّيهم.", "You do not follow anyone yet. Follow your friends first to challenge them."), Color.WHITE, 15, true);
                            e.setGravity(Gravity.CENTER); e.setPadding(dp(10), dp(24), dp(10), dp(24));
                            box.addView(e);
                            TextView c = gpBtn(L("إغلاق", "Close"), true, true);
                            c.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); } });
                            box.addView(c);
                            return;
                        }
                        final Set<String> chosen = new HashSet<String>();
                        box.addView(txt(L("اختر أصدقاءك", "Pick your friends"), Color.WHITE, 17, true));
                        final TextView cnt = txt("", MUTED, 12, true);
                        cnt.setPadding(0, dp(4), 0, dp(12));
                        box.addView(cnt);
                        final TextView send = gpBtn(L("أرسل التحدي", "Send challenge"), false, false);
                        final Runnable sync = new Runnable() {
                            @Override public void run() {
                                cnt.setText(L("اخترت " + chosen.size() + T(" من 9"), chosen.size() + " of 9 selected"));
                                send.setEnabled(chosen.size() > 0);
                                send.setAlpha(chosen.size() > 0 ? 1f : 0.5f);
                            }
                        };
                        for (final JSONObject u : users) {
                            final String id = u.optString("user_id");
                            LinearLayout row = new LinearLayout(this_());
                            row.setGravity(Gravity.CENTER_VERTICAL);
                            row.setPadding(dp(10), dp(10), dp(10), dp(10));
                            row.setBackground(rbg(0x0DFFFFFF, 0x14FFFFFF, 14));
                            row.addView(lbAvatar(u.isNull("photo_url") ? "" : u.optString("photo_url"), initial(fcNameOf(u)), 40, 0xFF2C4BB5, false, 1));
                            LinearLayout nm = new LinearLayout(this_());
                            nm.setOrientation(LinearLayout.VERTICAL);
                            nm.setPadding(dp(12), 0, dp(12), 0);
                            nm.addView(txt(fcNameOf(u), Color.WHITE, 14, true));
                            nm.addView(txt("@" + u.optString("username", ""), 0xFFFFD98A, 12, false));
                            row.addView(nm, lpw(1f));
                            final TextView chk = txt("", NAVY, 14, true);
                            chk.setGravity(Gravity.CENTER);
                            chk.setBackground(oval(0x00000000, 0x4DFFFFFF));
                            row.addView(chk, new LinearLayout.LayoutParams(dp(24), dp(24)));
                            final LinearLayout frow = row;
                            row.setOnClickListener(new View.OnClickListener() {
                                @Override public void onClick(View v) {
                                    if (chosen.contains(id)) { chosen.remove(id); chk.setText(""); chk.setBackground(oval(0x00000000, 0x4DFFFFFF)); frow.setBackground(rbg(0x0DFFFFFF, 0x14FFFFFF, 14)); }
                                    else {
                                        if (chosen.size() >= 9) { toast(L("الحد الأقصى 9 أصدقاء", "Maximum 9 friends")); return; }
                                        chosen.add(id); chk.setText("✓"); chk.setBackground(oval(GOLD, GOLD)); frow.setBackground(rbg(0x0DFFFFFF, GOLD, 14));
                                    }
                                    sync.run();
                                }
                            });
                            box.addView(row, lpm(0, 0, 0, 8));
                        }
                        send.setOnClickListener(new View.OnClickListener() {
                            @Override public void onClick(View v) { fcSend(d, send, matchId, chosen); }
                        });
                        box.addView(send, lpm(0, 8, 0, 0));
                        sync.run();
                    }
                });
            }
        });
    }

    protected void fcSend(final Dialog d, final TextView send, final long matchId, final Set<String> chosen) {
        send.setEnabled(false);
        send.setText("⏳");
        pool.execute(new Runnable() {
            @Override public void run() {
                JSONObject res = null;
                try { res = new JSONObject(rpc("create_challenge", new JSONObject().put("p_match_id", matchId).put("p_invitees", new JSONArray(new ArrayList<String>(chosen))).toString())); } catch (Exception ignore) {}
                final JSONObject fr = res;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        send.setEnabled(true);
                        send.setText(L("أرسل التحدي", "Send challenge"));
                        if (fr == null) { toast(L("تعذّر الإرسال، حاول لاحقاً", "Could not send, try later")); return; }
                        String st = fr.optString("status", "");
                        if (st.equals("ok")) { d.dismiss(); toast(L("تم إرسال التحدي", "Challenge sent")); openFriendChallenges(fr.optString("id", null)); return; }
                        String msg;
                        if (st.equals("match_started")) msg = L("بدأت المباراة، لا يمكن إنشاء تحدٍّ", "The match has started");
                        else if (st.equals("predict_first")) msg = L("توقّع المباراة أولاً", "Predict the match first");
                        else if (st.equals("daily_limit")) msg = L("وصلت إلى حد 5 تحدّيات اليوم", "You reached 5 challenges today");
                        else if (st.equals("too_many")) msg = L("الحد الأقصى 9 أصدقاء", "Maximum 9 friends");
                        else if (st.equals("no_invitees")) msg = L("لا يمكن دعوة هؤلاء الأصدقاء", "These friends cannot be invited");
                        else msg = L("تعذّر الإرسال", "Could not send");
                        toast(msg);
                    }
                });
            }
        });
    }

    // صفحة تحدّياتي
    protected void openFriendChallenges(String focus) {
        fcFocus = focus;
        if (fcDialog != null) { try { fcDialog.dismiss(); } catch (Exception ignore) {} }
        fcBody = uRoot();
        fcBody.addView(uLoading());
        fcDialog = uFull(fcBody);
        fcDialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface di) { fcDialog = null; timerH.removeCallbacks(fcTick); fcRefreshBadge(); }
        });
        fcReload();
        timerH.removeCallbacks(fcTick);
        timerH.postDelayed(fcTick, 30000);
    }
    protected final Runnable fcTick = new Runnable() {
        @Override public void run() {
            if (fcDialog == null) return;
            fcReload();
            timerH.postDelayed(this, 30000);
        }
    };
    protected void fcReload() {
        pool.execute(new Runnable() {
            @Override public void run() {
                fcLoad();
                runOnUiThread(new Runnable() { @Override public void run() { fcRender(); } });
            }
        });
    }

    protected TextView fcChip(final String key, String label) {
        boolean on = fcFilter.equals(key);
        TextView c = txt(label, on ? 0xFFFFD98A : 0xFFA9B4E6, 14, on);
        c.setPadding(dp(16), dp(8), dp(16), dp(8));
        c.setBackground(rbg(on ? 0x29F5C35A : 0, on ? 0x73F5C35A : 0x24FFFFFF, 20));
        c.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { fcFilter = key; fcRender(); } });
        return c;
    }

    protected void fcRender() {
        if (fcBody == null || fcDialog == null) return;
        fcBody.removeAllViews();
        fcBody.addView(uHeader(L("تحدّياتي مع الأصدقاء", "My challenges with friends"), Color.WHITE, new Runnable() { @Override public void run() { if (fcDialog != null) fcDialog.dismiss(); } }));
        LinearLayout chips = new LinearLayout(this);
        chips.addView(fcChip("all", L("الكل", "All")));
        TextView c2 = fcChip("live", L("الجارية", "Active")), c3 = fcChip("done", L("المنتهية", "Finished"));
        chips.addView(c2, lpm(8, 0, 0, 0)); chips.addView(c3, lpm(8, 0, 0, 0));
        ((LinearLayout.LayoutParams) c2.getLayoutParams()).width = ViewGroup.LayoutParams.WRAP_CONTENT;
        ((LinearLayout.LayoutParams) c3.getLayoutParams()).width = ViewGroup.LayoutParams.WRAP_CONTENT;
        fcBody.addView(chips, lpm(0, 0, 0, 14));
        int shown = 0;
        for (int i = 0; i < fcList.length(); i++) {
            JSONObject c = fcList.optJSONObject(i);
            if (c == null) continue;
            String st = c.optString("state", "");
            if (!(fcFilter.equals("all") || (fcFilter.equals("live") ? !st.equals("settled") : st.equals("settled")))) continue;
            fcBody.addView(fcCard(c));
            shown++;
        }
        if (shown == 0) fcBody.addView(uEmpty(L("لا توجد تحدّيات هنا بعد. اضغط \"تحدَّ أصدقاءك\" على أي مباراة لتبدأ.", "No challenges yet. Tap \"Challenge friends\" on any match to start.")));
        TextView foot = txt(L("تتحدث الصفحة وحدها أثناء فتحها، والتحدّيات المنتهية تبقى هنا.", "This page updates by itself while open; finished challenges stay here."), 0xFF8D99CF, 12, false);
        foot.setGravity(Gravity.CENTER); foot.setPadding(dp(10), dp(6), dp(10), dp(6));
        fcBody.addView(foot);
    }

    protected String memberName(JSONObject m) {
        String a = m.isNull("name_ar") ? "" : m.optString("name_ar", ""), e = m.isNull("name_en") ? "" : m.optString("name_en", "");
        String n = isAr() ? (a.length() > 0 ? a : e) : (e.length() > 0 ? e : a);
        return n.length() > 0 ? n : (m.isNull("username") ? "" : m.optString("username", ""));
    }

    // ---------- تصميم بطاقة التحدّي (كحلي وذهبي) ----------
    protected LinearLayout.LayoutParams fcLp(int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }
    protected View fcCrest(String team, int sz) {
        String ck = team == null ? "" : team.trim().toLowerCase();
        String u = TEAM_CREST.get(ck);
        return lbAvatar(u == null ? "" : u, initial(teamName(team)), sz, 0x40FFFFFF, true, 1);
    }
    // أرقام النتيجة: كل رقم في خانة، وصاحب الأرض أولًا مهما كان اتجاه اللغة
    protected View fcScoreBoxes(int h, int a, int sp, boolean gold) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER);
        int bw = dp(gold ? 0 : sp + 14), bh = dp(gold ? 0 : sp + 16);
        TextView t1 = txt(String.valueOf(h), gold ? GOLD : Color.WHITE, sp, true);
        TextView t2 = txt(String.valueOf(a), gold ? GOLD : Color.WHITE, sp, true);
        TextView d = txt("-", 0xFF6F7BB8, Math.max(12, sp - 4), false);
        t1.setGravity(Gravity.CENTER); t2.setGravity(Gravity.CENTER);
        if (!gold) {
            t1.setBackground(rbg(0xFF1D2766, 0xFF39448A, 8)); t2.setBackground(rbg(0xFF1D2766, 0xFF39448A, 8));
            r.addView(t1, new LinearLayout.LayoutParams(bw, bh)); r.addView(d, lpm(5, 0, 5, 0)); r.addView(t2, new LinearLayout.LayoutParams(bw, bh));
        } else {
            r.addView(t1); r.addView(d, lpm(8, 0, 8, 0)); r.addView(t2);
        }
        return r;
    }
    protected TextView fcBadge(String text, int kind) {
        // kind: 1 = نتيجة دقيقة (ذهبي ممتلئ)، 2 = أصاب الفائز (كحلي بحواف ذهبية)، 3 = لم يصب (باهت)، 0 = محايد
        int fill, stroke, col;
        if (kind == 1) { fill = GOLD; stroke = GOLD; col = NAVY; }
        else if (kind == 2) { fill = 0xCC0A1033; stroke = GOLD; col = GOLD; }
        else if (kind == 3) { fill = 0x800A1033; stroke = 0xFF4A5490; col = 0xFF7F89B8; }
        else { fill = 0x14FFFFFF; stroke = 0x26FFFFFF; col = MUTED; }
        TextView t = txt(text, col, 11, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(10), dp(6), dp(10), dp(6));
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill); g.setCornerRadius(dp(14)); g.setStroke(dp(1), stroke);
        t.setBackground(g);
        return t;
    }
    protected TextView fcTeamTxt(String team, int sp, int color, boolean bold, int maxDp) {
        TextView t = txt(teamName(team), color, sp, bold);
        t.setSingleLine(true); t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if (maxDp > 0) t.setMaxWidth(dp(maxDp));
        return t;
    }
    protected View fcPersonRow(JSONObject m, JSONObject c, boolean isMe, String state, boolean anyExact) {
        String ta = c.optString("team_a", ""), tb = c.optString("team_b", "");
        boolean winner = m.optBoolean("winner");
        String level = m.isNull("level") ? "" : m.optString("level", "");
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(8), dp(8), dp(8), dp(8));
        if (winner) row.setBackground(rbg(0x1AF5C35A, 0x99F5C35A, 16));
        String nm = isMe ? L("أنت", "You") : memberName(m);
        String ph = m.isNull("photo_url") ? "" : m.optString("photo_url", "");
        row.addView(lbAvatar(ph, initial(nm), 46, winner ? GOLD : 0x40FFFFFF, false, 2), new LinearLayout.LayoutParams(dp(46), dp(46)));
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(10), 0, dp(10), 0);
        TextView n = txt(nm, isMe ? GOLD : Color.WHITE, 14, true);
        n.setSingleLine(true); n.setEllipsize(android.text.TextUtils.TruncateAt.END);
        info.addView(n);
        boolean hasPred = !m.isNull("pred_home") && !m.isNull("pred_away");
        String status = m.optString("status", "");
        LinearLayout g = new LinearLayout(this);
        g.setGravity(Gravity.CENTER_VERTICAL);
        if (hasPred) {
            TextView hT = fcTeamTxt(ta, 12, 0xFFDFE4FF, false, 0); hT.setGravity(Gravity.END);
            TextView aT = fcTeamTxt(tb, 12, 0xFFDFE4FF, false, 0); aT.setGravity(Gravity.START);
            g.addView(hT, lpw(1f));
            g.addView(fcScoreBoxes(m.optInt("pred_home"), m.optInt("pred_away"), 13, false), fcLp(6, 0, 6, 0));
            g.addView(aT, lpw(1f));
        } else if ("invited".equals(status)) {
            g.addView(txt(L("لم يردّ بعد", "No reply yet"), MUTED, 12, false));
        } else if (m.optBoolean("predicted")) {
            g.addView(txt(L("تخمينه", "Their guess") + ": " + L("يظهر عند صافرة البداية", "Shown at kick-off"), MUTED, 12, false));
        } else {
            g.addView(txt(L("لم يتوقع بعد", "Not predicted yet"), MUTED, 12, false));
        }
        info.addView(g, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) g.getLayoutParams()).setMargins(0, dp(4), 0, 0);
        row.addView(info, lpw(1f));
        TextView badge = null;
        if (level.equals("exact")) badge = fcBadge(L("نتيجة دقيقة", "Exact score"), 1);
        else if (level.equals("direction")) badge = fcBadge(L("أصاب الفائز", "Got the winner"), 2);
        else if (level.equals("wrong")) badge = fcBadge(L("لم يصب الفائز", "Missed"), 3);
        else if (!state.equals("settled") && hasPred && isMe) badge = fcBadge(L("محفوظ", "Saved"), 0);
        else if (!state.equals("settled") && !hasPred && m.optBoolean("predicted")) badge = fcBadge(L("مخفي", "Hidden"), 0);
        if (badge != null) row.addView(badge);
        return row;
    }

    protected View fcCard(final JSONObject c) {
        String state = c.optString("state", "");
        String stT; int stC = GOLD;
        if (state.equals("settled")) { stT = L("انتهت", "Finished"); stC = 0xFFC9D3FF; }
        else if (state.equals("waiting")) stT = L("بانتظار التأكيد", "Confirming");
        else if (state.equals("live")) stT = L("جارية", "Live");
        else stT = "invited".equals(c.optString("my_status")) ? L("دعوة", "Invite") : L("لم تبدأ", "Not started");
        JSONArray members = c.optJSONArray("members");
        if (members == null) members = new JSONArray();
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(14), dp(14), dp(12));
        boolean focus = fcFocus != null && fcFocus.equals(String.valueOf(c.optLong("id")));
        GradientDrawable cbg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] { 0xFF141C52, 0xFF0F1646 });
        cbg.setCornerRadius(dp(22));
        cbg.setStroke(dp(2), focus ? GOLD : 0xCCF5C35A);
        card.setBackground(cbg);
        // أعلى البطاقة: الحالة + سطر توضيحي
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView stv = txt(stT, stC, 12, true);
        stv.setPadding(dp(12), dp(4), dp(12), dp(4));
        stv.setBackground(rbg(0x14FFFFFF, 0, 20));
        top.addView(stv);
        TextView cap = txt(state.equals("settled") ? L("النتيجة النهائية", "Final score") : (state.equals("open") ? L("تُكشف التوقعات عند صافرة البداية", "Guesses are revealed at kick-off") : ""), MUTED, 11, false);
        cap.setGravity(Gravity.CENTER);
        top.addView(cap, lpw(1f));
        card.addView(top);
        // سطر المباراة: شعار + اسم + النتيجة + اسم + شعار
        String ta = c.optString("team_a", ""), tb = c.optString("team_b", "");
        LinearLayout mt = new LinearLayout(this);
        mt.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout homeBox = new LinearLayout(this); homeBox.setGravity(Gravity.CENTER_VERTICAL);
        homeBox.addView(fcCrest(ta, 36));
        TextView hn = fcTeamTxt(ta, 14, Color.WHITE, true, 0); hn.setPadding(dp(8), 0, dp(8), 0); hn.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        homeBox.addView(hn, lpw(1f));
        LinearLayout awayBox = new LinearLayout(this); awayBox.setGravity(Gravity.CENTER_VERTICAL);
        TextView an = fcTeamTxt(tb, 14, Color.WHITE, true, 0); an.setPadding(dp(8), 0, dp(8), 0); an.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        awayBox.addView(an, lpw(1f));
        awayBox.addView(fcCrest(tb, 36));
        mt.addView(homeBox, lpw(1f));
        View mid;
        if (state.equals("settled")) mid = fcScoreBoxes(c.optInt("home_score"), c.optInt("away_score"), 24, true);
        else if (state.equals("live") && !c.isNull("live_home") && !c.isNull("live_away")) mid = fcScoreBoxes(c.optInt("live_home"), c.optInt("live_away"), 24, true);
        else mid = txt("VS", 0xFF6F7BB8, 16, true);
        mt.addView(mid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        mt.addView(awayBox, lpw(1f));
        card.addView(mt, lpm(0, 12, 0, 8));
        View sep = new View(this); sep.setBackgroundColor(0x14FFFFFF);
        card.addView(sep, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        String me = uid == null ? "" : uid;
        List<String> winners = new ArrayList<String>();
        JSONObject mine = null;
        boolean anyExact = false;
        for (int i = 0; i < members.length(); i++) {
            JSONObject m = members.optJSONObject(i);
            if (m == null) continue;
            if (m.optBoolean("winner")) winners.add(me.equals(m.optString("user_id")) ? L("أنت", "You") : memberName(m));
            if ("exact".equals(m.optString("level", ""))) anyExact = true;
            if (me.equals(m.optString("user_id"))) mine = m;
        }
        if (state.equals("waiting")) {
            TextView b = txt(L("انتهت المباراة. نؤكد النتيجة الآن وسيظهر الفائز هنا تلقائياً وسيصلك إشعار.", "The match is over. We are confirming the result now; the winner will appear here and you will get a notification."), MUTED, 13, false);
            b.setPadding(0, dp(11), 0, 0);
            card.addView(b);
        }
        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < members.length(); i++) {
            JSONObject m = members.optJSONObject(i);
            if (m == null) continue;
            rows.addView(fcPersonRow(m, c, me.equals(m.optString("user_id")), state, anyExact), lpm(0, 2, 0, 2));
        }
        card.addView(rows, lpm(0, 8, 0, 0));
        if (state.equals("settled")) {
            String t;
            if (winners.isEmpty()) t = L("لم يُصب أحد الفريق الفائز", "Nobody got the winner right");
            else if (anyExact) t = L("أصاب النتيجة الدقيقة: ", "Exact score: ") + android.text.TextUtils.join(L("، ", ", "), winners);
            else t = L("أصاب الفريق الفائز: ", "Got the winner: ") + android.text.TextUtils.join(L("، ", ", "), winners) + "\n" + L("لم يصب أحد النتيجة الدقيقة", "Nobody got the exact score");
            TextView b = txt(t, winners.isEmpty() ? MUTED : 0xFFFFD98A, 13, true);
            b.setPadding(dp(12), dp(9), dp(12), dp(9));
            b.setBackground(rbg(winners.isEmpty() ? 0x0DFFFFFF : 0x1FF5C35A, winners.isEmpty() ? 0x1AFFFFFF : 0x66F5C35A, 14));
            card.addView(b, lpm(0, 8, 0, 0));
        }
        final long cid = c.optLong("id");
        if (state.equals("open") && mine != null && !mine.optBoolean("predicted")) {
            TextView p = gpBtn(L("توقّع هذه المباراة", "Predict this match"), false, true);
            p.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    afterPredict = new Runnable() { @Override public void run() { fcReload(); } };
                    showPredictionModal(c.optLong("match_id"), c.optString("team_a", ""), c.optString("team_b", ""));
                }
            });
            card.addView(p, lpm(0, 11, 0, 0));
        }
        if ("invited".equals(c.optString("my_status")) && state.equals("open")) {
            LinearLayout ac = new LinearLayout(this);
            TextView ok = gpBtn(L("قبول", "Accept"), false, true);
            ok.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { fcRespond(cid, true); } });
            TextView no = gpBtn(L("رفض", "Decline"), true, true);
            no.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { fcRespond(cid, false); } });
            LinearLayout.LayoutParams a1 = lpw(1f); a1.setMargins(0, 0, dp(5), 0);
            LinearLayout.LayoutParams a2 = lpw(1f); a2.setMargins(dp(5), 0, 0, 0);
            ac.addView(ok, a1); ac.addView(no, a2);
            card.addView(ac, lpm(0, 11, 0, 0));
        }
        card.setLayoutParams(lpm(0, 0, 0, 12));
        return card;
    }

    protected void fcRespond(final long id, final boolean accept) {
        pool.execute(new Runnable() {
            @Override public void run() {
                String st = null;
                try { st = new JSONObject(rpc("respond_challenge", new JSONObject().put("p_id", id).put("p_accept", accept).toString())).optString("status", ""); } catch (Exception ignore) {}
                final String fs = st;
                fcLoad();
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        fcRender();
                        if (fs == null) toast(L("تعذّر الاتصال", "Connection failed"));
                        else if (fs.equals("ok")) toast(accept ? L("انضممت إلى التحدي", "You joined") : L("تم الرفض", "Declined"));
                        else if (fs.equals("match_started")) toast(L("بدأت المباراة", "The match has started"));
                        else toast(L("تعذّر تنفيذ الطلب", "Could not complete"));
                    }
                });
            }
        });
    }

    // ---------- مباريات الليلة / المباشرة (openTodayMatches) ----------
    protected boolean tmIsLive(JSONObject m) {
        String st = m.optString("status", "").toUpperCase().trim();
        if (st.equals("FINISHED")) return false;
        String ls = (m.optString("live_status", "").length() > 0 ? m.optString("live_status", "") : m.optString("api_status", "")).toUpperCase().trim();
        if (ls.equals("IN_PLAY") || ls.equals("PAUSED") || ls.equals("LIVE")) return true;
        if (ls.equals("FINISHED") || ls.equals("POSTPONED") || ls.equals("CANCELLED") || ls.equals("SUSPENDED")) return false;
        if (st.equals("LIVE") || st.equals("IN_PLAY") || st.equals("PAUSED") || st.equals("HALF_TIME")) return true;
        double mins = (System.currentTimeMillis() - isoMs(m.optString("match_date"))) / 60000.0;
        return mins >= 0 && mins <= 150;
    }

    protected LinearLayout tmBody;
    protected void shareTonightMatches(List<JSONObject> rows) {} // يُعاد تعريفه في ShareCard
    protected void openTodayMatches(String mode) {
        tmMode = "live".equals(mode) ? "live" : "tonight";
        if (tmDialog != null) { try { tmDialog.dismiss(); } catch (Exception ignore) {} }
        tmBody = uRoot();
        tmBody.addView(uLoading());
        tmDialog = uFull(tmBody);
        try { ((View) tmBody.getParent()).setBackground(glowBg()); } catch (Exception ignore) {}
        tmDialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface di) { tmDialog = null; timerH.removeCallbacks(tmTick); }
        });
        tmLoad();
        timerH.removeCallbacks(tmTick);
        timerH.postDelayed(tmTick, 30000);
    }
    protected final Runnable tmTick = new Runnable() {
        @Override public void run() { if (tmDialog == null) return; tmLoad(); timerH.postDelayed(this, 30000); }
    };
    protected void tmLoad() {
        final String mode = tmMode;
        pool.execute(new Runnable() {
            @Override public void run() {
                List<JSONObject> rows = new ArrayList<JSONObject>();
                boolean ok = true; String er = "";
                try {
                    if (mode.equals("live")) {
                        JSONArray a = new JSONArray(get("matches?select=*&status=neq.FINISHED&order=match_date.asc"));
                        for (int i = 0; i < a.length(); i++) if (tmIsLive(a.getJSONObject(i))) rows.add(a.getJSONObject(i));
                    } else {
                        java.util.Calendar c = java.util.Calendar.getInstance();
                        c.set(java.util.Calendar.HOUR_OF_DAY, 0); c.set(java.util.Calendar.MINUTE, 0); c.set(java.util.Calendar.SECOND, 0); c.set(java.util.Calendar.MILLISECOND, 0);
                        long a0 = c.getTimeInMillis();
                        c.add(java.util.Calendar.DAY_OF_MONTH, 1); c.set(java.util.Calendar.HOUR_OF_DAY, 6);
                        long b0 = c.getTimeInMillis();
                        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US);
                        f.setTimeZone(TimeZone.getTimeZone("UTC"));
                        JSONArray a = new JSONArray(get("matches?select=*&match_date=gte." + f.format(new Date(a0)) + "&match_date=lt." + f.format(new Date(b0)) + "&order=match_date.asc"));
                        for (int i = 0; i < a.length(); i++) {
                            JSONObject mo = a.getJSONObject(i);
                            // «الليلة»: المباريات التي لم تبدأ فقط؛ بعد البدء تنتقل إلى «مباشر» وتختفي من هنا
                            if (mo.optString("status", "").toUpperCase().trim().equals("FINISHED")) continue;
                            if (tmIsLive(mo)) continue;
                            if (isoMs(mo.optString("match_date")) <= System.currentTimeMillis()) continue;
                            rows.add(mo);
                        }
                    }
                } catch (Exception e) { ok = false; er = String.valueOf(e.getMessage()); }
                final boolean fok = ok; final String fer = er;
                final List<JSONObject> fr = rows;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (tmDialog == null || tmBody == null) return;
                        tmBody.removeAllViews();
                        boolean live = tmMode.equals("live");
                        tmBody.addView(uHeader(live ? L("المباريات المباشرة", "Live matches") : L("مباريات الليلة", "Tonight's matches"), GOLD, new Runnable() { @Override public void run() { if (tmDialog != null) tmDialog.dismiss(); } }));
                        if (!fok) { tmBody.addView(uEmpty(L("تعذّر تحميل المباريات", "Could not load matches") + "\n" + (fer.length() > 90 ? fer.substring(0, 90) : fer))); return; }
                        if (fr.isEmpty()) tmBody.addView(uEmpty(live ? L("لا توجد مباريات مباشرة الآن", "No live matches right now") : L("لا توجد مباريات قادمة الليلة", "No upcoming matches tonight")));
                        if (!live && !fr.isEmpty()) {
                            TextView sh = txt("📤 " + L("شارك مباريات الليلة مع أصدقائك", "Share tonight's matches"), GOLD, 14, true);
                            sh.setGravity(Gravity.CENTER);
                            sh.setPadding(dp(8), dp(12), dp(8), dp(12));
                            sh.setBackground(btnGlass(14, GOLD, 2));
                            final List<JSONObject> shRows = fr;
                            sh.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { shareTonightMatches(shRows); } });
                            tmBody.addView(sh, lpm(0, 0, 0, 12));
                        }
                        for (JSONObject m : fr) tmBody.addView(tmCard(m));
                    }
                });
            }
        });
    }

    protected View tmCard(JSONObject m) {
        boolean live = tmIsLive(m);
        boolean done = m.optString("status", "").toUpperCase().equals("FINISHED");
        long when = isoMs(m.optString("match_date"));
        String hm = when > 0 ? fmtTime(when) : "";
        String mid; int midC = GOLD; int midSz = 26;
        if (done) { mid = (m.isNull("away_score") ? 0 : m.optInt("away_score")) + " - " + (m.isNull("home_score") ? 0 : m.optInt("home_score")); midC = Color.WHITE; midSz = 28; }
        else if (live) { mid = (m.isNull("live_away") ? 0 : m.optInt("live_away")) + " - " + (m.isNull("live_home") ? 0 : m.optInt("live_home")); midC = 0xFF14F195; midSz = 28; }
        else mid = hm;
        FrameLayout wrap = new FrameLayout(this);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(10), dp(26), dp(10), dp(16));
        card.setBackground(glassBg(22, live ? 0xB314F195 : 0x477896FF));
        // الفريق الأول يمين والثاني يسار؛ النص LTR فنكتب نتيجة الثاني أولًا لتطابق موضع كل فريق
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        TextView a = txt(teamName(m.optString("team_a", "")), Color.WHITE, 17, true); a.setGravity(Gravity.CENTER); a.setMaxLines(2);
        TextView b = txt(teamName(m.optString("team_b", "")), Color.WHITE, 17, true); b.setGravity(Gravity.CENTER); b.setMaxLines(2);
        TextView md = txt(mid, midC, midSz, true);
        md.setGravity(Gravity.CENTER); md.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); md.setMinWidth(dp(86));
        r.addView(a, lpw(1f)); r.addView(md); r.addView(b, lpw(1f));
        card.addView(r);
        if (live || done) {
            TextView st = txt(live ? "● " + L("مباشر", "LIVE") : L("انتهت", "Full time"), live ? 0xFF14F195 : 0xFFC9D3FF, 12, true);
            st.setGravity(Gravity.CENTER);
            card.addView(st, lpm(0, 6, 0, 0));
        }
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cl.setMargins(0, dp(10), 0, 0);
        wrap.addView(card, cl);
        // وسم الدوري الذهبي في منتصف الحافة العليا للبطاقة
        String code = m.isNull("competition_code") ? "" : m.optString("competition_code", "");
        String comp = lqName(code, m.isNull("competition_name") ? "" : m.optString("competition_name", ""));
        if (comp.length() > 0) {
            TextView tg = txt(comp, NAVY, 13, true);
            tg.setPadding(dp(16), dp(4), dp(16), dp(4));
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] { 0xFFFFE7AD, 0xFFF5C35A });
            g.setCornerRadius(dp(15));
            tg.setBackground(g);
            tg.setElevation(dp(2));
            FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
            tl.setMargins(dp(14), 0, dp(14), 0);
            wrap.addView(tg, tl);
        }
        wrap.setLayoutParams(lpm(0, 0, 0, 10));
        return wrap;
    }
}
