package com.gugas749.abysscore.api.sky.client;

import com.gugas749.abysscore.api.network.AbyssPacketContext;
import com.gugas749.abysscore.api.sky.AbyssSkySpec;
import com.gugas749.abysscore.api.sky.SkyPacket;
import com.gugas749.abysscore.api.vfx.client.VfxShaders;
import com.gugas749.abysscore.platform.ClientServices;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Objects;

// Layers, top first: preview, personal, dimension
public final class AbyssSkyClient {
    private static AbyssSkySpec world, personal, preview;
    private static int personalTicks;   // remaining; -1 = until cleared

    /** Crossfade from from to to; blend 0 -> 1. Either may be null (= vanilla) */
    private static AbyssSkySpec from, to;
    private static float blend = 1f, prevBlend = 1f, step = 1f;

    private static Object stars, brightStars;



    private AbyssSkyClient() {
    }



    // Layers

    public static void handle(SkyPacket packet, AbyssPacketContext ctx) {
        ctx.enqueueWork(() -> {
            if (packet.personal()) {
                personal = packet.spec();
                if (packet.spec() == null) {
                    personalTicks = 0;
                } else {
                    personalTicks = packet.durationTicks() > 0 ? packet.durationTicks() : -1;
                }
            } else {
                world = packet.spec();
            }
            retarget(false);
        });
    }

    /** Shows spec on this client only, immediately (live preview); null ends the preview */
    public static void setPreview(AbyssSkySpec spec) {
        boolean instant = preview != null && spec != null;
        preview = spec;
        retarget(instant);
    }

    public static AbyssSkySpec preview() {
        return preview;
    }

    /** The sky being faded to (preview, else personal, else dimension), or null */
    public static AbyssSkySpec current() {
        return to;
    }

    public static AbyssSkySpec worldSky() {
        return world;
    }

    public static AbyssSkySpec personalSky() {
        return personal;
    }

    private static void retarget(boolean instant) {
        AbyssSkySpec target = world;
        if (preview != null) {
            target = preview;
        } else if (personal != null) {
            target = personal;
        }
        if (Objects.equals(target, to)) {
            return;
        }
        if (blend < 0.5f && !instant) {
            // mid-fade: start from the closer end
            to = from;
        }
        from = to;
        to = target;
        int fade = 0;
        if (target != null) {
            fade = target.fadeTicks();
        } else if (from != null) {
            fade = from.fadeTicks();
        }
        step = instant || fade <= 0 ? 1f : 1f / fade;
        blend = prevBlend = instant ? 1f : 0f;
    }

    public static void onLoggingOut() {
        world = personal = preview = null;
        from = to = null;
        blend = prevBlend = 1f;
        personalTicks = 0;
    }



    // Tick

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) {
            return;
        }
        if (personal != null && personalTicks > 0 && --personalTicks == 0) {
            personal = null;
            retarget(false);
        }
        prevBlend = blend;
        if (blend < 1f) {
            blend = Math.min(1f, blend + step);
        }
        if (blend >= 1f && from != null) {
            from = null;
        }
    }

    private static float blend(float pt) {
        float b = Mth.lerp(pt, prevBlend, blend);
        return b * b * (3 - 2 * b);
    }

    private static boolean applies(ClientLevel level) {
        return (from != null || to != null) && level.effects().skyType() == DimensionSpecialEffects.SkyType.NORMAL;
    }



    // Colours (ClientLevelSkyMixin + fog hooks)

    private static Vec3 rgb(int c) {
        return new Vec3((c >> 16 & 0xFF) / 255.0, (c >> 8 & 0xFF) / 255.0, (c & 0xFF) / 255.0);
    }

    /** color at the brightness of the vanilla colour c, so day stays bright and night dark */
    private static Vec3 tinted(Vec3 c, Vec3 color, double floor) {
        double lum = 0.299 * c.x + 0.587 * c.y + 0.114 * c.z;
        return color.scale(floor + 0.95 * lum);
    }

    private static Vec3 layer(AbyssSkySpec s, Vec3 c, int color, double floor, double amount) {
        if (s == null) {
            return c;
        }
        Vec3 col = rgb(color);
        Vec3 target = s.keepBrightness() ? tinted(c, col, floor) : col;
        return c.lerp(target, amount * s.strength());
    }

    private static Vec3 skyOf(AbyssSkySpec s, Vec3 c) {
        return s == null ? c : layer(s, c, s.sky(), 0.12, 1.0);
    }

    private static Vec3 cloudsOf(AbyssSkySpec s, Vec3 c) {
        if (s == null) {
            return c;
        }
        boolean auto = s.clouds() == AbyssSkySpec.AUTO;
        return layer(s, c, auto ? s.sky() : s.clouds(), 0, auto ? 0.6 : 0.85);
    }

    private static Vec3 fogOf(AbyssSkySpec s, Vec3 c) {
        if (s == null) {
            return c;
        }
        boolean auto = s.fog() == AbyssSkySpec.AUTO;
        return layer(s, c, auto ? s.sky() : s.fog(), 0.12, auto ? 0.85 : 0.9);
    }

    private static Vec3 cross(Vec3 a, Vec3 b, float pt) {
        float k = blend(pt);
        return k >= 1f ? b : a.lerp(b, k);
    }

    public static Vec3 sky(ClientLevel level, Vec3 c, float pt) {
        if (!applies(level)) {
            return c;
        }
        return cross(skyOf(from, c), skyOf(to, c), pt);
    }

    public static Vec3 clouds(ClientLevel level, Vec3 c, float pt) {
        if (!applies(level)) {
            return c;
        }
        return cross(cloudsOf(from, c), cloudsOf(to, c), pt);
    }

    public static float stars(ClientLevel level, float v, float pt) {
        if (!applies(level)) {
            return v;
        }
        float a = from == null ? v : Math.max(v, from.stars());
        float b = to == null ? v : Math.max(v, to.stars());
        return Mth.lerp(blend(pt), a, b);
    }

    /** Loader hook: horizon {r, g, b}, or null when unchanged */
    public static float[] fogColor(Camera camera, float r, float g, float b, float pt) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !applies(level) || camera.getFluidInCamera() != FogType.NONE || skyBlocked(camera)) {
            return null;
        }
        Vec3 c = new Vec3(r, g, b);
        Vec3 out = cross(fogOf(from, c), fogOf(to, c), pt);
        return new float[]{(float) out.x, (float) out.y, (float) out.z};
    }

    private static boolean skyBlocked(Camera camera) {
        return camera.getEntity() instanceof LivingEntity e
                && (e.hasEffect(MobEffects.BLINDNESS) || e.hasEffect(MobEffects.DARKNESS));
    }



    // Star field (loader AFTER_SKY stage)

    private static final int[] STAR_TINTS = {0xFFFFFF, 0xFFFFFF, 0xDCE6FF, 0xC9D6FF, 0xFFF1D6, 0xE4D6FF, 0xCDB8FF};

    /** Extra star field over the vanilla one. view = the camera rotation, no translation */
    public static void renderStars(Camera camera, Matrix4f view, Matrix4f projection, float pt) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || !applies(level)) {
            return;
        }
        float k = blend(pt);
        float field = Mth.lerp(k, from == null ? 0 : from.starField(), to == null ? 0 : to.starField());
        float alpha = field * (1f - level.getRainLevel(pt));
        if (alpha <= 0.001f || camera.getFluidInCamera() != FogType.NONE || skyBlocked(camera)) {
            return;
        }
        ShaderInstance shader = VfxShaders.glow != null ? VfxShaders.glow : GameRenderer.getPositionColorShader();
        if (shader == null) {
            return;
        }
        if (stars == null) {
            build();
        }

        Matrix4f mv = new Matrix4f(view)
                .rotateY((float) Math.toRadians(-90))
                .rotateX((float) Math.toRadians(level.getTimeOfDay(pt) * 360f));

        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        FogRenderer.setupNoFog();

        RenderSystem.setShaderColor(1f, 1f, 1f, alpha);
        ClientServices.RENDER.drawStatic(stars, mv, projection, shader);
        float twinkle = 0.75f + 0.25f * Mth.sin((level.getGameTime() + pt) * 0.05f);   // the bright ones twinkle
        RenderSystem.setShaderColor(1f, 1f, 1f, alpha * twinkle);
        ClientServices.RENDER.drawStatic(brightStars, mv, projection, shader);

        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
    }

    private static void build() {
        RandomSource rand = RandomSource.create(4471L);
        stars = upload(rand, 4200, 0.09f, 0.14f, 0.35f, 0.9f);
        brightStars = upload(rand, 260, 0.2f, 0.3f, 0.8f, 1f);
    }

    private static Object upload(RandomSource rand, int count, float minSize, float maxSize, float minAlpha, float maxAlpha) {
        float[] xyz = new float[count * 4 * 3];
        float[] rgba = new float[count * 4 * 4];
        int made = 0;
        float[][] corners = {{1, -1}, {1, 1}, {-1, 1}, {-1, -1}};
        while (made < count) {
            float x = rand.nextFloat() * 2 - 1, y = rand.nextFloat() * 2 - 1, z = rand.nextFloat() * 2 - 1;
            float len = x * x + y * y + z * z;
            if (len <= 0.01f || len >= 1f) {
                continue;
            }
            Vector3f at = new Vector3f(x, y, z).normalize(100f);
            float size = Mth.lerp(rand.nextFloat(), minSize, maxSize);
            Quaternionf q = new Quaternionf().rotateTo(new Vector3f(0, 0, -1), at).rotateZ(rand.nextFloat() * Mth.TWO_PI);
            int tint = STAR_TINTS[rand.nextInt(STAR_TINTS.length)];
            float a = Mth.lerp(rand.nextFloat(), minAlpha, maxAlpha);
            for (int c = 0; c < 4; c++) {
                Vector3f p = new Vector3f(at).add(new Vector3f(size * corners[c][0], size * corners[c][1], 0).rotate(q));
                int v = made * 4 + c;
                xyz[v * 3] = p.x;
                xyz[v * 3 + 1] = p.y;
                xyz[v * 3 + 2] = p.z;
                rgba[v * 4] = (tint >> 16 & 0xFF) / 255f;
                rgba[v * 4 + 1] = (tint >> 8 & 0xFF) / 255f;
                rgba[v * 4 + 2] = (tint & 0xFF) / 255f;
                rgba[v * 4 + 3] = a;
            }
            made++;
        }
        return ClientServices.RENDER.uploadStatic(xyz, rgba);
    }
}
