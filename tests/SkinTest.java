import java.io.FileReader;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.util.Arrays;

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

    static void rejectsBinary() {
        try {
            SkinMesh.parse(new StringReader("xof 0303bin 0032"));
        } catch (IOException e) {
            return;
        }
        throw new AssertionError("binary .x is rejected");
    }

    public static void main(String[] args) throws IOException {
        String dir = args[0];
        SkinMesh female = load(dir, "FemaleBody.x"), male = load(dir, "MaleBody.x");
        parses(female, "female", 660);
        parses(male, "male", 0);
        offsetsPutVerticesOnBone(female, "female");
        offsetsPutVerticesOnBone(male, "male");
        rejectsBinary();
        System.out.println("SkinTest ok");
    }
}
