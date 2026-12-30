package dev.dynamicnature.storms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.dynamicnature.weather.AirState;
import dev.dynamicnature.weather.WeatherState;
import dev.dynamicnature.weather.WeatherType;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class StormManagerTest {
    private static final AirState AIR = new AirState(0.8, 995, 14, 0.5, 0.7);
    private static final List<StormManager.Spot> PLAYERS = List.of(new StormManager.Spot(1000, -500));

    private static WeatherState state(WeatherType type) {
        return new WeatherState(type, 1.0, type, 1.0, 1000, 1_000_000, 200);
    }

    @Test
    void cellsOnlyExistInStorms() {
        StormManager manager = new StormManager(new Random(1), List.of());
        for (int i = 0; i < 600; i++) manager.tick(1.0, state(WeatherType.LIGHT_RAIN), AIR, PLAYERS);
        assertEquals(0, manager.cells().size());
        for (int i = 0; i < 600; i++) manager.tick(1.0, state(WeatherType.SEVERE_THUNDERSTORM), AIR, PLAYERS);
        assertTrue(!manager.cells().isEmpty(), "a severe storm without storm cells");
        for (int i = 0; i < 600; i++) manager.tick(1.0, state(WeatherType.CLEAR), AIR, PLAYERS);
        assertEquals(0, manager.cells().size());
    }

    @Test
    void stormsReachThePlayersAndMoveOn() {
        StormManager manager = new StormManager(new Random(2), List.of());
        double strongest = 0.0;
        for (int i = 0; i < 3600; i++) {
            manager.tick(1.0, state(WeatherType.THUNDERSTORM), AIR, PLAYERS);
            for (StormCell cell : manager.cells()) {
                strongest = Math.max(strongest, cell.influence(1000, -500) * cell.power());
                assertTrue(Math.hypot(cell.velocityX(), cell.velocityZ()) < 30, "a storm races");
            }
        }
        assertTrue(strongest > 0.5, "in one hour no storm came close: " + strongest);
    }

    @Test
    void lifeAndDeathAreGradual() {
        StormCell cell = new StormCell(1, StormTier.STRONG, 0, 0, 3, 0, 200, 0, 400);
        double last = cell.power();
        assertEquals(0.0, last, 1.0e-6);
        for (int i = 0; i < 260; i++) {
            if (i == 200) cell = cell.fadeOut(40.0);
            cell = cell.advance(1.0);
            assertTrue(Math.abs(cell.power() - last) < 0.06, "power jumps at second " + i);
            last = cell.power();
        }
        assertTrue(cell.isOver(), "a fading storm must end");
    }

    @Test
    void lightningFollowsTheThunder() {
        assertEquals(0.0, LightningModel.strikesPerMinute(0.0, 1.0), 1.0e-9);
        assertEquals(0.0, LightningModel.strikesPerMinute(1.0, 0.0), 1.0e-9);
        assertTrue(LightningModel.strikesPerMinute(1.0, 1.0) > 3 * LightningModel.strikesPerMinute(0.4, 1.0), "strong storms need more lightning");
    }
}
