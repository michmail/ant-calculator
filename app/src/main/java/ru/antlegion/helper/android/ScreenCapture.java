package ru.antlegion.helper.android;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.DisplayMetrics;
import android.view.WindowManager;

import java.io.File;
import java.nio.ByteBuffer;
import java.util.Locale;

import ru.antlegion.helper.ui.AppCore;

/**
 * Захват экрана (MediaProjection) — основа для будущего ИИ-помощника.
 *
 * Что делает: держит VirtualDisplay, который отражает весь экран в ImageReader, и хранит самый свежий кадр.
 * Кадр превращается в Bitmap только по запросу ({@link #latestBitmap()}, {@link #grabFresh}), поэтому в покое
 * захват почти ничего не стоит. Ничего не нажимает и никуда не отправляет.
 *
 * Для будущего ИИ: подпишитесь через {@link #grabFresh} или вызывайте {@link #latestBitmap()}; координаты кадра
 * связаны с экраном множителем {@link #scale()} (кадр уменьшается, если длинная сторона больше MAX_SIDE).
 */
public final class ScreenCapture {
    /** Получатель кадра; вызывается в основном потоке. bmp == null — кадра нет. */
    public interface FrameListener {
        void onFrame(Bitmap bmp);
    }

    private static final int MAX_SIDE = 1600;
    private static final int MAX_IMAGES = 3;

    private static final ScreenCapture INSTANCE = new ScreenCapture();

    public static ScreenCapture get() {
        return INSTANCE;
    }

    private final Object lock = new Object();
    private final Handler main = new Handler(Looper.getMainLooper());
    private HandlerThread thread;
    private Handler bg;

    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private Image held;
    private volatile boolean active;
    private volatile long frames;
    private int width, height, dpi;
    private float scale = 1f;
    private volatile String error = "";

    private ScreenCapture() {}

    public boolean isActive() {
        return active;
    }

    public long frames() {
        return frames;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    /** Во сколько раз кадр меньше реального экрана (1 — один к одному). */
    public float scale() {
        return scale;
    }

    public String status() {
        if (active) return "Захват идёт: " + width + "×" + height + (scale < 0.999f ? " (уменьшено)" : "");
        return error.length() > 0 ? "Захват выключен. " + error : "Захват выключен";
    }

    private void notifyChanged(final Context c) {
        main.post(new Runnable() {
            @Override
            public void run() {
                try {
                    App.core(c).invalidate();
                } catch (RuntimeException ignored) {
                }
            }
        });
    }

    // ------------------------------------------------------------------ запуск и остановка

    /** Вызывать из службы после startForeground(type=mediaProjection). */
    @SuppressWarnings("deprecation")
    public synchronized boolean start(final Context c, int resultCode, Intent data) {
        stopInternal();
        error = "";
        try {
            MediaProjectionManager mpm = (MediaProjectionManager) c.getSystemService(Context.MEDIA_PROJECTION_SERVICE);
            projection = mpm.getMediaProjection(resultCode, data);
            if (projection == null) {
                error = "Система не выдала доступ к экрану.";
                notifyChanged(c);
                return false;
            }
            thread = new HandlerThread("ant-capture");
            thread.start();
            bg = new Handler(thread.getLooper());
            // с Android 14 обратный вызов нужно зарегистрировать до создания VirtualDisplay
            final Context app = c.getApplicationContext();
            projection.registerCallback(new MediaProjection.Callback() {
                @Override
                public void onStop() {
                    // пользователь остановил показ экрана в системе (значок в строке состояния)
                    stopFromSystem(app);
                }
            }, bg);
            readSize(c);
            reader = newReader();
            display = projection.createVirtualDisplay("ant-capture", width, height, dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.getSurface(), null, bg);
            active = true;
            frames = 0;
        } catch (RuntimeException e) {
            error = "Не удалось начать захват: " + e.getClass().getSimpleName();
            stopInternal();
            notifyChanged(c);
            return false;
        }
        notifyChanged(c);
        return true;
    }

    private void stopFromSystem(Context app) {
        synchronized (this) {
            if (!active) return;
            stopInternal();
        }
        try {
            app.startService(new Intent(app, CaptureService.class).setAction(CaptureService.ACTION_STOP));
        } catch (RuntimeException ignored) {
        }
        notifyChanged(app);
    }

    public synchronized void stop(Context c) {
        stopInternal();
        notifyChanged(c);
    }

    private void stopInternal() {
        active = false;
        try {
            if (display != null) display.release();
        } catch (RuntimeException ignored) {
        }
        display = null;
        synchronized (lock) {
            if (held != null) {
                try {
                    held.close();
                } catch (RuntimeException ignored) {
                }
                held = null;
            }
        }
        try {
            if (reader != null) reader.close();
        } catch (RuntimeException ignored) {
        }
        reader = null;
        try {
            if (projection != null) projection.stop();
        } catch (RuntimeException ignored) {
        }
        projection = null;
        if (thread != null) thread.quitSafely();
        thread = null;
        bg = null;
    }

    /** Экран повернулся или изменился размер: подстроить кадр. */
    public synchronized void onScreenChanged(Context c) {
        if (!active || display == null) return;
        try {
            int ow = width, oh = height;
            readSize(c);
            if (ow == width && oh == height) return;
            ImageReader old = reader;
            reader = newReader();
            display.resize(width, height, dpi);
            display.setSurface(reader.getSurface());
            synchronized (lock) {
                if (held != null) {
                    held.close();
                    held = null;
                }
            }
            if (old != null) old.close();
        } catch (RuntimeException e) {
            error = "Не удалось подстроить захват под поворот экрана.";
        }
    }

    @SuppressWarnings("deprecation")
    private void readSize(Context c) {
        WindowManager wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
        int w, h;
        DisplayMetrics dm = new DisplayMetrics();
        if (Build.VERSION.SDK_INT >= 30) {
            android.graphics.Rect b = wm.getMaximumWindowMetrics().getBounds();
            w = b.width();
            h = b.height();
            dm = c.getResources().getDisplayMetrics();
        } else {
            wm.getDefaultDisplay().getRealMetrics(dm);
            w = dm.widthPixels;
            h = dm.heightPixels;
        }
        dpi = dm.densityDpi;
        int longSide = Math.max(w, h);
        scale = longSide > MAX_SIDE ? MAX_SIDE / (float) longSide : 1f;
        width = Math.max(2, Math.round(w * scale));
        height = Math.max(2, Math.round(h * scale));
    }

    private ImageReader newReader() {
        ImageReader r = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, MAX_IMAGES);
        r.setOnImageAvailableListener(new ImageReader.OnImageAvailableListener() {
            @Override
            public void onImageAvailable(ImageReader rd) {
                try {
                    Image n = rd.acquireLatestImage();
                    if (n == null) return;
                    synchronized (lock) {
                        if (held != null) held.close();
                        held = n;
                        frames++;
                    }
                } catch (RuntimeException ignored) {
                }
            }
        }, bg);
        return r;
    }

    // ------------------------------------------------------------------ кадры

    /** Самый свежий кадр как Bitmap (копия) или null, если кадров ещё не было. Можно вызывать из любого потока. */
    public Bitmap latestBitmap() {
        synchronized (lock) {
            if (held == null) return null;
            try {
                return toBitmap(held);
            } catch (RuntimeException | OutOfMemoryError e) {
                return null;
            }
        }
    }

    /** Отработанные кадры, которые можно заполнить заново (под lock). */
    private final java.util.ArrayList<Bitmap> spare = new java.util.ArrayList<Bitmap>();
    /** Промежуточный кадр с отступами строк (под lock). */
    private Bitmap padded;

    /** Вернуть отработанный кадр: память не выделяется заново на каждую проверку экрана. */
    void reuse(Bitmap b) {
        synchronized (lock) {
            if (b.isRecycled() || spare.contains(b)) return;
            if (spare.size() < 2 && b.getWidth() == width && b.getHeight() == height) spare.add(b);
            else b.recycle();
        }
    }

    private Bitmap toBitmap(Image img) {
        Image.Plane p = img.getPlanes()[0];
        ByteBuffer buf = p.getBuffer();
        int ps = p.getPixelStride(), rs = p.getRowStride();
        int w = img.getWidth(), h = img.getHeight();
        int full = rs / ps;
        Bitmap out = null;
        while (out == null && !spare.isEmpty()) {
            Bitmap b = spare.remove(spare.size() - 1);
            if (b.getWidth() == w && b.getHeight() == h) out = b;
            else b.recycle();
        }
        if (out == null) out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        buf.rewind();
        if (full == w) {
            out.copyPixelsFromBuffer(buf);
        } else {
            if (padded == null || padded.getWidth() != full || padded.getHeight() != h) {
                if (padded != null) padded.recycle();
                padded = Bitmap.createBitmap(full, h, Bitmap.Config.ARGB_8888);
            }
            padded.copyPixelsFromBuffer(buf);
            new android.graphics.Canvas(out).drawBitmap(padded, 0, 0, null);
        }
        return out;
    }

    /**
     * Дождаться нового кадра (после того как экран изменился — например, спрятали шарик) и отдать его в основном потоке.
     * Если новых кадров нет дольше timeoutMs (экран не менялся), отдаётся последний.
     */
    public void grabFresh(final long timeoutMs, final FrameListener l) {
        final Handler h = bg;
        if (!active || h == null) {
            main.post(new Runnable() {
                @Override
                public void run() {
                    l.onFrame(null);
                }
            });
            return;
        }
        final long before = frames, until = System.currentTimeMillis() + timeoutMs;
        h.post(new Runnable() {
            @Override
            public void run() {
                if (active && frames == before && System.currentTimeMillis() < until) {
                    Handler hh = bg;
                    if (hh != null) hh.postDelayed(this, 40L);
                    return;
                }
                final Bitmap b = active ? latestBitmap() : null;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        l.onFrame(b);
                    }
                });
            }
        });
    }

    // ------------------------------------------------------------------ файлы прошлых версий

    /**
     * Удаляет снимки приложения (только свои): all=true — все, иначе только старше суток. Возвращает, сколько удалено.
     * Вызывать не из основного потока.
     */
    public static int cleanSnapshots(Context c, boolean all) {
        int n = 0;
        long cutoff = System.currentTimeMillis() / 1000L - 86400L;
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                String sel = MediaStore.Images.Media.RELATIVE_PATH + " LIKE ? AND " + MediaStore.Images.Media.DISPLAY_NAME + " LIKE ?"
                    + (all ? "" : " AND " + MediaStore.Images.Media.DATE_ADDED + " < ?");
                for (String app : new String[] {"MIVIX", "AntHelper"}) {
                    String[] args = all ? new String[] {"Pictures/" + app + "%", app + "_%"}
                        : new String[] {"Pictures/" + app + "%", app + "_%", String.valueOf(cutoff)};
                    n += c.getContentResolver().delete(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, sel, args);
                }
            } else {
                File dir = c.getExternalFilesDir(Environment.DIRECTORY_PICTURES);
                File[] fs = dir == null ? null : dir.listFiles();
                if (fs != null) {
                    for (File f : fs) {
                        if ((f.getName().startsWith("MIVIX_") || f.getName().startsWith("AntHelper_")) && (all || f.lastModified() < cutoff * 1000L) && f.delete()) n++;
                    }
                }
            }
        } catch (RuntimeException ignored) {
        }
        return n;
    }
}
