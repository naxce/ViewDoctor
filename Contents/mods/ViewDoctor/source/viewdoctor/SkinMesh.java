package viewdoctor;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jassimp.AiBone;
import jassimp.AiBoneWeight;
import jassimp.AiBuiltInWrapperProvider;
import jassimp.AiMatrix4f;
import jassimp.AiMesh;
import jassimp.AiPostProcessSteps;
import jassimp.AiScene;
import jassimp.AiWrapperProvider;
import jassimp.Jassimp;

public final class SkinMesh {
    public final float[] pos;
    public final int[] tris;
    public final String[] bones;
    public final float[] offsets;
    public final int[] vb;
    public final float[] vw;

    private SkinMesh(float[] pos, int[] tris, String[] bones, float[] offsets, int[] vb, float[] vw) {
        this.pos = pos;
        this.tris = tris;
        this.bones = bones;
        this.offsets = offsets;
        this.vb = vb;
        this.vw = vw;
    }

    public static SkinMesh parse(Reader in) throws IOException {
        StringBuilder sb = new StringBuilder();
        char[] buf = new char[65536];
        for (int n; (n = in.read(buf)) > 0;) sb.append(buf, 0, n);
        String text = sb.toString();
        if (text.length() < 16 || !text.startsWith("xof ") || !text.startsWith("txt ", 8)) throw new IOException("not a text .x file");
        Parser p = new Parser(text, 16);
        try {
            p.top();
        } catch (RuntimeException e) {
            throw new IOException("bad .x file: " + e.getMessage(), e);
        }
        if (p.pos == null) throw new IOException("no mesh");
        if (p.bones.isEmpty()) throw new IOException("no skin weights");
        return p.build();
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    public static SkinMesh imported(String path) throws IOException {
        AiScene scene = Jassimp.importFile(path, EnumSet.of(AiPostProcessSteps.MAKE_LEFT_HANDED, AiPostProcessSteps.LIMIT_BONE_WEIGHTS,
            AiPostProcessSteps.TRIANGULATE, AiPostProcessSteps.JOIN_IDENTICAL_VERTICES));
        AiWrapperProvider wrapper = new AiBuiltInWrapperProvider();
        List<Float> pos = new ArrayList<>();
        List<Integer> tris = new ArrayList<>();
        List<String> bones = new ArrayList<>();
        List<float[]> offsets = new ArrayList<>();
        List<List<Integer>> indices = new ArrayList<>();
        List<List<Float>> weights = new ArrayList<>();
        Map<String, Integer> slot = new HashMap<>();
        for (AiMesh m : scene.getMeshes()) {
            if (m.getBones().isEmpty()) continue;
            int base = pos.size() / 3;
            for (int v = 0; v < m.getNumVertices(); v++) {
                pos.add(m.getPositionX(v));
                pos.add(m.getPositionY(v));
                pos.add(m.getPositionZ(v));
            }
            for (int f = 0; f < m.getNumFaces(); f++) {
                if (m.getFaceNumIndices(f) != 3) continue;
                for (int k = 0; k < 3; k++) tris.add(base + m.getFaceVertex(f, k));
            }
            for (AiBone b : m.getBones()) {
                Integer at = slot.get(b.getName());
                if (at == null) {
                    at = bones.size();
                    slot.put(b.getName(), at);
                    AiMatrix4f o = (AiMatrix4f) b.getOffsetMatrix(wrapper);
                    float[] off = new float[16];
                    for (int r = 0; r < 4; r++) for (int c = 0; c < 4; c++) off[r * 4 + c] = o.get(c, r);
                    bones.add(b.getName());
                    offsets.add(off);
                    indices.add(new ArrayList<>());
                    weights.add(new ArrayList<>());
                }
                for (AiBoneWeight w : b.getBoneWeights()) {
                    indices.get(at).add(base + w.getVertexId());
                    weights.get(at).add(w.getWeight());
                }
            }
        }
        if (pos.isEmpty()) throw new IOException("no skinned mesh in " + path);
        float[] p = new float[pos.size()];
        for (int i = 0; i < p.length; i++) p[i] = pos.get(i);
        List<int[]> idx = new ArrayList<>();
        List<float[]> wts = new ArrayList<>();
        for (int b = 0; b < bones.size(); b++) {
            idx.add(indices.get(b).stream().mapToInt(Integer::intValue).toArray());
            float[] w = new float[weights.get(b).size()];
            for (int i = 0; i < w.length; i++) w[i] = weights.get(b).get(i);
            wts.add(w);
        }
        return pack(p, tris.stream().mapToInt(Integer::intValue).toArray(), bones, offsets, idx, wts);
    }

    private static SkinMesh pack(float[] pos, int[] tris, List<String> bones, List<float[]> offsets, List<int[]> indices, List<float[]> weights) {
        int nv = pos.length / 3;
        int[] vb = new int[nv * 4];
        float[] vw = new float[nv * 4];
        java.util.Arrays.fill(vb, -1);
        for (int b = 0; b < bones.size(); b++) {
            int[] idx = indices.get(b);
            float[] w = weights.get(b);
            for (int i = 0; i < idx.length; i++) {
                int v = idx[i];
                if (v < 0 || v >= nv || w[i] <= 0f) continue;
                int slot = -1;
                for (int k = 0; k < 4; k++) {
                    if (vb[v * 4 + k] < 0) {
                        slot = k;
                        break;
                    }
                    if (slot < 0 || vw[v * 4 + k] < vw[v * 4 + slot]) slot = k;
                }
                if (vb[v * 4 + slot] >= 0 && vw[v * 4 + slot] >= w[i]) continue;
                vb[v * 4 + slot] = b;
                vw[v * 4 + slot] = w[i];
            }
        }
        for (int v = 0; v < nv; v++) {
            float sum = 0f;
            for (int k = 0; k < 4; k++) sum += vw[v * 4 + k];
            if (sum > 0f) for (int k = 0; k < 4; k++) vw[v * 4 + k] /= sum;
            for (int i = 1; i < 4; i++) {
                for (int k = i; k > 0 && vw[v * 4 + k] > vw[v * 4 + k - 1]; k--) {
                    float w = vw[v * 4 + k];
                    vw[v * 4 + k] = vw[v * 4 + k - 1];
                    vw[v * 4 + k - 1] = w;
                    int b = vb[v * 4 + k];
                    vb[v * 4 + k] = vb[v * 4 + k - 1];
                    vb[v * 4 + k - 1] = b;
                }
            }
        }
        float[] off = new float[bones.size() * 16];
        for (int b = 0; b < bones.size(); b++) System.arraycopy(offsets.get(b), 0, off, b * 16, 16);
        for (int i : tris) if (i < 0 || i >= nv) throw new IllegalStateException("face index " + i + " out of range");
        return new SkinMesh(pos, tris, bones.toArray(new String[0]), off, vb, vw);
    }

    private static final class Parser {
        final String s;
        int at;
        float[] pos;
        int[] tris;
        final List<String> bones = new ArrayList<>();
        final List<float[]> offsets = new ArrayList<>();
        final List<int[]> indices = new ArrayList<>();
        final List<float[]> weights = new ArrayList<>();

        Parser(String s, int at) {
            this.s = s;
            this.at = at;
        }

        String next() {
            int n = s.length();
            while (at < n) {
                char c = s.charAt(at);
                if (Character.isWhitespace(c) || c == ';' || c == ',') {
                    at++;
                } else if (c == '/' && at + 1 < n && s.charAt(at + 1) == '/' || c == '#') {
                    while (at < n && s.charAt(at) != '\n') at++;
                } else if (c == '<') {
                    while (at < n && s.charAt(at) != '>') at++;
                    at++;
                } else {
                    break;
                }
            }
            if (at >= n) return null;
            char c = s.charAt(at);
            if (c == '{' || c == '}') {
                at++;
                return String.valueOf(c);
            }
            if (c == '"') {
                int end = s.indexOf('"', at + 1);
                if (end < 0) throw new IllegalStateException("open string");
                String out = s.substring(at + 1, end);
                at = end + 1;
                return out;
            }
            int start = at;
            while (at < n) {
                char d = s.charAt(at);
                if (Character.isWhitespace(d) || d == ';' || d == ',' || d == '{' || d == '}' || d == '"') break;
                at++;
            }
            return s.substring(start, at);
        }

        String need() {
            String t = next();
            if (t == null) throw new IllegalStateException("unexpected end");
            return t;
        }

        int integer() {
            return Integer.parseInt(need());
        }

        float number() {
            return Float.parseFloat(need());
        }

        String open() {
            String t = need();
            if ("{".equals(t)) return null;
            String b = need();
            if (!"{".equals(b)) throw new IllegalStateException("expected { after " + t);
            return t;
        }

        void skip() {
            int depth = 1;
            while (depth > 0) {
                String t = need();
                if ("{".equals(t)) depth++;
                else if ("}".equals(t)) depth--;
            }
        }

        void top() {
            for (String t; (t = next()) != null;) {
                if ("{".equals(t)) {
                    skip();
                } else if ("template".equals(t)) {
                    open();
                    skip();
                } else if ("Frame".equals(t)) {
                    open();
                    frame();
                } else if ("Mesh".equals(t)) {
                    open();
                    mesh();
                } else if (!"}".equals(t)) {
                    open();
                    skip();
                }
            }
        }

        void frame() {
            for (String t; !"}".equals(t = need());) {
                if ("Frame".equals(t)) {
                    open();
                    frame();
                } else if ("Mesh".equals(t)) {
                    open();
                    if (pos == null) mesh();
                    else skip();
                } else if ("{".equals(t)) {
                    skip();
                } else {
                    open();
                    skip();
                }
            }
        }

        void mesh() {
            int nv = integer();
            float[] p = new float[nv * 3];
            for (int i = 0; i < p.length; i++) p[i] = number();
            int nf = integer();
            List<Integer> t = new ArrayList<>();
            for (int f = 0; f < nf; f++) {
                int k = integer();
                int[] face = new int[k];
                for (int i = 0; i < k; i++) face[i] = integer();
                for (int i = 1; i + 1 < k; i++) {
                    t.add(face[0]);
                    t.add(face[i]);
                    t.add(face[i + 1]);
                }
            }
            for (String tok; !"}".equals(tok = need());) {
                if ("SkinWeights".equals(tok)) {
                    open();
                    skin();
                } else if ("{".equals(tok)) {
                    skip();
                } else {
                    open();
                    skip();
                }
            }
            pos = p;
            tris = t.stream().mapToInt(Integer::intValue).toArray();
        }

        void skin() {
            String name = need();
            int n = integer();
            int[] idx = new int[n];
            float[] w = new float[n];
            for (int i = 0; i < n; i++) idx[i] = integer();
            for (int i = 0; i < n; i++) w[i] = number();
            float[] off = new float[16];
            for (int i = 0; i < 16; i++) off[i] = number();
            if (!"}".equals(need())) throw new IllegalStateException("SkinWeights not closed");
            bones.add(name);
            offsets.add(off);
            indices.add(idx);
            weights.add(w);
        }

        SkinMesh build() {
            return pack(pos, tris, bones, offsets, indices, weights);
        }
    }
}
