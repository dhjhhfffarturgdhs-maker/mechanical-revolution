package dev.dynamicnature.tornado;

import dev.dynamicnature.configuration.NatureSettings;
import dev.dynamicnature.registry.ModEntities;
import dev.dynamicnature.simulation.NatureSnapshot;
import dev.dynamicnature.weather.WeatherType;
import java.util.List;
import java.util.Optional;
import java.util.random.RandomGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

/** Decides when and where a tornado touches down. */
public final class TornadoSpawner {
    private static final int ATTEMPTS = 12;
    private static final double NEAREST = 45.0;
    private static final double FARTHEST = 105.0;
    /** The last attempt is almost this share closer than the first one. */
    private static final double CLOSEST_SHARE = 0.6;
    /** Chance per second that a superstorm produces a tornado. */
    private static final double SUPERSTORM_CHANCE = 0.004;

    private TornadoSpawner() {}

    /** Called once per step of the simulation. The normal way to a tornado is the weather type of the same name. */
    public static void step(ServerLevel level, NatureSnapshot nature, NatureSettings settings, double seconds, RandomGenerator random) {
        if (nature.weather().type() != WeatherType.SUPERSTORM || !settings.weather().extremes()) return;
        double chance = SUPERSTORM_CHANCE * settings.weather().tornadoFrequency() * seconds;
        if (random.nextDouble() < chance) spawnSomewhere(level, nature, settings.tornado(), null, random);
    }

    /** Lets a tornado form near one of the players. Chance decides whom it meets. */
    public static Optional<TornadoEntity> spawnSomewhere(ServerLevel level, NatureSnapshot nature, TornadoRules rules,
                                                         @Nullable TornadoScale scale, RandomGenerator random) {
        List<ServerPlayer> players = level.players().stream().filter(player -> !player.isSpectator()).toList();
        if (players.isEmpty()) return Optional.empty();
        return spawnNear(players.get(random.nextInt(players.size())), nature, rules, scale, random);
    }

    /**
     * Lets a tornado form on the side of a player from which the wind comes, so that it moves towards the player.
     *
     * @param scale the size, or {@code null} for a random one that fits the storm
     */
    public static Optional<TornadoEntity> spawnNear(ServerPlayer player, NatureSnapshot nature, TornadoRules rules,
                                                    @Nullable TornadoScale scale, RandomGenerator random) {
        ServerLevel level = player.level();
        if (active(level).size() >= rules.maxActive()) return Optional.empty();

        double wind = nature.windAt(player.getX(), player.getZ()).angle();
        TornadoScale size = scale != null ? scale : TornadoScale.pick(random, nature.weather().intensity());
        for (int i = 0; i < ATTEMPTS; i++) {
            double angle = wind + Math.PI + (random.nextDouble() - 0.5) * 1.6;
            // With a short simulation distance the world stands still not far from here. Then it has to be closer.
            double closer = 1.0 - CLOSEST_SHARE * i / ATTEMPTS;
            double distance = (NEAREST + size.coreRadius() + random.nextDouble() * (FARTHEST - NEAREST)) * closer;
            double x = player.getX() + Math.cos(angle) * distance;
            double z = player.getZ() + Math.sin(angle) * distance;
            if (!level.isPositionEntityTicking(BlockPos.containing(x, player.getY(), z))) continue;
            return spawnAt(level, x, z, size, wind, random);
        }
        return Optional.empty();
    }

    /** @param heading direction of the path in radians */
    public static Optional<TornadoEntity> spawnAt(ServerLevel level, double x, double z, TornadoScale scale, double heading, RandomGenerator random) {
        TornadoEntity tornado = ModEntities.TORNADO.create(level, EntitySpawnReason.EVENT);
        if (tornado == null) return Optional.empty();
        BlockPos foot = BlockPos.containing(x, 0.0, z);
        tornado.snapTo(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, foot.getX(), foot.getZ()), z);
        tornado.start(new TornadoTrack(scale, random.nextLong(), x, z, heading, 0.0, scale.lifetimeSeconds(random)));
        return level.addFreshEntity(tornado) ? Optional.of(tornado) : Optional.empty();
    }

    /** Removes tornadoes in parts of the world that all players have left. */
    public static void removeLeftBehind(ServerLevel level) {
        for (TornadoEntity tornado : active(level)) {
            if (tornado.isLeftBehind()) tornado.discard();
        }
    }

    public static List<? extends TornadoEntity> active(ServerLevel level) {
        return level.getEntities(ModEntities.TORNADO, tornado -> !tornado.isRemoved());
    }

    public static int dissipateAll(ServerLevel level) {
        List<? extends TornadoEntity> tornadoes = active(level);
        tornadoes.forEach(TornadoEntity::dissipate);
        return tornadoes.size();
    }
}
