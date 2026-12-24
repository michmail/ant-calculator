import ru.antlegion.helper.ui.*;

public class Shots3 {
    public static void main(String[] a) throws Exception {
        Harness h = new Harness(360, 720, false, true);
        h.overlayAllowed = false;
        h.save("00_home_noperm");
        h.overlayAllowed = true;
        h.save("01_home");
        h.tapLabel("МОД");
        System.out.println("toasts=" + h.toasts + " running=" + h.modRunning);
        h.save("02_home_running");
        h.modRunning = true;
        h.save("02_home_running");
        h.ui.hits.size();
        for (Ui.Hit x : h.ui.hits) System.out.println("hit " + x.label);
        h.tapLabel("settings");
        h.save("03_settings");
    }
}
