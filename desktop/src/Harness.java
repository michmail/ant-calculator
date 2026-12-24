import ru.antlegion.helper.ui.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import javax.imageio.ImageIO;

/** Виртуальный телефон для проверки экранов: кадры, касания, снимки. */
public class Harness {
    public final AppCore core;
    public final Shell shell;
    public final Ui ui = new Ui();
    public float W, H;
    public long now = 1000;
    public final J2dGfx measure = new J2dGfx(2, 2, 1);
    public final List<String> toasts = new ArrayList<String>();
    public boolean overlay;
    public boolean modRunning, overlayAllowed = true, collapsed, stopped, capRunning;
    public String clip;
    public final TreeMap<Long, Runnable> timers = new TreeMap<Long, Runnable>();
    public final HashMap<String, String> prefs = new HashMap<String, String>();
    private long seq;
    private final java.util.IdentityHashMap<Runnable, Long> keys = new java.util.IdentityHashMap<Runnable, Long>();

    public Harness(float w, float h, boolean overlay, boolean dark) {
        this.W = w;
        this.H = h;
        this.overlay = overlay;
        prefs.put("mod.dark", dark ? "1" : "0");
        core = new AppCore(new AppCore.Store() {
            public String get(String k, String d) { String v = prefs.get(k); return v == null ? d : v; }
            public void put(String k, String v) { prefs.put(k, v); }
        }, new AppCore.Clock() {
            public void post(Runnable r, long delay) {
                long key = (now + delay) * 1000 + (seq++ % 1000);
                timers.put(key, r);
                keys.put(r, key);
            }
            public void cancel(Runnable r) {
                Long k = keys.remove(r);
                if (k != null) timers.remove(k);
            }
            public long now() { return now; }
        });
        shell = new Shell(core, new Shell.Platform() {
            public boolean isOverlay() { return Harness.this.overlay; }
            public void openUrl(String url) { toasts.add("URL " + url); }
            public void toast(String t) { toasts.add(t); }
            public boolean modRunning() { return modRunning; }
            public boolean overlayAllowed() { return overlayAllowed; }
            public void modStart() { modRunning = true; toasts.add("modStart"); }
            public void modStop() { modRunning = false; stopped = true; }
            public void collapse() { collapsed = true; }
            public void requestOverlayPermission() { toasts.add("perm"); }
            public void requestBatterySettings() { toasts.add("battery"); }
            public String version() { return "1.0"; }
            public void copyText(String t) { clip = t; }
            public String pasteText() { return clip; }
            public boolean captureRunning() { return capRunning; }
            public void captureStart() { capRunning = true; toasts.add("captureStart"); }
            public void captureStop() { capRunning = false; toasts.add("captureStop"); }
            public void captureSnapshot() { toasts.add("captureSnapshot"); }
            public String captureStatus() { return capRunning ? "Захват идёт: 1080×2400" : "Захват выключен"; }
            public void captureDeleteSnapshots() { toasts.add("удалить снимки"); }
        });
        ui.recordHits = true;
        frame(false);
    }

    /** Проиграть таймеры на ms миллисекунд виртуального времени. */
    public void advance(long ms) {
        long end = now + ms;
        while (!timers.isEmpty() && timers.firstKey() <= end * 1000 + 999) {
            Map.Entry<Long, Runnable> e = timers.pollFirstEntry();
            keys.remove(e.getValue());
            now = Math.max(now, e.getKey() / 1000);
            e.getValue().run();
        }
        now = end;
    }

    public void frame(boolean draw) {
        ui.runFrame(shell, measure, W, H, draw);
        core.saveIfChanged();
    }

    public void tap(float x, float y) {
        ui.pointerDown(x, y, now);
        frame(false);
        now += 40;
        ui.pointerUp(x, y, now);
        frame(false);
        frame(false);
    }

    public boolean tapLabel(String label) {
        frame(false);
        Ui.Hit best = null;
        for (Ui.Hit h : ui.hits) if (h.label.equals(label)) best = h;
        if (best == null) return false;
        tap(best.x + best.w / 2, best.y + best.h / 2);
        return true;
    }

    public boolean has(String label) {
        frame(false);
        for (Ui.Hit h : ui.hits) if (h.label.equals(label)) return true;
        return false;
    }

    public void drag(float x1, float y1, float x2, float y2) {
        ui.pointerDown(x1, y1, now);
        frame(false);
        int n = 8;
        for (int i = 1; i <= n; i++) {
            now += 16;
            ui.pointerMove(x1 + (x2 - x1) * i / n, y1 + (y2 - y1) * i / n, now);
            frame(false);
        }
        ui.pointerUp(x2, y2, now);
        frame(false);
    }

    public void key(String k) {
        tapLabel(k);
    }

    public void typeNumber(String digits) {
        for (char c : digits.toCharArray()) {
            if (c == '.') tapLabel(".");
            else tapLabel(String.valueOf(c));
        }
    }

    public BufferedImage shot() {
        J2dGfx g = new J2dGfx((int) W, (int) H, 2f);
        ui.runFrame(shell, g, W, H, true);
        ui.flushTo(g);
        core.saveIfChanged();
        return g.img;
    }

    public void save(String name) throws Exception {
        File d = new File("/home/claude/ant-android/desktop/out/shots");
        d.mkdirs();
        ImageIO.write(shot(), "png", new File(d, name + ".png"));
    }

    public static float hitY(Harness h, String label) {
        h.frame(false);
        for (Ui.Hit x : h.ui.hits) if (x.label.equals(label)) return x.y;
        return -1;
    }
}
