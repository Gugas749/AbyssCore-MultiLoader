package com.gugas749.abysscore.api.cinematic;

import com.gugas749.abysscore.Constants;
import com.gugas749.abysscore.network.PacketHandler;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * SERVER. Sends cinematics to players.
 *
 *   AbyssCinematics.play(player, cinematic);                    // one viewer
 *   AbyssCinematics.playNear(level, pos, 24, cinematic);        // everyone within 24 blocks
 *   AbyssCinematics.quake(level, pos, 8, 40, 1f);               // screen shake with distance falloff
 *   AbyssCinematics.stop(player, "mymod:intro");
 *   AbyssCinematics.schedule(server, 90, () -> AbyssVfx.burst(...));   // sync server work to the timeline
 *
 * Viewers of a cinematic that {@link AbyssCinematic#protects() protects} take no damage or knockback until it ends
 * (or is stopped); the loaders ask {@link #cancelDamage} / {@link #cancelKnockback}. Freezing movement is client side.
 */
public final class AbyssCinematics {

    private record Task(long due, Runnable run) {}

    private static final List<Task> TASKS = new ArrayList<>();
    /** Player -> (cinematic id -> server tick it ends) for cinematics that protect their viewers. */
    private static final Map<UUID, Map<String, Long>> PROTECTED = new HashMap<>();

    private AbyssCinematics() {}

    /** Runs {@code task} on the server thread {@code delayTicks} from now (e.g. the burst of a cinematic). */
    public static void schedule(MinecraftServer server, int delayTicks, Runnable task) {
        if (server == null) return;
        TASKS.add(new Task(server.getTickCount() + Math.max(0, delayTicks), task));
    }

    /** Loader hook: server tick (end). */
    public static void onServerTick(MinecraftServer server) {
        if (TASKS.isEmpty()) return;
        long now = server.getTickCount();
        List<Task> due = new ArrayList<>();
        TASKS.removeIf(t -> {
            if (t.due() > now) return false;
            due.add(t);
            return true;
        });
        for (Task t : due) {
            try {
                t.run().run();
            } catch (Exception e) {
                Constants.LOG.error("[AbyssCore] Scheduled cinematic task failed", e);
            }
        }
    }

    /** Loader hook: server stopping. */
    public static void onServerStopped() {
        TASKS.clear();
        PROTECTED.clear();
    }

    /** Loader hook: player logout (the client drops its cinematics, so the protection goes too). */
    public static void onLogout(UUID player) {
        PROTECTED.remove(player);
    }

    public static void play(ServerPlayer viewer, AbyssCinematic cinematic) {
        track(viewer, cinematic);
        PacketHandler.CHANNEL.sendToPlayer(viewer, CinematicPacket.play(cinematic));
    }

    public static void play(Collection<ServerPlayer> viewers, AbyssCinematic cinematic) {
        CinematicPacket packet = CinematicPacket.play(cinematic);
        for (ServerPlayer p : viewers) {
            track(p, cinematic);
            PacketHandler.CHANNEL.sendToPlayer(p, packet);
        }
    }

    // -- Protection -----------------------------------------------------------

    private static void track(ServerPlayer viewer, AbyssCinematic c) {
        if (!c.protects()) {   // replaying an id without protection ends the old one's
            untrack(viewer.getUUID(), c.id());
            return;
        }
        PROTECTED.computeIfAbsent(viewer.getUUID(), k -> new HashMap<>()).put(c.id(), now(viewer) + c.duration());
    }

    private static void untrack(UUID player, String id) {
        Map<String, Long> map = PROTECTED.get(player);
        if (map == null) return;
        if (id == null || id.isEmpty()) map.clear();
        else map.remove(id);
        if (map.isEmpty()) PROTECTED.remove(player);
    }

    private static long now(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        return server == null ? 0 : server.getTickCount();
    }

    /** True while {@code entity} is a player watching a cinematic that protects them. */
    public static boolean isProtected(Entity entity) {
        if (!(entity instanceof ServerPlayer player)) return false;
        Map<String, Long> map = PROTECTED.get(player.getUUID());
        if (map == null) return false;
        long now = now(player);
        map.values().removeIf(end -> end <= now);
        if (map.isEmpty()) {
            PROTECTED.remove(player.getUUID());
            return false;
        }
        return true;
    }

    /** Loader hook (incoming damage): true = cancel. The void and /kill still go through. */
    public static boolean cancelDamage(Entity entity, DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && isProtected(entity);
    }

    /** Loader hook (knockback): true = cancel. */
    public static boolean cancelKnockback(Entity entity) {
        return isProtected(entity);
    }

    /** Everyone in {@code level} within {@code radius} blocks of {@code at} (and the focus, wherever they are). */
    public static void playNear(ServerLevel level, Vec3 at, double radius, AbyssCinematic cinematic) {
        CinematicPacket packet = CinematicPacket.play(cinematic);
        double r2 = radius * radius;
        for (ServerPlayer p : level.players()) {
            if (p.getId() == cinematic.focus() || p.distanceToSqr(at) <= r2) {
                track(p, cinematic);
                PacketHandler.CHANNEL.sendToPlayer(p, packet);
            }
        }
    }

    public static void stop(ServerPlayer viewer, String id) {
        untrack(viewer.getUUID(), id == null ? "" : id);
        PacketHandler.CHANNEL.sendToPlayer(viewer, CinematicPacket.stop(id));
    }

    public static void stopAll(ServerPlayer viewer) {
        untrack(viewer.getUUID(), "");
        PacketHandler.CHANNEL.sendToPlayer(viewer, CinematicPacket.stop(""));
    }

    /**
     * An earthquake: every player within {@code radius * 2} gets a camera shake for {@code ticks}, strongest at
     * the centre and fading with distance and time. strength 1 = a heavy quake.
     */
    public static void quake(ServerLevel level, Vec3 at, float radius, int ticks, float strength) {
        double reach = radius * 2.0;
        for (ServerPlayer p : level.players()) {
            double d = p.position().distanceTo(at);
            if (d > reach) continue;
            float falloff = Mth.clamp(1f - (float) (d / reach), 0f, 1f);
            float amp = 2.4f * strength * falloff;
            if (amp < 0.05f) continue;
            play(p, AbyssCinematic.builder("abysscore:quake", ticks)
                    .shake(Keyframes.start(amp).to(ticks, 0, Ease.OUT).build(), 1.2f)
                    .build());
        }
    }
}
