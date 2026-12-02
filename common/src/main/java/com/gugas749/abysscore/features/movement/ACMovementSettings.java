package com.gugas749.abysscore.features.movement;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Abilities;

/**
 * Per-player fly speed, walk speed and flight, set from the Players tab of /abysscore menu.
 * Speeds are percent of the vanilla default (100 = normal), clamped to MIN_PERCENT - MAX_PERCENT.
 * Everything lives in the player's own abilities / attributes, so it is saved with the player
 * and synced by onUpdateAbilities() - no storage of our own.
 */
public final class ACMovementSettings {

    public static final float DEFAULT_FLY_SPEED  = 0.05f;   // vanilla Abilities.flyingSpeed
    public static final float DEFAULT_WALK_SPEED = 0.1f;    // vanilla Abilities.walkingSpeed / MOVEMENT_SPEED base
    public static final int MIN_PERCENT = 10;
    public static final int MAX_PERCENT = 1000;

    private ACMovementSettings() {}

    public static int flySpeedPercent(ServerPlayer player) {
        return Math.round(player.getAbilities().getFlyingSpeed() / DEFAULT_FLY_SPEED * 100f);
    }

    public static int walkSpeedPercent(ServerPlayer player) {
        return Math.round(player.getAbilities().getWalkingSpeed() / DEFAULT_WALK_SPEED * 100f);
    }

    public static void setFlySpeed(ServerPlayer player, int percent) {
        player.getAbilities().setFlyingSpeed(DEFAULT_FLY_SPEED * clamp(percent) / 100f);
        player.onUpdateAbilities();
    }

    /**
     * Sets both the abilities walk speed (what the client's FOV maths divides by, and what
     * Player.aiStep copies into the attribute on some versions) and the MOVEMENT_SPEED base
     * (what actually moves the player). Setting only one of them either does nothing or
     * zooms the FOV.
     */
    public static void setWalkSpeed(ServerPlayer player, int percent) {
        float speed = DEFAULT_WALK_SPEED * clamp(percent) / 100f;
        player.getAbilities().setWalkingSpeed(speed);
        AttributeInstance attribute = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (attribute != null) attribute.setBaseValue(speed);
        player.onUpdateAbilities();
    }

    /** Creative and spectator players always keep flight. Turning it off also stops them flying. */
    public static void setMayFly(ServerPlayer player, boolean mayFly) {
        Abilities abilities = player.getAbilities();
        abilities.mayfly = mayFly || player.isCreative() || player.isSpectator();
        if (!abilities.mayfly) abilities.flying = false;
        player.onUpdateAbilities();
    }

    public static void reset(ServerPlayer player) {
        setFlySpeed(player, 100);
        setWalkSpeed(player, 100);
        setMayFly(player, false);   // back to what the game mode allows
    }

    private static int clamp(int percent) {
        return Math.max(MIN_PERCENT, Math.min(MAX_PERCENT, percent));
    }
}
