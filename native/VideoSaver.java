package PKG;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.View;

import androidx.media3.common.Effect;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.audio.AudioProcessor;
import androidx.media3.effect.BitmapOverlay;
import androidx.media3.effect.OverlayEffect;
import androidx.media3.effect.Presentation;
import androidx.media3.effect.TextureOverlay;
import androidx.media3.transformer.Composition;
import androidx.media3.transformer.EditedMediaItem;
import androidx.media3.transformer.EditedMediaItemSequence;
import androidx.media3.transformer.Effects;
import androidx.media3.transformer.ExportException;
import androidx.media3.transformer.ExportResult;
import androidx.media3.transformer.ProgressHolder;
import androidx.media3.transformer.Transformer;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

// حفظ فيديو في المعرض بعلامة ZELO Sport: شعار + اسم صاحب الفيديو + شاشة ختام (ثانيتان).
// الخطوات: تنزيل الملف (0-40%) ثم المعالجة بمكتبة Media3 Transformer (40-95%) ثم النسخ إلى المعرض.
final class VideoSaver {
    interface Cb {
        void progress(int pct);
        void done(String where);
        void fail(String why);
    }

    private static final int W = 720, H = 1280;
    private static final int NAVY = 0xFF0A1033, GOLD = 0xFFF5C35A;
    private static final long MAX_BYTES = 150L * 1024 * 1024;

    // حلقة تقدّم صغيرة
    static final class Ring extends View {
        private int pct = 0;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        Ring(Context c) { super(c); }
        void set(int v) { pct = Math.max(0, Math.min(100, v)); invalidate(); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), s = Math.min(w, h), st = s * 0.09f;
            p.setStyle(Paint.Style.FILL); p.setColor(0xCC0A1033);
            c.drawCircle(w / 2, h / 2, s / 2, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(st); p.setStrokeCap(Paint.Cap.ROUND);
            float m = st * 1.6f;
            r.set((w - s) / 2 + m, (h - s) / 2 + m, (w + s) / 2 - m, (h + s) / 2 - m);
            p.setColor(0x33FFFFFF); c.drawArc(r, 0, 360, false, p);
            p.setColor(GOLD); c.drawArc(r, -90, 360f * pct / 100f, false, p);
            p.setStyle(Paint.Style.FILL); p.setColor(Color.WHITE); p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(s * 0.28f); p.setTypeface(Typeface.DEFAULT_BOLD);
            c.drawText(String.valueOf(pct), w / 2, h / 2 + s * 0.10f, p);
        }
    }

    static void start(final Activity act, final String url, final String handleIn, final Cb cb) {
        final Handler ui = new Handler(Looper.getMainLooper());
        final String handle = handleIn == null || handleIn.trim().length() == 0 ? "@zelo" : handleIn.trim();
        new Thread(new Runnable() { @Override public void run() {
            try {
                File dir = new File(act.getCacheDir(), "dl");
                dir.mkdirs();
                final File src = new File(dir, "src.mp4");
                final File out = new File(dir, "out.mp4");
                final File endPng = new File(dir, "end.png");
                if (out.exists()) out.delete();
                download(url, src, ui, cb);
                final Bitmap overlay = buildOverlay(act, handle);
                Bitmap end = buildEnd(act, handle);
                FileOutputStream fo = new FileOutputStream(endPng);
                end.compress(Bitmap.CompressFormat.PNG, 100, fo);
                fo.close();
                end.recycle();
                ui.post(new Runnable() { @Override public void run() {
                    try { export(act, src, overlay, endPng, out, ui, cb); }
                    catch (Throwable t) { cb.fail("export " + t); }
                } });
            } catch (final Throwable t) {
                ui.post(new Runnable() { @Override public void run() { cb.fail(String.valueOf(t)); } });
            }
        } }).start();
    }

    private static void download(String url, File dst, final Handler ui, final Cb cb) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setInstanceFollowRedirects(true);
        int code = c.getResponseCode();
        if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
        final long total = c.getContentLengthLong();
        if (total > MAX_BYTES) throw new Exception("too large");
        InputStream in = c.getInputStream();
        OutputStream os = new FileOutputStream(dst);
        byte[] buf = new byte[32768];
        long got = 0;
        int last = -1, n;
        while ((n = in.read(buf)) > 0) {
            os.write(buf, 0, n);
            got += n;
            if (got > MAX_BYTES) throw new Exception("too large");
            if (total > 0) {
                final int pc = (int) (got * 40 / total);
                if (pc != last) { last = pc; ui.post(new Runnable() { @Override public void run() { cb.progress(pc); } }); }
            }
        }
        os.close();
        in.close();
        c.disconnect();
        if (dst.length() < 1000) throw new Exception("empty file");
    }

    private static Bitmap logoBitmap(Context ctx) {
        try {
            int id = ctx.getResources().getIdentifier("zelo_logo", "drawable", ctx.getPackageName());
            if (id != 0) {
                Bitmap b = BitmapFactory.decodeResource(ctx.getResources(), id);
                if (b != null) return b;
            }
        } catch (Throwable ignore) {}
        try {
            int id = ctx.getResources().getIdentifier("ic_launcher", "mipmap", ctx.getPackageName());
            if (id != 0) {
                android.graphics.drawable.Drawable d = ctx.getResources().getDrawable(id);
                Bitmap b = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888);
                Canvas c = new Canvas(b);
                d.setBounds(0, 0, 256, 256);
                d.draw(c);
                return b;
            }
        } catch (Throwable ignore) {}
        return null;
    }

    private static void drawLogo(Canvas c, Bitmap logo, float x, float y, float size, float radius, Paint p) {
        RectF rr = new RectF(x, y, x + size, y + size);
        if (logo != null) {
            c.save();
            Path clip = new Path();
            clip.addRoundRect(rr, radius, radius, Path.Direction.CW);
            c.clipPath(clip);
            c.drawBitmap(logo, null, rr, p);
            c.restore();
        } else {
            p.setStyle(Paint.Style.FILL); p.setColor(GOLD);
            c.drawRoundRect(rr, radius, radius, p);
        }
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(size * 0.04f); p.setColor(GOLD);
        c.drawRoundRect(rr, radius, radius, p);
        p.setStyle(Paint.Style.FILL);
    }

    // طبقة شفافة بحجم الإطار: شعار بالأعلى + تحته ZELO Sport + اسم صاحب الفيديو بالأسفل
    private static Bitmap buildOverlay(Context ctx, String handle) {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Bitmap logo = logoBitmap(ctx);
        float lx = 30, ly = 96, ls = 84;
        p.setStyle(Paint.Style.FILL); p.setColor(0x66000000);
        c.drawRoundRect(new RectF(lx - 6, ly - 6, lx + ls + 6, ly + ls + 6), 26, 26, p);
        drawLogo(c, logo, lx, ly, ls, 22, p);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(26);
        p.setShadowLayer(5, 0, 2, 0xCC000000);
        float w1 = p.measureText("ZELO "), w2 = p.measureText("Sport");
        float tx = lx + ls / 2 - (w1 + w2) / 2, ty = ly + ls + 34;
        p.setColor(Color.WHITE); c.drawText("ZELO ", tx, ty, p);
        p.setColor(GOLD); c.drawText("Sport", tx + w1, ty, p);
        p.clearShadowLayer();
        p.setTextSize(27);
        String hnd = handle.length() > 22 ? handle.substring(0, 21) + "..." : handle;
        p.setShadowLayer(5, 0, 2, 0xCC000000);
        p.setColor(Color.WHITE);
        float hw = p.measureText(hnd);
        c.drawText(hnd, lx + ls / 2 - hw / 2, ty + 38, p);
        p.clearShadowLayer();
        return b;
    }

    // شاشة الختام: شعار + ZELO فوق SPORT + شريط اسم المستخدم + zelosport.net
    private static Bitmap buildEnd(Context ctx, String handle) {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        c.drawColor(NAVY);
        p.setShader(new RadialGradient(W * 0.9f, 0, 520, 0x663C78FF, 0x003C78FF, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, p);
        p.setShader(new RadialGradient(W * 0.1f, H * 0.95f, 600, 0x55F5C35A, 0x00F5C35A, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H, p);
        p.setShader(null);
        Bitmap logo = logoBitmap(ctx);
        float ls = 270, lx = (W - ls) / 2, ly = 250;
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); p.setColor(0x44F5C35A);
        c.drawRoundRect(new RectF(lx - 22, ly - 22, lx + ls + 22, ly + ls + 22), 82, 82, p);
        p.setStyle(Paint.Style.FILL);
        drawLogo(c, logo, lx, ly, ls, 64, p);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextAlign(Paint.Align.CENTER);
        p.setLetterSpacing(0.22f);
        p.setTextSize(86); p.setColor(Color.WHITE);
        c.drawText("ZELO", W / 2f + 10, 640, p);
        p.setLetterSpacing(0.40f);
        p.setTextSize(52); p.setColor(GOLD);
        c.drawText("SPORT", W / 2f + 12, 735, p);
        p.setLetterSpacing(0f);
        // شريط اسم المستخدم
        float px0 = 100, py0 = 850, px1 = W - 100, py1 = 944;
        p.setStyle(Paint.Style.FILL); p.setColor(0xFFF5F6FA);
        c.drawRoundRect(new RectF(px0, py0, px1, py1), 30, 30, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(5); p.setColor(GOLD);
        c.drawRoundRect(new RectF(px0, py0, px1, py1), 30, 30, p);
        p.setStyle(Paint.Style.FILL); p.setColor(NAVY);
        c.drawRoundRect(new RectF(px0 + 16, py0 + 14, px1 - 104, py1 - 14), 20, 20, p);
        float cy = (py0 + py1) / 2;
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4.5f); p.setColor(Color.WHITE); p.setStrokeCap(Paint.Cap.ROUND);
        c.drawCircle(px0 + 52, cy - 3, 12, p);
        c.drawLine(px0 + 61, cy + 6, px0 + 72, cy + 18, p);
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER); p.setTextSize(34); p.setColor(Color.WHITE);
        String hnd = handle.length() > 22 ? handle.substring(0, 21) + "..." : handle;
        c.drawText(hnd, (px0 + 80 + px1 - 104) / 2f, cy + 12, p);
        drawLogo(c, logo, px1 - 88, cy - 30, 60, 15, p);
        p.setTextSize(26); p.setColor(0xFFBEC4E1); p.setTypeface(Typeface.DEFAULT);
        c.drawText("zelosport.net", W / 2f, 1090, p);
        p.setColor(GOLD);
        c.drawRect(0, H - 10, W, H, p);
        return b;
    }

    private static void export(final Activity act, File src, Bitmap overlay, File endPng, final File out, final Handler ui, final Cb cb) throws Exception {
        ArrayList<TextureOverlay> ovs = new ArrayList<TextureOverlay>();
        ovs.add(BitmapOverlay.createStaticBitmapOverlay(overlay));
        ArrayList<Effect> fx1 = new ArrayList<Effect>();
        fx1.add(Presentation.createForWidthAndHeight(W, H, Presentation.LAYOUT_SCALE_TO_FIT));
        fx1.add(new OverlayEffect(ovs));
        EditedMediaItem video = new EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(src)))
            .setEffects(new Effects(new ArrayList<AudioProcessor>(), fx1)).build();
        ArrayList<Effect> fx2 = new ArrayList<Effect>();
        fx2.add(Presentation.createForWidthAndHeight(W, H, Presentation.LAYOUT_SCALE_TO_FIT));
        MediaItem endMi = new MediaItem.Builder().setUri(Uri.fromFile(endPng)).setImageDurationMs(2000).build();
        EditedMediaItem end = new EditedMediaItem.Builder(endMi).setFrameRate(30)
            .setEffects(new Effects(new ArrayList<AudioProcessor>(), fx2)).build();
        Composition comp = new Composition.Builder(new EditedMediaItemSequence.Builder(video, end).build())
            .experimentalSetForceAudioTrack(true).build();
        final boolean[] fin = { false };
        final Transformer t = new Transformer.Builder(act)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .addListener(new Transformer.Listener() {
                @Override public void onCompleted(Composition composition, ExportResult exportResult) {
                    fin[0] = true;
                    cb.progress(96);
                    try { cb.done(toGallery(act, out)); } catch (Throwable e) { cb.fail("gallery " + e); }
                }
                @Override public void onError(Composition composition, ExportResult exportResult, ExportException e) {
                    fin[0] = true;
                    cb.fail("transform " + e.getErrorCodeName());
                }
            }).build();
        t.start(comp, out.getAbsolutePath());
        final ProgressHolder ph = new ProgressHolder();
        ui.postDelayed(new Runnable() { @Override public void run() {
            if (fin[0]) return;
            try {
                if (t.getProgress(ph) == Transformer.PROGRESS_STATE_AVAILABLE) cb.progress(40 + ph.progress * 55 / 100);
            } catch (Throwable ignore) {}
            ui.postDelayed(this, 400);
        } }, 400);
    }

    private static String toGallery(Activity act, File f) throws Exception {
        String name = "ZELO_Sport_" + System.currentTimeMillis() + ".mp4";
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues v = new ContentValues();
            v.put(MediaStore.Video.Media.DISPLAY_NAME, name);
            v.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
            v.put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/ZELO Sport");
            v.put(MediaStore.Video.Media.IS_PENDING, 1);
            Uri u = act.getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v);
            if (u == null) throw new Exception("insert");
            OutputStream os = act.getContentResolver().openOutputStream(u);
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            in.close(); os.close();
            ContentValues v2 = new ContentValues();
            v2.put(MediaStore.Video.Media.IS_PENDING, 0);
            act.getContentResolver().update(u, v2, null, null);
            return "gallery";
        }
        File dir = act.getExternalFilesDir(Environment.DIRECTORY_MOVIES);
        if (dir == null) throw new Exception("no dir");
        dir.mkdirs();
        File o = new File(dir, name);
        java.io.FileInputStream in = new java.io.FileInputStream(f);
        FileOutputStream os = new FileOutputStream(o);
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
        in.close(); os.close();
        return o.getAbsolutePath();
    }
}
