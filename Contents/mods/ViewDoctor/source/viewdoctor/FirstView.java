package viewdoctor;

import java.lang.reflect.Field;

public final class FirstView {
    private static final int HOLD_NONE = 0;
    private static final int HOLD_FIRST = 1;

    private static volatile boolean wanted;
    private static boolean ours;
    private static int linked;
    private static Field heldView, step;

    private FirstView() {}

    static boolean hold() {
        if (!link()) return false;
        wanted = true;
        return true;
    }

    static void release() {
        wanted = false;
    }

    static boolean switching() {
        if (!link()) return false;
        try {
            return ((Enum<?>) step.get(null)).ordinal() != 0;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    public static void frame() {
        if (!wanted && !ours) return;
        try {
            int now = heldView.getInt(null);
            if (wanted && now == HOLD_NONE) {
                heldView.setInt(null, HOLD_FIRST);
                ours = true;
            } else if (!wanted) {
                if (now == HOLD_FIRST) heldView.setInt(null, HOLD_NONE);
                ours = false;
            }
        } catch (ReflectiveOperationException e) {
            linked = -1;
            wanted = ours = false;
        }
    }

    private static synchronized boolean link() {
        if (linked == 0) {
            try {
                Class.forName("viewpoint.ViewHold");
                heldView = Class.forName("viewpoint.core.View").getField("heldView");
                step = Class.forName("viewpoint.ViewSwitch").getDeclaredField("step");
                step.setAccessible(true);
                linked = 1;
            } catch (Throwable t) {
                linked = -1;
                System.out.println("[ViewDoctor] the view is not switched for treatments: " + t);
            }
        }
        return linked > 0;
    }
}
