package dev.dynamicnature.storms;

import dev.dynamicnature.util.Maths;
import dev.dynamicnature.weather.AirState;
import dev.dynamicnature.weather.WeatherState;
import dev.dynamicnature.weather.WeatherType;
import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * Creates, moves and removes the storm cells of one dimension. Lives on the server.
 *
 * <p>Cells only exist while the weather is stormy. A new cell forms upwind of a player, far enough away to be seen
 * coming, and is aimed to pass close by.</p>
 */
public final class StormManager {
    private static final double SECONDS_BETWEEN_CELLS = 35.0;
    private static final double FADE_OUT_SECONDS = 25.0;

    private final RandomGenerator random;
    private List<StormCell> cells;
    private double untilNextCell;
    private int nextId = 1;

    public StormManager(RandomGenerator random, List<StormCell> cells) {
        this.random = random;
        this.cells = List.copyOf(cells);
        for (StormCell cell : cells) nextId = Math.max(nextId, cell.id() + 1);
    }

    /** A place on the map, usually the position of a player. */
    public record Spot(double x, double z) {}

    /**
     * Lets time pass.
     *
     * @param players where the players are; storms form near them, because nobody would see them elsewhere
     */
    public void tick(double seconds, WeatherState weather, AirState air, List<Spot> players) {
        List<StormCell> moved = new ArrayList<>(cells.size() + 1);
        for (StormCell cell : cells) {
            StormCell next = cell.advance(seconds);
            if (!next.isOver()) moved.add(next);
        }

        int wanted = players.isEmpty() ? 0 : wantedCells(weather.type());
        if (wanted == 0 && !weather.type().hasStormCells()) {
            untilNextCell = 0.0;
        } else {
            untilNextCell -= seconds;
            if (moved.size() < wanted && untilNextCell <= 0.0) {
                Spot target = players.get(random.nextInt(players.size()));
                moved.add(createCell(weather, air, target));
                untilNextCell = SECONDS_BETWEEN_CELLS * (0.6 + 0.8 * random.nextDouble());
            }
        }
        cells = List.copyOf(moved);
    }

    /** Lets all cells collapse quickly. Used when a command changes the weather. */
    public void fadeOutAll() {
        cells = cells.stream().map(cell -> cell.fadeOut(FADE_OUT_SECONDS)).toList();
        untilNextCell = 0.0;
    }

    public List<StormCell> cells() {
        return cells;
    }

    private static int wantedCells(WeatherType type) {
        return switch (type) {
            case THUNDERSTORM -> 2;
            case SEVERE_THUNDERSTORM, TORNADO -> 3;
            case SUPERSTORM -> 4;
            default -> 0;
        };
    }

    private StormCell createCell(WeatherState weather, AirState air, Spot target) {
        StormTier tier = StormTier.forStrength(strengthFor(weather.type(), weather.intensity()));
        double radius = Maths.lerp(random.nextDouble(), tier.minRadius(), tier.maxRadius());
        double heading = air.windAngle() + (random.nextDouble() - 0.5) * 0.5;
        double speed = 3.0 + 5.0 * random.nextDouble();

        // The path passes the player at a small distance to the side, not always exactly overhead.
        double sideways = (random.nextDouble() - 0.5) * radius * 0.8;
        double upwind = radius * (0.9 + 0.5 * random.nextDouble());
        double x = target.x() - Math.cos(heading) * upwind - Math.sin(heading) * sideways;
        double z = target.z() - Math.sin(heading) * upwind + Math.cos(heading) * sideways;

        double lifetime = 2.6 * radius / speed;
        return new StormCell(nextId++, tier, x, z, Math.cos(heading) * speed, Math.sin(heading) * speed,
                radius, 0.0, Maths.clamp(lifetime, 90.0, 420.0));
    }

    private double strengthFor(WeatherType type, double intensity) {
        double base = switch (type) {
            case THUNDERSTORM -> 0.05;
            case SEVERE_THUNDERSTORM -> 0.42;
            case TORNADO -> 0.55;
            case SUPERSTORM -> 0.78;
            default -> 0.0;
        };
        return Maths.clamp(base + intensity * 0.28 + random.nextDouble() * 0.16, 0.0, 0.999);
    }
}
