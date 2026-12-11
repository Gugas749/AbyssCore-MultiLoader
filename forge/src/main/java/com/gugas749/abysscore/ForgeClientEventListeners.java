package com.gugas749.abysscore;

import com.gugas749.abysscore.api.attachment.AbyssSyncedAttachment;
import com.gugas749.abysscore.api.cinematic.client.AbyssCinematicsClient;
import com.gugas749.abysscore.api.overlay.AbyssOverlayRenderer;
import com.gugas749.abysscore.api.permission.AbyssClientPermission;
import com.gugas749.abysscore.api.sky.client.AbyssSkyClient;
import com.gugas749.abysscore.api.vfx.client.AbyssVfxClient;
import com.gugas749.abysscore.api.vfx.client.VfxShaders;
import com.gugas749.abysscore.api.voices.client.AbyssVoicesClient;
import com.gugas749.abysscore.api.weather.client.AbyssWeatherClient;
import com.gugas749.abysscore.client.ACVanishHudHandler;
import com.gugas749.abysscore.client.ClientCommands;
import com.gugas749.abysscore.client.ClientTickHandler;
import com.gugas749.abysscore.client.CorruptionHudOverlay;
import com.gugas749.abysscore.client.ui.screens.BlindScreen;
import com.gugas749.abysscore.network.region.NoEntryHandler;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RegisterShadersEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class ForgeClientEventListeners {
    private final ClientTickHandler clientTick = new ClientTickHandler();
    private final ACVanishHudHandler vanishHud = new ACVanishHudHandler();
    private final NoEntryHandler noEntry       = new NoEntryHandler();



    /** Forge fires it twice (START and END): run once, at END */
    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        clientTick.onClientTick();
        AbyssVfxClient.tick();
        AbyssCinematicsClient.tick();
        AbyssSkyClient.tick();
        AbyssVoicesClient.tick();
    }

    // Cinematics that freeze the player: no movement input, no knockback
    @SubscribeEvent
    public void onMovementInput(MovementInputUpdateEvent event) {
        AbyssCinematicsClient.freezeInput(event.getEntity(), event.getInput());
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            AbyssCinematicsClient.onRenderFrame();
        }
    }

    @SubscribeEvent
    public void onRenderGuiPre(RenderGuiEvent.Pre event) {
        BlindScreen.renderBlack(event.getGuiGraphics());
    }

    @SubscribeEvent
    public void onRenderGuiPost(RenderGuiEvent.Post event) {
        AbyssOverlayRenderer.render(event.getGuiGraphics());   // screen tints first, texts on top
        CorruptionHudOverlay.render(event.getGuiGraphics());
        vanishHud.render(event.getGuiGraphics(), Minecraft.getInstance());
        noEntry.onRenderGui(event.getGuiGraphics());
        AbyssVoicesClient.render(event.getGuiGraphics(), event.getPartialTick());
        AbyssCinematicsClient.renderOverlay(event.getGuiGraphics(), event.getPartialTick());
        BlindScreen.renderBlack(event.getGuiGraphics());
    }

    /** A cinematic hides the other HUD overlays (chat stays) */
    @SubscribeEvent
    public void onRenderGuiOverlay(RenderGuiOverlayEvent.Pre event) {
        if (AbyssCinematicsClient.hideHudLayer(event.getOverlay().id().equals(VanillaGuiOverlay.CHAT_PANEL.id()))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onRenderLevel(RenderLevelStageEvent event) {
        float pt = event.getPartialTick();
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
            AbyssSkyClient.renderStars(event.getCamera(), event.getPoseStack().last().pose(), event.getProjectionMatrix(), pt);
        } else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            // 1.20.1: the camera rotation is in the stage's PoseStack, not in the model-view matrix
            AbyssVfxClient.render(event.getCamera(), pt, event.getPoseStack().last().pose());
        }
    }

    @SubscribeEvent
    public void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        float[] a = AbyssCinematicsClient.cameraAngles(event.getYaw(), event.getPitch(), event.getRoll(),
                (float) event.getPartialTick());
        if (a == null) {
            return;
        }
        event.setYaw(a[0]);
        event.setPitch(a[1]);
        event.setRoll(a[2]);
    }

    @SubscribeEvent
    public void onFov(ViewportEvent.ComputeFov event) {
        if (event.usedConfiguredFov()) {
            event.setFOV(AbyssCinematicsClient.fov(event.getFOV(), (float) event.getPartialTick()));
        }
    }

    @SubscribeEvent
    public void onFovModifier(ComputeFovModifierEvent event) {
        Float f = AbyssCinematicsClient.fovModifier(event.getPlayer());
        if (f != null) {
            event.setNewFovModifier(f);
        }
    }

    @SubscribeEvent
    public void onFogColor(ViewportEvent.ComputeFogColor event) {
        float[] c = AbyssSkyClient.fogColor(event.getCamera(), event.getRed(), event.getGreen(), event.getBlue(),
                (float) event.getPartialTick());
        if (c == null) {
            return;
        }
        event.setRed(c[0]);
        event.setGreen(c[1]);
        event.setBlue(c[2]);
    }

    @SubscribeEvent
    public void onRenderPlayer(RenderPlayerEvent.Pre event) {
        if (event.getEntity() instanceof AbstractClientPlayer player
                && AbyssCinematicsClient.renderPlayer(event.getRenderer(), player, event.getPartialTick(),
                        event.getPoseStack(), event.getMultiBufferSource())) {
            event.setCanceled(true);
        }
    }

    /** Leaving a world/server: forget what the last server told us */
    @SubscribeEvent
    public void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        AbyssOverlayRenderer.onLoggingOut();
        AbyssClientPermission.onLoggingOut();
        AbyssSyncedAttachment.onClientLogout();
        AbyssVfxClient.clear();
        AbyssCinematicsClient.clear();
        AbyssSkyClient.onLoggingOut();
        AbyssWeatherClient.onLoggingOut();
        AbyssVoicesClient.onLoggingOut();
    }

    /** /corruptionhud and /abyssgui (client-side commands) */
    @SubscribeEvent
    public void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        ClientCommands.register(event.getDispatcher());
    }

    /** MOD BUS (added in the mod constructor): the VFX core shaders */
    public static void onRegisterShaders(RegisterShadersEvent event) {
        try {
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(), VfxShaders.BAND, DefaultVertexFormat.POSITION_TEX_COLOR),
                    s -> VfxShaders.band = s);
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(), VfxShaders.FIELD, DefaultVertexFormat.POSITION_TEX_COLOR),
                    s -> VfxShaders.field = s);
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(), VfxShaders.VOID, DefaultVertexFormat.POSITION_TEX_COLOR),
                    s -> VfxShaders.voidMatter = s);
            event.registerShader(
                    new ShaderInstance(event.getResourceProvider(), VfxShaders.GLOW, DefaultVertexFormat.POSITION_COLOR),
                    s -> VfxShaders.glow = s);
        } catch (Exception e) {
            Constants.LOG.error("[AbyssCore] Failed to load the VFX shaders - 3D effects disabled", e);
        }
    }
}
