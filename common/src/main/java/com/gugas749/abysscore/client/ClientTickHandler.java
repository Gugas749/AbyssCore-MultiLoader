package com.gugas749.abysscore.client;

import com.gugas749.abysscore.network.AbyssNetwork;
import com.gugas749.abysscore.network.binds.KeyPressPacket;
import net.minecraft.client.Minecraft;

public class ClientTickHandler {
    /** Loader hook: end of a client tick */
    public void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        if (mc.screen != null) {
            return;
        }

        for (int i = 0; i < KeyBindings.SLOT_COUNT; i++) {
            if (KeyBindings.SLOTS[i].consumeClick()) {
                AbyssNetwork.sendToServer(new KeyPressPacket(i + 1));
            }
        }
    }
}
