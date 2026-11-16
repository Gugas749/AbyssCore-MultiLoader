package com.gugas749.abysscore.network.region;

import com.gugas749.abysscore.api.network.AbyssPacketCodec;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** Client -> Server: blackscreen is at peak opacity, safe to teleport now. */
public record ReadyToTeleportPacket() {


    public static final AbyssPacketCodec<ReadyToTeleportPacket> CODEC =
            AbyssPacketCodec.unit(new ReadyToTeleportPacket());

}
