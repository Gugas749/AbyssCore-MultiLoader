package com.gugas749.abysscore.api.vfx;

import com.gugas749.abysscore.network.PacketHandler;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;

/**
 * SERVER. Entry point for 3D effects. The packet is one small spec; every client builds and animates the
 * geometry itself.
 *
 *   AbyssVfx.of(VfxType.SHOCKWAVE).at(pos).scale(5).colors(0xFF6A1F, 0xFFE08A).duration(18).send(level);
 *   AbyssVfx.shockwave(level, pos, 5, 0xFF6A1F, 0xFFE08A, 18);
 */
public final class AbyssVfx {

    /** Hemisphere instead of a full sphere (DOME). */
    public static final int HALF     = 1;
    /** Dark "void" material instead of light (WINGS, AURA, DOME, BURST). */
    public static final int VOID     = 1 << 1;
    /** Upright orientation (SLASH, CRESCENT). */
    public static final int VERTICAL = 1 << 2;
    /** Mirror / reverse direction (SLASH spin, HELIX, CRESCENT lean). */
    public static final int REVERSE  = 1 << 3;
    /**
     * Long-lived (RIFT): opens at its normal speed, holds open for the whole duration, then closes.
     * Sending it again while it shows only keeps it alive (re-send it for players who arrive late);
     * extra = 1 makes it appear already open.
     */
    public static final int SUSTAIN  = 1 << 4;
    /**
     * Not an effect: removes the active effects of this type attached to {@code follow} (or standing at
     * {@code pos} when it follows nothing). A SUSTAIN effect plays its closing animation.
     */
    public static final int STOP     = 1 << 30;

    /** Default view range in blocks. */
    public static final double RANGE = 96;

    private AbyssVfx() {}

    public static Builder of(VfxType type) { return new Builder(type.id()); }

    /** A custom effect a mod registered with {@code AbyssVfxClient.register}. */
    public static Builder of(ResourceLocation type) { return new Builder(type); }

    // -- One-liners -------------------------------------------------------------

    public static void burst(ServerLevel level, Vec3 at, float size, int c1, int c2) {
        of(VfxType.BURST).at(at).scale(size).colors(c1, c2).duration(12).send(level);
    }

    public static void sparks(ServerLevel level, Vec3 at, float amount, int c1, int c2) {
        of(VfxType.SPARKS).at(at).scale(amount).colors(c1, c2).send(level);
    }

    public static void shockwave(ServerLevel level, Vec3 at, float radius, int c1, int c2, int duration) {
        of(VfxType.SHOCKWAVE).at(at).scale(radius).colors(c1, c2).duration(duration).send(level);
    }

    public static void beam(ServerLevel level, Vec3 from, Vec3 to, float width, int c1, int c2, int duration) {
        of(VfxType.BEAM).at(from).to(to).extra(width).colors(c1, c2).duration(duration).send(level);
    }

    public static void helix(ServerLevel level, Entity e, float height, int c1, int c2, int duration) {
        of(VfxType.HELIX).follow(e).scale(height).colors(c1, c2).duration(duration).send(level);
    }

    /** Ends a lingering attached effect early (e.g. wings when a form is cancelled). */
    public static void stop(ServerLevel level, Entity entity, VfxType type) {
        of(type).follow(entity).flags(STOP).send(level);
    }

    /** Like {@link #stop(ServerLevel, Entity, VfxType)} but only effects whose primary colour matches. */
    public static void stop(ServerLevel level, Entity entity, VfxType type, int color) {
        of(type).follow(entity).color(color).extra(1).flags(STOP).send(level);
    }

    public static final class Builder {
        private final ResourceLocation type;
        private Vec3 pos = Vec3.ZERO, dir = Vec3.ZERO;
        private float scale = 1f, extra = 0f;
        private int color = 0xFFFFFF, color2 = -1, duration = 20, follow = -1, flags = 0;
        private boolean posSet;

        private Builder(ResourceLocation type) { this.type = type; }

        public Builder at(Vec3 p)            { this.pos = p; this.posSet = true; return this; }
        /** At the entity's feet. */
        public Builder at(Entity e)          { return at(e.position()); }
        /** Absolute target point (BEAM, BOLT) or facing vector (SLASH, RIFT, SPARKS, CRESCENT). */
        public Builder dir(Vec3 d)           { this.dir = d; return this; }
        public Builder to(Vec3 target)       { this.dir = target; return this; }
        public Builder scale(float s)        { this.scale = s; return this; }
        public Builder extra(float e)        { this.extra = e; return this; }
        public Builder color(int rgb)        { this.color = rgb & 0xFFFFFF; return this; }
        public Builder colors(int a, int b)  { this.color = a & 0xFFFFFF; this.color2 = b & 0xFFFFFF; return this; }
        public Builder duration(int ticks)   { this.duration = Math.max(1, ticks); return this; }
        /** Attach to an entity (moves with it; ends when it is removed). */
        public Builder follow(Entity e)      { this.follow = e.getId(); if (!posSet) pos = e.position(); return this; }
        public Builder flags(int f)          { this.flags |= f; return this; }

        public VfxSpec build() {
            int seed = (int) (Double.doubleToLongBits(pos.x * 31 + pos.z * 17 + pos.y) ^ System.nanoTime());
            return new VfxSpec(type, pos, dir, scale, extra, color, color2 < 0 ? color : color2,
                    duration, follow, flags, seed);
        }

        /** Everyone in the level within {@link #RANGE} blocks sees it. */
        public void send(ServerLevel level) { send(level, RANGE); }

        /** Everyone in the level within {@code range} blocks (for effects bigger than the default range). */
        public void send(ServerLevel level, double range) {
            VfxPacket packet = new VfxPacket(build());
            double r2 = range * range;
            for (ServerPlayer p : level.players()) {
                if (p.distanceToSqr(packet.spec().pos()) <= r2) PacketHandler.CHANNEL.sendToPlayer(p, packet);
            }
        }

        /** Only this player sees it (personal marks, private sight). */
        public void sendTo(ServerPlayer player) {
            PacketHandler.CHANNEL.sendToPlayer(player, new VfxPacket(build()));
        }

        /** Only these players see it (all get the same seed, so the same shape). */
        public void sendTo(Collection<ServerPlayer> players) {
            VfxPacket packet = new VfxPacket(build());
            for (ServerPlayer p : players) PacketHandler.CHANNEL.sendToPlayer(p, packet);
        }
    }
}
