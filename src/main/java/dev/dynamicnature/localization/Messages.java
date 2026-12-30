package dev.dynamicnature.localization;

import dev.dynamicnature.configuration.SceneQuality;
import dev.dynamicnature.seasons.SeasonDate;
import dev.dynamicnature.simulation.NatureSnapshot;
import dev.dynamicnature.simulation.ServerNature;
import dev.dynamicnature.temperature.ClimateReading;
import dev.dynamicnature.temperature.TemperatureSystem;
import dev.dynamicnature.weather.WeatherSample;
import dev.dynamicnature.weather.WeatherType;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

/**
 * Builds all texts that players read.
 *
 * <p>There is no finished sentence in the code, only keys. The sentences are in {@code assets/dynamicnature/lang}, and
 * every player sees them in the own language, even if the server runs in another one.</p>
 */
public final class Messages {
    private static final String PREFIX = "message.dynamicnature.";

    private Messages() {}

    public static MutableComponent text(String key, Object... arguments) {
        return Component.translatable(PREFIX + key, arguments);
    }

    public static MutableComponent inactiveHere() {
        return text("inactive").withStyle(ChatFormatting.GRAY);
    }

    public static MutableComponent weather(WeatherType type) {
        return Component.translatable(type.translationKey());
    }

    /** For example "Day 5 of 16, autumn, year 2". */
    public static MutableComponent date(SeasonDate date) {
        return text("date", date.day(), date.daysInSeason(), Component.translatable("season.dynamicnature." + date.season().id()), date.year());
    }

    /** For example "-3.5 °C (26 °F)". */
    public static String temperature(double celsius) {
        return String.format(Locale.ROOT, "%.1f °C (%.0f °F)", celsius, fahrenheit(celsius));
    }

    public static double fahrenheit(double celsius) {
        return celsius * 9.0 / 5.0 + 32.0;
    }

    public static MutableComponent wind(double speed, double angle) {
        return text("wind", String.format(Locale.ROOT, "%.0f", speed), Component.translatable(Compass.windFrom(angle).translationKey()));
    }

    /** Says which quality of the built-in shaders is active now. */
    public static MutableComponent shaders(SceneQuality quality) {
        return text("shaders", Component.translatable("config.dynamicnature.client.sceneQuality." + quality.id()));
    }

    private static String percent(double share) {
        return Math.round(share * 100.0) + " %";
    }

    /** The lines of {@code /dn} and {@code /dn weather}. */
    public static List<Component> status(ServerNature nature, WeatherSample local) {
        NatureSnapshot now = nature.snapshot();
        List<Component> lines = new ArrayList<>();
        lines.add(date(now.date()).withStyle(ChatFormatting.GOLD));
        lines.add(text("weather", weather(now.weather().type()), percent(now.weather().intensity()),
                Math.max(1L, Math.round(now.weather().remaining() / 1200.0))));
        lines.add(text("here", weather(local.type()), wind(local.windSpeed(), local.windAngle())));
        if (!now.storms().isEmpty()) lines.add(text("storms", now.storms().size()));
        return lines;
    }

    /** The lines of {@code /dn temperature}. */
    public static List<Component> temperature(ServerPlayer player) {
        ClimateReading reading = TemperatureSystem.lastReading(player);
        List<Component> lines = new ArrayList<>();
        lines.add(text("temperature", temperature(reading.celsius()), temperature(reading.feelsLike())).withStyle(ChatFormatting.GOLD));
        if (reading.active()) {
            lines.add(text("body", Component.translatable(reading.stage().translationKey()), percent(reading.wetness())));
        } else {
            lines.add(text("body_off").withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    /** What the pocket weather station shows. */
    public static List<Component> weatherStation(ServerPlayer player, ServerNature nature) {
        NatureSnapshot now = nature.snapshot();
        ClimateReading reading = TemperatureSystem.lastReading(player);
        WeatherSample local = nature.weatherAt(player.level(), player.blockPosition());
        List<Component> lines = new ArrayList<>();
        lines.add(date(now.date()).withStyle(ChatFormatting.GOLD));
        lines.add(text("temperature", temperature(reading.celsius()), temperature(reading.feelsLike())));
        lines.add(text("air", percent(now.air().humidity()), String.format(Locale.ROOT, "%.0f", now.air().pressure()),
                wind(local.windSpeed(), local.windAngle())));
        lines.add(text("forecast", text("forecast." + forecast(now, nature.pressureTrend()))).withStyle(ChatFormatting.AQUA));
        if (now.air().drought() > 0.4) lines.add(text("drought").withStyle(ChatFormatting.YELLOW));
        return lines;
    }

    /** Reads the barometer like a sailor: it matters less how high the pressure is than how fast it falls. */
    private static String forecast(NatureSnapshot now, double pressurePerMinute) {
        double pressure = now.air().pressure();
        if (pressurePerMinute < -2.5) return "storm";
        if (pressurePerMinute < -0.6) return "worse";
        if (pressurePerMinute > 0.8) return "better";
        if (pressure > 1016.0) return "fair";
        return pressure < 996.0 ? "rough" : "changeable";
    }
}
