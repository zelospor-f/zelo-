package PKG;

import android.net.Uri;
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
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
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

// ===== من home.js: شاشة كتابة منشور جديد (النص/الصورة/الفيديو/نوع المنشور/توقّع مباراة) =====
abstract class Compose extends Profile {
    protected abstract void refresh();

    private static final int CM_IMG = 7101, CM_VID = 7102;
    private static final int CM_FREE = 280, CM_PRO = 1000;
    private static final long CM_VID_MAX = 100L * 1024 * 1024;
    private static final long CM_VID_SECS = 60;
    // {id, عربي, إنجليزي, أ-عربي, أ-إنجليزي, ب-عربي, ب-إنجليزي, placeholder-ar, placeholder-en}
    private static final String[][] CM_TOPICS = {
        { "player", "لاعب", "Player", "يستحق", "Deserves it", "لا يستحق", "Doesn't", "اسم اللاعب", "Player name" },
        { "coach", "مدرب", "Coach", "أبقوه", "Keep him", "أقيلوه", "Sack him", "اسم المدرب", "Coach name" },
        { "referee", "حكم", "Referee", "قرار صحيح", "Correct call", "قرار خاطئ", "Wrong call", "الحكم أو المباراة", "Referee or match" },
        { "club", "نادٍ", "Club", "أفخر به", "Proud", "أنتقده", "Critical", "اسم النادي", "Club name" },
        { "league", "دوري", "League", "قوي", "Strong", "مبالغ فيه", "Overrated", "اسم الدوري", "League name" },
        { "national", "منتخب", "National team", "جاهز", "Ready", "غير جاهز", "Not ready", "اسم المنتخب", "Team name" },
        { "match", "مباراة", "Match", "عادلة", "Fair", "ظالمة", "Unfair", "المباراة", "The match" },
        { "transfer", "صفقة", "Transfer", "ناجحة", "Success", "فاشلة", "Flop", "اللاعب أو الصفقة", "Player or deal" },
        { "compare", "مقارنة", "Compare", "", "", "", "", "الطرف الأول", "First side" },
        { "prediction", "توقع", "Prediction", "سيحدث", "Will happen", "لن يحدث", "Won't happen", "المباراة أو الحدث", "Match or event" }
    };
    private static final String[] CM_BAD = { "مرتشي", "مرتشين", "رشوة", "رشاوي", "مأجور", "فاسد", "سارق", "لص", "حقير", "قذر", "كلب", "حمار", "bribed", "corrupt", "thief", "idiot" };

    private Dialog cmDlg;
    private EditText cmText;
    private TextView cmCount, cmNotice, cmPost;
    private LinearLayout cmPreview, cmTopicFields, cmChips;
    private int cmTier = 0;
    private Bitmap cmImage = null;
    private Uri cmVideoUri = null;
    private String cmVideoName = null;
    private String cmTopicType = null;
    private String cmTopicName = "", cmTopicNameB = "";
    private boolean cmPred = false;
    private JSONObject cmPredMatch = null;
    private int cmPredPick = -1;
    private String cmLeague = "";
    private JSONArray cmMatches = null;
    private String cmMatchQuery = "";
    private boolean cmPosting = false;

    private int cmMax() { return cmTier >= 1 ? CM_PRO : CM_FREE; }

    protected void openCompose() {
        if (cmDlg != null && cmDlg.isShowing()) return;
        cmImage = null; cmVideoUri = null; cmVideoName = null;
        cmTopicType = null; cmTopicName = ""; cmTopicNameB = ""; cmPred = false; cmPredMatch = null; cmPredPick = -1;
        cmPosting = false;
        cmDlg = sheetDialog(true);
        cmPosted = false;
        cmDlg.setOnDismissListener(new DialogInterface.OnDismissListener() { @Override public void onDismiss(DialogInterface x) {
            try {
                String dt = cmText == null ? "" : cmText.getText().toString().trim();
                if (!cmPosted && dt.length() >= 3) { cmDraftAdd(dt); toast(L("تم حفظ مسودة", "Draft saved")); }
            } catch (Throwable ig) {}
        } });
        cmDlg.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(NAVY);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(12), statusH() + dp(6), dp(12), dp(10));
        TextView close = tv(Color.WHITE, 22, false);
        close.setText("✕");
        close.setPadding(dp(8), dp(4), dp(8), dp(4));
        close.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { cmDlg.dismiss(); } });
        top.addView(close);
        final int dn = cmDraftList().length();
        if (dn > 0) {
            TextView dr = tv(GOLD, 14, true);
            dr.setText(L("المسودات", "Drafts") + " (" + dn + ")");
            dr.setPadding(dp(12), dp(6), dp(12), dp(6));
            GradientDrawable dg = new GradientDrawable(); dg.setColor(0xFF14206B); dg.setCornerRadius(dp(14)); dg.setStroke(dp(1), GOLD);
            dr.setBackground(dg);
            dr.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { cmDraftsSheet(); } });
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dl.setMargins(dp(8), 0, 0, 0);
            top.addView(dr, dl);
        }
        View sp = new View(this);
        top.addView(sp, new LinearLayout.LayoutParams(0, 1, 1f));
        cmPost = pill(L("نشر", "Post"), NAVY, GOLD, 0);
        cmPost.setPadding(dp(22), dp(8), dp(22), dp(8));
        cmPost.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { cmSubmit(); } });
        top.addView(cmPost);
        root.addView(top);

        ScrollView sc = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(4), dp(14), dp(14));

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.TOP);
        ImageView av = new ImageView(this);
        av.setScaleType(ImageView.ScaleType.CENTER_CROP);
        av.setBackground(oval(CARD, 0));
        av.setClipToOutline(true);
        av.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setOval(0, 0, v.getWidth(), v.getHeight()); } });
        if (uavatar != null && uavatar.length() > 0) loadImage(uavatar, av);
        row.addView(av, new LinearLayout.LayoutParams(dp(44), dp(44)));
        cmText = new EditText(this);
        cmText.setTextColor(Color.WHITE);
        cmText.setHintTextColor(MUTED);
        cmText.setHint(L("ماذا يحدث؟", "What's happening?"));
        cmText.setTextSize(17);
        cmText.setBackgroundColor(Color.TRANSPARENT);
        cmText.setMinLines(5);
        cmText.setGravity(Gravity.TOP | Gravity.START);
        cmText.setFilters(new android.text.InputFilter[] { new android.text.InputFilter.LengthFilter(CM_PRO) });
        cmText.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable e) { cmUpdateCount(); }
        });
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tl.setMarginStart(dp(12));
        row.addView(cmText, tl);
        box.addView(row);
        final LinearLayout cmMention = mentionBox();
        LinearLayout.LayoutParams cml = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cml.setMargins(dp(56), dp(4), 0, dp(4));
        box.addView(cmMention, cml);
        mentionAttach(cmText, cmMention);

        cmPreview = new LinearLayout(this);
        cmPreview.setOrientation(LinearLayout.VERTICAL);
        box.addView(cmPreview);

        TextView tt = tv(MUTED, 13, true);
        tt.setText(L("نوع المنشور", "Post type"));
        tt.setPadding(0, dp(14), 0, dp(6));
        box.addView(tt);
        final HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setOverScrollMode(View.OVER_SCROLL_NEVER);
        cmChips = new LinearLayout(this);
        cmChips.setPadding(0, dp(12), dp(40), 0);
        cmChips.setClipChildren(false);
        cmChips.setClipToPadding(false);
        hs.addView(cmChips);
        FrameLayout chipFrame = new FrameLayout(this);
        chipFrame.addView(hs, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final View edge = new View(this) {
            @Override protected void onDraw(Canvas c) {
                boolean rtl = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
                int w = getWidth(), h = getHeight();
                Paint pt = new Paint(Paint.ANTI_ALIAS_FLAG);
                float fw = dp(64);
                pt.setShader(new LinearGradient(rtl ? 0 : w, 0, rtl ? fw : w - fw, 0, NAVY, 0x000A1033, Shader.TileMode.CLAMP));
                c.drawRect(rtl ? 0 : w - fw, 0, rtl ? fw : w, h, pt);
                float r = dp(14), cx = rtl ? dp(18) : w - dp(18), cy = h / 2f + dp(4);
                pt.setShader(null); pt.setColor(GOLD);
                c.drawCircle(cx, cy, r, pt);
                pt.setColor(NAVY); pt.setStyle(Paint.Style.STROKE); pt.setStrokeWidth(dp(2)); pt.setStrokeCap(Paint.Cap.ROUND); pt.setStrokeJoin(Paint.Join.ROUND);
                float d = rtl ? -1 : 1, a = dp(4);
                Path ph = new Path();
                ph.moveTo(cx - d * a * 0.6f, cy - a * 1.2f); ph.lineTo(cx + d * a * 0.6f, cy); ph.lineTo(cx - d * a * 0.6f, cy + a * 1.2f);
                c.drawPath(ph, pt);
            }
        };
        edge.setClickable(true);
        edge.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { hs.smoothScrollBy(hs.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? -dp(160) : dp(160), 0); } });
        chipFrame.addView(edge, new FrameLayout.LayoutParams(dp(64), ViewGroup.LayoutParams.MATCH_PARENT, Gravity.END));
        final Runnable edgeCheck = new Runnable() { @Override public void run() {
            View ch = hs.getChildAt(0);
            if (ch == null) return;
            int max = ch.getWidth() - hs.getWidth();
            boolean rtl2 = hs.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
            boolean more = rtl2 ? hs.getScrollX() > dp(6) : hs.getScrollX() < max - dp(6);
            edge.setVisibility(max > dp(6) && more ? View.VISIBLE : View.GONE);
        } };
        hs.setOnScrollChangeListener(new View.OnScrollChangeListener() { @Override public void onScrollChange(View v, int x, int y, int ox, int oy) { edgeCheck.run(); } });
        hs.addOnLayoutChangeListener(new View.OnLayoutChangeListener() { @Override public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) { edgeCheck.run(); } });
        box.addView(chipFrame);
        // تلميح حركة مرة واحدة فقط
        try {
            final android.content.SharedPreferences sp0 = getSharedPreferences("zn_cmhint", MODE_PRIVATE);
            if (!sp0.getBoolean("done", false)) {
                hs.postDelayed(new Runnable() { @Override public void run() {
                    final int dd = hs.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? -dp(90) : dp(90);
                    hs.smoothScrollBy(dd, 0);
                    hs.postDelayed(new Runnable() { @Override public void run() { hs.smoothScrollBy(-dd, 0); } }, 650);
                    sp0.edit().putBoolean("done", true).apply();
                } }, 900);
            }
        } catch (Exception ignore) {}
        cmTopicFields = new LinearLayout(this);
        cmTopicFields.setOrientation(LinearLayout.VERTICAL);
        box.addView(cmTopicFields);
        cmRenderChips();

        cmNotice = tv(Color.WHITE, 13, true);
        cmNotice.setVisibility(View.GONE);
        cmNotice.setPadding(dp(12), dp(8), dp(12), dp(8));
        cmNotice.setBackground(rbg(0xF2111A4A, 0x4DF5C35A, 14));
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nl.setMargins(0, dp(12), 0, 0);
        cmNotice.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openSubscriptions(); } });
        box.addView(cmNotice, nl);

        LinearLayout tools = new LinearLayout(this);
        tools.setGravity(Gravity.CENTER_VERTICAL);
        tools.setPadding(0, dp(14), 0, 0);
        ImageView bi = mpIconBtn(30);
        bi.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { cmPickMedia(false); } });
        ImageView bv = mpIconBtn(31);
        bv.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { cmPickMedia(true); } });
        tools.addView(bi);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bl.setMargins(dp(10), 0, dp(10), 0);
        tools.addView(bv, bl);
        View sp2 = new View(this);
        tools.addView(sp2, new LinearLayout.LayoutParams(0, 1, 1f));
        cmCount = tv(MUTED, 14, true);
        tools.addView(cmCount);
        box.addView(tools);

        sc.addView(box);
        root.addView(sc, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        cmDlg.setContentView(root);
        cmDlg.show();
        cmUpdateCount();
        fetchTier(new TierCb() { @Override public void on(int t) { cmTier = t; cmUpdateCount(); } });
        cmText.requestFocus();
    }

    private void cmUpdateCount() {
        if (cmCount == null || cmText == null) return;
        int left = cmMax() - cmText.getText().length();
        cmCount.setText(String.valueOf(left));
        cmCount.setTextColor(left < 0 ? 0xFFF4212E : (left <= 20 ? GOLD : MUTED));
        if (cmPost != null) cmPost.setAlpha(left < 0 ? 0.5f : 1f);
        if (left < 0) cmNote(L("✍️ تجاوزت الحد. اشترك لتكتب حتى 1000 حرف (اضغط)", "✍️ Over the limit. Subscribe to write up to 1000 characters (tap)"));
        else if (cmNotice != null && "over".equals(cmNotice.getTag())) cmNotice.setVisibility(View.GONE);
    }

    private void cmNote(String t) { cmNote(t, t.indexOf("✍️") == 0 ? "over" : "x"); }
    private void cmNote(String t, String kind) {
        if (cmNotice == null) return;
        cmNotice.setText(t);
        cmNotice.setTag(kind);
        cmNotice.setVisibility(View.VISIBLE);
    }

    // ---------- أنواع المنشور ----------
    private String cmTopicTitle(String[] t) { return isAr() ? t[1] : t[2]; }

    private void cmRenderChips() {
        cmChips.removeAllViews();
        cmChips.addView(cmChip(L("رأي عام", "General"), cmTopicType == null && !cmPred, new View.OnClickListener() {
            @Override public void onClick(View v) { cmPickTopic(null); }
        }));
        cmChips.addView(cmBadged(cmChip(L("توقع", "Prediction"), cmPred, new View.OnClickListener() {
            @Override public void onClick(View v) { cmSeen("prediction"); cmPickPred(); }
        }), "prediction"));
        String[] first = { "referee", "player", "match", "coach", "transfer", "compare", "club", "league", "national" };
        for (final String id : first) {
            for (final String[] t : CM_TOPICS) {
                if (!t[0].equals(id)) continue;
                cmChips.addView(cmBadged(cmChip(cmTopicTitle(t), t[0].equals(cmTopicType), new View.OnClickListener() {
                    @Override public void onClick(View v) { cmSeen(t[0]); cmPickTopic(t[0]); }
                }), t[0]));
            }
        }
    }

    private boolean cmIsNew(String id) {
        if (true) return false; // شارة «جديد» أُلغيت بطلب المالك
        if (!"prediction".equals(id) && !"referee".equals(id)) return false;
        try { return !getSharedPreferences("zn_cmhint", MODE_PRIVATE).getBoolean("seen_" + id, false); } catch (Exception e) { return false; }
    }
    private void cmSeen(String id) {
        try { getSharedPreferences("zn_cmhint", MODE_PRIVATE).edit().putBoolean("seen_" + id, true).apply(); } catch (Exception ignore) {}
    }
    // يلفّ الشريحة ويضع عليها شارة «جديد» صغيرة
    private View cmBadged(View chip, String id) {
        if (!cmIsNew(id)) return chip;
        LinearLayout.LayoutParams cp = (LinearLayout.LayoutParams) chip.getLayoutParams();
        FrameLayout f = new FrameLayout(this);
        f.setClipChildren(false);
        f.setClipToPadding(false);
        chip.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        f.addView(chip);
        TextView b = tv(NAVY, 9, true);
        b.setText(L("جديد", "NEW"));
        b.setPadding(dp(6), dp(1), dp(6), dp(1));
        b.setBackground(rbg(0xFFFFD27A, 0xFF0A1033, 8));
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
        bp.setMargins(0, -dp(8), dp(2), 0);
        f.addView(b, bp);
        f.setLayoutParams(cp);
        return f;
    }

    private View cmChip(String label, boolean on, View.OnClickListener l) {
        TextView c = tv(on ? NAVY : Color.WHITE, 13, true);
        c.setText(label);
        c.setPadding(dp(14), dp(7), dp(14), dp(7));
        c.setBackground(rbg(on ? GOLD : CARD, on ? GOLD : 0x33FFFFFF, 20));
        c.setOnClickListener(l);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, 0, dp(6), 0);
        c.setLayoutParams(p);
        return c;
    }

    private boolean cmTier3() {
        if (cmTier >= 3) return true;
        cmNote(L("🧩 أنواع المنشور في الباقة الكاملة (4.99$) (اضغط)", "🧩 Post types need the Pro plan (tap)"), "topic");
        return false;
    }

    private void cmPickTopic(String t) {
        if (t != null && !cmTier3()) return;
        cmTopicType = t; cmTopicName = ""; cmTopicNameB = "";
        cmPred = false; cmPredMatch = null; cmPredPick = -1;
        cmRenderChips();
        cmTopicFields.removeAllViews();
        if (t == null) return;
        String[] T = null;
        for (String[] x : CM_TOPICS) if (x[0].equals(t)) T = x;
        boolean person = t.equals("player") || t.equals("coach") || t.equals("referee") || t.equals("compare");
        cmTopicFields.addView(cmInput(isAr() ? T[7] : T[8], new TextW() { @Override public void on(String s) { cmTopicName = s; } }));
        if (t.equals("compare")) cmTopicFields.addView(cmInput(L("الطرف الثاني", "Second side"), new TextW() { @Override public void on(String s) { cmTopicNameB = s; } }));
        if (person) cmTopicFields.addView(cmHint(L("النقد للأداء والقرارات فقط. السب والاتهامات غير مسموحة.", "Criticism of performance and decisions only. No insults or accusations.")));
        if (t.equals("prediction")) cmTopicFields.addView(cmHint(L("التوقع مجاني دائماً، ويعطيك شارة فقط ولا يرتبط بأي مال.", "Predictions are always free: badges only, never money.")));
    }

    private interface TextW { void on(String s); }

    // ---------------- المنشن @ ----------------
    protected static final java.util.regex.Pattern MENTION_RE = java.util.regex.Pattern.compile("(?<![A-Za-z0-9_])@([A-Za-z0-9_]{2,30})");
    protected static final java.util.regex.Pattern MENTION_TYPING = java.util.regex.Pattern.compile("(?:^|[^A-Za-z0-9_])@([A-Za-z0-9_]{1,30})$");

    protected static final java.util.regex.Pattern HASH_RE = java.util.regex.Pattern.compile("(?<![\\p{L}\\p{N}_#&])#([\\p{L}\\p{N}_]{2,30})");

    // يحوّل @اسم و #وسم إلى نص ذهبي قابل للضغط
    protected CharSequence mentionize(String s) {
        if (s == null || (s.indexOf('@') < 0 && s.indexOf('#') < 0)) return s;
        java.util.regex.Matcher m = MENTION_RE.matcher(s);
        android.text.SpannableString sp = null;
        java.util.regex.Matcher hm = HASH_RE.matcher(s);
        while (hm.find()) {
            if (sp == null) sp = new android.text.SpannableString(s);
            final String tg = hm.group(1);
            sp.setSpan(new android.text.style.ClickableSpan() {
                @Override public void onClick(View w) { openTag(tg); }
                @Override public void updateDrawState(android.text.TextPaint ds) { ds.setColor(GOLD); ds.setUnderlineText(false); ds.setFakeBoldText(true); }
            }, hm.start(), hm.end(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        while (m.find()) {
            if (sp == null) sp = new android.text.SpannableString(s);
            final String un = m.group(1);
            sp.setSpan(new android.text.style.ClickableSpan() {
                @Override public void onClick(View w) { mentionOpen(un); }
                @Override public void updateDrawState(android.text.TextPaint ds) { ds.setColor(GOLD); ds.setUnderlineText(false); ds.setFakeBoldText(true); }
            }, m.start(), m.end(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return sp == null ? s : sp;
    }

    // الضغط على الاسم فقط يفتح الملف، وباقي النص يمرّر الضغط لما حوله
    protected void mentionTouch(TextView tv) {
        tv.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, android.view.MotionEvent e) {
                int a = e.getAction();
                if (a != android.view.MotionEvent.ACTION_UP && a != android.view.MotionEvent.ACTION_DOWN) return false;
                TextView t = (TextView) v;
                CharSequence tx = t.getText();
                if (!(tx instanceof android.text.Spanned) || t.getLayout() == null) return false;
                int x = (int) e.getX() - t.getTotalPaddingLeft() + t.getScrollX();
                int y = (int) e.getY() - t.getTotalPaddingTop() + t.getScrollY();
                android.text.Layout l = t.getLayout();
                int line = l.getLineForVertical(y);
                if (x < l.getLineLeft(line) || x > l.getLineRight(line)) return false;
                int off = l.getOffsetForHorizontal(line, x);
                android.text.style.ClickableSpan[] sp = ((android.text.Spanned) tx).getSpans(off, off, android.text.style.ClickableSpan.class);
                if (sp.length == 0) return false;
                if (a == android.view.MotionEvent.ACTION_UP) sp[0].onClick(t);
                return true;
            }
        });
    }

    protected void mentionOpen(final String un) {
        pool.execute(new Runnable() { @Override public void run() {
            String found = null;
            try {
                JSONArray a = new JSONArray(get("public_profiles?select=user_id,username&username=ilike." + un + "&limit=5"));
                for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i); if (un.equalsIgnoreCase(o.optString("username", ""))) { found = o.optString("user_id", ""); break; } }
            } catch (Exception ignore) {}
            final String f = found;
            runOnUiThread(new Runnable() { @Override public void run() {
                if (f == null || f.length() == 0) toast(L("لم يُعثر على هذا المستخدم", "User not found"));
                else openProfile(f);
            } });
        } });
    }

    protected LinearLayout mentionBox() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF0F1A5C); g.setCornerRadius(dp(16)); g.setStroke(dp(1), 0x66F5C35A);
        b.setBackground(g);
        b.setVisibility(View.GONE);
        return b;
    }

    // اقتراحات المنشن تحت حقل الكتابة
    protected void mentionAttach(final EditText et, final LinearLayout box) {
        final android.os.Handler hd = new android.os.Handler(android.os.Looper.getMainLooper());
        final Runnable[] pend = new Runnable[1];
        et.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable e) {
                int cur = et.getSelectionStart();
                if (cur < 0 || cur > e.length()) return;
                java.util.regex.Matcher m = MENTION_TYPING.matcher(e.toString().substring(0, cur));
                if (!m.find()) { box.removeAllViews(); box.setVisibility(View.GONE); return; }
                final String q = m.group(1);
                final int start = cur - q.length() - 1;
                final int curF = cur;
                if (pend[0] != null) hd.removeCallbacks(pend[0]);
                pend[0] = new Runnable() { @Override public void run() { mentionSearch(q, start, curF, et, box); } };
                hd.postDelayed(pend[0], 250);
            }
        });
    }

    protected void mentionSearch(final String q, final int start, final int cur, final EditText et, final LinearLayout box) {
        pool.execute(new Runnable() { @Override public void run() {
            final List<JSONObject> res = new ArrayList<JSONObject>();
            try {
                JSONArray a = new JSONArray(get("public_profiles?select=user_id,username,nickname,nickname_ar,nickname_en,photo_url&username=ilike." + q + "*&limit=15"));
                List<JSONObject> fol = new ArrayList<JSONObject>(), oth = new ArrayList<JSONObject>();
                for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.getJSONObject(i);
                    String id = o.optString("user_id", "");
                    if (id.equals(uid) || blockSet.contains(id) || o.optString("username", "").length() == 0) continue;
                    if (followSet.contains(id)) fol.add(o); else oth.add(o);
                }
                res.addAll(fol); res.addAll(oth);
            } catch (Exception ignore) {}
            runOnUiThread(new Runnable() { @Override public void run() {
                box.removeAllViews();
                if (res.isEmpty() || et.getSelectionStart() != cur) { box.setVisibility(View.GONE); return; }
                box.setVisibility(View.VISIBLE);
                for (int i = 0; i < res.size() && i < 5; i++) {
                    final JSONObject o = res.get(i);
                    final String un = o.optString("username", "");
                    String nm = o.isNull("nickname") ? "" : o.optString("nickname", "");
                    if (nm.length() == 0) nm = o.isNull("nickname_ar") ? un : o.optString("nickname_ar", un);
                    LinearLayout row = new LinearLayout(Compose.this);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(dp(12), dp(8), dp(12), dp(8));
                    String ph = o.isNull("photo_url") ? "" : o.optString("photo_url", "");
                    row.addView(rpAvatar(nm, ph.startsWith("http") ? ph : null, 36), new LinearLayout.LayoutParams(dp(36), dp(36)));
                    LinearLayout mid = new LinearLayout(Compose.this);
                    mid.setOrientation(LinearLayout.VERTICAL);
                    mid.setPadding(dp(10), 0, dp(10), 0);
                    TextView n1 = tv(Color.WHITE, 14, true); n1.setText(nm); n1.setSingleLine(true); mid.addView(n1);
                    TextView n2 = tv(MUTED, 12, false); n2.setText("@" + un); n2.setSingleLine(true); n2.setTextDirection(View.TEXT_DIRECTION_LTR); n2.setGravity(Gravity.START); mid.addView(n2);
                    row.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    if (followSet.contains(o.optString("user_id", ""))) {
                        TextView fl = tv(GOLD, 11, true);
                        fl.setText(L("تتابعه", "Following"));
                        fl.setPadding(dp(8), dp(2), dp(8), dp(2));
                        GradientDrawable fg = new GradientDrawable(); fg.setColor(0x26F5C35A); fg.setCornerRadius(dp(10)); fg.setStroke(dp(1), 0x80F5C35A);
                        fl.setBackground(fg);
                        row.addView(fl);
                    }
                    row.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
                        android.text.Editable ed = et.getText();
                        int e2 = Math.min(cur, ed.length());
                        if (start >= 0 && start <= e2) ed.replace(start, e2, "@" + un + " ");
                        box.removeAllViews(); box.setVisibility(View.GONE);
                    } });
                    box.addView(row);
                }
            } });
        } });
    }

    private EditText cmInput(String hint, final TextW w) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextColor(Color.WHITE);
        e.setHintTextColor(MUTED);
        e.setTextSize(15);
        e.setSingleLine(true);
        e.setFilters(new android.text.InputFilter[] { new android.text.InputFilter.LengthFilter(60) });
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        e.setBackground(rbg(CARD, 0x33FFFFFF, 12));
        e.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable ed) { w.on(ed.toString()); }
        });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, dp(8), 0, 0);
        e.setLayoutParams(p);
        return e;
    }

    private TextView cmHint(String t) {
        TextView h = tv(MUTED, 12, false);
        h.setText(t);
        h.setPadding(0, dp(6), 0, 0);
        return h;
    }

    // ---------- توقّع مباراة ----------
    private void cmPickPred() {
        cmTopicType = null; cmTopicName = ""; cmTopicNameB = "";
        cmPred = true; cmPredMatch = null; cmPredPick = -1; cmMatchQuery = ""; cmLeague = "";
        cmRenderChips();
        cmRenderPred();
        if (cmMatches == null) {
            pool.execute(new Runnable() {
                @Override public void run() {
                    JSONArray a;
                    try {
                        SimpleDateFormat nf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US);
                        nf.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
                        String now = nf.format(new Date());
                        a = new JSONArray(get("matches?select=id,team_a,team_b,match_date,status,competition_name&status=eq.NOT_STARTED&match_date=gt." + java.net.URLEncoder.encode(now, "UTF-8") + "&order=match_date.asc&limit=300"));
                    } catch (Exception e) { a = new JSONArray(); }
                    final JSONArray fa = a;
                    runOnUiThread(new Runnable() { @Override public void run() { cmMatches = fa; if (cmPred) cmRenderPred(); } });
                }
            });
        }
    }

    private void cmRenderPred() {
        cmTopicFields.removeAllViews();
        if (!cmPred) return;
        if (cmPredMatch != null) {
            final String a = teamName(cmPredMatch.optString("team_a")), b = teamName(cmPredMatch.optString("team_b"));
            TextView sel = tv(Color.WHITE, 15, true);
            sel.setText(a + " × " + b + "   (" + L("تغيير", "Change") + ")");
            sel.setPadding(dp(12), dp(12), dp(12), dp(12));
            sel.setBackground(rbg(CARD, GOLD, 12));
            sel.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { cmPredMatch = null; cmPredPick = -1; cmRenderPred(); } });
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            sp.setMargins(0, dp(8), 0, 0);
            cmTopicFields.addView(sel, sp);
            cmTopicFields.addView(cmHint(L("ما توقّعك للنتيجة؟", "Your prediction?")));
            LinearLayout btns = new LinearLayout(this);
            String[] lab = { L("فوز ", "Win ") + a, L("تعادل", "Draw"), L("فوز ", "Win ") + b };
            for (int i = 0; i < 3; i++) {
                final int pi = i;
                TextView pb = tv(cmPredPick == i ? NAVY : Color.WHITE, 13, true);
                pb.setText(lab[i]);
                pb.setGravity(Gravity.CENTER);
                pb.setPadding(dp(6), dp(10), dp(6), dp(10));
                pb.setBackground(rbg(cmPredPick == i ? GOLD : CARD, cmPredPick == i ? GOLD : 0x33FFFFFF, 12));
                pb.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { cmPredPick = pi; cmRenderPred(); } });
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                p.setMargins(dp(3), dp(6), dp(3), 0);
                btns.addView(pb, p);
            }
            cmTopicFields.addView(btns);
            cmTopicFields.addView(cmHint(L("التوقّع مجاني دائمًا، بلا مال ولا جوائز نقدية.", "Free forever: no money involved.")));
            return;
        }
        if (cmMatches != null && cmMatches.length() > 0) {
            HorizontalScrollView lh = new HorizontalScrollView(this);
            lh.setHorizontalScrollBarEnabled(false);
            LinearLayout lr = new LinearLayout(this);
            lh.addView(lr);
            lr.addView(cmChip(L("الكل", "All"), cmLeague.length() == 0, new View.OnClickListener() {
                @Override public void onClick(View v) { cmLeague = ""; cmRenderPred(); }
            }));
            java.util.LinkedHashSet<String> comps = new java.util.LinkedHashSet<String>();
            for (int i = 0; i < cmMatches.length(); i++) { JSONObject mm = cmMatches.optJSONObject(i); if (mm != null && mm.optString("competition_name").length() > 0) comps.add(mm.optString("competition_name")); }
            for (final String cn : comps) {
                lr.addView(cmChip(cmLeagueName(cn), cn.equals(cmLeague), new View.OnClickListener() {
                    @Override public void onClick(View v) { cmLeague = cn; cmRenderPred(); }
                }));
            }
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            llp.setMargins(0, dp(10), 0, dp(4));
            cmTopicFields.addView(lh, llp);
        }
        EditText q = cmInput(L("ابحث عن مباراة أو فريق", "Search a match or team"), new TextW() { @Override public void on(String s) { cmMatchQuery = s; cmFillMatchList(); } });
        q.setText(cmMatchQuery);
        cmTopicFields.addView(q);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setTag("mlist");
        cmTopicFields.addView(list);
        cmFillMatchList();
    }

    private String cmLeagueName(String n) {
        if ("Primera Division".equals(n)) return L("الإسباني", "La Liga");
        if ("Premier League".equals(n)) return L("الإنجليزي", "Premier League");
        if ("Serie A".equals(n)) return L("الإيطالي", "Serie A");
        if ("Bundesliga".equals(n)) return L("الألماني", "Bundesliga");
        if ("Ligue 1".equals(n)) return L("الفرنسي", "Ligue 1");
        if ("UEFA Champions League".equals(n)) return L("أبطال أوروبا", "Champions League");
        if ("Championship".equals(n)) return L("تشامبيونشيب", "Championship");
        if ("Eredivisie".equals(n)) return L("الهولندي", "Eredivisie");
        if (n.startsWith("Campeonato Brasileiro")) return L("البرازيلي", "Brasileirão");
        return n;
    }

    private void cmFillMatchList() {
        if (cmTopicFields == null) return;
        LinearLayout list = (LinearLayout) cmTopicFields.findViewWithTag("mlist");
        if (list == null) return;
        list.removeAllViews();
        if (cmMatches == null) { list.addView(cmHint("")); return; }
        String ql = cmMatchQuery == null ? "" : cmMatchQuery.trim().toLowerCase();
        int shown = 0;
        for (int i = 0; i < cmMatches.length() && shown < 40; i++) {
            final JSONObject m = cmMatches.optJSONObject(i);
            if (m == null) continue;
            String hay = (teamHay(m.optString("team_a")) + " " + teamHay(m.optString("team_b")) + " " + m.optString("competition_name")).toLowerCase();
            if (ql.length() > 0 && hay.indexOf(ql) < 0) continue;
            if (cmLeague.length() > 0 && !cmLeague.equals(m.optString("competition_name"))) continue;
            shown++;
            TextView it = tv(Color.WHITE, 14, true);
            it.setText(teamName(m.optString("team_a")) + " × " + teamName(m.optString("team_b")) + "\n" + cmWhen(m.optString("match_date")) + " · " + cmLeagueName(m.optString("competition_name")));
            it.setPadding(dp(12), dp(10), dp(12), dp(10));
            it.setBackground(rbg(CARD, 0x33FFFFFF, 12));
            it.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { cmPredMatch = m; cmPredPick = -1; cmRenderPred(); } });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.setMargins(0, dp(6), 0, 0);
            list.addView(it, p);
        }
        if (shown == 0) list.addView(cmHint(L("لا توجد مباريات قادمة مطابقة.", "No upcoming matches found.")));
    }

    private String cmWhen(String iso) {
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss");
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date d = f.parse(iso.substring(0, 19));
            return new SimpleDateFormat("dd/MM HH:mm").format(d);
        } catch (Exception e) { return ""; }
    }

    // ---------- الصور والفيديو ----------
    // camera=false: أيقونة الإرفاق (معرض صور وفيديو)، camera=true: أيقونة الكاميرا (صورة أو فيديو)
    private void cmPickMedia(final boolean camera) {
        MediaCb cb = new MediaCb() { @Override public void picked(Uri u, boolean video) { if (video) cmHandleVideo(u); else cmHandleImage(u); } };
        if (camera) mediaCameraShow(cb); else mediaAttachShow(cb);
    }

    @Override protected void onActivityResult(int code, int res, Intent data) {
        super.onActivityResult(code, res, data);
        if (mpOnResult(code, res, data)) return;
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        if (code == CM_IMG) cmHandleImage(data.getData());
        else if (code == CM_VID) cmHandleVideo(data.getData());
    }

    private void cmHandleImage(final Uri u) {
        pool.execute(new Runnable() {
            @Override public void run() {
                Bitmap b = null;
                try {
                    android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                    o.inJustDecodeBounds = true;
                    InputStream in = getContentResolver().openInputStream(u);
                    BitmapFactory.decodeStream(in, null, o);
                    in.close();
                    int s = 1;
                    while (Math.max(o.outWidth, o.outHeight) / s > 1800) s *= 2;
                    o = new android.graphics.BitmapFactory.Options();
                    o.inSampleSize = s;
                    in = getContentResolver().openInputStream(u);
                    Bitmap full = BitmapFactory.decodeStream(in, null, o);
                    in.close();
                    if (full != null) {
                        float sc = Math.min(1f, 900f / Math.max(full.getWidth(), full.getHeight()));
                        b = sc < 1f ? Bitmap.createScaledBitmap(full, Math.round(full.getWidth() * sc), Math.round(full.getHeight() * sc), true) : full;
                        b = mpExifFix(u, b);
                    }
                } catch (Exception e) { b = null; }
                final Bitmap fb = b;
                runOnUiThread(new Runnable() { @Override public void run() {
                    if (fb == null) { toast(L("الملف ليس صورة", "Not an image")); return; }
                    cmImage = fb; cmVideoUri = null; cmVideoName = null;
                    cmRenderPreview();
                } });
            }
        });
    }

    private void cmHandleVideo(final Uri u) {
        pool.execute(new Runnable() {
            @Override public void run() {
                String err = null; String name = "video.mp4"; long size = 0;
                try {
                    android.database.Cursor c = getContentResolver().query(u, null, null, null, null);
                    if (c != null) {
                        if (c.moveToFirst()) {
                            int ni = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME), si = c.getColumnIndex(android.provider.OpenableColumns.SIZE);
                            if (ni >= 0) name = c.getString(ni);
                            if (si >= 0) size = c.getLong(si);
                        }
                        c.close();
                    }
                    if (name == null || !name.toLowerCase().endsWith(".mp4")) err = L("الصيغة المقبولة MP4 فقط.", "Only MP4 files are allowed.");
                    else if (size > CM_VID_MAX) err = L("حجم الفيديو يتجاوز 100 ميغابايت.", "Video is larger than 100 MB.");
                    else {
                        android.media.MediaMetadataRetriever mr = new android.media.MediaMetadataRetriever();
                        mr.setDataSource(Compose.this, u);
                        String dur = mr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION);
                        mr.release();
                        if (dur != null && Long.parseLong(dur) > CM_VID_SECS * 1000) err = L("مدة الفيديو تتجاوز 60 ثانية.", "Video is longer than 60 seconds.");
                    }
                } catch (Exception e) { err = L("تعذّر قراءة الفيديو.", "Could not read the video."); }
                final String fe = err, fn = name;
                runOnUiThread(new Runnable() { @Override public void run() {
                    if (fe != null) { toast(fe); return; }
                    cmVideoUri = u; cmVideoName = fn; cmImage = null;
                    cmRenderPreview();
                } });
            }
        });
    }

    private void cmRenderPreview() {
        cmPreview.removeAllViews();
        if (cmImage == null && cmVideoUri == null) return;
        FrameLayout fl = new FrameLayout(this);
        if (cmImage != null) {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(cmImage);
            iv.setAdjustViewBounds(true);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            fl.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            TextView vt = tv(Color.WHITE, 14, true);
            vt.setText("🎬 " + cmVideoName);
            vt.setPadding(dp(14), dp(18), dp(14), dp(18));
            vt.setBackground(rbg(CARD, 0x33FFFFFF, 12));
            fl.addView(vt, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        TextView x = tv(Color.WHITE, 16, true);
        x.setText("✕");
        x.setGravity(Gravity.CENTER);
        x.setBackground(oval(0xAA000000, 0));
        x.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { cmImage = null; cmVideoUri = null; cmVideoName = null; cmRenderPreview(); } });
        FrameLayout.LayoutParams xp = new FrameLayout.LayoutParams(dp(30), dp(30), Gravity.TOP | Gravity.END);
        xp.setMargins(dp(6), dp(6), dp(6), dp(6));
        fl.addView(x, xp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(10), 0, 0);
        cmPreview.addView(fl, lp);
    }

    // ---------- النشر ----------
    private boolean cmBad(String s) {
        String[] w = s.toLowerCase().split("[^\\p{L}]+");
        for (String x : w) for (String b : CM_BAD) if (x.equals(b)) return true;
        return false;
    }

    protected void cmStage(final String t) {
        if (cmBgBusy) { runOnUiThread(new Runnable() { @Override public void run() { if (cmBgRing != null) cmBgRing.set(-1, 0); } }); return; }
        runOnUiThread(new Runnable() { @Override public void run() { if (cmPost != null) cmPost.setText(t); } });
    }

    private void cmSubmit() {
        if (cmPosting) return;
        final String content = cmText.getText().toString().trim();
        if (cmPred && (cmPredMatch == null || cmPredPick < 0)) { toast(L("اختر المباراة ثم توقّعك.", "Choose a match and your prediction.")); return; }
        if (content.length() == 0 && cmImage == null && cmVideoUri == null && !cmPred) { toast(L("اكتب نصاً أو أضف صورة أو فيديو أولاً.", "Write something or add an image or video first.")); return; }
        if (content.length() > CM_FREE && cmTier < 1) { openSubscriptions(); return; }
        if (content.length() > cmMax()) return;
        final String type = cmTopicType;
        final String n = cmTopicName.trim(), nb = cmTopicNameB.trim();
        if (type != null) {
            if (n.length() < 2 || ("compare".equals(type) && nb.length() < 2)) { toast(L("اكتب اسم الموضوع (حرفان على الأقل).", "Enter the subject name (2+ characters).")); return; }
            if (content.length() == 0) { toast(L("اكتب رأيك في المنشور أولاً.", "Write your opinion first.")); return; }
            if (cmBad(content + " " + n + " " + nb)) { toast(L("المنشور يحتوي على سب أو اتهام غير مسموح. انتقد الأداء والقرارات فقط.", "Your post contains an insult or accusation. Criticize performance and decisions only.")); return; }
        }
        if (cmVideoUri != null && cmBgBusy) { toast(L("انتظر انتهاء رفع الفيديو الحالي.", "Wait for the current video upload to finish.")); return; }
        cmPosting = true;
        cmPost.setAlpha(0.6f);
        cmPost.setText(L("جارٍ النشر...", "Posting..."));
        final Bitmap img = cmImage;
        final Uri vid = cmVideoUri;
        final JSONObject pm = cmPredMatch;
        final int pick = cmPredPick;
        final boolean bg = vid != null;
        final Runnable work = new Runnable() {
            @Override public void run() {
                String imgPath = null, vidPath = null, imgUrl = null, vidUrl = null, error = null;
                try {
                    if (vid != null) {
                        Exception last = null;
                        for (int at = 1; at <= 3; at++) {
                            try {
                                JSONObject sg = r2UploadVideo(vid, new R2Progress() { @Override public void on(int pct, double mb) {
                                    cmProg(pct, L("جارٍ رفع الفيديو ", "Uploading ") + pct + "% (" + String.format(java.util.Locale.US, "%.1f", mb) + " MB)");
                                } });
                                vidPath = sg.getString("key"); vidUrl = sg.getString("publicUrl");
                                last = null; break; }
                            catch (Exception e) {
                                String m = String.valueOf(e.getMessage());
                                if (m.matches("(?s).*(already exists|duplicate|409).*")) { last = null; break; }
                                last = e;
                                if (at < 3) { cmStage(L("إعادة محاولة الرفع (" + (at + 1) + "/3)...", "Retrying upload (" + (at + 1) + "/3)...")); Thread.sleep(1500L * at); }
                            }
                        }
                        if (last != null) throw new Exception(L("فشل رفع الفيديو: ", "Video upload failed: ") + last.getMessage());
                        cmStage(L("جارٍ إنشاء المنشور...", "Creating the post..."));
                    }
                    if (img != null) {
                        ByteArrayOutputStream bo = new ByteArrayOutputStream();
                        img.compress(Bitmap.CompressFormat.JPEG, 75, bo);
                        JSONObject si = r2UploadBytes(bo.toByteArray(), "image", "image/jpeg");
                        imgPath = si.getString("key"); imgUrl = si.getString("publicUrl");
                    }
                    JSONObject o = new JSONObject();
                    o.put("user_id", uid);
                    o.put("author_name", uname);
                    o.put("author_avatar", uavatar);
                    o.put("content", content);
                    o.put("image_url", imgUrl == null ? JSONObject.NULL : imgUrl);
                    o.put("video_url", vidUrl == null ? JSONObject.NULL : vidUrl);
                    o.put("video_path", vidPath == null ? JSONObject.NULL : vidPath);
                    if (type != null) {
                        o.put("topic_type", type);
                        o.put("topic_name", n);
                        o.put("topic_name_b", "compare".equals(type) ? nb : JSONObject.NULL);
                    }
                    String r;
                    try { r = cmHttp("POST", url + "/rest/v1/posts?select=id", o.toString().getBytes("UTF-8"), "application/json", null); }
                    catch (Exception e) {
                        if (vidPath != null) cmRemove("post-videos", vidPath);
                        if (imgPath != null) cmRemove("post-images", imgPath);
                        throw e;
                    }
                    try { cmLastPostId = new JSONArray(r).getJSONObject(0).optString("id"); cmLastContent = content; } catch (Throwable ig) { cmLastPostId = ""; }
                    if (pm != null) {
                        String pid = new JSONArray(r).getJSONObject(0).optString("id");
                        try { rpc("attach_prediction", "{\"p_post\":" + pid + ",\"p_match\":\"" + pm.optString("id") + "\",\"p_pick\":" + pick + "}"); }
                        catch (Exception e) {
                            try { sendUrl("DELETE", url + "/rest/v1/posts?id=eq." + pid, null); } catch (Exception ig) {}
                            if (imgPath != null) cmRemove("post-images", imgPath);
                            String m = String.valueOf(e.getMessage());
                            throw new Exception(m.indexOf("match_started") >= 0 ? L("هذه المباراة بدأت، اختر مباراة أخرى.", "That match already started.") : L("تعذّر نشر التوقّع: ", "Could not publish: ") + m);
                        }
                    }
                } catch (Exception e) { error = String.valueOf(e.getMessage()); }
                final String fe = error;
                runOnUiThread(new Runnable() { @Override public void run() {
                    cmPosting = false;
                    if (bg) { cmBgFinish(fe); return; }
                    if (fe == null) {
                        cmPosted = true; cmDlg.dismiss(); refresh(); adInterstitial();
                        final String sid = cmLastPostId, sct = cmLastContent;
                        if (sid != null && sid.length() > 0) getWindow().getDecorView().postDelayed(new Runnable() { @Override public void run() { try { appShareSheet(postLink(sid), true, sct); } catch (Throwable ig) {} } }, 700);
                        return;
                    }
                    cmPost.setAlpha(1f);
                    cmPost.setText(L("نشر", "Post"));
                    if (fe.indexOf("premium_required") >= 0) { openSubscriptions(); return; }
                    if (fe.indexOf("video_daily_limit") >= 0) toast(L("وصلت إلى الحد اليومي للفيديو. رقِّ باقتك لزيادة الحد.", "You reached today's video limit. Upgrade your plan to raise it."));
                    else if (fe.indexOf("image_daily_limit") >= 0) toast(L("وصلت إلى الحد اليومي للصور. رقِّ باقتك لزيادة الحد.", "You reached today's photo limit. Upgrade your plan to raise it."));
                    else if (fe.indexOf("tier3_required") >= 0) { toast(L("أنواع المنشور في الباقة الكاملة (4.99$).", "Post types need the Pro plan.")); openSubscriptions(); }
                    else if (fe.indexOf("post_too_long") >= 0) toast(L("المنشور أطول من 1000 حرف.", "Post is over 1000 characters."));
                    else toast(L("فشل النشر: ", "Post failed: ") + fe);
                } });
            }
        };
        cmBgWork = work;
        if (bg) { cmBgBusy = true; cmBgFailed = false; cmPosted = true; cmPosting = false; try { cmDlg.dismiss(); } catch (Throwable ig) {} cmBgShow(); }
        pool.execute(work);
    }

    // ===== رفع الفيديو في الخلفية: دائرة تقدّم تبقى أثناء التصفح =====
    protected CmRing cmBgRing;
    protected boolean cmBgBusy = false, cmBgFailed = false;
    protected Runnable cmBgWork;

    protected class CmRing extends android.view.View {
        int pct = -1, st = 0;
        final android.graphics.Paint pt = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        CmRing(android.content.Context c) { super(c); }
        void set(int pc, int s) { pct = pc; st = s; invalidate(); }
        @Override protected void onDraw(android.graphics.Canvas c) {
            float w = getWidth(), h = getHeight(), sw = dp(4), r = Math.min(w, h) / 2f;
            pt.setStyle(android.graphics.Paint.Style.FILL); pt.setColor(0xFA0A1033);
            c.drawCircle(w / 2f, h / 2f, r, pt);
            pt.setStyle(android.graphics.Paint.Style.STROKE); pt.setStrokeWidth(sw); pt.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            android.graphics.RectF rf = new android.graphics.RectF(sw, sw, w - sw, h - sw);
            pt.setColor(0x3CFFFFFF); c.drawArc(rf, 0, 360, false, pt);
            pt.setColor(st == 2 ? 0xFFFF6B6B : 0xFFF5C35A);
            if (st == 1) c.drawArc(rf, 0, 360, false, pt);
            else if (pct < 0) { long t = android.os.SystemClock.uptimeMillis(); c.drawArc(rf, (t / 4) % 360, 100, false, pt); postInvalidateOnAnimation(); }
            else c.drawArc(rf, -90, 360f * pct / 100f, false, pt);
            pt.setStyle(android.graphics.Paint.Style.FILL); pt.setColor(0xFFFFFFFF);
            if (st == 1) {
                pt.setStyle(android.graphics.Paint.Style.STROKE); pt.setStrokeWidth(dp(3)); pt.setStrokeJoin(android.graphics.Paint.Join.ROUND);
                android.graphics.Path pa = new android.graphics.Path();
                pa.moveTo(w * 0.32f, h * 0.52f); pa.lineTo(w * 0.45f, h * 0.65f); pa.lineTo(w * 0.70f, h * 0.38f);
                c.drawPath(pa, pt);
            } else {
                pt.setTextAlign(android.graphics.Paint.Align.CENTER); pt.setFakeBoldText(true); pt.setTextSize(dp(st == 2 ? 20 : 12));
                String tx = st == 2 ? "!" : (pct < 0 ? "" : pct + "%");
                c.drawText(tx, w / 2f, h / 2f + dp(st == 2 ? 7 : 4), pt);
                pt.setFakeBoldText(false);
            }
        }
    }

    protected void cmProg(final int pct, String text) {
        if (!cmBgBusy) { cmStage(text); return; }
        runOnUiThread(new Runnable() { @Override public void run() { if (cmBgRing != null) cmBgRing.set(pct, 0); } });
    }

    protected void cmBgShow() {
        try {
            if (cmBgRing != null && cmBgRing.getParent() != null) ((ViewGroup) cmBgRing.getParent()).removeView(cmBgRing);
            cmBgRing = new CmRing(this);
            cmBgRing.set(-1, 0);
            int bot = dp(92);
            try { android.view.WindowInsets wi = getWindow().getDecorView().getRootWindowInsets(); if (wi != null) bot += wi.getSystemWindowInsetBottom(); } catch (Throwable ig) {}
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(54), dp(54), android.view.Gravity.BOTTOM | android.view.Gravity.RIGHT);
            lp.bottomMargin = bot; lp.rightMargin = dp(16);
            cmBgRing.setElevation(dp(10));
            cmBgRing.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
                if (cmBgFailed && cmBgWork != null) { cmBgFailed = false; cmBgRing.set(-1, 0); pool.execute(cmBgWork); }
            } });
            cmBgRing.setOnLongClickListener(new View.OnLongClickListener() { @Override public boolean onLongClick(View v) {
                if (cmBgFailed) { cmBgHide(); return true; }
                return false;
            } });
            ((ViewGroup) findViewById(android.R.id.content)).addView(cmBgRing, lp);
        } catch (Throwable e) { cmBgBusy = false; }
    }

    protected void cmBgHide() {
        cmBgBusy = false; cmBgFailed = false;
        try { if (cmBgRing != null && cmBgRing.getParent() != null) ((ViewGroup) cmBgRing.getParent()).removeView(cmBgRing); } catch (Throwable ig) {}
        cmBgRing = null;
    }

    protected void cmBgFinish(String fe) {
        if (fe == null) {
            if (cmBgRing != null) cmBgRing.set(100, 1);
            toast(L("تم نشر الفيديو", "Video posted"));
            try { refresh(); } catch (Throwable ig) {}
            getWindow().getDecorView().postDelayed(new Runnable() { @Override public void run() { cmBgHide(); } }, 1800);
            return;
        }
        if (fe.indexOf("premium_required") >= 0) { cmBgHide(); openSubscriptions(); return; }
        if (fe.indexOf("video_daily_limit") >= 0) { cmBgHide(); toast(L("وصلت إلى الحد اليومي للفيديو. رقِّ باقتك لزيادة الحد.", "You reached today's video limit. Upgrade your plan to raise it.")); return; }
        if (fe.indexOf("tier3_required") >= 0) { cmBgHide(); toast(L("أنواع المنشور في الباقة الكاملة (4.99$).", "Post types need the Pro plan.")); openSubscriptions(); return; }
        if (fe.indexOf("post_too_long") >= 0) { cmBgHide(); toast(L("المنشور أطول من 1000 حرف.", "Post is over 1000 characters.")); return; }
        cmBgFailed = true;
        if (cmBgRing != null) cmBgRing.set(0, 2);
        toast(L("فشل الرفع. اضغط الدائرة للإعادة، أو اضغط مطولًا للإلغاء.", "Upload failed. Tap the circle to retry, or long-press to cancel."));
    }

    protected String cmEnc(String path) throws Exception {
        String[] ps = path.split("/");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ps.length; i++) { if (i > 0) sb.append('/'); sb.append(java.net.URLEncoder.encode(ps[i], "UTF-8").replace("+", "%20")); }
        return sb.toString();
    }

    protected void cmRemove(String bucket, String path) {
        if (path != null && (path.startsWith("v/") || path.startsWith("i/"))) { r2Delete(path); return; }
        try { sendUrl("DELETE", url + "/storage/v1/object/" + bucket + "/" + cmEnc(path), null); } catch (Exception ignore) {}
    }

    // ===== Cloudflare R2 =====
    protected static final String R2_PUB = "https://media.zelosport.net/";

    protected interface R2Progress { void on(int pct, double mb); }

    // استخراج مفتاح R2 من رابط عام (للحذف)؛ يرجع null لو الرابط ليس من R2
    protected String r2KeyFromUrl(String u) {
        if (u != null && u.startsWith(R2_PUB)) return u.substring(R2_PUB.length());
        return null;
    }

    protected String r2Call(String json) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url + "/functions/v1/r2-sign").openConnection();
        c.setRequestMethod("POST");
        c.setRequestProperty("apikey", key);
        c.setRequestProperty("Authorization", "Bearer " + token);
        c.setRequestProperty("Content-Type", "application/json");
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setDoOutput(true);
        c.getOutputStream().write(json.getBytes("UTF-8"));
        int code = c.getResponseCode();
        BufferedReader r = new BufferedReader(new InputStreamReader(code >= 400 ? c.getErrorStream() : c.getInputStream(), "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String ln;
        while ((ln = r.readLine()) != null) sb.append(ln);
        r.close();
        if (code >= 400) { banCheck(sb.toString()); throw new Exception(sb.length() > 0 ? sb.toString() : ("HTTP " + code)); }
        return sb.toString();
    }

    protected void r2Delete(final String key2) {
        pool.execute(new Runnable() { @Override public void run() {
            try { r2Call("{\"action\":\"delete\",\"key\":\"" + key2 + "\"}"); } catch (Exception ignore) {}
        } });
    }

    // رفع بايتات (صور) إلى R2. يرجع {publicUrl,key}
    protected JSONObject r2UploadBytes(byte[] data, String kind, String ctype) throws Exception {
        JSONObject s = new JSONObject(r2Call("{\"kind\":\"" + kind + "\"}"));
        HttpURLConnection c = (HttpURLConnection) new URL(s.getString("uploadUrl")).openConnection();
        c.setRequestMethod("PUT");
        c.setRequestProperty("Content-Type", ctype);
        c.setConnectTimeout(20000);
        c.setReadTimeout(60000);
        c.setDoOutput(true);
        c.setFixedLengthStreamingMode(data.length);
        c.getOutputStream().write(data);
        r2Check(c);
        return s;
    }

    // رفع فيديو من Uri إلى R2 مع نسبة التقدم. يرجع {publicUrl,key}
    protected JSONObject r2UploadVideo(Uri orig, R2Progress pg) throws Exception {
        // تجهيز الفيديو: تصغير إلى 720p ونقل moov للبداية ليبدأ التشغيل فورًا. عند أي فشل يُرفع الأصلي.
        Uri u = orig;
        try { cmStage(L("جارٍ تجهيز الفيديو...", "Preparing video...")); u = VideoPrep.prepare(this, orig, null); } catch (Throwable ignore) { u = orig; }
        try {
            JSONObject res = r2UploadVideo0(u, pg);
            // نحتفظ بنسخة من الفيديو المرفوع في ذاكرة المشغّل ليُفتح فورًا عند صاحبه
            try {
                String pu = res.optString("publicUrl", "");
                if (u != orig && "file".equals(u.getScheme()) && pu.length() > 4) {
                    java.io.File dst = new java.io.File(getCacheDir(), "vv_" + Integer.toHexString(pu.hashCode()) + ".mp4");
                    java.io.File tmp = new java.io.File(dst.getPath() + ".part");
                    java.io.InputStream in = new java.io.FileInputStream(new java.io.File(u.getPath()));
                    java.io.OutputStream out = new java.io.FileOutputStream(tmp);
                    byte[] b = new byte[64 * 1024]; int n;
                    while ((n = in.read(b)) > 0) out.write(b, 0, n);
                    out.close(); in.close();
                    if (!tmp.renameTo(dst)) tmp.delete();
                }
            } catch (Throwable ignore) {}
            return res;
        }
        finally { try { if (u != orig && "file".equals(u.getScheme())) new java.io.File(u.getPath()).delete(); } catch (Throwable ignore) {} }
    }

    private JSONObject r2UploadVideo0(Uri u, R2Progress pg) throws Exception {
        JSONObject s = new JSONObject(r2Call("{\"kind\":\"video\"}"));
        InputStream in = getContentResolver().openInputStream(u);
        long total = 0;
        try {
            android.content.res.AssetFileDescriptor fd = getContentResolver().openAssetFileDescriptor(u, "r");
            total = fd.getLength();
            fd.close();
        } catch (Exception ignore) {}
        HttpURLConnection c = (HttpURLConnection) new URL(s.getString("uploadUrl")).openConnection();
        c.setRequestMethod("PUT");
        c.setRequestProperty("Content-Type", "video/mp4");
        c.setConnectTimeout(20000);
        c.setReadTimeout(120000);
        c.setDoOutput(true);
        if (total > 0) c.setFixedLengthStreamingMode(total); else c.setChunkedStreamingMode(64 * 1024);
        java.io.OutputStream out = c.getOutputStream();
        byte[] buf = new byte[32 * 1024];
        long sent = 0; int last = -1, n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
            sent += n;
            if (total > 0 && pg != null) {
                int pct = (int) Math.min(99, sent * 100 / total);
                if (pct != last) { last = pct; pg.on(pct, total / 1048576.0); }
            }
        }
        in.close();
        out.close();
        r2Check(c);
        return s;
    }

    private void r2Check(HttpURLConnection c) throws Exception {
        int code = c.getResponseCode();
        if (code >= 300) {
            StringBuilder sb = new StringBuilder();
            try {
                BufferedReader r = new BufferedReader(new InputStreamReader(c.getErrorStream(), "UTF-8"));
                String ln;
                while ((ln = r.readLine()) != null) sb.append(ln);
                r.close();
            } catch (Exception ignore) {}
            throw new Exception(sb.length() > 0 ? sb.toString() : ("HTTP " + code));
        }
    }

    // إرسال خام (للتخزين والصفوف التي نحتاج إرجاعها)
    protected String cmHttp(String method, String full, byte[] body, String ctype, String upsert) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(full).openConnection();
        c.setRequestMethod(method);
        c.setRequestProperty("apikey", key);
        c.setRequestProperty("Authorization", "Bearer " + token);
        c.setRequestProperty("Content-Type", ctype);
        if (upsert != null) c.setRequestProperty("x-upsert", upsert); else c.setRequestProperty("Prefer", "return=representation");
        c.setConnectTimeout(15000);
        c.setReadTimeout(60000);
        c.setDoOutput(true);
        c.getOutputStream().write(body);
        int code = c.getResponseCode();
        BufferedReader r = new BufferedReader(new InputStreamReader(code >= 400 ? c.getErrorStream() : c.getInputStream(), "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String ln;
        while ((ln = r.readLine()) != null) sb.append(ln);
        r.close();
        if (code >= 400) { banCheck(sb.toString()); throw new Exception(sb.toString().length() > 0 ? sb.toString() : ("HTTP " + code)); }
        return sb.toString();
    }

    // ================= اختيار الوسائط: كاميرا / معرض / قصّ الفيديو =================
    protected interface MediaCb { void picked(Uri u, boolean video); }
    protected static final int MP_GAL = 7401, MP_CAM_IMG = 7402, MP_CAM_VID = 7403;
    protected static final long MP_MAX_SECS = 60;
    private MediaCb mpCb;
    private java.io.File mpCamFile;

    protected ImageView mpIconBtn(int type) {
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(new Ic(type, GOLD, false, dp(24)));
        iv.setScaleType(ImageView.ScaleType.CENTER);
        iv.setBackground(rbg(CARD, 0x44F5C35A, 22));
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(46), dp(46)));
        return iv;
    }

    private TextView mpRow(String text, int icon) {
        TextView t = tv(Color.WHITE, 16, true);
        t.setText(text);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setPadding(dp(18), dp(16), dp(18), dp(16));
        t.setBackground(rbg(CARD, 0x33FFFFFF, 14));
        if (icon >= 0) { t.setCompoundDrawablesRelativeWithIntrinsicBounds(new Ic(icon, GOLD, false, dp(24)), null, null, null); t.setCompoundDrawablePadding(dp(14)); }
        return t;
    }

    // أيقونة الكاميرا: التقاط صورة أو تصوير فيديو
    protected void mediaCameraShow(final MediaCb cb) {
        mpCb = cb;
        final Dialog d = sheetDialog(false);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(rbg(NAVY, 0x22FFFFFF, 22));
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(dp(16), dp(16), dp(16), dp(16) + navH());
        TextView h = tv(GOLD, 17, true);
        h.setText(L("الكاميرا", "Camera"));
        h.setGravity(Gravity.CENTER);
        root.addView(h, new LinearLayout.LayoutParams(-1, -2));
        TextView ph = mpRow(L("التقاط صورة", "Take a photo"), 31);
        TextView vd = mpRow(L("تصوير فيديو (حتى 60 ثانية)", "Record a video (up to 60 s)"), 33);
        TextView no = mpRow(L("إلغاء", "Cancel"), -1);
        no.setTextColor(MUTED); no.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(10);
        root.addView(ph, lp); root.addView(vd, lp); root.addView(no, lp);
        ph.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); mpOpenCamera(true); } });
        vd.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); mpOpenCamera(false); } });
        no.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); } });
        d.setContentView(root);
        d.show();
    }

    // غرف الدردشة: اختيار صورة/فيديو (معرض أو كاميرا) ثم إرساله إلى الغرفة
    @Override protected void rmPickMedia(boolean camera) {
        MediaCb cb = new MediaCb() { @Override public void picked(Uri u, boolean video) { rmSendMedia(u, video); } };
        if (camera) mediaCameraShow(cb); else mediaAttachShow(cb);
    }

    // الصورة الشخصية: التقاط صورة / معرض (صور فقط) / بطاقة NFT (اختياري)
    protected void mediaPhotoShow(final MediaCb cb, final Runnable nft) {
        mpCb = cb;
        final Dialog d = sheetDialog(false);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(rbg(NAVY, 0x22FFFFFF, 22));
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(dp(16), dp(16), dp(16), dp(16) + navH());
        TextView h = tv(GOLD, 17, true);
        h.setText(L("الصورة الشخصية", "Profile photo"));
        h.setGravity(Gravity.CENTER);
        root.addView(h, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(10);
        TextView ph = mpRow(L("التقاط صورة بالكاميرا", "Take a photo"), 31);
        TextView gl = mpRow(L("اختيار من المعرض", "Choose from gallery"), -1);
        root.addView(ph, lp); root.addView(gl, lp);
        if (nft != null) {
            TextView nf = mpRow(L("اختيار من بطاقات NFT", "Choose from NFT cards"), -1);
            root.addView(nf, lp);
            nf.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); nft.run(); } });
        }
        TextView no = mpRow(L("إلغاء", "Cancel"), -1);
        no.setTextColor(MUTED); no.setGravity(Gravity.CENTER);
        root.addView(no, lp);
        ph.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); mpOpenCamera(true); } });
        gl.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            d.dismiss();
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("image/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            try { startActivityForResult(Intent.createChooser(i, null), MP_GAL); }
            catch (Exception e) { toast(L("تعذّر فتح المعرض", "Could not open the gallery")); }
        } });
        no.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); } });
        d.setContentView(root);
        d.show();
    }

    // أيقونة الإرفاق: معرض الهاتف (صور وفيديو معاً)
    protected void mediaAttachShow(MediaCb cb) {
        mpCb = cb;
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[] { "image/*", "video/*" });
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try { startActivityForResult(Intent.createChooser(i, null), MP_GAL); }
        catch (Exception e) { toast(L("تعذّر فتح المعرض", "Could not open the gallery")); }
    }

    private Uri mpFileUri(java.io.File f) throws Exception {
        Class<?> fp = Class.forName("androidx.core.content.FileProvider");
        return (Uri) fp.getMethod("getUriForFile", Context.class, String.class, java.io.File.class).invoke(null, this, getPackageName() + ".fileprovider", f);
    }

    private void mpOpenCamera(boolean image) {
        try {
            mpCleanCache();
            mpCamFile = new java.io.File(getCacheDir(), "cam_" + System.currentTimeMillis() + (image ? ".jpg" : ".mp4"));
            Uri out = mpFileUri(mpCamFile);
            Intent it = new Intent(image ? android.provider.MediaStore.ACTION_IMAGE_CAPTURE : android.provider.MediaStore.ACTION_VIDEO_CAPTURE);
            it.putExtra(android.provider.MediaStore.EXTRA_OUTPUT, out);
            if (!image) { it.putExtra(android.provider.MediaStore.EXTRA_DURATION_LIMIT, (int) MP_MAX_SECS); it.putExtra(android.provider.MediaStore.EXTRA_VIDEO_QUALITY, 1); }
            it.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            it.setClipData(android.content.ClipData.newRawUri("out", out));
            startActivityForResult(it, image ? MP_CAM_IMG : MP_CAM_VID);
        } catch (Throwable e) { toast(L("تعذّر فتح الكاميرا", "Could not open the camera")); }
    }

    // حذف ملفات الكاميرا والقصّ القديمة من الكاش
    private void mpCleanCache() {
        try {
            java.io.File[] fs = getCacheDir().listFiles();
            if (fs == null) return;
            long old = System.currentTimeMillis() - 30L * 60 * 1000;
            for (java.io.File f : fs) {
                String n = f.getName();
                if ((n.startsWith("cam_") || n.startsWith("trim_")) && f.lastModified() < old) f.delete();
            }
        } catch (Exception ignore) {}
    }

    // نتيجة الكاميرا/المعرض. يرجع true إن عالجها
    protected boolean mpOnResult(int code, int res, Intent data) {
        if (code != MP_GAL && code != MP_CAM_IMG && code != MP_CAM_VID) return false;
        if (res != RESULT_OK || mpCb == null) return true;
        Uri u = null;
        if (code == MP_GAL) u = data != null ? data.getData() : null;
        else if (mpCamFile != null && mpCamFile.exists() && mpCamFile.length() > 0) u = Uri.fromFile(mpCamFile);
        else if (data != null) u = data.getData();
        if (u == null) { toast(L("لم يُحفظ الملف", "File was not saved")); return true; }
        if (code == MP_CAM_IMG) { mpCb.picked(u, false); return true; }
        if (code == MP_CAM_VID) { mpVideoChosen(u); return true; }
        String mt = null;
        try { mt = getContentResolver().getType(u); } catch (Exception ignore) {}
        if (mt != null && mt.startsWith("image/")) mpCb.picked(u, false);
        else if (mt != null && mt.startsWith("video/")) mpVideoChosen(u);
        else toast(L("اختر صورة أو فيديو", "Choose an image or a video"));
        return true;
    }

    // فيديو مختار: إن كان أطول من 60 ثانية تظهر شاشة القصّ
    private void mpVideoChosen(final Uri u) {
        pool.execute(new Runnable() { @Override public void run() {
            long dur = 0;
            try {
                android.media.MediaMetadataRetriever mr = new android.media.MediaMetadataRetriever();
                mr.setDataSource(Compose.this, u);
                String s = mr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION);
                mr.release();
                dur = s == null ? 0 : Long.parseLong(s);
            } catch (Exception e) { dur = 0; }
            final long fd = dur;
            runOnUiThread(new Runnable() { @Override public void run() {
                if (fd <= 0) { toast(L("تعذّر قراءة الفيديو.", "Could not read the video.")); return; }
                if (fd <= MP_MAX_SECS * 1000) { if (mpCb != null) mpCb.picked(u, true); }
                else mpTrimDialog(u, fd);
            } });
        } });
    }

    private static String mpFmt(long ms) {
        long s = ms / 1000;
        return String.format(java.util.Locale.US, "%d:%02d", s / 60, s % 60);
    }

    // شريط اختيار الجزء: إطار ذهبي بمقبضين، يُسحب أو يُسحب أحد طرفيه
    private class RangeBar extends View {
        long dur, a, b; final long maxWin = MP_MAX_SECS * 1000, minWin = 1000;
        int mode = 0; float lastX;
        Runnable onChange;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        RangeBar(Context c, long d) { super(c); dur = d; a = 0; b = Math.min(d, maxWin); setLayoutDirection(View.LAYOUT_DIRECTION_LTR); }
        float x(long t) { float w = getWidth() - 2 * dp(14); return dp(14) + w * t / dur; }
        long t(float x) { float w = getWidth() - 2 * dp(14); return Math.max(0, Math.min(dur, (long) ((x - dp(14)) / w * dur))); }
        @Override protected void onDraw(Canvas cv) {
            float h = getHeight(), top = h * 0.2f, bot = h * 0.8f;
            p.setStyle(Paint.Style.FILL); p.setColor(CARD);
            cv.drawRoundRect(new RectF(dp(14), top, getWidth() - dp(14), bot), dp(8), dp(8), p);
            RectF r = new RectF(x(a), top - dp(4), x(b), bot + dp(4));
            p.setColor(0x33F5C35A); cv.drawRoundRect(r, dp(8), dp(8), p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(3)); p.setColor(GOLD); cv.drawRoundRect(r, dp(8), dp(8), p);
            p.setStyle(Paint.Style.FILL); p.setColor(GOLD);
            cv.drawRoundRect(new RectF(x(a) - dp(7), top - dp(8), x(a) + dp(7), bot + dp(8)), dp(5), dp(5), p);
            cv.drawRoundRect(new RectF(x(b) - dp(7), top - dp(8), x(b) + dp(7), bot + dp(8)), dp(5), dp(5), p);
        }
        @Override public boolean onTouchEvent(android.view.MotionEvent e) {
            float ex = e.getX();
            if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                getParent().requestDisallowInterceptTouchEvent(true);
                float da = Math.abs(ex - x(a)), db = Math.abs(ex - x(b)), th = dp(30);
                if (da <= th && da <= db) mode = 1;
                else if (db <= th) mode = 2;
                else if (ex > x(a) && ex < x(b)) mode = 3;
                else mode = 0;
                lastX = ex; return true;
            }
            if (e.getAction() == android.view.MotionEvent.ACTION_MOVE && mode != 0) {
                long tt = t(ex);
                if (mode == 1) { a = Math.min(tt, b - minWin); if (b - a > maxWin) b = a + maxWin; }
                else if (mode == 2) { b = Math.max(tt, a + minWin); if (b - a > maxWin) a = b - maxWin; }
                else { long w = b - a, d2 = t(ex) - t(lastX); long na = Math.max(0, Math.min(dur - w, a + d2)); a = na; b = na + w; }
                a = Math.max(0, a); b = Math.min(dur, b);
                lastX = ex; invalidate();
                if (onChange != null) onChange.run();
                return true;
            }
            if (e.getAction() == android.view.MotionEvent.ACTION_UP || e.getAction() == android.view.MotionEvent.ACTION_CANCEL) { mode = 0; return true; }
            return true;
        }
    }

    private void mpTrimDialog(final Uri u, final long dur) {
        final Dialog d = sheetDialog(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(NAVY);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(dp(14), statusH() + dp(10), dp(14), dp(14) + navH());
        TextView h = tv(GOLD, 18, true);
        h.setText(L("✂️ قصّ الفيديو", "✂️ Trim video"));
        h.setGravity(Gravity.CENTER);
        root.addView(h, new LinearLayout.LayoutParams(-1, -2));
        final VideoView vv = new VideoView(this);
        FrameLayout vf = new FrameLayout(this);
        vf.setBackgroundColor(0xFF000000);
        vf.addView(vv, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        LinearLayout.LayoutParams vl = new LinearLayout.LayoutParams(-1, 0, 1f);
        vl.topMargin = dp(10);
        root.addView(vf, vl);
        final RangeBar rb = new RangeBar(this, dur);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, dp(64));
        rl.topMargin = dp(12);
        root.addView(rb, rl);
        final TextView info = tv(Color.WHITE, 14, true);
        info.setGravity(Gravity.CENTER);
        root.addView(info, new LinearLayout.LayoutParams(-1, -2));
        TextView hint = tv(MUTED, 12, false);
        hint.setText(L("الحد الأقصى 60 ثانية. حرّك الإطار الذهبي أو اسحب طرفيه لاختيار الجزء.", "Max 60 seconds. Drag the gold frame or its edges to choose the part."));
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, -2);
        hl.topMargin = dp(4);
        root.addView(hint, hl);
        TextView ok = pill(L("قصّ واستخدام", "Trim & use"), NAVY, GOLD, 0);
        TextView no = pill(L("إلغاء", "Cancel"), Color.WHITE, CARD, 0x33FFFFFF);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, -2);
        bl.topMargin = dp(12);
        root.addView(ok, bl);
        LinearLayout.LayoutParams bl2 = new LinearLayout.LayoutParams(-1, -2);
        bl2.topMargin = dp(8);
        root.addView(no, bl2);

        final android.os.Handler hd = new android.os.Handler(android.os.Looper.getMainLooper());
        final Runnable[] loop = new Runnable[1];
        final Runnable upd = new Runnable() { @Override public void run() {
            info.setText("‎" + L("البداية ", "Start ") + mpFmt(rb.a) + "   •   " + L("المدة ", "Length ") + mpFmt(rb.b - rb.a) + "   •   " + L("النهاية ", "End ") + mpFmt(rb.b));
        } };
        rb.onChange = new Runnable() { @Override public void run() { upd.run(); try { vv.seekTo((int) rb.a); } catch (Exception ignore) {} } };
        upd.run();
        vv.setVideoURI(u);
        vv.setOnPreparedListener(new android.media.MediaPlayer.OnPreparedListener() { @Override public void onPrepared(android.media.MediaPlayer mp) {
            mp.setLooping(false);
            vv.seekTo((int) rb.a); vv.start();
            loop[0] = new Runnable() { @Override public void run() {
                try { if (vv.getCurrentPosition() >= rb.b || !vv.isPlaying()) { vv.seekTo((int) rb.a); vv.start(); } } catch (Exception ignore) {}
                hd.postDelayed(this, 250);
            } };
            hd.postDelayed(loop[0], 250);
        } });
        d.setOnDismissListener(new DialogInterface.OnDismissListener() { @Override public void onDismiss(DialogInterface x) { hd.removeCallbacksAndMessages(null); try { vv.stopPlayback(); } catch (Exception ignore) {} } });
        no.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); } });
        ok.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            final long s = rb.a, e = rb.b;
            d.dismiss();
            final Dialog pg = new AlertDialog.Builder(Compose.this).setMessage(L("جارٍ قصّ الفيديو...", "Trimming video...")).setCancelable(false).show();
            pool.execute(new Runnable() { @Override public void run() {
                Uri out = null; String err = null;
                try { out = Uri.fromFile(mpTrim(u, s, e)); } catch (Throwable t) { err = String.valueOf(t.getMessage()); }
                final Uri fo = out; final String fe = err;
                runOnUiThread(new Runnable() { @Override public void run() {
                    try { pg.dismiss(); } catch (Exception ignore) {}
                    if (fo == null) { toast(L("تعذّر قصّ الفيديو", "Could not trim the video")); return; }
                    if (mpCb != null) mpCb.picked(fo, true);
                } });
            } });
        } });
        d.setContentView(root);
        d.show();
    }

    // قصّ بدون إعادة ترميز (سريع وبلا فقد جودة). يبدأ من أول إطار مفتاحي بعد البداية فلا تتجاوز المدة 60 ثانية
    private java.io.File mpTrim(Uri src, long startMs, long endMs) throws Exception {
        java.io.File out = new java.io.File(getCacheDir(), "trim_" + System.currentTimeMillis() + ".mp4");
        android.media.MediaExtractor ex = new android.media.MediaExtractor();
        ex.setDataSource(this, src, null);
        int n = ex.getTrackCount();
        int[] map = new int[n];
        android.media.MediaMuxer mux = new android.media.MediaMuxer(out.getAbsolutePath(), android.media.MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
        int vTrack = -1; int rot = 0;
        try {
            android.media.MediaMetadataRetriever mr = new android.media.MediaMetadataRetriever();
            mr.setDataSource(this, src);
            String r = mr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION);
            mr.release();
            if (r != null) rot = Integer.parseInt(r);
        } catch (Exception ignore) {}
        if (rot != 0) mux.setOrientationHint(rot);
        int added = 0;
        for (int i = 0; i < n; i++) {
            android.media.MediaFormat f = ex.getTrackFormat(i);
            String mime = f.getString(android.media.MediaFormat.KEY_MIME);
            map[i] = -1;
            if (mime != null && (mime.startsWith("video/") || mime.startsWith("audio/"))) {
                ex.selectTrack(i);
                map[i] = mux.addTrack(f);
                if (mime.startsWith("video/")) vTrack = i;
                added++;
            }
        }
        if (added == 0 || vTrack < 0) { try { mux.release(); } catch (Exception ignore) {} ex.release(); throw new Exception("no tracks"); }
        mux.start();
        ex.seekTo(startMs * 1000, android.media.MediaExtractor.SEEK_TO_NEXT_SYNC);
        long base = -1, endUs = endMs * 1000;
        java.nio.ByteBuffer buf = java.nio.ByteBuffer.allocate(4 * 1024 * 1024);
        android.media.MediaCodec.BufferInfo bi = new android.media.MediaCodec.BufferInfo();
        long wrote = 0;
        while (true) {
            int ti = ex.getSampleTrackIndex();
            if (ti < 0) break;
            long ts = ex.getSampleTime();
            if (ts > endUs) break;
            if (base < 0) { if (ti != vTrack) { ex.advance(); continue; } base = ts; }
            if (ts < base) { ex.advance(); continue; }
            buf.clear();
            int sz = ex.readSampleData(buf, 0);
            if (sz < 0) break;
            bi.set(0, sz, ts - base, ex.getSampleFlags());
            if (map[ti] >= 0) { mux.writeSampleData(map[ti], buf, bi); wrote++; }
            ex.advance();
        }
        try { mux.stop(); } catch (Exception ignore) {}
        mux.release();
        ex.release();
        if (wrote == 0 || out.length() < 1000) { out.delete(); throw new Exception("empty"); }
        return out;
    }

    // تصحيح اتجاه الصورة حسب EXIF (صور الكاميرا تأتي مقلوبة أحياناً)
    protected Bitmap mpExifFix(Uri u, Bitmap b) {
        try {
            InputStream in = getContentResolver().openInputStream(u);
            int o = new android.media.ExifInterface(in).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1);
            in.close();
            int deg = o == 6 ? 90 : o == 3 ? 180 : o == 8 ? 270 : 0;
            if (deg == 0) return b;
            android.graphics.Matrix m = new android.graphics.Matrix();
            m.postRotate(deg);
            return Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
        } catch (Throwable e) { return b; }
    }

    // ===== مشاركة المنشور: صف أيقونات التطبيقات + بطاقة «شارك منشورك» =====
    protected String cmLastPostId = "", cmLastContent = "";
    protected boolean cmPosted = false;

    // ===== المسودات (محلية على الهاتف، لكل حساب) =====
    protected JSONArray cmDraftList() {
        try { return new JSONArray(getSharedPreferences("zn_drafts", MODE_PRIVATE).getString("d_" + uid, "[]")); } catch (Throwable e) { return new JSONArray(); }
    }
    protected void cmDraftStore(JSONArray a) {
        try { getSharedPreferences("zn_drafts", MODE_PRIVATE).edit().putString("d_" + uid, a.toString()).apply(); } catch (Throwable ignore) {}
    }
    protected void cmDraftAdd(String t) {
        try {
            JSONArray old = cmDraftList(), a = new JSONArray();
            JSONObject o = new JSONObject(); o.put("t", t); o.put("ts", System.currentTimeMillis());
            a.put(o);
            for (int i = 0; i < old.length() && a.length() < 10; i++) { JSONObject x = old.getJSONObject(i); if (!t.equals(x.optString("t"))) a.put(x); }
            cmDraftStore(a);
        } catch (Throwable ignore) {}
    }
    protected void cmDraftsSheet() {
        final Dialog d = sheetDialog(false);
        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(12), dp(14), navH() + dp(12));
        GradientDrawable pbg = new GradientDrawable();
        pbg.setColor(0xFF111A4A);
        pbg.setCornerRadii(new float[] { dp(24), dp(24), dp(24), dp(24), 0, 0, 0, 0 });
        pbg.setStroke(dp(1), 0x33F5C35A);
        box.setBackground(pbg);
        TextView ttl = tv(Color.WHITE, 18, true);
        ttl.setText(L("مسوداتي", "My drafts"));
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tl.setMargins(dp(4), 0, dp(4), dp(10));
        box.addView(ttl, tl);
        final JSONArray a = cmDraftList();
        SimpleDateFormat sf = new SimpleDateFormat("d/M HH:mm");
        for (int i = 0; i < a.length(); i++) {
            final JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            final String t = o.optString("t");
            final int idx = i;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            GradientDrawable cg = new GradientDrawable(); cg.setColor(0xFF16205C); cg.setCornerRadius(dp(16)); cg.setStroke(dp(1), 0x44F5C35A);
            card.setBackground(cg);
            TextView tx = tv(Color.WHITE, 14, false);
            tx.setText(t.length() > 90 ? t.substring(0, 90) + "…" : t);
            card.addView(tx);
            TextView tm = tv(MUTED, 12, false);
            tm.setText(sf.format(new Date(o.optLong("ts"))));
            card.addView(tm);
            LinearLayout br = new LinearLayout(this);
            br.setGravity(Gravity.CENTER_VERTICAL);
            TextView go = pill(L("متابعة", "Continue"), NAVY, GOLD, 0);
            go.setPadding(dp(18), dp(7), dp(18), dp(7));
            go.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
                try { cmText.setText(t); cmText.setSelection(cmText.getText().length()); } catch (Throwable ig) {}
                JSONArray b2 = cmDraftList(), n2 = new JSONArray();
                for (int k = 0; k < b2.length(); k++) { JSONObject x = b2.optJSONObject(k); if (x != null && !t.equals(x.optString("t"))) n2.put(x); }
                cmDraftStore(n2);
                d.dismiss();
            } });
            br.addView(go);
            TextView del = tv(0xFFFF9B9B, 14, true);
            del.setText(L("حذف", "Delete"));
            del.setPadding(dp(18), dp(7), dp(18), dp(7));
            del.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
                JSONArray b2 = cmDraftList(), n2 = new JSONArray();
                for (int k = 0; k < b2.length(); k++) { JSONObject x = b2.optJSONObject(k); if (x != null && !t.equals(x.optString("t"))) n2.put(x); }
                cmDraftStore(n2);
                d.dismiss();
                if (n2.length() > 0) cmDraftsSheet();
            } });
            br.addView(del);
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bl.topMargin = dp(8);
            card.addView(br, bl);
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cl.bottomMargin = dp(8);
            box.addView(card, cl);
        }
        d.setContentView(box);
        d.show();
    }

    protected boolean pkgInstalled(String p) {
        try { getPackageManager().getPackageInfo(p, 0); return true; } catch (Throwable e) { return false; }
    }

    protected class AppIc extends Drawable {
        final String kind; final int px;
        AppIc(String kind, int px) { this.kind = kind; this.px = px; }
        @Override public int getIntrinsicWidth() { return px; }
        @Override public int getIntrinsicHeight() { return px; }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        Bitmap bmp; boolean tried;
        @Override public void draw(Canvas c) {
            if (!tried) { tried = true; bmp = ShareIcons.get(kind); }
            if (bmp != null) {
                Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
                c.drawBitmap(bmp, null, new RectF(0, 0, px, px), bp);
                return;
            }
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            float s = px / 100f;
            int bg = "wa".equals(kind) ? 0xFF25D366 : "tg".equals(kind) ? 0xFF2AABEE : "x".equals(kind) ? 0xFF000000 : "fb".equals(kind) ? 0xFF1877F2 : "link".equals(kind) ? GOLD : 0xFF4659C8;
            p.setColor(bg);
            c.drawCircle(50 * s, 50 * s, 50 * s, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
            int fg = "link".equals(kind) ? NAVY : Color.WHITE;
            p.setColor(fg);
            if ("wa".equals(kind)) {
                p.setStrokeWidth(7 * s);
                c.drawCircle(50 * s, 48 * s, 24 * s, p);
                Path t = new Path(); t.moveTo(30 * s, 78 * s); t.lineTo(33 * s, 64 * s); t.lineTo(44 * s, 71 * s); t.close();
                p.setStyle(Paint.Style.FILL); c.drawPath(t, p);
            } else if ("tg".equals(kind)) {
                p.setStyle(Paint.Style.FILL);
                Path a = new Path(); a.moveTo(78 * s, 26 * s); a.lineTo(24 * s, 47 * s); a.lineTo(44 * s, 55 * s); a.close(); c.drawPath(a, p);
                Path b = new Path(); b.moveTo(78 * s, 26 * s); b.lineTo(44 * s, 55 * s); b.lineTo(52 * s, 76 * s); b.close(); c.drawPath(b, p);
            } else if ("x".equals(kind)) {
                p.setStrokeWidth(8 * s);
                c.drawLine(30 * s, 30 * s, 70 * s, 70 * s, p); c.drawLine(70 * s, 30 * s, 30 * s, 70 * s, p);
            } else if ("fb".equals(kind)) {
                p.setStyle(Paint.Style.FILL); p.setTextSize(70 * s); p.setTypeface(Typeface.DEFAULT_BOLD); p.setTextAlign(Paint.Align.CENTER);
                c.drawText("f", 54 * s, 74 * s, p);
            } else if ("link".equals(kind)) {
                p.setStrokeWidth(7 * s);
                c.drawRoundRect(new RectF(22 * s, 38 * s, 56 * s, 62 * s), 12 * s, 12 * s, p);
                c.drawRoundRect(new RectF(44 * s, 38 * s, 78 * s, 62 * s), 12 * s, 12 * s, p);
            } else {
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(30 * s, 50 * s, 6 * s, p); c.drawCircle(50 * s, 50 * s, 6 * s, p); c.drawCircle(70 * s, 50 * s, 6 * s, p);
            }
        }
    }

    protected View appShareItem(String kind, String label, final Runnable act) {
        LinearLayout it = new LinearLayout(this);
        it.setOrientation(LinearLayout.VERTICAL);
        it.setGravity(Gravity.CENTER_HORIZONTAL);
        it.setPadding(dp(8), dp(4), dp(8), dp(4));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(new AppIc(kind, dp(56)));
        it.addView(iv, new LinearLayout.LayoutParams(dp(56), dp(56)));
        TextView t = tv(Color.WHITE, 11, false);
        t.setText(label); t.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(dp(72), ViewGroup.LayoutParams.WRAP_CONTENT);
        tl.topMargin = dp(6);
        it.addView(t, tl);
        it.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { act.run(); } });
        return it;
    }

    protected void appShareSheet(final String link, final boolean afterPost, String preview) {
        if (link == null || link.length() == 0) { toast(L("تعذّر إنشاء الرابط", "Could not create the link")); return; }
        final Dialog d = sheetDialog(false);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(10), dp(14), navH() + dp(12));
        GradientDrawable pbg = new GradientDrawable();
        pbg.setColor(0xFF111A4A);
        pbg.setCornerRadii(new float[] { dp(24), dp(24), dp(24), dp(24), 0, 0, 0, 0 });
        pbg.setStroke(dp(1), 0x33F5C35A);
        box.setBackground(pbg);
        GradientDrawable grg = new GradientDrawable();
        grg.setColor(0x33FFFFFF); grg.setCornerRadius(dp(3));
        View gr = new View(this); gr.setBackground(grg);
        LinearLayout.LayoutParams grl = new LinearLayout.LayoutParams(dp(40), dp(5));
        grl.gravity = Gravity.CENTER_HORIZONTAL; grl.setMargins(0, 0, 0, dp(10));
        box.addView(gr, grl);
        if (afterPost) {
            TextView ck = tv(NAVY, 28, true);
            ck.setText("✓"); ck.setGravity(Gravity.CENTER);
            GradientDrawable cg = new GradientDrawable(); cg.setShape(GradientDrawable.OVAL); cg.setColor(GOLD);
            ck.setBackground(cg);
            LinearLayout.LayoutParams ckl = new LinearLayout.LayoutParams(dp(54), dp(54));
            ckl.gravity = Gravity.CENTER_HORIZONTAL; ckl.setMargins(0, dp(4), 0, dp(8));
            box.addView(ck, ckl);
            TextView ttl = tv(Color.WHITE, 20, true);
            ttl.setText(L("تم نشر منشورك", "Your post is live")); ttl.setGravity(Gravity.CENTER);
            box.addView(ttl);
            TextView sub = tv(MUTED, 13, false);
            sub.setText(L("شاركه الآن ليصل لأصدقائك ومتابعيك", "Share it now so friends and followers see it")); sub.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            sl.setMargins(0, dp(4), 0, dp(12));
            box.addView(sub, sl);
            if (preview != null && preview.trim().length() > 0) {
                String pv = preview.trim(); if (pv.length() > 110) pv = pv.substring(0, 110) + "…";
                TextView pc = tv(Color.WHITE, 14, false);
                pc.setText(pv); pc.setPadding(dp(14), dp(12), dp(14), dp(12));
                GradientDrawable pg = new GradientDrawable(); pg.setColor(0xFF16205C); pg.setCornerRadius(dp(14)); pg.setStroke(dp(1), 0x44F5C35A);
                pc.setBackground(pg);
                LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                pl.setMargins(0, 0, 0, dp(14));
                box.addView(pc, pl);
            }
        } else {
            TextView ttl = tv(Color.WHITE, 18, true);
            ttl.setText(L("مشاركة المنشور", "Share post"));
            LinearLayout.LayoutParams tl2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tl2.setMargins(dp(6), dp(4), dp(6), dp(10));
            box.addView(ttl, tl2);
        }
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final String[][] apps = {
            { "wa", "com.whatsapp", L("واتساب", "WhatsApp") },
            { "tg", "org.telegram.messenger", L("تيليغرام", "Telegram") },
            { "x", "com.twitter.android", "X" },
            { "fb", "com.facebook.katana", L("فيسبوك", "Facebook") }
        };
        for (final String[] a : apps) {
            if (!pkgInstalled(a[1])) continue;
            row.addView(appShareItem(a[0], a[2], new Runnable() { public void run() {
                d.dismiss();
                try {
                    Intent i = new Intent(Intent.ACTION_SEND);
                    i.setType("text/plain"); i.putExtra(Intent.EXTRA_TEXT, link); i.setPackage(a[1]);
                    startActivity(i);
                } catch (Throwable e) { appShareChooser(link); }
            } }));
        }
        row.addView(appShareItem("link", L("نسخ الرابط", "Copy link"), new Runnable() { public void run() {
            d.dismiss();
            android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("link", link));
            toast(L("تم نسخ الرابط", "Link copied"));
        } }));
        row.addView(appShareItem("more", L("المزيد", "More"), new Runnable() { public void run() { d.dismiss(); appShareChooser(link); } }));
        hs.addView(row);
        box.addView(hs);
        if (afterPost) {
            TextView skip = tv(MUTED, 15, true);
            skip.setText(L("تخطي", "Skip")); skip.setGravity(Gravity.CENTER); skip.setPadding(dp(8), dp(14), dp(8), dp(4));
            skip.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); } });
            box.addView(skip);
        }
        d.setContentView(box);
        d.show();
    }

    protected void appShareChooser(String link) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain"); i.putExtra(Intent.EXTRA_TEXT, link);
        startActivity(Intent.createChooser(i, T("مشاركة")));
    }
}
