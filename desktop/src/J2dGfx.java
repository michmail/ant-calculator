import ru.antlegion.helper.ui.Gfx;
import java.awt.*;
import java.awt.font.FontRenderContext;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;

/** Java2D-реализация Gfx для проверки экранов картинками на компьютере. */
public class J2dGfx implements Gfx {
    public final BufferedImage img;
    private final Graphics2D g;
    private final float scale;
    private static Font base;
    private final java.util.HashMap<String, Font> fonts = new java.util.HashMap<String, Font>();
    private final FontRenderContext frc = new FontRenderContext(null, true, true);

    static {
        try {
            base = Font.createFont(Font.TRUETYPE_FONT, new File("/usr/share/fonts/truetype/google-fonts/ofl/roboto/Roboto[wdth,wght].ttf"));
        } catch (Exception e) {
            base = new Font("SansSerif", Font.PLAIN, 12);
        }
    }

    public J2dGfx(int wDp, int hDp, float scale) {
        this.scale = scale;
        img = new BufferedImage(Math.round(wDp * scale), Math.round(hDp * scale), BufferedImage.TYPE_INT_ARGB);
        g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.scale(scale, scale);
    }

    private Font font(float size, boolean bold) {
        String k = size + (bold ? "b" : "n");
        Font f = fonts.get(k);
        if (f == null) {
            f = base.deriveFont(bold ? Font.BOLD : Font.PLAIN, size);
            fonts.put(k, f);
        }
        return f;
    }

    private static Color col(int c) {
        return new Color((c >> 16) & 255, (c >> 8) & 255, c & 255, (c >>> 24) & 255);
    }

    public void save() { stack.add(new Object[] {g.getClip(), g.getTransform()}); }
    private final java.util.ArrayList<Object[]> stack = new java.util.ArrayList<Object[]>();
    public void restore() {
        Object[] o = stack.remove(stack.size() - 1);
        g.setClip((Shape) o[0]);
        g.setTransform((AffineTransform) o[1]);
    }
    public void clipRect(float x, float y, float w, float h) { g.clip(new Rectangle2D.Float(x, y, w, h)); }
    public void appIcon(float x, float y, float size) {
        g.setColor(col(0xFFFFB21F));
        g.fill(new RoundRectangle2D.Float(x, y, size, size, size * 0.22f, size * 0.22f));
        g.setColor(col(0xFF2B1906));
        g.fill(new Ellipse2D.Float(x + size * 0.28f, y + size * 0.28f, size * 0.44f, size * 0.44f));
    }
    public void fillRect(float x, float y, float w, float h, int c) { g.setColor(col(c)); g.fill(new Rectangle2D.Float(x, y, w, h)); }
    public void fillRoundRect(float x, float y, float w, float h, float r, int c) {
        g.setColor(col(c)); g.fill(new RoundRectangle2D.Float(x, y, w, h, r * 2, r * 2));
    }
    public void fillRoundRectV(float x, float y, float w, float h, float r, int t, int b) {
        g.setPaint(new GradientPaint(x, y, col(t), x, y + h, col(b)));
        g.fill(new RoundRectangle2D.Float(x, y, w, h, r * 2, r * 2));
    }
    public void strokeRoundRect(float x, float y, float w, float h, float r, float sw, int c) {
        g.setColor(col(c)); g.setStroke(new BasicStroke(sw));
        g.draw(new RoundRectangle2D.Float(x, y, w, h, r * 2, r * 2));
    }
    public void fillCircle(float cx, float cy, float r, int c) { g.setColor(col(c)); g.fill(new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2)); }
    public void strokeCircle(float cx, float cy, float r, float sw, int c) {
        g.setColor(col(c)); g.setStroke(new BasicStroke(sw)); g.draw(new Ellipse2D.Float(cx - r, cy - r, r * 2, r * 2));
    }
    public void line(float x1, float y1, float x2, float y2, float sw, int c) {
        g.setColor(col(c)); g.setStroke(new BasicStroke(sw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Float(x1, y1, x2, y2));
    }
    public void polygon(float[] xy, int c) {
        Path2D.Float p = new Path2D.Float();
        p.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) p.lineTo(xy[i], xy[i + 1]);
        p.closePath();
        g.setColor(col(c)); g.fill(p);
    }
    public void polyline(float[] xy, float sw, int c) {
        Path2D.Float p = new Path2D.Float();
        p.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) p.lineTo(xy[i], xy[i + 1]);
        g.setColor(col(c)); g.setStroke(new BasicStroke(sw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)); g.draw(p);
    }
    public void text(String s, float x, float baseline, float size, boolean bold, int c) {
        g.setFont(font(size, bold)); g.setColor(col(c)); g.drawString(s, x, baseline);
    }
    public float textWidth(String s, float size, boolean bold) {
        return (float) font(size, bold).getStringBounds(s, frc).getWidth();
    }
    public float ascent(float size) { return font(size, false).getLineMetrics("Ay", frc).getAscent(); }
    public float descent(float size) { return font(size, false).getLineMetrics("Ay", frc).getDescent(); }
}
