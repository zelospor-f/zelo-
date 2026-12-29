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


public class Home extends Stories {
    // ---------------- شاشة الفيديو الواحدة ----------------
    protected Dialog vDlg;
    protected List<JSONObject> vList = new ArrayList<JSONObject>();
    protected int vPos = 0;
    protected VideoView vVv;
    protected android.media.MediaPlayer vMp;
    protected VideoView vSb;          // مشغّل احتياطي يحمّل الفيديو التالي مسبقًا (تمرير فوري)
    protected int vSbPos = -1;
    protected boolean vSbReady = false;
    protected VideoView vPv;          // مشغّل احتياطي للفيديو السابق
    protected int vPvPos = -1;
    protected boolean vPvReady = false;
    protected boolean vMuted = false, vPaused = false;
    protected final android.os.Handler vH = new android.os.Handler();
    protected Runnable vTick;
    protected ImageView vAvImg;
    protected TextView vAvLetter, vName, vUser, vCap, vTime, vPlay, vMute;
    protected View vFill;
    protected FrameLayout vTrack;
    protected ImageView[] vIc = new ImageView[6];
    protected TextView[] vCt = new TextView[6];
    protected int vTrackW = 0;
    protected final ExecutorService vPf = Executors.newFixedThreadPool(2);
    protected volatile int vGen = 0;

    // ملف الفيديو المخبّأ مؤقتًا (للتشغيل الفوري عند السحب)
    protected java.io.File vCacheFile(String u) {
        return new java.io.File(getCacheDir(), "vv_" + Integer.toHexString(u.hashCode()) + ".mp4");
    }

    // يحمّل الفيديوهات القادمة (التالي، ثم الذي بعده، ثم السابق) في الخلفية
    protected void vPrefetch() {
        if (vidSaveData()) return;
        final List<String> urls = new ArrayList<String>();
        int[] offs = { 1, 2, 3, -1 };
        for (int k = 0; k < offs.length; k++) {
            int q = vPos + offs[k];
            if (q >= 0 && q < vList.size()) {
                String u = vList.get(q).isNull("video_url") ? "" : vList.get(q).optString("video_url", "");
                if (u.length() > 4) urls.add(u);
            }
        }
        final int gen = ++vGen;
        for (final String u : urls) {
            vPf.execute(new Runnable() {
                @Override public void run() {
                    if (gen != vGen || vDlg == null) return;
                    vFetch(u);
                }
            });
        }
    }

    protected void vFetch(String u) {
        java.io.File f = vCacheFile(u);
        if (f.exists() && f.length() > 0) { f.setLastModified(System.currentTimeMillis()); return; }
        java.io.File tmp = new java.io.File(f.getPath() + ".part");
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(u).openConnection();
            c.setConnectTimeout(10000);
            c.setReadTimeout(20000);
            if (c.getResponseCode() != 200) return;
            long len = c.getContentLength();
            if (len > 40L * 1024 * 1024) return; // لا نحمّل الملفات الكبيرة مسبقًا
            InputStream in = c.getInputStream();
            java.io.FileOutputStream out = new java.io.FileOutputStream(tmp);
            byte[] buf = new byte[32768];
            int n;
            long tot = 0;
            while ((n = in.read(buf)) > 0) { out.write(buf, 0, n); tot += n; if (tot > 40L * 1024 * 1024) break; }
            out.close();
            in.close();
            if (tot > 0 && tot <= 40L * 1024 * 1024 && (len <= 0 || tot == len)) tmp.renameTo(f);
            else tmp.delete();
            vTrim();
        } catch (Exception e) {
            try { tmp.delete(); } catch (Exception ignore) {}
        } finally {
            if (c != null) { try { c.disconnect(); } catch (Exception ignore) {} }
        }
    }

    // أبقِ 8 ملفات فقط
    protected void vTrim() {
        try {
            java.io.File[] fs = getCacheDir().listFiles();
            if (fs == null) return;
            List<java.io.File> l = new ArrayList<java.io.File>();
            for (java.io.File x : fs) if (x.getName().startsWith("vv_") && x.getName().endsWith(".mp4")) l.add(x);
            if (l.size() <= 12) return;
            java.util.Collections.sort(l, new java.util.Comparator<java.io.File>() {
                @Override public int compare(java.io.File x, java.io.File y) { return Long.compare(x.lastModified(), y.lastModified()); }
            });
            for (int i = 0; i < l.size() - 8; i++) l.get(i).delete();
        } catch (Exception ignore) {}
    }

    protected void vClearCache() {
        try {
            java.io.File[] fs = getCacheDir().listFiles();
            if (fs == null) return;
            for (java.io.File x : fs) if (x.getName().startsWith("vv_")) x.delete();
        } catch (Exception ignore) {}
    }

    // الوسم على أزرار البطاقة: كائن المنشور نفسه (أو رقمه في القائمة الحالية)
    protected JSONObject tagPost(Object t) {
        if (t instanceof JSONObject) return (JSONObject) t;
        if (t instanceof Integer) { int i = (Integer) t; return i >= 0 && i < items.size() ? items.get(i) : null; }
        return null;
    }

    protected void openViewerFromFeed(JSONObject cur) {
        List<JSONObject> l = new ArrayList<JSONObject>();
        int start = 0;
        for (JSONObject p : items) {
            String vu = p.isNull("video_url") ? "" : p.optString("video_url", "");
            if (vu.length() > 4) { if (p == cur) start = l.size(); l.add(p); }
        }
        if (l.isEmpty() || l.get(start) != cur) { l.clear(); l.add(cur); start = 0; }
        openViewer(l, start);
    }

    protected void openViewerFromFeed(int idx) {
        List<JSONObject> l = new ArrayList<JSONObject>();
        int start = 0;
        JSONObject cur = items.get(idx);
        for (JSONObject p : items) {
            String vu = p.isNull("video_url") ? "" : p.optString("video_url", "");
            if (vu.length() > 4) { if (p == cur) start = l.size(); l.add(p); }
        }
        openViewer(l, start);
    }

    protected void openVideosTab() {
        pool.execute(new Runnable() {
            @Override public void run() {
                final List<JSONObject> l = new ArrayList<JSONObject>();
                try {
                    if (!metaLoaded) { /* القوائم تُحمَّل عند أول تحميل للمنشورات */ }
                    JSONArray a = new JSONArray(get("posts?select=id,user_id,author_name,content,created_at,image_url,video_url,video_path,topic_type,topic_name,topic_name_b&video_url=not.is.null&order=created_at.desc&limit=30"));
                    StringBuilder ids = new StringBuilder();
                    for (int i = 0; i < a.length(); i++) {
                        JSONObject p = a.getJSONObject(i);
                        String au = p.optString("user_id", "");
                        if (muteSet.contains(au) || blockSet.contains(au)) continue;
                        if (p.optString("video_url", "").length() < 5) continue;
                        String k = String.valueOf(p.optLong("id"));
                        l.add(p);
                        if (!stats.containsKey(k)) stats.put(k, new int[] { 0, 0, 0, 0 });
                        if (ids.length() > 0) ids.append(",");
                        ids.append(k);
                    }
                    String fids = ids.toString();
                    if (l.isEmpty()) { runOnUiThread(new Runnable() { @Override public void run() { toast(L("لا توجد فيديوهات بعد", "No videos yet")); } }); return; }
                    runOnUiThread(new Runnable() { @Override public void run() { openViewer(l, 0); } });
                    if (fids.length() > 0) {
                        count("post_likes", fids, 0); count("post_comments", fids, 1); count("post_reposts", fids, 2); count("post_views", fids, 3);
                        try {
                            JSONArray x = new JSONArray(get("post_likes?select=post_id&user_id=eq." + uid + "&post_id=in.(" + fids + ")"));
                            for (int q = 0; q < x.length(); q++) liked.add(String.valueOf(x.getJSONObject(q).optLong("post_id")));
                        } catch (Exception ignore) {}
                        try {
                            JSONArray x = new JSONArray(get("post_reposts?select=post_id&user_id=eq." + uid + "&post_id=in.(" + fids + ")"));
                            for (int q = 0; q < x.length(); q++) reposted.add(String.valueOf(x.getJSONObject(q).optLong("post_id")));
                        } catch (Exception ignore) {}
                        try {
                            JSONArray x = new JSONArray(get("post_bookmarks?select=post_id&user_id=eq." + uid + "&post_id=in.(" + fids + ")"));
                            for (int q = 0; q < x.length(); q++) saved.add(String.valueOf(x.getJSONObject(q).optLong("post_id")));
                        } catch (Exception ignore) {}
                        loadSupportStats(fids);
                        try {
                            Set<String> us = new HashSet<String>();
                            for (JSONObject p : l) us.add(p.optString("user_id", ""));
                            StringBuilder u2 = new StringBuilder();
                            for (String u : us) { if (u.length() > 0 && !photos.containsKey(u)) { if (u2.length() > 0) u2.append(","); u2.append(u); } }
                            if (u2.length() > 0) {
                                JSONArray pa = new JSONArray(get("public_profiles?select=user_id,photo_url,username,nickname&user_id=in.(" + u2 + ")"));
                                for (int q = 0; q < pa.length(); q++) {
                                    JSONObject po = pa.getJSONObject(q);
                                    String ph = po.isNull("photo_url") ? "" : po.optString("photo_url", "");
                                    { String un9 = po.isNull("username") ? "" : po.optString("username", ""); if (un9.length() > 0) unames.put(po.optString("user_id"), un9); } { String nk9 = po.isNull("nickname") ? "" : po.optString("nickname", ""); if (nk9.length() > 0) nicks.put(po.optString("user_id"), nk9); }
                    if (isImg(ph)) photos.put(po.optString("user_id"), ph);
                                }
                            }
                        } catch (Exception ignore) {}
                    }
                } catch (Exception e) {}
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (vDlg == null || vPos < 0 || vPos >= vList.size()) return;
                        vBindCounts();
                        JSONObject o = vList.get(vPos);
                        String vun = unames.get(o.optString("user_id", ""));
                        vUser.setText(vun != null && vun.length() > 0 ? "@" + vun : "");
                        String ph = photos.get(o.optString("user_id", ""));
                        if (ph != null) { vAvImg.setVisibility(View.VISIBLE); loadImage(ph, vAvImg); }
                    }
                });
            }
        });
    }

    protected View sideBtn(final int slot, int icon, final Runnable click) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(0, dp(slot == 0 ? 0 : 4), 0, dp(slot == 0 ? 4 : 2));
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER);
        if (slot == 0) { iv.setScaleType(ImageView.ScaleType.FIT_CENTER); loadImage(LB_COIN_URL, iv); }
        c.addView(iv, new LinearLayout.LayoutParams(dp(slot == 0 ? 44 : 40), dp(slot == 0 ? 44 : 40)));
        TextView t = tv(GOLD, 11, true);
        t.setGravity(Gravity.CENTER);
        c.addView(t);
        vIc[slot] = iv;
        vCt[slot] = t;
        c.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { click.run(); }
        });
        return c;
    }

    protected void vBindCounts() {
        if (vDlg == null || vPos < 0 || vPos >= vList.size()) return;
        JSONObject o = vList.get(vPos);
        String k = String.valueOf(o.optLong("id"));
        int[] s = stats.get(k);
        if (s == null) s = new int[] { 0, 0, 0, 0 };
        long[] sp = sup.get(k);
        boolean lk = liked.contains(k), rp = reposted.contains(k), sv = saved.contains(k);
        int d = dp(22);
        vCt[0].setText(sp == null ? "0" : kfmt(sp[0]));
        vIc[1].setImageDrawable(new Ic(2, GOLD, lk, d));
        vCt[1].setText(String.valueOf(s[0]));
        vIc[2].setImageDrawable(new Ic(0, GOLD, false, d));
        vCt[2].setText(String.valueOf(s[1]));
        vIc[3].setImageDrawable(new Ic(1, rp ? 0xFFFFE9A8 : GOLD, false, d));
        vCt[3].setText(String.valueOf(s[2]));
        vIc[4].setImageDrawable(new Ic(4, GOLD, sv, d));
        vCt[4].setText(""); vCt[4].setVisibility(View.GONE);
        vIc[5].setImageDrawable(new Ic(5, GOLD, false, d));
        long[] ev = vEv.get(k);
        vCt[5].setText(ev == null ? "0" : kfmt(ev[0] + ev[1]));
        if (ev == null) vEvLoad(k);
    }

    protected final java.util.HashMap<String, long[]> vEv = new java.util.HashMap<String, long[]>();
    protected final java.util.HashSet<String> vEvBusy = new java.util.HashSet<String>();

    // عدّاد المشاركات والتنزيلات: [0] مشاركات، [1] تنزيلات
    protected void vEvLoad(final String k) {
        if (!vEvBusy.add(k)) return;
        new Thread(new Runnable() { @Override public void run() {
            long sh = 0, dl = 0;
            boolean ok = false;
            try {
                JSONArray a = new JSONArray(get("video_event_totals?select=shares,downloads&post_id=eq." + k));
                if (a.length() > 0) { sh = a.getJSONObject(0).optLong("shares", 0); dl = a.getJSONObject(0).optLong("downloads", 0); }
                ok = true;
            } catch (Throwable ignore) {}
            final long fs = sh, fd = dl; final boolean fok = ok;
            runOnUiThread(new Runnable() { @Override public void run() {
                vEvBusy.remove(k);
                if (!fok) return;
                vEv.put(k, new long[] { fs, fd });
                if (vDlg != null && vPos >= 0 && vPos < vList.size() && String.valueOf(vList.get(vPos).optLong("id")).equals(k)) vCt[5].setText(kfmt(fs + fd));
            } });
        } }).start();
    }

    protected void vEvLog(JSONObject o, final String kind) {
        final String k = String.valueOf(o.optLong("id"));
        long[] ev = vEv.get(k);
        if (ev != null) { if ("share".equals(kind)) ev[0]++; else ev[1]++; }
        if (vDlg != null && vPos >= 0 && vPos < vList.size() && String.valueOf(vList.get(vPos).optLong("id")).equals(k) && ev != null) vCt[5].setText(kfmt(ev[0] + ev[1]));
        new Thread(new Runnable() { @Override public void run() {
            try { rpc("log_video_event", "{\"p_post_id\":" + k + ",\"p_kind\":\"" + kind + "\"}"); } catch (Throwable ignore) {}
        } }).start();
    }

    // ---- تمرير فوري: مشغّل احتياطي جاهز للفيديو التالي ----
    protected View vCover;
    protected void vCoverHide() { try { if (vCover != null) vCover.setVisibility(View.GONE); } catch (Throwable ignore) {} }
    protected void vCoverShow() {
        try { if (vCover != null) vCover.setVisibility(View.VISIBLE); } catch (Throwable ignore) {}
        vH.removeCallbacks(vCoverSafe);
        vH.postDelayed(vCoverSafe, 1500);
    }
    protected final Runnable vCoverSafe = new Runnable() { @Override public void run() { vCoverHide(); } };

    protected VideoView vNewVv() {
        final VideoView v = new VideoView(this);
        v.setOnInfoListener(new android.media.MediaPlayer.OnInfoListener() {
            @Override public boolean onInfo(android.media.MediaPlayer mp, int what, int extra) {
                if (what == android.media.MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START && v == vVv) vCoverHide();
                return false;
            }
        });
        v.setOnPreparedListener(new android.media.MediaPlayer.OnPreparedListener() {
            @Override public void onPrepared(android.media.MediaPlayer mp) {
                v.setTag(mp);
                mp.setLooping(true);
                if (v == vVv) {
                    vMp = mp;
                    mp.setVolume(vMuted ? 0f : 1f, vMuted ? 0f : 1f);
                    if (!vPaused) vVv.start();
                    vH.postDelayed(new Runnable() { @Override public void run() { if (v == vVv) vCoverHide(); } }, 450);
                    vPrefetch();
                    vPreloadStandby();
                } else if (v == vPv) {
                    mp.setVolume(0f, 0f);
                    vPvReady = true;
                    try { v.seekTo(1); } catch (Exception ignore) {}
                } else {
                    mp.setVolume(0f, 0f);
                    vSbReady = true;
                    try { v.seekTo(1); } catch (Exception ignore) {}
                }
            }
        });
        v.setOnErrorListener(new android.media.MediaPlayer.OnErrorListener() {
            @Override public boolean onError(android.media.MediaPlayer mp, int w, int e) {
                if (v == vVv) toast(L("تعذّر تشغيل الفيديو", "Could not play the video"));
                else if (v == vPv) { vPvReady = false; vPvPos = -1; }
                else { vSbReady = false; vSbPos = -1; }
                return true;
            }
        });
        return v;
    }

    protected void vPreloadStandby() {
        if (vidSaveData()) return;
        int t = vPos + 1;
        if (vDlg == null || vSb == null || t >= vList.size() || vSbPos == t) return;
        String u = vList.get(t).isNull("video_url") ? "" : vList.get(t).optString("video_url", "");
        if (u.length() < 5) return;
        java.io.File f = vCacheFile(u);
        vSbPos = t;
        vSbReady = false;
        try { vSb.stopPlayback(); } catch (Exception ignore) {}
        vSb.setTag(null);
        if (f.exists() && f.length() > 0) vSb.setVideoURI(android.net.Uri.fromFile(f));
        else vSb.setVideoURI(android.net.Uri.parse(u));
    }

    protected void vPreloadPrev() {
        if (vidSaveData()) return;
        int t = vPos - 1;
        if (vDlg == null || vPv == null || t < 0 || vPvPos == t) return;
        String u = vList.get(t).isNull("video_url") ? "" : vList.get(t).optString("video_url", "");
        if (u.length() < 5) return;
        java.io.File f = vCacheFile(u);
        if (!(f.exists() && f.length() > 0)) return; // السابق عادةً محفوظ بعد مشاهدته
        vPvPos = t;
        vPvReady = false;
        try { vPv.stopPlayback(); } catch (Exception ignore) {}
        vPv.setTag(null);
        vPv.setVideoURI(android.net.Uri.fromFile(f));
    }

    protected void vSetSmall(VideoView v) {
        v.setLayoutParams(new FrameLayout.LayoutParams(1, 1, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
    }

    protected void vResetView(VideoView v) {
        try { v.stopPlayback(); } catch (Exception ignore) {}
        v.setTag(null);
        vSetSmall(v);
    }

    protected void vHold(VideoView v) {
        try { v.pause(); } catch (Exception ignore) {}
        Object t = v.getTag();
        if (t instanceof android.media.MediaPlayer) { try { ((android.media.MediaPlayer) t).setVolume(0f, 0f); } catch (Exception ignore) {} }
    }

    protected void vShowCurrent() {
        vVv.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        Object t = vVv.getTag();
        vMp = t instanceof android.media.MediaPlayer ? (android.media.MediaPlayer) t : null;
        if (vMp != null) { try { vMp.setVolume(vMuted ? 0f : 1f, vMuted ? 0f : 1f); } catch (Exception ignore) {} }
        try { vVv.seekTo(0); } catch (Exception ignore) {}
        try { vVv.start(); } catch (Exception ignore) {}
    }

    protected void vGo(int n) {
        vRwHide();
        if (vSb != null && vPv != null && n == vPos + 1 && n == vSbPos && vSbReady) {
            int oldPos = vPos;
            boolean oldOk = vMp != null;
            vPos = n;
            vLoadMeta();
            VideoView old = vVv, oldPrev = vPv;
            vVv = vSb;
            vPv = old;
            vSb = oldPrev;
            vPvPos = oldOk ? oldPos : -1;
            vPvReady = oldOk;
            vHold(old);
            vSetSmall(old);
            vResetView(oldPrev);
            vSbPos = -1;
            vSbReady = false;
            vShowCurrent(); vCoverHide();
            vPrefetch();
            vPreloadStandby();
            return;
        }
        if (vSb != null && vPv != null && n == vPos - 1 && n == vPvPos && vPvReady) {
            int oldPos = vPos;
            boolean oldOk = vMp != null;
            vPos = n;
            vLoadMeta();
            VideoView old = vVv, oldNext = vSb;
            vVv = vPv;
            vSb = old;
            vPv = oldNext;
            vSbPos = oldOk ? oldPos : -1;
            vSbReady = oldOk;
            vHold(old);
            vSetSmall(old);
            vResetView(oldNext);
            vPvPos = -1;
            vPvReady = false;
            vShowCurrent(); vCoverHide();
            vPrefetch();
            vPreloadPrev();
            return;
        }
        vPos = n;
        vLoad();
        vPreloadPrev();
    }

    protected void vLoadMeta() {
        if (vPos < 0 || vPos >= vList.size()) return;
        JSONObject o = vList.get(vPos);
        String nm = o.optString("author_name", "");
        String liveNm = nicks.get(o.optString("user_id", ""));
        if (liveNm != null && liveNm.length() > 0) nm = liveNm;
        setNameSeal(vName, nm, o.optString("user_id", ""));
        String vun = unames.get(o.optString("user_id", ""));
        vUser.setText(vun != null && vun.length() > 0 ? "@" + vun : "");
        vAvLetter.setText(nm.length() > 0 ? nm.substring(0, 1).toUpperCase() : "?");
        String ph = photos.get(o.optString("user_id", ""));
        if (ph != null) { vAvImg.setVisibility(View.VISIBLE); loadImage(ph, vAvImg); } else { vAvImg.setTag(null); vAvImg.setVisibility(View.GONE); }
        vCap.setText(o.optString("content", ""));
        vBindCounts();
        vPaused = false;
        vPlay.setText("❚❚");
        vFill.getLayoutParams().width = 0;
        vFill.requestLayout();
        vTime.setText("");
        vH.removeCallbacks(vTick);
        vH.postDelayed(vTick, 400);
        recordView(o, stats.get(String.valueOf(o.optLong("id"))) == null ? new int[] { 0, 0, 0, 0 } : stats.get(String.valueOf(o.optLong("id"))));
    }

    protected void vLoad() {
        if (vPos < 0 || vPos >= vList.size()) return;
        vLoadMeta();
        JSONObject o = vList.get(vPos);
        vMp = null;
        vCoverShow();
        vVv.stopPlayback();
        String vuLoad = o.optString("video_url", "");
        java.io.File vcf = vCacheFile(vuLoad);
        if (vcf.exists() && vcf.length() > 0) { vcf.setLastModified(System.currentTimeMillis()); vVv.setVideoURI(android.net.Uri.fromFile(vcf)); }
        else vVv.setVideoURI(android.net.Uri.parse(vuLoad));
        if (vcf.exists() && vcf.length() > 0) vPrefetch();
        // مراقب: إن لم يبدأ الفيديو خلال 7 ثوانٍ نعيد المحاولة مرة واحدة
        final int wPos = vPos; final String wUrl = vuLoad; final VideoView wV = vVv;
        vH.postDelayed(new Runnable() { @Override public void run() {
            try {
                if (vDlg != null && vVv == wV && vPos == wPos && vMp == null && !vAdOn) {
                    wV.stopPlayback();
                    wV.setVideoURI(android.net.Uri.parse(wUrl));
                }
            } catch (Throwable ignore) {}
        } }, 7000);
    }

    // ---------- صفحة إعلان بين الفيديوهات (هادئة: تمرير لتجاوزها) ----------
    // true = إعلان فيديو بيني بين الفيديوهات (كل 8 فيديوهات)، false = صفحة بانر قابلة للتمرير
    protected static final boolean VIDEO_INTERSTITIAL = false;
    protected int vSinceAd = 0;
    protected boolean vAdOk = false, vAdOn = false;
    protected long vAdAt = 0;
    protected FrameLayout vFl, vAdLayer;
    protected View vBackV;
    // ---------- بطاقة إعلان المكافأة الاختياري داخل عارض الفيديو ----------
    protected View vRwCard;
    protected int vRwSince = 0;
    protected long vRwAt = 0;
    protected boolean vRwBusy = false;
    protected final Runnable vRwShowRun = new Runnable() { @Override public void run() { vRwMaybeShow(); } };

    protected void vRwHide() {
        try { vH.removeCallbacks(vRwShowRun); } catch (Throwable ignore) {}
        try { if (vRwCard != null && vFl != null) vFl.removeView(vRwCard); } catch (Throwable ignore) {}
        vRwCard = null;
    }

    protected void vRwMaybeShow() {
        if (vDlg == null || vFl == null || vRwCard != null || vRwBusy || vAdOn || !vAdOk || uid == null) return;
        if (!USE_UNITY || !UNITY_REWARD_ON) return;
        if (vRwSince < 4) return;
        long now = System.currentTimeMillis();
        if (now - vRwAt < 4 * 60 * 1000L) return;
        if (AD_COOLDOWN_MS - (now - adLastShown) > 0) return;
        vRwAt = now;
        vRwSince = 0;
        // نسأل الخادم عن حدّ الساعة واليوم؛ لا نعرض البطاقة إن امتلأ أحدهما
        pool.execute(new Runnable() { @Override public void run() {
            final JSONObject pr = adGetProgress();
            boolean ok = true;
            if (pr != null && pr.has("hour_limit")) {
                int hl = pr.optInt("hour_limit", 0), hc = pr.optInt("hour_count", 0);
                int dl = pr.optInt("day_limit", 0), dc = pr.optInt("day_count", 0);
                if ((hl > 0 && hc >= hl) || (dl > 0 && dc >= dl)) ok = false;
            }
            if (!ok) return;
            runOnUiThread(new Runnable() { @Override public void run() { vRwBuild(); } });
        } });
    }

    protected void vRwBuild() {
        if (vDlg == null || vFl == null || vRwCard != null || vRwBusy || vAdOn) return;
        final int GOLD_C = 0xFFF5C35A;
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF50A1033);
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), GOLD_C);
        card.setBackground(bg);
        card.setPadding(dp(12), dp(10), dp(8), dp(10));
        View ic = new View(this) {
            @Override protected void onDraw(Canvas c) {
                Paint pt = new Paint(Paint.ANTI_ALIAS_FLAG);
                pt.setColor(0xFF0A1033);
                float w = getWidth(), h = getHeight();
                Path pa = new Path();
                pa.moveTo(w * 0.38f, h * 0.28f);
                pa.lineTo(w * 0.74f, h * 0.5f);
                pa.lineTo(w * 0.38f, h * 0.72f);
                pa.close();
                c.drawPath(pa, pt);
            }
        };
        GradientDrawable ig = new GradientDrawable();
        ig.setShape(GradientDrawable.OVAL);
        ig.setColor(GOLD_C);
        ic.setBackground(ig);
        card.addView(ic, new LinearLayout.LayoutParams(dp(40), dp(40)));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView t1 = txt(T("شاهد إعلانًا قصيرًا"), Color.WHITE, 14, true);
        TextView t2 = txt(T("لتقترب من كورة جديدة"), GOLD_C, 12, false);
        col.addView(t1);
        col.addView(t2);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.setMargins(dp(10), 0, dp(8), 0);
        card.addView(col, clp);
        TextView tag = txt(T("اختياري"), 0xFF0A1033, 10, true);
        GradientDrawable tg = new GradientDrawable();
        tg.setColor(GOLD_C);
        tg.setCornerRadius(dp(10));
        tag.setBackground(tg);
        tag.setPadding(dp(8), dp(2), dp(8), dp(2));
        card.addView(tag, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView x = txt("\u00D7", Color.WHITE, 20, true);
        x.setGravity(Gravity.CENTER);
        x.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { vRwHide(); } });
        card.addView(x, new LinearLayout.LayoutParams(dp(34), dp(34)));
        card.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { vRewardTap(); } });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        lp.setMargins(dp(70), 0, dp(14), dp(205));
        card.setAlpha(0f);
        vFl.addView(card, lp);
        card.animate().alpha(1f).setDuration(250).start();
        vRwCard = card;
    }

    protected void vRewardTap() {
        if (adBusy || vRwBusy || uid == null) return;
        long wait = AD_COOLDOWN_MS - (System.currentTimeMillis() - adLastShown);
        if (wait > 0) {
            long sec = (wait + 999) / 1000;
            toast(L("انتظر " + sec + T(" ثانية قبل الإعلان التالي."), "Wait " + sec + "s before the next ad."));
            return;
        }
        vRwHide();
        vRwBusy = true;
        adBusy = true;
        adLastShown = System.currentTimeMillis();
        adStatus = null;
        adWatchBtn = null;
        try { if (vVv != null) vVv.pause(); } catch (Exception ignore) {}
        adInitSdk(new Runnable() { @Override public void run() { adLoadAndShow(); } });
    }

    @Override protected void adEnd() {
        super.adEnd();
        if (vRwBusy) {
            vRwBusy = false;
            try { if (vDlg != null && vVv != null && !vPaused && !vAdOn) vVv.start(); } catch (Exception ignore) {}
        }
    }

    protected void vSwipeNext() {
        vRwHide();
        vRwSince++;
        vSwipeNext0();
        vH.postDelayed(vRwShowRun, 900);
    }
    protected void vSwipeNext0() {
        vSinceAd++;
        if (VIDEO_INTERSTITIAL && vAdOk && !vAdOn && vSinceAd >= 8 && System.currentTimeMillis() - vAdAt > 90000L) {
            // إعلان فيديو (بيني) بين الفيديوهات ثم ننتقل للتالي
            final int target = vPos + 1;
            vAdOn = true; vSinceAd = 0; vAdAt = System.currentTimeMillis();
            try { if (vVv != null) vVv.pause(); } catch (Exception ignore) {}
            adInterstitialThen(new Runnable() { @Override public void run() { vAdOn = false; if (vDlg != null) vGo(target); } });
        }
        else if (!VIDEO_INTERSTITIAL && vAdOk && !vAdOn && vSinceAd >= 6 && System.currentTimeMillis() - vAdAt > 90000L && vFl != null && !(USE_UNITY && UNITY_NATIVE_ON && lpNativeFails >= 3)) { vShowAdPage(vPos + 1); }
        else vGo(vPos + 1);
    }
    // إيقاف أي إعلان داخل الصفحة (الصوت والفيديو) قبل إزالتها
    protected void vKillAds(View v) {
        if (v == null) return;
        try {
            if (v.getClass().getSimpleName().contains("BannerAdView")) {
                try { v.getClass().getMethod("destroy").invoke(v); } catch (Throwable ignore) {}
                try { lpBanners.remove(v); } catch (Throwable ignore) {}
            }
        } catch (Throwable ignore) {}
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = g.getChildCount() - 1; i >= 0; i--) vKillAds(g.getChildAt(i));
        }
    }

    protected void vAdClose(boolean toNext, int target) {
        if (!vAdOn) return;
        vAdOn = false;
        try { vKillAds(vAdLayer); } catch (Throwable ignore) {}
        try { if (vAdLayer != null && vFl != null) vFl.removeView(vAdLayer); } catch (Exception ignore) {}
        vAdLayer = null;
        if (toNext) vGo(target);
        else { try { if (vVv != null) vVv.start(); } catch (Exception ignore) {} }
    }
    protected void vShowAdPage(final int target) {
        try {
            vAdOn = true; vSinceAd = 0; vAdAt = System.currentTimeMillis();
            try { if (vVv != null) vVv.pause(); } catch (Exception ignore) {}
            final FrameLayout lay = new FrameLayout(this);
            lay.setBackgroundColor(0xFF05081F);
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER);
            TextView adLab = txt(L("إعلان", "Ad"), MUTED, 13, true);
            adLab.setGravity(Gravity.CENTER);
            col.addView(adLab, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            final boolean nat = USE_UNITY && UNITY_NATIVE_ON;
            final View av;
            if (nat) {
                av = lpNativeCard(new Runnable() { @Override public void run() {
                    try { if (vAdOn && vAdLayer == lay) vAdClose(true, target); } catch (Exception ignore) {}
                } }, 9000);
                col.addView(av, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            } else {
                av = adBannerView();
                col.addView(av, adBannerLp(av));
            }
            TextView hint = txt(L("اسحب للأعلى للمتابعة", "Swipe up to continue"), GOLD, 14, true);
            hint.setGravity(Gravity.CENTER);
            col.addView(hint, lpm(0, 40, 0, 0));
            TextView sub = txt(L("اشترك لإزالة الإعلانات", "Subscribe to remove ads"), MUTED, 12, false);
            sub.setGravity(Gravity.CENTER);
            col.addView(sub, lpm(0, 8, 0, 0));
            lay.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
            final float[] ay = new float[1];
            lay.setOnTouchListener(new View.OnTouchListener() {
                @Override public boolean onTouch(View v, android.view.MotionEvent e) {
                    if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) { ay[0] = e.getY(); return true; }
                    if (e.getAction() == android.view.MotionEvent.ACTION_UP) {
                        float dy = e.getY() - ay[0];
                        if (dy < -dp(45)) vAdClose(true, target);
                        else if (dy > dp(45)) vAdClose(false, target);
                    }
                    return true;
                }
            });
            vAdLayer = lay;
            vFl.addView(lay, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            if (vBackV != null) vBackV.bringToFront();
            // إن لم يُحمَّل إعلان خلال 3 ثوانٍ نتجاوز الصفحة تلقائيًا
            vH.postDelayed(new Runnable() { @Override public void run() {
                try {
                    if (nat && vAdOn && vAdLayer == lay && av.getVisibility() != View.VISIBLE) vAdClose(true, target);
                    if (!nat && vAdOn && vAdLayer == lay && av instanceof ViewGroup && ((ViewGroup) av).getChildCount() == 0) vAdClose(true, target);
                } catch (Exception ignore) {}
            } }, nat ? 11000 : 3000);
        } catch (Throwable t) {
            vAdOn = false;
            vGo(target);
        }
    }

    protected void openViewer(List<JSONObject> list, int start) {
        vList = list;
        vPos = start;
        vMuted = vidPref("muted");
        final Dialog d = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        vDlg = d;
        vAdOn = false; vSinceAd = 0; vAdOk = false; vAdLayer = null; vRwSince = 0; vRwCard = null; vRwBusy = false;
        if (uid != null) fetchTier(new TierCb() { @Override public void on(int tier) { vAdOk = tier < 1; } });
        FrameLayout fl = new FrameLayout(this);
        vFl = fl;
        fl.setBackgroundColor(Color.BLACK);
        fl.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        vPv = vNewVv();
        vPvPos = -1;
        vPvReady = false;
        fl.addView(vPv, new FrameLayout.LayoutParams(1, 1, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        vSb = vNewVv();
        vSbPos = -1;
        vSbReady = false;
        fl.addView(vSb, new FrameLayout.LayoutParams(1, 1, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
        vVv = vNewVv();
        fl.addView(vVv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        vCover = new View(this);
        vCover.setBackgroundColor(Color.BLACK);
        fl.addView(vCover, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // طبقة اللمس: نقرة = إيقاف/تشغيل، سحب = الفيديو التالي/السابق
        View touch = new View(this);
        final float[] y0 = new float[1];
        touch.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, android.view.MotionEvent e) {
                if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) { y0[0] = e.getY(); return true; }
                if (e.getAction() == android.view.MotionEvent.ACTION_UP) {
                    float dy = e.getY() - y0[0];
                    if (dy < -dp(45) && vPos < vList.size() - 1) { vSwipeNext(); }
                    else if (dy > dp(45) && vPos > 0) { vGo(vPos - 1); }
                    else if (Math.abs(dy) < dp(12)) {
                        long nowT = System.currentTimeMillis();
                        if (nowT - vLastTap < 320) { vLastTap = 0; vH.removeCallbacks(vTapPause); vDoubleLike(); }
                        else { vLastTap = nowT; vH.postDelayed(vTapPause, 320); }
                    }
                    return true;
                }
                return true;
            }
        });
        fl.addView(touch, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        vBurst = new ImageView(this);
        vBurst.setScaleType(ImageView.ScaleType.CENTER);
        vBurst.setImageDrawable(new Ic(2, GOLD, true, dp(90)));
        vBurst.setVisibility(View.GONE);
        fl.addView(vBurst, new FrameLayout.LayoutParams(dp(120), dp(120), Gravity.CENTER));

        // الأعلى: رجوع + قائمة
        TextView back = backBtn(new Runnable() { @Override public void run() { d.dismiss(); } });
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(dp(40), dp(40), Gravity.TOP | Gravity.LEFT);
        bl.setMargins(dp(14), statusH() + dp(8), 0, 0);
        fl.addView(back, bl);
        vBackV = back;
        TextView more = tv(Color.WHITE, 22, true);
        more.setText("⋮");
        more.setGravity(Gravity.CENTER);
        more.setBackground(oval(0xCC2A2A2A, 0x00000000));
        more.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (vPos < vList.size()) showMenu(vList.get(vPos)); }
        });
        FrameLayout.LayoutParams ml = new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.TOP | Gravity.RIGHT);
        ml.setMargins(0, statusH() + dp(8), dp(14), 0);
        fl.addView(more, ml);

        // الجنب: الدعم، هدف، تعليق، تمريرة، حفظ، مشاركة
        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setGravity(Gravity.CENTER_HORIZONTAL);
        side.addView(sideBtn(0, 11, new Runnable() { public void run() {
            JSONObject o = vList.get(vPos); String pk = String.valueOf(o.optLong("id")); String ow = o.optString("user_id", "");
            if (ow.equals(uid)) { long[] sp = sup.get(pk); if (sp != null && sp[1] > 0) openSupporters(pk, ow); else toast("لا يوجد دعم بعد"); }
            else openSupportSheet(pk, ow);
        } }));
        final LinearLayout rail = new LinearLayout(this);
        rail.setOrientation(LinearLayout.VERTICAL);
        rail.setGravity(Gravity.CENTER_HORIZONTAL);
        rail.setPadding(0, dp(6), 0, dp(6));
        rail.setBackground(rbg(0x960A1033, 0x5AF5C35A, 28));
        side.addView(rail, lpm(0, 8, 0, 0));
        rail.addView(sideBtn(1, 2, new Runnable() { public void run() { toggleLike(vList.get(vPos)); } }));
        rail.addView(sideBtn(2, 0, new Runnable() { public void run() { openComments(vList.get(vPos)); } }));
        rail.addView(sideBtn(3, 1, new Runnable() { public void run() { toggleRepost(vList.get(vPos)); } }));
        rail.addView(sideBtn(4, 4, new Runnable() { public void run() { toggleSave(vList.get(vPos)); } }));
        rail.addView(sideBtn(5, 5, new Runnable() { public void run() { videoShareSheet(vList.get(vPos)); } }));
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(dp(52), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.LEFT | Gravity.BOTTOM);
        sl.setMargins(dp(8), 0, 0, navH() + dp(60));
        fl.addView(side, sl);

        // الأسفل: الناشر والوصف
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout who = new LinearLayout(this);
        who.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout av = new FrameLayout(this);
        vAvLetter = tv(NAVY, 16, true);
        vAvLetter.setGravity(Gravity.CENTER);
        vAvLetter.setBackground(oval(GOLD, 0xFFFFE7AD));
        av.addView(vAvLetter, new FrameLayout.LayoutParams(dp(44), dp(44)));
        vAvImg = new ImageView(this);
        vAvImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        vAvImg.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setOval(0, 0, v.getWidth(), v.getHeight()); }
        });
        vAvImg.setClipToOutline(true);
        av.addView(vAvImg, new FrameLayout.LayoutParams(dp(44), dp(44)));
        who.addView(av, new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout nmCol = new LinearLayout(this);
        nmCol.setOrientation(LinearLayout.VERTICAL);
        nmCol.setPaddingRelative(dp(10), 0, 0, 0);
        vName = tv(Color.WHITE, 16, true);
        nmCol.addView(vName);
        vUser = tv(0xFFB9C2F0, 12, false);
        vUser.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        vUser.setGravity(Gravity.START);
        nmCol.addView(vUser);
        who.addView(nmCol);
        info.addView(who);
        vCap = rawText(tv(0xFFE6E9FF, 14, false));
        vCap.setMaxLines(3);
        vCap.setPadding(0, dp(8), 0, 0);
        info.addView(vCap);
        FrameLayout.LayoutParams il = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        il.setMargins(dp(80), 0, dp(14), navH() + dp(54));
        fl.addView(info, il);

        // شريط التحكم
        LinearLayout ctl = new LinearLayout(this);
        ctl.setGravity(Gravity.CENTER_VERTICAL);
        ctl.setPadding(dp(14), 0, dp(14), 0);
        vPlay = tv(NAVY, 14, true);
        vPlay.setText("❚❚");
        vPlay.setGravity(Gravity.CENTER);
        GradientDrawable pg = new GradientDrawable();
        pg.setColor(0xFFF5A623); pg.setCornerRadius(dp(6));
        vPlay.setBackground(pg);
        vPlay.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { vTogglePause(); } });
        ctl.addView(vPlay, new LinearLayout.LayoutParams(dp(34), dp(34)));
        vMute = tv(Color.WHITE, 20, false);
        vMuteIcon(vMuted);
        vMute.setGravity(Gravity.CENTER);
        vMute.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                vMuted = !vMuted;
                vMuteIcon(vMuted);
                if (vMp != null) { try { vMp.setVolume(vMuted ? 0f : 1f, vMuted ? 0f : 1f); } catch (Exception ignore) {} }
            }
        });
        ctl.addView(vMute, new LinearLayout.LayoutParams(dp(44), dp(34)));
        vTrack = new FrameLayout(this);
        vTrack.setBackgroundColor(0x55FFFFFF);
        vFill = new View(this);
        vFill.setBackgroundColor(0xFFF5A623);
        vTrack.addView(vFill, new FrameLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams trl = new LinearLayout.LayoutParams(0, dp(3), 1f);
        trl.setMargins(dp(8), 0, dp(8), 0);
        ctl.addView(vTrack, trl);
        vTime = tv(Color.WHITE, 12, false);
        ctl.addView(vTime);
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44), Gravity.BOTTOM);
        cl.setMargins(0, 0, 0, navH());
        fl.addView(ctl, cl);
        vTrack.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or2, int ob) { vTrackW = r - l; }
        });

        vTick = new Runnable() {
            @Override public void run() {
                try {
                    int dur = vVv.getDuration(), pos = vVv.getCurrentPosition();
                    if (dur > 0 && vTrackW > 0) {
                        vFill.getLayoutParams().width = (int) ((long) vTrackW * pos / dur);
                        vFill.requestLayout();
                        int rem = (dur - pos) / 1000;
                        vTime.setText("-" + (rem / 60) + ":" + (rem % 60 < 10 ? "0" : "") + (rem % 60));
                    }
                } catch (Exception ignore) {}
                try { vPreloadStandby(); vPreloadPrev(); } catch (Exception ignore) {}
                if (vDlg != null && vDlg.isShowing()) vH.postDelayed(this, 400);
            }
        };
        vRefresh = new Runnable() { @Override public void run() { vBindCounts(); } };
        d.setContentView(fl);
        d.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface di) {
                vRwHide();
                try { vKillAds(vAdLayer); } catch (Throwable ignore) {}
                try { vVv.stopPlayback(); } catch (Exception ignore) {}
                try { if (vSb != null) vSb.stopPlayback(); } catch (Exception ignore) {}
                try { if (vPv != null) vPv.stopPlayback(); } catch (Exception ignore) {}
                vPvPos = -1;
                vPvReady = false;
                vSbPos = -1;
                vSbReady = false;
                vH.removeCallbacks(vTick);
                vGen++;
                vPf.execute(new Runnable() { @Override public void run() { vClearCache(); } });
                vRefresh = null;
                vDlg = null;
                refreshUi();
            }
        });
        d.show();
        vLoad();
    }

    protected long vLastTap = 0;
    protected ImageView vBurst;
    protected final Runnable vTapPause = new Runnable() { @Override public void run() { vTogglePause(); } };

    // نقر مزدوج على الفيديو = إعجاب (لا يلغي الإعجاب الموجود)
    protected void vDoubleLike() {
        if (vPos < 0 || vPos >= vList.size()) return;
        JSONObject o = vList.get(vPos);
        if (!liked.contains(String.valueOf(o.optLong("id")))) toggleLike(o);
        if (vBurst == null) return;
        vBurst.animate().cancel();
        vBurst.setVisibility(View.VISIBLE);
        vBurst.setAlpha(1f);
        vBurst.setScaleX(0.4f);
        vBurst.setScaleY(0.4f);
        vBurst.animate().scaleX(1.2f).scaleY(1.2f).setDuration(260).withEndAction(new Runnable() {
            @Override public void run() {
                vBurst.animate().alpha(0f).setDuration(320).withEndAction(new Runnable() {
                    @Override public void run() { vBurst.setVisibility(View.GONE); }
                }).start();
            }
        }).start();
    }

    protected void vTogglePause() {
        vPaused = !vPaused;
        try { if (vPaused) vVv.pause(); else vVv.start(); } catch (Exception ignore) {}
        vPlay.setText(vPaused ? "▶" : "❚❚");
    }

    // ---------------- الانتقال إلى صفحات الويب ----------------
    // لم يعد هناك ويب: أي إجراء غير مُحوَّل يُظهر رسالة بدل إغلاق الشاشة
    protected void goWeb(String action) {
        toast(L("هذه الميزة غير متاحة بعد", "This feature is not available yet"));
    }

    // ---------------- بطاقة المنشور ----------------
    // ===== صورة مصغّرة من أول إطار في الفيديو (بدل المربع الداكن) =====
    protected static final int VT_KEY = 0x7f0a0000 + 41;
    protected final LruCache<String, Bitmap> vtCache = new LruCache<String, Bitmap>(30);
    protected final ExecutorService vtPool = new java.util.concurrent.ThreadPoolExecutor(2, 2, 0L, java.util.concurrent.TimeUnit.MILLISECONDS, new java.util.concurrent.LinkedBlockingQueue<Runnable>(), new java.util.concurrent.ThreadPoolExecutor.DiscardOldestPolicy());

    // خلفية بصورة مقصوصة من المنتصف بزوايا مدوّرة + شارة المدة
    protected class VThumbDrawable extends Drawable {
        final Bitmap bm; final float rad; final String dur;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), tp = new Paint(Paint.ANTI_ALIAS_FLAG), bp = new Paint(Paint.ANTI_ALIAS_FLAG);
        VThumbDrawable(Bitmap bm, float rad, String dur) { this.bm = bm; this.rad = rad; this.dur = dur; }
        @Override public void setAlpha(int a) {}
        @Override public void setColorFilter(ColorFilter f) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        @Override public void draw(Canvas c) {
            android.graphics.Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0) return;
            RectF r = new RectF(b);
            if (bm != null) {
                android.graphics.BitmapShader sh = new android.graphics.BitmapShader(bm, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP);
                float sc = Math.max(b.width() / (float) bm.getWidth(), b.height() / (float) bm.getHeight());
                android.graphics.Matrix m = new android.graphics.Matrix();
                m.setScale(sc, sc);
                m.postTranslate(b.left + (b.width() - bm.getWidth() * sc) / 2f, b.top + (b.height() - bm.getHeight() * sc) / 2f);
                sh.setLocalMatrix(m);
                p.setShader(sh);
                c.drawRoundRect(r, rad, rad, p);
                p.setShader(null);
                p.setColor(0x33000000);
                c.drawRoundRect(r, rad, rad, p);
            } else {
                p.setShader(new android.graphics.LinearGradient(b.left, b.top, b.right, b.bottom, 0xFF1B2A86, 0xFF0A1033, android.graphics.Shader.TileMode.CLAMP));
                c.drawRoundRect(r, rad, rad, p);
                p.setShader(null);
            }
            // زر التشغيل في المنتصف: دائرة داكنة بحدّ ذهبي ومثلث ذهبي
            float cx = b.exactCenterX(), cy = b.exactCenterY(), pr0 = dp(32);
            p.setStyle(Paint.Style.FILL); p.setColor(0x73000000); c.drawCircle(cx, cy, pr0, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2)); p.setColor(0xFFF5C35A); c.drawCircle(cx, cy, pr0, p);
            Path tri = new Path(); float u = dp(32) / 12f;
            tri.moveTo(cx - 3.5f * u, cy - 6f * u); tri.lineTo(cx + 6.5f * u, cy); tri.lineTo(cx - 3.5f * u, cy + 6f * u); tri.close();
            p.setStyle(Paint.Style.FILL); p.setColor(0xFFF5C35A); c.drawPath(tri, p);
            if (dur != null && dur.length() > 0) {
                tp.setColor(Color.WHITE); tp.setTextSize(dp(12)); tp.setTypeface(Typeface.DEFAULT_BOLD);
                float tw = tp.measureText(dur);
                float pad = dp(7), hh = dp(20);
                RectF pr = new RectF(b.left + dp(10), b.bottom - dp(10) - hh, b.left + dp(10) + tw + pad * 2, b.bottom - dp(10));
                bp.setColor(0x99000000);
                c.drawRoundRect(pr, dp(8), dp(8), bp);
                c.drawText(dur, pr.left + pad, pr.bottom - dp(6), tp);
            }
        }
    }

    protected void vtApply(final TextView tvw, final String url) {
        tvw.setTag(VT_KEY, url);
        tvw.setBackground(new VThumbDrawable(null, dp(14), ""));
        Bitmap hit = vtCache.get(url);
        if (hit != null) { tvw.setBackground(new VThumbDrawable(hit, dp(14), getSharedPreferences("zn_vt", MODE_PRIVATE).getString(Integer.toHexString(url.hashCode()), ""))); return; }
        vtPool.execute(new Runnable() { @Override public void run() {
            Bitmap bm = null; String dur = "";
            try {
                final String hk = Integer.toHexString(url.hashCode());
                java.io.File f = new java.io.File(getCacheDir(), "vt_" + hk + ".jpg");
                dur = getSharedPreferences("zn_vt", MODE_PRIVATE).getString(hk, "");
                if (f.exists() && f.length() > 0) bm = BitmapFactory.decodeFile(f.getAbsolutePath());
                if (bm == null) {
                    android.media.MediaMetadataRetriever mr = new android.media.MediaMetadataRetriever();
                    try {
                        java.io.File vcf = vCacheFile(url);
                        if (vcf.exists() && vcf.length() > 0) mr.setDataSource(vcf.getAbsolutePath());
                        else mr.setDataSource(url, new HashMap<String, String>());
                        Bitmap fr = mr.getFrameAtTime(500000L, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                        if (fr == null) fr = mr.getFrameAtTime();
                        try {
                            long ms = Long.parseLong(mr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION));
                            long sec = Math.max(1, Math.round(ms / 1000.0));
                            dur = (sec / 60) + ":" + (sec % 60 < 10 ? "0" : "") + (sec % 60);
                        } catch (Exception ignoreD) {}
                        if (fr != null) {
                            int w = fr.getWidth(), hgt = fr.getHeight();
                            if (w > 640) { hgt = Math.max(1, hgt * 640 / w); w = 640; fr = Bitmap.createScaledBitmap(fr, w, hgt, true); }
                            bm = fr;
                            java.io.FileOutputStream fo = new java.io.FileOutputStream(f);
                            bm.compress(Bitmap.CompressFormat.JPEG, 80, fo);
                            fo.close();
                            getSharedPreferences("zn_vt", MODE_PRIVATE).edit().putString(hk, dur).apply();
                        }
                    } finally { try { mr.release(); } catch (Exception ignoreR) {} }
                }
            } catch (Throwable ignore) {}
            if (bm == null) return;
            final Bitmap fb2 = bm; final String fd = dur;
            vtCache.put(url, fb2);
            runOnUiThread(new Runnable() { @Override public void run() {
                if (url.equals(tvw.getTag(VT_KEY))) tvw.setBackground(new VThumbDrawable(fb2, dp(14), fd));
            } });
        } });
    }

    // زر تشغيل خطي: دائرة داكنة شفافة بحدّ ذهبي ومثلث ذهبي (يُستعمل مكان مربع الفيديو الأسود)
    protected android.graphics.drawable.Drawable videoPlayIc(final int px) {
        return new android.graphics.drawable.Drawable() {
            final android.graphics.Paint pt = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override public int getIntrinsicWidth() { return px; }
            @Override public int getIntrinsicHeight() { return px; }
            @Override public void setAlpha(int a) {}
            @Override public void setColorFilter(android.graphics.ColorFilter f) {}
            @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
            @Override public void draw(android.graphics.Canvas c) {
                float cx = getBounds().exactCenterX(), cy = getBounds().exactCenterY(), r = px / 2f - 2f;
                pt.setStyle(android.graphics.Paint.Style.FILL); pt.setColor(0x73000000); c.drawCircle(cx, cy, r, pt);
                pt.setStyle(android.graphics.Paint.Style.STROKE); pt.setStrokeWidth(Math.max(2f, px / 32f)); pt.setColor(0xFFF5C35A); c.drawCircle(cx, cy, r, pt);
                android.graphics.Path q = new android.graphics.Path();
                float u = px / 24f;
                q.moveTo(cx - 3.5f * u, cy - 6f * u); q.lineTo(cx + 6.5f * u, cy); q.lineTo(cx - 3.5f * u, cy + 6f * u); q.close();
                pt.setStyle(android.graphics.Paint.Style.FILL); pt.setColor(0xFFF5C35A); c.drawPath(q, pt);
            }
        };
    }

    protected View makeRow() {
        Wrap w = new Wrap(this);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(4));
        row.setBackground(flatBg(true));
        final Holder h = w.h;
        row.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                JSONObject p0 = tagPost(h.cm.getTag());
                if (p0 != null) openComments(p0);
            }
        });

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout avBox = new FrameLayout(this);
        h.avatar = tv(NAVY, 18, true);
        h.avatar.setGravity(Gravity.CENTER);
        h.avatar.setBackground(oval(GOLD, 0));
        avBox.addView(h.avatar, new FrameLayout.LayoutParams(dp(44), dp(44)));
        h.avImg = new ImageView(this);
        h.avImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        h.avImg.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setOval(0, 0, v.getWidth(), v.getHeight()); }
        });
        h.avImg.setClipToOutline(true);
        avBox.addView(h.avImg, new FrameLayout.LayoutParams(dp(44), dp(44)));
        head.addView(avBox, new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        names.setPadding(dp(10), 0, dp(10), 0);
        h.name = tv(Color.WHITE, 16, true);
        h.time = tv(MUTED, 12, false);
        h.name.setGravity(Gravity.START);
        h.name.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        h.time.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        names.addView(h.name, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout trow = new LinearLayout(this);
        trow.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        trow.addView(h.time);
        h.boostPill = tv(GOLD, 10, true);
        h.boostPill.setPadding(dp(7), dp(1), dp(7), dp(1));
        h.boostPill.setBackground(bxBg(0x26F5C35A, 0x66F5C35A, 8));
        h.boostPill.setVisibility(View.GONE);
        LinearLayout.LayoutParams bpl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bpl.setMarginEnd(dp(4));
        h.boostPill.setGravity(Gravity.CENTER);
        names.addView(trow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        head.addView(names);
        head.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        h.supBtn = tv(NAVY, 13, true);
        h.supBtn.setText(L("ادعم", "Support"));
        h.supBtn.setGravity(Gravity.CENTER);
        GradientDrawable sbBg = new GradientDrawable();
        sbBg.setColor(GOLD);
        sbBg.setCornerRadius(dp(18));
        h.supBtn.setBackground(sbBg);
        h.supBtn.setPadding(dp(14), dp(6), dp(14), dp(6));
        h.supBtn.setVisibility(View.GONE);
        LinearLayout.LayoutParams sblp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sblp.setMarginEnd(dp(2));
        bpl.setMarginEnd(dp(6));
        head.addView(h.boostPill, bpl);
        head.addView(h.supBtn, sblp);
        h.more = tv(MUTED, 22, true);
        h.more.setText("⋮");
        h.more.setPadding(dp(12), dp(8), dp(6), dp(8));
        h.more.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Object t = v.getTag();
                JSONObject pp = tagPost(t); if (pp != null) showMenu(pp);
            }
        });
        head.addView(h.more);
        row.addView(head);

        h.body = rawText(tv(0xFFE6E9FF, 15, false));
        h.body.setPadding(0, dp(10), 0, dp(6));
        row.addView(h.body);

        h.img = new ImageView(this);
        h.img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        h.img.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(14)); }
        });
        h.img.setClipToOutline(true);
        h.img.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Object t = v.getTag(R_TAG);
                JSONObject pp = tagPost(t); if (pp != null) showImage(pp.optString("image_url", ""));
            }
        });
        row.addView(h.img, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220)));

        h.video = tv(Color.WHITE, 34, false);
        h.video.setText("");
        h.video.setGravity(Gravity.CENTER);
        h.video.setBackground(new VThumbDrawable(null, dp(14), ""));
        h.video.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Object t = v.getTag();
                JSONObject pp = tagPost(t); if (pp != null) openViewerFromFeed(pp);
            }
        });
        row.addView(h.video, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220)));

        h.rope = new LinearLayout(this);
        h.rope.setOrientation(LinearLayout.VERTICAL);
        h.rope.setPadding(0, dp(8), 0, 0);
        row.addView(h.rope);
        h.pred = new LinearLayout(this);
        h.pred.setOrientation(LinearLayout.VERTICAL);
        h.pred.setPadding(0, dp(8), 0, 0);
        row.addView(h.pred);

        LinearLayout acts = new LinearLayout(this);
        acts.setOrientation(LinearLayout.HORIZONTAL);
        acts.setPadding(0, dp(6), 0, 0);
        h.heart = tv(MUTED, 15, false);
        h.cm = tv(MUTED, 15, false);
        h.rp = tv(MUTED, 15, false);
        h.vw = tv(MUTED, 15, false);
        h.sv = tv(MUTED, 15, false);
        h.sh = tv(MUTED, 15, false);
        TextView[] all = new TextView[] { h.cm, h.rp, h.heart, h.vw, h.sv, h.sh };
        for (int q = 0; q < all.length; q++) {
            all[q].setPaddingRelative(q < 4 ? dp(14) : dp(2), dp(10), dp(2), dp(10));
            all[q].setGravity(Gravity.CENTER);
            acts.addView(all[q], new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, q >= 4 ? 0.7f : 1f));
        }
        h.rp.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Object t = v.getTag();
                JSONObject pp = tagPost(t); if (pp != null) toggleRepost(pp);
            }
        });
        h.sv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Object t = v.getTag();
                JSONObject pp = tagPost(t); if (pp != null) toggleSave(pp);
            }
        });
        h.sh.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Object t = v.getTag();
                JSONObject pp = tagPost(t); if (pp != null) shareLink(pp);
            }
        });
        h.heart.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Object t = v.getTag();
                JSONObject pp = tagPost(t); if (pp != null) toggleLike(pp);
            }
        });
        h.cm.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Object t = v.getTag();
                JSONObject pp = tagPost(t); if (pp != null) openComments(pp);
            }
        });
        h.supbar = new LinearLayout(this);
        h.supbar.setGravity(Gravity.CENTER_VERTICAL);
        h.supbar.setPadding(dp(2), dp(4), dp(2), dp(2));
        h.supbar.setVisibility(View.GONE);
        row.addView(h.supbar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(acts);
        h.boostBox = new LinearLayout(this);
        h.boostBox.setOrientation(LinearLayout.VERTICAL);
        h.boostBox.setPadding(dp(12), dp(10), dp(12), dp(10));
        h.boostBox.setBackground(bxBg(0x12F5C35A, 0x40F5C35A, 12));
        h.boostBox.setVisibility(View.GONE);
        LinearLayout.LayoutParams bbl = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
        bbl.topMargin = dp(8);
        row.addView(h.boostBox, bbl);

        w.addView(row, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return w;
    }

    protected static final int R_TAG = 0x7f0a0000 + 7; // مفتاح وسم ثانٍ للصورة

    // ---------------- القوائم والتفاعل ----------------
    protected void showMenu(final int idxIn) { showMenu(items.get(idxIn)); }

    protected void showMenu(final JSONObject o) {
        final int idx = items.indexOf(o);
        final String author = o.optString("user_id", "");
        final boolean mine = uid != null && uid.equals(author);
        final String tag = o.optString("author_name", "هذا المستخدم");
        final String pid = String.valueOf(o.optLong("id"));
        final List<String> labels = new ArrayList<String>();
        final List<Integer> icons = new ArrayList<Integer>();
        final List<Boolean> danger = new ArrayList<Boolean>();
        final List<Runnable> acts = new ArrayList<Runnable>();
        final boolean sv = saved.contains(pid);
        if (mine) {
            if (idx >= 0) { labels.add(L("تعديل النص", "Edit text")); icons.add(14); danger.add(false); acts.add(new Runnable() { public void run() { editPost(idx); } }); }
            if (o.has("pinned_at")) {
                final boolean pnd = !o.isNull("pinned_at");
                labels.add(pnd ? L("إلغاء التثبيت", "Unpin from profile") : L("تثبيت في ملفي الشخصي", "Pin to my profile")); icons.add(4); danger.add(false);
                acts.add(new Runnable() { public void run() { pinPost(o, !pnd); } });
            }
            labels.add(L("تعزيز المنشور", "Boost post")); icons.add(17); danger.add(false); acts.add(new Runnable() { public void run() { openBoost(pid); } });
            labels.add(L("التفاعلات", "Interactions")); icons.add(3); danger.add(false); acts.add(new Runnable() { public void run() { showEngagements(o); } });
            labels.add(sv ? L("إزالة من المحفوظات", "Remove from saved") : L("حفظ المنشور", "Save post")); icons.add(4); danger.add(false); acts.add(new Runnable() { public void run() { toggleSave(o); } });
            labels.add(L("مشاركة الرابط", "Share link")); icons.add(5); danger.add(false); acts.add(new Runnable() { public void run() { shareLink(o); } });
            if (idx >= 0) { labels.add(L("حذف المنشور", "Delete post")); icons.add(15); danger.add(true); acts.add(new Runnable() { public void run() { deletePost(idx); } }); }
        } else {
            final boolean fl = followSet.contains(author);
            labels.add(L("لا أريد رؤية هذا", "I don't want to see this")); icons.add(22); danger.add(false); acts.add(new Runnable() { public void run() { hidePost(o); } });
            labels.add(fl ? L("إلغاء متابعة ", "Unfollow ") + tag : L("متابعة ", "Follow ") + tag); icons.add(fl ? 19 : 18); danger.add(false); acts.add(new Runnable() { public void run() { toggleFollowUser(author); } });
            labels.add(L("كتم ", "Mute ") + tag); icons.add(20); danger.add(false); acts.add(new Runnable() { public void run() { muteUser(author); } });
            labels.add(L("حظر ", "Block ") + tag); icons.add(21); danger.add(true); acts.add(new Runnable() { public void run() { blockUser(author, tag); } });
            labels.add(L("إبلاغ", "Report")); icons.add(16); danger.add(true); acts.add(new Runnable() { public void run() { openReport("post", String.valueOf(pid), o); } });
            labels.add(L("التفاعلات", "Interactions")); icons.add(3); danger.add(false); acts.add(new Runnable() { public void run() { showEngagements(o); } });
            labels.add(sv ? L("إزالة من المحفوظات", "Remove from saved") : L("حفظ المنشور", "Save post")); icons.add(4); danger.add(false); acts.add(new Runnable() { public void run() { toggleSave(o); } });
            labels.add(L("مشاركة الرابط", "Share link")); icons.add(5); danger.add(false); acts.add(new Runnable() { public void run() { shareLink(o); } });
            if (isAdmin()) {
                labels.add("حذف المنشور (أدمن)"); icons.add(15); danger.add(true); acts.add(new Runnable() { public void run() { adminDeletePost(o); } });
                labels.add("حظر المستخدم (أدمن)"); icons.add(21); danger.add(true); acts.add(new Runnable() { public void run() { pickBan(author, tag); } });
            }
        }
        final Dialog d = sheetDialog(false);
        ScrollView sc = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(8), dp(10), dp(8), navH() + dp(6));
        GradientDrawable pbg = new GradientDrawable();
        pbg.setColor(0xFF111A4A);
        pbg.setCornerRadii(new float[] { dp(24), dp(24), dp(24), dp(24), 0, 0, 0, 0 });
        pbg.setStroke(dp(1), 0x33F5C35A);
        box.setBackground(pbg);
        View gr = new View(this);
        gr.setBackground(oval(0x33FFFFFF, 0x00000000));
        GradientDrawable grg = new GradientDrawable();
        grg.setColor(0x33FFFFFF); grg.setCornerRadius(dp(3));
        gr.setBackground(grg);
        LinearLayout.LayoutParams grl = new LinearLayout.LayoutParams(dp(40), dp(5));
        grl.gravity = Gravity.CENTER_HORIZONTAL;
        grl.setMargins(0, 0, 0, dp(8));
        box.addView(gr, grl);
        for (int i = 0; i < labels.size(); i++) {
            final int fi = i;
            boolean dg = danger.get(i);
            LinearLayout rw = new LinearLayout(this);
            rw.setGravity(Gravity.CENTER_VERTICAL);
            rw.setPadding(dp(14), dp(13), dp(14), dp(13));
            ImageView ic = new ImageView(this);
            ic.setImageDrawable(new Ic(icons.get(i), dg ? 0xFFFF6B86 : GOLD, false, dp(22)));
            rw.addView(ic, new LinearLayout.LayoutParams(dp(22), dp(22)));
            TextView t = tv(dg ? 0xFFFF6B86 : Color.WHITE, 16, true);
            t.setText(labels.get(i));
            t.setPadding(dp(14), 0, 0, 0);
            rw.addView(t);
            rw.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { d.dismiss(); acts.get(fi).run(); }
            });
            box.addView(rw);
            if (i < labels.size() - 1) {
                View dv = new View(this);
                dv.setBackgroundColor(0x14FFFFFF);
                LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1);
                dl.setMargins(dp(14), 0, dp(14), 0);
                box.addView(dv, dl);
            }
        }
        sc.addView(box);
        d.setContentView(sc);
        d.show();
    }

    // ---------- حفظ الفيديو في المعرض ----------
    protected boolean vSaving = false;
    protected VideoSaver.Ring vRing;

    protected void videoShareSheet(final JSONObject o) {
        final String owner = o.optString("user_id", "");
        final String vurl = o.optString("video_url", "");
        if (owner.length() == 0 || vurl.length() == 0 || !vurl.startsWith("http")) { shareLink(o); return; }
        if (owner.equals(uid)) { videoShareShow(o, true); return; }
        new Thread(new Runnable() { @Override public void run() {
            boolean ok = false;
            try {
                JSONArray a = new JSONArray(get("video_download_prefs?select=allow&user_id=eq." + owner));
                ok = a.length() == 0 || a.getJSONObject(0).optBoolean("allow", true);
            } catch (Throwable t) { ok = false; }
            final boolean fok = ok;
            runOnUiThread(new Runnable() { @Override public void run() { videoShareShow(o, fok); } });
        } }).start();
    }

    protected void videoShareShow(final JSONObject o, boolean canSave) {
        final Dialog d = sheetDialog(false);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(8), dp(10), dp(8), navH() + dp(6));
        GradientDrawable pbg = new GradientDrawable();
        pbg.setColor(0xFF111A4A);
        pbg.setCornerRadii(new float[] { dp(24), dp(24), dp(24), dp(24), 0, 0, 0, 0 });
        pbg.setStroke(dp(1), 0x33F5C35A);
        box.setBackground(pbg);
        GradientDrawable grg = new GradientDrawable();
        grg.setColor(0x33FFFFFF); grg.setCornerRadius(dp(3));
        View gr = new View(this);
        gr.setBackground(grg);
        LinearLayout.LayoutParams grl = new LinearLayout.LayoutParams(dp(40), dp(5));
        grl.gravity = Gravity.CENTER_HORIZONTAL;
        grl.setMargins(0, 0, 0, dp(8));
        box.addView(gr, grl);
        long[] evs = vEv.get(String.valueOf(o.optLong("id")));
        String dlN = evs == null ? "" : kfmt(evs[1]) + " " + L("تنزيل", "downloads");
        String shN = evs == null ? "" : kfmt(evs[0]) + " " + L("مشاركة", "shares");
        if (canSave) box.addView(vShareRow(60, L("حفظ في المعرض", "Save to gallery"), dlN, new Runnable() { public void run() { d.dismiss(); videoSaveStart(o); } }));
        box.addView(vShareRow(61, L("نسخ الرابط", "Copy link"), "", new Runnable() { public void run() {
            d.dismiss();
            String link = postLink(String.valueOf(o.optLong("id")));
            if (link.length() > 0) {
                android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                cm.setPrimaryClip(android.content.ClipData.newPlainText("link", link));
                toast(L("تم نسخ الرابط", "Link copied"));
            }
        } }));
        box.addView(vShareRow(5, L("مشاركة عبر التطبيقات", "Share via apps"), shN, new Runnable() { public void run() { d.dismiss(); vEvLog(o, "share"); shareLink(o); } }));
        d.setContentView(box);
        d.show();
    }

    protected View vShareRow(int icon, String label, String sub, final Runnable act) {
        LinearLayout rw = new LinearLayout(this);
        rw.setGravity(Gravity.CENTER_VERTICAL);
        rw.setPadding(dp(14), dp(13), dp(14), dp(13));
        ImageView ic = new ImageView(this);
        ic.setImageDrawable(new Ic(icon, GOLD, false, dp(22)));
        rw.addView(ic, new LinearLayout.LayoutParams(dp(22), dp(22)));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(14), 0, 0, 0);
        TextView t = tv(Color.WHITE, 16, true);
        t.setText(label);
        col.addView(t);
        if (sub.length() > 0) { TextView s = tv(0xFF9AA3CC, 12, false); s.setText(sub); col.addView(s); }
        rw.addView(col);
        rw.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { act.run(); } });
        return rw;
    }

    protected void videoSaveStart(final JSONObject o) {
        if (vSaving) { toast(L("جارٍ الحفظ…", "Saving…")); return; }
        if (vFl == null) return;
        vSaving = true;
        String un = unames.get(o.optString("user_id", ""));
        String handle = un != null && un.length() > 0 ? "@" + un : "@" + o.optString("author_name", "zelo").replace(" ", "");
        vRing = new VideoSaver.Ring(this);
        FrameLayout.LayoutParams rl = new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.LEFT | Gravity.TOP);
        rl.setMargins(dp(14), dp(110), 0, 0);
        vFl.addView(vRing, rl);
        vRing.set(0);
        VideoSaver.start(this, o.optString("video_url", ""), handle, new VideoSaver.Cb() {
            @Override public void progress(int pct) { if (vRing != null) vRing.set(pct); }
            @Override public void done(String where) { vSaveEnd(); vEvLog(o, "download"); toast(L("تم الحفظ في المعرض", "Saved to gallery")); }
            @Override public void fail(String why) { vSaveEnd(); toast(L("تعذّر حفظ الفيديو: ", "Could not save: ") + why); }
        });
    }

    protected void vSaveEnd() {
        vSaving = false;
        try { if (vRing != null && vRing.getParent() != null) ((ViewGroup) vRing.getParent()).removeView(vRing); } catch (Throwable ignore) {}
        vRing = null;
    }

    protected void shareLink(JSONObject o) {
        String link = postLink(String.valueOf(o.optLong("id")));
        if (link.length() > 0) { appShareSheet(link, false, ""); return; }
        appShareChooser(o.optString("content", ""));
    }

    // ---------------- شاشة الوسم #tag ----------------
    protected String tagShown = "";
    @Override protected void openTag(final String tagIn) {
        final String tag = tagIn == null ? "" : tagIn.replaceAll("[^\\p{L}\\p{N}_]", "");
        if (tag.length() < 2 || tag.equalsIgnoreCase(tagShown)) return;
        tagShown = tag;
        final Dialog d = sheetDialog(true);
        d.getWindow().setBackgroundDrawable(new ColorDrawable(NAVY));
        lbDirection(d);
        final List<JSONObject> savedItems = items;
        final BaseAdapter savedAdapter = adapter;
        final List<JSONObject> plist = new ArrayList<JSONObject>();
        items = plist;
        final TextView emptyV = tv(MUTED, 14, false);
        emptyV.setGravity(Gravity.CENTER);
        emptyV.setPadding(dp(16), dp(40), dp(16), dp(40));
        emptyV.setText(L("جارٍ التحميل…", "Loading…"));
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(18), statusH() + dp(6), dp(18), dp(8));
        top.addView(backBtn(new Runnable() { @Override public void run() { d.dismiss(); } }));
        TextView ttl = txt("#" + tag, GOLD, 20, true);
        ttl.setPadding(dp(12), 0, 0, 0);
        top.addView(ttl, lpw(1f));
        root.addView(top);
        View ln = new View(this);
        ln.setBackgroundColor(0x2EF5C35A);
        root.addView(ln, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        final ListView lv = new ListView(this);
        lv.setDivider(null);
        lv.setSelector(new ColorDrawable(Color.TRANSPARENT));
        lv.setClipToPadding(false);
        lv.setPadding(0, 0, 0, dp(20));
        lv.addHeaderView(emptyV, null, false);
        final BaseAdapter pad = new BaseAdapter() {
            @Override public int getCount() { return plist.size(); }
            @Override public Object getItem(int i) { return plist.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View cv, ViewGroup parent) {
                if (cv == null) cv = makeRow();
                bindPost(cv, i);
                return cv;
            }
        };
        adapter = pad;
        lv.setAdapter(pad);
        root.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        d.setContentView(root);
        d.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface di) { items = savedItems; adapter = savedAdapter; tagShown = ""; }
        });
        d.show();
        pool.execute(new Runnable() {
            @Override public void run() {
                final List<JSONObject> got = new ArrayList<JSONObject>();
                boolean err = false;
                StringBuilder ids = new StringBuilder();
                Set<String> users = new HashSet<String>();
                try {
                    String cols = "id,user_id,author_name,content,created_at,image_url,video_url,video_path,topic_type,topic_name,topic_name_b";
                    JSONArray a = new JSONArray(get("posts?select=" + cols + "&hidden=eq.false&content=ilike.*%23" + java.net.URLEncoder.encode(tag, "UTF-8") + "*&order=created_at.desc&limit=60"));
                    java.util.regex.Pattern pt = java.util.regex.Pattern.compile("(?<![\\p{L}\\p{N}_#&])#" + java.util.regex.Pattern.quote(tag) + "(?![\\p{L}\\p{N}_])", java.util.regex.Pattern.CASE_INSENSITIVE | java.util.regex.Pattern.UNICODE_CASE);
                    for (int i = 0; i < a.length(); i++) {
                        JSONObject p = a.getJSONObject(i);
                        if (!pt.matcher(p.optString("content", "")).find()) continue;
                        got.add(p);
                        stats.put(String.valueOf(p.optLong("id")), new int[] { 0, 0, 0, 0 });
                        if (ids.length() > 0) ids.append(",");
                        ids.append(p.optLong("id"));
                        users.add(p.optString("user_id", ""));
                    }
                } catch (Exception e) { err = true; }
                final boolean fe = err;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        plist.clear(); plist.addAll(got);
                        pad.notifyDataSetChanged();
                        emptyV.setText(fe ? L("تعذّر التحميل", "Could not load") : got.isEmpty() ? L("لا توجد منشورات بهذا الوسم", "No posts with this hashtag") : "");
                        emptyV.setVisibility(got.isEmpty() ? View.VISIBLE : View.GONE);
                        if (!got.isEmpty()) { try { lv.removeHeaderView(emptyV); } catch (Throwable ignore) {} }
                    }
                });
                if (!fe) loadMetaFor(ids.toString(), users, got);
            }
        });
    }

    protected void pinPost(final JSONObject o, final boolean pin) {
        final long id = o.optLong("id");
        pool.execute(new Runnable() {
            @Override public void run() {
                String err = null;
                try {
                    if (pin) send("PATCH", "posts?user_id=eq." + uid + "&pinned_at=not.is.null", new JSONObject().put("pinned_at", JSONObject.NULL).toString());
                    send("PATCH", "posts?id=eq." + id + "&user_id=eq." + uid, new JSONObject().put("pinned_at", pin ? nowIso() : JSONObject.NULL).toString());
                } catch (Exception e) { err = String.valueOf(e.getMessage()); }
                final String fe = err;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (fe != null) { toast(L("تعذّر التثبيت", "Could not pin")); return; }
                        try {
                            for (JSONObject p : items) if (p.has("pinned_at")) p.put("pinned_at", JSONObject.NULL);
                            if (pin) o.put("pinned_at", nowIso());
                        } catch (Exception ignore) {}
                        profSortPinned(items);
                        toast(pin ? L("تم تثبيت المنشور", "Post pinned") : L("تم إلغاء التثبيت", "Post unpinned"));
                        refreshUi();
                    }
                });
            }
        });
    }

    protected void editPost(final int idx) {
        final JSONObject o = items.get(idx);
        final EditText et = new EditText(this);
        et.setText(o.optString("content", ""));
        et.setMinLines(3);
        et.setGravity(Gravity.TOP | Gravity.START);
        new AlertDialog.Builder(this)
            .setTitle(L("تعديل المنشور", "Edit post"))
            .setView(et)
            .setNegativeButton(T("إلغاء"), null)
            .setPositiveButton(T("حفظ"), new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    final String txt = et.getText().toString().trim();
                    final long id = o.optLong("id");
                    pool.execute(new Runnable() {
                        @Override public void run() {
                            String err = null;
                            try {
                                JSONObject b = new JSONObject();
                                b.put("p_id", id);
                                b.put("p_content", txt);
                                send("POST", "rpc/update_post_content", b.toString());
                                o.put("content", txt);
                            } catch (Exception e) { err = String.valueOf(e.getMessage()); }
                            final String fe = err;
                            runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    if (fe != null) toast(L("تعذّر التعديل: ", "Could not edit: ") + fe);
                                    else refreshUi();
                                }
                            });
                        }
                    });
                }
            }).show();
    }

    protected void adminDeletePost(final JSONObject o) {
        final String id = String.valueOf(o.optLong("id"));
        final String vp = o.isNull("video_path") ? "" : o.optString("video_path", "");
        final String img = o.isNull("image_url") ? "" : o.optString("image_url", "");
        new AlertDialog.Builder(this).setMessage("حذف هذا المنشور نهائيًا (أدمن)؟")
            .setNegativeButton("إلغاء", null)
            .setPositiveButton("حذف", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    pool.execute(new Runnable() {
                        @Override public void run() {
                            String err = null;
                            try {
                                rpc("admin_delete_post", new JSONObject().put("p_post_id", Long.parseLong(id)).toString());
                                try { if (vp.length() > 3) cmRemove("post-videos", vp); } catch (Exception ig) {}
                                try { String ik = r2KeyFromUrl(img); if (ik != null) r2Delete(ik); } catch (Exception ig) {}
                            } catch (Exception e) { err = String.valueOf(e.getMessage()); }
                            final String fe = err;
                            runOnUiThread(new Runnable() { @Override public void run() {
                                if (fe != null) { toast("تعذّر الحذف: " + fe); return; }
                                int ix = items.indexOf(o);
                                if (ix >= 0) items.remove(ix);
                                toast("تم حذف المنشور");
                                refreshUi();
                            } });
                        }
                    });
                }
            }).show();
    }

    protected void deletePost(final int idx) {
        final JSONObject o = items.get(idx);
        new AlertDialog.Builder(this)
            .setMessage(L("هل تريد حذف هذا المنشور؟", "Do you want to delete this post?"))
            .setNegativeButton(T("إلغاء"), null)
            .setPositiveButton(T("حذف"), new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    final String id = String.valueOf(o.optLong("id"));
                    final String vp = o.isNull("video_path") ? "" : o.optString("video_path", "");
                    pool.execute(new Runnable() {
                        @Override public void run() {
                            String err = null;
                            try {
                                send("DELETE", "posts?id=eq." + id + "&user_id=eq." + uid, null);
                                if (vp.length() > 3) {
                                    cmRemove("post-videos", vp);
                                }
                                String ik = r2KeyFromUrl(o.isNull("image_url") ? "" : o.optString("image_url", ""));
                                if (ik != null) r2Delete(ik);
                            } catch (Exception e) { err = String.valueOf(e.getMessage()); }
                            final String fe = err;
                            runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    if (fe != null) { toast(L("تعذّر الحذف: ", "Could not delete: ") + fe); return; }
                                    items.remove(o);
                                    refreshUi();
                                }
                            });
                        }
                    });
                }
            }).show();
    }

    protected void bindRope(Holder h, final JSONObject o) {
        h.rope.removeAllViews();
        final String tt = o.isNull("topic_type") ? "" : o.optString("topic_type", "");
        String[] T = TOPICS.get(tt);
        if (tt.length() == 0 || T == null) { h.rope.setVisibility(View.GONE); return; }
        h.rope.setVisibility(View.VISIBLE);
        final String pk = String.valueOf(o.optLong("id"));
        long[] r = ropes.get(pk);
        if (r == null) r = new long[] { 0, 0, -1 };
        boolean cmp = "compare".equals(tt);
        String la = cmp ? o.optString("topic_name", "") : T[1];
        String lb = cmp ? o.optString("topic_name_b", "") : T[2];
        String subject = cmp ? (la + " ⟷ " + lb) : o.optString("topic_name", "");
        long tot = r[0] + r[1];

        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView chip = tv(GOLD, 12, true);
        chip.setText(T[0]);
        chip.setPadding(dp(10), dp(2), dp(10), dp(2));
        GradientDrawable cg = new GradientDrawable();
        cg.setColor(0x29F5C35A);
        cg.setCornerRadius(dp(12));
        chip.setBackground(cg);
        head.addView(chip);
        TextView nm = tv(Color.WHITE, 14, true);
        nm.setText(subject);
        nm.setPadding(dp(8), 0, dp(8), 0);
        head.addView(nm, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (tot > 0) {
            TextView tv2 = tv(MUTED, 11, false);
            tv2.setText(tot + L(" صوت", " votes"));
            head.addView(tv2);
        }
        h.rope.addView(head);

        LinearLayout btns = new LinearLayout(this);
        btns.setPadding(0, dp(8), 0, 0);
        for (int side = 0; side < 2; side++) {
            final int sd = side;
            boolean on = r[2] == side;
            TextView b = tv(on ? (side == 0 ? 0xFF062A24 : Color.WHITE) : (side == 0 ? 0xFF2DE2C4 : 0xFFFF8FA1), 13, true);
            b.setText((side == 0 ? la : lb) + " · " + r[side]);
            b.setGravity(Gravity.CENTER);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(22));
            int base = side == 0 ? 0xFF2DE2C4 : 0xFFFF4D6D;
            bg.setColor(on ? base : (side == 0 ? 0x1F2DE2C4 : 0x1FFF4D6D));
            bg.setStroke(dp(1), side == 0 ? 0x802DE2C4 : 0x80FF4D6D);
            b.setBackground(bg);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { ropeVote(pk, sd); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(40), 1f);
            lp.setMargins(dp(4), 0, dp(4), 0);
            btns.addView(b, lp);
        }
        h.rope.addView(btns);
    }

    protected void ropeVote(final String pk, int side) {
        final long[] r = ropes.get(pk);
        if (r == null) return;
        final long[] old = new long[] { r[0], r[1], r[2] };
        int prev = (int) r[2];
        int next = prev == side ? -1 : side;
        if (prev == 0 || prev == 1) r[prev] = Math.max(0, r[prev] - 1);
        if (next != -1) r[next]++;
        r[2] = next;
        refreshUi();
        final int fn = next;
        pool.execute(new Runnable() {
            @Override public void run() {
                try {
                    rpc("rope_vote", "{\"p_post\":" + pk + ",\"p_side\":" + fn + "}");
                } catch (Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            r[0] = old[0]; r[1] = old[1]; r[2] = old[2];
                            refreshUi();
                            toast(L("تعذّر تسجيل صوتك", "Could not record your vote"));
                        }
                    });
                }
            }
        });
    }

    protected String predWhen(String iso, boolean wantDay) {
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss");
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date d = f.parse(iso.substring(0, 19));
            if (!wantDay) return new SimpleDateFormat("HH:mm").format(d);
            SimpleDateFormat day = new SimpleDateFormat("yyyyMMdd");
            String a = day.format(d), b = day.format(new Date()), c2 = day.format(new Date(System.currentTimeMillis() + 86400000L));
            if (a.equals(b)) return "اليوم";
            if (a.equals(c2)) return "غدًا";
            return new SimpleDateFormat("dd/MM").format(d);
        } catch (Exception e) {
            return "";
        }
    }

    protected String initials(String n) {
        String t = n == null ? "?" : n.trim();
        String[] w = t.split("\\s+");
        String r = w.length > 1 ? (w[0].substring(0, 1) + w[1].substring(0, 1)) : t.substring(0, Math.min(2, t.length()));
        return r.toUpperCase();
    }

    protected View crest(String n) {
        // شعار الفريق الحقيقي إن وُجد، وإلا حرفان احتياطيان
        try {
            String ck = n == null ? "" : n.trim().toLowerCase();
            String cu = TEAM_CREST.get(ck);
            if (cu != null && cu.startsWith("http")) return lbAvatar(cu, initials(n), 44, 0x40FFFFFF, true, 1);
        } catch (Exception ignore) {}
        TextView c = tv(Color.WHITE, 15, true);
        c.setText(initials(n));
        c.setGravity(Gravity.CENTER);
        c.setBackground(oval(0xFF1C2766, 0x24FFFFFF));
        return c;
    }

    protected void bindPred(Holder h, JSONObject o) {
        h.pred.removeAllViews();
        final String pk = String.valueOf(o.optLong("id"));
        final JSONObject r = preds.get(pk);
        if (r == null) { h.pred.setVisibility(View.GONE); return; }
        h.pred.setVisibility(View.VISIBLE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(12), dp(12), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF0D1440);
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1), 0x1AFFFFFF);
        box.setBackground(bg);

        String status = r.optString("status", "");
        boolean hasScore = !r.isNull("home_score") && !r.isNull("away_score");
        boolean fin = "FINISHED".equals(status) && hasScore;
        boolean started = false;
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss");
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date md = f.parse(r.optString("match_date", "").substring(0, 19));
            started = !fin && (!"NOT_STARTED".equals(status) || md.getTime() <= System.currentTimeMillis());
        } catch (Exception ignore) {}
        int pick = r.optInt("pick", 0);
        int outcome = -1;
        if (fin) {
            int hs = r.optInt("home_score"), as = r.optInt("away_score");
            outcome = hs > as ? 0 : (hs == as ? 1 : 2);
        }

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView pill = tv(fin ? (outcome == pick ? 0xFF2DE2C4 : 0xFFFF8FA1) : GOLD, 12, true);
        pill.setText(fin ? (outcome == pick ? L("صحّ ✓", "Correct ✓") : L("خطأ ✗", "Wrong ✗")) : L("توقّع", "Predict"));
        pill.setPadding(dp(11), dp(3), dp(11), dp(3));
        GradientDrawable pg = new GradientDrawable();
        pg.setCornerRadius(dp(14));
        pg.setColor(fin ? (outcome == pick ? 0x262DE2C4 : 0x26FF4D6D) : 0x26F5C35A);
        pg.setStroke(dp(1), fin ? (outcome == pick ? 0x992DE2C4 : 0x99FF4D6D) : 0x80F5C35A);
        pill.setBackground(pg);
        top.addView(pill);
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        TextView comp = tv(0xFF8F9BD1, 11, true);
        comp.setText(r.optString("comp", ""));
        top.addView(comp);
        box.addView(top);

        String ta = r.optString("team_a", ""), tb = r.optString("team_b", "");
        LinearLayout mid = new LinearLayout(this);
        mid.setGravity(Gravity.CENTER_VERTICAL);
        mid.setPadding(0, dp(10), 0, 0);
        LinearLayout colA = new LinearLayout(this);
        colA.setOrientation(LinearLayout.VERTICAL);
        colA.setGravity(Gravity.CENTER_HORIZONTAL);
        colA.addView(crest(ta), new LinearLayout.LayoutParams(dp(44), dp(44)));
        TextView na = tv(0xFFE8ECFF, 12, true);
        na.setText(teamName(ta));
        na.setGravity(Gravity.CENTER);
        na.setSingleLine(true);
        colA.addView(na);
        LinearLayout colB = new LinearLayout(this);
        colB.setOrientation(LinearLayout.VERTICAL);
        colB.setGravity(Gravity.CENTER_HORIZONTAL);
        colB.addView(crest(tb), new LinearLayout.LayoutParams(dp(44), dp(44)));
        TextView nb = tv(0xFFE8ECFF, 12, true);
        nb.setText(teamName(tb));
        nb.setGravity(Gravity.CENTER);
        nb.setSingleLine(true);
        colB.addView(nb);
        LinearLayout ctr = new LinearLayout(this);
        ctr.setOrientation(LinearLayout.VERTICAL);
        ctr.setGravity(Gravity.CENTER_HORIZONTAL);
        ctr.setMinimumWidth(dp(80));
        TextView d1 = tv(0xFF8F9BD1, 11, true);
        TextView d2;
        String score = r.optInt("away_score") + " - " + r.optInt("home_score");
        if (fin) { d1.setText(T("انتهت")); d2 = tv(GOLD, 24, true); d2.setText(score); }
        else if (started) { d1.setText(T("جارية")); d2 = tv(GOLD, 24, true); d2.setText(hasScore ? score : "—"); }
        else { d1.setText(predWhen(r.optString("match_date", ""), true)); d2 = tv(Color.WHITE, 18, true); d2.setText(predWhen(r.optString("match_date", ""), false)); }
        d1.setGravity(Gravity.CENTER);
        d2.setGravity(Gravity.CENTER);
        d2.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        ctr.addView(d1);
        ctr.addView(d2);
        mid.addView(colA, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        mid.addView(ctr);
        mid.addView(colB, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(mid);

        final String[] lab = new String[] { teamName(ta), T("تعادل"), teamName(tb) };
        TextView mine = tv(0xFFCDD6FF, 13, true);
        mine.setGravity(Gravity.CENTER);
        mine.setPadding(0, dp(9), 0, 0);
        mine.setText(L("📌 توقّع صاحب المنشور: ", "📌 Author's prediction: ") + (pick == 1 ? lab[1] : (T("فوز ") + lab[Math.max(0, Math.min(2, pick))])));
        box.addView(mine);

        boolean open = !fin && !started;
        boolean owner = r.optBoolean("is_owner", false);
        if (r.isNull("n0")) {
            LinearLayout bt = new LinearLayout(this);
            bt.setPadding(0, dp(10), 0, 0);
            for (int i = 0; i < 3; i++) {
                final int pi = i;
                TextView b = tv(0xFFE8ECFF, 12, true);
                b.setText(i == 1 ? lab[1] : (T("فوز ") + lab[i]));
                b.setGravity(Gravity.CENTER);
                b.setSingleLine(true);
                GradientDrawable bb = new GradientDrawable();
                bb.setColor(0x0AFFFFFF);
                bb.setCornerRadius(dp(10));
                bb.setStroke(dp(1), 0x2EFFFFFF);
                b.setBackground(bb);
                b.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { predVote(pk, pi); }
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(38), 1f);
                lp.setMargins(dp(3), 0, dp(3), 0);
                bt.addView(b, lp);
            }
            box.addView(bt);
            TextView note = tv(0xFF8F9BD1, 11, false);
            note.setGravity(Gravity.CENTER);
            note.setPadding(0, dp(7), 0, 0);
            note.setText(L("صوّت لترى نسب الجمهور", "Vote to see audience results"));
            box.addView(note);
        } else {
            long[] n = new long[] { r.optLong("n0"), r.optLong("n1"), r.optLong("n2") };
            long tot = n[0] + n[1] + n[2];
            int mineSel = r.isNull("mine") ? -1 : r.optInt("mine", -1);
            LinearLayout bars = new LinearLayout(this);
            bars.setOrientation(LinearLayout.VERTICAL);
            bars.setPadding(0, dp(10), 0, 0);
            for (int i = 0; i < 3; i++) {
                final int pi = i;
                int pc = tot > 0 ? (int) Math.round(n[i] * 100.0 / tot) : 0;
                FrameLayout bar = new FrameLayout(this);
                GradientDrawable bgb = new GradientDrawable();
                bgb.setColor(0x0FFFFFFF);
                bgb.setCornerRadius(dp(8));
                bar.setBackground(bgb);
                View fill = new View(this);
                fill.setBackgroundColor(mineSel == i ? 0x612DE2C4 : 0x47F5C35A);
                bar.addView(fill, new FrameLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT));
                final View ff = fill;
                final int fpc = pc;
                bar.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                    @Override public void onLayoutChange(View v, int l, int t, int r2, int b, int ol, int ot, int or2, int ob) {
                        ViewGroup.LayoutParams lp = ff.getLayoutParams();
                        int w = (r2 - l) * fpc / 100;
                        if (lp.width != w) { lp.width = w; ff.setLayoutParams(lp); }
                    }
                });
                LinearLayout line = new LinearLayout(this);
                line.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                line.setGravity(Gravity.CENTER_VERTICAL);
                line.setPadding(dp(10), 0, dp(10), 0);
                TextView t1 = tv(Color.WHITE, 12, true);
                t1.setTextDirection(View.TEXT_DIRECTION_RTL);
                t1.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                t1.setText((i == 1 ? lab[1] : lab[i]) + (pick == i ? " 📌" : "") + (mineSel == i ? L(" · صوتك", " · your vote") : ""));
                line.addView(t1, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                TextView t2 = tv(Color.WHITE, 12, true);
                t2.setText(pc + "%");
                t2.setTextDirection(View.TEXT_DIRECTION_LTR);
                t2.setMinWidth(dp(40));
                t2.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
                t2.setPaddingRelative(dp(8), 0, 0, 0);
                line.addView(t2);
                bar.addView(line, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                if (open && !owner) {
                    bar.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) { predVote(pk, pi); }
                    });
                }
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(32));
                lp.setMargins(0, dp(3), 0, dp(3));
                bars.addView(bar, lp);
            }
            box.addView(bars);
            TextView note = tv(0xFF8F9BD1, 11, false);
            note.setGravity(Gravity.CENTER);
            note.setText(tot + L(" صوت", " votes"));
            box.addView(note);
        }
        h.pred.addView(box);
    }

    protected void predVote(final String pk, final int pick) {
        final JSONObject r = preds.get(pk);
        if (r == null || r.optBoolean("is_owner", false)) return;
        pool.execute(new Runnable() {
            @Override public void run() {
                String err = null;
                try {
                    rpc("vote_prediction", "{\"p_post\":" + pk + ",\"p_pick\":" + pick + "}");
                    JSONArray a = new JSONArray(rpc("get_prediction_info", "{\"p_ids\":[" + pk + "]}"));
                    for (int i = 0; i < a.length(); i++) preds.put(String.valueOf(a.getJSONObject(i).optLong("post_id")), a.getJSONObject(i));
                } catch (Exception e) { err = String.valueOf(e.getMessage()); }
                final String fe = err;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (fe != null) toast(fe.contains("voting_closed") ? "أُغلق التصويت: المباراة بدأت." : "تعذّر تسجيل صوتك");
                        refreshUi();
                    }
                });
            }
        });
    }

    protected void recordView(JSONObject o, int[] s) {
        final String pk = String.valueOf(o.optLong("id"));
        if (uid == null || viewedSession.contains(pk)) return;
        viewedSession.add(pk);
        if (viewedMine.contains(pk)) return;
        viewedMine.add(pk);
        pool.execute(new Runnable() {
            @Override public void run() {
                try {
                    sendUrl("POST", url + "/rest/v1/post_views?on_conflict=post_id,user_id", "{\"post_id\":" + pk + ",\"user_id\":\"" + uid + "\"}", "resolution=ignore-duplicates,return=minimal");
                } catch (Exception ignore) {}
            }
        });
    }

    protected void toggleRepost(int idx) { toggleRepost(items.get(idx)); }

    protected void toggleRepost(JSONObject post) {
        final String k = String.valueOf(post.optLong("id"));
        final int[] s = stats.get(k);
        if (s == null || uid == null) return;
        final boolean was = reposted.contains(k);
        if (was) { reposted.remove(k); s[2] = Math.max(0, s[2] - 1); } else { reposted.add(k); s[2]++; }
        // داخل تبويب «التمريرات» في ملفي: يختفي المنشور فور إلغاء التمرير
        if (was && profTabNow == 2 && items != homeItems && uid.equals(profShown)) {
            for (int q = items.size() - 1; q >= 0; q--) if (String.valueOf(items.get(q).optLong("id")).equals(k)) items.remove(q);
        }
        refreshUi();
        pool.execute(new Runnable() {
            @Override public void run() {
                try {
                    if (was) send("DELETE", "post_reposts?post_id=eq." + k + "&user_id=eq." + uid, null);
                    else { send("POST", "post_reposts", "{\"post_id\":" + k + ",\"user_id\":\"" + uid + "\"}"); queueNotify("repost", ownerOf(k), k, contentOf(k), null); }
                } catch (Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (was) { reposted.add(k); s[2]++; } else { reposted.remove(k); s[2] = Math.max(0, s[2] - 1); }
                            refreshUi();
                            toast(L("تعذّرت إعادة النشر", "Could not repost"));
                        }
                    });
                }
            }
        });
    }

    protected void toggleSave(int idx) { toggleSave(items.get(idx)); }

    protected void toggleSave(JSONObject post) {
        final String k = String.valueOf(post.optLong("id"));
        if (uid == null) return;
        final boolean was = saved.contains(k);
        if (was) saved.remove(k); else saved.add(k);
        refreshUi();
        toast(was ? L("أُزيل من المحفوظات", "Removed from saved") : L("تم حفظ المنشور 🔖", "Post saved 🔖"));
        pool.execute(new Runnable() {
            @Override public void run() {
                try {
                    if (was) send("DELETE", "post_bookmarks?post_id=eq." + k + "&user_id=eq." + uid, null);
                    else send("POST", "post_bookmarks", "{\"post_id\":" + k + ",\"user_id\":\"" + uid + "\"}");
                } catch (Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (was) saved.add(k); else saved.remove(k);
                            refreshUi();
                            toast(L("تعذّر الحفظ", "Could not save"));
                        }
                    });
                }
            }
        });
    }

    protected void showEngagements(JSONObject o) {
        int[] s = stats.get(String.valueOf(o.optLong("id")));
        if (s == null) s = new int[] { 0, 0, 0, 0 };
        new AlertDialog.Builder(this)
            .setTitle(L("التفاعلات مع المنشور", "Post interactions"))
            .setMessage(L("المشاهدات: ", "Views: ") + s[3] + L("\nالأهداف: ", "\nGoals: ") + s[0] + L("\nالتمريرات: ", "\nPasses: ") + s[2] + L("\nالردود: ", "\nReplies: ") + s[1])
            .setPositiveButton(L("حسنًا", "OK"), null)
            .show();
    }

    protected void toggleFollowUser(final String target) {
        if (uid == null || target.equals(uid)) return;
        final boolean was = followSet.contains(target);
        if (was) followSet.remove(target); else followSet.add(target);
        toast(was ? L("تم إلغاء المتابعة", "Unfollowed") : L("تمت المتابعة ✅", "Following ✅"));
        pool.execute(new Runnable() {
            @Override public void run() {
                try {
                    if (was) send("DELETE", "user_follows?follower_id=eq." + uid + "&following_id=eq." + target, null);
                    else { send("POST", "user_follows", "{\"follower_id\":\"" + uid + "\",\"following_id\":\"" + target + "\"}"); queueNotify("follow", target, null, null, null); }
                } catch (Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (was) followSet.add(target); else followSet.remove(target);
                            toast(T("تعذّر التنفيذ"));
                        }
                    });
                }
            }
        });
    }

    protected void dropUser(String target) {
        List<JSONObject> rm = new ArrayList<JSONObject>();
        for (JSONObject p : items) if (target.equals(p.optString("user_id", ""))) rm.add(p);
        items.removeAll(rm);
        refreshUi();
    }

    protected void muteUser(final String target) {
        if (uid == null || target.equals(uid)) return;
        muteSet.add(target);
        dropUser(target);
        toast(L("تم الكتم", "Muted"));
        pool.execute(new Runnable() {
            @Override public void run() {
                try { send("POST", "user_mutes", "{\"user_id\":\"" + uid + "\",\"muted_id\":\"" + target + "\"}"); } catch (Exception ignore) {}
            }
        });
    }

    protected void blockUser(final String target, String tag) {
        if (uid == null || target.equals(uid)) return;
        new AlertDialog.Builder(this)
            .setMessage(L("هل تريد حظر ", "Do you want to block ") + tag + L("؟ لن ترى منشوراته وردوده.", "? You won't see their posts or replies."))
            .setNegativeButton(T("إلغاء"), null)
            .setPositiveButton(T("حظر"), new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    blockSet.add(target);
                    followSet.remove(target);
                    dropUser(target);
                    toast(L("تم الحظر", "Blocked"));
                    pool.execute(new Runnable() {
                        @Override public void run() {
                            try {
                                send("POST", "user_blocks", "{\"user_id\":\"" + uid + "\",\"blocked_id\":\"" + target + "\"}");
                                send("DELETE", "user_follows?follower_id=eq." + uid + "&following_id=eq." + target, null);
                            } catch (Exception ignore) {}
                        }
                    });
                }
            }).show();
    }

    protected void hidePost(JSONObject o) {
        String k = String.valueOf(o.optLong("id"));
        hiddenSet.add(k);
        SharedPreferences sp = getSharedPreferences("zn", MODE_PRIVATE);
        sp.edit().putString("hidden", android.text.TextUtils.join(",", hiddenSet)).apply();
        items.remove(o);
        refreshUi();
        toast(L("تم إخفاء المنشور", "Post hidden"));
    }

    protected String ownerOf(String pk) {
        try {
            for (JSONObject p : new ArrayList<JSONObject>(items)) if (pk.equals(String.valueOf(p.optLong("id")))) return p.optString("user_id", "");
        } catch (Exception ignore) {}
        return "";
    }
    protected String contentOf(String pk) {
        try {
            for (JSONObject p : new ArrayList<JSONObject>(items)) if (pk.equals(String.valueOf(p.optLong("id")))) return p.optString("content", "");
        } catch (Exception ignore) {}
        return "";
    }

    protected void toggleLike(int idx) { toggleLike(items.get(idx)); }

    protected void toggleLike(JSONObject post) {
        final String k = String.valueOf(post.optLong("id"));
        final int[] s = stats.get(k);
        if (s == null || uid == null) return;
        final boolean was = liked.contains(k);
        if (was) { liked.remove(k); s[0] = Math.max(0, s[0] - 1); } else { liked.add(k); s[0]++; }
        refreshUi();
        pool.execute(new Runnable() {
            @Override public void run() {
                try {
                    if (was) send("DELETE", "post_likes?post_id=eq." + k + "&user_id=eq." + uid, null);
                    else { send("POST", "post_likes", "{\"post_id\":" + k + ",\"user_id\":\"" + uid + "\"}"); queueNotify("like", ownerOf(k), k, contentOf(k), null); }
                } catch (Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (was) { liked.add(k); s[0]++; } else { liked.remove(k); s[0] = Math.max(0, s[0] - 1); }
                            refreshUi();
                            toast(L("تعذّر حفظ الإعجاب", "Could not save the like"));
                        }
                    });
                }
            }
        });
    }


    // مصدر واحد لسطر الكاتب في كل مكان (الرئيسية، صفحة المنشور، الردود): الاسم + علامة التوثيق + @المستخدم + الوقت
    protected void vMuteIcon(boolean muted) { if (vMute != null) iconOnly(vMute, muted ? 38 : 37, Color.WHITE, 24, 34); }

    protected void bindAuthor(TextView nameV, TextView metaV, JSONObject o, boolean withTime) {
        String au = o.optString("user_id", "");
        String liveNick = nicks.get(au);
        setNameSeal(nameV, liveNick != null && liveNick.length() > 0 ? liveNick : o.optString("author_name", ""), au);
        String un = unames.get(au);
        String hd = un != null ? "@" + un : "";
        String full = withTime ? (un != null ? hd + " · " : "") + ago(o.optString("created_at", "")) : hd;
        android.text.SpannableString ss = new android.text.SpannableString(full);
        if (hd.length() > 0) ss.setSpan(new android.text.style.ForegroundColorSpan(GOLD), 0, hd.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        metaV.setText(ss);
    }

    protected void bindPost(View cv, int i) { bindPost(cv, items.get(i)); }

    protected void bindPost(View cv, JSONObject o) {
        Holder h = ((Wrap) cv).h;
        String nm2 = o.optString("author_name", "");
        h.avatar.setText(nm2.length() > 0 ? nm2.substring(0, 1).toUpperCase() : "?");
        String ph = photos.get(o.optString("user_id", ""));
        if (ph != null) { h.avImg.setVisibility(View.VISIBLE); loadImage(ph, h.avImg); }
        else { h.avImg.setTag(null); h.avImg.setVisibility(View.GONE); }
        bindAuthor(h.name, h.time, o, true);
        if (o.has("pinned_at") && !o.isNull("pinned_at")) h.time.setText(h.time.getText() + "  ·  " + L("مثبّت", "Pinned"));
        String c = o.optString("content", "");
        h.body.setText(mentionize(c));
        mentionTouch(h.body);
        h.body.setVisibility(c.length() > 0 ? View.VISIBLE : View.GONE);
        String im = o.isNull("image_url") ? "" : o.optString("image_url", "");
        String vd = o.isNull("video_url") ? "" : o.optString("video_url", "");
        if (im.length() > 4) {
            h.img.setVisibility(View.VISIBLE);
            loadImage(im, h.img);
            h.img.setTag(R_TAG, o);
        } else { h.img.setTag(null); h.img.setVisibility(View.GONE); }
        h.video.setVisibility(vd.length() > 4 ? View.VISIBLE : View.GONE);
        if (vd.length() > 4) vtApply(h.video, vd); else h.video.setTag(VT_KEY, null);
        int[] s = stats.get(String.valueOf(o.optLong("id")));
        if (s == null) s = new int[] { 0, 0, 0, 0 };
        boolean lk = liked.contains(String.valueOf(o.optLong("id")));
        h.heart.setText(String.valueOf(s[0]));
        setIc(h.heart, 2, GOLD, lk);
        Object ti = o;
        h.heart.setTag(ti);
        h.more.setTag(ti);
        h.video.setTag(ti);
        h.cm.setTag(ti);
        h.cm.setText(String.valueOf(s[1]));
        setIc(h.cm, 0, GOLD, false);
        String pk2 = String.valueOf(o.optLong("id"));
        boolean rpd = reposted.contains(pk2);
        h.rp.setText(String.valueOf(s[2]));
        setIc(h.rp, 1, rpd ? 0xFFFFE9A8 : GOLD, false);
        h.rp.setTag(ti);
        h.vw.setText(String.valueOf(s[3]));
        setIc(h.vw, 3, GOLD, false);
        boolean svd = saved.contains(pk2);
        h.sv.setText("");
        setIc(h.sv, 4, GOLD, svd);
        h.sv.setTag(ti);
        h.sh.setText("");
        setIc(h.sh, 5, GOLD, false);
        h.sh.setTag(ti);
        bindRope(h, o);
        bindPred(h, o);
        bindSupport(h, o);
        bindBoost(h, o, s);
        recordView(o, s);
        final String au0 = o.optString("user_id", "");
        View.OnClickListener pc = new View.OnClickListener() { @Override public void onClick(View v) { if (au0.length() > 0) openProfileOf(au0); } };
        h.avatar.setOnClickListener(pc); h.avImg.setOnClickListener(pc); h.name.setOnClickListener(pc);
    }

    // ---------------- شاشة المنشور والردود (على نمط X) ----------------
    protected static final int RP_IMG = 7311, RP_VID = 7312;
    protected static final long RP_VID_MAX = 100L * 1024 * 1024;
    protected static final long RP_VID_SECS = 60;
    protected Bitmap rpImage;
    protected android.net.Uri rpVideoUri;
    protected String rpVideoName;
    protected Runnable rpOnMedia;

    protected void openComments(int idx) { openComments(items.get(idx)); }

    protected View rpAvatar(String name, String photo, int sz) {
        FrameLayout f = new FrameLayout(this);
        TextView t = tv(NAVY, sz > 40 ? 18 : 14, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(oval(GOLD, 0));
        t.setText(name != null && name.length() > 0 ? name.substring(0, 1).toUpperCase() : "?");
        f.addView(t, new FrameLayout.LayoutParams(dp(sz), dp(sz)));
        if (photo != null && photo.length() > 4) {
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View v, Outline o) { o.setOval(0, 0, v.getWidth(), v.getHeight()); }
            });
            iv.setClipToOutline(true);
            f.addView(iv, new FrameLayout.LayoutParams(dp(sz), dp(sz)));
            loadImage(photo, iv);
        }
        return f;
    }

    protected String rpDate(String iso) {
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date dt = f.parse(iso.substring(0, 19));
            return "‎" + new SimpleDateFormat("h:mm a · d MMM yyyy").format(dt);
        } catch (Exception e) { return ""; }
    }

    protected ImageView rpImageView(int hDp) {
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(14)); }
        });
        iv.setClipToOutline(true);
        iv.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Object t = v.getTag(); if (t instanceof String) showImage((String) t); }
        });
        return iv;
    }

    protected TextView rpVideoBox() {
        TextView vb = tv(Color.WHITE, 30, false);
        vb.setText("▶");
        vb.setGravity(Gravity.CENTER);
        GradientDrawable vg = new GradientDrawable();
        vg.setColor(0xFF050A26);
        vg.setCornerRadius(dp(14));
        vb.setBackground(vg);
        vb.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Object t = v.getTag(R_TAG); if (t instanceof String) playVideo((String) t); }
        });
        return vb;
    }

    protected static class RpH {
        FrameLayout av; TextView n, m, t, more, vid, acm, alk, ash, arp, avw, asv; ImageView img;
    }

    protected LinearLayout rpNewRow() {
        LinearLayout r; RpH h;
        r = new LinearLayout(Home.this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        h = new RpH();
        h.av = new FrameLayout(Home.this);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(dp(38), dp(38));
        alp.setMarginEnd(dp(10));
        r.addView(h.av, alp);
        LinearLayout col = new LinearLayout(Home.this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout line = new LinearLayout(Home.this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout nn = new LinearLayout(Home.this);
        nn.setOrientation(LinearLayout.VERTICAL);
        h.n = tv(Color.WHITE, 14, true);
        h.m = tv(MUTED, 12, false);
        h.n.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START); h.m.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        nn.addView(h.n, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)); nn.addView(h.m);
        line.addView(nn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        h.more = tv(MUTED, 20, true);
        h.more.setText("⋮");
        h.more.setPadding(dp(10), dp(2), dp(2), dp(2));
        line.addView(h.more);
        col.addView(line);
        h.t = rawText(tv(0xFFE6E9FF, 15, false));
        h.t.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        h.t.setPadding(0, dp(4), 0, dp(2));
        col.addView(h.t);
        h.img = rpImageView(180);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(180));
        ilp.topMargin = dp(6);
        col.addView(h.img, ilp);
        h.vid = rpVideoBox();
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(160));
        vlp.topMargin = dp(6);
        col.addView(h.vid, vlp);
        LinearLayout acts = new LinearLayout(Home.this);
        h.acm = tv(MUTED, 15, false); h.arp = tv(MUTED, 15, false); h.alk = tv(MUTED, 15, false); h.avw = tv(MUTED, 15, false); h.asv = tv(MUTED, 15, false); h.ash = tv(MUTED, 15, false);
        TextView[] at = { h.acm, h.arp, h.alk, h.avw, h.asv, h.ash };
        for (int q = 0; q < at.length; q++) { at[q].setPaddingRelative(q < 4 ? dp(14) : dp(2), dp(6), dp(2), dp(6)); acts.addView(at[q], new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, q >= 4 ? 0.7f : 1f)); }
        LinearLayout.LayoutParams alp2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp2.topMargin = dp(4);
        col.addView(acts, alp2);
        r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        r.setTag(h);
        return r;
    }

    protected void rpBindBasic(LinearLayout r, RpH h, final JSONObject o, boolean reply) {
        final String au = o.optString("user_id", "");
        r.setPaddingRelative(dp(reply ? 44 : 16), dp(12), dp(16), dp(12));
        String nm = o.optString("author_name", "");
        h.av.removeAllViews();
        h.av.addView(rpAvatar(nm, photos.get(au), 38));
        bindAuthor(h.n, h.m, o, true);
        String c = o.optString("content", "");
        h.t.setText(mentionize(c.startsWith("::sticker::") ? c.substring(11) : c));
        mentionTouch(h.t);
        h.t.setVisibility(c.length() > 0 ? View.VISIBLE : View.GONE);
        String im = o.isNull("image_url") ? "" : o.optString("image_url", "");
        String vd = o.isNull("video_url") ? "" : o.optString("video_url", "");
        if (im.length() > 4) { h.img.setVisibility(View.VISIBLE); loadImage(im, h.img); } else { h.img.setTag(null); h.img.setVisibility(View.GONE); }
        if (vd.length() > 4) { h.vid.setVisibility(View.VISIBLE); h.vid.setTag(R_TAG, vd); } else h.vid.setVisibility(View.GONE);
    }

    protected View rpNewRowView() { return rpNewRow(); }
    protected void rpBindView(View r, JSONObject o, JSONObject post, Runnable redraw) {
        RpH h = (RpH) r.getTag();
        rpBindBasic((LinearLayout) r, h, o, false);
        rpBindActs(h, o, post, profRp, redraw, redraw);
        h.more.setVisibility(View.GONE);
    }

    protected static class RpData {
        final HashMap<Long, Integer> likes = new HashMap<Long, Integer>(), kids = new HashMap<Long, Integer>(), reps = new HashMap<Long, Integer>(), views = new HashMap<Long, Integer>();
        final Set<Long> mine = new HashSet<Long>(), repMine = new HashSet<Long>(), saveMine = new HashSet<Long>();
    }

    // جلب إعجابات/تعليقات/تمريرات/مشاهدات/حفظ لقائمة ردود (مصدر واحد: صفحة المنشور وتبويب الردود)
    protected void rpFetchData(List<JSONObject> got, RpData d) {
        final HashMap<Long, Integer> tl = d.likes, tk = d.kids, trp = d.reps, tvw = d.views;
        final Set<Long> tm = d.mine, trm = d.repMine, tsm = d.saveMine;
        try {
                            StringBuilder cids = new StringBuilder();
                            for (JSONObject o : got) {
                                if (cids.length() > 0) cids.append(",");
                                cids.append(o.optLong("id"));
                                if (!o.isNull("parent_id")) { long pp = o.optLong("parent_id"); Integer q0 = tk.get(pp); tk.put(pp, q0 == null ? 1 : q0 + 1); }
                            }
                            if (cids.length() > 0) {
                                try {
                                    JSONArray la = new JSONArray(get("comment_likes?select=comment_id,user_id&comment_id=in.(" + cids + ")&limit=5000"));
                                    for (int q = 0; q < la.length(); q++) {
                                        JSONObject lo = la.getJSONObject(q);
                                        long ci = lo.optLong("comment_id");
                                        Integer q1 = tl.get(ci); tl.put(ci, q1 == null ? 1 : q1 + 1);
                                        if (uid != null && uid.equals(lo.optString("user_id"))) tm.add(ci);
                                    }
                                } catch (Exception ignore) {}
                            }
                            if (cids.length() > 0) {
                                Set<Long> seenMine = new HashSet<Long>();
                                try {
                                    JSONArray ra = new JSONArray(get("comment_reactions?select=comment_id,user_id,kind&comment_id=in.(" + cids + ")&limit=10000"));
                                    for (int q = 0; q < ra.length(); q++) {
                                        JSONObject ro = ra.getJSONObject(q);
                                        long ci = ro.optLong("comment_id");
                                        String kd = ro.optString("kind"), ru = ro.optString("user_id");
                                        boolean me2 = uid != null && uid.equals(ru);
                                        if ("repost".equals(kd)) { Integer q1 = trp.get(ci); trp.put(ci, q1 == null ? 1 : q1 + 1); if (me2) trm.add(ci); }
                                        else if ("save".equals(kd)) { if (me2) tsm.add(ci); }
                                        else if ("view".equals(kd)) { Integer q1 = tvw.get(ci); tvw.put(ci, q1 == null ? 1 : q1 + 1); if (me2) seenMine.add(ci); }
                                    }
                                    // سجّل مشاهدتي لردود الآخرين مرة واحدة
                                    if (uid != null) {
                                        JSONArray nv = new JSONArray();
                                        for (JSONObject o : got) {
                                            long ci = o.optLong("id");
                                            if (uid.equals(o.optString("user_id")) || seenMine.contains(ci)) continue;
                                            nv.put(new JSONObject().put("comment_id", ci).put("user_id", uid).put("kind", "view"));
                                            Integer q1 = tvw.get(ci); tvw.put(ci, q1 == null ? 1 : q1 + 1);
                                        }
                                        if (nv.length() > 0) sendUrl("POST", url + "/rest/v1/comment_reactions?on_conflict=comment_id,user_id,kind", nv.toString(), "resolution=ignore-duplicates,return=minimal");
                                    }
                                } catch (Exception ignore) {}
                            }
        } catch (Exception ignore) {}
    }

    // ربط أزرار الرد (تعليق/تمرير/إعجاب/مشاهدات/حفظ/مشاركة) — مصدر واحد
    protected void rpBindActs(RpH h, final JSONObject o, final JSONObject post, final RpData cd, final Runnable redraw, final Runnable reload) {
        final HashMap<Long, Integer> cLikes = cd.likes, cKids = cd.kids, cReps = cd.reps, cViews = cd.views;
        final Set<Long> cMine = cd.mine, cRepMine = cd.repMine, cSaveMine = cd.saveMine;
        h.more.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { rpMenu(o, reload); } });
                final long cid = o.optLong("id");
                Integer kc = cKids.get(cid), lcn = cLikes.get(cid);
                boolean clk = cMine.contains(cid);
                h.acm.setText(String.valueOf(kc == null ? 0 : kc)); setIc(h.acm, 0, GOLD, false);
                h.alk.setText(String.valueOf(lcn == null ? 0 : lcn)); setIc(h.alk, 2, GOLD, clk);
                Integer rcn = cReps.get(cid), vcn = cViews.get(cid);
                boolean rpm = cRepMine.contains(cid), svm = cSaveMine.contains(cid);
                h.arp.setText(String.valueOf(rcn == null ? 0 : rcn)); setIc(h.arp, 1, rpm ? 0xFFFFE9A8 : GOLD, false);
                h.avw.setText(String.valueOf(vcn == null ? 0 : vcn)); setIc(h.avw, 3, GOLD, false);
                h.asv.setText(""); setIc(h.asv, 4, GOLD, svm);
                h.ash.setText(""); setIc(h.ash, 5, GOLD, false);
                h.arp.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
                    rpToggleReact(o, "repost", cReps, cRepMine, redraw);
                } });
                h.asv.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
                    rpToggleReact(o, "save", null, cSaveMine, redraw);
                } });
                h.acm.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openReplyComposer(post, reload, o); } });
                h.alk.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
                    rpToggleLike(o, cLikes, cMine, redraw);
                } });
                h.ash.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { shareLink(post); } });
    }

    protected final RpData profRp = new RpData();
    // تبويب الردود في البروفايل: جلب البيانات ثم نسخها للواجهة
    protected void rpProfLoad(List<JSONObject> replies) {
        final RpData nd = new RpData();
        rpFetchData(replies, nd);
        runOnUiThread(new Runnable() { @Override public void run() {
            profRp.likes.clear(); profRp.likes.putAll(nd.likes); profRp.kids.clear(); profRp.kids.putAll(nd.kids); profRp.mine.clear(); profRp.mine.addAll(nd.mine);
            profRp.reps.clear(); profRp.reps.putAll(nd.reps); profRp.views.clear(); profRp.views.putAll(nd.views); profRp.repMine.clear(); profRp.repMine.addAll(nd.repMine); profRp.saveMine.clear(); profRp.saveMine.addAll(nd.saveMine);
        } });
    }

    protected void openComments(final JSONObject post) {
        final long pid = post.optLong("id");
        final String pk = String.valueOf(pid);
        final String postUser = post.optString("user_id", "");
        final List<JSONObject> cm = new ArrayList<JSONObject>();
        final Dialog d = new Dialog(this, android.R.style.Theme_Material_NoActionBar);
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(NAVY);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets ins) {
                v.setPadding(0, ins.getSystemWindowInsetTop(), 0, ins.getSystemWindowInsetBottom());
                return ins;
            }
        });
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(8), dp(8), dp(16), dp(8));
        TextView back = tv(Color.WHITE, 30, false);
        back.setText("›");
        back.setPadding(dp(14), 0, dp(14), dp(4));
        back.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); } });
        bar.addView(back);
        TextView title = tv(GOLD, 19, true);
        title.setText(L("المنشور", "Post"));
        bar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(bar);
        View sep = new View(this);
        sep.setBackgroundColor(0x1AFFFFFF);
        box.addView(sep, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        // ----- رأس القائمة: المنشور نفسه (نفس بطاقة الرئيسية بكود واحد) -----
        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.VERTICAL);
        hdr.setPadding(0, dp(6), 0, 0);
        final View pw = makeRow();
        ((ViewGroup) pw).getChildAt(0).setOnClickListener(null);
        ((ViewGroup) pw).getChildAt(0).setClickable(false);
        hdr.addView(pw);
        // صف "اكتب ردك"
        LinearLayout hIn = new LinearLayout(this);
        hIn.setGravity(Gravity.CENTER_VERTICAL);
        hIn.setPadding(dp(16), dp(12), dp(16), dp(12));
        final FrameLayout meAv = new FrameLayout(this);
        meAv.addView(rpAvatar(uname == null ? "" : uname, uavatar != null && uavatar.startsWith("http") ? uavatar : photos.get(uid == null ? "" : uid), 38));
        hIn.addView(meAv, new LinearLayout.LayoutParams(dp(38), dp(38)));
        TextView hHint = tv(MUTED, 15, false);
        hHint.setText(L("اكتب ردّك...", "Write your reply..."));
        hHint.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        hHint.setPadding(dp(12), 0, dp(12), 0);
        hIn.addView(hHint, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView hSend = tv(NAVY, 13, true);
        hSend.setText(L("رد", "Reply"));
        hSend.setGravity(Gravity.CENTER);
        GradientDrawable hsg = new GradientDrawable(); hsg.setColor(GOLD); hsg.setCornerRadius(dp(16));
        hSend.setBackground(hsg);
        hSend.setPadding(dp(18), dp(7), dp(18), dp(7));
        hIn.addView(hSend);
        hdr.addView(hIn);
        View l4 = new View(this); l4.setBackgroundColor(0x1AFFFFFF);
        hdr.addView(l4, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        final TextView empty = tv(MUTED, 14, false);
        empty.setText("");
        empty.setPadding(dp(16), dp(12), dp(16), dp(8));
        hdr.addView(empty);

        final Runnable bindCard = new Runnable() {
            @Override public void run() {
                int[] sc = stats.get(pk);
                if (sc != null) sc[1] = Math.max(sc[1], cm.size());
                bindPost(pw, post);
            }
        };
        bindCard.run();
        cardRefresh = bindCard;
        final Runnable[] toComposer = new Runnable[1];
        final Runnable[] reloadRef = new Runnable[1];
        View.OnClickListener open = new View.OnClickListener() { @Override public void onClick(View v) { toComposer[0].run(); } };
        ((Wrap) pw).h.cm.setOnClickListener(open); hIn.setOnClickListener(open); hSend.setOnClickListener(open);

        ListView lv = new ListView(this);
        lv.setDivider(null);
        lv.setSelector(new ColorDrawable(Color.TRANSPARENT));
        lv.addHeaderView(hdr, null, false);
        final boolean[] cmAds = { false };
        final HashMap<Integer, View> cmAdViews = new HashMap<Integer, View>();
        final RpData cd = new RpData();
        final HashMap<Long, Integer> cLikes = cd.likes, cKids = cd.kids;
        final Set<Long> cMine = cd.mine;
        final HashMap<Long, Integer> cReps = cd.reps, cViews = cd.views;
        final Set<Long> cRepMine = cd.repMine, cSaveMine = cd.saveMine;
        final BaseAdapter ca = new BaseAdapter() {
            // إعلان أصلي بعد الرد الثالث ثم كل 8 ردود (لغير المشترك)
            private boolean isAd(int p) { return cmAds[0] && p >= 3 && (p - 3) % 9 == 0; }
            private int idx(int p) { return cmAds[0] && p >= 3 ? p - ((p - 3) / 9 + 1) : p; }
            @Override public int getCount() { int n = cm.size(); return cmAds[0] && n >= 3 ? n + 1 + (n - 3) / 8 : n; }
            @Override public Object getItem(int i) { return isAd(i) ? null : cm.get(idx(i)); }
            @Override public long getItemId(int i) { return i; }
            @Override public int getItemViewType(int i) { return isAd(i) ? -1 : 0; }
            @Override public View getView(int i, View cv, ViewGroup p) {
                if (isAd(i)) {
                    View av = cmAdViews.get(i);
                    if (av == null) { av = adNativeView(); cmAdViews.put(i, av); }
                    return av;
                }
                i = idx(i);
                LinearLayout r;
                RpH h;
                if (cv == null) {
                    cv = rpNewRow();
                }
                r = (LinearLayout) cv;
                h = (RpH) r.getTag();
                final JSONObject o = cm.get(i);
                boolean reply = !o.isNull("parent_id");
                final String au = o.optString("user_id", "");
                rpBindBasic(r, h, o, reply);
                View.OnClickListener pr = new View.OnClickListener() { @Override public void onClick(View v) { if (au.length() > 0) openProfileOf(au); } };
                h.av.setOnClickListener(pr); h.n.setOnClickListener(pr);
                h.more.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { rpMenu(o, reloadRef[0]); } });
                rpBindActs(h, o, post, cd, new Runnable() { @Override public void run() { notifyDataSetChanged(); } }, new Runnable() { @Override public void run() { if (reloadRef[0] != null) reloadRef[0].run(); } });
                return cv;
            }
        };
        lv.setAdapter(ca);
        if (uid != null) fetchTier(new TierCb() { @Override public void on(int tier) {
            if (tier < 1) { cmAds[0] = true; ca.notifyDataSetChanged(); }
        } });
        d.setOnDismissListener(new DialogInterface.OnDismissListener() { @Override public void onDismiss(DialogInterface x) { adNativeDestroy(); cardRefresh = null; } });
        box.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        final Runnable reload = new Runnable() {
            @Override public void run() {
                pool.execute(new Runnable() {
                    @Override public void run() {
                        String err = null;
                        final List<JSONObject> got = new ArrayList<JSONObject>();
                        final RpData nd = new RpData();
                        final HashMap<Long, Integer> tl = nd.likes, tk = nd.kids;
                        final Set<Long> tm = nd.mine;
                        final HashMap<Long, Integer> trp = nd.reps, tvw = nd.views;
                        final Set<Long> trm = nd.repMine, tsm = nd.saveMine;
                        try {
                            JSONArray a = new JSONArray(get("post_comments?select=id,parent_id,user_id,author_name,content,created_at,hidden,image_url,video_url,video_path&post_id=eq." + pid + "&order=created_at.asc&limit=200"));
                            StringBuilder need = new StringBuilder();
                            Set<String> seen = new HashSet<String>();
                            if (postUser.length() > 0 && !unames.containsKey(postUser)) { need.append(postUser); seen.add(postUser); }
                            for (int k = 0; k < a.length(); k++) {
                                JSONObject o = a.getJSONObject(k);
                                if (o.optBoolean("hidden", false)) continue;
                                got.add(o);
                                String au = o.optString("user_id", "");
                                if (au.length() > 0 && !unames.containsKey(au) && !photos.containsKey(au) && seen.add(au)) { if (need.length() > 0) need.append(","); need.append(au); }
                            }
                            { Set<String> tu = new HashSet<String>(); tu.add(postUser); for (JSONObject o2 : got) tu.add(o2.optString("user_id", "")); loadTiers(tu); }
                            rpFetchData(got, nd);
                            if (need.length() > 0) {
                                try {
                                    JSONArray pa = new JSONArray(get("public_profiles?select=user_id,photo_url,username,nickname&user_id=in.(" + need + ")"));
                                    for (int q = 0; q < pa.length(); q++) {
                                        JSONObject po = pa.getJSONObject(q);
                                        String ph = po.isNull("photo_url") ? "" : po.optString("photo_url", "");
                                        String un9 = po.isNull("username") ? "" : po.optString("username", "");
                                        if (un9.length() > 0) unames.put(po.optString("user_id"), un9);
                                        { String nk9 = po.isNull("nickname") ? "" : po.optString("nickname", ""); if (nk9.length() > 0) nicks.put(po.optString("user_id"), nk9); }
                                        if (isImg(ph)) photos.put(po.optString("user_id"), ph);
                                    }
                                } catch (Exception ignore) {}
                            }
                        } catch (Exception e) { err = String.valueOf(e.getMessage()); }
                        final String fe = err;
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                if (fe != null) { empty.setText(L("تعذّر التحميل: ", "Could not load: ") + fe); return; }
                                cm.clear();
                                cm.addAll(got);
                                cLikes.clear(); cLikes.putAll(tl); cKids.clear(); cKids.putAll(tk); cMine.clear(); cMine.addAll(tm);
                                cReps.clear(); cReps.putAll(trp); cViews.clear(); cViews.putAll(tvw); cRepMine.clear(); cRepMine.addAll(trm); cSaveMine.clear(); cSaveMine.addAll(tsm);
                                ca.notifyDataSetChanged();
                                empty.setText(got.isEmpty() ? L("لا توجد ردود بعد. كن أول من يرد!", "No replies yet. Be the first!") : "");
                                empty.setVisibility(got.isEmpty() ? View.VISIBLE : View.GONE);
                                int[] s = stats.get(pk);
                                if (s != null) { s[1] = got.size(); refreshUi(); }
                                bindCard.run();
                            }
                        });
                    }
                });
            }
        };
        reloadRef[0] = reload;
        toComposer[0] = new Runnable() { @Override public void run() { openReplyComposer(post, reload); } };
        d.setContentView(box);
        d.show();
        reload.run();
    }

    protected void rpMenu(final JSONObject o, final Runnable reload) {
        final String id = String.valueOf(o.optLong("id"));
        final boolean mine = uid != null && uid.equals(o.optString("user_id", ""));
        final boolean adm = isAdmin() && !mine;
        String[] labels = mine ? new String[] { L("حذف الرد", "Delete reply") } : adm ? new String[] { L("إبلاغ", "Report"), "حذف الرد (أدمن)", "حظر المستخدم (أدمن)" } : new String[] { L("إبلاغ", "Report") };
        new AlertDialog.Builder(this).setItems(labels, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface dd, int w) {
                if (adm && w == 2) { pickBan(o.optString("user_id", ""), o.optString("author_name", "هذا المستخدم")); return; }
                if (adm && w == 1) {
                    new AlertDialog.Builder(Home.this).setMessage("حذف هذا الرد نهائيًا (أدمن)؟")
                        .setPositiveButton("حذف", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d3, int w3) {
                                pool.execute(new Runnable() { @Override public void run() {
                                    String err = null;
                                    try { rpc("admin_delete_comment", new JSONObject().put("p_comment_id", Long.parseLong(id)).toString()); }
                                    catch (Exception e) { err = String.valueOf(e.getMessage()); }
                                    final String fe = err;
                                    runOnUiThread(new Runnable() { @Override public void run() {
                                        if (fe != null) toast("تعذّر الحذف: " + fe);
                                        else { toast("تم حذف الرد"); if (reload != null) reload.run(); }
                                    } });
                                } });
                            }
                        }).setNegativeButton("إلغاء", null).show();
                    return;
                }
                if (!mine) { openReport("comment", id, o); return; }
                new AlertDialog.Builder(Home.this).setMessage(L("حذف هذا الرد نهائياً؟", "Delete this reply permanently?"))
                    .setPositiveButton(L("حذف", "Delete"), new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d2, int w2) {
                            pool.execute(new Runnable() {
                                @Override public void run() {
                                    String err = null;
                                    try {
                                        send("DELETE", "post_comments?id=eq." + id + "&user_id=eq." + uid, null);
                                        String vp = o.isNull("video_path") ? "" : o.optString("video_path", "");
                                        if (vp.length() > 0) cmRemove("post-videos", vp);
                                        String ik = r2KeyFromUrl(o.isNull("image_url") ? "" : o.optString("image_url", ""));
                                        if (ik != null) r2Delete(ik);
                                    } catch (Exception e) { err = String.valueOf(e.getMessage()); }
                                    final String fe = err;
                                    runOnUiThread(new Runnable() { @Override public void run() {
                                        if (fe != null) toast(L("تعذّر الحذف", "Could not delete"));
                                        else { toast(L("تم حذف الرد", "Reply deleted")); if (reload != null) reload.run(); }
                                    } });
                                }
                            });
                        }
                    }).setNegativeButton(L("إلغاء", "Cancel"), null).show();
            }
        }).show();
    }

    protected void rpToggleLike(final JSONObject o, final HashMap<Long, Integer> cl, final Set<Long> mine, final Runnable redraw) {
        if (uid == null) return;
        final long cid = o.optLong("id");
        final boolean was = mine.contains(cid);
        Integer n0 = cl.get(cid);
        int n = n0 == null ? 0 : n0;
        if (was) { mine.remove(cid); cl.put(cid, Math.max(0, n - 1)); } else { mine.add(cid); cl.put(cid, n + 1); }
        redraw.run();
        pool.execute(new Runnable() {
            @Override public void run() {
                boolean fail = false;
                try {
                    if (was) send("DELETE", "comment_likes?comment_id=eq." + cid + "&user_id=eq." + uid, null);
                    else send("POST", "comment_likes", new JSONObject().put("comment_id", cid).put("user_id", uid).toString());
                } catch (Exception e) { fail = !String.valueOf(e.getMessage()).contains("23505"); }
                if (fail) runOnUiThread(new Runnable() { @Override public void run() {
                    Integer c0 = cl.get(cid); int c = c0 == null ? 0 : c0;
                    if (was) { mine.add(cid); cl.put(cid, c + 1); } else { mine.remove(cid); cl.put(cid, Math.max(0, c - 1)); }
                    redraw.run();
                    toast(L("تعذّر الحفظ، حاول لاحقاً", "Could not save, try again"));
                } });
            }
        });
    }

    protected void rpToggleReact(final JSONObject o, final String kind, final HashMap<Long, Integer> cnt, final Set<Long> mine, final Runnable redraw) {
        if (uid == null) return;
        final long cid = o.optLong("id");
        final boolean was = mine.contains(cid);
        if (was) mine.remove(cid); else mine.add(cid);
        if (cnt != null) { Integer n0 = cnt.get(cid); int n = n0 == null ? 0 : n0; cnt.put(cid, was ? Math.max(0, n - 1) : n + 1); }
        redraw.run();
        pool.execute(new Runnable() {
            @Override public void run() {
                boolean fail = false;
                try {
                    if (was) send("DELETE", "comment_reactions?comment_id=eq." + cid + "&user_id=eq." + uid + "&kind=eq." + kind, null);
                    else send("POST", "comment_reactions", new JSONObject().put("comment_id", cid).put("user_id", uid).put("kind", kind).toString());
                } catch (Exception e) { fail = !String.valueOf(e.getMessage()).contains("23505"); }
                if (fail) runOnUiThread(new Runnable() { @Override public void run() {
                    if (was) mine.add(cid); else mine.remove(cid);
                    if (cnt != null) { Integer c0 = cnt.get(cid); int c = c0 == null ? 0 : c0; cnt.put(cid, was ? c + 1 : Math.max(0, c - 1)); }
                    redraw.run();
                    toast(L("تعذّر الحفظ، حاول لاحقاً", "Could not save, try again"));
                } });
            }
        });
    }

    // ---------------- شاشة كتابة الرد ----------------
    @Override protected void onActivityResult(int code, int res, Intent data) {
        super.onActivityResult(code, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        if (code == RP_IMG) rpHandleImage(data.getData());
        else if (code == RP_VID) rpHandleVideo(data.getData());
    }

    protected void rpHandleImage(final android.net.Uri u) {
        pool.execute(new Runnable() {
            @Override public void run() {
                Bitmap b = null;
                try {
                    BitmapFactory.Options o = new BitmapFactory.Options();
                    o.inJustDecodeBounds = true;
                    InputStream in = getContentResolver().openInputStream(u);
                    BitmapFactory.decodeStream(in, null, o);
                    in.close();
                    int s = 1;
                    while (Math.max(o.outWidth, o.outHeight) / s > 1800) s *= 2;
                    o = new BitmapFactory.Options();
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
                    rpImage = fb; rpVideoUri = null; rpVideoName = null;
                    if (rpOnMedia != null) rpOnMedia.run();
                } });
            }
        });
    }

    protected void rpHandleVideo(final android.net.Uri u) {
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
                    else if (size > RP_VID_MAX) err = L("حجم الفيديو يتجاوز 100 ميغابايت.", "Video is larger than 100 MB.");
                    else {
                        android.media.MediaMetadataRetriever mr = new android.media.MediaMetadataRetriever();
                        mr.setDataSource(Home.this, u);
                        String dur = mr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION);
                        mr.release();
                        if (dur != null && Long.parseLong(dur) > RP_VID_SECS * 1000) err = L("مدة الفيديو تتجاوز 60 ثانية.", "Video is longer than 60 seconds.");
                    }
                } catch (Exception e) { err = L("تعذّر قراءة الفيديو.", "Could not read the video."); }
                final String fe = err, fn = name;
                runOnUiThread(new Runnable() { @Override public void run() {
                    if (fe != null) { toast(fe); return; }
                    rpVideoUri = u; rpVideoName = fn; rpImage = null;
                    if (rpOnMedia != null) rpOnMedia.run();
                } });
            }
        });
    }

    // camera=false: إرفاق من المعرض، camera=true: الكاميرا
    protected void rpPickMedia(final boolean camera, int tier) {
        if (tier < 2) {
            toast(L("📎 الصور والفيديو في الردود للمشتركين (الباقة المميّزة 1.99$ فما فوق)", "📎 Image and video replies need the Plus plan or higher"));
            openSubscriptions();
            return;
        }
        MediaCb cb = new MediaCb() { @Override public void picked(android.net.Uri u, boolean video) { if (video) rpHandleVideo(u); else rpHandleImage(u); } };
        if (camera) mediaCameraShow(cb); else mediaAttachShow(cb);
    }

    protected void openReplyComposer(JSONObject post, Runnable onSent) { openReplyComposer(post, onSent, null); }

    protected void openReplyComposer(final JSONObject post, final Runnable onSent, final JSONObject parent) {
        if (uid == null) { toast(L("سجّل الدخول أولاً", "Please sign in first")); return; }
        final JSONObject src = parent != null ? parent : post;
        final String pk = String.valueOf(post.optLong("id"));
        final String pUser = src.optString("user_id", "");
        rpImage = null; rpVideoUri = null; rpVideoName = null;
        final Dialog d = sheetDialog(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(NAVY);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        final int[] tier = { 0 };
        fetchTier(new TierCb() { @Override public void on(int t) { tier[0] = t; } });

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(8), statusH() + dp(8), dp(16), dp(8));
        TextView close = tv(Color.WHITE, 22, false);
        close.setText("✕");
        close.setPadding(dp(12), dp(4), dp(12), dp(4));
        close.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { d.dismiss(); } });
        top.addView(close);
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        final TextView btn = tv(NAVY, 15, true);
        btn.setText(L("رد", "Reply"));
        btn.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable(); bg.setColor(GOLD); bg.setCornerRadius(dp(20));
        btn.setBackground(bg);
        btn.setPadding(dp(26), dp(8), dp(26), dp(8));
        top.addView(btn);
        root.addView(top);

        ScrollView sv = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(6), dp(16), dp(16));
        // المنشور الأصلي مع الخط العمودي
        LinearLayout orig = new LinearLayout(this);
        LinearLayout leftCol = new LinearLayout(this);
        leftCol.setOrientation(LinearLayout.VERTICAL);
        leftCol.setGravity(Gravity.CENTER_HORIZONTAL);
        String on = src.optString("author_name", "");
        leftCol.addView(rpAvatar(on, photos.get(pUser), 44), new LinearLayout.LayoutParams(dp(44), dp(44)));
        View vline = new View(this);
        vline.setBackgroundColor(0xFF2A3258);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(dp(3), 0, 1f);
        vlp.topMargin = dp(6);
        leftCol.addView(vline, vlp);
        orig.addView(leftCol, new LinearLayout.LayoutParams(dp(44), ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout oc = new LinearLayout(this);
        oc.setOrientation(LinearLayout.VERTICAL);
        oc.setPadding(dp(10), 0, 0, dp(14));
        String oun = unames.get(pUser);
        TextView onm = tv(Color.WHITE, 15, true);
        onm.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        onm.setText(on + (oun != null ? "  @" + oun : "") + "  · " + ago(src.optString("created_at", "")));
        oc.addView(onm);
        String ot = src.optString("content", "");
        boolean hasM = (!src.isNull("image_url") && src.optString("image_url", "").length() > 4) || (!src.isNull("video_url") && src.optString("video_url", "").length() > 4);
        TextView otx = tv(0xFFE6E9FF, 15, false);
        otx.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        otx.setMaxLines(5);
        otx.setEllipsize(android.text.TextUtils.TruncateAt.END);
        otx.setText(ot + (hasM ? (ot.length() > 0 ? "  " : "") + (!src.isNull("video_url") && src.optString("video_url", "").length() > 4 ? "🎬" : "🖼") : ""));
        otx.setPadding(0, dp(4), 0, 0);
        oc.addView(otx);
        orig.addView(oc, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(orig);
        TextView to = tv(MUTED, 14, false);
        to.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        to.setText(L("رداً على ", "Replying to ") + (oun != null ? "@" + oun : on));
        to.setPadding(dp(54), 0, 0, dp(6));
        body.addView(to);
        LinearLayout me = new LinearLayout(this);
        me.addView(rpAvatar(uname == null ? "" : uname, uavatar != null && uavatar.startsWith("http") ? uavatar : photos.get(uid), 44), new LinearLayout.LayoutParams(dp(44), dp(44)));
        final EditText et = new EditText(this);
        et.setHint(L("انشر ردّك", "Post your reply"));
        et.setHintTextColor(0xFF6B76B0);
        et.setTextColor(Color.WHITE);
        et.setTextSize(18);
        et.setBackground(null);
        et.setGravity(Gravity.TOP | Gravity.START);
        et.setMinLines(3);
        et.setFilters(new android.text.InputFilter[] { new android.text.InputFilter.LengthFilter(500) });
        et.setPadding(dp(10), dp(6), 0, dp(6));
        me.addView(et, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        body.addView(me);
        final LinearLayout rpMention = mentionBox();
        LinearLayout.LayoutParams rml = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rml.setMargins(dp(54), dp(4), 0, dp(4));
        body.addView(rpMention, rml);
        mentionAttach(et, rpMention);
        final FrameLayout prev = new FrameLayout(this);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.setMargins(dp(54), dp(8), 0, 0);
        body.addView(prev, plp);
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // شريط الأدوات
        LinearLayout tb = new LinearLayout(this);
        tb.setGravity(Gravity.CENTER_VERTICAL);
        tb.setPadding(dp(16), dp(8), dp(16), dp(8));
        View tl = new View(this); tl.setBackgroundColor(0x1AFFFFFF);
        root.addView(tl, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        ImageView bi = mpIconBtn(30);
        bi.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { rpPickMedia(false, tier[0]); } });
        ImageView bv = mpIconBtn(31);
        bv.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { rpPickMedia(true, tier[0]); } });
        LinearLayout.LayoutParams bvl = new LinearLayout.LayoutParams(dp(46), dp(46));
        bvl.setMargins(dp(10), 0, dp(10), 0);
        tb.addView(bi); tb.addView(bv, bvl);
        tb.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        final TextView cnt = tv(MUTED, 13, false);
        cnt.setText("‎0 / 500");
        tb.addView(cnt);
        root.addView(tb);
        et.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable ed) { cnt.setText("‎" + ed.length() + " / 500"); }
        });

        rpOnMedia = new Runnable() {
            @Override public void run() {
                prev.removeAllViews();
                if (rpImage == null && rpVideoUri == null) return;
                if (rpImage != null) {
                    ImageView iv = new ImageView(Home.this);
                    iv.setImageBitmap(rpImage);
                    iv.setAdjustViewBounds(true);
                    iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    prev.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                } else {
                    TextView vt = tv(Color.WHITE, 14, true);
                    vt.setText("🎬 " + rpVideoName);
                    vt.setPadding(dp(14), dp(18), dp(14), dp(18));
                    GradientDrawable vg = new GradientDrawable(); vg.setColor(CARD); vg.setCornerRadius(dp(12)); vg.setStroke(dp(1), 0x33FFFFFF);
                    vt.setBackground(vg);
                    prev.addView(vt, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                }
                TextView x = tv(Color.WHITE, 16, true);
                x.setText("✕");
                x.setGravity(Gravity.CENTER);
                x.setBackground(oval(0xAA000000, 0));
                x.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { rpImage = null; rpVideoUri = null; rpVideoName = null; rpOnMedia.run(); } });
                FrameLayout.LayoutParams xp = new FrameLayout.LayoutParams(dp(30), dp(30), Gravity.TOP | Gravity.END);
                xp.setMargins(dp(6), dp(6), dp(6), dp(6));
                prev.addView(x, xp);
            }
        };
        d.setOnDismissListener(new DialogInterface.OnDismissListener() { @Override public void onDismiss(DialogInterface x) { rpOnMedia = null; rpImage = null; rpVideoUri = null; } });

        final boolean[] busy = { false };
        btn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (busy[0]) return;
                final String txt = et.getText().toString().trim();
                final Bitmap img = rpImage;
                final android.net.Uri vid = rpVideoUri;
                if (txt.length() == 0 && img == null && vid == null) { toast(L("اكتب ردّك أو أضف صورة أو فيديو", "Write a reply or add an image or video")); return; }
                busy[0] = true;
                btn.setAlpha(0.6f);
                pool.execute(new Runnable() {
                    @Override public void run() {
                        String err = null, imgPath = null, vidPath = null, imgUrl = null, vidUrl = null;
                        try {
                            if (vid != null) {
                                Exception last = null;
                                for (int at = 1; at <= 3; at++) {
                                    try {
                                        JSONObject sg = r2UploadVideo(vid, new R2Progress() { @Override public void on(final int pct, double mb) {
                                            runOnUiThread(new Runnable() { @Override public void run() { btn.setText("\u200e" + pct + "%"); } });
                                        } });
                                        vidPath = sg.getString("key"); vidUrl = sg.getString("publicUrl");
                                        last = null; break; }
                                    catch (Exception e) {
                                        String m = String.valueOf(e.getMessage());
                                        if (m.matches("(?s).*(already exists|duplicate|409).*")) { last = null; break; }
                                        last = e;
                                        if (at < 3) Thread.sleep(1500L * at);
                                    }
                                }
                                if (last != null) throw new Exception(L("فشل رفع الفيديو: ", "Video upload failed: ") + last.getMessage());
                            }
                            if (img != null) {
                                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                                img.compress(Bitmap.CompressFormat.JPEG, 75, bo);
                                JSONObject si = r2UploadBytes(bo.toByteArray(), "image", "image/jpeg");
                                imgPath = si.getString("key"); imgUrl = si.getString("publicUrl");
                            }
                            JSONObject b = new JSONObject();
                            b.put("post_id", post.optLong("id"));
                            b.put("user_id", uid);
                            b.put("author_name", uname == null ? "" : uname);
                            b.put("author_avatar", uavatar == null ? "" : uavatar);
                            b.put("content", txt);
                            if (parent != null) b.put("parent_id", parent.optLong("id"));
                            if (imgUrl != null) b.put("image_url", imgUrl);
                            if (vidUrl != null) { b.put("video_url", vidUrl); b.put("video_path", vidPath); }
                            try { send("POST", "post_comments", b.toString()); }
                            catch (Exception e) {
                                if (vidPath != null) cmRemove("post-videos", vidPath);
                                if (imgPath != null) cmRemove("post-images", imgPath);
                                throw e;
                            }
                            queueNotify("comment", pUser, pk, txt.length() > 0 ? txt : (vid != null ? "🎬" : "🖼"), null);
                        } catch (Exception e) { err = String.valueOf(e.getMessage()); }
                        final String fe = err;
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                busy[0] = false;
                                btn.setAlpha(1f);
                                btn.setText(L("رد", "Reply"));
                                if (fe != null) {
                                    if (fe.contains("premium_required")) { toast(L("هذه الميزة للمشتركين فقط", "Subscribers only")); openSubscriptions(); }
                                    else if (fe.contains("video_daily_limit")) toast(L("وصلت إلى الحد اليومي للفيديو. رقِّ باقتك لزيادة الحد.", "You reached today's video limit. Upgrade your plan to raise it."));
                                    else toast(L("تعذّر الإرسال", "Could not send"));
                                    return;
                                }
                                d.dismiss();
                                toast(L("تم نشر ردّك", "Reply posted"));
                                if (onSent != null) onSent.run();
                            }
                        });
                    }
                });
            }
        });
        keyboardLift(d, root);
        d.setContentView(root);
        d.show();
        et.requestFocus();
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }

    // ---------------- تحميل الصفحات ----------------
    protected void loadBalance() {
        if (uid == null) return;
        pool.execute(new Runnable() {
            @Override public void run() {
                try {
                    JSONArray a = new JSONArray(get("users?select=points&user_id=eq." + uid));
                    if (a.length() > 0) {
                        final long p = a.getJSONObject(0).optLong("points", 0);
                        runOnUiThread(new Runnable() {
                            @Override public void run() { setBalanceText(p); }
                        });
                    }
                } catch (Exception ignore) {}
            }
        });
    }

    protected LinearLayout newPill;
    protected ListView feedLv;
    protected long feedMaxId = 0;
    protected final Runnable newPoll = new Runnable() {
        @Override public void run() {
            pool.execute(new Runnable() { @Override public void run() { pollNewPosts(); } });
            timerH.postDelayed(this, 30000);
        }
    };

    // زر الرئيسية أو شارة "منشورات جديدة": اصعد للأعلى وحدّث الصفحة
    protected void onHomeTap() {
        if (newPill != null) newPill.setVisibility(View.GONE);
        if (feedLv != null) feedLv.setSelection(0);
        refresh();
    }

    protected void pollNewPosts() {
        if (feedMaxId <= 0 || uid == null) return;
        try {
            JSONArray a = new JSONArray(get("posts?select=id,user_id,author_name&id=gt." + feedMaxId + "&order=id.desc&limit=30"));
            final List<String[]> au = new ArrayList<String[]>();
            Set<String> seen = new HashSet<String>();
            int n = 0;
            for (int i = 0; i < a.length(); i++) {
                JSONObject p = a.getJSONObject(i);
                String u = p.optString("user_id", "");
                if (u.equals(uid) || muteSet.contains(u) || blockSet.contains(u) || hiddenSet.contains(String.valueOf(p.optLong("id")))) continue;
                n++;
                if (au.size() < 3 && seen.add(u)) au.add(new String[] { u, p.optString("author_name", "") });
            }
            if (n == 0) return;
            StringBuilder need = new StringBuilder();
            for (String[] x : au) if (!photos.containsKey(x[0])) { if (need.length() > 0) need.append(","); need.append(x[0]); }
            if (need.length() > 0) {
                try {
                    JSONArray pa = new JSONArray(get("public_profiles?select=user_id,photo_url&user_id=in.(" + need + ")"));
                    for (int q = 0; q < pa.length(); q++) {
                        JSONObject po = pa.getJSONObject(q);
                        String ph = po.isNull("photo_url") ? "" : po.optString("photo_url", "");
                        if (isImg(ph)) photos.put(po.optString("user_id"), ph);
                    }
                } catch (Exception ignore) {}
            }
            runOnUiThread(new Runnable() { @Override public void run() { showNewPill(au); } });
        } catch (Exception ignore) {}
    }

    protected void showNewPill(List<String[]> au) {
        if (newPill == null) return;
        newPill.removeAllViews();
        for (int i = 0; i < au.size(); i++) {
            View av = miniAv(au.get(i)[0], au.get(i)[1], 26);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(26), dp(26));
            if (i > 0) lp.setMarginStart(-dp(8));
            newPill.addView(av, lp);
        }
        TextView t = tv(NAVY, 14, true);
        t.setText("↑ " + L("منشورات جديدة", "New posts"));
        t.setPadding(dp(8), 0, 0, 0);
        newPill.addView(t);
        newPill.setVisibility(View.VISIBLE);
    }

    protected View miniAv(String u, String name, int sz) {
        FrameLayout f = new FrameLayout(this);
        TextView t = tv(Color.WHITE, 11, true);
        t.setGravity(Gravity.CENTER);
        t.setText(name != null && name.length() > 0 ? name.substring(0, 1).toUpperCase() : "?");
        t.setBackground(oval(0xFF1B2A63, GOLD));
        f.addView(t, new FrameLayout.LayoutParams(dp(sz), dp(sz)));
        ImageView iv = circImg(sz);
        String ph = photos.get(u);
        if (ph != null && isImg(ph)) { loadImage(ph, iv); f.addView(iv, new FrameLayout.LayoutParams(dp(sz), dp(sz))); }
        return f;
    }

    // بعد تجديد الجلسة: أعد تحميل الرئيسية (قد يكون التحميل الأول جرى بتوكن منتهٍ)
    protected void feedRetryRefresh(final int n) {
        if (!loading) { refresh(); return; }
        if (n < 6) timerH.postDelayed(new Runnable() { @Override public void run() { feedRetryRefresh(n + 1); } }, 700);
    }

    protected void refresh() {
        if (loading) return;
        if (newPill != null) newPill.setVisibility(View.GONE);
        // لا نفرّغ القائمة: تبقى المنشورات والأرقام ظاهرة حتى تصل الصفحة الجديدة فتحل محلها بسلاسة
        feedFromCache = (items == homeItems) && !items.isEmpty();
        if (!feedFromCache) { items.clear(); stats.clear(); }
        offset = 0;
        endReached = false;
        refreshUi();
        status.setText("");
        t0 = System.currentTimeMillis();
        loadBalance();
        loadPage();
        checkMyBan();
        loadAdult();
        stLoad();
    }

    // ===== حفظ آخر صفحة رئيسية وعرضها فورًا عند فتح التطبيق (مثل المنصات الكبرى) =====
    protected boolean feedFromCache = false;
    protected LinearLayout feedSk = null;
    protected android.animation.ObjectAnimator feedSkAnim = null;

    protected void feedSnapSave(List<JSONObject> got) {
        try {
            if (uid == null) return;
            JSONObject o = new JSONObject();
            o.put("uid", uid);
            JSONArray pa = new JSONArray();
            JSONObject st = new JSONObject(), ph = new JSONObject(), un = new JSONObject(), nk = new JSONObject();
            JSONArray lk = new JSONArray(), rp = new JSONArray(), sv = new JSONArray();
            for (JSONObject p : got) {
                pa.put(p);
                String k = String.valueOf(p.optLong("id"));
                int[] s = stats.get(k);
                if (s != null) st.put(k, new JSONArray().put(s[0]).put(s[1]).put(s[2]).put(s[3]));
                String au = p.optString("user_id", "");
                String pu = photos.get(au);
                if (pu != null && !pu.startsWith("data:")) ph.put(au, pu);
                if (unames.get(au) != null) un.put(au, unames.get(au));
                if (nicks.get(au) != null) nk.put(au, nicks.get(au));
                if (liked.contains(k)) lk.put(k);
                if (reposted.contains(k)) rp.put(k);
                if (saved.contains(k)) sv.put(k);
            }
            o.put("posts", pa); o.put("stats", st); o.put("photos", ph); o.put("unames", un); o.put("nicks", nk);
            o.put("liked", lk); o.put("reposted", rp); o.put("saved", sv);
            getSharedPreferences("zn_feed", MODE_PRIVATE).edit().putString("snap", o.toString()).apply();
        } catch (Exception ignore) {}
    }

    protected boolean feedSnapLoad() {
        try {
            if (uid == null) return false;
            String s = getSharedPreferences("zn_feed", MODE_PRIVATE).getString("snap", "");
            if (s.length() == 0) return false;
            JSONObject o = new JSONObject(s);
            if (!uid.equals(o.optString("uid", ""))) return false;
            JSONArray pa = o.optJSONArray("posts");
            if (pa == null || pa.length() == 0) return false;
            JSONObject st = o.optJSONObject("stats"), ph = o.optJSONObject("photos"), un = o.optJSONObject("unames"), nk = o.optJSONObject("nicks");
            for (int i = 0; i < pa.length(); i++) {
                JSONObject p = pa.getJSONObject(i);
                String k = String.valueOf(p.optLong("id"));
                homeItems.add(p);
                feedMaxId = Math.max(feedMaxId, p.optLong("id"));
                JSONArray sa = st == null ? null : st.optJSONArray(k);
                stats.put(k, sa == null || sa.length() < 4 ? new int[] { 0, 0, 0, 0 } : new int[] { sa.optInt(0), sa.optInt(1), sa.optInt(2), sa.optInt(3) });
                String au = p.optString("user_id", "");
                if (ph != null && ph.optString(au, "").length() > 0) photos.put(au, ph.optString(au));
                if (un != null && un.optString(au, "").length() > 0) unames.put(au, un.optString(au));
                if (nk != null && nk.optString(au, "").length() > 0) nicks.put(au, nk.optString(au));
            }
            JSONArray a1 = o.optJSONArray("liked"), a2 = o.optJSONArray("reposted"), a3 = o.optJSONArray("saved");
            if (a1 != null) for (int i = 0; i < a1.length(); i++) liked.add(a1.optString(i));
            if (a2 != null) for (int i = 0; i < a2.length(); i++) reposted.add(a2.optString(i));
            if (a3 != null) for (int i = 0; i < a3.length(); i++) saved.add(a3.optString(i));
            return true;
        } catch (Exception e) { return false; }
    }

    // هيكل رمادي يظهر أول مرة فقط (قبل وصول المنشورات) بدل الشاشة الفارغة
    protected LinearLayout feedSkBuild() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(10), dp(16), 0);
        for (int i = 0; i < 3; i++) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(0, dp(10), 0, dp(14));
            LinearLayout hd = new LinearLayout(this);
            hd.setGravity(Gravity.CENTER_VERTICAL);
            View av = new View(this); av.setBackground(oval(0x22FFFFFF, 0x00000000));
            hd.addView(av, new LinearLayout.LayoutParams(dp(44), dp(44)));
            LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
            View b1 = new View(this); b1.setBackground(rbg(0x22FFFFFF, 0x00000000, 6));
            View b2 = new View(this); b2.setBackground(rbg(0x1AFFFFFF, 0x00000000, 5));
            LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(dp(140), dp(14)); l1.setMargins(dp(10), 0, dp(10), dp(6));
            LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(dp(90), dp(10)); l2.setMargins(dp(10), 0, dp(10), 0);
            col.addView(b1, l1); col.addView(b2, l2);
            hd.addView(col);
            card.addView(hd);
            View t1 = new View(this); t1.setBackground(rbg(0x1FFFFFFF, 0x00000000, 6));
            LinearLayout.LayoutParams l3 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(12)); l3.setMargins(0, dp(14), dp(40), dp(8));
            card.addView(t1, l3);
            View m = new View(this); m.setBackground(rbg(0x1AFFFFFF, 0x00000000, 14));
            LinearLayout.LayoutParams l4 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(i == 0 ? 170 : 110)); l4.setMargins(0, dp(6), 0, 0);
            card.addView(m, l4);
            box.addView(card);
        }
        return box;
    }

    protected void feedSkHide() {
        if (feedSk != null) {
            try { if (feedSkAnim != null) feedSkAnim.cancel(); } catch (Exception ignore) {}
            feedSk.setVisibility(View.GONE);
        }
    }

    protected void loadPage() {
        if (loading || endReached) return;
        loading = true;
        final boolean first = offset == 0;
        new Thread(new Runnable() {
            @Override public void run() {
                String err = null;
                final List<JSONObject> got = new ArrayList<JSONObject>();
                try {
                    if (!metaLoaded && uid != null) {
                        metaLoaded = true;
                        pool.execute(new Runnable() { // تجهيز أول فيديوهين مسبقًا ليفتح تبويب الفيديو فورًا
                            @Override public void run() {
                                try {
                                    JSONArray wv = new JSONArray(get("posts?select=video_url&video_url=not.is.null&order=created_at.desc&limit=2"));
                                    for (int q = 0; q < wv.length(); q++) {
                                        String wu = wv.getJSONObject(q).optString("video_url", "");
                                        if (wu.length() > 4) vFetch(wu);
                                    }
                                } catch (Exception ignore) {}
                            }
                        });
                        try {
                            JSONArray x = new JSONArray(get("user_follows?select=following_id&follower_id=eq." + uid + "&limit=1000"));
                            for (int q = 0; q < x.length(); q++) followSet.add(x.getJSONObject(q).optString("following_id"));
                        } catch (Exception ignore) {}
                        try {
                            JSONArray x = new JSONArray(get("user_mutes?select=muted_id&user_id=eq." + uid + "&limit=1000"));
                            for (int q = 0; q < x.length(); q++) muteSet.add(x.getJSONObject(q).optString("muted_id"));
                        } catch (Exception ignore) {}
                        try {
                            JSONArray x = new JSONArray(get("user_blocks?select=blocked_id&user_id=eq." + uid + "&limit=1000"));
                            for (int q = 0; q < x.length(); q++) blockSet.add(x.getJSONObject(q).optString("blocked_id"));
                        } catch (Exception ignore) {}
                        String hs = getSharedPreferences("zn", MODE_PRIVATE).getString("hidden", "");
                        for (String h0 : hs.split(",")) if (h0.length() > 0) hiddenSet.add(h0);
                    }
                    JSONArray a = new JSONArray(get("posts?select=id,user_id,author_name,content,created_at,image_url,video_url,video_path,topic_type,topic_name,topic_name_b&order=created_at.desc&limit=" + PAGE + "&offset=" + offset));
                    StringBuilder ids = new StringBuilder();
                    Set<String> users = new HashSet<String>();
                    final int rawN = a.length();
                    for (int k = 0; k < a.length(); k++) {
                        JSONObject p = a.getJSONObject(k);
                        String au = p.optString("user_id", "");
                        if (muteSet.contains(au) || blockSet.contains(au) || hiddenSet.contains(String.valueOf(p.optLong("id")))) continue;
                        got.add(p);
                        if (!stats.containsKey(String.valueOf(p.optLong("id")))) stats.put(String.valueOf(p.optLong("id")), new int[] { 0, 0, 0, 0 });
                        if (ids.length() > 0) ids.append(",");
                        ids.append(p.optLong("id"));
                        users.add(p.optString("user_id", ""));
                    }
                    if (first && uid != null) {
                        loadBoostMeta(null, true);
                        List<JSONObject> inj = boostedForFeed(got);
                        int at = Math.min(2, got.size());
                        for (JSONObject p : inj) {
                            got.add(at++, p);
                            if (!stats.containsKey(String.valueOf(p.optLong("id")))) stats.put(String.valueOf(p.optLong("id")), new int[] { 0, 0, 0, 0 });
                            if (ids.length() > 0) ids.append(",");
                            ids.append(p.optLong("id"));
                            users.add(p.optString("user_id", ""));
                        }
                    }
                    final String fids = ids.toString();
                    final long mid = System.currentTimeMillis() - t0;
                    final int n = rawN;
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (first && feedFromCache) { homeItems.clear(); feedFromCache = false; }
                            homeItems.addAll(got);
                            feedSkHide();
                            for (JSONObject gp : got) feedMaxId = Math.max(feedMaxId, gp.optLong("id"));
                            offset += n;
                            if (n < PAGE) endReached = true;
                            refreshUi();
                            if (first) status.setVisibility(View.GONE);
                        }
                    });
                    if (fids.length() > 0) {
                        final Set<String> fusers = users;
                        final List<JSONObject> fgot = got;
                        final List<Runnable> jobs = new ArrayList<Runnable>();
                        final Runnable ui = new Runnable() { @Override public void run() { runOnUiThread(new Runnable() { @Override public void run() { refreshUi(); } }); } };
                        jobs.add(new Runnable() { @Override public void run() {
                            try {
                                StringBuilder us = new StringBuilder();
                                for (String u : fusers) { if (u.length() > 0) { if (us.length() > 0) us.append(","); us.append(u); } }
                                if (us.length() > 0) {
                                    JSONArray pa = new JSONArray(get("public_profiles?select=user_id,photo_url,username,nickname&user_id=in.(" + us + ")"));
                                    for (int q = 0; q < pa.length(); q++) {
                                        JSONObject po = pa.getJSONObject(q);
                                        String ph = po.isNull("photo_url") ? "" : po.optString("photo_url", "");
                                        { String un9 = po.isNull("username") ? "" : po.optString("username", ""); if (un9.length() > 0) unames.put(po.optString("user_id"), un9); } { String nk9 = po.isNull("nickname") ? "" : po.optString("nickname", ""); if (nk9.length() > 0) nicks.put(po.optString("user_id"), nk9); }
                                        if (isImg(ph)) photos.put(po.optString("user_id"), ph);
                                    }
                                    ui.run();
                                }
                            } catch (Exception ignore) {}
                            loadTiers(fusers);
                            ui.run();
                        } });
                        jobs.add(new Runnable() { @Override public void run() { count("post_likes", fids, 0); ui.run(); } });
                        jobs.add(new Runnable() { @Override public void run() { count("post_comments", fids, 1); ui.run(); } });
                        jobs.add(new Runnable() { @Override public void run() { count("post_reposts", fids, 2); ui.run(); } });
                        jobs.add(new Runnable() { @Override public void run() { count("post_views", fids, 3); ui.run(); } });
                        jobs.add(new Runnable() { @Override public void run() {
                            try {
                                Set<String> t = new HashSet<String>();
                                JSONArray la = new JSONArray(get("post_likes?select=post_id&user_id=eq." + uid + "&post_id=in.(" + fids + ")"));
                                for (int q = 0; q < la.length(); q++) t.add(String.valueOf(la.getJSONObject(q).optLong("post_id")));
                                for (String k : fids.split(",")) liked.remove(k.trim());
                                liked.addAll(t);
                                ui.run();
                            } catch (Exception ignore) {}
                        } });
                        jobs.add(new Runnable() { @Override public void run() {
                            try {
                                Set<String> t = new HashSet<String>();
                                JSONArray x = new JSONArray(get("post_reposts?select=post_id&user_id=eq." + uid + "&post_id=in.(" + fids + ")"));
                                for (int q = 0; q < x.length(); q++) t.add(String.valueOf(x.getJSONObject(q).optLong("post_id")));
                                for (String k : fids.split(",")) reposted.remove(k.trim());
                                reposted.addAll(t);
                                ui.run();
                            } catch (Exception ignore) {}
                        } });
                        jobs.add(new Runnable() { @Override public void run() {
                            try {
                                Set<String> t = new HashSet<String>();
                                JSONArray x = new JSONArray(get("post_bookmarks?select=post_id&user_id=eq." + uid + "&post_id=in.(" + fids + ")"));
                                for (int q = 0; q < x.length(); q++) t.add(String.valueOf(x.getJSONObject(q).optLong("post_id")));
                                for (String k : fids.split(",")) saved.remove(k.trim());
                                saved.addAll(t);
                                ui.run();
                            } catch (Exception ignore) {}
                        } });
                        jobs.add(new Runnable() { @Override public void run() {
                            try {
                                JSONArray x = new JSONArray(get("post_views?select=post_id&user_id=eq." + uid + "&post_id=in.(" + fids + ")"));
                                for (int q = 0; q < x.length(); q++) viewedMine.add(String.valueOf(x.getJSONObject(q).optLong("post_id")));
                            } catch (Exception ignore) {}
                        } });
                        jobs.add(new Runnable() { @Override public void run() {
                            try {
                                JSONArray x = new JSONArray(rpc("get_prediction_info", "{\"p_ids\":[" + fids + "]}"));
                                for (int q = 0; q < x.length(); q++) preds.put(String.valueOf(x.getJSONObject(q).optLong("post_id")), x.getJSONObject(q));
                                ui.run();
                            } catch (Exception ignore) {}
                        } });
                        jobs.add(new Runnable() { @Override public void run() { loadSupportStats(fids); ui.run(); } });
                        jobs.add(new Runnable() { @Override public void run() { loadBoostMeta(fids, false); ui.run(); } });
                        jobs.add(new Runnable() { @Override public void run() {
                            try {
                                JSONArray x = new JSONArray(rpc("rope_summary", "{\"p_ids\":[" + fids + "]}"));
                                for (int q = 0; q < x.length(); q++) {
                                    JSONObject ro = x.getJSONObject(q);
                                    String pk = String.valueOf(ro.optLong("post_id"));
                                    long[] r = ropes.get(pk);
                                    if (r == null) { r = new long[] { 0, 0, -1 }; ropes.put(pk, r); }
                                    int sd = ro.optInt("side", 0);
                                    if (sd == 0 || sd == 1) r[sd] += ro.optLong("n", 0);
                                }
                                JSONArray y = new JSONArray(get("post_rope_votes?select=post_id,side&user_id=eq." + uid + "&post_id=in.(" + fids + ")"));
                                for (int q = 0; q < y.length(); q++) {
                                    String pk = String.valueOf(y.getJSONObject(q).optLong("post_id"));
                                    long[] r = ropes.get(pk);
                                    if (r == null) { r = new long[] { 0, 0, -1 }; ropes.put(pk, r); }
                                    r[2] = y.getJSONObject(q).optInt("side", -1);
                                }
                                ui.run();
                            } catch (Exception ignore) {}
                        } });
                        final java.util.concurrent.ExecutorService px = java.util.concurrent.Executors.newFixedThreadPool(6);
                        final java.util.concurrent.CountDownLatch cd = new java.util.concurrent.CountDownLatch(jobs.size());
                        for (final Runnable jb : jobs) {
                            px.execute(new Runnable() { @Override public void run() {
                                try { jb.run(); } catch (Throwable ignoreT) {} finally { cd.countDown(); }
                            } });
                        }
                        try { cd.await(25, java.util.concurrent.TimeUnit.SECONDS); } catch (InterruptedException ignoreI) {}
                        px.shutdown();
                        for (JSONObject p : fgot) {
                            String pk = String.valueOf(p.optLong("id"));
                            if (!p.isNull("topic_type") && ropes.get(pk) == null) ropes.put(pk, new long[] { 0, 0, -1 });
                        }
                    }
                } catch (Exception e) {
                    err = String.valueOf(e.getMessage());
                }
                if (first && err == null && !got.isEmpty()) feedSnapSave(got);
                final String fe = err;
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        loading = false;
                        getSharedPreferences("zn", MODE_PRIVATE).edit().putInt("boot", 0).apply();
                        if (fe != null) { feedSkHide(); if (items.isEmpty()) status.setText(L("خطأ: ", "Error: ") + fe); return; }
                        refreshUi();
                    }
                });
            }
        }).start();
    }

    // ---------------- الواجهة ----------------
    protected View circleBtn(String glyph, String label, final String action, boolean live) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(dp(8), dp(4), dp(8), dp(4));
        TextView g = tv(live ? 0xFF14F195 : GOLD, live ? 14 : 24, true);
        g.setText(glyph);
        g.setGravity(Gravity.CENTER);
        g.setBackground(oval(0xFF101A55, live ? 0xFF14F195 : GOLD));
        c.addView(g, new LinearLayout.LayoutParams(dp(64), dp(64)));
        TextView l = tv(0xFFE6E9FF, 12, true);
        l.setText(label);
        l.setGravity(Gravity.CENTER);
        l.setPadding(0, dp(4), 0, 0);
        c.addView(l);
        c.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if ("subs".equals(action)) openSubscriptions(); else if ("ranking".equals(action)) openLeagueTable(); else if ("radar".equals(action)) openFanRadar(); else if ("earn".equals(action)) openPointsPage(); else if ("tonight".equals(action) || "live".equals(action)) openTodayMatches(action); else goWeb(action); }
        });
        return c;
    }

    protected View navItem(int icon, String label, final String action, boolean active) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        int colr = active ? GOLD : MUTED;
        ImageView g = new ImageView(this);
        g.setImageDrawable(new Ic(icon, colr, active, dp(26)));
        c.addView(g, new LinearLayout.LayoutParams(dp(26), dp(26)));
        TextView l = tv(colr, 11, active);
        l.setText(label);
        l.setGravity(Gravity.CENTER);
        l.setPadding(0, dp(3), 0, dp(3));
        c.addView(l);
        View dot = new View(this);
        dot.setBackground(oval(active ? GOLD : 0x00000000, 0x00000000));
        c.addView(dot, new LinearLayout.LayoutParams(dp(5), dp(5)));
        if (action != null) {
            c.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { if (action.startsWith("nav:")) showPage(action.substring(4)); else goWeb(action); }
            });
        }
        if (action == null) c.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { onHomeTap(); } });
        if ("nav:messages".equals(action)) return withMsgBadge(c);
        return c;
    }

    protected TextView bellBadgeV;
    @Override protected void updateBellBadge() {
        if (bellBadgeV == null) return;
        int n = notifUnread;
        bellBadgeV.setText(n > 99 ? "99+" : String.valueOf(n));
        bellBadgeV.setMinWidth(dp(18));
        bellBadgeV.setVisibility(n > 0 ? View.VISIBLE : View.GONE);
    }

    // يمنع تمدّد شارة الرصيد: يصغّر الخط مع زيادة الأرقام ويختصر الملايين
    protected void setBalanceText(long p) {
        if (balance == null) return;
        String s = p >= 10000000L ? String.format(java.util.Locale.US, "%.1fM", p / 1000000.0)
                : String.format(java.util.Locale.US, "%,d", p);
        balance.setText(s);
        int n = s.length();
        balance.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, n <= 5 ? 17 : n == 6 ? 15 : n == 7 ? 13.5f : 12);
    }

    protected TextView iconBtnIc(int icType, final String action, int sizeDp) {
        TextView t = tv(Color.WHITE, 20, false);
        t.setGravity(Gravity.CENTER);
        t.setCompoundDrawablesWithIntrinsicBounds(new Ic(icType, GOLD, false, dp(28)), null, null, null);
        t.setPadding(0, 0, 0, 0);
        t.setBackground(null);
        t.setContentDescription(action);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp));
        lp.setMargins(0, 0, 0, 0);
        t.setLayoutParams(lp);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if ("notifications".equals(action)) showPage(action); else if ("search".equals(action)) openSearchScreen(); else goWeb(action); }
        });
        return t;
    }

    protected TextView iconBtn(String glyph, final String action) {
        TextView t = tv(Color.WHITE, 20, false);
        t.setText(glyph);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF101A55);
        g.setCornerRadius(dp(14));
        g.setStroke(dp(1), 0x55F5C35A);
        t.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(46), dp(46));
        lp.setMargins(dp(4), 0, dp(4), 0);
        t.setLayoutParams(lp);
        if (action != null) {
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { if ("notifications".equals(action)) showPage(action); else if ("search".equals(action)) openSearchScreen(); else goWeb(action); }
            });
        }
        return t;
    }

    private boolean homeBuilt = false;
    private final Runnable sessionTick = new Runnable() {
        @Override public void run() {
            pool.execute(new Runnable() { @Override public void run() { refreshSession(); } });
            timerH.postDelayed(this, 40L * 60 * 1000);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { if (getResources().getConfiguration().smallestScreenWidthDp < 600) setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT); } catch (Exception ignore) {}
        url = getIntent().getStringExtra("url");
        key = getIntent().getStringExtra("key");
        token = getIntent().getStringExtra("token");
        uid = getIntent().getStringExtra("uid");
        uname = getIntent().getStringExtra("uname");
        uavatar = getIntent().getStringExtra("uavatar");
        linkTpl = getIntent().getStringExtra("linkTpl");
        String pj0 = getIntent().getStringExtra("pjson");
        pjson = pj0 == null ? "" : pj0;
        if (url == null || key == null) { url = SB_URL; key = SB_KEY; }
        if (linkTpl == null) linkTpl = "https://zelospor-f.github.io/zelo-/?post={id}";
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(NAVY));
        ensureLangLoaded();
        if (uid != null && token != null) { buildHome(); return; }
        // بدون ويب: الجلسة من التخزين المحلي أو شاشة الدخول
        if (restoreSession()) {
            // مسار سريع: جلسة حديثة (أقل من 40 دقيقة) وبيانات محفوظة → افتح الرئيسية فورًا وجدّد في الخلفية
            try {
                SharedPreferences zp = getSharedPreferences("zn_auth", MODE_PRIVATE);
                String cached = zp.getString("urow", "");
                long at = zp.getLong("saved_at", 0);
                if (cached.length() > 0 && at > 0 && System.currentTimeMillis() - at < 50L * 60 * 1000) {
                    applyUserRow(new JSONObject(cached));
                    buildHome();
                    pool.execute(new Runnable() { @Override public void run() {
                        try { loadUserRow(uid); } catch (Exception ignore) {}
                    } });
                    return;
                }
            } catch (Exception ignore) {}
            // لا ننتظر تحميل صف المستخدم من الشبكة إن وُجدت نسخة محفوظة: تجديد الجلسة فقط ثم الرئيسية
            String cachedRow0 = "";
            try { cachedRow0 = getSharedPreferences("zn_auth", MODE_PRIVATE).getString("urow", ""); } catch (Exception ignore) {}
            final String cachedRow = cachedRow0;
            if (cachedRow.length() > 0 && token != null) {
                // جلسة أقدم من 50 دقيقة لكن لدينا بيانات محفوظة: افتح الرئيسية فورًا من الحفظ وجدّد الجلسة في الخلفية
                try {
                    applyUserRow(new JSONObject(cachedRow));
                    buildHome();
                    pool.execute(new Runnable() { @Override public void run() {
                        final boolean ok = refreshSession();
                        runOnUiThread(new Runnable() { @Override public void run() {
                            if (!ok && token == null) { clearSession(); startLogin(); return; }
                            if (ok) feedRetryRefresh(0);
                        } });
                        if (ok) { try { loadUserRow(uid); } catch (Exception ignore) {} }
                    } });
                    return;
                } catch (Exception ignoreFast) {}
            }
            pool.execute(new Runnable() {
                @Override public void run() {
                    boolean ok = refreshSession();
                    JSONObject row0 = null;
                    if (ok && cachedRow.length() > 0) { try { row0 = new JSONObject(cachedRow); } catch (Exception ignore) {} }
                    final JSONObject row = row0 != null ? row0 : (ok || token != null ? loadUserRow(uid) : null);
                    runOnUiThread(new Runnable() { @Override public void run() {
                        if (token == null || (row == null && !restoreSession())) { clearSession(); startLogin(); return; }
                        applyUserRow(row);
                        buildHome();
                        if (cachedRow.length() > 0) pool.execute(new Runnable() { @Override public void run() {
                            try { loadUserRow(uid); } catch (Exception ignore) {}
                        } });
                    } });
                }
            });
        } else startLogin();
    }

    private ImageView homeMeImg;
    @Override protected void onProfilePhotoChanged(String u) {
        uavatar = u == null ? "" : u;
        if (homeMeImg == null) return;
        if (isImg(uavatar)) { homeMeImg.setVisibility(View.VISIBLE); loadImage(uavatar, homeMeImg); }
        else homeMeImg.setVisibility(View.GONE);
    }

    // يملأ بيانات المستخدم من صف users (بدل ما كان يمرّره الويب)
    protected void applyUserRow(JSONObject r) {
        try {
            JSONObject p = new JSONObject();
            if (r != null) {
                String na = r.isNull("nickname_ar") ? "" : r.optString("nickname_ar"), ne = r.isNull("nickname_en") ? "" : r.optString("nickname_en");
                String un = r.isNull("username") ? "" : r.optString("username");
                String nick = isAr() ? (na.length() > 0 ? na : ne) : (ne.length() > 0 ? ne : na);
                uname = nick.length() > 0 ? nick : un;
                String ph = r.isNull("photo_url") ? "" : r.optString("photo_url");
                uavatar = ph;
                p.put("nickname", nick); p.put("nickname_ar", na); p.put("nickname_en", ne); p.put("username", un);
                p.put("bio", r.isNull("bio") ? "" : r.optString("bio"));
                p.put("dob", r.isNull("dob") ? "" : r.optString("dob"));
                p.put("dobVisible", r.optBoolean("dob_visible", false)); p.put("dob_visible", r.optBoolean("dob_visible", false));
                p.put("photoUrl", ph); p.put("photo_url", ph);
                p.put("badgeClub", r.isNull("badge_club") ? "" : r.optString("badge_club"));
                p.put("coverUrl", r.isNull("cover_url") ? "" : r.optString("cover_url"));
                p.put("selected_clubs", r.optJSONArray("selected_clubs") == null ? new JSONArray() : r.optJSONArray("selected_clubs"));
            }
            pjson = p.toString();
        } catch (Exception ignore) {}
    }

    protected void startLogin() {
        showAuth(new Runnable() { @Override public void run() {
            pool.execute(new Runnable() { @Override public void run() {
                final JSONObject row = loadUserRow(uid);
                runOnUiThread(new Runnable() { @Override public void run() { applyUserRow(row); buildHome(); integrityCheck(); } });
            } });
        } });
        handleAuthIntent(getIntent());
    }

    // رابط عميق أثناء تشغيل التطبيق: عودة Google من المتصفح أو رابط دعوة
    @Override protected void onNewIntent(Intent in) {
        super.onNewIntent(in);
        setIntent(in);
        captureReferral(in);
        handleAuthIntent(in);
    }

    // تسجيل الخروج: يمسح الجلسة ويعيد شاشة الدخول
    protected void doLogout() {
        signOutThen(new Runnable() { @Override public void run() { getIntent().removeExtra("uid"); getIntent().removeExtra("token"); recreate(); } });
    }

    protected void buildHome() {
        if (homeBuilt) return;
        homeBuilt = true;
        timerH.postDelayed(sessionTick, 40L * 60 * 1000);
        captureReferral(getIntent());
        captureInstallReferrer();
        timerH.postDelayed(new Runnable() { @Override public void run() { referralTick(true); } }, 5000);
        startNotifBadge();
        timerH.postDelayed(new Runnable() { @Override public void run() { startPush(); } }, 3000);
        timerH.postDelayed(startBanner, 4000);
        bpPreload();
        adOpenStart();

        getSharedPreferences("zn", MODE_PRIVATE).edit().putInt("boot", 1).apply();

        FrameLayout outer = new FrameLayout(this);
        outer.setBackgroundColor(NAVY);
        outer.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets ins) {
                v.setPadding(0, ins.getSystemWindowInsetTop(), 0, ins.getSystemWindowInsetBottom());
                return ins;
            }
        });
        outer.addView(root, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // الشريط العلوي: صورتي + الرصيد ... تحديث + بحث + إشعارات + إغلاق
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(18), dp(10), dp(18), dp(6));
        TextView me = tv(NAVY, 20, true);
        String nm = uname == null ? "" : uname;
        me.setText(nm.length() > 0 ? nm.substring(0, 1).toUpperCase() : "؟");
        me.setGravity(Gravity.CENTER);
        me.setBackground(oval(GOLD, 0xFFFFE7AD));
        me.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openProfile(null); }
        });
        FrameLayout meBox = new FrameLayout(this);
        meBox.addView(me, new FrameLayout.LayoutParams(dp(40), dp(40)));
        final ImageView meImg = circImg(40);
        homeMeImg = meImg;
        meImg.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openProfile(null); }
        });
        meBox.addView(meImg, new FrameLayout.LayoutParams(dp(40), dp(40)));
        String mePh = "";
        try { if (pjson.length() > 0) mePh = new JSONObject(pjson).optString("photoUrl", ""); } catch (Exception ignore) {}
        if (!isImg(mePh) && isImg(uavatar)) mePh = uavatar;
        if (isImg(mePh)) { loadImage(mePh, meImg); } else { meImg.setVisibility(View.GONE); }
        top.addView(meBox, new LinearLayout.LayoutParams(dp(40), dp(40)));
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        balance = tv(GOLD, 17, true);
        balance.setText("…");
        balance.setSingleLine(true);
        balance.setMaxWidth(dp(118));
        withCoin(balance, dp(22));
        balance.setGravity(Gravity.CENTER);
        balance.setPadding(dp(10), 0, dp(12), 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF0D1440);
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(1), 0x55F5C35A);
        balance.setBackground(bg);
        balance.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openPointsPage(); }
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40));
        blp.setMargins(0, 0, 0, 0);
        top.addView(balance, blp);
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        LinearLayout.LayoutParams scl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40));
        scl.setMargins(0, 0, 0, 0);
        top.addView(stLiveCapsule(), scl);
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        LinearLayout.LayoutParams shl = new LinearLayout.LayoutParams(dp(40), dp(40));
        shl.setMargins(0, 0, 0, 0);
        top.addView(stShortcutsBtn(), shl);
        top.addView(new View(this), new LinearLayout.LayoutParams(dp(2), 1));
        top.addView(iconBtnIc(56, "search", 40));
        top.addView(new View(this), new LinearLayout.LayoutParams(dp(2), 1));
        TextView bell = iconBtnIc(57, "notifications", 40);
        FrameLayout bellBox = new FrameLayout(this);
        LinearLayout.LayoutParams bbl = (LinearLayout.LayoutParams) bell.getLayoutParams();
        bell.setLayoutParams(new FrameLayout.LayoutParams(dp(40), dp(40)));
        bellBox.addView(bell);
        bellBadgeV = tv(Color.WHITE, 10, true);
        bellBadgeV.setGravity(Gravity.CENTER);
        GradientDrawable bg2 = new GradientDrawable();
        bg2.setColor(0xFFE53935);
        bg2.setCornerRadius(dp(9));
        bg2.setStroke(dp(2), NAVY);
        bellBadgeV.setBackground(bg2);
        bellBadgeV.setPadding(dp(4), 0, dp(4), 0);
        bellBadgeV.setVisibility(View.GONE);
        FrameLayout.LayoutParams bdl = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(18), Gravity.TOP | Gravity.END);
        bdl.setMargins(0, dp(1), dp(1), 0);
        bellBox.addView(bellBadgeV, bdl);
        top.addView(bellBox, new LinearLayout.LayoutParams(dp(40), dp(40)));
        updateBellBadge();
        root.addView(top);

        // صف الستوريات (مخفي حتى يوجد ستوري). الاختصارات (الليلة، كيف تكسب، الترتيب، الرادار، الاشتراكات) داخل قائمة كبسولة مباشر.
        root.addView(stBuildBar());

        status = tv(MUTED, 12, false);
        status.setPadding(dp(16), dp(4), dp(16), dp(6));
        status.setText("");
        root.addView(status);

        ListView lv = new ListView(this);
        lv.setDivider(null);
        lv.setSelector(new ColorDrawable(Color.TRANSPARENT));
        lv.setClipToPadding(false);
        lv.setPadding(0, 0, 0, dp(90));
        // إعلان بانر بعد كل 3 منشورات (للمستخدم غير المشترك فقط)
        final boolean[] feedAds = { false };
        final HashMap<Integer, View> feedAdViews = new HashMap<Integer, View>();
        adapter = new BaseAdapter() {
            private boolean isAd(int p) { return feedAds[0] && p % 4 == 3; }
            private int idx(int p) { return feedAds[0] ? p - p / 4 : p; }
            @Override public int getCount() { int n = items.size(); return feedAds[0] && n > 0 ? n + (n - 1) / 3 : n; }
            @Override public Object getItem(int i) { return isAd(i) ? null : items.get(idx(i)); }
            @Override public long getItemId(int i) { return i; }
            @Override public int getItemViewType(int i) { return isAd(i) ? -1 : 0; }
            @Override public View getView(int i, View cv, ViewGroup parent) {
                if (isAd(i)) {
                    View av = feedAdViews.get(i);
                    if (av == null) { av = adFeedView(); feedAdViews.put(i, av); }
                    return av;
                }
                if (cv == null) cv = makeRow();
                bindPost(cv, idx(i));
                return cv;
            }
        };
        if (uid != null) fetchTier(new TierCb() { @Override public void on(int tier) {
            if (tier < 1) { feedAds[0] = true; adapter.notifyDataSetChanged(); }
        } });
        lv.setAdapter(adapter);
        feedLv = lv;
        final TextView[] fabRef = new TextView[1];
        final int[] sc = { 0, 0 };
        lv.setOnScrollListener(new AbsListView.OnScrollListener() {
            @Override public void onScrollStateChanged(AbsListView v, int st) {}
            @Override public void onScroll(AbsListView v, int first, int visible, int total) {
                if (total > 0 && first + visible >= total - 4) loadPage();
                try {
                    View c0 = v.getChildAt(0);
                    int top = c0 == null ? 0 : c0.getTop();
                    int dy = first == sc[0] ? sc[1] - top : (first > sc[0] ? 20 : -20);
                    sc[0] = first; sc[1] = top;
                    TextView fb = fabRef[0];
                    if (fb != null) {
                        if (first == 0 && top >= 0) fb.animate().translationX(0).alpha(1f).setDuration(160).start();
                        else if (dy > 10) fb.animate().translationX(-dp(100)).alpha(0f).setDuration(160).start();
                        else if (dy < -10) fb.animate().translationX(0).alpha(1f).setDuration(160).start();
                    }
                } catch (Exception ignore) {}
            }
        });
        FrameLayout listBox = new FrameLayout(this);
        listBox.addView(lv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        feedFromCache = feedSnapLoad();
        feedSk = feedSkBuild();
        listBox.addView(feedSk, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (feedFromCache) { feedSk.setVisibility(View.GONE); }
        else {
            try { feedSkAnim = android.animation.ObjectAnimator.ofFloat(feedSk, "alpha", 0.45f, 1f); feedSkAnim.setDuration(900); feedSkAnim.setRepeatCount(android.animation.ValueAnimator.INFINITE); feedSkAnim.setRepeatMode(android.animation.ValueAnimator.REVERSE); feedSkAnim.start(); } catch (Exception ignore) {}
        }
        // زر "+" لكتابة منشور (يفتح نافذة الكتابة)
        TextView fab = tv(GOLD, 30, false);
        fab.setText("+");
        fab.setGravity(Gravity.CENTER);
        { GradientDrawable fg = new GradientDrawable(); fg.setShape(GradientDrawable.OVAL); fg.setColor(0xFF14206B); fg.setStroke(dp(2), GOLD); fab.setBackground(fg); }
        fab.setElevation(dp(6));
        fab.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openCompose(); }
        });
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(dp(58), dp(58), Gravity.BOTTOM | Gravity.LEFT);
        flp.setMargins(dp(18), 0, 0, dp(18));
        listBox.addView(fab, flp);
        fabRef[0] = fab;
        newPill = new LinearLayout(this);
        newPill.setOrientation(LinearLayout.HORIZONTAL);
        newPill.setGravity(Gravity.CENTER_VERTICAL);
        newPill.setPadding(dp(10), dp(7), dp(14), dp(7));
        GradientDrawable npg = new GradientDrawable(); npg.setColor(GOLD); npg.setCornerRadius(dp(24));
        newPill.setBackground(npg);
        newPill.setElevation(dp(8));
        newPill.setVisibility(View.GONE);
        newPill.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { onHomeTap(); } });
        FrameLayout.LayoutParams npl = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        npl.topMargin = dp(10);
        listBox.addView(newPill, npl);
        timerH.postDelayed(newPoll, 30000);
        adFab = fab;
        adFabShift();
        root.addView(listBox, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // الشريط السفلي الأصلي
        View line = new View(this);
        line.setBackgroundColor(0x2EF5C35A);
        root.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        LinearLayout nav = new LinearLayout(this);
        nav.setBackgroundColor(NAVY);
        nav.addView(navItem(6, L("الرئيسية", "Home"), null, true), new LinearLayout.LayoutParams(0, dp(64), 1f));
        nav.addView(navItem(7, L("المباريات", "Matches"), "nav:matches", false), new LinearLayout.LayoutParams(0, dp(64), 1f));
        nav.addView(navItem(8, L("فيديو", "Video"), "nav:videos", false), new LinearLayout.LayoutParams(0, dp(64), 1f));
        nav.addView(navItem(9, L("الرسائل", "Messages"), "nav:messages", false), new LinearLayout.LayoutParams(0, dp(64), 1f));
        nav.addView(navItem(10, L("الملف الشخصي", "Profile"), "nav:profile", false), new LinearLayout.LayoutParams(0, dp(64), 1f));
        root.addView(nav);

        setContentView(outer);
        t0 = System.currentTimeMillis();
        loadBalance();
        loadPage();
        stLoad();
    }

    @Override
    public void onBackPressed() {
        moveTaskToBack(true);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        try { adDestroyAll(); } catch (Throwable ignore) {}
        pool.shutdownNow();
    }

    // ===== من home.js: الإبلاغ عن منشور/رد + فتح منشور من إشعار =====
    protected void openReport(String type, String id) { openReport(type, id, null); }

    protected void openReport(final String type, final String id, final JSONObject target) {
        final String[][] rs = {
            { "spam", L("📢 محتوى مزعج أو إعلاني", "📢 Spam or advertising") }, { "abuse", L("😡 إساءة أو تحرّش", "😡 Abuse or harassment") },
            { "hate", L("⚠️ خطاب كراهية", "⚠️ Hate speech") }, { "violence", L("🩸 عنف أو محتوى صادم", "🩸 Violence or graphic content") },
            { "adult", L("🔞 محتوى للبالغين", "🔞 Adult content") }, { "misinfo", L("❓ معلومات مضللة", "❓ Misinformation") },
            { "other", L("… سبب آخر", "… Another reason") }
        };
        final Dialog d = sheetDialog(false);
        final ScrollView sc = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(10), dp(18), navH() + dp(8));
        GradientDrawable pbg = new GradientDrawable();
        pbg.setColor(0xFF111A4A);
        pbg.setCornerRadii(new float[] { dp(28), dp(28), dp(28), dp(28), 0, 0, 0, 0 });
        pbg.setStroke(dp(1), 0x33F5C35A);
        box.setBackground(pbg);
        View gr = new View(this);
        GradientDrawable grg = new GradientDrawable();
        grg.setColor(0x33FFFFFF); grg.setCornerRadius(dp(3));
        gr.setBackground(grg);
        LinearLayout.LayoutParams grl = new LinearLayout.LayoutParams(dp(40), dp(5));
        grl.gravity = Gravity.CENTER_HORIZONTAL;
        grl.setMargins(0, 0, 0, dp(12));
        box.addView(gr, grl);
        LinearLayout th = new LinearLayout(this);
        th.setGravity(Gravity.CENTER_VERTICAL);
        ImageView fi = new ImageView(this);
        fi.setImageDrawable(new Ic(16, GOLD, false, dp(22)));
        th.addView(fi, new LinearLayout.LayoutParams(dp(22), dp(22)));
        TextView ttl = tv(GOLD, 20, true);
        ttl.setText(L("الإبلاغ", "Report"));
        ttl.setPadding(dp(10), 0, 0, 0);
        th.addView(ttl);
        box.addView(th);
        TextView sub = tv(MUTED, 12, false);
        sub.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        sub.setText(L("اختر السبب وسنراجع البلاغ", "Choose a reason and we will review it"));
        sub.setPadding(0, dp(4), 0, dp(12));
        box.addView(sub);
        if (target != null) {
            LinearLayout pv = new LinearLayout(this);
            pv.setPadding(dp(12), dp(10), dp(12), dp(10));
            GradientDrawable pg = new GradientDrawable();
            pg.setColor(0xFF0D1540); pg.setCornerRadius(dp(16)); pg.setStroke(dp(1), 0x14FFFFFF);
            pv.setBackground(pg);
            String au = target.optString("user_id", ""), an = target.optString("author_name", "");
            pv.addView(rpAvatar(an, photos.get(au), 34), new LinearLayout.LayoutParams(dp(34), dp(34)));
            LinearLayout pc = new LinearLayout(this);
            pc.setOrientation(LinearLayout.VERTICAL);
            pc.setPadding(dp(10), 0, 0, 0);
            String un = unames.get(au);
            TextView pn = tv(Color.WHITE, 13, true);
            pn.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            pn.setText(an + (un != null ? "  @" + un : ""));
            pc.addView(pn);
            String ct = target.optString("content", "");
            boolean hv = (!target.isNull("video_url") && target.optString("video_url", "").length() > 4);
            boolean hi = (!target.isNull("image_url") && target.optString("image_url", "").length() > 4);
            TextView pt = tv(0xFFDFE4FF, 13, false);
            pt.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            pt.setMaxLines(2);
            pt.setEllipsize(android.text.TextUtils.TruncateAt.END);
            pt.setText(ct + (hv ? (ct.length() > 0 ? "  " : "") + "🎬" : hi ? (ct.length() > 0 ? "  " : "") + "🖼" : ""));
            pc.addView(pt);
            pv.addView(pc, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            LinearLayout.LayoutParams pvl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            pvl.bottomMargin = dp(8);
            box.addView(pv, pvl);
        }
        final int[] sel = { -1 };
        final View[] dots = new View[rs.length];
        final TextView[] lbs = new TextView[rs.length];
        final TextView send = tv(NAVY, 16, true);
        final EditText note = new EditText(this);
        final Runnable paint = new Runnable() {
            @Override public void run() {
                for (int i = 0; i < rs.length; i++) {
                    boolean on = sel[0] == i;
                    GradientDrawable dg = new GradientDrawable();
                    dg.setShape(GradientDrawable.OVAL);
                    dg.setColor(on ? GOLD : 0x00000000);
                    dg.setStroke(dp(2), on ? GOLD : 0xFF4A5AA8);
                    dots[i].setBackground(dg);
                    lbs[i].setTextColor(on ? GOLD : Color.WHITE);
                    lbs[i].setTypeface(null, on ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
                }
                send.setAlpha(sel[0] >= 0 ? 1f : 0.45f);
                note.setHint(sel[0] == rs.length - 1 ? L("اشرح المشكلة (مطلوب)…", "Explain the problem (required)…") : L("أضف تفاصيل (اختياري)…", "Add details (optional)…"));
            }
        };
        for (int i = 0; i < rs.length; i++) {
            final int fi2 = i;
            LinearLayout rw = new LinearLayout(this);
            rw.setGravity(Gravity.CENTER_VERTICAL);
            rw.setPadding(dp(4), dp(12), dp(4), dp(12));
            dots[i] = new View(this);
            rw.addView(dots[i], new LinearLayout.LayoutParams(dp(22), dp(22)));
            lbs[i] = tv(Color.WHITE, 15, false);
            lbs[i].setText(rs[i][1]);
            lbs[i].setPadding(dp(12), 0, 0, 0);
            rw.addView(lbs[i]);
            rw.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { sel[0] = fi2; paint.run(); } });
            box.addView(rw);
            if (i < rs.length - 1) {
                View dv = new View(this);
                dv.setBackgroundColor(0x14FFFFFF);
                box.addView(dv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
            }
        }
        note.setTextColor(Color.WHITE);
        note.setHintTextColor(0xFF6B76B0);
        note.setTextSize(14);
        note.setMinLines(2);
        note.setGravity(Gravity.TOP | Gravity.START);
        note.setFilters(new android.text.InputFilter[] { new android.text.InputFilter.LengthFilter(300) });
        GradientDrawable ng = new GradientDrawable();
        ng.setColor(0xFF0D1540); ng.setCornerRadius(dp(14)); ng.setStroke(dp(1), 0x1CFFFFFF);
        note.setBackground(ng);
        note.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nl.topMargin = dp(10);
        box.addView(note, nl);
        send.setText(L("إرسال البلاغ", "Send report"));
        send.setGravity(Gravity.CENTER);
        GradientDrawable sg = new GradientDrawable();
        sg.setColor(GOLD); sg.setCornerRadius(dp(24));
        send.setBackground(sg);
        send.setPadding(0, dp(13), 0, dp(13));
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sl.topMargin = dp(12);
        box.addView(send, sl);
        TextView fn = tv(MUTED, 11, false);
        fn.setGravity(Gravity.CENTER);
        fn.setText(L("نحتفظ بنسخة من المحتوى المُبلَّغ عنه للمراجعة، حتى لو حُذف لاحقاً", "We keep a copy of the reported content for review, even if it is deleted later"));
        fn.setPadding(0, dp(8), 0, 0);
        box.addView(fn);
        send.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (sel[0] < 0) { toast(L("اختر سبب البلاغ", "Choose a reason")); return; }
                String x = note.getText().toString().trim();
                boolean other = sel[0] == rs.length - 1;
                if (other && x.length() < 3) { toast(L("اكتب 3 أحرف على الأقل", "Write at least 3 characters")); return; }
                d.dismiss();
                submitReport(type, id, other ? "other: " + x : rs[sel[0]][0], other ? "" : x, target);
            }
        });
        paint.run();
        sc.addView(box);
        keyboardLift(d, sc);
        d.setContentView(sc);
        d.show();
    }

    private void submitReport(final String type, final String id, final String reason, final String details, final JSONObject target) {
        pool.execute(new Runnable() {
            @Override public void run() {
                boolean ok = true; String err = "";
                try {
                    JSONObject o = new JSONObject();
                    o.put("reporter_id", uid); o.put("target_type", type); o.put("target_id", id); o.put("reason", reason);
                    JSONObject full = new JSONObject(o.toString());
                    if (details != null && details.length() > 0) full.put("details", details);
                    if (target != null) {
                        JSONObject sn = new JSONObject();
                        String[] ks = { "content", "author_name", "user_id", "image_url", "video_url", "created_at" };
                        for (String k : ks) if (!target.isNull(k)) sn.put(k, target.optString(k, ""));
                        String un = unames.get(target.optString("user_id", ""));
                        if (un != null) sn.put("username", un);
                        full.put("snapshot", sn);
                    }
                    try { send("POST", "post_reports", "[" + full.toString() + "]"); }
                    catch (Exception e1) {
                        String m = String.valueOf(e1.getMessage());
                        if (m.indexOf("23505") >= 0) throw e1;
                        // قاعدة قديمة بلا أعمدة النسخة: أرسل البلاغ الأساسي
                        send("POST", "post_reports", "[" + o.toString() + "]");
                    }
                } catch (Exception e) { err = String.valueOf(e.getMessage()); ok = err.indexOf("23505") >= 0; }
                final boolean fok = ok; final String ferr = err;
                runOnUiThread(new Runnable() { @Override public void run() { toast(fok ? L("تم استلام بلاغك، شكرًا لك", "Report received. Thank you") : ferr); } });
            }
        });
    }

    // arg = pid أو pid:cid
    protected void openPostById(final String arg) {
        final String pid = arg.indexOf(':') > 0 ? arg.substring(0, arg.indexOf(':')) : arg;
        pool.execute(new Runnable() {
            @Override public void run() {
                JSONObject p = null;
                try {
                    JSONArray a = new JSONArray(get("posts?select=id,user_id,author_name,content,created_at,image_url,video_url,video_path,topic_type,topic_name,topic_name_b&id=eq." + pid + "&limit=1"));
                    if (a.length() > 0) p = a.getJSONObject(0);
                } catch (Exception ignore) {}
                final JSONObject fp = p;
                runOnUiThread(new Runnable() { @Override public void run() {
                    if (fp == null) toast(L("المنشور غير متاح", "Post not available")); else openComments(fp);
                } });
            }
        });
    }
}
