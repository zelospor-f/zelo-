package PKG;

import android.content.Context;
import android.net.Uri;
import android.view.Gravity;
import android.view.TextureView;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.common.VideoSize;
import androidx.media3.database.StandaloneDatabaseProvider;
import androidx.media3.datasource.DefaultDataSource;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.datasource.cache.Cache;
import androidx.media3.datasource.cache.CacheDataSource;
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor;
import androidx.media3.datasource.cache.SimpleCache;
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.exoplayer.source.MediaSource;

import java.io.File;

// مشغّل فيديو احترافي (ExoPlayer) يحلّ محل VideoView في شاشة الفيديو:
// تحميل مسبق أسرع، تخزين محلي، وعرض على TextureView (لا يختفي الفيديو بعد الإعلانات).
// يحافظ على نفس أسماء دوال VideoView التي يستخدمها VideoEngine/Home.
public class ZVideoView extends FrameLayout {
    public static final int INFO_RENDERING_START = 3;
    public static final int INFO_BUFFERING_START = 701;
    public static final int INFO_BUFFERING_END = 702;

    // بديل MediaPlayer الذي كان يُمرَّر للمستمعين
    public final class ZMp {
        public void setVolume(float l, float r) { try { if (player != null) player.setVolume(Math.max(l, r)); } catch (Throwable ignore) {} }
        public void setLooping(boolean b) { try { if (player != null) player.setRepeatMode(b ? Player.REPEAT_MODE_ONE : Player.REPEAT_MODE_OFF); } catch (Throwable ignore) {} }
    }

    public interface PreparedL { void onPrepared(ZMp mp); }
    public interface InfoL { boolean onInfo(ZMp mp, int what, int extra); }
    public interface ErrorL { boolean onError(ZMp mp, int what, int extra); }

    private ExoPlayer player;
    private final TextureView tex;
    private final ZMp zmp = new ZMp();
    private PreparedL preparedL;
    private InfoL infoL;
    private ErrorL errorL;
    private boolean preparedFired = false;
    private boolean wasReady = false;
    private boolean buffering = false;
    private int vw = 0, vh = 0;
    private float par = 1f;

    private static Cache sCache;
    private static DefaultMediaSourceFactory sNetFactory, sFileFactory;

    private static synchronized void ensureFactories(Context c) {
        if (sNetFactory != null) return;
        Context app = c.getApplicationContext();
        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(10000)
                .setReadTimeoutMs(15000);
        DefaultDataSource.Factory upstream = new DefaultDataSource.Factory(app, http);
        try {
            File dir = new File(app.getCacheDir(), "exo_vcache");
            sCache = new SimpleCache(dir, new LeastRecentlyUsedCacheEvictor(150L * 1024 * 1024), new StandaloneDatabaseProvider(app));
        } catch (Throwable t) { sCache = null; }
        if (sCache != null) {
            CacheDataSource.Factory cf = new CacheDataSource.Factory()
                    .setCache(sCache)
                    .setUpstreamDataSourceFactory(upstream)
                    .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR);
            sNetFactory = new DefaultMediaSourceFactory(cf);
        } else {
            sNetFactory = new DefaultMediaSourceFactory(upstream);
        }
        sFileFactory = new DefaultMediaSourceFactory(new DefaultDataSource.Factory(app));
    }

    public ZVideoView(Context c) {
        super(c);
        ensureFactories(c);
        tex = new TextureView(c);
        addView(tex, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        newPlayer();
    }

    private void newPlayer() {
        DefaultLoadControl lc = new DefaultLoadControl.Builder()
                .setBufferDurationsMs(2000, 15000, 250, 1000)
                .build();
        player = new ExoPlayer.Builder(getContext()).setLoadControl(lc).build();
        player.setVideoTextureView(tex);
        player.setRepeatMode(Player.REPEAT_MODE_OFF);
        player.addListener(new Player.Listener() {
            @Override public void onPlaybackStateChanged(int st) {
                try {
                    if (st == Player.STATE_READY) {
                        if (buffering) { buffering = false; if (infoL != null) infoL.onInfo(zmp, INFO_BUFFERING_END, 0); }
                        wasReady = true;
                        if (!preparedFired) { preparedFired = true; if (preparedL != null) preparedL.onPrepared(zmp); }
                    } else if (st == Player.STATE_BUFFERING) {
                        if (wasReady && !buffering) { buffering = true; if (infoL != null) infoL.onInfo(zmp, INFO_BUFFERING_START, 0); }
                    }
                } catch (Throwable ignore) {}
            }
            @Override public void onRenderedFirstFrame() {
                try { if (infoL != null) infoL.onInfo(zmp, INFO_RENDERING_START, 0); } catch (Throwable ignore) {}
            }
            @Override public void onVideoSizeChanged(VideoSize s) {
                vw = s.width; vh = s.height; par = s.pixelWidthHeightRatio > 0 ? s.pixelWidthHeightRatio : 1f;
                requestLayout();
            }
            @Override public void onPlayerError(PlaybackException e) {
                try { if (errorL != null) errorL.onError(zmp, 1, 0); } catch (Throwable ignore) {}
            }
        });
    }

    // ---- نفس واجهة VideoView المستخدمة ----
    public void setOnPreparedListener(PreparedL l) { preparedL = l; }
    public void setOnInfoListener(InfoL l) { infoL = l; }
    public void setOnErrorListener(ErrorL l) { errorL = l; }

    public void setVideoURI(Uri u) {
        if (player == null) return;
        try {
            preparedFired = false; wasReady = false; buffering = false;
            vw = 0; vh = 0;
            player.setPlayWhenReady(false);
            MediaItem it = MediaItem.fromUri(u);
            MediaSource ms = "file".equals(u.getScheme()) ? sFileFactory.createMediaSource(it) : sNetFactory.createMediaSource(it);
            player.setMediaSource(ms);
            player.prepare();
        } catch (Throwable t) {
            try { if (errorL != null) errorL.onError(zmp, 1, 0); } catch (Throwable ignore) {}
        }
    }

    public void stopPlayback() {
        if (player == null) return;
        try { player.stop(); player.clearMediaItems(); player.setPlayWhenReady(false); } catch (Throwable ignore) {}
        preparedFired = false; wasReady = false; buffering = false;
    }

    public void start() { try { if (player != null) player.setPlayWhenReady(true); } catch (Throwable ignore) {} }
    public void pause() { try { if (player != null) player.setPlayWhenReady(false); } catch (Throwable ignore) {} }
    public void seekTo(int ms) { try { if (player != null) player.seekTo(ms); } catch (Throwable ignore) {} }

    // يعيد رسم الإطار الحالي (بعد العودة من خلفية التطبيق وهو متوقف)
    public void refreshFrame() {
        try { if (player != null) player.seekTo(player.getCurrentPosition()); } catch (Throwable ignore) {}
    }

    public boolean isPlaying() { try { return player != null && player.isPlaying(); } catch (Throwable t) { return false; } }

    public int getDuration() {
        try {
            if (player == null) return -1;
            int st = player.getPlaybackState();
            if (st != Player.STATE_READY && st != Player.STATE_BUFFERING) return -1;
            long d = player.getDuration();
            return d == C.TIME_UNSET ? -1 : (int) d;
        } catch (Throwable t) { return -1; }
    }

    public int getCurrentPosition() {
        try { return player == null ? 0 : (int) player.getCurrentPosition(); } catch (Throwable t) { return 0; }
    }

    public void release() {
        ExoPlayer p = player;
        player = null;
        if (p != null) { try { p.release(); } catch (Throwable ignore) {} }
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        release();
    }

    // عرض الفيديو بنسبته الأصلية داخل المساحة (مثل VideoView)
    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l, h = b - t;
        int fw = w, fh = h;
        if (vw > 0 && vh > 0 && w > 0 && h > 0) {
            float ar = vw * par / vh;
            // الفيديو العمودي (قريب من 9:16) يملأ الشاشة بقصّ بسيط؛ الأفقي والمربع يبقى بنسبته في المنتصف
            boolean fill = ar <= 0.82f;
            boolean wider = (float) w / h > ar;
            if (wider != fill) { fh = h; fw = Math.max(1, Math.round(h * ar)); }
            else { fw = w; fh = Math.max(1, Math.round(w / ar)); }
        }
        int x = (w - fw) / 2, y = (h - fh) / 2;
        tex.measure(MeasureSpec.makeMeasureSpec(Math.max(1, fw), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(Math.max(1, fh), MeasureSpec.EXACTLY));
        tex.layout(x, y, x + Math.max(1, fw), y + Math.max(1, fh));
    }
}
