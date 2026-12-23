package com.gugas749.abysscore;

import com.gugas749.abysscore.api.cinematic.AbyssCinematics;
import com.gugas749.abysscore.api.effects.AbyssEffectHandler;
import com.gugas749.abysscore.api.permission.AbyssPermissionHandler;
import com.gugas749.abysscore.api.permission.AbyssPermissionSync;
import com.gugas749.abysscore.api.sky.AbyssSky;
import com.gugas749.abysscore.api.weather.AbyssWeather;
import com.gugas749.abysscore.commands.subRegisters.ACGodCommands;
import com.gugas749.abysscore.features.blind.ACBlindManager;
import com.gugas749.abysscore.features.chat.ACChatLockListener;
import com.gugas749.abysscore.features.dimen.ACDimensionManager;
import com.gugas749.abysscore.features.regions.ACBlockProtectionListener;
import com.gugas749.abysscore.features.regions.ACKeepInventoryListener;
import com.gugas749.abysscore.features.regions.ACNoEntryListener;
import com.gugas749.abysscore.features.vanish.ACVanishExtras;
import com.gugas749.abysscore.features.vanish.ACVanishStateListener;
import com.gugas749.abysscore.api.attachment.AbyssSyncedAttachment;
import com.gugas749.abysscore.api.overlay.AbyssScreenOverlay;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.CommandEvent;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class ForgeEventListeners {
    private final ACGodCommands godCommands              = new ACGodCommands();
    private final ACBlockProtectionListener blockProtect = new ACBlockProtectionListener();
    private final ACVanishStateListener vanishState      = new ACVanishStateListener();
    private final ACNoEntryListener noEntry              = new ACNoEntryListener();
    private final ACKeepInventoryListener keepInventory  = new ACKeepInventoryListener();
    private final ACChatLockListener chatLock            = new ACChatLockListener();
    private final AbyssEffectHandler effectHandler       = new AbyssEffectHandler();



    // Player tick

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (!(event.player instanceof ServerPlayer player)) {
            return;
        }
        if (player instanceof FakePlayer) {
            return;
        }

        godCommands.onPlayerTick(player);
        blockProtect.onPlayerTick(player);
        vanishState.onPlayerTick(player);
        noEntry.onPlayerTick(player);
    }



    // Server tick

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        AbyssPermissionSync.onServerTick(event.getServer());
        AbyssCinematics.onServerTick(event.getServer());
        AbyssWeather.onServerTick(event.getServer());
        ACDimensionManager.onServerTick(event.getServer());
    }



    // Entity tick

    @SubscribeEvent
    public void onLivingTick(LivingEvent.LivingTickEvent event) {
        effectHandler.onEntityTick(event.getEntity());
    }

    // Continuous effects of a mob that was killed / discarded are forgotten (AbyssEffectHandler)
    @SubscribeEvent
    public void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        effectHandler.onEntityLeaveLevel(event.getEntity());
    }



    // God mode

    @SubscribeEvent
    public void onLivingAttack(LivingAttackEvent event) {
        if (godCommands.onIncomingDamage(event.getEntity())
                || AbyssCinematics.cancelDamage(event.getEntity(), event.getSource())) {
            event.setCanceled(true);
        }
    }

    // Players watching a protecting cinematic don't get knocked back
    @SubscribeEvent
    public void onKnockBack(LivingKnockBackEvent event) {
        if (AbyssCinematics.cancelKnockback(event.getEntity())) {
            event.setCanceled(true);
        }
    }



    // Block protection

    @SubscribeEvent
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (blockProtect.checkBlockChange(player, level, event.getPos())) {
            event.setCanceled(true);
        }
    }

    // no_build also blocks placing
    @SubscribeEvent
    public void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (blockProtect.checkBlockChange(player, level, event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (blockProtect.checkRightClickBlock(player, level, event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (blockProtect.checkEntityInteract(player)) {
            event.setCanceled(true);
        }
    }

    // Only cancel PvP
    @SubscribeEvent
    public void onAttackEntity(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!(event.getTarget() instanceof Player)) {
            return;
        }
        if (blockProtect.checkAttackPlayer(player)) {
            event.setCanceled(true);
        }
    }

    // Catches ender pearls, chorus fruit, and other teleport sources
    @SubscribeEvent
    public void onEntityTeleport(EntityTeleportEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        // /tp and /spreadplayers are run by staff: the moved player needs no permission
        if (event instanceof EntityTeleportEvent.TeleportCommand
                || event instanceof EntityTeleportEvent.SpreadPlayersCommand) {
            ACDimensionManager.authorizeEntry(player);
            return;
        }
        if (blockProtect.checkTeleport(player)) {
            event.setCanceled(true);
        }
    }

    // Dimension access rules
    @SubscribeEvent
    public void onTravelToDimension(EntityTravelToDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && ACDimensionManager.checkEntry(player, event.getDimension().location())) {
            event.setCanceled(true);
        }
    }

    // Blocks waystone item uses (warp_stone, warp_scroll, etc.) inside no_tp regions
    @SubscribeEvent
    public void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (blockProtect.checkRightClickItem(player, event.getItemStack())) {
            event.setCanceled(true);
        }
    }

    // Blocks mob spawning inside no_mobspawning_* regions
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onMobSpawn(MobSpawnEvent.FinalizeSpawn event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        BlockPos pos = BlockPos.containing(event.getX(), event.getY(), event.getZ());
        MobCategory category = event.getEntity().getType().getCategory();
        if (blockProtect.checkMobSpawn(level, pos, category)) {
            event.setSpawnCancelled(true);
        }
    }



    // Screen overlays bound to a damage type (AbyssScreenOverlay.bindDamageType)

    // LOWEST priority so other mods have changed / cancelled it already
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDamage(LivingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            AbyssScreenOverlay.onDamage(player, event.getSource(), event.getAmount());
        }
    }



    // Keep inventory

    // LOWEST priority so mods that cancel death (PlayerRevive) run first

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlayerDeath(LivingDeathEvent event) {
        if (event.isCanceled()) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        keepInventory.onDeath(player);
    }

    @SubscribeEvent
    public void onExperienceDrop(LivingExperienceDropEvent event) {
        if (keepInventory.onExperienceDrop(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onPlayerClone(PlayerEvent.Clone event) {
        if (!(event.getEntity() instanceof ServerPlayer newPlayer)) {
            return;
        }
        if (!(event.getOriginal() instanceof ServerPlayer original)) {
            return;
        }
        keepInventory.onClone(newPlayer, original, event.isWasDeath());
        AbyssSyncedAttachment.onPlayerClone(original, newPlayer);   // corruption etc. survive death
    }



    // Chat lock

    @SubscribeEvent
    public void onServerChat(ServerChatEvent event) {
        if (chatLock.onChat(event.getPlayer()) || vanishState.onChat(event.getPlayer())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onCommand(CommandEvent event) {
        var source = event.getParseResults().getContext().getSource();
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        String command = event.getParseResults().getReader().getString();
        if (chatLock.onCommand(player, command)) {
            event.setCanceled(true);
        }
    }



    // Player login / logout

    // AbyssPermissionHandler.onPlayerJoin must run BEFORE AbyssPermissionSync.onLogin

    @SubscribeEvent
    public void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ACBlindManager.onPlayerJoin(player);
        AbyssPermissionHandler.onPlayerJoin(player);
        AbyssPermissionSync.onLogin(player);
        vanishState.onPlayerJoin(player);
        AbyssSyncedAttachment.onLogin(player);
        AbyssSky.sync(player);
        AbyssWeather.sync(player);
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        AbyssSyncedAttachment.onRespawn(player);
        AbyssSky.sync(player);
    }

    @SubscribeEvent
    public void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        AbyssSyncedAttachment.onChangeDimension(player);
        AbyssSky.sync(player);
    }

    @SubscribeEvent
    public void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Player player = event.getEntity();
        effectHandler.onPlayerLeave(player);
        AbyssPermissionSync.onLogout(player);
        ACVanishExtras.onPlayerLeave(player.getUUID());
        ACGodCommands.onPlayerLeave(player.getUUID());
        AbyssCinematics.onLogout(player.getUUID());
        ACNoEntryListener.onPlayerLeave(player.getUUID());
        if (player instanceof ServerPlayer sp) {
            vanishState.onPlayerLeave(sp);
            AbyssSky.onLogout(sp);
        }
    }
}
