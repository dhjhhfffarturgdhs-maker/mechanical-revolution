package dev.dynamicnature.test;

import dev.dynamicnature.configuration.SceneQuality;
import dev.dynamicnature.registry.ModEntities;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Takes pictures of an ordinary world at sunset, in storms and with a tornado, without and with the built-in shaders. */
@SuppressWarnings("UnstableApiUsage")
public class StormsClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        Scenery.visit(context, (scenery, server) -> {
            Viewpoint place = scenery.west();
            scenery.go(place, 2);
            scenery.weather("summer", 50, "clear 0.4", 12300, 1200);
            scenery.picture("sunset", SceneQuality.MEDIUM);
            scenery.weather("summer", 50, "thunderstorm 0.8", 6000, 1200);
            scenery.picture("thunderstorm", SceneQuality.MEDIUM);
            scenery.weather("summer", 50, "superstorm 1", 6000, 1200);
            scenery.picture("superstorm", SceneQuality.MEDIUM);

            scenery.weather("summer", 50, "tornado 1", 6000, 1200);
            server.runCommand("kill @e[type=dynamicnature:tornado]");
            server.runCommand("summon dynamicnature:tornado " + place.ahead(70.0));
            // Until the funnel has reached the ground.
            context.waitTicks(500);
            double[] funnel = server.computeOnServer(running -> running.overworld().getEntities(ModEntities.TORNADO, one -> !one.isRemoved())
                    .stream().findFirst().map(one -> new double[] {one.getX(), one.getZ(), one.strength()}).orElse(null));
            Stage.check(funnel != null, "the tornado is gone");
            System.out.println("the tornado is at " + funnel[0] + ", " + funnel[1] + ", strength " + funnel[2]);
            server.runCommand(place.lookingAt(funnel[0], funnel[1], -14));
            context.waitTicks(10);
            scenery.picture("tornado", SceneQuality.MEDIUM);
            server.runCommand("kill @e[type=dynamicnature:tornado]");

            scenery.go(place, 2);
            scenery.weather("autumn", 50, "clear 0.4", 8000, 1200);
            scenery.picture("autumn-day-high", SceneQuality.HIGH);
            scenery.picture("autumn-day-low", SceneQuality.LOW);
        });
    }
}
