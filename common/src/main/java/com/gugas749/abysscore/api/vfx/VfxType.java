package com.gugas749.abysscore.api.vfx;

import com.gugas749.abysscore.Constants;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;

/**
 * The built-in 3D effects (ids {@code abysscore:<name>}). Parameter meaning per type, see {@link VfxSpec}:
 * pos / dir / scale / extra / colors / duration / follow. Mods add their own with
 * {@code AbyssVfxClient.register(id, factory)} and play them with {@code AbyssVfx.of(id)}.
 */
public enum VfxType {
    /** Expanding ground ring + rising wall + flash + sparks. scale = max radius. */
    SHOCKWAVE,
    /** Energy-field sphere (hemisphere with {@link AbyssVfx#HALF}). scale = radius; may follow an entity. */
    DOME,
    /** Column of light from pos upward. scale = height, extra = radius. */
    PILLAR,
    /** Travelling energy beam from pos to dir (absolute target point). extra = width. */
    BEAM,
    /** Crescent blade sweep around pos facing dir. scale = radius, extra = sweep degrees. {@link AbyssVfx#VERTICAL} = upright. */
    SLASH,
    /** Twin ribbons spiralling up around pos / follow. scale = height. */
    HELIX,
    /** Rotating rune circle on the ground. scale = radius, extra = star points. */
    SIGIL,
    /** Pair of feathered wings attached to follow. {@link AbyssVfx#VOID} = membranous bat wings. */
    WINGS,
    /** Rift vortex: spiral arms, lensing rings and a black core. scale = radius. */
    VORTEX,
    /** Impact: flash, star rays, expanding shell and sparks. scale = size. */
    BURST,
    /** Forked lightning from pos to dir (absolute). */
    BOLT,
    /** Shadow tendrils erupting from the ground at pos. scale = height, extra = count. */
    TENDRILS,
    /** Glowing ribbon trailing behind follow. scale = width. */
    TRAIL,
    /** Rotating reticle floating above follow. */
    MARK,
    /** Spray of glowing streaks. scale = count multiplier, dir = bias velocity. */
    SPARKS,
    /** Vertical portal slit at pos facing dir. scale = height. {@link AbyssVfx#SUSTAIN} keeps it open. */
    RIFT,
    /** Lingering ground ring + rising wisps around follow. scale = radius. {@link AbyssVfx#VOID} = smoke. */
    AURA,
    /**
     * A crescent of energy flying from pos along dir (a direction) for scale blocks, with afterimages.
     * extra = crescent radius. {@link AbyssVfx#VERTICAL} stands it upright, {@link AbyssVfx#REVERSE} leans it the other way.
     */
    CRESCENT;

    private final ResourceLocation id = Constants.asResource(name().toLowerCase(Locale.ROOT));

    public ResourceLocation id() { return id; }

    /** The built-in type with this id, or null. */
    public static VfxType byId(ResourceLocation id) {
        for (VfxType t : values()) if (t.id.equals(id)) return t;
        return null;
    }
}
