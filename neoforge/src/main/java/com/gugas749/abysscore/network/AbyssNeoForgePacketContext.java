package com.gugas749.abysscore.network;

import com.gugas749.abysscore.api.network.AbyssPacketContext;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Wraps NeoForge's IPayloadContext as AbyssPacketContext. */
public record AbyssNeoForgePacketContext(IPayloadContext ctx) implements AbyssPacketContext {

    @Override
    public void enqueueWork(Runnable runnable) {
        ctx.enqueueWork(runnable);
    }

    @Override
    public Player player() {
        return ctx.player();
    }
}
