package viewdoctor;

import java.io.FileReader;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;

import zombie.ZomboidFileSystem;
import zombie.characters.IsoPlayer;
import zombie.scripting.ScriptManager;
import zombie.scripting.objects.ModelScript;

public final class Body {
    public static volatile boolean off;
    private static final Map<String, SkinMesh> meshes = new HashMap<>();
    private static final Map<String, Limb> limbs = new HashMap<>();

    private Body() {}

    public static Limb limb(IsoPlayer p, String part) {
        String[] bones = Limb.bonesFor(part);
        if (off || p == null || bones == null) return null;
        try {
            ModelScript script = ScriptManager.instance.getModelScript(p.isFemale() ? "FemaleBody" : "MaleBody");
            String name = script == null ? null : script.getMeshName();
            if (name == null) return fail("no body model script");
            String path = ZomboidFileSystem.instance.getString("media/models_X/" + name + ".x");
            String key = path + "|" + part;
            Limb limb = limbs.get(key);
            if (limb != null) return limb;
            SkinMesh mesh = meshes.get(path);
            if (mesh == null) {
                if (meshes.containsKey(path)) return null;
                try (Reader in = new FileReader(path)) {
                    mesh = read(in, path);
                }
                meshes.put(path, mesh);
                if (mesh == null) return null;
            }
            limb = Limb.of(mesh, bones);
            if (limb == null) return fail("no skin weights for " + part + " in " + path);
            limbs.put(key, limb);
            return limb;
        } catch (Throwable t) {
            return fail(String.valueOf(t));
        }
    }

    public static SkinMesh read(Reader in, String path) {
        if (off) return null;
        try {
            return SkinMesh.parse(in);
        } catch (Throwable t) {
            fail(path + ": " + t.getMessage());
            return null;
        }
    }

    static void disable(String why) {
        fail(why);
    }

    private static Limb fail(String why) {
        if (!off) System.out.println("[ViewDoctor] body mesh off, using the cylinder: " + why);
        off = true;
        return null;
    }
}
