package com.gugas749.abysscore.api.vfx.client;

import com.gugas749.abysscore.Constants;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;

public final class VfxShaders {
    public static final ResourceLocation BAND  = Constants.asResource("abyss_band");
    public static final ResourceLocation FIELD = Constants.asResource("abyss_field");
    public static final ResourceLocation VOID  = Constants.asResource("abyss_void");
    /** Not vanilla position_color: on 1.20.1 a core shader applies its JSON blend */
    public static final ResourceLocation GLOW  = Constants.asResource("abyss_glow");

    public static ShaderInstance band;
    public static ShaderInstance field;
    public static ShaderInstance voidMatter;
    public static ShaderInstance glow;



    private VfxShaders() {
    }

    public static boolean ready() {
        return band != null && field != null && voidMatter != null && glow != null;
    }
}
