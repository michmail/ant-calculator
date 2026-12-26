import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import ru.antlegion.helper.ai.*;

/** Проверка распознавания на скриншотах: java TetraVisionShot кадр1.jpg ... (кадры также подгоняются под размеры телефонов). */
public class TetraVisionShot {
    public static void main(String[] args) throws Exception {
        for (int f = 0; f < args.length; f++) {
            BufferedImage src = ImageIO.read(new File(args[f]));
            run("кадр " + (f + 1) + " оригинал", src);
            int[][] phones = {{720, 1600, 0}, {720, 1600, 150}, {900, 1600, 60}, {1200, 1600, 0}, {590, 1280, 0}};
            for (int[] p : phones) {
                BufferedImage out = new BufferedImage(p[0], p[1], BufferedImage.TYPE_INT_RGB);
                double k = Math.min(p[0] / (double) src.getWidth(), (p[1] - p[2]) / (double) src.getHeight());
                Graphics2D g = out.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(src, (int) (p[0] - src.getWidth() * k) / 2, p[2], (int) (src.getWidth() * k), (int) (src.getHeight() * k), null);
                g.dispose();
                run("кадр " + (f + 1) + " как " + p[0] + "x" + p[1] + " сдвиг " + p[2], out);
            }
        }
    }

    static void run(String name, BufferedImage b) {
        int w = b.getWidth(), h = b.getHeight();
        int[] px = b.getRGB(0, 0, w, h, null, 0, w);
        long t = System.currentTimeMillis();
        TetraVision.Reading r = TetraVision.read(px, w, h);
        t = System.currentTimeMillis() - t;
        if (r == null) {
            System.out.println(name + ": ПОЛЕ НЕ НАЙДЕНО");
            return;
        }
        StringBuilder s = new StringBuilder(name + ": x=" + r.left + " y=" + r.top + " клетка=" + r.cell + " " + t + "мс поле=");
        for (int i = 0; i < 81; i++) {
            if (i % 9 == 0 && i > 0) s.append('/');
            s.append(r.board[i] == 0 ? '.' : '#');
        }
        s.append(" фигуры=");
        for (int[][] p : r.pieces) s.append(p == null ? "-" : ru.antlegion.helper.core.TetraCore.keyOf(ru.antlegion.helper.core.TetraCore.normalize(p))).append(" | ");
        s.append(r.piecesOk ? "" : " НЕУВЕРЕННО");
        TetraPlanner.Move m = r.piecesOk ? TetraPlanner.best(r.board, r.pieces, false) : null;
        if (m != null) s.append(" ход: фигура ").append(m.slot + 1).append(" стр ").append(m.r + 1).append(" стлб ").append(m.c + 1);
        System.out.println(s);
    }
}
