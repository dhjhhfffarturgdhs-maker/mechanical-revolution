package dev.dynamicnature.configuration;

import dev.dynamicnature.configuration.ConfigFile.Choice;
import dev.dynamicnature.configuration.ConfigFile.Decimal;
import dev.dynamicnature.configuration.ConfigFile.Flag;
import dev.dynamicnature.configuration.ConfigFile.Whole;
import dev.dynamicnature.configuration.ConfigFile.Words;
import dev.dynamicnature.environment.EnvironmentRules;
import dev.dynamicnature.seasons.Season;
import dev.dynamicnature.seasons.SeasonCalendar;
import dev.dynamicnature.seasons.SeasonRules;
import dev.dynamicnature.temperature.TemperatureRules;
import dev.dynamicnature.tornado.TornadoRules;
import dev.dynamicnature.weather.WeatherRules;
import java.util.Set;

/**
 * The file {@code config/dynamicnature-common.toml}: everything that decides what happens in the world.
 *
 * <p>In multiplayer only the file of the server counts. To add an option, define it here, add it to a rules record and
 * to {@link #read()}, and show it in the menu (see the {@code gui} package).</p>
 */
public final class CommonConfig {
    private static final ConfigFile.Builder BUILDER = new ConfigFile.Builder();

    static {
        section("seasons", "Length and effects of the seasons");
    }

    public static final Flag SEASONS_ENABLED =
            BUILDER.flag("enabled", "Set to false to stop the calendar in the current season", true);
    public static final Whole SPRING_DAYS = BUILDER.number("springDays", "Length of spring in Minecraft days (20 minutes each)", 16, 1, 365);
    public static final Whole SUMMER_DAYS = BUILDER.number("summerDays", "Length of summer in Minecraft days", 16, 1, 365);
    public static final Whole AUTUMN_DAYS = BUILDER.number("autumnDays", "Length of autumn in Minecraft days", 16, 1, 365);
    public static final Whole WINTER_DAYS = BUILDER.number("winterDays", "Length of winter in Minecraft days", 16, 1, 365);
    public static final Decimal SEASON_TRANSITION = BUILDER.number("transition",
            "Share of a season that is spent changing into the next one. 0 = sudden change, 0.5 = always changing", 0.35, 0.0, 0.5);
    public static final Choice<Season> START_SEASON = BUILDER.choice("startSeason", "Season in which new worlds begin", Season.SPRING);
    public static final Flag SEASONAL_CROPS =
            BUILDER.flag("seasonalCrops", "Crops under the open sky grow more slowly in the cold and in a drought", true);

    static {
        section("weather", "How often and how strongly the weather changes");
    }

    public static final Flag WEATHER_ENABLED =
            BUILDER.flag("enabled", "Set to false to keep the current weather until a command changes it", true);
    public static final Decimal WEATHER_FREQUENCY = BUILDER.number("frequency", "How often it is not clear. 2 = twice as often", 1.0, 0.0, 4.0);
    public static final Decimal WEATHER_DURATION = BUILDER.number("duration", "Multiplies how long every weather lasts", 1.0, 0.25, 4.0);
    public static final Decimal STORM_INTENSITY = BUILDER.number("stormIntensity", "Multiplies rain, thunder and darkness of storms", 1.0, 0.25, 2.0);
    public static final Decimal WIND_STRENGTH = BUILDER.number("windStrength", "Multiplies the wind", 1.0, 0.0, 2.0);
    public static final Decimal LIGHTNING = BUILDER.number("lightning", "Multiplies the number of lightning strikes", 1.0, 0.0, 3.0);
    public static final Flag EXTREME_WEATHER =
            BUILDER.flag("extremeWeather", "Allows blizzards, extreme frost, heat waves, severe storms, superstorms and tornadoes", true);

    static {
        section("tornado", "Tornadoes");
    }

    public static final Flag TORNADO_ENABLED = BUILDER.flag("enabled", "Whether tornadoes form by themselves. The command always works", true);
    public static final Decimal TORNADO_FREQUENCY = BUILDER.number("frequency", "How often a severe storm produces a tornado. 0 = never", 1.0, 0.0, 5.0);
    public static final Whole TORNADO_MAX = BUILDER.number("maxActive", "Most tornadoes at the same time in one dimension", 1, 1, 4);
    public static final Choice<TornadoRules.Destruction> TORNADO_DESTRUCTION = BUILDER.choice("destruction",
            "NONE = nothing breaks, PLANTS = leaves, grass, crops and snow, EVERYTHING = also buildings", TornadoRules.Destruction.PLANTS);
    public static final Whole TORNADO_BLOCKS = BUILDER.number("blocksPerTick", "Most blocks one tornado checks per tick. Lower is faster", 24, 1, 200);
    public static final Whole TORNADO_DEBRIS = BUILDER.number("flyingBlocks", "Most torn-out blocks in the air at the same time", 40, 0, 200);
    public static final Flag TORNADO_LIFTS_ENTITIES = BUILDER.flag("liftEntities", "Tornadoes pull in animals, monsters and items", true);
    public static final Flag TORNADO_LIFTS_PLAYERS = BUILDER.flag("liftPlayers", "Tornadoes pull in players", true);
    public static final Decimal TORNADO_DAMAGE = BUILDER.number("damage", "Multiplies the damage inside the funnel", 1.0, 0.0, 5.0);
    public static final Whole TORNADO_SAFE_RADIUS = BUILDER.number("safeSpawnRadius", "Tornadoes break nothing this close to the world spawn", 64, 0, 1000);

    static {
        section("temperature", "Cold and heat");
    }

    public static final Flag TEMPERATURE_ENABLED = BUILDER.flag("enabled", "Whether players feel cold and heat", true);
    public static final Decimal TEMPERATURE_DIFFICULTY = BUILDER.number("difficulty", "0.5 = gentle, 1 = normal, 2 = harsh", 1.0, 0.25, 3.0);
    public static final Flag TEMPERATURE_EFFECTS = BUILDER.flag("effects", "Cold and heat make players slow, weak and hungry", true);
    public static final Flag TEMPERATURE_DAMAGE = BUILDER.flag("damage", "Freezing and heat stroke hurt", true);

    static {
        section("environment", "Changes in the world");
    }

    public static final Flag SNOW_ACCUMULATION = BUILDER.flag("snowAccumulation", "Falling snow piles up", true);
    public static final Whole SNOW_LAYERS = BUILDER.number("maxSnowLayers", "Highest pile of snow in layers. 8 layers are one block", 5, 1, 8);
    public static final Flag SNOW_MELTING = BUILDER.flag("snowMelting", "Warm weather melts snow layers under the open sky", true);
    public static final Flag WATER_FREEZING = BUILDER.flag("waterFreezing", "Open water freezes in frost", true);
    public static final Flag ICE_MELTING = BUILDER.flag("iceMelting", "Warm weather melts ice under the open sky", true);
    public static final Flag WIND_MOVES_ENTITIES = BUILDER.flag("windMovesEntities", "Strong wind pushes players, animals and items", true);
    public static final Flag STORMS_BREAK_PLANTS = BUILDER.flag("stormsBreakPlants", "The strongest storms tear leaves and flowers away", true);

    static {
        section("performance", "Limits for the work of the server");
    }

    public static final Whole SIMULATION_INTERVAL = BUILDER.number("simulationInterval", "Ticks between two steps of the weather simulation", 20, 5, 100);
    public static final Whole COLUMNS_PER_TICK = BUILDER.number("columnsPerTick", "Block columns checked per tick for snow and ice", 96, 0, 1024);
    public static final Whole PROCESSING_RADIUS = BUILDER.number("processingRadius", "Distance in chunks around players in which snow and ice change", 8, 2, 16);
    public static final Whole SYNC_SECONDS = BUILDER.number("syncSeconds", "Seconds between two routine packets to the clients", 15, 5, 60);

    static {
        section("dimensions", "Where the mod is active");
    }

    public static final Words DIMENSIONS = BUILDER.words("active",
            "Dimensions with seasons and weather. Only useful for dimensions with a sky", "minecraft:overworld");

    public static final ConfigFile FILE = BUILDER.build();

    private CommonConfig() {}

    /** Reads all values from the file and turns them into the object that the rest of the mod uses. */
    static NatureSettings read() {
        SeasonCalendar calendar = new SeasonCalendar(SPRING_DAYS.get(), SUMMER_DAYS.get(), AUTUMN_DAYS.get(),
                WINTER_DAYS.get(), SEASON_TRANSITION.get());
        return new NatureSettings(
                new SeasonRules(SEASONS_ENABLED.get(), calendar, START_SEASON.get(), SEASONAL_CROPS.get()),
                new WeatherRules(WEATHER_ENABLED.get(), WEATHER_FREQUENCY.get(), WEATHER_DURATION.get(),
                        STORM_INTENSITY.get(), WIND_STRENGTH.get(), LIGHTNING.get(), EXTREME_WEATHER.get(),
                        TORNADO_ENABLED.get() ? TORNADO_FREQUENCY.get() : 0.0),
                new TornadoRules(TORNADO_ENABLED.get(), TORNADO_MAX.get(), TORNADO_DESTRUCTION.get(), TORNADO_BLOCKS.get(),
                        TORNADO_DEBRIS.get(), TORNADO_LIFTS_ENTITIES.get(), TORNADO_LIFTS_PLAYERS.get(),
                        TORNADO_DAMAGE.get(), TORNADO_SAFE_RADIUS.get()),
                new TemperatureRules(TEMPERATURE_ENABLED.get(), TEMPERATURE_DIFFICULTY.get(), TEMPERATURE_EFFECTS.get(),
                        TEMPERATURE_DAMAGE.get()),
                new EnvironmentRules(SNOW_ACCUMULATION.get(), SNOW_LAYERS.get(), SNOW_MELTING.get(), WATER_FREEZING.get(),
                        ICE_MELTING.get(), WIND_MOVES_ENTITIES.get(), STORMS_BREAK_PLANTS.get()),
                new PerformanceRules(SIMULATION_INTERVAL.get(), COLUMNS_PER_TICK.get(), PROCESSING_RADIUS.get(), SYNC_SECONDS.get()),
                Set.copyOf(DIMENSIONS.get()));
    }

    private static void section(String name, String comment) {
        BUILDER.section(name, comment, "config.dynamicnature." + name + ".");
    }
}
