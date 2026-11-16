package com.gugas749.abysscore.api.vfx.client;

import com.gugas749.abysscore.Constants;
import com.gugas749.abysscore.api.network.AbyssPacketContext;
import com.gugas749.abysscore.api.vfx.AbyssVfx;
import com.gugas749.abysscore.api.vfx.VfxPacket;
import com.gugas749.abysscore.api.vfx.VfxSpec;
import com.gugas749.abysscore.api.vfx.VfxType;
import com.gugas749.abysscore.api.vfx.client.effects.LightEffects;
import com.gugas749.abysscore.api.vfx.client.effects.MotionEffects;
import com.gugas749.abysscore.api.vfx.client.effects.VoidEffects;
import com.gugas749.abysscore.platform.ClientServices;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * CLIENT. The VFX engine: owns the live effects, ticks them and draws them after particles.
 *
 *   AbyssVfxClient.register(MyMod.id("halo"), HaloEffect::new);   // custom type, once at client setup
 *   AbyssVfxClient.spawn(spec);                                     // client-only effect (no packet)
 */
public final class AbyssVfxClient {

    private static final int MAX_EFFECTS = 320;

    private static final Map<ResourceLocation, Function<VfxSpec, VfxInstance>> FACTORIES = new HashMap<>();
    private static final List<VfxInstance> ACTIVE = new ArrayList<>();
    private static ClientLevel lastLevel;
    private static MultiBufferSource.BufferSource buffers;
    private static boolean reportedError;

    static {
        register(VfxType.SHOCKWAVE, LightEffects.Shockwave::new);
        register(VfxType.DOME,      LightEffects.Dome::new);
        register(VfxType.PILLAR,    LightEffects.Pillar::new);
        register(VfxType.BURST,     LightEffects.Burst::new);
        register(VfxType.SIGIL,     LightEffects.Sigil::new);
        register(VfxType.HELIX,     LightEffects.Helix::new);
        register(VfxType.AURA,      LightEffects.Aura::new);
        register(VfxType.CRESCENT,  MotionEffects.Crescent::new);
        register(VfxType.BEAM,      MotionEffects.Beam::new);
        register(VfxType.BOLT,      MotionEffects.Bolt::new);
        register(VfxType.SLASH,     MotionEffects.Slash::new);
        register(VfxType.TRAIL,     MotionEffects.Trail::new);
        register(VfxType.SPARKS,    MotionEffects.SparkBurst::new);
        register(VfxType.MARK,      MotionEffects.Mark::new);
        register(VfxType.WINGS,     MotionEffects.Wings::new);
        register(VfxType.VORTEX,    VoidEffects.Vortex::new);
        register(VfxType.TENDRILS,  VoidEffects.Tendrils::new);
        register(VfxType.RIFT,      VoidEffects.Rift::new);
    }

    private AbyssVfxClient() {}

    // -- Registry -------------------------------------------------------------

    /** Registers (or replaces) the effect drawn for {@code type}. Call it on the client during setup. */
    public static void register(ResourceLocation type, Function<VfxSpec, VfxInstance> factory) {
        FACTORIES.put(type, factory);
    }

    private static void register(VfxType type, Function<VfxSpec, VfxInstance> factory) {
        register(type.id(), factory);
    }

    public static boolean isRegistered(ResourceLocation type) { return FACTORIES.containsKey(type); }

    // -- Spawning -------------------------------------------------------------

    /** Packet handler for {@link VfxPacket}. */
    public static void handle(VfxPacket packet, AbyssPacketContext ctx) {
        ctx.enqueueWork(() -> spawn(packet.spec()));
    }

    /** Plays an effect on this client only (also what the packet does). */
    public static void spawn(VfxSpec spec) {
        if (spec.has(AbyssVfx.STOP)) {
            boolean byColor = spec.extra() == 1f;
            ACTIVE.removeIf(i -> i.spec().type().equals(spec.type()) && i.spec().follow() == spec.follow()
                    && (spec.follow() >= 0 || samePlace(i.spec(), spec))
                    && (!byColor || i.spec().color() == spec.color())
                    && !i.release());
            return;
        }
        // A sustained effect is re-sent for players who missed it; whoever already shows it takes the
        // copy as a heartbeat (one that stops hearing it closes itself)
        if (spec.has(AbyssVfx.SUSTAIN)) {
            boolean showing = false;
            for (VfxInstance i : ACTIVE) {
                if (i.spec().type().equals(spec.type()) && i.spec().has(AbyssVfx.SUSTAIN) && samePlace(i.spec(), spec)) {
                    i.refresh();
                    showing = true;
                }
            }
            if (showing) return;
        }
        if (ACTIVE.size() >= MAX_EFFECTS) return;
        Function<VfxSpec, VfxInstance> factory = FACTORIES.get(spec.type());
        if (factory == null) {
            Constants.LOG.warn("[AbyssCore] Unknown VFX type {} (not registered on this client)", spec.type());
            return;
        }
        VfxInstance inst = factory.apply(spec);
        if (inst != null) ACTIVE.add(inst);
    }

    private static boolean samePlace(VfxSpec a, VfxSpec b) { return a.pos().distanceToSqr(b.pos()) < 1.0E-4; }

    public static void clear() { ACTIVE.clear(); }

    public static int count() { return ACTIVE.size(); }

    // -- Tick (loader client tick) --------------------------------------------

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) { ACTIVE.clear(); lastLevel = null; return; }
        if (mc.level != lastLevel) { ACTIVE.clear(); lastLevel = mc.level; }   // new dimension: effects belong to the old one
        if (mc.isPaused()) return;
        ACTIVE.removeIf(i -> !i.tick());
    }

    // -- Render (loader AFTER_PARTICLES stage) --------------------------------

    /**
     * @param pose camera rotation to apply to the vertices, or null when the model-view matrix already holds
     *             it (NeoForge 1.21.1: null; Forge 1.20.1: the stage's PoseStack)
     */
    public static void render(Camera camera, float partialTick, Matrix4f pose) {
        if (ACTIVE.isEmpty() || !VfxShaders.ready()) return;
        MultiBufferSource.BufferSource src = buffers();

        VfxCanvas canvas = new VfxCanvas(
                src.getBuffer(VfxRenderTypes.BAND), src.getBuffer(VfxRenderTypes.FIELD),
                src.getBuffer(VfxRenderTypes.GLOW), src.getBuffer(VfxRenderTypes.VOID),
                camera.getPosition(), camera.getLeftVector(), camera.getUpVector(), camera.getLookVector(),
                partialTick, pose);

        Vec3 cam = camera.getPosition();
        for (VfxInstance inst : ACTIVE) {
            double cull = inst.cullDistance();
            if (inst.spec().follow() < 0 && inst.spec().pos().distanceToSqr(cam) > cull * cull) continue;
            try {
                inst.render(canvas, partialTick);
            } catch (Exception e) {
                if (!reportedError) {
                    reportedError = true;
                    Constants.LOG.error("[AbyssCore] VFX render error in {}", inst.spec().type(), e);
                }
            }
        }
        for (RenderType type : VfxRenderTypes.ORDER) src.endBatch(type);
    }

    private static MultiBufferSource.BufferSource buffers() {
        if (buffers == null) buffers = ClientServices.RENDER.fixedBuffers(VfxRenderTypes.ORDER);
        return buffers;
    }
}
