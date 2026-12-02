package com.gugas749.abysscore.api.cinematic;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A cinematic: a timeline of screen layers (letterbox, fills, vignettes, text, hidden HUD) and camera moves
 * (camera mode, orbit / pull-back, shake, FOV, locked view, full-bright focus). Times are ticks since it
 * started. Plain data: build it on the server, send it with {@link AbyssCinematics}, or play it on the client
 * with {@code AbyssCinematicsClient.play}.
 *
 * Screen layers, shake and FOV show for every player it is sent to. Camera mode, orbit and locked view only
 * apply to the {@code focus} player (the camera moves around them); full-bright draws the focus entity lit.
 *
 * While it plays, a cutscene (one with a letterbox, hidden HUD, camera mode, orbit or locked view) also
 * {@linkplain #freezes() freezes} every viewer (no walking, jumping or sneaking, no knockback) and
 * {@linkplain #protects() protects} them (no damage, no knockback). Pure effects (shake, fills, glow) do neither.
 * Override with {@link Builder#freeze} / {@link Builder#protect}.
 *
 *   AbyssCinematic c = AbyssCinematic.builder("mymod:intro", 160)
 *       .focus(player)
 *       .letterbox(Keyframes.window(0, 160, 12, 20, 0.12f))
 *       .vignette(0x000000, 0.33f, Keyframes.window(0, 160, 12, 20, 0.85f))
 *       .text(CinematicText.literal("Welcome."), TextAnchor.SUBTITLE, 0xE4DAFF, 1.6f, 20, 100, 6)
 *       .hideHud(4, 150)
 *       .orbit(Keyframes.start(180).to(140, 360, Ease.IN_OUT).build(), Keyframes.of(15),
 *              Keyframes.of(6), Keyframes.window(0, 160, 18, 22, 1))
 *       .build();
 *   AbyssCinematics.play(player, c);
 */
public final class AbyssCinematic {

    /** Where a {@link Text} sits on screen. SUBTITLE is centred in the bottom letterbox bar. */
    public enum TextAnchor { TOP, TITLE, CENTER, SUBTITLE }

    /** Camera view forced on the focus player. */
    public enum CameraMode { FIRST_PERSON, THIRD_PERSON_BACK, THIRD_PERSON_FRONT }

    // -- Elements -------------------------------------------------------------

    /** One part of the timeline. */
    public interface Element {
        int kind();
        void write(FriendlyByteBuf buf);
    }

    /** Black bars at the top and bottom; size = fraction of the screen height per bar (0.12 = cinema). */
    public record Letterbox(Keyframes size) implements Element {
        public int kind() { return 0; }
        public void write(FriendlyByteBuf buf) { size.write(buf); }
    }

    /** The whole screen tinted {@code rgb} at {@code alpha} (darken, colour wash, flash). */
    public record Fill(int rgb, Keyframes alpha) implements Element {
        public int kind() { return 1; }
        public void write(FriendlyByteBuf buf) { buf.writeInt(rgb); alpha.write(buf); }
    }

    /** Edges darkened towards {@code rgb}; size = width of the fade as a fraction of the screen height. */
    public record Vignette(int rgb, float size, Keyframes alpha) implements Element {
        public int kind() { return 2; }
        public void write(FriendlyByteBuf buf) { buf.writeInt(rgb); buf.writeFloat(size); alpha.write(buf); }
    }

    /**
     * Text between {@code from} and {@code to}, fading over {@code fade} ticks at each end. {@code rise} pixels:
     * it starts that much lower (and a little bigger) and settles into place - the "title reveal".
     */
    public record Text(CinematicText text, TextAnchor anchor, int rgb, float scale, boolean shadow,
                       int from, int to, int fade, float rise) implements Element {
        public int kind() { return 3; }
        public void write(FriendlyByteBuf buf) {
            text.write(buf); buf.writeEnum(anchor); buf.writeInt(rgb); buf.writeFloat(scale); buf.writeBoolean(shadow);
            buf.writeVarInt(from); buf.writeVarInt(to); buf.writeVarInt(fade); buf.writeFloat(rise);
        }
    }

    /** Hides the HUD (chat stays) between the two ticks. */
    public record HideHud(int from, int to) implements Element {
        public int kind() { return 4; }
        public void write(FriendlyByteBuf buf) { buf.writeVarInt(from); buf.writeVarInt(to); }
    }

    /** Forces the focus player's camera view between the two ticks; their own view comes back after. */
    public record Camera(CameraMode mode, int from, int to) implements Element {
        public int kind() { return 5; }
        public void write(FriendlyByteBuf buf) { buf.writeEnum(mode); buf.writeVarInt(from); buf.writeVarInt(to); }
    }

    /**
     * Third-person camera around the focus player. {@code yaw} = degrees around them relative to the way they
     * faced when it started (0 = behind, 180 = in front, facing them), {@code pitch} = degrees (positive looks
     * down), {@code distance} = blocks, {@code weight} = 0..1 blend with their own view. A null yaw/pitch keeps
     * the camera's own angles (a pure pull-back). Switches to third person while the weight is above 0.
     */
    public record Orbit(Keyframes yaw, Keyframes pitch, Keyframes distance, Keyframes weight) implements Element {
        public int kind() { return 6; }
        public void write(FriendlyByteBuf buf) {
            Keyframes.writeOptional(buf, yaw); Keyframes.writeOptional(buf, pitch);
            distance.write(buf); weight.write(buf);
        }
    }

    /** Camera tremor; amplitude in degrees, speed 1 = a nervous tremble, 0.3 = a slow sway. */
    public record Shake(Keyframes amplitude, float speed) implements Element {
        public int kind() { return 7; }
        public void write(FriendlyByteBuf buf) { amplitude.write(buf); buf.writeFloat(speed); }
    }

    /** Field of view multiplier (0.9 = zoom in, 1.15 = punch out). */
    public record Fov(Keyframes multiplier) implements Element {
        public int kind() { return 8; }
        public void write(FriendlyByteBuf buf) { multiplier.write(buf); }
    }

    /** Holds the focus player's view direction (the mouse doesn't turn them) and neutral speed-FOV. */
    public record LockView(int from, int to) implements Element {
        public int kind() { return 9; }
        public void write(FriendlyByteBuf buf) { buf.writeVarInt(from); buf.writeVarInt(to); }
    }

    /** Draws the focus player full-bright (lit by their own energy) for everyone who got the cinematic. */
    public record FullBright(int from, int to) implements Element {
        public int kind() { return 10; }
        public void write(FriendlyByteBuf buf) { buf.writeVarInt(from); buf.writeVarInt(to); }
    }

    private static Element readElement(int kind, FriendlyByteBuf buf) {
        switch (kind) {
            case 0:  return new Letterbox(Keyframes.read(buf));
            case 1:  return new Fill(buf.readInt(), Keyframes.read(buf));
            case 2:  return new Vignette(buf.readInt(), buf.readFloat(), Keyframes.read(buf));
            case 3:  return new Text(CinematicText.read(buf), buf.readEnum(TextAnchor.class), buf.readInt(), buf.readFloat(),
                    buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readFloat());
            case 4:  return new HideHud(buf.readVarInt(), buf.readVarInt());
            case 5:  return new Camera(buf.readEnum(CameraMode.class), buf.readVarInt(), buf.readVarInt());
            case 6:  return new Orbit(Keyframes.readOptional(buf), Keyframes.readOptional(buf), Keyframes.read(buf), Keyframes.read(buf));
            case 7:  return new Shake(Keyframes.read(buf), buf.readFloat());
            case 8:  return new Fov(Keyframes.read(buf));
            case 9:  return new LockView(buf.readVarInt(), buf.readVarInt());
            case 10: return new FullBright(buf.readVarInt(), buf.readVarInt());
            default: throw new IllegalArgumentException("Unknown cinematic element " + kind);
        }
    }

    // -- The cinematic --------------------------------------------------------

    private final String id;
    private final int duration;
    private final int focus;
    private final List<Element> elements;
    /** null = automatic ({@link #isCutscene()}). */
    private final Boolean freeze, protect;

    private AbyssCinematic(String id, int duration, int focus, List<Element> elements, Boolean freeze, Boolean protect) {
        this.id = id;
        this.duration = Math.max(1, duration);
        this.focus = focus;
        this.elements = Collections.unmodifiableList(elements);
        this.freeze = freeze;
        this.protect = protect;
    }

    /** @param id identifies it (playing the same id again restarts it; stop by id). */
    public static Builder builder(String id, int durationTicks) { return new Builder(id, durationTicks); }

    public String id() { return id; }
    public int duration() { return duration; }
    /** Entity id of the focus, or -1. */
    public int focus() { return focus; }
    public List<Element> elements() { return elements; }

    /** True if it takes over the screen or camera: a letterbox, hidden HUD, camera mode, orbit or locked view. */
    public boolean isCutscene() {
        for (Element e : elements) {
            if (e instanceof Letterbox || e instanceof HideHud || e instanceof Camera || e instanceof Orbit
                    || e instanceof LockView) return true;
        }
        return false;
    }

    /** Viewers can't move while it plays (movement keys ignored, knockback cancelled). Default: {@link #isCutscene()}. */
    public boolean freezes() { return freeze != null ? freeze : isCutscene(); }

    /** Viewers take no damage or knockback while it plays (server side). Default: {@link #isCutscene()}. */
    public boolean protects() { return protect != null ? protect : isCutscene(); }

    /** The same cinematic around another entity (e.g. one template for many players). */
    public AbyssCinematic withFocus(Entity entity) {
        return new AbyssCinematic(id, duration, entity == null ? -1 : entity.getId(), new ArrayList<>(elements), freeze, protect);
    }

    private static int tri(Boolean b) { return b == null ? 0 : b ? 1 : 2; }

    private static Boolean tri(int v) { return v == 1 ? Boolean.TRUE : v == 2 ? Boolean.FALSE : null; }

    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(id);
        buf.writeVarInt(duration);
        buf.writeVarInt(focus + 1);
        buf.writeByte(tri(freeze));
        buf.writeByte(tri(protect));
        buf.writeVarInt(elements.size());
        for (Element e : elements) {
            buf.writeByte(e.kind());
            e.write(buf);
        }
    }

    public static AbyssCinematic read(FriendlyByteBuf buf) {
        String id = buf.readUtf();
        int duration = buf.readVarInt();
        int focus = buf.readVarInt() - 1;
        Boolean freeze = tri(buf.readByte());
        Boolean protect = tri(buf.readByte());
        int n = Math.min(buf.readVarInt(), 256);
        List<Element> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) list.add(readElement(buf.readByte() & 0xFF, buf));
        return new AbyssCinematic(id, duration, focus, list, freeze, protect);
    }

    // -- Builder --------------------------------------------------------------

    public static final class Builder {
        private final String id;
        private final int duration;
        private int focus = -1;
        private final List<Element> elements = new ArrayList<>();
        private Boolean freeze, protect;

        private Builder(String id, int duration) {
            this.id = id;
            this.duration = duration;
        }

        /** The player the camera moves around (and who may be drawn full-bright). */
        public Builder focus(Entity entity) { this.focus = entity.getId(); return this; }

        public Builder add(Element element) { elements.add(element); return this; }

        /** Whether viewers are frozen in place while it plays (default: only for cutscenes, see {@link #isCutscene}). */
        public Builder freeze(boolean freeze) { this.freeze = freeze; return this; }

        /**
         * Whether viewers are immune to damage and knockback while it plays (default: only for cutscenes). Turn it
         * off when the cinematic itself is meant to hurt them, e.g. an explosion that goes off mid-cinematic.
         * Damage that bypasses invulnerability (the void, /kill) always goes through.
         */
        public Builder protect(boolean protect) { this.protect = protect; return this; }

        public Builder letterbox(Keyframes size) { return add(new Letterbox(size)); }

        public Builder fill(int rgb, Keyframes alpha) { return add(new Fill(rgb & 0xFFFFFF, alpha)); }

        /** A short full-screen flash at {@code at}. */
        public Builder flash(int rgb, int at, float strength, int decay) { return fill(rgb, Keyframes.pulse(at, strength, 1, decay)); }

        public Builder vignette(int rgb, float size, Keyframes alpha) { return add(new Vignette(rgb & 0xFFFFFF, size, alpha)); }

        public Builder text(CinematicText text, TextAnchor anchor, int rgb, float scale, int from, int to, int fade) {
            return add(new Text(text, anchor, rgb & 0xFFFFFF, scale, true, from, to, fade, 0));
        }

        /** A title that rises into place ({@code rise} px) while fading in. */
        public Builder title(CinematicText text, int rgb, float scale, int from, int to, int fade, float rise) {
            return add(new Text(text, TextAnchor.TITLE, rgb & 0xFFFFFF, scale, true, from, to, fade, rise));
        }

        public Builder hideHud(int from, int to) { return add(new HideHud(from, to)); }

        public Builder camera(CameraMode mode, int from, int to) { return add(new Camera(mode, from, to)); }

        public Builder orbit(Keyframes yaw, Keyframes pitch, Keyframes distance, Keyframes weight) {
            return add(new Orbit(yaw, pitch, distance, weight));
        }

        /** Pulls the third-person camera back (or in) without turning it. */
        public Builder pullBack(Keyframes distance, Keyframes weight) { return add(new Orbit(null, null, distance, weight)); }

        public Builder shake(Keyframes amplitude, float speed) { return add(new Shake(amplitude, speed)); }

        public Builder fov(Keyframes multiplier) { return add(new Fov(multiplier)); }

        public Builder lockView(int from, int to) { return add(new LockView(from, to)); }

        public Builder fullBright(int from, int to) { return add(new FullBright(from, to)); }

        public AbyssCinematic build() { return new AbyssCinematic(id, duration, focus, new ArrayList<>(elements), freeze, protect); }
    }
}
