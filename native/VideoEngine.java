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



// محرّك تشغيل الفيديو: التشغيل والتحميل المسبق والمشغّلات الاحتياطية وحارس التعليق.
// واجهة الشاشة (الأزرار والتعليقات والإعلانات) تبقى في Home.
public abstract class VideoEngine extends Stories {
    // ---- يوفّرها Home ----
    protected abstract void vLoadMeta();
    protected abstract void vRwHide();

    // ---------------- شاشة الفيديو الواحدة ----------------
    protected Dialog vDlg;

    protected List<JSONObject> vList = new ArrayList<JSONObject>();

    protected int vPos = 0;

    protected ZVideoView vVv;

    protected ZVideoView.ZMp vMp;

    protected ZVideoView vSb;          // مشغّل احتياطي يحمّل الفيديو التالي مسبقًا (تمرير فوري)

    protected int vSbPos = -1;

    protected boolean vSbReady = false;

    protected ZVideoView vPv;          // مشغّل احتياطي للفيديو السابق

    protected int vPvPos = -1;

    protected boolean vPvReady = false;

    protected boolean vMuted = false, vPaused = false;

    protected final android.os.Handler vH = new android.os.Handler();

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

    // ---- تمرير فوري: مشغّل احتياطي جاهز للفيديو التالي ----
    protected View vCover;

    protected boolean vBuffering = false;

    protected int vLastPos = -1, vStallMs = 0, vFixTries = 0, vResumeAt = 0;

    protected void vWatchReset() { vBuffering = false; vLastPos = -1; vStallMs = 0; vFixTries = 0; vResumeAt = 0; }

    // حارس التشغيل: يكتشف توقف الصورة ويعالجه، ويعيد الصوت إن بقي مكتومًا
    protected void vWatch(int pos) {
        if (vMp == null || vPaused || vAdOn || vRwBusy || vBuffering || vDlg == null || vFl == null || !vFl.hasWindowFocus()) { vStallMs = 0; vLastPos = pos; return; }
        try { vMp.setVolume(vMuted ? 0f : 1f, vMuted ? 0f : 1f); } catch (Exception ignore) {}
        if (pos == vLastPos) vStallMs += 400; else { vStallMs = 0; vLastPos = pos; vFixTries = 0; return; }
        try {
            if (vStallMs >= 2000 && vFixTries == 0) {
                vFixTries = 1;
                vVv.seekTo(pos);
                vVv.start();
            } else if (vStallMs >= 4400 && vFixTries == 1) {
                vFixTries = 2;
                if (vPos < 0 || vPos >= vList.size()) return;
                String wu = vList.get(vPos).optString("video_url", "");
                if (wu.length() < 5) return;
                vResumeAt = pos;
                vMp = null;
                vCoverShow();
                vVv.stopPlayback();
                java.io.File wf = vCacheFile(wu);
                if (wf.exists() && wf.length() > 0) vVv.setVideoURI(android.net.Uri.fromFile(wf));
                else vVv.setVideoURI(android.net.Uri.parse(wu));
            }
        } catch (Throwable ignore) {}
    }

    protected void vCoverHide() { try { if (vCover != null) vCover.setVisibility(View.GONE); } catch (Throwable ignore) {} }

    protected void vCoverShow() {
        try { if (vCover != null) vCover.setVisibility(View.VISIBLE); } catch (Throwable ignore) {}
        vH.removeCallbacks(vCoverSafe);
        vH.postDelayed(vCoverSafe, 1500);
    }

    protected final Runnable vCoverSafe = new Runnable() { @Override public void run() { vCoverHide(); } };

    protected ZVideoView vNewVv() {
        final ZVideoView v = new ZVideoView(this);
        v.setOnInfoListener(new ZVideoView.InfoL() {
            @Override public boolean onInfo(ZVideoView.ZMp mp, int what, int extra) {
                if (what == ZVideoView.INFO_RENDERING_START && v == vVv) vCoverHide();
                if (v == vVv) {
                    if (what == ZVideoView.INFO_BUFFERING_START) vBuffering = true;
                    else if (what == ZVideoView.INFO_BUFFERING_END) vBuffering = false;
                }
                return false;
            }
        });
        v.setOnPreparedListener(new ZVideoView.PreparedL() {
            @Override public void onPrepared(ZVideoView.ZMp mp) {
                v.setTag(mp);
                mp.setLooping(true);
                if (v == vVv) {
                    vMp = mp;
                    vErrPos = -1;
                    mp.setVolume(vMuted ? 0f : 1f, vMuted ? 0f : 1f);
                    if (vResumeAt > 0) { try { vVv.seekTo(vResumeAt); } catch (Exception ignore) {} vResumeAt = 0; }
                    vLastPos = -1; vStallMs = 0;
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
        v.setOnErrorListener(new ZVideoView.ErrorL() {
            @Override public boolean onError(ZVideoView.ZMp mp, int w, int e) {
                if (v == vVv) {
                    // إعادة محاولة تلقائية مرة واحدة قبل إظهار الخطأ
                    if (vErrPos != vPos) {
                        vErrPos = vPos;
                        final int ep = vPos;
                        vH.postDelayed(new Runnable() { @Override public void run() { try { if (vDlg != null && vPos == ep && !vAdOn) vLoad(); } catch (Throwable ignore) {} } }, 600);
                    } else toast(L("تعذّر تشغيل الفيديو", "Could not play the video"));
                }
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

    protected void vSetSmall(ZVideoView v) {
        v.setLayoutParams(new FrameLayout.LayoutParams(1, 1, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
    }

    protected void vResetView(ZVideoView v) {
        try { v.stopPlayback(); } catch (Exception ignore) {}
        v.setTag(null);
        vSetSmall(v);
    }

    protected void vHold(ZVideoView v) {
        try { v.pause(); } catch (Exception ignore) {}
        Object t = v.getTag();
        if (t instanceof ZVideoView.ZMp) { try { ((ZVideoView.ZMp) t).setVolume(0f, 0f); } catch (Exception ignore) {} }
    }

    protected void vShowCurrent() {
        vWatchReset();
        vVv.setLayoutParams(vFullLp());
        Object t = vVv.getTag();
        vMp = t instanceof ZVideoView.ZMp ? (ZVideoView.ZMp) t : null;
        if (vMp != null) { try { vMp.setVolume(vMuted ? 0f : 1f, vMuted ? 0f : 1f); } catch (Exception ignore) {} }
        try { vVv.seekTo(0); } catch (Exception ignore) {}
        try { vVv.start(); } catch (Exception ignore) {}
    }

    // يتأكد أن المشغّل الاحتياطي ما زال حيًّا (بعد إعلان المكافأة قد تُدمَّر الواجهة فيبقى مشغّلًا ميتًا يعرض شاشة فارغة)
    protected boolean vViewAlive(ZVideoView v) {
        try { return v != null && v.getDuration() > 0; } catch (Throwable t) { return false; }
    }

    // مساحة الفيديو: تنتهي فوق شريط التحكم (يضبطها Home)
    protected int vVidBottom = 0;
    protected int vErrPos = -1;

    protected FrameLayout.LayoutParams vFullLp() {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER);
        lp.bottomMargin = vVidBottom;
        return lp;
    }

    // تحميل مسبق للفيديوهات القادمة بعد بدء الحالي بقليل
    protected final Runnable vPrefetchRun = new Runnable() { @Override public void run() { try { if (vDlg != null) vPrefetch(); } catch (Throwable ignore) {} } };

    protected void vGo(int n) {
        vRwHide();
        if (vSb != null && vPv != null && n == vPos + 1 && n == vSbPos && vSbReady && vViewAlive(vSb)) {
            int oldPos = vPos;
            boolean oldOk = vMp != null;
            vPos = n;
            vLoadMeta();
            ZVideoView old = vVv, oldPrev = vPv;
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
        if (vSb != null && vPv != null && n == vPos - 1 && n == vPvPos && vPvReady && vViewAlive(vPv)) {
            int oldPos = vPos;
            boolean oldOk = vMp != null;
            vPos = n;
            vLoadMeta();
            ZVideoView old = vVv, oldNext = vSb;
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

    protected void vLoad() {
        if (vPos < 0 || vPos >= vList.size()) return;
        vLoadMeta();
        JSONObject o = vList.get(vPos);
        vMp = null;
        vWatchReset();
        vCoverShow();
        vVv.stopPlayback();
        String vuLoad = o.optString("video_url", "");
        java.io.File vcf = vCacheFile(vuLoad);
        if (vcf.exists() && vcf.length() > 0) { vcf.setLastModified(System.currentTimeMillis()); vVv.setVideoURI(android.net.Uri.fromFile(vcf)); }
        else vVv.setVideoURI(android.net.Uri.parse(vuLoad));
        // نبدأ تحميل الفيديوهات التالية مبكرًا دون انتظار جاهزية الحالي
        // لا نزاحم الفيديو الحالي على الشبكة: التحميل المسبق للتالي يبدأ بعد جاهزية الحالي (في onPrepared)
        if (vcf.exists() && vcf.length() > 0) vH.post(new Runnable() { @Override public void run() { if (vDlg != null) vPrefetch(); } });
        vH.removeCallbacks(vPrefetchRun);
        vH.postDelayed(vPrefetchRun, 700);
        // مراقب: إن لم يبدأ الفيديو خلال 5 ثوانٍ نعيد المحاولة مرة واحدة
        final int wPos = vPos; final String wUrl = vuLoad; final ZVideoView wV = vVv;
        vH.postDelayed(new Runnable() { @Override public void run() {
            try {
                if (vDlg != null && vVv == wV && vPos == wPos && vMp == null && !vAdOn) {
                    wV.stopPlayback();
                    wV.setVideoURI(android.net.Uri.parse(wUrl));
                }
            } catch (Throwable ignore) {}
        } }, 6000);
    }

    protected boolean vAdOk = false, vAdOn = false;

    protected FrameLayout vFl, vAdLayer;

    protected boolean vRwBusy = false;
}
