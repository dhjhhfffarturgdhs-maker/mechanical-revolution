package dev.dynamicnature.simulation;

import dev.dynamicnature.seasons.SeasonCalendar;
import dev.dynamicnature.seasons.SeasonDate;
import dev.dynamicnature.storms.StormCell;
import dev.dynamicnature.weather.AirState;
import dev.dynamicnature.weather.ClimateZone;
import dev.dynamicnature.weather.WeatherSample;
import dev.dynamicnature.weather.WeatherSampler;
import dev.dynamicnature.weather.WeatherState;
import dev.dynamicnature.weather.WeatherTuning;
import dev.dynamicnature.weather.Wind;
import java.util.List;

/**
 * A photograph of the whole nature of a dimension. The server saves it in the world and sends it to the clients.
 *
 * <p>A client can let the photograph "run on" with {@link #advance}: every part of it changes in a predictable way
 * until the server decides something new. That is why a few small packets per minute are enough.</p>
 *
 * @param seasonTicks ticks since the first spring
 * @param calendar    lengths of the seasons
 * @param weather     the weather of the dimension
 * @param air         humidity, pressure and wind
 * @param airSeconds  age of the atmosphere, only needed by the server
 * @param storms      all storm cells
 * @param tuning      server settings that change the local weather
 */
public record NatureSnapshot(
        long seasonTicks, SeasonCalendar calendar, WeatherState weather, AirState air, double airSeconds,
        List<StormCell> storms, WeatherTuning tuning) {

    public static final NatureSnapshot DEFAULT = new NatureSnapshot(
            0L, SeasonCalendar.DEFAULT, WeatherState.CALM, AirState.CALM, 0.0, List.of(), WeatherTuning.DEFAULT);

    public NatureSnapshot {
        storms = List.copyOf(storms);
    }

    /**
     * Lets time pass without making any decision.
     *
     * @param seasonsRun {@code false} while the day-night cycle of the world is stopped
     */
    public NatureSnapshot advance(int ticks, boolean seasonsRun) {
        double seconds = ticks / 20.0;
        List<StormCell> moved = storms.isEmpty()
                ? storms
                : storms.stream().map(cell -> cell.advance(seconds)).filter(cell -> !cell.isOver()).toList();
        return new NatureSnapshot(seasonsRun ? seasonTicks + ticks : seasonTicks, calendar, weather.advance(ticks),
                air, airSeconds + seconds, moved, tuning);
    }

    public NatureSnapshot withAir(AirState newAir) {
        return new NatureSnapshot(seasonTicks, calendar, weather, newAir, airSeconds, storms, tuning);
    }

    public NatureSnapshot withTuning(WeatherTuning newTuning) {
        return new NatureSnapshot(seasonTicks, calendar, weather, air, airSeconds, storms, newTuning);
    }

    public SeasonDate date() {
        return calendar.dateAt(seasonTicks);
    }

    /** The weather at one place. {@code celsius} is the temperature there without the weather. */
    public WeatherSample sample(ClimateZone zone, double celsius, double x, double z) {
        return WeatherSampler.sample(weather, air, storms, zone, celsius, x, z, tuning);
    }

    /** Only the wind at one place, without looking at the biome. */
    public Wind windAt(double x, double z) {
        return WeatherSampler.wind(air, storms, x, z, tuning);
    }

    /** The strongest wind anywhere. If this is weak, nobody has to look at single places. */
    public double strongestWind() {
        double strongest = air.windSpeed();
        for (StormCell storm : storms) strongest = Math.max(strongest, storm.power() * storm.tier().wind() * tuning.wind());
        return strongest;
    }
}
