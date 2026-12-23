package com.gugas749.abysscore.network.menu.packets;

import com.gugas749.abysscore.api.network.AbyssPacketCodec;
import net.minecraft.network.FriendlyByteBuf;

import java.util.*;

public record OpenMainMenuPacket(
        List<PlayerState>   players,
        List<TitleEntry>    titles,
        List<DimEntry>      dims,
        List<HelpEntry>     helpRequests,
        List<BulkEntry>     bulkCommands,
        Map<Integer, String> bindSlots,    // slot (1-9) -> bulk command name
        boolean             teamVisibility, // vanish team visibility state
        VanishInfo          vanish          // the VIEWER's own vanish options + exceptions
) {
    // options: bit N = VanishOption.values()[N]; shownTo / hiddenFrom = per-player exceptions
    public record VanishInfo(int options, List<UUID> shownTo, List<UUID> hiddenFrom) {}

    // speeds in percent of vanilla; flightFromGameMode = creative or spectator
    public record PlayerState(UUID uuid, String name,
                              boolean vanished, boolean godMode, boolean blinded,
                              boolean mayFly, boolean flightFromGameMode, int flySpeed, int walkSpeed) {
        public PlayerState withToggles(boolean vanished, boolean godMode, boolean blinded) {
            return new PlayerState(uuid, name, vanished, godMode, blinded, mayFly, flightFromGameMode, flySpeed, walkSpeed);
        }

        public PlayerState withMovement(boolean mayFly, int flySpeed, int walkSpeed) {
            return new PlayerState(uuid, name, vanished, godMode, blinded, mayFly, flightFromGameMode, flySpeed, walkSpeed);
        }
    }

    public record TitleEntry(String id, String name, String titleText,
                             String subtitleText, int fadeIn, int stay, int fadeOut) {}

    // state = LOADED / UNLOADED; managed = made by AbyssCore (has a displayName and a config panel)
    public record DimEntry(String name, String state, String displayName, boolean managed) {}

    public record HelpEntry(UUID playerUUID, String playerName, String reason) {}

    public record BulkEntry(String name) {}

    public static final AbyssPacketCodec<OpenMainMenuPacket> CODEC = AbyssPacketCodec.of(
            (buf, pkt) -> {
                buf.writeInt(pkt.players().size());
                for (var p : pkt.players()) {
                    buf.writeUUID(p.uuid());
                    buf.writeUtf(p.name());
                    buf.writeBoolean(p.vanished());
                    buf.writeBoolean(p.godMode());
                    buf.writeBoolean(p.blinded());
                    buf.writeBoolean(p.mayFly());
                    buf.writeBoolean(p.flightFromGameMode());
                    buf.writeInt(p.flySpeed());
                    buf.writeInt(p.walkSpeed());
                }
                buf.writeInt(pkt.titles().size());
                for (var t : pkt.titles()) {
                    buf.writeUtf(t.id());
                    buf.writeUtf(t.name());
                    buf.writeUtf(t.titleText());
                    buf.writeUtf(t.subtitleText());
                    buf.writeInt(t.fadeIn());
                    buf.writeInt(t.stay());
                    buf.writeInt(t.fadeOut());
                }
                buf.writeInt(pkt.dims().size());
                for (var d : pkt.dims()) {
                    buf.writeUtf(d.name());
                    buf.writeUtf(d.state());
                    buf.writeUtf(d.displayName());
                    buf.writeBoolean(d.managed());
                }
                buf.writeInt(pkt.helpRequests().size());
                for (var h : pkt.helpRequests()) {
                    buf.writeUUID(h.playerUUID());
                    buf.writeUtf(h.playerName());
                    buf.writeUtf(h.reason());
                }
                buf.writeInt(pkt.bulkCommands().size());
                for (var b : pkt.bulkCommands()) {
                    buf.writeUtf(b.name());
                }
                buf.writeInt(pkt.bindSlots().size());
                pkt.bindSlots().forEach((slot, name) -> {
                    buf.writeInt(slot);
                    buf.writeUtf(name);
                });
                buf.writeBoolean(pkt.teamVisibility());
                buf.writeInt(pkt.vanish().options());
                writeUuids(buf, pkt.vanish().shownTo());
                writeUuids(buf, pkt.vanish().hiddenFrom());
            },
            buf -> {
                int pc = buf.readInt();
                List<PlayerState> players = new ArrayList<>();
                for (int i = 0; i < pc; i++) {
                    players.add(new PlayerState(
                            buf.readUUID(), buf.readUtf(),
                            buf.readBoolean(), buf.readBoolean(), buf.readBoolean(),
                            buf.readBoolean(), buf.readBoolean(), buf.readInt(), buf.readInt()));
                }

                int tc = buf.readInt();
                List<TitleEntry> titles = new ArrayList<>();
                for (int i = 0; i < tc; i++) {
                    titles.add(new TitleEntry(
                            buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readUtf(),
                            buf.readInt(), buf.readInt(), buf.readInt()));
                }

                int dc = buf.readInt();
                List<DimEntry> dims = new ArrayList<>();
                for (int i = 0; i < dc; i++) {
                    dims.add(new DimEntry(buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readBoolean()));
                }

                int hc = buf.readInt();
                List<HelpEntry> help = new ArrayList<>();
                for (int i = 0; i < hc; i++) {
                    help.add(new HelpEntry(
                            buf.readUUID(), buf.readUtf(), buf.readUtf()));
                }

                int bc = buf.readInt();
                List<BulkEntry> bulk = new ArrayList<>();
                for (int i = 0; i < bc; i++) {
                    bulk.add(new BulkEntry(buf.readUtf()));
                }

                int bindCount = buf.readInt();
                Map<Integer, String> binds = new LinkedHashMap<>();
                for (int i = 0; i < bindCount; i++) {
                    binds.put(buf.readInt(), buf.readUtf());
                }

                boolean teamVis = buf.readBoolean();

                VanishInfo vanish = new VanishInfo(buf.readInt(), readUuids(buf), readUuids(buf));

                return new OpenMainMenuPacket(players, titles, dims, help, bulk, binds, teamVis, vanish);
            }
    );

    private static void writeUuids(FriendlyByteBuf buf, List<UUID> uuids) {
        buf.writeInt(uuids.size());
        for (UUID uuid : uuids) {
            buf.writeUUID(uuid);
        }
    }

    private static List<UUID> readUuids(FriendlyByteBuf buf) {
        int count = buf.readInt();
        List<UUID> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            list.add(buf.readUUID());
        }
        return list;
    }
}
