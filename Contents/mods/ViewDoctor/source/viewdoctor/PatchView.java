package viewdoctor;

import me.zed_0xff.zombie_buddy.Patch;

@Patch(className = "viewpoint.ViewHold", methodName = "frame")
public class PatchView {
    @Patch.OnEnter
    public static void enter() {
        FirstView.frame();
    }
}
