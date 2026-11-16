package com.gugas749.abysscore.api.gui.hud;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * CLIENT. One option in a HUD element's settings popup. Create them with the factories.
 * Setters change live values; the HUD's save() / revert() keep or discard them.
 */
public abstract sealed class HudSetting
        permits HudSetting.Toggle, HudSetting.Cycle, HudSetting.Choice, HudSetting.Slider {

    private HudSetting() {}

    /** A checkbox. */
    public static HudSetting toggle(Component label, BooleanSupplier get, Consumer<Boolean> set) {
        return new Toggle(label, get, set);
    }

    /** A button showing {@code label(current)}; left-click picks the next value, right-click the previous one. */
    public static <T> HudSetting cycle(List<T> values, Supplier<T> get, Consumer<T> set, Function<T, Component> label) {
        return new Cycle<>(values, get, set, label);
    }

    /** A list of rows, one per value, the current one highlighted; click a row to pick it. */
    public static <T> HudSetting choice(@Nullable Component title, List<T> values, Supplier<T> get, Consumer<T> set,
                                        Function<T, Component> name) {
        return new Choice<>(title, values, get, set, name, null, 0, 0);
    }

    /** Same, with a small preview drawn at the start of each row. */
    public static <T> HudSetting choice(@Nullable Component title, List<T> values, Supplier<T> get, Consumer<T> set,
                                        Function<T, Component> name, ChoicePreview<T> preview,
                                        int previewWidth, int previewHeight) {
        return new Choice<>(title, values, get, set, name, preview, previewWidth, previewHeight);
    }

    /** A horizontal slider from min to max in steps of step (0 = no steps); format shows the value. */
    public static HudSetting slider(Component label, float min, float max, float step, Supplier<Float> get,
                                    Consumer<Float> set, Function<Float, String> format) {
        return new Slider(label, min, max, step, get, set, format);
    }

    /** Draws one value of a {@link #choice} inside (x, y, width, height). */
    @FunctionalInterface
    public interface ChoicePreview<T> {
        void draw(GuiGraphics g, T value, int x, int y, int width, int height);
    }

    // -- The kinds (read by the settings popup) ----------------------------------

    static final class Toggle extends HudSetting {
        final Component label;
        final BooleanSupplier get;
        final Consumer<Boolean> set;

        Toggle(Component label, BooleanSupplier get, Consumer<Boolean> set) {
            this.label = label;
            this.get = get;
            this.set = set;
        }
    }

    static final class Cycle<T> extends HudSetting {
        final List<T> values;
        final Supplier<T> get;
        final Consumer<T> set;
        final Function<T, Component> label;

        Cycle(List<T> values, Supplier<T> get, Consumer<T> set, Function<T, Component> label) {
            if (values.isEmpty()) throw new IllegalArgumentException("cycle needs at least one value");
            this.values = List.copyOf(values);
            this.get = get;
            this.set = set;
            this.label = label;
        }

        Component currentLabel() {
            return label.apply(get.get());
        }

        /** Moves to the next (+1) or previous (-1) value. An unknown current value goes to the first. */
        void step(int direction) {
            set.accept(values.get(HudLayoutMath.cycleIndex(values.indexOf(get.get()), values.size(), direction)));
        }
    }

    static final class Choice<T> extends HudSetting {
        @Nullable final Component title;
        final List<T> values;
        final Supplier<T> get;
        final Consumer<T> set;
        final Function<T, Component> name;
        @Nullable final ChoicePreview<T> preview;
        final int previewWidth, previewHeight;

        Choice(@Nullable Component title, List<T> values, Supplier<T> get, Consumer<T> set, Function<T, Component> name,
               @Nullable ChoicePreview<T> preview, int previewWidth, int previewHeight) {
            this.title = title;
            this.values = List.copyOf(values);
            this.get = get;
            this.set = set;
            this.name = name;
            this.preview = preview;
            this.previewWidth = preview == null ? 0 : Math.max(0, previewWidth);
            this.previewHeight = preview == null ? 0 : Math.max(0, previewHeight);
        }

        boolean isCurrent(T value) {
            return Objects.equals(get.get(), value);
        }
    }

    static final class Slider extends HudSetting {
        final Component label;
        final float min, max, step;
        final Supplier<Float> get;
        final Consumer<Float> set;
        final Function<Float, String> format;

        Slider(Component label, float min, float max, float step, Supplier<Float> get, Consumer<Float> set,
               Function<Float, String> format) {
            if (!(max > min)) throw new IllegalArgumentException("slider needs max > min");
            this.label = label;
            this.min = min;
            this.max = max;
            this.step = step;
            this.get = get;
            this.set = set;
            this.format = format;
        }

        /** 0..1 position of the current value on the track. */
        float fraction() {
            return HudLayoutMath.sliderFraction(get.get(), min, max);
        }

        /** Sets the value for a 0..1 position on the track, snapped to the step. */
        void setFraction(float t) {
            set.accept(HudLayoutMath.sliderValue(t, min, max, step));
        }
    }
}
