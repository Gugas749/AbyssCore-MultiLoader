package com.gugas749.abysscore.api.voices;

import com.gugas749.abysscore.network.PacketHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

import java.util.Collection;

/**
 * SERVER. Screen voices: whispers fading in and out on a player's screen.
 *
 *   AbyssVoices.send(player, AbyssVoiceSpec.DEFAULT);                                  // one random whisper
 *   AbyssVoices.send(players, AbyssVoiceSpec.of("they are watching").withCount(5).withColor(0xC0182E));
 *   if (AbyssVoices.roll(player, 0.05f)) AbyssVoices.send(player, AbyssVoiceSpec.DEFAULT);   // a 5% chance
 *   AbyssVoices.clear(player);
 *
 * Staff: the Voices tab of the AbyssCore menu, or /abysscore voices ...
 */
public final class AbyssVoices {

    /** How many built-in whispers there are (lang keys abysscore.voice.0 .. 15). */
    public static final int BUILT_IN_LINES = 16;

    private AbyssVoices() {}

    public static void send(ServerPlayer player, AbyssVoiceSpec spec) {
        PacketHandler.CHANNEL.sendToPlayer(player, new VoicePacket(spec));
    }

    public static void send(Collection<ServerPlayer> players, AbyssVoiceSpec spec) {
        VoicePacket packet = new VoicePacket(spec);
        for (ServerPlayer p : players) PacketHandler.CHANNEL.sendToPlayer(p, packet);
    }

    /** Removes every voice from the player's screen (and the ones still waiting to appear). */
    public static void clear(ServerPlayer player) {
        PacketHandler.CHANNEL.sendToPlayer(player, new VoicePacket(null));
    }

    /** True with probability {@code chance} (0..1) - for "sometimes hear a voice" mechanics. */
    public static boolean roll(ServerPlayer player, float chance) {
        RandomSource r = player.getRandom();
        return chance > 0 && r.nextFloat() < chance;
    }
}
