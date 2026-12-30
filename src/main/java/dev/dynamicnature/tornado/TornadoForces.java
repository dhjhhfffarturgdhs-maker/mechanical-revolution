package dev.dynamicnature.tornado;

import dev.dynamicnature.environment.WindPush;
import dev.dynamicnature.registry.ModTags;
import dev.dynamicnature.util.Maths;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Lets a tornado drag living things, items and flying blocks along with its wind. */
public final class TornadoForces {
    /** Slower wind (in metres per second) does not lift anything. */
    private static final double WEAKEST_WIND = 9.0;
    /** Share of the difference between wind and body that is caught up per tick. */
    private static final double GRIP = 0.095;
    /** Blocks per tick. Real tornado speeds would throw everything out of the loaded world. */
    private static final double FASTEST = 1.7;
    private static final int TICKS_BETWEEN_DAMAGE = 10;

    private TornadoForces() {}

    /** Server: pulls in everything except players, and hurts everything in the core. */
    static void pullAll(ServerLevel level, TornadoEntity tornado, TornadoRules rules) {
        TornadoScale scale = tornado.scale();
        double reach = TornadoField.reach(scale.coreRadius());
        AABB area = new AABB(tornado.getX() - reach, tornado.getY() - 5.0, tornado.getZ() - reach,
                tornado.getX() + reach, tornado.getY() + scale.height(), tornado.getZ() + reach);

        for (Entity entity : level.getEntities(tornado, area, TornadoForces::canBeMoved)) {
            boolean isPlayer = entity instanceof Player;
            if (isPlayer ? !rules.liftPlayers() : !rules.liftEntities()) continue;

            TornadoField.Flow wind = tornado.windAt(entity.getX(), entity.getY(), entity.getZ());
            if (entity instanceof ServerPlayer player) {
                // The client of a player moves the player itself, with the same formula. Most servers throw out whoever floats
                // for more than four seconds, but this flight is no cheating.
                if (speed(wind) >= WEAKEST_WIND) player.connection.aboveGroundTickCount = 0;
            } else {
                drag(entity, wind);
            }
            if (wind.y() > WEAKEST_WIND) entity.resetFallDistance();
            hurt(level, tornado, entity, rules);
        }
    }

    /** Changes the movement of a body so that it follows the wind. Light things follow faster. */
    public static void drag(Entity entity, TornadoField.Flow wind) {
        double speed = speed(wind);
        if (speed < WEAKEST_WIND) return;

        double grip = GRIP * Maths.smooth(WEAKEST_WIND, WEAKEST_WIND * 3.0, speed)
                / Math.max(0.6, Math.sqrt(WindPush.weight(entity.getBbWidth(), entity.getBbHeight())));
        // From blocks per second to blocks per tick, limited to a speed the game can handle.
        double toTicks = Math.min(1.0 / 20.0, FASTEST / speed);
        Vec3 movement = entity.getDeltaMovement();
        entity.setDeltaMovement(
                movement.x + (wind.x() * toTicks - movement.x) * grip,
                movement.y + (wind.y() * toTicks - movement.y) * grip + (wind.y() > WEAKEST_WIND ? 0.03 : 0.0),
                movement.z + (wind.z() * toTicks - movement.z) * grip);
    }

    private static double speed(TornadoField.Flow wind) {
        return Math.sqrt(wind.x() * wind.x() + wind.y() * wind.y() + wind.z() * wind.z());
    }

    /** Things without weight, paintings, passengers and people who fly in creative mode are left alone. */
    public static boolean canBeMoved(Entity entity) {
        if (entity instanceof TornadoEntity || entity instanceof LightningBolt || entity instanceof HangingEntity) return false;
        if (entity instanceof Player player) return !player.isSpectator() && !player.getAbilities().flying;
        return !entity.noPhysics && !entity.isPassenger() && !entity.isNoGravity();
    }

    private static void hurt(ServerLevel level, TornadoEntity tornado, Entity entity, TornadoRules rules) {
        if (rules.damage() <= 0.0 || tornado.tickCount % TICKS_BETWEEN_DAMAGE != 0 || !(entity instanceof LivingEntity)) return;
        TornadoScale scale = tornado.scale();
        double distance = Math.hypot(entity.getX() - tornado.getX(), entity.getZ() - tornado.getZ());
        if (distance > scale.coreRadius() * 1.5) return;

        double amount = (1.0 + scale.ordinal() * 0.8) * tornado.strength() * rules.damage();
        DamageSource source = new DamageSource(
                level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(ModTags.TORNADO_DAMAGE), tornado);
        entity.hurtServer(level, source, (float) amount);
    }
}
