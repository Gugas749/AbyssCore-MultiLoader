package com.gugas749.abysscore.network.sky;

import com.gugas749.abysscore.api.network.AbyssPacketCodec;
import com.gugas749.abysscore.api.sky.AbyssSkySpec;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Server -> client: what the sky panel shows (presets, dimension skies, the player's dimension and personal sky,
 * and the online players for "Apply to...").
 * {@code open} = open the panel; otherwise it only refreshes an open one.
 */
public record SkyPanelPacket(boolean open, String dimension, AbyssSkySpec personal,
                             Map<String, AbyssSkySpec> presets, Map<String, AbyssSkySpec> dimensions,
                             List<String> players) {

    public static final AbyssPacketCodec<SkyPanelPacket> CODEC = AbyssPacketCodec.of(
            (buf, pkt) -> {
                buf.writeBoolean(pkt.open());
                buf.writeUtf(pkt.dimension());
                AbyssSkySpec.writeNullable(buf, pkt.personal());
                writeMap(buf, pkt.presets());
                writeMap(buf, pkt.dimensions());
                buf.writeVarInt(pkt.players().size());
                for (String name : pkt.players()) buf.writeUtf(name);
            },
            buf -> new SkyPanelPacket(buf.readBoolean(), buf.readUtf(), AbyssSkySpec.readNullable(buf),
                    readMap(buf), readMap(buf), readNames(buf)));

    private static List<String> readNames(FriendlyByteBuf buf) {
        int n = Math.min(buf.readVarInt(), 1024);
        List<String> names = new ArrayList<>(n);
        for (int i = 0; i < n; i++) names.add(buf.readUtf());
        return names;
    }

    private static void writeMap(FriendlyByteBuf buf, Map<String, AbyssSkySpec> map) {
        buf.writeVarInt(map.size());
        map.forEach((k, v) -> { buf.writeUtf(k); v.write(buf); });
    }

    private static Map<String, AbyssSkySpec> readMap(FriendlyByteBuf buf) {
        int n = Math.min(buf.readVarInt(), 1024);
        Map<String, AbyssSkySpec> map = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) map.put(buf.readUtf(), AbyssSkySpec.read(buf));
        return map;
    }
}
