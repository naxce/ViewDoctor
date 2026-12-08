import java.io.FileReader;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.util.Arrays;

import org.lwjgl.util.vector.Matrix4f;

import viewdoctor.Body;
import viewdoctor.Limb;
import viewdoctor.SkinMesh;

public class SkinTest {
    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    static SkinMesh load(String dir, String name) throws IOException {
        try (Reader in = new FileReader(dir + "/" + name)) {
            return SkinMesh.parse(in);
        }
    }

    static int bone(SkinMesh m, String name) {
        return Arrays.asList(m.bones).indexOf(name);
    }

    static void parses(SkinMesh m, String what, int vertices) {
        int n = m.pos.length / 3;
        check(n > 0, what + ": has vertices");
        if (vertices > 0) check(n == vertices, what + ": " + n + " vertices, want " + vertices);
        for (String b : new String[] { "Bip01_L_Forearm", "Bip01_R_Hand", "Bip01_L_Calf" }) check(bone(m, b) >= 0, what + ": has " + b);
        check(m.vb.length == n * 4 && m.vw.length == n * 4, what + ": four weights per vertex");
        for (int v = 0; v < n; v++) {
            float s = 0f;
            for (int k = 0; k < 4; k++) s += m.vw[v * 4 + k];
            check(Math.abs(s - 1f) < 1e-3f, what + ": weights of vertex " + v + " sum to " + s);
        }
        check(m.tris.length > 0 && m.tris.length % 3 == 0, what + ": triangles");
        for (int i : m.tris) check(i >= 0 && i < n, what + ": triangle index " + i + " in range");
        check(m.offsets.length == m.bones.length * 16, what + ": one offset per bone");
    }

    static void offsetsPutVerticesOnBone(SkinMesh m, String what) {
        for (String b : new String[] { "Bip01_L_UpperArm", "Bip01_L_Forearm", "Bip01_R_Forearm", "Bip01_L_Thigh", "Bip01_R_Calf" }) {
            int i = bone(m, b);
            check(i >= 0, what + ": " + b + " has weights");
            int n = 0;
            for (int v = 0; v < m.pos.length / 3; v++) {
                if (m.vb[v * 4] != i || m.vw[v * 4] < 0.6f) continue;
                float[] o = Arrays.copyOfRange(m.offsets, i * 16, i * 16 + 16);
                float x = m.pos[v * 3], y = m.pos[v * 3 + 1], z = m.pos[v * 3 + 2];
                float bx = x * o[0] + y * o[4] + z * o[8] + o[12];
                float by = x * o[1] + y * o[5] + z * o[9] + o[13];
                float bz = x * o[2] + y * o[6] + z * o[10] + o[14];
                check(bx > -0.08f && bx < 0.5f, what + ": " + b + " vertex " + v + " along the bone, x = " + bx);
                check(Math.hypot(by, bz) < 0.1f, what + ": " + b + " vertex " + v + " near the bone axis, off by " + Math.hypot(by, bz));
                n++;
            }
            check(n >= 5, what + ": " + b + " has " + n + " mainly weighted vertices");
        }
    }

    static Matrix4f bind(SkinMesh m, String name) {
        int i = bone(m, name);
        float[] o = Arrays.copyOfRange(m.offsets, i * 16, i * 16 + 16);
        Matrix4f t = new Matrix4f();
        t.m00 = o[0]; t.m01 = o[4]; t.m02 = o[8]; t.m03 = o[12];
        t.m10 = o[1]; t.m11 = o[5]; t.m12 = o[9]; t.m13 = o[13];
        t.m20 = o[2]; t.m21 = o[6]; t.m22 = o[10]; t.m23 = o[14];
        t.m30 = o[3]; t.m31 = o[7]; t.m32 = o[11]; t.m33 = o[15];
        return Matrix4f.invert(t, new Matrix4f());
    }

    static final String[] PARTS = { "ForeArm_L", "Hand_R", "UpperLeg_L", "LowerLeg_R", "Foot_L" };

    static Limb posed(SkinMesh m, String part, float[] a, float[] b, float[] z, float[] y) {
        Limb limb = Limb.of(m, Limb.bonesFor(part));
        check(limb != null, part + ": limb kept");
        limb.skin(name -> bind(m, name));
        Matrix4f root = bind(m, Limb.bonesFor(part)[0]);
        float[] x = { root.m00, root.m10, root.m20 };
        float xl = (float) Math.sqrt(x[0] * x[0] + x[1] * x[1] + x[2] * x[2]);
        for (int k = 0; k < 3; k++) x[k] /= xl;
        a[0] = root.m03; a[1] = root.m13; a[2] = root.m23;
        float far = 0f;
        float[] pts = limb.points();
        for (int v = 0; v < pts.length / 3; v++) {
            float d = (pts[v * 3] - a[0]) * x[0] + (pts[v * 3 + 1] - a[1]) * x[1] + (pts[v * 3 + 2] - a[2]) * x[2];
            far = Math.max(far, d);
        }
        for (int k = 0; k < 3; k++) b[k] = a[k] + x[k] * far;
        float[] up = Math.abs(x[1]) < 0.9f ? new float[] { 0, 1, 0 } : new float[] { 1, 0, 0 };
        float[] zz = cross(up, x);
        normalize(zz);
        float[] yy = cross(x, zz);
        for (int k = 0; k < 3; k++) {
            z[k] = zz[k];
            y[k] = yy[k];
        }
        limb.slice(a, b, z, y);
        return limb;
    }

    static float[] cross(float[] a, float[] b) {
        return new float[] { a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0] };
    }

    static void normalize(float[] a) {
        float l = (float) Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
        for (int k = 0; k < 3; k++) a[k] /= l;
    }

    static float onTriangle(float[] p, float[] pts, int[] tris) {
        float best = Float.MAX_VALUE;
        for (int t = 0; t < tris.length; t += 3) {
            float[] q = closest(p, pts, tris[t], tris[t + 1], tris[t + 2]);
            float d = (float) Math.sqrt((q[0] - p[0]) * (q[0] - p[0]) + (q[1] - p[1]) * (q[1] - p[1]) + (q[2] - p[2]) * (q[2] - p[2]));
            best = Math.min(best, d);
        }
        return best;
    }

    static float[] closest(float[] p, float[] v, int ia, int ib, int ic) {
        float[] a = { v[ia * 3], v[ia * 3 + 1], v[ia * 3 + 2] }, b = { v[ib * 3], v[ib * 3 + 1], v[ib * 3 + 2] }, c = { v[ic * 3], v[ic * 3 + 1], v[ic * 3 + 2] };
        float[] ab = sub(b, a), ac = sub(c, a), ap = sub(p, a);
        float d1 = dot(ab, ap), d2 = dot(ac, ap);
        if (d1 <= 0 && d2 <= 0) return a;
        float[] bp = sub(p, b);
        float d3 = dot(ab, bp), d4 = dot(ac, bp);
        if (d3 >= 0 && d4 <= d3) return b;
        float vc = d1 * d4 - d3 * d2;
        if (vc <= 0 && d1 >= 0 && d3 <= 0) return mad(a, ab, d1 / (d1 - d3));
        float[] cp = sub(p, c);
        float d5 = dot(ab, cp), d6 = dot(ac, cp);
        if (d6 >= 0 && d5 <= d6) return c;
        float vb = d5 * d2 - d1 * d6;
        if (vb <= 0 && d2 >= 0 && d6 <= 0) return mad(a, ac, d2 / (d2 - d6));
        float va = d3 * d6 - d5 * d4;
        if (va <= 0 && d4 - d3 >= 0 && d5 - d6 >= 0) return mad(b, sub(c, b), (d4 - d3) / ((d4 - d3) + (d5 - d6)));
        float den = 1f / (va + vb + vc);
        float vv = vb * den, ww = vc * den;
        return new float[] { a[0] + ab[0] * vv + ac[0] * ww, a[1] + ab[1] * vv + ac[1] * ww, a[2] + ab[2] * vv + ac[2] * ww };
    }

    static float[] sub(float[] a, float[] b) {
        return new float[] { a[0] - b[0], a[1] - b[1], a[2] - b[2] };
    }

    static float dot(float[] a, float[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    static float[] mad(float[] a, float[] d, float t) {
        return new float[] { a[0] + d[0] * t, a[1] + d[1] * t, a[2] + d[2] * t };
    }

    static void surfaceOnSkin(SkinMesh m, String what) {
        float[] a = new float[3], b = new float[3], z = new float[3], y = new float[3];
        float[] out = new float[3], n = new float[3];
        for (String part : PARTS) {
            Limb limb = posed(m, part, a, b, z, y);
            int hits = 0;
            for (float lx : new float[] { 0.1f, 0.3f, 0.5f, 0.7f, 0.9f }) {
                for (float ly : new float[] { 0.1f, 0.3f, 0.5f, 0.7f, 0.9f }) {
                    if (!limb.surface(lx, ly, 0f, out, n)) continue;
                    hits++;
                    float d = onTriangle(out, limb.points(), limb.triangles());
                    check(d < 1e-3f, what + " " + part + ": surface(" + lx + ", " + ly + ") off the skin by " + d);
                    check(Math.abs(n[0] * n[0] + n[1] * n[1] + n[2] * n[2] - 1f) < 1e-3f, what + " " + part + ": unit normal");
                }
            }
            check(hits >= 15, what + " " + part + ": only " + hits + " of 25 surface points found");
        }
    }

    static void handIsFlat(SkinMesh m, String what) {
        float[] a = new float[3], b = new float[3], z = new float[3], y = new float[3];
        Limb limb = posed(m, "Hand_L", a, b, z, y);
        float lo = Float.MAX_VALUE, hi = 0f;
        for (int i = 0; i < 36; i++) {
            double t = Math.PI * i / 36;
            float[] side = new float[3];
            for (int k = 0; k < 3; k++) side[k] = (float) (z[k] * Math.cos(t) + y[k] * Math.sin(t));
            float h1 = limb.half(0.5f, side);
            for (int k = 0; k < 3; k++) side[k] = -side[k];
            float h2 = limb.half(0.5f, side);
            if (h1 <= 0f || h2 <= 0f) continue;
            lo = Math.min(lo, h1 + h2);
            hi = Math.max(hi, h1 + h2);
        }
        check(lo < Float.MAX_VALUE && hi / lo > 1.8f, what + ": hand width / thickness = " + hi / lo);
    }

    static void pickRoundTrip(SkinMesh m, String what) {
        float[] a = new float[3], b = new float[3], z = new float[3], y = new float[3];
        float[] out = new float[3], n = new float[3], got = new float[2];
        for (String part : PARTS) {
            Limb limb = posed(m, part, a, b, z, y);
            for (float lx : new float[] { 0.3f, 0.5f, 0.7f }) {
                for (float ly : new float[] { 0.3f, 0.5f, 0.7f }) {
                    if (!limb.surface(lx, ly, 0.05f, out, n)) continue;
                    float[] dir = { -n[0], -n[1], -n[2] };
                    check(limb.pick(out, dir, got), what + " " + part + ": pick hits from (" + lx + ", " + ly + ")");
                    check(Math.abs(got[0] - lx) < 0.02f && Math.abs(got[1] - ly) < 0.02f, what + " " + part + ": pick (" + lx + ", " + ly + ") came back (" + got[0] + ", " + got[1] + ")");
                }
            }
        }
    }

    static void equalSkinSteps(SkinMesh m, String what) {
        float[] a = new float[3], b = new float[3], z = new float[3], y = new float[3];
        Limb limb = posed(m, "Hand_L", a, b, z, y);
        float[] p1 = new float[3], p2 = new float[3], p3 = new float[3], p4 = new float[3], n = new float[3];
        check(limb.surface(0.5f, 0.3f, 0f, p1, n) && limb.surface(0.5f, 0.4f, 0f, p2, n) && limb.surface(0.5f, 0.6f, 0f, p3, n) && limb.surface(0.5f, 0.7f, 0f, p4, n), what + ": hand points found");
        float d1 = limb.arc(0.5f, 0.3f, 0.4f), d2 = limb.arc(0.5f, 0.6f, 0.7f);
        check(d1 > 0f && Math.abs(d1 - d2) / Math.max(d1, d2) < 0.1f, what + ": skin steps " + d1 + " and " + d2);
        float c1 = dist(p1, p2), c2 = dist(p3, p4);
        check(Math.abs(c1 - c2) / Math.max(c1, c2) < 0.25f, what + ": seen steps " + c1 + " and " + c2);
    }

    static float dist(float[] p, float[] q) {
        return (float) Math.sqrt((p[0] - q[0]) * (p[0] - q[0]) + (p[1] - q[1]) * (p[1] - q[1]) + (p[2] - q[2]) * (p[2] - q[2]));
    }

    static void missFallsBack(SkinMesh m, String what) {
        float[] a = new float[3], b = new float[3], z = new float[3], y = new float[3];
        Limb limb = posed(m, "ForeArm_L", a, b, z, y);
        check(!limb.surface(1.3f, 0.5f, 0f, new float[3], new float[3]), what + ": past the bone end is a miss");
        check(!limb.pick(new float[] { 5, 5, 5 }, new float[] { 0, 1, 0 }, new float[2]), what + ": ray away from the limb misses");
    }

    static void rebuildForOtherPart(SkinMesh m, String what) {
        Limb arm = Limb.of(m, Limb.bonesFor("ForeArm_L")), leg = Limb.of(m, Limb.bonesFor("UpperLeg_R"));
        check(arm != null && leg != null, what + ": both limbs kept");
        java.util.Set<String> seen = new java.util.HashSet<>();
        int[] at = arm.source();
        for (int i = 0; i < at.length; i += 3) seen.add(at[i] + "," + at[i + 1] + "," + at[i + 2]);
        int[] lt = leg.source();
        for (int i = 0; i < lt.length; i += 3) check(!seen.contains(lt[i] + "," + lt[i + 1] + "," + lt[i + 2]), what + ": arm and leg share a triangle");
        check(Limb.bonesFor("Torso_Upper") == null && Limb.bonesFor("Neck") == null && Limb.bonesFor("Head") == null, what + ": torso, neck, head have no limb");
    }

    static void fast(SkinMesh m) {
        float[] a = new float[3], b = new float[3], z = new float[3], y = new float[3];
        Limb limb = posed(m, "UpperLeg_L", a, b, z, y);
        for (int i = 0; i < 50; i++) limb.slice(a, b, z, y);
        long t0 = System.nanoTime();
        for (int i = 0; i < 200; i++) {
            limb.skin(name -> bind(m, name));
            limb.slice(a, b, z, y);
        }
        double ms = (System.nanoTime() - t0) / 200 / 1e6;
        System.out.println("skin + slice per frame: " + String.format("%.3f", ms) + " ms");
        check(ms < 0.5, "skin + slice takes " + ms + " ms per frame");
    }

    static void fallbackOnBinary() {
        java.io.PrintStream was = System.out;
        java.io.ByteArrayOutputStream got = new java.io.ByteArrayOutputStream();
        System.setOut(new java.io.PrintStream(got, true));
        SkinMesh m;
        try {
            m = Body.read(new StringReader("xof 0303bin 0032"), "x");
            Body.read(new StringReader("xof 0303bin 0032"), "y");
        } finally {
            System.setOut(was);
        }
        check(m == null, "binary body gives no mesh");
        check(Body.off, "binary body turns the mesh path off");
        String text = got.toString().trim();
        check(!text.isEmpty() && !text.contains("\n"), "one log line, got: " + text);
        check(text.startsWith("[ViewDoctor] body mesh off, using the cylinder: "), "log line text: " + text);
        Body.off = false;
    }

    static void spreadAroundBone(SkinMesh m, String what) {
        float[] a = new float[3], b = new float[3], z = new float[3], y = new float[3];
        for (String part : PARTS) {
            Limb limb = posed(m, part, a, b, z, y);
            float s = limb.spread(a, b);
            check(s > 0.01f && s < 0.12f, what + " " + part + ": skin sits " + s + " from the bone line");
            float[] far = { a[0] + z[0], a[1] + z[1], a[2] + z[2] }, far2 = { b[0] + z[0], b[1] + z[1], b[2] + z[2] };
            check(limb.spread(far, far2) > 0.5f, what + " " + part + ": a bone line off the limb reads far");
        }
    }

    static void limbTopsReachable(SkinMesh m, String what) {
        float[] a = new float[3], b = new float[3], z = new float[3], y = new float[3];
        float[] out = new float[3], n = new float[3], got = new float[2];
        for (String part : new String[] { "UpperLeg_L", "UpperArm_R", "ForeArm_L", "Hand_R" }) {
            Limb limb = posed(m, part, a, b, z, y);
            for (float lx : new float[] { 0.16f, 0.2f, 0.5f, 0.65f }) {
                for (float ly : new float[] { 0.3f, 0.5f, 0.7f }) {
                    check(limb.surface(lx, ly, 0.05f, out, n), what + " " + part + ": skin found at (" + lx + ", " + ly + ")");
                    float[] dir = { -n[0], -n[1], -n[2] };
                    check(limb.pick(out, dir, got), what + " " + part + ": click reaches (" + lx + ", " + ly + ")");
                    check(Math.abs(got[0] - lx) < 0.03f && Math.abs(got[1] - ly) < 0.03f, what + " " + part + ": click at (" + lx + ", " + ly + ") came back (" + got[0] + ", " + got[1] + ")");
                }
            }
        }
    }

    static void smoothOutline(SkinMesh m, String what) {
        float[] a = new float[3], b = new float[3], z = new float[3], y = new float[3];
        float[] out = new float[3], n = new float[3], prev = new float[3];
        String[] parts = { "UpperLeg_L", "UpperLeg_R" };
        float[][] at = { { 0.5f, 0.7f }, { 0.5f, 0.7f } };
        for (int i = 0; i < parts.length; i++) {
            Limb limb = posed(m, parts[i], a, b, z, y);
            float[] axis = sub(b, a);
            normalize(axis);
            for (float lx : at[i]) {
                boolean have = false;
                for (int k = 2; k <= 18; k++) {
                    float ly = k / 20f;
                    if (!limb.surface(lx, ly, 0f, out, n)) {
                        have = false;
                        continue;
                    }
                    if (have) {
                        float step = limb.arc(lx, ly - 0.05f, ly);
                        float gap = dist(out, prev);
                        check(gap < step * 2.5f + 0.004f, what + " " + parts[i] + ": surface jumps " + gap + " for a skin step of " + step + " at (" + lx + ", " + ly + ")");
                    }
                    prev[0] = out[0];
                    prev[1] = out[1];
                    prev[2] = out[2];
                    have = true;
                }
            }
        }
    }

    static void fbxBodyUsed() {
        java.util.Set<String> files = new java.util.HashSet<>();
        files.add("media/models_X/Skinned/FemaleBody.x");
        check("media/models_X/Skinned/FemaleBody.x".equals(Body.file("media/models_X/Skinned/FemaleBody", files::contains)), "vanilla .x is used");
        files.add("media/models_X/Skinned/FemaleBody.fbx");
        check("media/models_X/Skinned/FemaleBody.fbx".equals(Body.file("media/models_X/Skinned/FemaleBody", files::contains)), "an .fbx body wins over the .x, as in the game, and is used");
        files.clear();
        files.add("media/models_X/Skinned/FemaleBody.glb");
        files.add("media/models_X/Skinned/FemaleBody.x");
        check("media/models_X/Skinned/FemaleBody.glb".equals(Body.file("media/models_X/Skinned/FemaleBody", files::contains)), "a .glb body is used");
        files.clear();
        files.add("media/models_X/Skinned/Odd.x");
        check("media/models_X/Skinned/Odd.x".equals(Body.file("media/models_X/Skinned/Odd.x", files::contains)), "a name that already has .x is kept");
    }

    static void rejectsBinary() {
        try {
            SkinMesh.parse(new StringReader("xof 0303bin 0032"));
        } catch (IOException e) {
            return;
        }
        throw new AssertionError("binary .x is rejected");
    }

    static void visibleArcCentred(SkinMesh m, String what) {
        float[] a = new float[3], b = new float[3], z = new float[3], y = new float[3];
        float[] out = new float[3], n = new float[3], mid = new float[3];
        for (String part : PARTS) {
            for (double turn : new double[] { 0.7, -0.7 }) {
                Limb limb = posed(m, part, a, b, z, y);
                float c = (float) Math.cos(turn), s = (float) Math.sin(turn);
                float[] eye = new float[3];
                for (int k = 0; k < 3; k++) eye[k] = (a[k] + b[k]) / 2f + (z[k] * c + y[k] * s) * 0.6f;
                check(limb.visibleMid(eye, mid), what + " " + part + ": visible arc found");
                float[] x = { b[0] - a[0], b[1] - a[1], b[2] - a[2] };
                normalize(x);
                float[] ny = cross(x, mid);
                normalize(ny);
                limb.slice(a, b, mid, ny);
                for (float lx : new float[] { 0.3f, 0.5f, 0.7f }) {
                    for (float ly : new float[] { 0.2f, 0.5f, 0.8f }) {
                        if (!limb.surface(lx, ly, 0f, out, n)) continue;
                        float f = n[0] * (eye[0] - out[0]) + n[1] * (eye[1] - out[1]) + n[2] * (eye[2] - out[2]);
                        check(f > 0f, what + " " + part + " turn " + turn + ": (" + lx + ", " + ly + ") faces away from the eye");
                    }
                }
            }
        }
    }

    public static void main(String[] args) throws IOException {
        String dir = args[0];
        SkinMesh female = load(dir, "FemaleBody.x"), male = load(dir, "MaleBody.x");
        parses(female, "female", 660);
        parses(male, "male", 0);
        offsetsPutVerticesOnBone(female, "female");
        offsetsPutVerticesOnBone(male, "male");
        rejectsBinary();
        for (SkinMesh m : new SkinMesh[] { female, male }) {
            String what = m == female ? "female" : "male";
            surfaceOnSkin(m, what);
            handIsFlat(m, what);
            pickRoundTrip(m, what);
            equalSkinSteps(m, what);
            missFallsBack(m, what);
            rebuildForOtherPart(m, what);
            spreadAroundBone(m, what);
            limbTopsReachable(m, what);
            smoothOutline(m, what);
            visibleArcCentred(m, what);
        }
        fast(female);
        fallbackOnBinary();
        fbxBodyUsed();
        jassimp.Jassimp.setLibraryLoader(new jassimp.JassimpLibraryLoader() {
            @Override
            public void loadLibrary() {
                System.loadLibrary("jassimp64");
            }
        });
        SkinMesh imported = SkinMesh.imported(dir + "/MaleBody.x");
        parses(imported, "imported male", 0);
        offsetsPutVerticesOnBone(imported, "imported male");
        surfaceOnSkin(imported, "imported male");
        spreadAroundBone(imported, "imported male");
        limbTopsReachable(imported, "imported male");
        visibleArcCentred(imported, "imported male");
        System.out.println("SkinTest ok");
    }
}
