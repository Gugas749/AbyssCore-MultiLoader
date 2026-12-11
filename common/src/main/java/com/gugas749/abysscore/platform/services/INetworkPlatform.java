package com.gugas749.abysscore.platform.services;

import com.gugas749.abysscore.api.network.AbyssChannel;
import com.gugas749.abysscore.api.network.AbyssPacketRegistrar;

import java.util.function.Consumer;

public interface INetworkPlatform {
    AbyssChannel createChannel(String modId, String channelName, String version, Consumer<AbyssPacketRegistrar> register);
}
