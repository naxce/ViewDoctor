package viewdoctor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.lwjgl.util.vector.Matrix4f;

public final class Limb {
    public static final int SLICES = 24;
    public static final int RAYS = 48;

    private final int[] source;
    private final int[] tri;
    private final boolean[] core;
    private int castTri;
    private float castB1, castB2;
    private final String[] names;
    private final Matrix4f[] mats;
    private final int[] qb;
    private final float[] qw;
    private final float[] q;
    private final float[] p;
    private final float[] vn;

    private final float[] a = new float[3], x = new float[3], z = new float[3], y = new float[3];
    private float len;
    private final float[] hit = new float[SLICES * RAYS * 3];
    private final float[] hitN = new float[SLICES * RAYS * 3];
    private final float[] rad = new float[SLICES * RAYS];
    private final float[] cum = new float[SLICES * (RAYS + 1)];
    private final float[] span = new float[SLICES];
    private final boolean[] ok = new boolean[SLICES];
    private boolean sliced;
    private final int[] near;
    private final float[] tmpP = new float[3], tmpN = new float[3], tmpP2 = new float[3], tmpN2 = new float[3];
    private final float[] bary = new float[3];

    private Limb(int[] source, int[] tri, boolean[] core, String[] names, int[] qb, float[] qw, float[] q, int nv) {
        this.source = source;
        this.tri = tri;
        this.core = core;
        this.names = names;
        this.mats = new Matrix4f[names.length];
        this.qb = qb;
        this.qw = qw;
        this.q = q;
        this.p = new float[nv * 3];
        this.vn = new float[nv * 3];
        this.near = new int[tri.length / 3];
    }

    public static String[] bonesFor(String part) {
        if (part == null || part.length() < 3) return null;
        String side = part.endsWith("_L") ? "L" : part.endsWith("_R") ? "R" : null;
        if (side == null) return null;
        String b = "Bip01_" + side + "_";
        if (part.startsWith("Hand")) return new String[] { b + "Hand", b + "Finger1", b + "Finger2", b + "Finger3", b + "Finger4" };
        if (part.startsWith("ForeArm")) return new String[] { b + "Forearm" };
        if (part.startsWith("UpperArm")) return new String[] { b + "UpperArm" };
        if (part.startsWith("UpperLeg")) return new String[] { b + "Thigh" };
        if (part.startsWith("LowerLeg")) return new String[] { b + "Calf" };
        if (part.startsWith("Foot")) return new String[] { b + "Foot", b + "Toe" };
        return null;
    }

    public static Limb of(SkinMesh mesh, String[] partBones) {
        if (mesh == null || partBones == null) return null;
        int nvAll = mesh.pos.length / 3;
        boolean[] in = new boolean[nvAll];
        for (int v = 0; v < nvAll; v++) {
            int b = mesh.vb[v * 4];
            if (b < 0) continue;
            String name = mesh.bones[b];
            for (String pre : partBones) if (name.startsWith(pre)) in[v] = true;
        }
        List<Integer> kept = new ArrayList<>();
        List<Boolean> mine = new ArrayList<>();
        for (int t = 0; t < mesh.tris.length; t += 3) {
            int i0 = mesh.tris[t], i1 = mesh.tris[t + 1], i2 = mesh.tris[t + 2];
            int count = (in[i0] ? 1 : 0) + (in[i1] ? 1 : 0) + (in[i2] ? 1 : 0);
            if (count > 0) {
                kept.add(i0);
                kept.add(i1);
                kept.add(i2);
                mine.add(count >= 2);
            }
        }
        if (kept.size() / 3 < 8) return null;
        int[] local = new int[nvAll];
        Arrays.fill(local, -1);
        List<Integer> order = new ArrayList<>();
        int[] source = new int[kept.size()], tri = new int[kept.size()];
        for (int i = 0; i < kept.size(); i++) {
            int v = kept.get(i);
            source[i] = v;
            if (local[v] < 0) {
                local[v] = order.size();
                order.add(v);
            }
            tri[i] = local[v];
        }
        Map<Integer, Integer> boneSlot = new LinkedHashMap<>();
        int nv = order.size();
        int[] qb = new int[nv * 4];
        float[] qw = new float[nv * 4];
        float[] q = new float[nv * 12];
        Arrays.fill(qb, -1);
        for (int l = 0; l < nv; l++) {
            int v = order.get(l);
            float px = mesh.pos[v * 3], py = mesh.pos[v * 3 + 1], pz = mesh.pos[v * 3 + 2];
            for (int k = 0; k < 4; k++) {
                int b = mesh.vb[v * 4 + k];
                float w = mesh.vw[v * 4 + k];
                if (b < 0 || w <= 0f) continue;
                Integer slot = boneSlot.get(b);
                if (slot == null) {
                    slot = boneSlot.size();
                    boneSlot.put(b, slot);
                }
                qb[l * 4 + k] = slot;
                qw[l * 4 + k] = w;
                float[] o = mesh.offsets;
                int ob = b * 16;
                q[l * 12 + k * 3] = px * o[ob] + py * o[ob + 4] + pz * o[ob + 8] + o[ob + 12];
                q[l * 12 + k * 3 + 1] = px * o[ob + 1] + py * o[ob + 5] + pz * o[ob + 9] + o[ob + 13];
                q[l * 12 + k * 3 + 2] = px * o[ob + 2] + py * o[ob + 6] + pz * o[ob + 10] + o[ob + 14];
            }
        }
        String[] names = new String[boneSlot.size()];
        for (Map.Entry<Integer, Integer> e : boneSlot.entrySet()) names[e.getValue()] = mesh.bones[e.getKey()];
        boolean[] core = new boolean[mine.size()];
        for (int i = 0; i < core.length; i++) core[i] = mine.get(i);
        return new Limb(source, tri, core, names, qb, qw, q, nv);
    }

    public String[] needs() {
        return names;
    }

    public int[] source() {
        return source;
    }

    public float[] points() {
        return p;
    }

    public int[] triangles() {
        return tri;
    }

    public float spread(float[] from, float[] to) {
        float dx = to[0] - from[0], dy = to[1] - from[1], dz = to[2] - from[2];
        float l = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (l < 1e-6f) return Float.MAX_VALUE;
        dx /= l;
        dy /= l;
        dz /= l;
        int nv = p.length / 3;
        float sum = 0f;
        for (int i = 0; i < nv; i++) {
            float ex = p[i * 3] - from[0], ey = p[i * 3 + 1] - from[1], ez = p[i * 3 + 2] - from[2];
            float t = ex * dx + ey * dy + ez * dz;
            float rx = ex - dx * t, ry = ey - dy * t, rz = ez - dz * t;
            sum += (float) Math.sqrt(rx * rx + ry * ry + rz * rz);
        }
        return nv == 0 ? Float.MAX_VALUE : sum / nv;
    }

    public boolean skin(Function<String, Matrix4f> model) {
        sliced = false;
        for (int i = 0; i < names.length; i++) {
            mats[i] = model.apply(names[i]);
            if (mats[i] == null) return false;
        }
        int nv = p.length / 3;
        for (int l = 0; l < nv; l++) {
            float sx = 0f, sy = 0f, sz = 0f;
            for (int k = 0; k < 4; k++) {
                int b = qb[l * 4 + k];
                if (b < 0) continue;
                Matrix4f m = mats[b];
                float w = qw[l * 4 + k];
                float bx = q[l * 12 + k * 3], by = q[l * 12 + k * 3 + 1], bz = q[l * 12 + k * 3 + 2];
                sx += w * (m.m00 * bx + m.m01 * by + m.m02 * bz + m.m03);
                sy += w * (m.m10 * bx + m.m11 * by + m.m12 * bz + m.m13);
                sz += w * (m.m20 * bx + m.m21 * by + m.m22 * bz + m.m23);
            }
            p[l * 3] = sx;
            p[l * 3 + 1] = sy;
            p[l * 3 + 2] = sz;
        }
        Arrays.fill(vn, 0f);
        for (int t = 0; t < tri.length; t += 3) {
            int i0 = tri[t] * 3, i1 = tri[t + 1] * 3, i2 = tri[t + 2] * 3;
            float e1x = p[i1] - p[i0], e1y = p[i1 + 1] - p[i0 + 1], e1z = p[i1 + 2] - p[i0 + 2];
            float e2x = p[i2] - p[i0], e2y = p[i2 + 1] - p[i0 + 1], e2z = p[i2 + 2] - p[i0 + 2];
            float nx = e1y * e2z - e1z * e2y, ny = e1z * e2x - e1x * e2z, nz = e1x * e2y - e1y * e2x;
            for (int i : new int[] { i0, i1, i2 }) {
                vn[i] += nx;
                vn[i + 1] += ny;
                vn[i + 2] += nz;
            }
        }
        for (int l = 0; l < nv; l++) {
            float lx = vn[l * 3], ly = vn[l * 3 + 1], lz = vn[l * 3 + 2];
            float d = (float) Math.sqrt(lx * lx + ly * ly + lz * lz);
            if (d > 1e-12f) {
                vn[l * 3] = lx / d;
                vn[l * 3 + 1] = ly / d;
                vn[l * 3 + 2] = lz / d;
            }
        }
        return true;
    }

    public void slice(float[] from, float[] to, float[] frameZ, float[] frameY) {
        sliced = false;
        for (int k = 0; k < 3; k++) {
            a[k] = from[k];
            x[k] = to[k] - from[k];
        }
        len = norm(x);
        if (len < 1e-6f) return;
        float zx = dot(frameZ, x);
        for (int k = 0; k < 3; k++) z[k] = frameZ[k] - x[k] * zx;
        if (norm(z) < 1e-6f) return;
        y[0] = x[1] * z[2] - x[2] * z[1];
        y[1] = x[2] * z[0] - x[0] * z[2];
        y[2] = x[0] * z[1] - x[1] * z[0];
        if (dot(y, frameY) < 0f) for (int k = 0; k < 3; k++) y[k] = -y[k];
        int nt = tri.length / 3;
        for (int s = 0; s < SLICES; s++) {
            float t = (float) s / (SLICES - 1);
            float cx = a[0] + x[0] * len * t, cy = a[1] + x[1] * len * t, cz = a[2] + x[2] * len * t;
            float axial = len * t;
            int nn = 0;
            for (int i = 0; i < nt; i++) {
                float lo = Float.MAX_VALUE, hi = -Float.MAX_VALUE;
                for (int c = 0; c < 3; c++) {
                    int v = tri[i * 3 + c] * 3;
                    float d = (p[v] - a[0]) * x[0] + (p[v + 1] - a[1]) * x[1] + (p[v + 2] - a[2]) * x[2];
                    lo = Math.min(lo, d);
                    hi = Math.max(hi, d);
                }
                if (lo <= axial + 1e-5f && hi >= axial - 1e-5f) near[nn++] = i;
            }
            int hits = 0, owned = 0;
            for (int r = 0; r < RAYS && nn > 0; r++) {
                double th = 2 * Math.PI * r / RAYS;
                float c = (float) Math.cos(th), sn = (float) Math.sin(th);
                float dx = z[0] * c + y[0] * sn, dy = z[1] * c + y[1] * sn, dz = z[2] * c + y[2] * sn;
                ownT[r] = outermost(cx, cy, cz, dx, dy, dz, near, nn, true);
                ownI[r] = castTri;
                ownU[r] = castB1;
                ownV[r] = castB2;
                anyT[r] = outermost(cx, cy, cz, dx, dy, dz, near, nn, false);
                anyI[r] = castTri;
                anyU[r] = castB1;
                anyV[r] = castB2;
                if (ownT[r] > 0f) sorted[owned++] = ownT[r];
            }
            float med = -1f;
            if (owned > 0) {
                java.util.Arrays.sort(sorted, 0, owned);
                med = sorted[owned / 2];
            }
            for (int r = 0; r < RAYS && nn > 0; r++) {
                double th = 2 * Math.PI * r / RAYS;
                float c = (float) Math.cos(th), sn = (float) Math.sin(th);
                float dx = z[0] * c + y[0] * sn, dy = z[1] * c + y[1] * sn, dz = z[2] * c + y[2] * sn;
                boolean useOwn = ownT[r] > 0f && (anyT[r] <= 0f || med < 0f || Math.abs(ownT[r] - med) <= 2f * Math.abs(anyT[r] - med) + 0.002f);
                float best = useOwn ? ownT[r] : anyT[r];
                int at = (s * RAYS + r) * 3;
                if (best <= 0f) {
                    rad[s * RAYS + r] = -1f;
                    continue;
                }
                hits++;
                hit[at] = cx + dx * best;
                hit[at + 1] = cy + dy * best;
                hit[at + 2] = cz + dz * best;
                rad[s * RAYS + r] = best;
                if (useOwn) normalAt(ownI[r], ownU[r], ownV[r], dx, dy, dz, hitN, at);
                else normalAt(anyI[r], anyU[r], anyV[r], dx, dy, dz, hitN, at);
            }
            ok[s] = hits >= RAYS * 0.6f;
            if (!ok[s]) continue;
            hits -= despike(s);
            if (hits < RAYS) fill(s, cx, cy, cz);
            int base = s * (RAYS + 1);
            cum[base] = 0f;
            for (int r = 0; r < RAYS; r++) {
                int i0 = (s * RAYS + r) * 3, i1 = (s * RAYS + (r + 1) % RAYS) * 3;
                float ex = hit[i1] - hit[i0], ey = hit[i1 + 1] - hit[i0 + 1], ez = hit[i1 + 2] - hit[i0 + 2];
                cum[base + r + 1] = cum[base + r] + (float) Math.sqrt(ex * ex + ey * ey + ez * ez);
            }
            span[s] = cum[base + RAYS] * Reach.ARC / (float) (2 * Math.PI);
        }
        sliced = true;
    }

    public boolean surface(float lx, float ly, float lift, float[] out, float[] normal) {
        if (!sliced || lx < 0f || lx > 1f || lx != lx || ly != ly) return false;
        float f = lx * (SLICES - 1);
        int s0 = Math.min(SLICES - 2, (int) f);
        float t = f - s0;
        if (!at(s0, ly, tmpP, tmpN) || !at(s0 + 1, ly, tmpP2, tmpN2)) return false;
        for (int k = 0; k < 3; k++) {
            normal[k] = tmpN[k] + (tmpN2[k] - tmpN[k]) * t;
            out[k] = tmpP[k] + (tmpP2[k] - tmpP[k]) * t;
        }
        if (norm(normal) < 1e-6f) return false;
        if (!snap(lx, out, normal)) return false;
        for (int k = 0; k < 3; k++) out[k] += normal[k] * lift;
        return true;
    }

    private boolean snap(float lx, float[] out, float[] normal) {
        float axial = lx * len;
        float cx = a[0] + x[0] * axial, cy = a[1] + x[1] * axial, cz = a[2] + x[2] * axial;
        float dx = out[0] - cx, dy = out[1] - cy, dz = out[2] - cz;
        float along = dx * x[0] + dy * x[1] + dz * x[2];
        dx -= x[0] * along;
        dy -= x[1] * along;
        dz -= x[2] * along;
        float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (d < 1e-6f) return false;
        dx /= d;
        dy /= d;
        dz /= d;
        int n = tri.length / 3;
        float own = outermost(cx, cy, cz, dx, dy, dz, null, n, true);
        int oi = castTri;
        float ou = castB1, ov = castB2;
        float any = outermost(cx, cy, cz, dx, dy, dz, null, n, false);
        float best;
        if (own > 0f && (any <= 0f || Math.abs(own - d) <= 2f * Math.abs(any - d) + 0.002f)) {
            best = own;
            castTri = oi;
            castB1 = ou;
            castB2 = ov;
        } else {
            best = any;
        }
        if (best <= 0f) return false;
        out[0] = cx + dx * best;
        out[1] = cy + dy * best;
        out[2] = cz + dz * best;
        normalAt(castTri, castB1, castB2, dx, dy, dz, normal, 0);
        return true;
    }

    private boolean at(int s, float ly, float[] out, float[] normal) {
        if (!ok[s]) return false;
        int base = s * (RAYS + 1);
        float per = cum[base + RAYS];
        if (per < 1e-6f) return false;
        float u = (ly - 0.5f) * span[s];
        u = u - (float) Math.floor(u / per) * per;
        int r = 0;
        while (r < RAYS - 1 && cum[base + r + 1] < u) r++;
        float seg = cum[base + r + 1] - cum[base + r];
        float t = seg < 1e-9f ? 0f : (u - cum[base + r]) / seg;
        int i0 = (s * RAYS + r) * 3, i1 = (s * RAYS + (r + 1) % RAYS) * 3;
        for (int k = 0; k < 3; k++) {
            out[k] = hit[i0 + k] + (hit[i1 + k] - hit[i0 + k]) * t;
            normal[k] = hitN[i0 + k] + (hitN[i1 + k] - hitN[i0 + k]) * t;
        }
        return norm(normal) > 1e-6f;
    }

    public boolean pick(float[] from, float[] dir, float[] out) {
        if (!sliced) return false;
        float any = nearest(from, dir, false);
        if (any < 0f) return false;
        float own = nearest(from, dir, true);
        float offAny = map(from, dir, any, out);
        if (own < 0f || own - any < 1e-4f || offAny >= 0f && offAny <= 0.004f) return offAny >= 0f;
        float lx = out[0], ly = out[1];
        float offOwn = map(from, dir, own, out);
        if (offOwn >= 0f && (offAny < 0f || offOwn < offAny)) return true;
        out[0] = lx;
        out[1] = ly;
        return offAny >= 0f;
    }

    private float map(float[] from, float[] dir, float best, float[] out) {
        float hx = from[0] + dir[0] * best - a[0], hy = from[1] + dir[1] * best - a[1], hz = from[2] + dir[2] * best - a[2];
        float axial = hx * x[0] + hy * x[1] + hz * x[2];
        float lx = axial / len;
        if (lx < 0f || lx > 1f) return -1f;
        float rx = hx - x[0] * axial, ry = hy - x[1] * axial, rz = hz - x[2] * axial;
        double th = Math.atan2(rx * y[0] + ry * y[1] + rz * y[2], rx * z[0] + ry * z[1] + rz * z[2]);
        if (th < 0) th += 2 * Math.PI;
        float f = lx * (SLICES - 1);
        int s0 = Math.min(SLICES - 2, (int) f);
        float t = f - s0;
        if (!ok[s0] || !ok[s0 + 1]) return -1f;
        float ly0 = lyAt(s0, th), ly1 = lyAt(s0 + 1, th);
        float ly = ly0 + (ly1 - ly0) * t;
        for (int it = 0; it < 6; it++) {
            double e0 = turn(th, angle(s0, t, ly));
            double e1 = turn(th, angle(s0, t, ly + 1e-3f));
            double slope = (e0 - e1) / 1e-3;
            if (Double.isNaN(e0) || Double.isNaN(e1) || Math.abs(slope) < 1e-6) break;
            float step = (float) (e0 / slope);
            ly += Math.max(-0.2f, Math.min(0.2f, step));
            if (Math.abs(step) < 1e-5f) break;
        }
        out[0] = lx;
        out[1] = ly;
        if (!at(s0, ly, tmpP, tmpN) || !at(s0 + 1, ly, tmpP2, tmpN2)) return 1f;
        float ex = tmpP[0] + (tmpP2[0] - tmpP[0]) * t - a[0] - hx, ey = tmpP[1] + (tmpP2[1] - tmpP[1]) * t - a[1] - hy, ez = tmpP[2] + (tmpP2[2] - tmpP[2]) * t - a[2] - hz;
        return (float) Math.sqrt(ex * ex + ey * ey + ez * ez);
    }

    private double angle(int s0, float t, float ly) {
        if (!at(s0, ly, tmpP, tmpN) || !at(s0 + 1, ly, tmpP2, tmpN2)) return Double.NaN;
        float axial = (s0 + t) / (SLICES - 1) * len;
        float dx = tmpP[0] + (tmpP2[0] - tmpP[0]) * t - a[0] - x[0] * axial;
        float dy = tmpP[1] + (tmpP2[1] - tmpP[1]) * t - a[1] - x[1] * axial;
        float dz = tmpP[2] + (tmpP2[2] - tmpP[2]) * t - a[2] - x[2] * axial;
        return Math.atan2(dx * y[0] + dy * y[1] + dz * y[2], dx * z[0] + dy * z[1] + dz * z[2]);
    }

    private static double turn(double want, double got) {
        double d = want - got;
        while (d > Math.PI) d -= 2 * Math.PI;
        while (d < -Math.PI) d += 2 * Math.PI;
        return d;
    }

    private float lyAt(int s, double th) {
        int base = s * (RAYS + 1);
        double ray = th / (2 * Math.PI) * RAYS;
        int r = Math.min(RAYS - 1, (int) ray);
        float t = chord(s, r, th);
        float per = cum[base + RAYS];
        float u = cum[base + r] + (cum[base + r + 1] - cum[base + r]) * t;
        if (u > per / 2f) u -= per;
        return 0.5f + u / span[s];
    }

    private float chord(int s, int r, double th) {
        float axial = (float) s / (SLICES - 1) * len;
        float cx = a[0] + x[0] * axial, cy = a[1] + x[1] * axial, cz = a[2] + x[2] * axial;
        int i0 = (s * RAYS + r) * 3, i1 = (s * RAYS + (r + 1) % RAYS) * 3;
        float p0z = (hit[i0] - cx) * z[0] + (hit[i0 + 1] - cy) * z[1] + (hit[i0 + 2] - cz) * z[2];
        float p0y = (hit[i0] - cx) * y[0] + (hit[i0 + 1] - cy) * y[1] + (hit[i0 + 2] - cz) * y[2];
        float p1z = (hit[i1] - cx) * z[0] + (hit[i1 + 1] - cy) * z[1] + (hit[i1 + 2] - cz) * z[2];
        float p1y = (hit[i1] - cx) * y[0] + (hit[i1 + 1] - cy) * y[1] + (hit[i1 + 2] - cz) * y[2];
        float uz = (float) Math.cos(th), uy = (float) Math.sin(th);
        float den = uz * (p1y - p0y) - uy * (p1z - p0z);
        if (Math.abs(den) < 1e-12f) return 0f;
        float f = -(uz * p0y - uy * p0z) / den;
        return Math.max(0f, Math.min(1f, f));
    }

    public float arc(float lx, float ly0, float ly1) {
        if (!sliced || lx < 0f || lx > 1f) return -1f;
        float f = lx * (SLICES - 1);
        int s0 = Math.min(SLICES - 2, (int) f);
        float t = f - s0;
        if (!ok[s0] || !ok[s0 + 1]) return -1f;
        return Math.abs(ly1 - ly0) * (span[s0] + (span[s0 + 1] - span[s0]) * t);
    }

    public boolean visibleMid(float[] eye, float[] out) {
        if (!sliced) return false;
        double sc = 0, ss = 0;
        for (float lx : new float[] { 0.3f, 0.5f, 0.7f }) {
            int s = Math.round(lx * (SLICES - 1));
            if (!ok[s] || !front(s, 0, eye)) continue;
            int back = 0, fwd = 0;
            while (back < RAYS / 2 && front(s, (RAYS - back - 1) % RAYS, eye)) back++;
            while (fwd < RAYS / 2 && front(s, fwd + 1, eye)) fwd++;
            if (back >= RAYS / 2 && fwd >= RAYS / 2) continue;
            int base = s * (RAYS + 1);
            float per = cum[base + RAYS];
            float mid = (cum[base + fwd] + cum[base + RAYS - back] - per) / 2f;
            if (mid < 0f) mid += per;
            int r = 0;
            while (r < RAYS - 1 && cum[base + r + 1] < mid) r++;
            float seg = cum[base + r + 1] - cum[base + r];
            double th = 2 * Math.PI * (r + (seg < 1e-9f ? 0f : (mid - cum[base + r]) / seg)) / RAYS;
            sc += Math.cos(th);
            ss += Math.sin(th);
        }
        if (sc * sc + ss * ss < 1e-6) return false;
        double th = Math.atan2(ss, sc);
        float c = (float) Math.cos(th), sn = (float) Math.sin(th);
        for (int k = 0; k < 3; k++) out[k] = z[k] * c + y[k] * sn;
        return true;
    }

    private boolean front(int s, int r, float[] eye) {
        int at = (s * RAYS + r) * 3;
        return hitN[at] * (eye[0] - hit[at]) + hitN[at + 1] * (eye[1] - hit[at + 1]) + hitN[at + 2] * (eye[2] - hit[at + 2]) > 0f;
    }

    public float half(float lx, float[] side) {
        if (!sliced || lx < 0f || lx > 1f) return -1f;
        float f = lx * (SLICES - 1);
        int s0 = Math.min(SLICES - 2, (int) f);
        float t = f - s0;
        if (!ok[s0] || !ok[s0 + 1]) return -1f;
        double th = Math.atan2(dot(side, y), dot(side, z));
        if (th < 0) th += 2 * Math.PI;
        double ray = th / (2 * Math.PI) * RAYS;
        int r = Math.min(RAYS - 1, (int) ray), r1 = (r + 1) % RAYS;
        float u = (float) (ray - r);
        float h0 = rad[s0 * RAYS + r] + (rad[s0 * RAYS + r1] - rad[s0 * RAYS + r]) * u;
        float h1 = rad[(s0 + 1) * RAYS + r] + (rad[(s0 + 1) * RAYS + r1] - rad[(s0 + 1) * RAYS + r]) * u;
        return h0 + (h1 - h0) * t;
    }

    private final float[] ownT = new float[RAYS], ownU = new float[RAYS], ownV = new float[RAYS], anyT = new float[RAYS], anyU = new float[RAYS], anyV = new float[RAYS], sorted = new float[RAYS];
    private final int[] ownI = new int[RAYS], anyI = new int[RAYS];

    private float outermost(float cx, float cy, float cz, float dx, float dy, float dz, int[] list, int n, boolean own) {
        float best = -1f;
        castTri = -1;
        for (int j = 0; j < n; j++) {
            int i = list == null ? j : list[j];
            if (own && !core[i]) continue;
            float tt = ray(cx, cy, cz, dx, dy, dz, i);
            if (tt > best) {
                best = tt;
                castTri = i;
                castB1 = bary[1];
                castB2 = bary[2];
            }
        }
        return best;
    }

    private float nearest(float[] from, float[] dir, boolean own) {
        float best = Float.MAX_VALUE;
        int nt = tri.length / 3;
        for (int i = 0; i < nt; i++) {
            if (own && !core[i]) continue;
            float tt = ray(from[0], from[1], from[2], dir[0], dir[1], dir[2], i);
            if (tt > 0f && tt < best) best = tt;
        }
        return best == Float.MAX_VALUE ? -1f : best;
    }

    private final float[] around = new float[5], spiked = new float[RAYS];

    private int despike(int s) {
        int base = s * RAYS, removed = 0;
        for (int r = 0; r < RAYS; r++) spiked[r] = rad[base + r];
        for (int r = 0; r < RAYS; r++) {
            if (spiked[r] < 0f) continue;
            int m = 0;
            for (int k = -2; k <= 2; k++) {
                float v = spiked[(r + k + RAYS) % RAYS];
                if (v >= 0f) around[m++] = v;
            }
            if (m < 3) continue;
            java.util.Arrays.sort(around, 0, m);
            float med = around[m / 2];
            if (Math.abs(spiked[r] - med) > 0.35f * med) {
                rad[base + r] = -1f;
                removed++;
            }
        }
        return removed;
    }

    private void fill(int s, float cx, float cy, float cz) {
        for (int r = 0; r < RAYS; r++) {
            if (rad[s * RAYS + r] >= 0f) continue;
            int back = 1, fwd = 1;
            while (back < RAYS && rad[s * RAYS + (r - back + RAYS) % RAYS] < 0f) back++;
            while (fwd < RAYS && rad[s * RAYS + (r + fwd) % RAYS] < 0f) fwd++;
            float r0 = rad[s * RAYS + (r - back + RAYS) % RAYS], r1 = rad[s * RAYS + (r + fwd) % RAYS];
            float radius = r0 + (r1 - r0) * back / (float) (back + fwd);
            double th = 2 * Math.PI * r / RAYS;
            float c = (float) Math.cos(th), sn = (float) Math.sin(th);
            float dx = z[0] * c + y[0] * sn, dy = z[1] * c + y[1] * sn, dz = z[2] * c + y[2] * sn;
            int at = (s * RAYS + r) * 3;
            hit[at] = cx + dx * radius;
            hit[at + 1] = cy + dy * radius;
            hit[at + 2] = cz + dz * radius;
            hitN[at] = dx;
            hitN[at + 1] = dy;
            hitN[at + 2] = dz;
        }
        for (int r = 0; r < RAYS; r++) {
            if (rad[s * RAYS + r] >= 0f) continue;
            int at = (s * RAYS + r) * 3;
            float ex = hit[at] - cx, ey = hit[at + 1] - cy, ez = hit[at + 2] - cz;
            rad[s * RAYS + r] = (float) Math.sqrt(ex * ex + ey * ey + ez * ez);
        }
    }

    private float ray(float ox, float oy, float oz, float dx, float dy, float dz, int i) {
        int i0 = tri[i * 3] * 3, i1 = tri[i * 3 + 1] * 3, i2 = tri[i * 3 + 2] * 3;
        float e1x = p[i1] - p[i0], e1y = p[i1 + 1] - p[i0 + 1], e1z = p[i1 + 2] - p[i0 + 2];
        float e2x = p[i2] - p[i0], e2y = p[i2 + 1] - p[i0 + 1], e2z = p[i2 + 2] - p[i0 + 2];
        float px = dy * e2z - dz * e2y, py = dz * e2x - dx * e2z, pz = dx * e2y - dy * e2x;
        float det = e1x * px + e1y * py + e1z * pz;
        if (Math.abs(det) < 1e-12f) return -1f;
        float inv = 1f / det;
        float tx = ox - p[i0], ty = oy - p[i0 + 1], tz = oz - p[i0 + 2];
        float u = (tx * px + ty * py + tz * pz) * inv;
        if (u < -1e-5f || u > 1f + 1e-5f) return -1f;
        float qx = ty * e1z - tz * e1y, qy = tz * e1x - tx * e1z, qz = tx * e1y - ty * e1x;
        float v = (dx * qx + dy * qy + dz * qz) * inv;
        if (v < -1e-5f || u + v > 1f + 1e-5f) return -1f;
        float t = (e2x * qx + e2y * qy + e2z * qz) * inv;
        if (t <= 0f) return -1f;
        bary[0] = 1f - u - v;
        bary[1] = u;
        bary[2] = v;
        return t;
    }

    private void normalAt(int i, float u, float v, float dx, float dy, float dz, float[] out, int at) {
        int i0 = tri[i * 3] * 3, i1 = tri[i * 3 + 1] * 3, i2 = tri[i * 3 + 2] * 3;
        float w = 1f - u - v;
        float nx = vn[i0] * w + vn[i1] * u + vn[i2] * v;
        float ny = vn[i0 + 1] * w + vn[i1 + 1] * u + vn[i2 + 1] * v;
        float nz = vn[i0 + 2] * w + vn[i1 + 2] * u + vn[i2 + 2] * v;
        if (nx * dx + ny * dy + nz * dz < 0f) {
            nx = -nx;
            ny = -ny;
            nz = -nz;
        }
        float d = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (d < 1e-9f) {
            nx = dx;
            ny = dy;
            nz = dz;
            d = 1f;
        }
        out[at] = nx / d;
        out[at + 1] = ny / d;
        out[at + 2] = nz / d;
    }

    private static float dot(float[] u, float[] v) {
        return u[0] * v[0] + u[1] * v[1] + u[2] * v[2];
    }

    private static float norm(float[] v) {
        float d = (float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
        if (d > 1e-12f) {
            v[0] /= d;
            v[1] /= d;
            v[2] /= d;
        }
        return d;
    }
}
