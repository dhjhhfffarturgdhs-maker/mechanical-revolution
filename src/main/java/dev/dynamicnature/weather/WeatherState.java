package dev.dynamicnature.weather;

import dev.dynamicnature.util.Maths;
import java.util.function.ToDoubleFunction;

/**
 * The weather of a whole dimension at one moment: what it is, what it was before, and how far the change has come.
 *
 * <p>The state never changes itself. {@link #advance} returns a new one. This makes it safe to hand the same object to
 * the save file, to the network and to the renderer at the same time.</p>
 *
 * @param type              the current weather
 * @param intensity         strength of the current weather, from 0 to 1
 * @param previous          the weather that is fading out
 * @param previousIntensity its strength
 * @param elapsed           ticks since the current weather began
 * @param duration          ticks the current weather lasts in total
 * @param transition        ticks the change from {@code previous} to {@code type} takes
 */
public record WeatherState(
        WeatherType type, double intensity, WeatherType previous, double previousIntensity,
        long elapsed, long duration, long transition) {

    public static final WeatherState CALM = new WeatherState(
            WeatherType.CLEAR, 0.4, WeatherType.CLEAR, 0.4, 0L, 20L * 60L * 8L, 1L);

    /** Changes to another weather. The current one becomes the one that fades out. */
    public WeatherState changeTo(WeatherType next, double nextIntensity, long nextDuration, long nextTransition) {
        return new WeatherState(next, Maths.clamp01(nextIntensity), type, intensity, 0L,
                Math.max(1L, nextDuration), Math.max(1L, nextTransition));
    }

    public WeatherState advance(long ticks) {
        return new WeatherState(type, intensity, previous, previousIntensity, elapsed + ticks, duration, transition);
    }

    /** How far the change has come: 0 is still the old weather, 1 is completely the new one. */
    public double blend() {
        return Maths.smooth(0.0, transition, elapsed);
    }

    public boolean isOver() {
        return elapsed >= duration;
    }

    public long remaining() {
        return Math.max(0L, duration - elapsed);
    }

    /** Reads one number of the profile, blended between the old and the new weather. */
    public double mix(ToDoubleFunction<WeatherProfile> value) {
        return Maths.lerp(blend(), value.applyAsDouble(previous.profile()), value.applyAsDouble(type.profile()));
    }

    /**
     * Like {@link #mix}, but scaled by the intensity. A weak storm still has 55 % of its rain, because a thunderstorm
     * without rain would not be one.
     */
    public double mixWithIntensity(ToDoubleFunction<WeatherProfile> value) {
        double before = value.applyAsDouble(previous.profile()) * strength(previousIntensity);
        double now = value.applyAsDouble(type.profile()) * strength(intensity);
        return Maths.lerp(blend(), before, now);
    }

    /** The wind this weather wants, in metres per second. */
    public double targetWind() {
        double before = Maths.lerp(previousIntensity, previous.profile().minWind(), previous.profile().maxWind());
        double now = Maths.lerp(intensity, type.profile().minWind(), type.profile().maxWind());
        return Maths.lerp(blend(), before, now);
    }

    private static double strength(double intensity) {
        return Maths.lerp(Maths.clamp01(intensity), 0.55, 1.0);
    }
}
