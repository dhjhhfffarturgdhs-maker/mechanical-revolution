package dev.dynamicnature.simulation;

import dev.dynamicnature.storms.StormCell;
import dev.dynamicnature.weather.AirState;
import java.util.List;

/**
 * Decides when the clients need a new packet.
 *
 * <p>Between two packets every client continues the weather by itself with {@link NatureSnapshot#advance}. The planner
 * does exactly the same on the server, so it always knows what the clients are showing. As long as that is close to the
 * truth, no packet is needed. This keeps everybody in step with very little traffic.</p>
 */
public final class SyncPlanner {
    /** Differences up to these values are not visible. */
    private static final double WIND_ERROR = 1.5;
    private static final double SOIL_ERROR = 0.05;
    private static final double STORM_ERROR = 4.0;
    private static final long SEASON_ERROR = 100L;

    /** What the clients are showing at the moment. */
    private NatureSnapshot shown;
    private int waited;

    /** Call this whenever a packet has been sent to everybody. */
    public void sent(NatureSnapshot snapshot) {
        shown = snapshot;
        waited = 0;
    }

    /**
     * Lets time pass and compares.
     *
     * @param truth       the state on the server after this time
     * @param passed      ticks since the last call
     * @param seasonsRun  {@code false} while the day-night cycle of the world stands still
     * @param longestWait a packet is sent at least this often, in ticks
     */
    public boolean isDue(NatureSnapshot truth, int passed, boolean seasonsRun, int longestWait) {
        waited += passed;
        if (shown == null || waited >= longestWait) return true;
        shown = shown.advance(passed, seasonsRun);
        return !shown.weather().equals(truth.weather())
                || !shown.calendar().equals(truth.calendar())
                || !shown.tuning().equals(truth.tuning())
                || Math.abs(shown.seasonTicks() - truth.seasonTicks()) > SEASON_ERROR
                || differ(shown.air(), truth.air())
                || differ(shown.storms(), truth.storms());
    }

    private static boolean differ(AirState shown, AirState truth) {
        double east = Math.cos(shown.windAngle()) * shown.windSpeed() - Math.cos(truth.windAngle()) * truth.windSpeed();
        double south = Math.sin(shown.windAngle()) * shown.windSpeed() - Math.sin(truth.windAngle()) * truth.windSpeed();
        return Math.hypot(east, south) > WIND_ERROR || Math.abs(shown.soil() - truth.soil()) > SOIL_ERROR;
    }

    private static boolean differ(List<StormCell> shown, List<StormCell> truth) {
        if (shown.size() != truth.size()) return true;
        for (int i = 0; i < shown.size(); i++) {
            StormCell a = shown.get(i);
            StormCell b = truth.get(i);
            if (a.id() != b.id() || a.distanceTo(b.x(), b.z()) > STORM_ERROR || Math.abs(a.power() - b.power()) > 0.05) return true;
        }
        return false;
    }
}
