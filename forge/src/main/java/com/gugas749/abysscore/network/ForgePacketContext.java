package com.gugas749.abysscore.network;

import com.gugas749.abysscore.api.network.AbyssPacketContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.NetworkEvent;

/** Wraps Forge 1.20.1's NetworkEvent.Context as AbyssPacketContext. */
public record ForgePacketContext(NetworkEvent.Context ctx) implements AbyssPacketContext {

    @Override
    public void enqueueWork(Runnable runnable) {
        ctx.enqueueWork(runnable);
    }

    @Override
    public Player player() {
        if (ctx.getDirection().getReceptionSide().isServer()) {
            return ctx.getSender();
        }
        return ClientSide.localPlayer();
    }

    /** Separate class so Minecraft (client-only) is only loaded on the client. */
    private static final class ClientSide {
        static Player localPlayer() {
            return Minecraft.getInstance().player;
        }
    }
}
