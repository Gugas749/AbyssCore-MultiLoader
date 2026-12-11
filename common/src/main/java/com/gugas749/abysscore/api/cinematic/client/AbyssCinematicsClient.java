package com.gugas749.abysscore.api.cinematic.client;

import com.gugas749.abysscore.api.cinematic.AbyssCinematic;
import com.gugas749.abysscore.api.cinematic.CinematicPacket;
import com.gugas749.abysscore.api.gui.render.AbyssDraw;
import com.gugas749.abysscore.api.network.AbyssPacketContext;
import com.mojang.blaze3d.platform.GlConst;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class AbyssCinematicsClient {
    private static final float VANILLA_DISTANCE = 4f;



    private static final class Running {
        final AbyssCinematic c;
        final long start;
        final float yaw0, pitch0;
        final boolean own;

        Running(AbyssCinematic c, long start, float yaw0, float pitch0, boolean own) {
            this.c = c;
            this.start = start;
            this.yaw0 = yaw0;
            this.pitch0 = pitch0;
            this.own = own;
        }
    }

    private static final Map<String, Running> RUNNING = new LinkedHashMap<>();
    private static ClientLevel runningLevel;
    /** Client ticks, not counted while paused (the level's game time can jump on a time sync) */
    private static long ticks;
    private static CameraType savedCamera;
    private static boolean fullBrightGuard;

    private AbyssCinematicsClient() {
    }



    // Api

    /** Packet handler for CinematicPacket */
    public static void handle(CinematicPacket packet, AbyssPacketContext ctx) {
        ctx.enqueueWork(() -> {
            if (packet.cinematic() != null) {
                play(packet.cinematic());
            } else if (packet.stopId().isEmpty()) {
                stopAll();
            } else {
                stop(packet.stopId());
            }
        });
    }

    /** Starts (or restarts) a cinematic on this client */
    public static void play(AbyssCinematic cinematic) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        if (mc.level != runningLevel) {
            RUNNING.clear();
            runningLevel = mc.level;
        }
        LocalPlayer p = mc.player;
        boolean own = p != null && p.getId() == cinematic.focus();
        Entity focus = cinematic.focus() >= 0 ? mc.level.getEntity(cinematic.focus()) : null;
        float yaw = 0;
        if (own) {
            yaw = p.getYRot();
        } else if (focus != null) {
            yaw = focus.getYRot();
        }
        float pitch = own ? p.getXRot() : 0;
        RUNNING.remove(cinematic.id());
        RUNNING.put(cinematic.id(), new Running(cinematic, ticks, yaw, pitch, own));
        updateCamera(mc);
    }

    public static void stop(String id) {
        RUNNING.remove(id);
        updateCamera(Minecraft.getInstance());
    }

    public static void stopAll() {
        RUNNING.clear();
        restoreCamera();
    }

    public static boolean isPlaying() {
        return !RUNNING.isEmpty();
    }

    public static boolean isPlaying(String id) {
        return RUNNING.containsKey(id);
    }

    /** Ticks since cinematic id started (with partial tick), or -1 if it isn't playing */
    public static float age(String id, float partialTick) {
        Running r = RUNNING.get(id);
        return r == null ? -1 : age(r, partialTick);
    }

    /** True while a playing cinematic hides the HUD (AbyssCore's own HUD parts check this too) */
    public static boolean hudHidden() {
        for (Running r : RUNNING.values()) {
            float a = age(r, 0);
            for (AbyssCinematic.Element e : r.c.elements()) {
                if (e instanceof AbyssCinematic.HideHud h && a >= h.from() && a < h.to()) {
                    return true;
                }
            }
        }
        return false;
    }

    /** True while a playing cinematic freezes this player */
    public static boolean frozen() {
        for (Running r : RUNNING.values()) {
            if (r.c.freezes() && age(r, 0) >= 0) {
                return true;
            }
        }
        return false;
    }

    /** Loader hook: drops the movement input and any sideways / upward motion while frozen */
    public static void freezeInput(Player player, Input input) {
        if (!(player instanceof LocalPlayer local) || !frozen()) {
            return;
        }
        input.forwardImpulse = 0;
        input.leftImpulse = 0;
        input.up = input.down = input.left = input.right = false;
        input.jumping = false;
        input.shiftKeyDown = false;
        local.setSprinting(false);
        Vec3 v = local.getDeltaMovement();
        local.setDeltaMovement(0, Math.min(v.y, 0), 0);
    }

    private static float age(Running r, float partial) {
        float a = ticks - r.start + partial;
        return a >= 0 && a < r.c.duration() ? a : -1;
    }



    // Lifecycle (loader hooks)

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            clear();
            return;
        }
        if (mc.level != runningLevel) {
            RUNNING.clear();
            runningLevel = mc.level;
        }
        if (!mc.isPaused()) {
            ticks++;
        }
        RUNNING.values().removeIf(r -> age(r, 0) < 0);
        updateCamera(mc);
        lockView(mc);
    }

    /** Before each frame: keeps a locked view still between ticks */
    public static void onRenderFrame() {
        lockView(Minecraft.getInstance());
    }

    public static void clear() {
        restoreCamera();
        RUNNING.clear();
        runningLevel = null;
    }



    // Camera mode

    private static void updateCamera(Minecraft mc) {
        CameraType want = null;
        for (Running r : RUNNING.values()) {
            if (!r.own) {
                continue;
            }
            float a = age(r, 0);
            if (a < 0) {
                continue;
            }
            for (AbyssCinematic.Element e : r.c.elements()) {
                if (e instanceof AbyssCinematic.Camera cam && a >= cam.from() && a < cam.to()) {
                    want = vanilla(cam.mode());
                } else if (e instanceof AbyssCinematic.Orbit o && want == null && orbitHolds(o, a)) {
                    want = CameraType.THIRD_PERSON_BACK;
                }
            }
        }
        if (want == null) {
            restoreCamera();
            return;
        }
        if (savedCamera == null) {
            savedCamera = mc.options.getCameraType();
        }
        if (mc.options.getCameraType() != want) {
            mc.options.setCameraType(want);
        }
    }

    /** An orbit keeps the camera in third person from its start until its weight is 0 for good */
    private static boolean orbitHolds(AbyssCinematic.Orbit o, float a) {
        return a < o.weight().zeroAfter();
    }

    private static CameraType vanilla(AbyssCinematic.CameraMode m) {
        switch (m) {
            case FIRST_PERSON: return CameraType.FIRST_PERSON;
            case THIRD_PERSON_FRONT: return CameraType.THIRD_PERSON_FRONT;
            default: return CameraType.THIRD_PERSON_BACK;
        }
    }

    private static void restoreCamera() {
        if (savedCamera == null) {
            return;
        }
        Minecraft.getInstance().options.setCameraType(savedCamera);
        savedCamera = null;
    }

    private static void lockView(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null) {
            return;
        }
        Running r = ownLock();
        if (r == null) {
            return;
        }
        p.setYRot(r.yaw0);
        p.yRotO = r.yaw0;
        p.setXRot(r.pitch0);
        p.xRotO = r.pitch0;
        p.setYHeadRot(r.yaw0);
        p.yHeadRotO = r.yaw0;
    }

    /** The newest own cinematic whose LockView is active, or null */
    private static Running ownLock() {
        Running found = null;
        for (Running r : RUNNING.values()) {
            if (!r.own) {
                continue;
            }
            float a = age(r, 0);
            if (a < 0) {
                continue;
            }
            for (AbyssCinematic.Element e : r.c.elements()) {
                if (e instanceof AbyssCinematic.LockView l && a >= l.from() && a < l.to()) {
                    found = r;
                    break;
                }
            }
        }
        return found;
    }



    // Camera angles / position / FOV (loader hooks + CameraMixin)

    private record ActiveOrbit(Running r, AbyssCinematic.Orbit o, float a) {}

    /** The newest own orbit, or null */
    private static ActiveOrbit ownOrbit(float pt) {
        ActiveOrbit found = null;
        for (Running r : RUNNING.values()) {
            if (!r.own) {
                continue;
            }
            float a = age(r, pt);
            if (a < 0) {
                continue;
            }
            for (AbyssCinematic.Element e : r.c.elements()) {
                if (e instanceof AbyssCinematic.Orbit o && orbitHolds(o, a)) {
                    found = new ActiveOrbit(r, o, a);
                }
            }
        }
        return found;
    }

    /** Orbit yaw/pitch blended with the player's own view, without shake; null = keep the camera's angles */
    private static float[] orbitAngles(Running r, AbyssCinematic.Orbit o, float a, float yaw, float pitch) {
        if (o.yaw() == null && o.pitch() == null) {
            return null;
        }
        float w = Mth.clamp(o.weight().get(a), 0f, 1f);
        float outYaw = yaw, outPitch = pitch;
        if (o.yaw() != null) {
            outYaw = yaw + Mth.wrapDegrees(r.yaw0 + o.yaw().get(a) - yaw) * w;
        }
        if (o.pitch() != null) {
            outPitch = Mth.lerp(w, pitch, o.pitch().get(a));
        }
        return new float[]{outYaw, outPitch};
    }

    /** Loader hook: {yaw, pitch, roll} with orbit and shake, or null when nothing changes */
    public static float[] cameraAngles(float yaw, float pitch, float roll, float pt) {
        if (RUNNING.isEmpty()) {
            return null;
        }
        boolean changed = false;
        ActiveOrbit orbit = ownOrbit(pt);
        if (orbit != null) {
            float[] ang = orbitAngles(orbit.r(), orbit.o(), orbit.a(), yaw, pitch);
            if (ang != null) {
                yaw = ang[0];
                pitch = ang[1];
                changed = true;
            }
        }
        for (Running r : RUNNING.values()) {
            float a = age(r, pt);
            if (a < 0) {
                continue;
            }
            for (AbyssCinematic.Element e : r.c.elements()) {
                if (!(e instanceof AbyssCinematic.Shake s)) {
                    continue;
                }
                float amp = s.amplitude().get(a);
                if (Math.abs(amp) < 1.0E-3f) {
                    continue;
                }
                float t = a * 50f * s.speed();
                yaw   += amp * (Mth.sin(t * 0.071f) + 0.4f * Mth.sin(t * 0.19f));
                pitch += amp * (Mth.sin(t * 0.093f + 1.2f) + 0.4f * Mth.sin(t * 0.17f));
                roll  += amp * 0.6f * Mth.sin(t * 0.053f + 2.0f);
                changed = true;
            }
        }
        return changed ? new float[]{yaw, pitch, roll} : null;
    }

    /** Detached camera position during an orbit / pull-back, or null for vanilla */
    public static Vec3 cameraPosition(Camera camera, Entity entity, float pt) {
        if (savedCamera == null || !camera.isDetached() || entity == null) {
            return null;
        }
        ActiveOrbit orbit = ownOrbit(pt);
        if (orbit == null) {
            return null;
        }
        Running r = orbit.r();
        AbyssCinematic.Orbit o = orbit.o();
        float a = orbit.a();

        float w = Mth.clamp(o.weight().get(a), 0f, 1f);
        float yaw = camera.getYRot(), pitch = camera.getXRot();
        float[] ang = orbitAngles(r, o, a, entity.getViewYRot(pt), entity.getViewXRot(pt));
        if (ang != null) {
            yaw = ang[0];
            pitch = ang[1];
        }

        // Going back to the player's own view: if that is first person, close in on the eyes first
        float home = savedCamera.isFirstPerson() ? 0.6f : VANILLA_DISTANCE;
        float out = a > r.c.duration() / 2f ? 1 - w : 0;
        float base = Mth.lerp(out, VANILLA_DISTANCE, home);
        double dist = Mth.lerp(w, base, o.distance().get(a));

        Vec3 eye = entity.getEyePosition(pt);
        Vec3 look = Vec3.directionFromRotation(pitch, yaw);
        dist = clip(entity, eye, look, dist);
        return eye.subtract(look.scale(dist));
    }

    /** Same idea as vanilla's camera zoom check: 8 rays around the eye, stop at the first block hit */
    private static double clip(Entity entity, Vec3 eye, Vec3 look, double dist) {
        for (int i = 0; i < 8; i++) {
            double ox = ((i & 1) * 2 - 1) * 0.1, oy = ((i >> 1 & 1) * 2 - 1) * 0.1, oz = ((i >> 2 & 1) * 2 - 1) * 0.1;
            Vec3 from = eye.add(ox, oy, oz);
            Vec3 to = from.subtract(look.scale(dist));
            HitResult hit = entity.level().clip(
                    new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity));
            if (hit.getType() != HitResult.Type.MISS) {
                double d = hit.getLocation().distanceTo(eye);
                if (d < dist) {
                    dist = d;
                }
            }
        }
        return dist;
    }

    /** ComputeFov (only when the configured FOV is used): every cinematic's FOV multiplier */
    public static double fov(double fov, float pt) {
        for (Running r : RUNNING.values()) {
            float a = age(r, pt);
            if (a < 0) {
                continue;
            }
            for (AbyssCinematic.Element e : r.c.elements()) {
                if (e instanceof AbyssCinematic.Fov f) {
                    fov *= f.multiplier().get(a);
                }
            }
        }
        return fov;
    }

    /** ComputeFovModifier: neutral (1) while the local player's view is locked, else null = unchanged */
    public static Float fovModifier(Player player) {
        if (player != Minecraft.getInstance().player) {
            return null;
        }
        return ownLock() != null ? 1f : null;
    }



    // HUD (loader hooks)

    /** RenderGuiLayer/Overlay Pre: true = cancel this layer. Chat always stays */
    public static boolean hideHudLayer(boolean isChat) {
        return !isChat && hudHidden();
    }

    /** Draws the cinematic layers over everything, chat included */
    public static void renderOverlay(GuiGraphics g, float pt) {
        if (RUNNING.isEmpty()) {
            return;
        }
        g.flush();
        RenderSystem.clear(GlConst.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        List<Running> list = new ArrayList<>(RUNNING.values());
        for (Running r : list) {
            float a = age(r, pt);
            if (a >= 0) {
                renderOverlay(g, r, a);
            }
        }
    }

    private static void renderOverlay(GuiGraphics g, Running r, float a) {
        int w = g.guiWidth(), h = g.guiHeight();
        for (AbyssCinematic.Element e : r.c.elements()) {
            if (e instanceof AbyssCinematic.Fill f) {
                fill(g, w, h, f.rgb(), f.alpha().get(a));
            } else if (e instanceof AbyssCinematic.Vignette v) {
                AbyssDraw.vignette(g, w, h, v.rgb(), Math.round(h * v.size()), v.alpha().get(a));
            }
        }
        int bar = 0;
        for (AbyssCinematic.Element e : r.c.elements()) {
            if (e instanceof AbyssCinematic.Letterbox l) {
                bar = Math.max(bar, Math.round(h * Mth.clamp(l.size().get(a), 0f, 0.5f)));
            }
        }
        if (bar > 0) {
            g.fill(0, 0, w, bar, 0xFF000000);
            g.fill(0, h - bar, w, h, 0xFF000000);
        }
        Font font = Minecraft.getInstance().font;
        for (AbyssCinematic.Element e : r.c.elements()) {
            if (e instanceof AbyssCinematic.Text t) {
                text(g, font, t, a, w, h, bar);
            }
        }
    }

    private static void text(GuiGraphics g, Font font, AbyssCinematic.Text t, float a, int w, int h, int bar) {
        if (a < t.from() || a > t.to()) {
            return;
        }
        float fade = Math.max(1, t.fade());
        float alpha = smooth((a - t.from()) / fade) * (1 - smooth((a - (t.to() - fade)) / fade));
        int al = Math.round(Mth.clamp(alpha, 0, 1) * 255);
        if (al < 8) {
            return;
        }
        float rise = t.rise() > 0 ? 1 - easeOut((a - t.from()) / 20f) : 0;
        float scale = t.scale() * (1 + 0.12f * rise);
        Component text = t.text().component();
        scale = Math.min(scale, w * 0.9f / Math.max(1, font.width(text)));
        float cy;
        switch (t.anchor()) {
            case TOP:
                cy = Math.max(bar, h * 0.06f) + 12;
                break;
            case TITLE:
                cy = h * 0.36f;
                break;
            case CENTER:
                cy = h / 2f;
                break;
            default:
                cy = h - Math.max(bar / 2f, 18);
                break;
        }
        cy += rise * t.rise();
        g.pose().pushPose();
        g.pose().translate(w / 2f, cy - font.lineHeight * scale / 2f, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, text, -font.width(text) / 2, 0, (al << 24) | (t.rgb() & 0xFFFFFF), t.shadow());
        g.pose().popPose();
    }

    private static void fill(GuiGraphics g, int w, int h, int rgb, float alpha) {
        int al = Math.round(Mth.clamp(alpha, 0, 1) * 255);
        if (al > 0) {
            g.fill(0, 0, w, h, (al << 24) | (rgb & 0xFFFFFF));
        }
    }



    // Full-bright focus (loader RenderPlayerEvent.Pre)

    /** True if the player was drawn here (the loader then cancels the normal render) */
    public static boolean renderPlayer(PlayerRenderer renderer, AbstractClientPlayer player, float pt,
                                       PoseStack pose, MultiBufferSource buffers) {
        if (fullBrightGuard || RUNNING.isEmpty() || !fullBright(player, pt)) {
            return false;
        }
        fullBrightGuard = true;
        try {
            renderer.render(player, Mth.lerp(pt, player.yRotO, player.getYRot()), pt, pose, buffers, LightTexture.FULL_BRIGHT);
        } finally {
            fullBrightGuard = false;
        }
        return true;
    }

    private static boolean fullBright(Entity entity, float pt) {
        for (Running r : RUNNING.values()) {
            if (r.c.focus() != entity.getId()) {
                continue;
            }
            float a = age(r, pt);
            if (a < 0) {
                continue;
            }
            for (AbyssCinematic.Element e : r.c.elements()) {
                if (e instanceof AbyssCinematic.FullBright f && a >= f.from() && a <= f.to()) {
                    return true;
                }
            }
        }
        return false;
    }



    // Easing

    private static float smooth(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static float easeOut(float t) {
        t = Mth.clamp(t, 0, 1);
        float u = 1 - t;
        return 1 - u * u * u;
    }
}
