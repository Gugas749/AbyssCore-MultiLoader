package com.gugas749.abysscore.api.cinematic;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class AbyssCinematic {
    public enum TextAnchor {
        TOP, TITLE, CENTER, SUBTITLE
    }

    public enum CameraMode {
        FIRST_PERSON, THIRD_PERSON_BACK, THIRD_PERSON_FRONT
    }



    // Elements

    public interface Element {
        int kind();

        void write(FriendlyByteBuf buf);
    }

    // size = fraction of the screen height per bar (0.12 = cinema)
    public record Letterbox(Keyframes size) implements Element {
        public int kind() {
            return 0;
        }

        public void write(FriendlyByteBuf buf) {
            size.write(buf);
        }
    }

    public record Fill(int rgb, Keyframes alpha) implements Element {
        public int kind() {
            return 1;
        }

        public void write(FriendlyByteBuf buf) {
            buf.writeInt(rgb);
            alpha.write(buf);
        }
    }

    // size = fade width as a fraction of the screen height
    public record Vignette(int rgb, float size, Keyframes alpha) implements Element {
        public int kind() {
            return 2;
        }

        public void write(FriendlyByteBuf buf) {
            buf.writeInt(rgb);
            buf.writeFloat(size);
            alpha.write(buf);
        }
    }

    // Fades over fade ticks at each end, rise = pixels it starts lower
    public record Text(CinematicText text, TextAnchor anchor, int rgb, float scale, boolean shadow,
                       int from, int to, int fade, float rise) implements Element {
        public int kind() {
            return 3;
        }

        public void write(FriendlyByteBuf buf) {
            text.write(buf);
            buf.writeEnum(anchor);
            buf.writeInt(rgb);
            buf.writeFloat(scale);
            buf.writeBoolean(shadow);
            buf.writeVarInt(from);
            buf.writeVarInt(to);
            buf.writeVarInt(fade);
            buf.writeFloat(rise);
        }
    }

    public record HideHud(int from, int to) implements Element {
        public int kind() {
            return 4;
        }

        public void write(FriendlyByteBuf buf) {
            buf.writeVarInt(from);
            buf.writeVarInt(to);
        }
    }

    public record Camera(CameraMode mode, int from, int to) implements Element {
        public int kind() {
            return 5;
        }

        public void write(FriendlyByteBuf buf) {
            buf.writeEnum(mode);
            buf.writeVarInt(from);
            buf.writeVarInt(to);
        }
    }

    // yaw 0 = behind, 180 = in front; pitch > 0 looks down; weight 0-1; null yaw / pitch keeps the view
    public record Orbit(Keyframes yaw, Keyframes pitch, Keyframes distance, Keyframes weight) implements Element {
        public int kind() {
            return 6;
        }

        public void write(FriendlyByteBuf buf) {
            Keyframes.writeOptional(buf, yaw);
            Keyframes.writeOptional(buf, pitch);
            distance.write(buf);
            weight.write(buf);
        }
    }

    // amplitude in degrees; speed 1 = nervous tremble, 0.3 = slow sway
    public record Shake(Keyframes amplitude, float speed) implements Element {
        public int kind() {
            return 7;
        }

        public void write(FriendlyByteBuf buf) {
            amplitude.write(buf);
            buf.writeFloat(speed);
        }
    }

    // 0.9 = zoom in, 1.15 = punch out
    public record Fov(Keyframes multiplier) implements Element {
        public int kind() {
            return 8;
        }

        public void write(FriendlyByteBuf buf) {
            multiplier.write(buf);
        }
    }

    public record LockView(int from, int to) implements Element {
        public int kind() {
            return 9;
        }

        public void write(FriendlyByteBuf buf) {
            buf.writeVarInt(from);
            buf.writeVarInt(to);
        }
    }

    public record FullBright(int from, int to) implements Element {
        public int kind() {
            return 10;
        }

        public void write(FriendlyByteBuf buf) {
            buf.writeVarInt(from);
            buf.writeVarInt(to);
        }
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
            case 6:  return new Orbit(Keyframes.readOptional(buf), Keyframes.readOptional(buf),
                    Keyframes.read(buf), Keyframes.read(buf));
            case 7:  return new Shake(Keyframes.read(buf), buf.readFloat());
            case 8:  return new Fov(Keyframes.read(buf));
            case 9:  return new LockView(buf.readVarInt(), buf.readVarInt());
            case 10: return new FullBright(buf.readVarInt(), buf.readVarInt());
            default: throw new IllegalArgumentException("Unknown cinematic element " + kind);
        }
    }



    // The cinematic

    private final String id;
    private final int duration;
    private final int focus;
    private final List<Element> elements;
    /** null = automatic (see isCutscene) */
    private final Boolean freeze, protect;

    private AbyssCinematic(String id, int duration, int focus, List<Element> elements, Boolean freeze, Boolean protect) {
        this.id = id;
        this.duration = Math.max(1, duration);
        this.focus = focus;
        this.elements = Collections.unmodifiableList(elements);
        this.freeze = freeze;
        this.protect = protect;
    }

    /** Playing the same id again restarts it */
    public static Builder builder(String id, int durationTicks) {
        return new Builder(id, durationTicks);
    }

    public String id() {
        return id;
    }

    public int duration() {
        return duration;
    }

    /** Entity id of the focus, or -1 */
    public int focus() {
        return focus;
    }

    public List<Element> elements() {
        return elements;
    }

    /** True if it takes over the screen or camera (letterbox, hidden HUD, orbit...) */
    public boolean isCutscene() {
        for (Element e : elements) {
            if (e instanceof Letterbox || e instanceof HideHud || e instanceof Camera || e instanceof Orbit
                    || e instanceof LockView) {
                return true;
            }
        }
        return false;
    }

    /** Movement keys ignored and knockback cancelled. Default: isCutscene() */
    public boolean freezes() {
        return freeze != null ? freeze : isCutscene();
    }

    /** Viewers take no damage or knockback while it plays (server side). Default: isCutscene() */
    public boolean protects() {
        return protect != null ? protect : isCutscene();
    }

    /** The same cinematic around another entity (e.g. one template for many players) */
    public AbyssCinematic withFocus(Entity entity) {
        return new AbyssCinematic(id, duration, entity == null ? -1 : entity.getId(), new ArrayList<>(elements), freeze, protect);
    }

    private static int tri(Boolean b) {
        if (b == null) {
            return 0;
        }
        return b ? 1 : 2;
    }

    private static Boolean tri(int v) {
        if (v == 1) {
            return Boolean.TRUE;
        }
        if (v == 2) {
            return Boolean.FALSE;
        }
        return null;
    }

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
        for (int i = 0; i < n; i++) {
            list.add(readElement(buf.readByte() & 0xFF, buf));
        }
        return new AbyssCinematic(id, duration, focus, list, freeze, protect);
    }



    // Builder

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

        /** The player the camera moves around (and who may be drawn full-bright) */
        public Builder focus(Entity entity) {
            this.focus = entity.getId();
            return this;
        }

        public Builder add(Element element) {
            elements.add(element);
            return this;
        }

        /** Whether viewers are frozen in place while it plays (default: only for cutscenes, see isCutscene) */
        public Builder freeze(boolean freeze) {
            this.freeze = freeze;
            return this;
        }

        /** Immune to damage and knockback, except the void and /kill (default: only for cutscenes) */
        public Builder protect(boolean protect) {
            this.protect = protect;
            return this;
        }

        public Builder letterbox(Keyframes size) {
            return add(new Letterbox(size));
        }

        public Builder fill(int rgb, Keyframes alpha) {
            return add(new Fill(rgb & 0xFFFFFF, alpha));
        }

        /** A short full-screen flash, at = the tick it starts */
        public Builder flash(int rgb, int at, float strength, int decay) {
            return fill(rgb, Keyframes.pulse(at, strength, 1, decay));
        }

        public Builder vignette(int rgb, float size, Keyframes alpha) {
            return add(new Vignette(rgb & 0xFFFFFF, size, alpha));
        }

        public Builder text(CinematicText text, TextAnchor anchor, int rgb, float scale, int from, int to, int fade) {
            return add(new Text(text, anchor, rgb & 0xFFFFFF, scale, true, from, to, fade, 0));
        }

        /** A title that rises into place (rise px) while fading in */
        public Builder title(CinematicText text, int rgb, float scale, int from, int to, int fade, float rise) {
            return add(new Text(text, TextAnchor.TITLE, rgb & 0xFFFFFF, scale, true, from, to, fade, rise));
        }

        public Builder hideHud(int from, int to) {
            return add(new HideHud(from, to));
        }

        public Builder camera(CameraMode mode, int from, int to) {
            return add(new Camera(mode, from, to));
        }

        public Builder orbit(Keyframes yaw, Keyframes pitch, Keyframes distance, Keyframes weight) {
            return add(new Orbit(yaw, pitch, distance, weight));
        }

        /** Pulls the third-person camera back (or in) without turning it */
        public Builder pullBack(Keyframes distance, Keyframes weight) {
            return add(new Orbit(null, null, distance, weight));
        }

        public Builder shake(Keyframes amplitude, float speed) {
            return add(new Shake(amplitude, speed));
        }

        public Builder fov(Keyframes multiplier) {
            return add(new Fov(multiplier));
        }

        public Builder lockView(int from, int to) {
            return add(new LockView(from, to));
        }

        public Builder fullBright(int from, int to) {
            return add(new FullBright(from, to));
        }

        public AbyssCinematic build() {
            return new AbyssCinematic(id, duration, focus, new ArrayList<>(elements), freeze, protect);
        }
    }
}
