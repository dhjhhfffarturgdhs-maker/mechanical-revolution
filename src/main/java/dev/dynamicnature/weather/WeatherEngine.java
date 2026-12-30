package dev.dynamicnature.weather;

import dev.dynamicnature.util.Maths;
import java.util.random.RandomGenerator;

/**
 * Runs the weather of one dimension. Only the server owns an engine. Clients receive the finished {@link WeatherState}
 * and never decide anything themselves, so all players always see the same weather.
 */
public final class WeatherEngine {
    private static final long TICKS_PER_MINUTE = 20L * 60L;
    private static final double SHORTEST_TRANSITION_SECONDS = 25.0;
    private static final double LONGEST_TRANSITION_SECONDS = 55.0;

    private final RandomGenerator random;
    private final Atmosphere atmosphere;
    private WeatherState state;

    public WeatherEngine(RandomGenerator random, Atmosphere atmosphere, WeatherState state) {
        this.random = random;
        this.atmosphere = atmosphere;
        this.state = state;
    }

    /**
     * Lets time pass.
     *
     * @return {@code true} if another weather has begun and the players have to be told
     */
    public boolean tick(int ticks, WeatherContext context) {
        state = state.advance(ticks);
        atmosphere.tick(ticks / 20.0, state, context);
        if (!context.rules().enabled() || !state.isOver()) return false;

        WeatherType next = WeatherTransitions.pick(state.type(), atmosphere.air(), context, random);
        begin(next, 0.3 + 0.7 * random.nextDouble(), 0.0, context.rules());
        return true;
    }

    /**
     * Starts a weather, no matter whether it fits. Used by commands.
     *
     * @param minutes how long it lasts, or 0 for a random, typical duration
     */
    public void force(WeatherType type, double intensity, double minutes, WeatherRules rules) {
        begin(type, intensity, minutes, rules);
    }

    private void begin(WeatherType type, double intensity, double minutes, WeatherRules rules) {
        WeatherProfile profile = type.profile();
        double length = minutes > 0.0
                ? minutes
                : Maths.lerp(random.nextDouble(), profile.minMinutes(), profile.maxMinutes()) * rules.duration();
        double fade = Maths.lerp(random.nextDouble(), SHORTEST_TRANSITION_SECONDS, LONGEST_TRANSITION_SECONDS) * 20.0;
        long duration = Math.max(200L, Math.round(length * TICKS_PER_MINUTE));
        state = state.changeTo(type, intensity, duration, Math.min(Math.round(fade), duration / 2L));
    }

    public WeatherState state() {
        return state;
    }

    public Atmosphere atmosphere() {
        return atmosphere;
    }
}
