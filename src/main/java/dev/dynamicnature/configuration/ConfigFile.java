package dev.dynamicnature.configuration;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * A settings file: sections with named values, each with an explanation, a default and limits.
 *
 * <p>Every value is checked while the file is read. What is missing or not allowed is replaced and written back, so the
 * file on the disk is always complete and shows what the mod really uses.</p>
 */
public final class ConfigFile {
    private static final Logger LOGGER = LogUtils.getLogger();

    private final List<Section> sections;
    private @Nullable Path path;
    private @Nullable FileTime lastEdit;

    private record Section(String name, String comment, List<Value<?>> values) {}

    private ConfigFile(List<Section> sections) {
        this.sections = List.copyOf(sections);
    }

    /** Reads the file, or creates it if there is none. This never fails: in the worst case the defaults are used. */
    public void load(Path file) {
        path = file;
        if (!Files.exists(file)) {
            save();
            return;
        }
        try {
            reload();
        } catch (ParseException mistake) {
            LOGGER.warn("Cannot read {}, {}. It is kept under another name, and a new file is written", file, mistake.getMessage());
            keepBrokenFile(file);
            save();
        } catch (IOException problem) {
            LOGGER.warn("Cannot open {}, using the default settings", file, problem);
        }
    }

    /**
     * Reads the file from the disk again.
     *
     * @throws ParseException if it is not written correctly. No value has changed then
     */
    public void reload() throws IOException, ParseException {
        if (path == null) return;
        lastEdit = Files.getLastModifiedTime(path);
        Map<String, Object> written = ConfigText.read(Files.readString(path));
        boolean complete = true;
        for (Section section : sections) {
            for (Value<?> value : section.values) complete &= value.accept(written.get(section.name + "." + value.name));
        }
        if (!complete) save();
    }

    /** Writes all values with their explanations. */
    public void save() {
        if (path == null) return;
        try {
            Files.createDirectories(path.toAbsolutePath().getParent());
            // First into a second file: if the computer is switched off right now, the old one is still whole.
            Path fresh = path.resolveSibling(path.getFileName() + ".new");
            Files.writeString(fresh, toText());
            Files.move(fresh, path, StandardCopyOption.REPLACE_EXISTING);
            lastEdit = Files.getLastModifiedTime(path);
        } catch (IOException problem) {
            LOGGER.warn("Cannot write {}. The settings are used, but not remembered", path, problem);
        }
    }

    /** Whether somebody has changed the file since it was read or written here. */
    public boolean isEdited() {
        if (path == null) return false;
        try {
            return !Files.getLastModifiedTime(path).equals(lastEdit);
        } catch (IOException missing) {
            return false;
        }
    }

    private static void keepBrokenFile(Path file) {
        try {
            Files.move(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException problem) {
            LOGGER.warn("Cannot keep the unreadable file {}", file, problem);
        }
    }

    String toText() {
        StringBuilder text = new StringBuilder();
        for (Section section : sections) {
            if (!text.isEmpty()) text.append('\n');
            text.append("# ").append(section.comment).append("\n[").append(section.name).append("]\n");
            for (Value<?> value : section.values) value.appendTo(text);
        }
        return text.toString();
    }

    List<Value<?>> values() {
        return sections.stream().<Value<?>>flatMap(section -> section.values.stream()).toList();
    }

    /** One line of the file. */
    public abstract static class Value<T> {
        private final String name;
        private final String comment;
        private final String key;
        private final T standard;
        private volatile T current;

        private Value(String name, String comment, String key, T standard) {
            this.name = name;
            this.comment = comment;
            this.key = key;
            this.standard = standard;
            this.current = standard;
        }

        public final T get() {
            return current;
        }

        /** Takes over a new value. If it is beyond the limits, the nearest allowed one is used. */
        public final void set(T value) {
            current = limit(value);
        }

        public final T standard() {
            return standard;
        }

        /** The translation key of the name. With {@code .tooltip} behind it, it is the key of the explanation. */
        public final String key() {
            return key;
        }

        /** @return {@code false} if the file has to be corrected */
        private boolean accept(@Nullable Object written) {
            T value = written == null ? null : read(written);
            set(value == null ? standard : value);
            return value != null && current.equals(value);
        }

        private void appendTo(StringBuilder text) {
            text.append("\t# ").append(comment).append('\n');
            String limits = limits();
            if (!limits.isEmpty()) text.append("\t# ").append(limits).append('\n');
            text.append('\t').append(name).append(" = ").append(write(current)).append('\n');
        }

        /** Turns what is written in the file into a value, or returns {@code null} if it makes no sense. */
        abstract @Nullable T read(Object written);

        abstract String write(T value);

        T limit(T value) {
            return value;
        }

        String limits() {
            return "";
        }
    }

    /** A switch. */
    public static final class Flag extends Value<Boolean> {
        private Flag(String name, String comment, String key, boolean standard) {
            super(name, comment, key, standard);
        }

        @Override
        @Nullable Boolean read(Object written) {
            return written instanceof Boolean flag ? flag : null;
        }

        @Override
        String write(Boolean value) {
            return value.toString();
        }
    }

    /** A whole number. */
    public static final class Whole extends Value<Integer> {
        private final int min;
        private final int max;

        private Whole(String name, String comment, String key, int standard, int min, int max) {
            super(name, comment, key, standard);
            this.min = min;
            this.max = max;
        }

        public int min() {
            return min;
        }

        public int max() {
            return max;
        }

        @Override
        @Nullable Integer read(Object written) {
            if (!(written instanceof Number number)) return null;
            return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, Math.round(number.doubleValue())));
        }

        @Override
        String write(Integer value) {
            return value.toString();
        }

        @Override
        Integer limit(Integer value) {
            return Math.max(min, Math.min(max, value));
        }

        @Override
        String limits() {
            return "From " + min + " to " + max;
        }
    }

    /** A number with decimals. */
    public static final class Decimal extends Value<Double> {
        private static final double PRECISION = 10000.0;

        private final double min;
        private final double max;

        private Decimal(String name, String comment, String key, double standard, double min, double max) {
            super(name, comment, key, standard);
            this.min = min;
            this.max = max;
        }

        public double min() {
            return min;
        }

        public double max() {
            return max;
        }

        @Override
        @Nullable Double read(Object written) {
            return written instanceof Number number && !Double.isNaN(number.doubleValue()) ? number.doubleValue() : null;
        }

        @Override
        String write(Double value) {
            return value.toString();
        }

        @Override
        Double limit(Double value) {
            // Sliders produce numbers such as 0.30000000000000004, and nobody wants to read that in a file.
            return Math.max(min, Math.min(max, Math.round(value * PRECISION) / PRECISION));
        }

        @Override
        String limits() {
            return "From " + min + " to " + max;
        }
    }

    /** One of several words. */
    public static final class Choice<E extends Enum<E>> extends Value<E> {
        private Choice(String name, String comment, String key, E standard) {
            super(name, comment, key, standard);
        }

        public List<E> all() {
            return List.of(standard().getDeclaringClass().getEnumConstants());
        }

        @Override
        @Nullable E read(Object written) {
            for (E one : all()) {
                if (one.name().equals(written.toString().toUpperCase(Locale.ROOT))) return one;
            }
            return null;
        }

        @Override
        String write(E value) {
            return ConfigText.quote(value.name());
        }

        @Override
        String limits() {
            return "One of " + String.join(", ", all().stream().map(Enum::name).toList());
        }
    }

    /** A list of texts. */
    public static final class Words extends Value<List<String>> {
        private Words(String name, String comment, String key, String... standard) {
            super(name, comment, key, List.copyOf(Arrays.asList(standard)));
        }

        @Override
        @Nullable List<String> read(Object written) {
            if (!(written instanceof List<?> list)) return null;
            return list.stream().map(Object::toString).toList();
        }

        @Override
        String write(List<String> value) {
            return "[" + String.join(", ", value.stream().map(ConfigText::quote).toList()) + "]";
        }
    }

    /** Collects the sections and values in the order in which they are defined. */
    public static final class Builder {
        private final List<Section> sections = new ArrayList<>();
        private String keyStart = "";

        /** @param newKeyStart beginning of the translation keys of all values in this section */
        public void section(String name, String comment, String newKeyStart) {
            sections.add(new Section(name, comment, new ArrayList<>()));
            keyStart = newKeyStart;
        }

        public Flag flag(String name, String comment, boolean standard) {
            return add(new Flag(name, comment, keyStart + name, standard));
        }

        public Whole number(String name, String comment, int standard, int min, int max) {
            return add(new Whole(name, comment, keyStart + name, standard, min, max));
        }

        public Decimal number(String name, String comment, double standard, double min, double max) {
            return add(new Decimal(name, comment, keyStart + name, standard, min, max));
        }

        public <E extends Enum<E>> Choice<E> choice(String name, String comment, E standard) {
            return add(new Choice<>(name, comment, keyStart + name, standard));
        }

        public Words words(String name, String comment, String... standard) {
            return add(new Words(name, comment, keyStart + name, standard));
        }

        public ConfigFile build() {
            return new ConfigFile(sections);
        }

        private <V extends Value<?>> V add(V value) {
            sections.getLast().values.add(value);
            return value;
        }
    }
}
