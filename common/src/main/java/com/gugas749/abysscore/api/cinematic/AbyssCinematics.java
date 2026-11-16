package com.gugas749.abysscore.api.cinematic;

import com.gugas749.abysscore.Constants;
import com.gugas749.abysscore.network.PacketHandler;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * SERVER. Sends cinematics to players.
 *
 *   AbyssCinematics.play(player, cinematic);                    // one viewer
 *   AbyssCinematics.playNear(level, pos, 24, cinematic);        // everyone within 24 blocks
 *   AbyssCinematics.quake(level, pos, 8, 40, 1f);               // screen shake with distance falloff
 *   AbyssCinematics.stop(player, "mymod:intro");
 *   AbyssCinematics.schedule(server, 90, () -> AbyssVfx.burst(...));   // sync server work to the timeline
 */
public final class AbyssCinematics {

    private record Task(long due, Runnable run) {}

    private static final List<Task> TASKS = new ArrayList<>();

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
    }

    public static void play(ServerPlayer viewer, AbyssCinematic cinematic) {
        PacketHandler.CHANNEL.sendToPlayer(viewer, CinematicPacket.play(cinematic));
    }

    public static void play(Collection<ServerPlayer> viewers, AbyssCinematic cinematic) {
        CinematicPacket packet = CinematicPacket.play(cinematic);
        for (ServerPlayer p : viewers) PacketHandler.CHANNEL.sendToPlayer(p, packet);
    }

    /** Everyone in {@code level} within {@code radius} blocks of {@code at} (and the focus, wherever they are). */
    public static void playNear(ServerLevel level, Vec3 at, double radius, AbyssCinematic cinematic) {
        CinematicPacket packet = CinematicPacket.play(cinematic);
        double r2 = radius * radius;
        for (ServerPlayer p : level.players()) {
            if (p.getId() == cinematic.focus() || p.distanceToSqr(at) <= r2) PacketHandler.CHANNEL.sendToPlayer(p, packet);
        }
    }

    public static void stop(ServerPlayer viewer, String id) {
        PacketHandler.CHANNEL.sendToPlayer(viewer, CinematicPacket.stop(id));
    }

    public static void stopAll(ServerPlayer viewer) {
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
