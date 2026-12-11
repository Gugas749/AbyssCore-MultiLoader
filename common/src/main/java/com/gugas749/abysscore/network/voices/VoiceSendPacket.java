package com.gugas749.abysscore.network.voices;

import com.gugas749.abysscore.api.network.AbyssPacketCodec;
import com.gugas749.abysscore.api.permission.AbyssPermissionHandler;
import com.gugas749.abysscore.api.permission.AbyssPermissionLevel;
import com.gugas749.abysscore.api.network.AbyssPacketContext;
import com.gugas749.abysscore.api.voices.AbyssVoiceSpec;
import com.gugas749.abysscore.api.voices.AbyssVoices;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;

// target null = everyone, spec null = clear their voices
public record VoiceSendPacket(UUID target, AbyssVoiceSpec spec) {
    private static final UUID EVERYONE = new UUID(0, 0);

    public static final AbyssPacketCodec<VoiceSendPacket> CODEC = AbyssPacketCodec.of(
            (buf, pkt) -> {
                buf.writeUUID(pkt.target() == null ? EVERYONE : pkt.target());
                buf.writeBoolean(pkt.spec() != null);
                if (pkt.spec() != null) {
                    pkt.spec().write(buf);
                }
            },
            buf -> {
                UUID t = buf.readUUID();
                return new VoiceSendPacket(EVERYONE.equals(t) ? null : t, buf.readBoolean() ? AbyssVoiceSpec.read(buf) : null);
            });



    public static void handle(VoiceSendPacket pkt, AbyssPacketContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sender)) {
                return;
            }
            if (!AbyssPermissionHandler.require(sender, AbyssPermissionLevel.ADMIN)) {
                return;
            }
            MinecraftServer server = sender.getServer();
            if (server == null) {
                return;
            }
            List<ServerPlayer> targets;
            if (pkt.target() == null) {
                targets = server.getPlayerList().getPlayers();
            } else {
                ServerPlayer p = server.getPlayerList().getPlayer(pkt.target());
                if (p == null) {
                    return;
                }
                targets = List.of(p);
            }
            if (pkt.spec() == null) {
                for (ServerPlayer p : targets) {
                    AbyssVoices.clear(p);
                }
                sender.sendSystemMessage(Component.translatable("command.abysscore.voices.cleared",
                        String.valueOf(targets.size())));
            } else {
                AbyssVoices.send(targets, pkt.spec());
                sender.sendSystemMessage(Component.translatable("command.abysscore.voices.sent",
                        String.valueOf(pkt.spec().count()), String.valueOf(targets.size())));
            }
        });
    }
}
