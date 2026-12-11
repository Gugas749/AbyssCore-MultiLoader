package com.gugas749.abysscore.api.voices.client;

import com.gugas749.abysscore.api.network.AbyssPacketContext;
import com.gugas749.abysscore.api.voices.AbyssVoiceSpec;
import com.gugas749.abysscore.api.voices.AbyssVoices;
import com.gugas749.abysscore.api.voices.VoicePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class AbyssVoicesClient {
    private record Voice(Component text, float x, float y, float scale, int color, int life, int born) {}

    private record Pending(AbyssVoiceSpec spec, int due) {}

    private static final List<Voice> VOICES = new ArrayList<>();
    private static final List<Pending> PENDING = new ArrayList<>();
    private static final RandomSource RANDOM = RandomSource.create();
    private static int ticks;

    private AbyssVoicesClient() {
    }

    public static void handle(VoicePacket packet, AbyssPacketContext ctx) {
        ctx.enqueueWork(() -> {
            if (packet.spec() == null) {
                clear();
            } else {
                show(packet.spec());
            }
        });
    }

    /** Shows the voices of spec on this client only (also what the packet does) */
    public static void show(AbyssVoiceSpec spec) {
        for (int i = 0; i < spec.count(); i++) {
            PENDING.add(new Pending(spec, ticks + i * spec.interval()));
        }
        spawnDue();
    }

    public static void clear() {
        VOICES.clear();
        PENDING.clear();
    }

    public static int count() {
        return VOICES.size() + PENDING.size();
    }



    // Tick / spawn

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            clear();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        ticks++;
        VOICES.removeIf(v -> ticks - v.born() > v.life());
        spawnDue();
    }

    private static void spawnDue() {
        Iterator<Pending> it = PENDING.iterator();
        while (it.hasNext()) {
            Pending p = it.next();
            if (p.due() > ticks) {
                continue;
            }
            it.remove();
            spawn(p.spec());
        }
    }

    private static void spawn(AbyssVoiceSpec spec) {
        RandomSource r = RANDOM;
        Component text;
        if (spec.lines().isEmpty()) {
            text = Component.translatable("abysscore.voice." + r.nextInt(AbyssVoices.BUILT_IN_LINES));
        } else {
            text = Component.literal(spec.lines().get(r.nextInt(spec.lines().size())));
        }
        float scale = Mth.lerp(r.nextFloat(), spec.minScale(), spec.maxScale());
        VOICES.add(new Voice(text, 0.05f + r.nextFloat() * 0.7f, 0.08f + r.nextFloat() * 0.8f, scale,
                spec.color(), spec.lifeTicks(), ticks));
        if (spec.sound()) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.AMBIENT_CAVE.value(),
                    0.5f + r.nextFloat() * 0.2f, 0.6f));
        }
    }



    // Render (loader RenderGuiEvent.Post)

    public static void render(GuiGraphics g, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        if (VOICES.isEmpty() || mc.player == null || mc.options.hideGui) {
            return;
        }
        Font font = mc.font;
        int w = g.guiWidth(), h = g.guiHeight();
        float now = ticks + partialTick;
        int i = 0;
        for (Voice v : VOICES) {
            float age = now - v.born();
            float fadeIn = Math.min(15f, v.life() / 4f), fadeOut = Math.min(25f, v.life() / 3f);
            float alpha = Math.min(1f, age / fadeIn) * Math.min(1f, (v.life() - age) / fadeOut);
            if (alpha <= 0.02f) {
                i++;
                continue;
            }
            float jx = Mth.sin(now * 0.9f + i * 3.1f) * 0.8f, jy = Mth.sin(now * 1.3f + i) * 0.5f;
            g.pose().pushPose();
            g.pose().translate(v.x() * w + jx, v.y() * h + jy, 0);
            g.pose().scale(v.scale(), v.scale(), 1f);
            int textWidth = font.width(v.text());
            float overflow = v.x() * w + textWidth * v.scale() - (w - 4);
            if (overflow > 0) {
                // keep it on screen
                g.pose().translate(-overflow / v.scale(), 0, 0);
            }
            g.drawString(font, v.text(), 1, 1, argb(shadow(v.color()), alpha * 0.6f), false);
            g.drawString(font, v.text(), 0, 0, argb(v.color(), Math.max(0.05f, alpha)), false);
            g.pose().popPose();
            i++;
        }
    }

    /** True while voices are on screen */
    public static boolean active() {
        return !VOICES.isEmpty();
    }

    /** A much darker shade of the text colour for its shadow */
    private static int shadow(int rgb) {
        int r = (rgb >> 16 & 0xFF) / 5, g = (rgb >> 8 & 0xFF) / 5, b = (rgb & 0xFF) / 5;
        return (r << 16) | (g << 8) | b;
    }

    private static int argb(int rgb, float alpha) {
        int a = Math.round(Mth.clamp(alpha, 0f, 1f) * 255);
        return Math.max(4, a) << 24 | (rgb & 0xFFFFFF);
    }

    /** Loader hook: leaving the world */
    public static void onLoggingOut() {
        clear();
    }
}
