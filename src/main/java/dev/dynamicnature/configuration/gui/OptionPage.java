package dev.dynamicnature.configuration.gui;

import dev.dynamicnature.configuration.ClientConfig;
import dev.dynamicnature.configuration.CommonConfig;
import dev.dynamicnature.configuration.ConfigFile;
import dev.dynamicnature.configuration.ConfigFiles;
import java.util.Locale;
import java.util.function.Function;
import net.minecraft.client.OptionInstance;
import net.minecraft.network.chat.Component;

/**
 * The pages of the settings menu and the options on each of them.
 *
 * <p>To show a new option, add one line to its page. To add a page, add a constant and translate
 * {@code config.dynamicnature.page.<name>}.</p>
 */
enum OptionPage {
    SEASONS(true, make -> new OptionInstance<?>[] {
            make.flag(CommonConfig.SEASONS_ENABLED), make.choice(CommonConfig.START_SEASON),
            make.number(CommonConfig.SPRING_DAYS, 1), make.number(CommonConfig.SUMMER_DAYS, 1),
            make.number(CommonConfig.AUTUMN_DAYS, 1), make.number(CommonConfig.WINTER_DAYS, 1),
            make.percent(CommonConfig.SEASON_TRANSITION, 5), make.flag(CommonConfig.SEASONAL_CROPS)}),
    WEATHER(true, make -> new OptionInstance<?>[] {
            make.flag(CommonConfig.WEATHER_ENABLED), make.flag(CommonConfig.EXTREME_WEATHER),
            make.percent(CommonConfig.WEATHER_FREQUENCY, 10), make.percent(CommonConfig.WEATHER_DURATION, 5),
            make.percent(CommonConfig.STORM_INTENSITY, 5), make.percent(CommonConfig.WIND_STRENGTH, 10),
            make.percent(CommonConfig.LIGHTNING, 10)}),
    TORNADO(true, make -> new OptionInstance<?>[] {
            make.flag(CommonConfig.TORNADO_ENABLED), make.choice(CommonConfig.TORNADO_DESTRUCTION),
            make.percent(CommonConfig.TORNADO_FREQUENCY, 10), make.number(CommonConfig.TORNADO_MAX, 1),
            make.flag(CommonConfig.TORNADO_LIFTS_ENTITIES), make.flag(CommonConfig.TORNADO_LIFTS_PLAYERS),
            make.percent(CommonConfig.TORNADO_DAMAGE, 10), make.number(CommonConfig.TORNADO_SAFE_RADIUS, 8),
            make.number(CommonConfig.TORNADO_BLOCKS, 1), make.number(CommonConfig.TORNADO_DEBRIS, 5)}),
    TEMPERATURE(true, make -> new OptionInstance<?>[] {
            make.flag(CommonConfig.TEMPERATURE_ENABLED), make.percent(CommonConfig.TEMPERATURE_DIFFICULTY, 5),
            make.flag(CommonConfig.TEMPERATURE_EFFECTS), make.flag(CommonConfig.TEMPERATURE_DAMAGE)}),
    ENVIRONMENT(true, make -> new OptionInstance<?>[] {
            make.flag(CommonConfig.SNOW_ACCUMULATION), make.number(CommonConfig.SNOW_LAYERS, 1),
            make.flag(CommonConfig.SNOW_MELTING), make.flag(CommonConfig.WATER_FREEZING),
            make.flag(CommonConfig.ICE_MELTING), make.flag(CommonConfig.WIND_MOVES_ENTITIES),
            make.flag(CommonConfig.STORMS_BREAK_PLANTS)}),
    PERFORMANCE(true, make -> new OptionInstance<?>[] {
            make.number(CommonConfig.SIMULATION_INTERVAL, 5), make.number(CommonConfig.SYNC_SECONDS, 5),
            make.number(CommonConfig.COLUMNS_PER_TICK, 16), make.number(CommonConfig.PROCESSING_RADIUS, 1)}),
    EFFECTS(false, make -> new OptionInstance<?>[] {
            make.percent(ClientConfig.PARTICLE_DENSITY, 10), make.number(ClientConfig.MAX_PARTICLES, 20),
            make.number(ClientConfig.EFFECT_DISTANCE, 4), make.percent(ClientConfig.FOG, 10),
            make.flag(ClientConfig.FALLING_LEAVES), make.flag(ClientConfig.WIND_PARTICLES),
            make.flag(ClientConfig.RAIN_SPLASHES), make.flag(ClientConfig.STORM_CLOUDS),
            make.flag(ClientConfig.SLANTED_RAIN), make.flag(ClientConfig.SKY_COLORS),
            make.flag(ClientConfig.FOLIAGE_COLORS), make.flag(ClientConfig.LEANING_PLANTS),
            make.percent(ClientConfig.CAMERA_SHAKE, 10), make.percent(ClientConfig.VOLUME, 10)}),
    DISPLAY(false, make -> new OptionInstance<?>[] {
            make.flag(ClientConfig.HUD), make.choice(ClientConfig.HUD_CORNER),
            make.number(ClientConfig.HUD_X, 2), make.number(ClientConfig.HUD_Y, 2),
            make.flag(ClientConfig.FAHRENHEIT), make.flag(ClientConfig.HUD_SEASON),
            make.flag(ClientConfig.HUD_WEATHER)}),
    SCENE(false, make -> new OptionInstance<?>[] {
            make.choice(ClientConfig.SCENE_QUALITY), make.flag(ClientConfig.SCENE_SHADOWS),
            make.flag(ClientConfig.SCENE_WATER), make.flag(ClientConfig.SCENE_CLOUDS),
            make.percent(ClientConfig.SCENE_MIST, 10), make.percent(ClientConfig.SCENE_GLOW, 10),
            make.percent(ClientConfig.SCENE_COLORS, 10), make.flag(ClientConfig.SCENE_LENS)}),
    SHADERS(false, make -> new OptionInstance<?>[] {
            make.choice(ClientConfig.SHADERS), make.flag(ClientConfig.ADAPTIVE),
            make.number(ClientConfig.TARGET_FPS, 5), make.number(ClientConfig.RECOLOR_PER_TICK, 1)});

    private final boolean world;
    private final Function<OptionFactory, OptionInstance<?>[]> options;

    OptionPage(boolean world, Function<OptionFactory, OptionInstance<?>[]> options) {
        this.world = world;
        this.options = options;
    }

    /** {@code true} for settings of the world, which only the server decides, {@code false} for the own picture and sound. */
    boolean belongsToWorld() {
        return world;
    }

    Component title() {
        return Component.translatable("config.dynamicnature.page." + name().toLowerCase(Locale.ROOT));
    }

    OptionInstance<?>[] createOptions() {
        return options.apply(new OptionFactory());
    }

    void save() {
        file().save();
        if (world) {
            ConfigFiles.applyCommon();
        } else {
            ConfigFiles.applyClient();
        }
    }

    private ConfigFile file() {
        return world ? CommonConfig.FILE : ClientConfig.FILE;
    }
}
