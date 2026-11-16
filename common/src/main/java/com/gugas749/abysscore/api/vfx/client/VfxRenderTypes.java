package com.gugas749.abysscore.api.vfx.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;

import java.util.List;

/**
 * CLIENT. Render types of the VFX engine. All depth-tested (effects sit behind terrain), none write depth
 * (overlapping effects blend instead of clipping each other).
 *
 *  BAND  - additive plasma ribbons       (abysscore:abyss_band)
 *  FIELD - additive energy membranes     (abysscore:abyss_field)
 *  GLOW  - additive vertex-colour glows  (abysscore:abyss_glow)
 *  VOID  - sorted translucent dark matter (abysscore:abyss_void)
 *
 * A RenderType subclass so the protected render states are reachable on both versions without access
 * transformers (RenderType.create is private on 1.21.1).
 */
public final class VfxRenderTypes extends RenderType {

    private static final int BUFFER = 1 << 18;

    public static final RenderType BAND  = make("band",  new ShaderStateShard(() -> VfxShaders.band), LIGHTNING_TRANSPARENCY,
            DefaultVertexFormat.POSITION_TEX_COLOR, false, LEQUAL_DEPTH_TEST, PARTICLES_TARGET);
    public static final RenderType FIELD = make("field", new ShaderStateShard(() -> VfxShaders.field), LIGHTNING_TRANSPARENCY,
            DefaultVertexFormat.POSITION_TEX_COLOR, false, LEQUAL_DEPTH_TEST, PARTICLES_TARGET);
    public static final RenderType GLOW  = make("glow",  new ShaderStateShard(() -> VfxShaders.glow), LIGHTNING_TRANSPARENCY,
            DefaultVertexFormat.POSITION_COLOR, false, LEQUAL_DEPTH_TEST, PARTICLES_TARGET);
    public static final RenderType VOID  = make("void",  new ShaderStateShard(() -> VfxShaders.voidMatter), TRANSLUCENT_TRANSPARENCY,
            DefaultVertexFormat.POSITION_TEX_COLOR, true, LEQUAL_DEPTH_TEST, PARTICLES_TARGET);

    /** Draw order: dark matter first, the additive layers glow on top of it. */
    public static final List<RenderType> ORDER = List.of(VOID, FIELD, BAND, GLOW);

    private VfxRenderTypes(String name, VertexFormat format, boolean sort, List<RenderStateShard> states) {
        super(name, format, VertexFormat.Mode.QUADS, BUFFER, false, sort,
                () -> states.forEach(RenderStateShard::setupRenderState),
                () -> states.forEach(RenderStateShard::clearRenderState));
    }

    private static RenderType make(String name, ShaderStateShard shader, TransparencyStateShard transparency,
                                   VertexFormat format, boolean sort, DepthTestStateShard depth, OutputStateShard output) {
        return new VfxRenderTypes("abysscore_vfx_" + name, format, sort,
                List.of(shader, transparency, NO_CULL, depth, COLOR_WRITE, NO_LIGHTMAP, output));
    }
}
