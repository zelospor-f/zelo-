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

abstract class Login extends Leagues {
    // ===== من login.js: اختيار الأندية (محلي + عالمي، حتى 2) بعد تسجيل الدخول =====
    protected static final int LG_BG = 0xFF08090C, LG_GREEN = 0xFF00FF87, LG_BLUE = 0xFF2AABEE;
    protected final List<String> loginSel = new ArrayList<String>();
    protected Dialog loginDlg;
    protected FrameLayout loginHolder;
    protected Runnable loginDone;
    protected int loginScrollKeep = 0;

    // يحفظ/يدمج صفًا في جدول users (upsert على user_id)
    protected void upsertUser(JSONObject row) throws Exception {
        sendUrl("POST", url + "/rest/v1/users?on_conflict=user_id", new JSONArray().put(row).toString(), "resolution=merge-duplicates,return=minimal");
    }

    protected GradientDrawable loginCard(boolean selected) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(14));
        if (selected) { g.setColor(0x2600FF87); g.setStroke(dp(2), LG_GREEN); }
        else { g.setColor(0xA614141C); g.setStroke(dp(1), 0x0DFFFFFF); }
        return g;
    }

    protected String loginCountryName(String key, String flag) {
        String n = getCountryName(flag, isAr());
        if (n == null || n.length() == 0) n = key;
        return n.substring(0, 1).toUpperCase() + n.substring(1);
    }

    // نقطة الدخول: تظهر شاشة الاختيار فوق كل شيء ثم تستدعي done عند النجاح
    protected void showLoginScreen(Runnable done) {
        loginDone = done;
        loginSel.clear();
        loginCountry = null; loginQuery = "";
        if (loginDlg != null) { try { loginDlg.dismiss(); } catch (Exception ignore) {} }
        loginDlg = sheetDialog(true);
        loginDlg.getWindow().setBackgroundDrawable(new ColorDrawable(NAVY));
        lbDirection(loginDlg);
        loginDlg.setCancelable(false);
        loginHolder = new FrameLayout(this);
        loginDlg.setContentView(loginHolder);
        loginDlg.show();
        loginMain();
    }

    // ===== الشاشة الجديدة: الدولة والنادي معًا بالشعارات =====
    protected String loginCountry = null, loginQuery = "";
    protected LinearLayout loginGrid, loginChips;
    protected TextView loginBtn;
    protected ScrollView loginGridScroll;
    protected boolean loginSkipWatch = false;

    protected List<String> loginCountryOrder() {
        java.util.LinkedHashSet<String> all = new java.util.LinkedHashSet<String>();
        String[] first = isAr()
            ? new String[] { "saudiArabia", "egypt", "morocco", "iraq", "jordan", "syria", "qatar", "uae", "oman", "tunisia", "algeria", "turkey", "england", "spain", "italy", "germany", "france", "portugal", "netherlands", "brazil", "argentina" }
            : new String[] { "england", "spain", "italy", "germany", "france", "portugal", "netherlands", "brazil", "argentina", "saudiArabia", "egypt", "morocco", "turkey" };
        java.util.Set<String> have = new java.util.HashSet<String>();
        for (String[] c : ClubsData.ALL) have.add(c[0]);
        for (String k : first) if (have.contains(k)) all.add(k);
        for (String[] c : ClubsData.ALL) all.add(c[0]);
        return new ArrayList<String>(all);
    }

    protected String loginFlagOf(String country) {
        for (String[] c : ClubsData.ALL) if (c[0].equals(country)) return c[4];
        return "";
    }

    protected int loginSelIn(String country) {
        int n = 0;
        for (String[] c : ClubsData.ALL) if (c[0].equals(country) && loginSel.contains(c[1])) n++;
        return n;
    }

    protected void loginMain() {
        if (loginCountry == null) {
            List<String> ord = loginCountryOrder();
            loginCountry = ord.isEmpty() ? "" : ord.get(0);
        }
        loginHolder.removeAllViews();
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), statusH() + dp(8), dp(16), navH() + dp(14));

        // اللغة
        String[] cur = langMeta(getCurrentLang());
        LinearLayout lw = new LinearLayout(this);
        lw.setGravity(Gravity.END);
        TextView lang = txt(cur[2] + " ▾", GOLD, 13, true);
        lang.setPadding(dp(14), dp(6), dp(14), dp(6));
        lang.setBackground(rbg(0x00000000, 0x80F5C35A, 20));
        lang.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                openLangPicker(new LangPick() { @Override public void on(String code) { loginSetLanguage(code); } });
            }
        });
        lw.addView(lang);
        col.addView(lw, lpm(0, 0, 0, 8));

        TextView h = txt(tr("chooseCountryClub", "اختر دولتك وناديك", "Choose your country and club"), Color.WHITE, 22, true);
        col.addView(h);
        TextView p = txt(tr("clubSelectionLimit", "نادٍ محلي + نادٍ عالمي (حتى 2)", "1 Local + 1 Global Club (Max 2)"), 0xB3FFFFFF, 13, false);
        p.setPadding(0, dp(4), 0, dp(12));
        col.addView(p);

        // البحث
        LinearLayout sr = new LinearLayout(this);
        sr.setGravity(Gravity.CENTER_VERTICAL);
        sr.setPadding(dp(14), dp(2), dp(14), dp(2));
        sr.setBackground(rbg(0x1AFFFFFF, 0x4DFFFFFF, 22));
        sr.addView(new AIcon(this, 7, GOLD), new LinearLayout.LayoutParams(dp(22), dp(22)));
        final EditText se = new EditText(this);
        se.setHint(tr("searchClub", "ابحث عن ناديك", "Search your club"));
        se.setHintTextColor(0x80FFFFFF);
        se.setTextColor(Color.WHITE);
        se.setTextSize(14);
        se.setBackground(null);
        se.setSingleLine(true);
        se.setPadding(dp(10), dp(10), dp(4), dp(10));
        se.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable e) {
                if (loginSkipWatch) return;
                loginQuery = e.toString().trim().toLowerCase();
                loginRefreshGrid();
            }
        });
        if (loginQuery.length() > 0) { loginSkipWatch = true; se.setText(loginQuery); loginSkipWatch = false; }
        sr.addView(se, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(sr, lpm(0, 0, 0, 10));

        // أزرار الدول
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        loginChips = new LinearLayout(this);
        hs.addView(loginChips);
        col.addView(hs, lpm(0, 0, 0, 10));

        // شبكة الأندية
        loginGridScroll = new ScrollView(this);
        loginGrid = new LinearLayout(this);
        loginGrid.setOrientation(LinearLayout.VERTICAL);
        loginGridScroll.addView(loginGrid);
        col.addView(loginGridScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // زر المتابعة
        loginBtn = txt("", Color.BLACK, 16, true);
        loginBtn.setGravity(Gravity.CENTER);
        loginBtn.setPadding(dp(20), dp(14), dp(20), dp(14));
        loginBtn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { loginConfirm(loginBtn); } });
        col.addView(loginBtn, lpm(0, 10, 0, 6));

        loginHolder.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        loginRefreshChips();
        loginRefreshGrid();
        loginRefreshBar();
    }

    protected void loginRefreshBar() {
        if (loginBtn == null) return;
        int n = loginSel.size();
        loginBtn.setText(tr("continueBtn", "متابعة", "Continue") + " (" + n + "/2)");
        loginBtn.setEnabled(true);
        if (n > 0) {
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] { GOLD, 0xFFE8A93A });
            g.setCornerRadius(dp(30));
            loginBtn.setBackground(g);
            loginBtn.setTextColor(NAVY);
            loginBtn.setAlpha(1f);
        } else {
            loginBtn.setBackground(rbg(0x24FFFFFF, 0x00000000, 30));
            loginBtn.setTextColor(0x80FFFFFF);
            loginBtn.setAlpha(1f);
        }
    }

    protected void loginRefreshChips() {
        loginChips.removeAllViews();
        for (final String k : loginCountryOrder()) {
            boolean on = k.equals(loginCountry) && loginQuery.length() == 0;
            int cnt = loginSelIn(k);
            String name = loginCountryName(k, loginFlagOf(k)) + (cnt > 0 ? "  " + cnt : "");
            TextView t = txt(name, on ? NAVY : Color.WHITE, 13, true);
            t.setPadding(dp(14), dp(7), dp(14), dp(7));
            t.setBackground(on ? rbg(GOLD, GOLD, 20) : rbg(0x1AFFFFFF, cnt > 0 ? 0xB3F5C35A : 0x4DFFFFFF, 20));
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    loginCountry = k;
                    loginQuery = "";
                    loginMain();
                }
            });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.setMargins(0, 0, dp(8), 0);
            loginChips.addView(t, cp);
        }
    }

    protected void loginRefreshGrid() {
        if (loginGrid == null) return;
        loginGrid.removeAllViews();
        List<String[]> clubs = new ArrayList<String[]>();
        for (String[] c : ClubsData.ALL) {
            if (loginQuery.length() > 0) {
                String a = (c[2] + " " + c[3] + " " + loginCountryName(c[0], c[4])).toLowerCase();
                if (a.contains(loginQuery)) clubs.add(c);
            } else if (c[0].equals(loginCountry)) clubs.add(c);
        }
        if (clubs.isEmpty()) {
            TextView e = txt(tr("noClubsFound", "لا توجد أندية مطابقة", "No matching clubs"), 0x99FFFFFF, 14, false);
            e.setGravity(Gravity.CENTER);
            e.setPadding(0, dp(40), 0, 0);
            loginGrid.addView(e);
            return;
        }
        LinearLayout row = null;
        for (int i = 0; i < clubs.size(); i++) {
            if (i % 3 == 0) {
                row = new LinearLayout(this);
                loginGrid.addView(row, lpm(0, 0, 0, 8));
            }
            row.addView(loginClubCard(clubs.get(i)), loginCellLp());
        }
        int rem = clubs.size() % 3;
        if (rem != 0) for (int i = rem; i < 3; i++) row.addView(new View(this), loginCellLp());
    }

    protected LinearLayout.LayoutParams loginCellLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(128), 1f);
        lp.setMargins(dp(4), 0, dp(4), 0);
        return lp;
    }

    // شعارات روابطها غير صالحة: نعرض الحرف الأول بدل المربع الفارغ حتى تُصحَّح الروابط
    protected static final java.util.Set<String> LOGO_FALLBACK = new java.util.HashSet<String>(java.util.Arrays.asList(
        "berkane", "itihad_tanger", "alduhail", "alarabi_qa", "alwakra", "al_shurta", "al_quwa_al_jawiya",
        "al_wehdat", "al_faisaly_jo", "al_jaish", "al_ittihad_sy", "al_seeb", "dhofar"));

    protected View loginClubCard(final String[] c) {
        boolean on = loginSel.contains(c[1]);
        FrameLayout card = new FrameLayout(this);
        card.setBackground(on ? rbg(0x40F5C35A, GOLD, 18) : rbg(0x24FFFFFF, 0x4DFFFFFF, 18));
        LinearLayout in = new LinearLayout(this);
        in.setOrientation(LinearLayout.VERTICAL);
        in.setGravity(Gravity.CENTER_HORIZONTAL);
        in.setPadding(dp(4), dp(14), dp(4), dp(8));
        FrameLayout lb = new FrameLayout(this);
        lb.setBackground(oval(0x29FFFFFF, 0x4DFFFFFF));
        if (LOGO_FALLBACK.contains(c[1])) {
            String nmx = getClubName(c);
            TextView ini = txt(nmx.length() > 0 ? nmx.substring(0, 1).toUpperCase() : "?", GOLD, 24, true);
            ini.setGravity(Gravity.CENTER);
            lb.addView(ini, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            ImageView li = new ImageView(this);
            li.setScaleType(ImageView.ScaleType.FIT_CENTER);
            lb.addView(li, new FrameLayout.LayoutParams(dp(42), dp(42), Gravity.CENTER));
            loadImage(c[5], li);
        }
        in.addView(lb, new LinearLayout.LayoutParams(dp(64), dp(64)));
        TextView nm = txt(getClubName(c), Color.WHITE, 12, true);
        nm.setGravity(Gravity.CENTER);
        nm.setMaxLines(2);
        nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
        nm.setPadding(0, dp(8), 0, 0);
        in.addView(nm);
        card.addView(in, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        FrameLayout bd = new FrameLayout(this);
        bd.setBackground(on ? oval(GOLD, GOLD) : oval(0x00000000, 0x66FFFFFF));
        if (on) bd.addView(new AIcon(this, 6, NAVY), new FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER));
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.TOP | Gravity.START);
        bp.setMargins(dp(6), dp(6), dp(6), 0);
        card.addView(bd, bp);
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (loginSel.contains(c[1])) loginSel.remove(c[1]);
                else {
                    if (loginSel.size() >= 2) { toast(tr("maxClubsAlert", "يمكنك اختيار نادييْن كحد أقصى (محلي وعالمي)", "You can select a maximum of 2 clubs (Local & Global)")); return; }
                    loginSel.add(c[1]);
                }
                loginRefreshChips();
                loginRefreshGrid();
                loginRefreshBar();
            }
        });
        return card;
    }

    protected void loginSetLanguage(final String code) {
        getSharedPreferences("zelo_lang", MODE_PRIVATE).edit().putString("app_lang", code).apply();
        pool.execute(new Runnable() {
            @Override public void run() {
                try { if (uid != null) upsertUser(new JSONObject().put("user_id", uid).put("lang", code)); } catch (Exception ignore) {}
                loadLanguageFile(code);
                runOnUiThread(new Runnable() { @Override public void run() { loginMain(); } });
            }
        });
    }

    protected void loginConfirm(final TextView btn) {
        if (loginSel.isEmpty()) { toast(tr("selectAtLeastOne", "اختر نادياً واحداً على الأقل للمتابعة", "Please select at least one club to continue.")); return; }
        btn.setText("…");
        btn.setEnabled(false);
        final List<String> sel = new ArrayList<String>(loginSel);
        pool.execute(new Runnable() {
            @Override public void run() {
                String err = null;
                try {
                    JSONObject row = new JSONObject().put("user_id", uid).put("selected_clubs", new JSONArray(sel)).put("lang", getCurrentLang());
                    upsertUser(row);
                    rpc("join_clubs", new JSONObject().put("p_clubs", new JSONArray(sel)).toString());
                } catch (Exception e) { err = String.valueOf(e.getMessage()); }
                final String fe = err;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (fe != null) {
                            btn.setEnabled(true);
                            btn.setText(tr("retry", "إعادة المحاولة", "Retry"));
                            toast("DB Error: " + fe);
                            return;
                        }
                        if (loginDlg != null) loginDlg.dismiss();
                        loginDlg = null;
                        loadBalance();
                        if (loginDone != null) loginDone.run();
                    }
                });
            }
        });
    }
}
