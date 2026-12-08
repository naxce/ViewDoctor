package viewdoctor;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import org.lwjgl.util.vector.Matrix4f;

import zombie.characters.IsoPlayer;
import zombie.core.Core;
import zombie.core.skinnedmodel.animation.AnimationPlayer;
import zombie.core.skinnedmodel.model.Model;
import zombie.core.skinnedmodel.model.SkinningBone;
import zombie.core.skinnedmodel.model.SkinningData;
import zombie.iso.Vector3;

public final class Pose {
    private static final float BLEND_SECONDS = 0.9f;
    private static final float LOOK_RATE = 4f;
    private static final float FRAME_RATE = 0.8f;
    private static final float HIP_HIDDEN = 0.45f;
    private static final float FACING = 0.4f;
    private static final float MAX_ROLL = 1.05f;
    private static final float REAIM = (float) Math.cos(Math.toRadians(35));
    private static final float SWAY = 0.009f;
    private static final float BREATH = 0.005f;
    private static final float FLINCH = 0.045f;
    private static final float ARM_METRES = 0.56f;
    private static final float LEG_METRES = 0.85f;
    private static final float HEAD_METRES = 1.55f;
    private static final float EYE_UP = 0.1f;
    private static final float EYE_AHEAD = 0.06f;
    private static final float MIN_PITCH = -1.45f;

    private static final String[][] PARTS = {
        { "Hand_L", "arm", "L", "L_Hand", "L_Finger1" },
        { "ForeArm_L", "arm", "L", "L_Forearm", "L_Hand" },
        { "UpperArm_L", "arm", "L", "L_UpperArm", "L_Forearm" },
        { "Hand_R", "arm", "R", "R_Hand", "R_Finger1" },
        { "ForeArm_R", "arm", "R", "R_Forearm", "R_Hand" },
        { "UpperArm_R", "arm", "R", "R_UpperArm", "R_Forearm" },
        { "Torso_Upper", "", "", "Spine1", "Neck" },
        { "Torso_Lower", "", "", "Spine", "Spine1" },
        { "Groin", "", "", "Pelvis", "Spine" },
        { "UpperLeg_L", "leg", "L", "L_Thigh", "L_Calf" },
        { "UpperLeg_R", "leg", "R", "R_Thigh", "R_Calf" },
        { "LowerLeg_L", "leg", "L", "L_Calf", "L_Foot" },
        { "LowerLeg_R", "leg", "R", "R_Calf", "R_Foot" },
        { "Foot_L", "leg", "L", "L_Foot", "L_Toe0" },
        { "Foot_R", "leg", "R", "R_Foot", "R_Toe0" },
    };

    private static final float[] K = {
        0.8f, 0.05f, 0.1f, 0.3f, 1f, 0.6f,
        0.45f, 0.3f, -0.05f, 0.6f, 0.7f, 1f,
        0.4f, 0.4f, -0.1f, 0.6f, 0.7f, 1f,
        1.35f, 0.75f, 0.008f,
        0.8f, -1f, -0.2f,
        0.16f,
    };

    static volatile boolean active;
    static volatile boolean broken;
    private static volatile String[] spec;
    private static volatile String freeSide = "";

    static volatile boolean seen;
    static volatile float screenX, screenY, screenAngle, screenLength;
    static volatile float screenAX, screenAY, screenBX, screenBY, screenWA, screenWB;

    static final float[] a = new float[3], b = new float[3];
    static final float[] frameX = new float[3], frameY = new float[3], frameZ = new float[3];
    static volatile float radius, length, unit = 1f;
    static volatile boolean flat, framed;
    public static volatile boolean lifting;
    static volatile String limbBone = "";
    static volatile Matrix4f limbMatrix;
    static final float[] handDir = new float[3];
    static final float[] normal = new float[3];
    private static volatile Limb skin;
    private static final float[] flatLocal = new float[3];
    private static volatile boolean flatKnown;
    private static float clock;
    static volatile float flinchK;
    private static volatile float flinchT = 1f;
    private static float shownFlinch;
    private static boolean sideFixed;
    private static final Matrix4f spin = new Matrix4f(), spun = new Matrix4f();
    private static Limb checked;
    private static String[] heldSpec;
    private static volatile boolean skinReady;
    private static boolean held;
    private static final float[] heldZ = new float[3], heldEye = new float[3];
    private static boolean centre;

    static volatile float toolX = 0.5f, toolY = 0.5f, cursorX = 0.5f, cursorY = 0.5f;
    static volatile boolean toolWanted, toolFree = true, cursorHit;

    static volatile float shownX, shownY;
    private static final float[] lastOrigin = new float[3], showAt = new float[3], showN = new float[3];
    private static volatile float lastTurn, lastScale = 1f;
    private static float[] camera;
    private static final float[] ra = new float[3], rb = new float[3], ry = new float[3], rz = new float[3];
    private static volatile float rr;
    private static volatile boolean pickable;
    private static final float[] pickClip = new float[16], picked = new float[2];
    private static float handWeight;
    private static boolean handPlaced;
    private static final float[] handAt = new float[3], toolAt = new float[3];

    private static final String[] LIMB = { "Hand", "ForeArm", "UpperArm", "UpperLeg", "LowerLeg", "Foot", "Torso", "Groin" };
    private static final float[] RADIUS = { 0.045f, 0.04f, 0.05f, 0.08f, 0.06f, 0.05f, 0.15f, 0.12f };

    private static float weight;
    private static float easeIn;
    private static float restPitch = Float.NaN, restYaw = Float.NaN, pitchFix = 0f;
    private static long lastNanos;

    private static SkinningData bound;
    private static String[] boundSpec;
    private static String boundFree;
    private static int upper, fore, hand, toe, head, boneA, boneB, clavL, clavR, prop;
    private static int freeUpper, freeFore, freeHand, freeProp;
    private static int[] upperSet, foreSet, freeUpperSet, freeForeSet;
    private static Matrix4f[] models;

    private static final Vector3 across = new Vector3();
    private static final Vector3 along = new Vector3();
    private static final Matrix4f parentInverse = new Matrix4f();

    private static volatile int linked;
    private static Field viewOn, viewThird, lookYaw, lookPitch;
    private static Field viewProjection, frames, frameNumber, camX, camY, camZ, eyeX, eyeY, eyeZ;
    private static Method matrixGet;
    private static final float LEVEL = 2.4494896f;
    private static final float[] clip = new float[16];

    private Pose() {}

    public static String freeHand(String part, boolean leftUsable, boolean rightUsable) {
        boolean armPart = part.startsWith("Hand") || part.startsWith("ForeArm") || part.startsWith("UpperArm");
        if (armPart && part.endsWith("_L")) return rightUsable ? "R" : "";
        if (armPart && part.endsWith("_R")) return leftUsable ? "L" : "";
        return rightUsable ? "R" : leftUsable ? "L" : "";
    }

    public static float blend(float weight, float dt, boolean active, float easeIn) {
        if (!active) return Math.max(0f, weight - dt / BLEND_SECONDS);
        return Math.min(1f, weight + dt / (easeIn > 0f ? easeIn : BLEND_SECONDS));
    }

    static boolean start(String part, boolean leftUsable, boolean rightUsable) {
        return start(part, leftUsable, rightUsable, 0f);
    }

    static boolean start(String part, boolean leftUsable, boolean rightUsable, float ease) {
        if (broken) return false;
        for (String[] s : PARTS) {
            if (s[0].equals(part)) {
                freeSide = freeHand(part, leftUsable, rightUsable);
                spec = s;
                skinReady = false;
                held = false;
                flatKnown = false;
                sideFixed = false;
                skin = s[1].isEmpty() ? null : Body.limb(IsoPlayer.players[0], part);
                seen = false;
                pickable = false;
                framed = false;
                camera = null;
                handPlaced = false;
                handWeight = 0f;
                toolWanted = false;
                toolFree = true;
                cursorHit = false;
                if (weight <= 0f) {
                    restPitch = restYaw = Float.NaN;
                    pitchFix = 0f;
                }
                easeIn = ease;
                active = true;
                return true;
            }
        }
        return false;
    }

    static void stop() {
        active = false;
        seen = false;
        pickable = false;
        toolWanted = false;
    }

    static void quit() {
        lifting = false;
        held = false;
        skinReady = false;
        seen = false;
        pickable = false;
        framed = false;
        toolFree = true;
        Props.clear();
    }

    public static void posed(AnimationPlayer ap) {
        if (broken || ap == null) return;
        IsoPlayer p = IsoPlayer.players[0];
        if (p == null || ap.getIsoGameCharacter() != p) return;
        if (!active && weight <= 0f) return;
        try {
            run(p, ap);
        } catch (Throwable t) {
            broken = true;
            active = false;
            weight = 0f;
            quit();
            System.out.println("[ViewDoctor] pose failed and is now off, the minigames still work: " + t);
        }
    }

    private static void run(IsoPlayer p, AnimationPlayer ap) {
        long now = System.nanoTime();
        float dt = lastNanos == 0L ? 0f : Math.min(0.1f, (now - lastNanos) * 1e-9f);
        lastNanos = now;
        clock += dt;
        flinchT = Math.min(1f, flinchT + dt / 0.35f);
        weight = blend(weight, dt, active, easeIn);
        if (!active && weight <= 0f) {
            lastNanos = 0L;
            quit();
            return;
        }
        String[] s = spec;
        if (s == null || !ap.isReady() || ap.isRagdolling() || p.isDead() || p.getVehicle() != null) {
            quit();
            return;
        }
        if (!bind(ap, s, freeSide)) {
            quit();
            return;
        }
        for (int i = 0; i < models.length; i++) models[i] = null;
        if (upper >= 0) {
            fill(ap, upperSet);
            fill(ap, foreSet);
        }
        if (freeUpper >= 0) {
            fill(ap, freeUpperSet);
            fill(ap, freeForeSet);
        }
        for (int i : new int[] { head, boneA, boneB, clavL, clavR }) models[i] = ap.getModelTransformAt(i);

        float[] f = facing(p, ap.getRenderedAngle());
        float[] fwd = { f[0], 0f, f[1] };
        float[] right = { -f[1], 0f, f[0] };
        if (dot(sub(pos(models[clavL]), pos(models[clavR])), right) > 0f) scale(right, -1f);
        float w = weight * weight * (3f - 2f * weight);

        float[] hd = pos(models[head]);
        float unit = Reach.dist(pos(models[clavL]), pos(models[clavR])) / 0.32f;
        Pose.unit = Math.max(0.05f, hd[1] / HEAD_METRES);
        float arm = 0f;
        if (upper >= 0) {
            float[] sh = pos(models[upper]), el = pos(models[fore]), hn = pos(models[hand]);
            arm = Reach.dist(sh, el) + Reach.dist(el, hn);
            if ("arm".equals(s[1])) unit = arm / ARM_METRES;
            Pose.unit = "arm".equals(s[1]) ? unit : arm / LEG_METRES;
        }
        float[] eye = eye(hd, fwd, unit);
        lifting = "leg".equals(s[1]) && firstPerson();
        if ("arm".equals(s[1])) raise(ap, s, eye, fwd, right, arm, w);
        else if (lifting) lift(ap, s, fwd, right, arm, w);
        limb(s, eye, Pose.unit);
        skinned(ap);
        hold(ap, dt, w, fwd, right, eye);
        Props.place();

        try {
            Object frame = frame();
            if (frame == null) {
                seen = false;
                pickable = false;
                return;
            }
            float turn = ap.getRenderedAngle() + (float) Math.PI;
            float[] origin = { camX.getFloat(frame) - p.getX(), (p.getZ() - camZ.getFloat(frame)) * LEVEL, camY.getFloat(frame) - p.getY() };
            float[] view = { eyeX.getFloat(frame), eyeY.getFloat(frame), eyeZ.getFloat(frame) };
            for (int i = 0; i < 3; i++) lastOrigin[i] = origin[i];
            lastTurn = turn;
            lastScale = Body.scale(p);
            float[] a = render(origin, turn, boneA), b = render(origin, turn, boneB);
            float[] target = { (a[0] + b[0]) / 2f, (a[1] + b[1]) / 2f, (a[2] + b[2]) / 2f };
            float[] d = sub(target, view);
            float want = clamp((float) Math.atan2(d[1], Math.hypot(d[0], d[2])) + pitchFix, MIN_PITCH, 0.2f);
            if (restPitch != restPitch) {
                restPitch = lookPitch.getFloat(null);
                restYaw = lookYaw.getFloat(null);
            }
            if (active) look(p, dt, want, w);
            else ease(dt, restPitch, restYaw);
            project(a, b, target, view, radius(s[0]));
            if (active && seen) {
                float off = 1f - 2f * screenY / Core.getInstance().getScreenHeight();
                pitchFix = clamp(pitchFix + off * FRAME_RATE * dt, -0.8f, 0.8f);
            }
            aim(a, b, turn);
        } catch (ReflectiveOperationException e) {
            linked = -1;
            seen = false;
            pickable = false;
        }
    }

    private static void lift(AnimationPlayer ap, String[] s, float[] fwd, float[] right, float leg, float w) {
        float out = "L".equals(s[2]) ? -1f : 1f;
        int k = s[0].startsWith("UpperLeg") ? 0 : s[0].startsWith("LowerLeg") ? 6 : 12;
        float[] hip = pos(models[upper]), foot = pos(models[hand]);
        float[] goal = { hip[0], hip[1] + K[k + 1] * leg, hip[2] };
        add(goal, fwd, K[k] * leg);
        add(goal, right, out * K[k + 2] * leg);
        for (int i = 0; i < 3; i++) goal[i] = foot[i] + (goal[i] - foot[i]) * w;
        float[] pole = { 0f, K[k + 4], 0f };
        add(pole, fwd, K[k + 3]);
        add(pole, right, out * K[k + 5]);
        Reach.arm(models, upperSet, foreSet, upper, fore, hand, toe, goal, pole);
        local(ap, upper);
        local(ap, fore);
    }

    private static void limb(String[] s, float[] eye, float unit) {
        Matrix4f m = models[boneA];
        float[] pa = pos(m), pb = pos(models[boneB]);
        float hidden = s[0].startsWith("UpperLeg") ? HIP_HIDDEN : 0f;
        for (int i = 0; i < 3; i++) {
            a[i] = pa[i] + (pb[i] - pa[i]) * hidden;
            b[i] = pb[i];
        }
        flat = s[0].startsWith("Torso") || s[0].equals("Groin");
        radius = radius(s[0]) * K[18] * unit;
        length = Reach.dist(a, b);
        limbBone = "Bip01_" + s[3];
        limbMatrix = m;
        if (held && heldSpec == s) {
            float[] toward = { m.m00 * heldZ[0] + m.m01 * heldZ[1] + m.m02 * heldZ[2], m.m10 * heldZ[0] + m.m11 * heldZ[1] + m.m12 * heldZ[2], m.m20 * heldZ[0] + m.m21 * heldZ[1] + m.m22 * heldZ[2] };
            framed = Reach.frame(a, b, toward, frameX, frameY, frameZ);
            if (!framed || camera == null || drift(m, camera, pa, pb) >= REAIM) return;
        }
        float[] from = camera != null ? camera : eye;
        float[] toward = { from[0] - (pa[0] + pb[0]) / 2f, from[1] - (pa[1] + pb[1]) / 2f, from[2] - (pa[2] + pb[2]) / 2f };
        framed = Reach.frame(a, b, toward, frameX, frameY, frameZ);
        if (framed && active && weight >= 1f && !flat && camera != null) {
            toBone(m, frameZ, heldZ);
            toBone(m, frameZ, heldEye);
            heldSpec = s;
            held = true;
            centre = true;
        }
    }

    private static void toBone(Matrix4f m, float[] v, float[] out) {
        out[0] = m.m00 * v[0] + m.m10 * v[1] + m.m20 * v[2];
        out[1] = m.m01 * v[0] + m.m11 * v[1] + m.m21 * v[2];
        out[2] = m.m02 * v[0] + m.m12 * v[1] + m.m22 * v[2];
    }

    private static float drift(Matrix4f m, float[] from, float[] pa, float[] pb) {
        float[] e = { m.m00 * heldEye[0] + m.m01 * heldEye[1] + m.m02 * heldEye[2], m.m10 * heldEye[0] + m.m11 * heldEye[1] + m.m12 * heldEye[2], m.m20 * heldEye[0] + m.m21 * heldEye[1] + m.m22 * heldEye[2] };
        float[] d = { from[0] - (pa[0] + pb[0]) / 2f, from[1] - (pa[1] + pb[1]) / 2f, from[2] - (pa[2] + pb[2]) / 2f };
        float ea = dot(e, frameX), da = dot(d, frameX);
        for (int i = 0; i < 3; i++) {
            e[i] -= frameX[i] * ea;
            d[i] -= frameX[i] * da;
        }
        if (!Reach.normalize(d) || !Reach.normalize(e)) return 1f;
        return dot(d, e);
    }

    private static void skinned(AnimationPlayer ap) {
        Limb l = skin;
        skinReady = false;
        if (l == null || !framed || flat) return;
        synchronized (l) {
            if (!l.skin(name -> {
                int i = ap.getSkinningBoneIndex(name, -1);
                if (i < 0) return null;
                Matrix4f m = models[i];
                return m != null ? m : ap.getModelTransformAt(i);
            })) {
                Body.disable("a bone of the body mesh is missing from the skeleton: " + String.join(", ", l.needs()));
                skin = null;
                return;
            }
            l.slice(a, b, frameZ, frameY);
            if (checked != l) {
                checked = l;
                float sp = l.spread(a, b);
                if (!(sp > radius * 0.15f && sp < radius * 3f)) {
                    Body.disable("the skin does not line up with the bones (" + sp + " from the bone, cylinder " + radius + ")");
                    skin = null;
                    return;
                }
            }
            if (!flatKnown) learnFlat(l);
            if (centre && held && camera != null && models[boneA] != null) {
                centre = false;
                float[] mid = new float[3];
                if (l.visibleMid(camera, mid)) toBone(models[boneA], mid, heldZ);
            }
        }
        skinReady = true;
    }

    private static void learnFlat(Limb l) {
        Matrix4f m = models[boneA];
        if (m == null || !s1(spec)) return;
        float best = Float.MAX_VALUE;
        float[] side = new float[3], pick = null;
        for (int i = 0; i < 12; i++) {
            double t = Math.PI * i / 12;
            for (int k = 0; k < 3; k++) side[k] = (float) (frameZ[k] * Math.cos(t) + frameY[k] * Math.sin(t));
            float h1 = l.half(0.5f, side);
            float[] back = { -side[0], -side[1], -side[2] };
            float h2 = l.half(0.5f, back);
            if (h1 <= 0f || h2 <= 0f) continue;
            if (h1 + h2 < best) {
                best = h1 + h2;
                pick = side.clone();
            }
        }
        if (pick == null) return;
        float sc = m.m00 * m.m00 + m.m10 * m.m10 + m.m20 * m.m20;
        if (sc < 1e-9f) return;
        flatLocal[0] = (m.m00 * pick[0] + m.m10 * pick[1] + m.m20 * pick[2]) / sc;
        flatLocal[1] = (m.m01 * pick[0] + m.m11 * pick[1] + m.m21 * pick[2]) / sc;
        flatLocal[2] = (m.m02 * pick[0] + m.m12 * pick[1] + m.m22 * pick[2]) / sc;
        flatKnown = true;
    }

    private static boolean s1(String[] s) {
        return s != null && "arm".equals(s[1]) && !s[0].startsWith("UpperArm");
    }

    static void flinch(float k) {
        flinchK = clamp(k, 0f, 1f);
        flinchT = 0f;
    }

    private static float sway(boolean pitch) {
        float t = clock;
        float a = pitch ? (float) (Math.sin(t * 2 * Math.PI * 0.29) * 0.6 + Math.sin(t * 2 * Math.PI * 0.11 + 2.1) * 0.4) : (float) (Math.sin(t * 2 * Math.PI * 0.23 + 0.7) * 0.6 + Math.sin(t * 2 * Math.PI * 0.07 + 1.3) * 0.4);
        float out = a * SWAY;
        if (pitch) {
            out += (float) Math.sin(t * 2 * Math.PI * 0.25) * BREATH;
        }
        return out;
    }

    private static float kick() {
        float t = flinchT;
        return t < 1f ? (float) Math.sin(Math.PI * t) * (1f - t) * FLINCH * flinchK * 2f : 0f;
    }

    static void surface(float lx, float ly, float lift, float[] out) {
        surface(lx, ly, lift, out, normal);
    }

    private static void surface(float lx, float ly, float lift, float[] out, float[] normal) {
        Limb l = skinReady ? skin : null;
        if (l != null) {
            synchronized (l) {
                if (l.surface(lx, ly, lift, out, normal)) return;
            }
        }
        if (flat) {
            Reach.onPatch(a, b, frameY, radius * 2f, lx, ly, radius * K[19] + lift, frameZ, out);
            for (int i = 0; i < 3; i++) normal[i] = frameZ[i];
        } else {
            Reach.onLimb(a, b, frameZ, frameY, radius, lx, ly, lift, out);
            float angle = (ly - 0.5f) * Reach.ARC;
            float c = (float) Math.cos(angle), sn = (float) Math.sin(angle);
            for (int i = 0; i < 3; i++) normal[i] = frameZ[i] * c + frameY[i] * sn;
        }
    }

    static float arc(float lx, float ly0, float ly1) {
        Limb l = skinReady ? skin : null;
        if (l != null) {
            synchronized (l) {
                float d = l.arc(lx, ly0, ly1);
                if (d >= 0f) return d;
            }
        }
        return Math.abs(ly1 - ly0) * (flat ? 2f * radius : Reach.ARC * radius);
    }

    private static void hold(AnimationPlayer ap, float dt, float w, float[] fwd, float[] right, float[] eye) {
        boolean rest = freeUpper >= 0 && !toolWanted && framed && skinReady && !flat;
        boolean can = freeUpper >= 0 && (toolWanted || rest) && framed;
        float[] hn = freeUpper >= 0 ? pos(models[freeHand]) : null;
        if (can && rest) {
            surface(0.3f, 0.85f, 0.03f * unit, toolAt);
            float[] sh = pos(models[freeUpper]), el = pos(models[freeFore]);
            can = Reach.reaches(sh, Reach.dist(sh, el) + Reach.dist(el, hn), toolAt);
        } else if (can) {
            surface(clamp(toolX, -0.3f, 1.3f), clamp(toolY, -0.3f, 1.3f), K[20] * unit, toolAt);
            float[] sh = pos(models[freeUpper]), el = pos(models[freeFore]);
            float[] back = Reach.aside(sub(sh, toolAt), sub(eye, toolAt), frameX);
            if (back != null) {
                for (int i = 0; i < 3; i++) {
                    handDir[i] = back[i];
                    toolAt[i] += back[i] * K[24] * unit;
                }
            }
            can = Reach.reaches(sh, Reach.dist(sh, el) + Reach.dist(el, hn), toolAt);
        }
        toolFree = !can;
        handWeight = can ? Math.min(1f, handWeight + dt * 6f) : Math.max(0f, handWeight - dt * 6f);
        if (freeUpper < 0 || handWeight <= 0.01f) {
            handPlaced = false;
            return;
        }
        if (can) {
            float k = handPlaced ? Math.min(1f, dt * 14f) : 1f;
            if (!handPlaced) for (int i = 0; i < 3; i++) handAt[i] = hn[i];
            handPlaced = true;
            for (int i = 0; i < 3; i++) handAt[i] += (toolAt[i] - handAt[i]) * k;
        }
        float blend = handWeight * w;
        float[] goal = { hn[0] + (handAt[0] - hn[0]) * blend, hn[1] + (handAt[1] - hn[1]) * blend, hn[2] + (handAt[2] - hn[2]) * blend };
        float side = "L".equals(freeSide) ? 1f : -1f;
        float[] pole = { -right[0] * side * K[21] + fwd[0] * K[23], K[22], -right[2] * side * K[21] + fwd[2] * K[23] };
        Reach.arm(models, freeUpperSet, freeForeSet, freeUpper, freeFore, freeHand, goal, pole);
        local(ap, freeUpper);
        local(ap, freeFore);
        if (freeProp >= 0) local(ap, freeProp);
    }

    private static void turned(float[] v, float turn, float[] out) {
        float c = (float) Math.cos(turn), s = (float) Math.sin(turn);
        out[0] = -(c * v[0] + s * v[2]);
        out[1] = v[1];
        out[2] = c * v[2] - s * v[0];
    }

    private static void aim(float[] renderA, float[] renderB, float turn) {
        if (!framed) {
            pickable = false;
            return;
        }
        turned(frameZ, turn, rz);
        turned(frameY, turn, ry);
        float off = flat ? radius * K[19] * 1.5f * lastScale : 0f;
        for (int i = 0; i < 3; i++) {
            ra[i] = renderA[i] + rz[i] * off;
            rb[i] = renderB[i] + rz[i] * off;
        }
        rr = radius * 1.5f * lastScale;
        pickable = true;
    }

    static boolean cursor(float mx, float my) {
        if (!pickable || linked != 1) {
            cursorHit = false;
            return false;
        }
        try {
            float[] c = pickClip;
            matrixGet.invoke(viewProjection.get(null), (Object) c);
            Core core = Core.getInstance();
            float nx = 2f * mx / core.getScreenWidth() - 1f, ny = 1f - 2f * my / core.getScreenHeight();
            float[] n1 = { c[0] - nx * c[3], c[4] - nx * c[7], c[8] - nx * c[11] };
            float[] n2 = { c[1] - ny * c[3], c[5] - ny * c[7], c[9] - ny * c[11] };
            float[] nw = { c[3], c[7], c[11] };
            float[] dir = Reach.cross(n1, n2);
            if (dot(dir, nw) < 0f) scale(dir, -1f);
            float[] from = Reach.unproject(c, nx, ny, 0.05f), eye = Reach.unproject(c, 0f, 0f, 0f);
            if (!Reach.normalize(dir) || from == null || eye == null) {
                cursorHit = false;
                return false;
            }
            camera = Reach.toModel(lastOrigin, lastTurn, eye, lastScale);
            picked[0] = cursorX;
            picked[1] = cursorY;
            Limb l = skinReady ? skin : null;
            boolean hit;
            if (l != null) {
                float[] mf = Reach.toModel(lastOrigin, lastTurn, from, lastScale);
                float[] mt = Reach.toModel(lastOrigin, lastTurn, new float[] { from[0] + dir[0], from[1] + dir[1], from[2] + dir[2] }, lastScale);
                float[] md = Reach.sub(mt, mf);
                Reach.normalize(md);
                synchronized (l) {
                    hit = l.pick(mf, md, picked);
                    if (!hit && !flat) {
                        float px = picked[0], py = picked[1];
                        if (Reach.pick(from, dir, ra, rb, rz, ry, rr, picked) && !l.surface(picked[0], picked[1], 0f, showAt, showN)) {
                            hit = true;
                        } else {
                            picked[0] = px;
                            picked[1] = py;
                        }
                    }
                }
            } else {
                hit = flat ? Reach.pickPatch(from, dir, ra, rb, rz, ry, rr * 2f, picked) : Reach.pick(from, dir, ra, rb, rz, ry, rr, picked);
            }
            cursorX = picked[0];
            cursorY = picked[1];
            cursorHit = hit;
            return hit;
        } catch (ReflectiveOperationException e) {
            linked = -1;
            cursorHit = false;
            return false;
        }
    }

    static boolean show(float lx, float ly) {
        if (!pickable || linked != 1) return false;
        try {
            surface(lx, ly, 0f, showAt, showN);
            float[] p = point(Reach.toRender(lastOrigin, lastTurn, showAt, lastScale));
            if (p == null) return false;
            shownX = p[0];
            shownY = p[1];
            return true;
        } catch (ReflectiveOperationException e) {
            linked = -1;
            return false;
        }
    }

    static boolean visible(float lx, float ly) {
        if (!held || !show(lx, ly)) return true;
        float[] cam = camera;
        if (cam != null) {
            float[] to = sub(cam, showAt);
            if (Reach.normalize(to) && dot(to, showN) < FACING) return false;
        }
        float px = cursorX, py = cursorY;
        boolean ph = cursorHit;
        boolean hit = cursor(shownX, shownY);
        float dx = cursorX - lx, dy = cursorY - ly;
        cursorX = px;
        cursorY = py;
        cursorHit = ph;
        return hit && Math.abs(dx) < 0.03f && Math.abs(dy) < 0.04f;
    }

    static float span() {
        float u = unit;
        return u < 1e-4f ? length : length / u;
    }

    static boolean flatPart() {
        String[] s = spec;
        return s != null && s[1].isEmpty();
    }

    static float aspect() {
        float l = length;
        if (l < 1e-4f) return 1f;
        return (flat ? 2f * radius : Reach.ARC * radius) / l;
    }

    private static float[] render(float[] origin, float turn, int bone) {
        return Reach.toRender(origin, turn, pos(models[bone]), lastScale);
    }

    private static Object frame() throws ReflectiveOperationException {
        if (!firstPerson()) return null;
        Object[] all = (Object[]) frames.get(null);
        Object best = null;
        long newest = Long.MIN_VALUE;
        for (Object f : all) {
            if (f == null) continue;
            long n = frameNumber.getLong(f);
            if (n > newest) {
                newest = n;
                best = f;
            }
        }
        return best;
    }

    private static float[] eye(float[] hd, float[] fwd, float unit) {
        return new float[] { hd[0] + fwd[0] * EYE_AHEAD * unit, hd[1] + EYE_UP * unit, hd[2] + fwd[2] * EYE_AHEAD * unit };
    }

    private static void raise(AnimationPlayer ap, String[] s, float[] eye, float[] fwd, float[] right, float arm, float w) {
        float side = "L".equals(s[2]) ? 1f : -1f;
        float[] goal = { eye[0] + fwd[0] * 0.6f * arm, eye[1] - 0.34f * arm, eye[2] + fwd[2] * 0.6f * arm };
        String part = s[0];
        boolean upperArm = part.startsWith("UpperArm");
        float[] pole = { -right[0] * side * 0.8f - fwd[0] * 0.2f, -1f, -right[2] * side * 0.8f - fwd[2] * 0.2f };
        if (upperArm) {
            goal = new float[] { eye[0] + fwd[0] * 0.55f * arm, eye[1] - 0.55f * arm, eye[2] + fwd[2] * 0.55f * arm };
            add(goal, right, side * 0.05f * arm);
            pole = new float[] { fwd[0] - right[0] * side * 0.3f, 0.3f, fwd[2] - right[2] * side * 0.3f };
        } else {
            add(goal, right, side * 0.04f * arm);
        }
        float[] h = pos(models[hand]);
        for (int i = 0; i < 3; i++) goal[i] = h[i] + (goal[i] - h[i]) * w;
        Reach.arm(models, upperSet, foreSet, upper, fore, hand, goal, pole);
        if (!upperArm) roll(eye, w);
        local(ap, upper);
        local(ap, fore);
        if (prop >= 0) local(ap, prop);
    }

    private static void roll(float[] eye, float w) {
        if (!flatKnown || models[boneA] == null) return;
        float[] el = pos(models[fore]), hn = pos(models[hand]);
        float[] axis = sub(hn, el);
        if (!Reach.normalize(axis)) return;
        Matrix4f m = models[boneA];
        float[] face = { m.m00 * flatLocal[0] + m.m01 * flatLocal[1] + m.m02 * flatLocal[2], m.m10 * flatLocal[0] + m.m11 * flatLocal[1] + m.m12 * flatLocal[2], m.m20 * flatLocal[0] + m.m21 * flatLocal[1] + m.m22 * flatLocal[2] };
        float[] mid = { (el[0] + hn[0]) / 2f, (el[1] + hn[1]) / 2f, (el[2] + hn[2]) / 2f };
        float[] look = sub(eye, mid);
        float fa = dot(face, axis), la = dot(look, axis);
        for (int i = 0; i < 3; i++) {
            face[i] -= axis[i] * fa;
            look[i] -= axis[i] * la;
        }
        if (!Reach.normalize(face) || !Reach.normalize(look)) return;
        if (!sideFixed) {
            if (dot(face, look) < 0f) scale(flatLocal, -1f);
            sideFixed = true;
            return;
        }
        float angle = (float) Math.acos(clamp(dot(face, look), -1f, 1f));
        float sign = dot(Reach.cross(face, look), axis) >= 0f ? 1f : -1f;
        float a = Math.min(angle, MAX_ROLL) * w;
        if (a < 1e-3f) return;
        float best = -2f, pick = 0f;
        for (float t : new float[] { a * sign, -a * sign }) {
            Reach.about(axis, el, t, spin);
            Matrix4f.mul(m, spin, spun);
            float[] f2 = { spun.m00 * flatLocal[0] + spun.m01 * flatLocal[1] + spun.m02 * flatLocal[2], spun.m10 * flatLocal[0] + spun.m11 * flatLocal[1] + spun.m12 * flatLocal[2], spun.m20 * flatLocal[0] + spun.m21 * flatLocal[1] + spun.m22 * flatLocal[2] };
            float d = Math.abs(dot(f2, look));
            if (d > best) {
                best = d;
                pick = t;
            }
        }
        Reach.about(axis, el, pick, spin);
        for (int i : foreSet) Matrix4f.mul(models[i], spin, models[i]);
    }

    private static void ease(float dt, float to, float yawTo) throws ReflectiveOperationException {
        float now = lookPitch.getFloat(null) - shownFlinch;
        shownFlinch = 0f;
        float k = Math.min(1f, dt * LOOK_RATE);
        lookPitch.setFloat(null, now + (to - now) * k);
        float yaw = lookYaw.getFloat(null), turn = yawTo - yaw;
        lookYaw.setFloat(null, yaw + (float) Math.atan2(Math.sin(turn), Math.cos(turn)) * k);
    }

    private static void look(IsoPlayer p, float dt, float want, float w) throws ReflectiveOperationException {
        float now = lookPitch.getFloat(null) - shownFlinch;
        float goal = want + sway(true) * w;
        float eased = now + (goal - now) * Math.min(1f, dt * LOOK_RATE) * w;
        shownFlinch = kick() * w;
        lookPitch.setFloat(null, eased + shownFlinch);
        lookYaw.setFloat(null, p.getDirectionAngleRadians() + sway(false) * w);
    }

    private static float[] point(float[] at) throws ReflectiveOperationException {
        matrixGet.invoke(viewProjection.get(null), (Object) clip);
        float x = clip[0] * at[0] + clip[4] * at[1] + clip[8] * at[2] + clip[12];
        float y = clip[1] * at[0] + clip[5] * at[1] + clip[9] * at[2] + clip[13];
        float w = clip[3] * at[0] + clip[7] * at[1] + clip[11] * at[2] + clip[15];
        if (w < 1e-3f) return null;
        Core core = Core.getInstance();
        return new float[] { core.getScreenWidth() * (0.5f + 0.5f * x / w), core.getScreenHeight() * (0.5f - 0.5f * y / w) };
    }

    private static float radius(String part) {
        for (int i = 0; i < LIMB.length; i++) if (part.startsWith(LIMB[i])) return RADIUS[i];
        return 0.05f;
    }

    private static void project(float[] a, float[] b, float[] target, float[] view, float r) throws ReflectiveOperationException {
        float[] t = point(target), pa = point(a), pb = point(b);
        if (t == null || pa == null || pb == null) {
            seen = false;
            return;
        }
        screenX = t[0];
        screenY = t[1];
        screenAngle = (float) Math.atan2(pb[1] - pa[1], pb[0] - pa[0]);
        screenLength = (float) Math.hypot(pb[0] - pa[0], pb[1] - pa[1]);
        float[] o = Reach.side(a, b, view, r);
        float fallback = Reach.len(o) * screenLength / Math.max(1e-4f, Reach.dist(a, b));
        screenWA = width(a, pa, sized(o, a, 0.05f), fallback);
        screenWB = width(b, pb, sized(o, b, 0.95f), fallback);
        screenAX = pa[0];
        screenAY = pa[1];
        screenBX = pb[0];
        screenBY = pb[1];
        seen = true;
    }

    private static float[] sized(float[] o, float[] at, float lx) {
        Limb l = skinReady ? skin : null;
        float r = Reach.len(o);
        if (l == null || r < 1e-6f) return o;
        float[] m0 = Reach.toModel(lastOrigin, lastTurn, at, lastScale);
        float[] m1 = Reach.toModel(lastOrigin, lastTurn, new float[] { at[0] + o[0], at[1] + o[1], at[2] + o[2] }, lastScale);
        float[] side = Reach.sub(m1, m0);
        if (!Reach.normalize(side)) return o;
        float h;
        synchronized (l) {
            h = l.half(lx, side);
        }
        if (h <= 0f) return o;
        float k = h / r;
        return new float[] { o[0] * k, o[1] * k, o[2] * k };
    }

    private static float width(float[] end, float[] onScreen, float[] o, float fallback) throws ReflectiveOperationException {
        float[] p = point(new float[] { end[0] + o[0], end[1] + o[1], end[2] + o[2] });
        if (p == null) return fallback;
        return (float) Math.hypot(p[0] - onScreen[0], p[1] - onScreen[1]);
    }

    private static void fill(AnimationPlayer ap, int[] set) {
        for (int i : set) models[i] = ap.getModelTransformAt(i);
    }

    private static void local(AnimationPlayer ap, int index) {
        SkinningBone bone = ap.getSkinningData().getBoneAt(index);
        if (bone.parent == null) return;
        Matrix4f.invert(ap.getModelTransformAt(bone.parent.index), parentInverse);
        ap.boneTransforms[index].mul(ap.getModelTransformAt(index), parentInverse);
    }

    private static float[] facing(IsoPlayer p, float rendered) {
        across.set(1f, 0f, 0f);
        Model.vectorToWorldCoords(0f, 0f, 0f, rendered, across);
        along.set(0f, 0f, 1f);
        Model.vectorToWorldCoords(0f, 0f, 0f, rendered, along);
        float fx = p.getForwardDirectionX(), fy = p.getForwardDirectionY();
        float x = fx * across.x + fy * across.y;
        float z = fx * along.x + fy * along.y;
        float l = (float) Math.hypot(x, z);
        if (l < 1e-6f) return new float[] { 0f, 1f };
        return new float[] { x / l, z / l };
    }

    private static boolean bind(AnimationPlayer ap, String[] s, String free) {
        SkinningData data = ap.getSkinningData();
        if (data == null) return false;
        if (data == bound && s == boundSpec && free.equals(boundFree)) return head >= 0;
        bound = data;
        boundSpec = s;
        boundFree = free;
        head = bone(ap, "Head");
        boneA = bone(ap, s[3]);
        boneB = bone(ap, s[4]);
        clavL = bone(ap, "L_Clavicle");
        clavR = bone(ap, "R_Clavicle");
        upper = fore = hand = toe = prop = -1;
        freeUpper = freeFore = freeHand = freeProp = -1;
        models = new Matrix4f[data.numBones()];
        if (head < 0 || boneA < 0 || boneB < 0 || clavL < 0 || clavR < 0) {
            head = -1;
            return false;
        }
        if (!s[1].isEmpty()) {
            boolean arm = "arm".equals(s[1]);
            upper = bone(ap, s[2] + (arm ? "_UpperArm" : "_Thigh"));
            fore = bone(ap, s[2] + (arm ? "_Forearm" : "_Calf"));
            hand = bone(ap, s[2] + (arm ? "_Hand" : "_Foot"));
            if (arm) prop = bone(ap, "R".equals(s[2]) ? "Prop1" : "Prop2");
            else toe = bone(ap, s[2] + "_Toe0");
            if (upper < 0 || fore < 0 || hand < 0) {
                head = -1;
                return false;
            }
            upperSet = below(data, upper, prop);
            foreSet = below(data, fore, prop);
        }
        if (!free.isEmpty()) {
            freeUpper = bone(ap, free + "_UpperArm");
            freeFore = bone(ap, free + "_Forearm");
            freeHand = bone(ap, free + "_Hand");
            freeProp = bone(ap, "R".equals(free) ? "Prop1" : "Prop2");
            if (freeUpper < 0 || freeFore < 0 || freeHand < 0) {
                freeUpper = freeFore = freeHand = freeProp = -1;
            } else {
                freeUpperSet = below(data, freeUpper, freeProp);
                freeForeSet = below(data, freeFore, freeProp);
            }
        }
        return true;
    }

    private static int bone(AnimationPlayer ap, String name) {
        return ap.getSkinningBoneIndex("Bip01_" + name, -1);
    }

    private static int[] below(SkinningData data, int root, int extra) {
        int[] out = new int[data.numBones()];
        int n = 0;
        for (int i = 0; i < out.length; i++) {
            for (SkinningBone b = data.getBoneAt(i); b != null; b = b.parent) {
                if (b.index == root) {
                    out[n++] = i;
                    break;
                }
            }
        }
        if (extra >= 0) out[n++] = extra;
        return java.util.Arrays.copyOf(out, n);
    }

    static boolean firstPerson() {
        if (linked == 0) link();
        if (linked < 0) return false;
        try {
            return viewOn.getBoolean(null) && !viewThird.getBoolean(null);
        } catch (ReflectiveOperationException e) {
            linked = -1;
            return false;
        }
    }

    private static synchronized void link() {
        if (linked != 0) return;
        try {
            Class<?> view = Class.forName("viewpoint.core.View");
            Class<?> look = Class.forName("viewpoint.input.Look");
            viewOn = view.getField("enabled");
            viewThird = view.getField("thirdPerson");
            lookYaw = look.getField("yaw");
            lookPitch = look.getField("pitch");
            frames = Class.forName("viewpoint.FP").getDeclaredField("frames");
            frames.setAccessible(true);
            Class<?> frame = Class.forName("viewpoint.core.Frame");
            frameNumber = frame.getField("number");
            camX = frame.getField("camX");
            camY = frame.getField("camY");
            camZ = frame.getField("camZ");
            eyeX = frame.getField("eyeX");
            eyeY = frame.getField("eyeY");
            eyeZ = frame.getField("eyeZ");
            viewProjection = Class.forName("viewpoint.SceneDrawer").getDeclaredField("viewProjection");
            viewProjection.setAccessible(true);
            matrixGet = viewProjection.getType().getMethod("get", float[].class);
            linked = 1;
        } catch (Throwable t) {
            linked = -1;
            System.out.println("[ViewDoctor] Viewpoint not found, the arm is raised but the camera is left alone: " + t);
        }
    }

    private static float[] pos(Matrix4f m) {
        return Reach.pos(m);
    }

    private static float[] sub(float[] a, float[] b) {
        return Reach.sub(a, b);
    }

    private static float dot(float[] a, float[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private static void scale(float[] a, float k) {
        a[0] *= k;
        a[1] *= k;
        a[2] *= k;
    }

    private static void add(float[] a, float[] b, float k) {
        a[0] += b[0] * k;
        a[1] += b[1] * k;
        a[2] += b[2] * k;
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
