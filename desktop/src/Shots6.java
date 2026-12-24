import ru.antlegion.helper.ui.*;
public class Shots6 {
    public static void main(String[] a) throws Exception {
        Harness h = new Harness(360, 720, false, true);
        h.shell.open(Shell.AI);
        h.core.ai.access().setToken("ANT1.F.1800343721.841917402ebfe2e9a640311d");
        h.frame(true);
        h.ui.scrollTo("ai", 640); h.frame(true);
        h.save("s9b_token");
    }
}
