package dev.dynamicnature.environment;

import dev.dynamicnature.configuration.NatureSettings;
import dev.dynamicnature.simulation.NatureSnapshot;
import dev.dynamicnature.tornado.TornadoEntity;
import dev.dynamicnature.weather.Wind;
import dev.dynamicnature.weather.WindGusts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Pushes animals, monsters and items in a storm. Players are missing here on purpose: a player's own computer decides
 * how the player moves, so the client applies the same formula to its player (see {@code ClientWind}).
 */
public final class WindForces {
    /** Forces are applied every second tick, twice as strong. Nobody sees the difference, but it saves half the work. */
    private static final int INTERVAL = 2;
    private static final double ITEM_WEIGHT = 0.25;

    private WindForces() {}

    public static void tick(ServerLevel level, NatureSnapshot nature, NatureSettings settings) {
        if (!settings.environment().windMovesEntities() || level.getGameTime() % INTERVAL != 0) return;
        double gust = WindGusts.factor(level.getGameTime() / 20.0);
        if (nature.strongestWind() * gust <= WindPush.NOTICEABLE) return;

        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof Player || entity instanceof TornadoEntity || entity.isPassenger() || entity.isNoGravity()) continue;
            Wind wind = nature.windAt(entity.getX(), entity.getZ());
            double weight = entity instanceof ItemEntity ? ITEM_WEIGHT : WindPush.weight(entity.getBbWidth(), entity.getBbHeight());
            double push = WindPush.acceleration(wind.speed() * gust, weight) * INTERVAL;
            // The sky check is the expensive part, so it comes last.
            if (push > 0.0005 && level.canSeeSky(entity.blockPosition())) {
                entity.push(Math.cos(wind.angle()) * push, 0.0, Math.sin(wind.angle()) * push);
            }
        }
    }
}
