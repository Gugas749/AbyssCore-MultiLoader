package com.gugas749.abysscore.network.dimen;

import com.gugas749.abysscore.api.network.AbyssPacketCodec;
import com.gugas749.abysscore.api.permission.AbyssPermissionLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

public record DimenConfigPacket(
        boolean open,          // open the screen; false = only refresh it if it's open
        boolean deleted,       // the dimension is gone: close the screen
        String name,
        String displayName,
        String style,
        long seed,
        boolean loaded,
        List<String> players,  // names of the players inside
        String difficulty,     // vanilla name or "world"
        AbyssPermissionLevel access,
        List<String> tags,
        boolean spawnMobs,
        boolean spawnAnimals,
        boolean customSpawn,
        BlockPos spawn,
        List<Rule> rules
) {
    public record Rule(String id, String value, boolean bool, boolean own) {}  // own = differs from the world

    public static final AbyssPacketCodec<DimenConfigPacket> CODEC = AbyssPacketCodec.of(
            (buf, pkt) -> {
                buf.writeBoolean(pkt.open());
                buf.writeBoolean(pkt.deleted());
                buf.writeUtf(pkt.name());
                buf.writeUtf(pkt.displayName());
                buf.writeUtf(pkt.style());
                buf.writeLong(pkt.seed());
                buf.writeBoolean(pkt.loaded());
                buf.writeCollection(pkt.players(), (b, s) -> b.writeUtf(s));
                buf.writeUtf(pkt.difficulty());
                buf.writeEnum(pkt.access());
                buf.writeCollection(pkt.tags(), (b, s) -> b.writeUtf(s));
                buf.writeBoolean(pkt.spawnMobs());
                buf.writeBoolean(pkt.spawnAnimals());
                buf.writeBoolean(pkt.customSpawn());
                buf.writeBlockPos(pkt.spawn());
                buf.writeInt(pkt.rules().size());
                for (Rule rule : pkt.rules()) {
                    buf.writeUtf(rule.id());
                    buf.writeUtf(rule.value());
                    buf.writeBoolean(rule.bool());
                    buf.writeBoolean(rule.own());
                }
            },
            buf -> new DimenConfigPacket(
                    buf.readBoolean(), buf.readBoolean(), buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readLong(),
                    buf.readBoolean(), buf.readList(b -> b.readUtf()), buf.readUtf(),
                    buf.readEnum(AbyssPermissionLevel.class), buf.readList(b -> b.readUtf()),
                    buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readBlockPos(), readRules(buf))
    );

    private static List<Rule> readRules(FriendlyByteBuf buf) {
        int count = buf.readInt();
        List<Rule> rules = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            rules.add(new Rule(buf.readUtf(), buf.readUtf(), buf.readBoolean(), buf.readBoolean()));
        }
        return rules;
    }
}
