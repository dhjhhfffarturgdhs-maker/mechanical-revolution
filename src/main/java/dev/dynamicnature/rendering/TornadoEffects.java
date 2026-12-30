package dev.dynamicnature.rendering;

import dev.dynamicnature.configuration.ClientSettings;
import dev.dynamicnature.particles.DriftParticle;
import dev.dynamicnature.particles.NatureParticles;
import dev.dynamicnature.particles.VortexParticle;
import dev.dynamicnature.particles.WeatherParticle;
import dev.dynamicnature.registry.ModParticles;
import dev.dynamicnature.shaders.ShaderSupport;
import dev.dynamicnature.shaders.scene.SceneShaders;
import dev.dynamicnature.tornado.TornadoEntity;
import dev.dynamicnature.tornado.TornadoField;
import dev.dynamicnature.tornado.TornadoForces;
import dev.dynamicnature.util.Colors;
import dev.dynamicnature.util.Maths;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * What a tornado does on the client, apart from its funnel: whirling dust and debris, the rotating cloud above it, and
 * the pull on the own player.
 */
final class TornadoEffects {
    private static final double SEEN_FROM = 180.0;
    private static final double FELT_FROM = 150.0;
    private static final int EARTH = 0xFF7A6148;

    private double closest;

    /** Called by every tornado once per tick. */
    void tick(TornadoEntity tornado) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || !(tornado.level() instanceof ClientLevel level)) return;

        double distance = Math.hypot(player.getX() - tornado.getX(), player.getZ() - tornado.getZ());
        double strength = tornado.strength();
        closest = Math.max(closest, strength * Maths.smooth(FELT_FROM, 12.0, distance));
        if (distance < SEEN_FROM) {
            RandomSource random = level.getRandom();
            double share = strength * Maths.smooth(SEEN_FROM, 40.0, distance);
            debris(level, tornado, share, random);
            // The built-in shaders paint clouds down to the funnel. In front of them a single cloud would look like cardboard.
            boolean simpleSky = ShaderSupport.useCompatibleEffects() || SceneShaders.drawsClouds();
            if (ClientSettings.get().stormClouds() && !simpleSky && level.getSkyFlashTime() == 0) wallCloud(minecraft, tornado, strength, random);
        }
        pull(player, tornado);
    }

    /** Hands the closeness of the nearest tornado to the sky, the sound and the camera, and starts a new round. */
    void finishTick() {
        ClientNature.get().aimTornado(closest);
        closest = 0.0;
    }

    /** The ring of dust and fragments around the foot. Its colour comes from the ground the tornado is moving over. */
    private static void debris(ClientLevel level, TornadoEntity tornado, double share, RandomSource random) {
        double core = tornado.scale().coreRadius();
        int count = AmbientEffects.attempts((3.0 + core * 1.1) * share * tornado.touchdown(1.0F), random);
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Maths.TWO_PI;
            double radius = core * (0.5 + random.nextDouble() * 1.6);
            double x = tornado.getX() + Math.cos(angle) * radius;
            double z = tornado.getZ() + Math.sin(angle) * radius;
            int blockX = (int) Math.floor(x);
            int blockZ = (int) Math.floor(z);
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, blockX, blockZ);
            BlockPos below = new BlockPos(blockX, ground - 1, blockZ);
            BlockState state = level.getBlockState(below);
            // Under the grass there is earth, and that is what flies.
            int color = state.is(BlockTags.DIRT) ? EARTH : state.getMapColor(level, below).col | 0xFF000000;

            boolean dust = random.nextInt(3) != 0;
            WeatherParticle particle = NatureParticles.spawn(ModParticles.DEBRIS, x, ground + random.nextDouble() * 1.5, z);
            if (!(particle instanceof VortexParticle vortex)) continue;
            vortex.around(tornado, dust ? 0.30 : 0.14);
            if (dust) {
                vortex.color(Colors.scaleRgb(color, 0.75 + random.nextDouble() * 0.40)).size(1.6 + core * 0.22 + random.nextDouble() * 1.6).opacity(0.62);
            } else {
                vortex.color(Colors.scaleRgb(color, 0.7)).size(0.18 + random.nextDouble() * 0.35);
            }
        }
    }

    /** The low, turning cloud from which the funnel hangs. */
    private static void wallCloud(Minecraft minecraft, TornadoEntity tornado, double strength, RandomSource random) {
        int sky = AmbientEffects.skyColor(minecraft);
        double height = TornadoRenderer.visibleHeight(tornado);
        double radius = TornadoField.radiusAt(1.0, tornado.scale().coreRadius());
        int count = AmbientEffects.attempts(0.7 * strength, random);
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Maths.TWO_PI;
            double distance = radius * (0.2 + random.nextDouble() * 1.3);
            WeatherParticle cloud = NatureParticles.spawn(ModParticles.STORM_CLOUD,
                    tornado.getX() + Math.cos(angle) * distance, tornado.getY() + height * (0.92 + random.nextDouble() * 0.12),
                    tornado.getZ() + Math.sin(angle) * distance);
            if (!(cloud instanceof DriftParticle drifting)) continue;
            // The inner part turns faster, as in a real supercell.
            drifting.orbiting(tornado, 0.045 * strength * radius / (radius + distance));
            drifting.color(Colors.scaleRgb(sky, 0.55 + random.nextDouble() * 0.35)).size(radius * (0.7 + random.nextDouble() * 0.5))
                    .lasting(150).fading(45, 60).opacity(0.75);
        }
    }

    /** The own player is moved by the own computer, with the same formula that the server uses for all other creatures. */
    private static void pull(LocalPlayer player, TornadoEntity tornado) {
        if (!ClientNature.get().snapshot().tuning().tornadoLiftPlayers()) return;
        if (!ClientWind.mayMove(player) || tornado.touchdown(1.0F) < 0.55F) return;
        TornadoForces.drag(player, tornado.windAt(player.getX(), player.getY(), player.getZ()));
    }
}
