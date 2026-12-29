package PKG;

import android.app.Activity;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import androidx.media3.common.Effect;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.audio.AudioProcessor;
import androidx.media3.effect.Presentation;
import androidx.media3.transformer.Composition;
import androidx.media3.transformer.DefaultEncoderFactory;
import androidx.media3.transformer.EditedMediaItem;
import androidx.media3.transformer.Effects;
import androidx.media3.transformer.ExportException;
import androidx.media3.transformer.ExportResult;
import androidx.media3.transformer.Transformer;
import androidx.media3.transformer.VideoEncoderSettings;

import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

// تجهيز الفيديو قبل الرفع: تصغير إلى 720p (H.264 بمعدل بت معقول) ثم نقل moov إلى بداية الملف
// ليبدأ التشغيل فورًا أثناء التحميل. عند أي فشل يرجع الملف الأصلي كما هو (الرفع لا يتعطل أبدًا).
// يُستدعى من خيط خلفي فقط (ليس من الخيط الرئيسي).
public final class VideoPrep {
    private VideoPrep() {}

    public interface Note { void on(String stage); }

    // وصف مختصر لآخر تجهيز (للتشخيص أثناء الاختبار)
    public static volatile String last = "";

    private static final long SKIP_BELOW = 6L * 1024 * 1024; // ملف أصغر من 6MB ومقاسه صغير: لا نعيد ترميزه

    // يرجع Uri للملف الجاهز (ملف في cache) أو الأصلي إن فشل شيء
    public static Uri prepare(final Activity act, Uri src, Note note) {
        try {
            File dir = new File(act.getCacheDir(), "vprep");
            dir.mkdirs();
            cleanOld(dir);
            long id = System.currentTimeMillis();
            File raw = new File(dir, "in_" + id + ".mp4");
            // 1) نسخ المصدر إلى ملف محلي (لازم لإعادة الكتابة)
            InputStream in = act.getContentResolver().openInputStream(src);
            if (in == null) return src;
            OutputStream os = new java.io.FileOutputStream(raw);
            byte[] b = new byte[64 * 1024]; int n;
            while ((n = in.read(b)) > 0) os.write(b, 0, n);
            os.close(); in.close();

            int w = 0, h = 0, rot = 0;
            try {
                MediaMetadataRetriever mr = new MediaMetadataRetriever();
                mr.setDataSource(raw.getAbsolutePath());
                String sw = mr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH);
                String sh = mr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT);
                String sr = mr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION);
                mr.release();
                if (sw != null) w = Integer.parseInt(sw);
                if (sh != null) h = Integer.parseInt(sh);
                if (sr != null) rot = Integer.parseInt(sr);
            } catch (Throwable ignore) {}
            if (rot == 90 || rot == 270) { int t = w; w = h; h = t; } // المقاس كما يظهر للمشاهد
            int shortSide = Math.min(w, h);

            File current = raw;
            String how = "أصلي " + (raw.length() / 104857) / 10.0 + "MB " + w + "x" + h;
            boolean needReencode = shortSide <= 0 || shortSide > 730 || raw.length() > SKIP_BELOW * 2;
            if (shortSide > 0 && shortSide <= 730 && raw.length() <= SKIP_BELOW) needReencode = false;

            if (needReencode) {
                if (note != null) note.on("prep");
                File enc = new File(dir, "enc_" + id + ".mp4");
                // الارتفاع المطلوب: الجانب القصير 720
                int outH;
                if (w > 0 && h > 0) outH = (h >= w) ? Math.min(h, 1280) : Math.min(h, 720);
                else outH = 0;
                if (encode(act, raw, enc, outH) && enc.length() > 10000 && enc.length() < raw.length()) {
                    current = enc;
                    how = "ضغط " + (raw.length() / 104857) / 10.0 + "→" + (enc.length() / 104857) / 10.0 + "MB";
                } else how += " (فشل الضغط)";
            }
            // 2) moov إلى البداية
            File fast = new File(dir, "up_" + id + ".mp4");
            try {
                if (faststart(current, fast)) { current = fast; how += " + سريع"; }
                else how += " (بدون تعديل البداية)";
            } catch (Throwable e) { how += " (خطأ بداية: " + e.getClass().getSimpleName() + ")"; }
            last = how;
            return Uri.fromFile(current);
        } catch (Throwable e) {
            last = "فشل التجهيز: " + e.getClass().getSimpleName();
            return src;
        }
    }

    private static void cleanOld(File dir) {
        try {
            File[] fs = dir.listFiles();
            if (fs == null) return;
            long now = System.currentTimeMillis();
            for (File f : fs) if (now - f.lastModified() > 2L * 3600 * 1000) f.delete();
        } catch (Throwable ignore) {}
    }

    private static boolean encode(final Activity act, final File in, final File out, final int outH) {
        final CountDownLatch done = new CountDownLatch(1);
        final boolean[] ok = { false };
        final Transformer[] tt = new Transformer[1];
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override public void run() {
                try {
                    ArrayList<Effect> fx = new ArrayList<Effect>();
                    if (outH > 0) fx.add(Presentation.createForHeight(outH));
                    EditedMediaItem item = new EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(in)))
                        .setEffects(new Effects(new ArrayList<AudioProcessor>(), fx)).build();
                    VideoEncoderSettings vs = new VideoEncoderSettings.Builder().setBitrate(2500000).build();
                    DefaultEncoderFactory ef = new DefaultEncoderFactory.Builder(act).setRequestedVideoEncoderSettings(vs).build();
                    Transformer t = new Transformer.Builder(act)
                        .setVideoMimeType(MimeTypes.VIDEO_H264)
                        .setEncoderFactory(ef)
                        .addListener(new Transformer.Listener() {
                            @Override public void onCompleted(Composition c, ExportResult r) { ok[0] = true; done.countDown(); }
                            @Override public void onError(Composition c, ExportResult r, ExportException e) { done.countDown(); }
                        }).build();
                    tt[0] = t;
                    t.start(item, out.getAbsolutePath());
                } catch (Throwable e) { done.countDown(); }
            }
        });
        try {
            if (!done.await(240, TimeUnit.SECONDS)) {
                new Handler(Looper.getMainLooper()).post(new Runnable() { @Override public void run() { try { if (tt[0] != null) tt[0].cancel(); } catch (Throwable ignore) {} } });
                return false;
            }
        } catch (InterruptedException e) { return false; }
        return ok[0];
    }

    // ---- نقل moov إلى البداية (faststart) ----
    // يقرأ صناديق المستوى الأعلى: ftyp ... mdat ... moov  ثم يكتب ftyp + moov(معدّل الإزاحات) + باقي الصناديق.
    // يرجع false (دون كتابة ناتج صالح) إن كان moov في البداية أصلًا أو كان الملف غير مفهوم.
    public static boolean faststart(File src, File dst) throws Exception {
        RandomAccessFile f = new RandomAccessFile(src, "r");
        try {
            long len = f.length();
            long pos = 0;
            long ftypS = -1, ftypL = 0, moovS = -1, moovL = 0, mdatS = -1;
            ArrayList<long[]> others = new ArrayList<long[]>(); // صناديق أخرى {بداية، طول}
            while (pos + 8 <= len) {
                f.seek(pos);
                long sz = f.readInt() & 0xFFFFFFFFL;
                byte[] t = new byte[4]; f.readFully(t);
                String type = new String(t, "ISO-8859-1");
                long hdr = 8;
                if (sz == 1) { sz = f.readLong(); hdr = 16; }
                else if (sz == 0) sz = len - pos;
                if (sz < hdr || pos + sz > len) return false;
                if (type.equals("ftyp")) { ftypS = pos; ftypL = sz; }
                else if (type.equals("moov")) { moovS = pos; moovL = sz; }
                else if (type.equals("mdat")) { if (mdatS < 0) mdatS = pos; others.add(new long[] { pos, sz }); }
                else others.add(new long[] { pos, sz });
                pos += sz;
            }
            if (ftypS != 0 || moovS < 0 || mdatS < 0) return false;
            if (moovS < mdatS) return false; // moov أصلًا في البداية
            byte[] moov = new byte[(int) moovL];
            f.seek(moovS); f.readFully(moov);
            // الإزاحة الجديدة لكل بيانات mdat: تزيد بطول moov (لأن moov ينتقل قبل mdat)
            // ترتيب الكتابة: ftyp, moov, ثم باقي الصناديق بترتيبها الأصلي (من غير moov)؛ الصناديق بين ftyp وmdat الأولى تبقى قبل mdat
            // الإزاحة المطلقة القديمة تتغير بمقدار moovL فقط إذا كانت بعد موضع إدراج moov
            // موضع الإدراج الجديد: مباشرة بعد ftyp ⇒ كل ما كان بعد ftyp يتزحزح +moovL (ما عدا moov نفسه الذي كان بعد mdat، وحذفه لا يؤثر على ما قبله)
            if (!patchOffsets(moov, moovL)) return false;
            OutputStream os = new java.io.BufferedOutputStream(new java.io.FileOutputStream(dst), 256 * 1024);
            try {
                copyRange(f, ftypS, ftypL, os);
                os.write(moov);
                for (long[] o : others) {
                    if (o[0] == ftypS) continue;
                    copyRange(f, o[0], o[1], os);
                }
            } finally { os.close(); }
            return dst.length() == len; // نفس الحجم تمامًا
        } finally { f.close(); }
    }

    private static void copyRange(RandomAccessFile f, long start, long size, OutputStream os) throws Exception {
        f.seek(start);
        byte[] b = new byte[256 * 1024];
        long left = size;
        while (left > 0) {
            int n = f.read(b, 0, (int) Math.min(b.length, left));
            if (n <= 0) throw new Exception("eof");
            os.write(b, 0, n);
            left -= n;
        }
    }

    // يزيد كل قيم stco/co64 بمقدار delta. يبحث بشكل متكرر داخل الصناديق الحاوية.
    private static boolean patchOffsets(byte[] m, long delta) {
        return walk(m, 8, m.length, delta);
    }

    private static boolean walk(byte[] m, int from, int to, long delta) {
        int p = from;
        while (p + 8 <= to) {
            long sz = ((m[p] & 0xFFL) << 24) | ((m[p + 1] & 0xFFL) << 16) | ((m[p + 2] & 0xFFL) << 8) | (m[p + 3] & 0xFFL);
            String t = new String(m, p + 4, 4, java.nio.charset.Charset.forName("ISO-8859-1"));
            int hdr = 8;
            if (sz == 1) return false; // صندوق ضخم داخل moov: غير متوقع
            if (sz < 8 || p + sz > to) return false;
            int end = (int) (p + sz);
            if (t.equals("trak") || t.equals("mdia") || t.equals("minf") || t.equals("stbl") || t.equals("edts")) {
                if (!walk(m, p + hdr, end, delta)) return false;
            } else if (t.equals("stco")) {
                int q = p + 12; // version/flags 4 + count 4
                long cnt = rd32(m, p + 12);
                q = p + 16;
                if (q + cnt * 4 > end) return false;
                for (long i = 0; i < cnt; i++) {
                    long v = rd32(m, q) + delta;
                    if (v > 0xFFFFFFFFL) return false;
                    wr32(m, q, v); q += 4;
                }
            } else if (t.equals("co64")) {
                long cnt = rd32(m, p + 12);
                int q = p + 16;
                if (q + cnt * 8 > end) return false;
                for (long i = 0; i < cnt; i++) {
                    long v = rd64(m, q) + delta;
                    wr64(m, q, v); q += 8;
                }
            }
            p = end;
        }
        return true;
    }

    private static long rd32(byte[] m, int p) { return ((m[p] & 0xFFL) << 24) | ((m[p + 1] & 0xFFL) << 16) | ((m[p + 2] & 0xFFL) << 8) | (m[p + 3] & 0xFFL); }
    private static void wr32(byte[] m, int p, long v) { m[p] = (byte) (v >> 24); m[p + 1] = (byte) (v >> 16); m[p + 2] = (byte) (v >> 8); m[p + 3] = (byte) v; }
    private static long rd64(byte[] m, int p) { return (rd32(m, p) << 32) | rd32(m, p + 4); }
    private static void wr64(byte[] m, int p, long v) { wr32(m, p, v >>> 32); wr32(m, p + 4, v & 0xFFFFFFFFL); }
}
