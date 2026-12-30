package dev.dynamicnature.test;

import dev.dynamicnature.configuration.SceneQuality;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Takes pictures of an ordinary world through a year, without and with the built-in shaders. */
@SuppressWarnings("UnstableApiUsage")
public class SeasonsClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        Scenery.visit(context, (scenery, server) -> {
            scenery.go(scenery.east(), 4);
            scenery.weather("summer", 50, "clear 0.3", 3000, 1200);
            scenery.picture("summer-day", SceneQuality.MEDIUM);
            scenery.weather("autumn", 60, "clear 0.4", 700, 1200);
            scenery.picture("autumn-morning", SceneQuality.MEDIUM);
            scenery.weather("spring", 50, "rain 0.9", 5000, 2500);
            scenery.picture("spring-rain", SceneQuality.MEDIUM);
            scenery.weather("spring", 50, "clear 0.4", 9800, 1200);
            scenery.picture("after-the-rain", SceneQuality.MEDIUM);
            scenery.weather("winter", 50, "snowfall 1", 4000, 6000);
            scenery.picture("winter-snowfall", SceneQuality.MEDIUM);
            scenery.weather("winter", 50, "clear 0.3", 18000, 1200);
            scenery.picture("winter-night", SceneQuality.MEDIUM);
            scenery.weather("winter", 50, "clear 0.3", 2500, 100);
            scenery.picture("winter-day", SceneQuality.MEDIUM);
        });
    }
}
