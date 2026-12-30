package dev.dynamicnature.configuration.gui;

import com.mojang.serialization.Codec;
import dev.dynamicnature.configuration.ConfigFile.Choice;
import dev.dynamicnature.configuration.ConfigFile.Decimal;
import dev.dynamicnature.configuration.ConfigFile.Flag;
import dev.dynamicnature.configuration.ConfigFile.Value;
import dev.dynamicnature.configuration.ConfigFile.Whole;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.network.chat.Component;

/**
 * Makes Minecraft's own sliders and switches from the values of a config file.
 *
 * <p>Name, explanation and limits of an option are read from the config itself. So an option is defined in one place
 * only, and the menu can never allow a value that the file would reject.</p>
 */
final class OptionFactory {
    OptionInstance<Boolean> flag(Flag value) {
        return OptionInstance.createBoolean(value.key(), tooltip(value), value.get(), value::set);
    }

    /** A slider for whole numbers. {@code step} makes long ranges easier to handle. */
    OptionInstance<Integer> number(Whole value, int step) {
        int min = value.min();
        int max = value.max();
        // The slider counts steps. Its first position is always the smallest allowed value.
        return slider(value, (max - min + step - 1) / step, (value.get() - min + step / 2) / step,
                position -> String.valueOf(Math.min(max, min + position * step)),
                position -> value.set(Math.min(max, min + position * step)));
    }

    /** A slider that shows a factor such as 1.5 as "150 %". */
    OptionInstance<Integer> percent(Decimal value, int step) {
        double min = value.min();
        double max = value.max();
        double unit = step / 100.0;
        return slider(value, (int) Math.round((max - min) / unit), (int) Math.round((value.get() - min) / unit),
                position -> Math.round(Math.min(max, min + position * unit) * 100.0) + " %",
                position -> value.set(Math.min(max, min + position * unit)));
    }

    <E extends Enum<E>> OptionInstance<E> choice(Choice<E> value) {
        List<E> all = value.all();
        return new OptionInstance<>(value.key(), tooltip(value),
                // Minecraft itself writes the name of the option in front of it.
                (caption, chosen) -> Component.translatable(value.key() + "." + chosen.name().toLowerCase(Locale.ROOT)),
                new OptionInstance.Enum<>(all, Codec.INT.xmap(all::get, Enum::ordinal)), value.get(), value::set);
    }

    private OptionInstance<Integer> slider(Value<?> value, int positions, int start, IntFunction<String> label, IntConsumer change) {
        return new OptionInstance<>(value.key(), tooltip(value),
                (caption, position) -> Options.genericValueLabel(caption, Component.literal(label.apply(position))),
                new OptionInstance.IntRange(0, Math.max(1, positions)), Math.max(0, Math.min(positions, start)), change::accept);
    }

    private static <T> OptionInstance.TooltipSupplier<T> tooltip(Value<?> value) {
        return OptionInstance.cachedConstantTooltip(Component.translatable(value.key() + ".tooltip"));
    }
}
