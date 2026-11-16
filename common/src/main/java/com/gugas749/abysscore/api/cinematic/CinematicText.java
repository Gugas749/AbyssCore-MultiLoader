package com.gugas749.abysscore.api.cinematic;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Text shown by a cinematic: a translation key (with string arguments) or a literal. Plain data so it is sent
 * the same way on 1.20.1 and 1.21.1; the client turns it into a Component.
 */
public record CinematicText(boolean translatable, String text, List<String> args) {

    public static CinematicText literal(String text) {
        return new CinematicText(false, text, List.of());
    }

    public static CinematicText translatable(String key, String... args) {
        return new CinematicText(true, key, Arrays.asList(args));
    }

    public Component component() {
        return translatable ? Component.translatable(text, args.toArray()) : Component.literal(text);
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeBoolean(translatable);
        buf.writeUtf(text);
        buf.writeVarInt(args.size());
        for (String a : args) buf.writeUtf(a);
    }

    public static CinematicText read(FriendlyByteBuf buf) {
        boolean tr = buf.readBoolean();
        String text = buf.readUtf();
        int n = Math.min(buf.readVarInt(), 32);
        List<String> args = new ArrayList<>(n);
        for (int i = 0; i < n; i++) args.add(buf.readUtf());
        return new CinematicText(tr, text, args);
    }
}
