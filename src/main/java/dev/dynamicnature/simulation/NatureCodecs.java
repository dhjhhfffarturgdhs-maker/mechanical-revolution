package dev.dynamicnature.simulation;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.dynamicnature.seasons.SeasonCalendar;
import dev.dynamicnature.storms.StormCell;
import dev.dynamicnature.storms.StormTier;
import dev.dynamicnature.weather.AirState;
import dev.dynamicnature.weather.WeatherState;
import dev.dynamicnature.weather.WeatherTuning;
import dev.dynamicnature.weather.WeatherType;
import java.util.List;

/**
 * Describes how the simulation is written into the save file.
 *
 * <p>A codec is Minecraft's way to translate an object into data and back. Each line names one value: how it is called
 * in the file, what to write if it is missing, and how to read it from the object.</p>
 */
public final class NatureCodecs {
    private static final Codec<WeatherType> WEATHER_TYPE = Codec.STRING.xmap(
            id -> WeatherType.byId(id).orElse(WeatherType.CLEAR), WeatherType::id);

    private static final Codec<StormTier> STORM_TIER = Codec.INT.xmap(StormTier::byOrdinal, StormTier::ordinal);

    private static final Codec<SeasonCalendar> CALENDAR = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("spring", 16).forGetter(SeasonCalendar::springDays),
            Codec.INT.optionalFieldOf("summer", 16).forGetter(SeasonCalendar::summerDays),
            Codec.INT.optionalFieldOf("autumn", 16).forGetter(SeasonCalendar::autumnDays),
            Codec.INT.optionalFieldOf("winter", 16).forGetter(SeasonCalendar::winterDays),
            Codec.DOUBLE.optionalFieldOf("transition", 0.35).forGetter(SeasonCalendar::transition)
    ).apply(instance, SeasonCalendar::new));

    private static final Codec<WeatherState> WEATHER = RecordCodecBuilder.create(instance -> instance.group(
            WEATHER_TYPE.fieldOf("type").forGetter(WeatherState::type),
            Codec.DOUBLE.optionalFieldOf("intensity", 0.5).forGetter(WeatherState::intensity),
            WEATHER_TYPE.fieldOf("previous").forGetter(WeatherState::previous),
            Codec.DOUBLE.optionalFieldOf("previous_intensity", 0.5).forGetter(WeatherState::previousIntensity),
            Codec.LONG.optionalFieldOf("elapsed", 0L).forGetter(WeatherState::elapsed),
            Codec.LONG.optionalFieldOf("duration", 6000L).forGetter(WeatherState::duration),
            Codec.LONG.optionalFieldOf("transition", 600L).forGetter(WeatherState::transition)
    ).apply(instance, WeatherState::new));

    private static final Codec<AirState> AIR = RecordCodecBuilder.create(instance -> instance.group(
            Codec.DOUBLE.optionalFieldOf("humidity", 0.5).forGetter(AirState::humidity),
            Codec.DOUBLE.optionalFieldOf("pressure", 1018.0).forGetter(AirState::pressure),
            Codec.DOUBLE.optionalFieldOf("wind_speed", 2.0).forGetter(AirState::windSpeed),
            Codec.DOUBLE.optionalFieldOf("wind_angle", 0.0).forGetter(AirState::windAngle),
            Codec.DOUBLE.optionalFieldOf("soil", 0.6).forGetter(AirState::soil)
    ).apply(instance, AirState::new));

    private static final Codec<StormCell> STORM = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("id").forGetter(StormCell::id),
            STORM_TIER.fieldOf("tier").forGetter(StormCell::tier),
            Codec.DOUBLE.fieldOf("x").forGetter(StormCell::x),
            Codec.DOUBLE.fieldOf("z").forGetter(StormCell::z),
            Codec.DOUBLE.fieldOf("velocity_x").forGetter(StormCell::velocityX),
            Codec.DOUBLE.fieldOf("velocity_z").forGetter(StormCell::velocityZ),
            Codec.DOUBLE.fieldOf("radius").forGetter(StormCell::radius),
            Codec.DOUBLE.fieldOf("age").forGetter(StormCell::age),
            Codec.DOUBLE.fieldOf("lifetime").forGetter(StormCell::lifetime)
    ).apply(instance, StormCell::new));

    /**
     * The complete snapshot. Missing parts are replaced by calm weather, so old saves never break. The tuning is not
     * saved, because it always comes from the config file.
     */
    public static final Codec<NatureSnapshot> SNAPSHOT = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.optionalFieldOf("season_ticks", 0L).forGetter(NatureSnapshot::seasonTicks),
            CALENDAR.optionalFieldOf("calendar", SeasonCalendar.DEFAULT).forGetter(NatureSnapshot::calendar),
            WEATHER.optionalFieldOf("weather", WeatherState.CALM).forGetter(NatureSnapshot::weather),
            AIR.optionalFieldOf("air", AirState.CALM).forGetter(NatureSnapshot::air),
            Codec.DOUBLE.optionalFieldOf("air_seconds", 0.0).forGetter(NatureSnapshot::airSeconds),
            STORM.listOf().optionalFieldOf("storms", List.of()).forGetter(NatureSnapshot::storms)
    ).apply(instance, (seasonTicks, calendar, weather, air, airSeconds, storms) ->
            new NatureSnapshot(seasonTicks, calendar, weather, air, airSeconds, storms, WeatherTuning.DEFAULT)));

    private NatureCodecs() {}
}
