package viewdoctor;

import java.io.File;
import java.io.FileReader;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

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
            ModelScript script = p.getHumanVisual() == null ? null : p.getHumanVisual().getModelScript();
            if (script == null) script = ScriptManager.instance.getModelScript(p.isFemale() ? "FemaleBody" : "MaleBody");
            String name = script == null ? null : script.getMeshName();
            if (name == null) return fail("no body model script");
            String rel = file("media/models_X/" + name, r -> new File(ZomboidFileSystem.instance.getString(r)).exists());
            if (rel == null) return fail("no file for the body mesh " + name);
            String path = ZomboidFileSystem.instance.getString(rel);
            String key = path + "|" + part;
            Limb limb = limbs.get(key);
            if (limb != null) return limb;
            SkinMesh mesh = meshes.get(path);
            if (mesh == null) {
                if (meshes.containsKey(path)) return null;
                if (path.toLowerCase().endsWith(".x")) {
                    try (Reader in = new FileReader(path)) {
                        mesh = read(in, path);
                    }
                } else {
                    mesh = imported(path);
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

    public static float heightScale(Object cm) {
        if (!(cm instanceof Number)) return 1f;
        double d = ((Number) cm).doubleValue();
        if (!Double.isFinite(d) || d < 0 || d != Math.rint(d)) return 1f;
        return Math.max(1e-4f, (float) (d / 175.0));
    }

    public static float scale(IsoPlayer p) {
        try {
            if (p == null || !ZomboidFileSystem.instance.getModIDs().contains("SizeMatter")) return 1f;
            return heightScale(p.getModData().rawget("ZomboidTest1_HeightCm_v1"));
        } catch (Throwable t) {
            return 1f;
        }
    }

    public static String file(String base, Predicate<String> exists) {
        String low = base.toLowerCase();
        if (low.endsWith(".x") || low.endsWith(".fbx") || low.endsWith(".glb")) return exists.test(base) ? base : null;
        if (low.endsWith(".txt")) return null;
        for (String ext : new String[] { ".fbx", ".glb", ".x" }) {
            if (exists.test(base + ext)) return base + ext;
        }
        return null;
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

    private static SkinMesh imported(String path) {
        if (off) return null;
        try {
            return SkinMesh.imported(path);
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
