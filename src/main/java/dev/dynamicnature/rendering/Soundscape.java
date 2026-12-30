package dev.dynamicnature.rendering;

import dev.dynamicnature.configuration.ClientSettings;
import dev.dynamicnature.registry.ModSounds;
import dev.dynamicnature.rendering.LocalWeather.Value;
import dev.dynamicnature.seasons.SeasonBlend;
import dev.dynamicnature.tornado.TornadoEntity;
import dev.dynamicnature.util.Maths;
import dev.dynamicnature.weather.WindGusts;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** Mixes wind, rain, snow storm, insects, distant thunder and the roar of a tornado into one soundscape. */
final class Soundscape {
    private static final double TORNADO_HEARD_FROM = 260.0;

    private final Map<SoundEvent, LoopingSound> loops = new IdentityHashMap<>();
    private TornadoEntity loudest;
    private double loudness;

    /** Called by every tornado once per tick; the nearest one is heard. */
    void hear(TornadoEntity tornado, Vec3 listener) {
        double distance = tornado.position().distanceTo(listener);
        double heard = tornado.strength() * Math.pow(Maths.clamp01(1.0 - distance / TORNADO_HEARD_FROM), 1.6);
        if (heard > loudness) {
            loudest = tornado;
            loudness = heard;
        }
    }

    void tick(Minecraft minecraft, ClientLevel level) {
        ClientNature nature = ClientNature.get();
        LocalWeather weather = nature.weather();
        double seconds = level.getGameTime() / 20.0;
        double swing = WindGusts.swing(seconds);
        double wind = weather.windSpeed() * WindGusts.factor(seconds);
        double surface = weather.get(Value.SURFACE);
        // Walls swallow most of the noise, but a storm is still heard inside a house.
        double walls = Maths.lerp(weather.get(Value.OUTDOORS), 0.35, 1.0) * surface;

        play(minecraft, ModSounds.WIND, 0.55 * Maths.smooth(2.5, 12.0, wind) * (1.0 - 0.6 * Maths.smooth(15.0, 25.0, wind)) * walls,
                0.92 + 0.10 * swing);
        play(minecraft, ModSounds.STORM_WIND, 0.85 * Maths.smooth(12.0, 30.0, wind) * walls, 0.90 + 0.14 * swing);
        play(minecraft, ModSounds.HEAVY_RAIN, 0.75 * Maths.smooth(0.5, 1.0, weather.get(Value.RAIN)) * walls, 1.0);
        play(minecraft, ModSounds.BLIZZARD, 0.80 * Maths.smooth(0.45, 1.0, weather.get(Value.SNOW)) * Maths.smooth(6.0, 18.0, wind) * walls,
                0.95 + 0.08 * swing);
        play(minecraft, ModSounds.SUMMER_INSECTS, 0.35 * insects(level, nature, weather) * weather.get(Value.OUTDOORS), 1.0);
        tornado(minecraft);
        distantThunder(minecraft, level, weather, surface);
    }

    private void tornado(Minecraft minecraft) {
        LoopingSound sound = play(minecraft, ModSounds.TORNADO, loudness, 0.88 + 0.12 * loudness);
        if (sound != null && loudest != null) sound.placeAt(loudest.getX(), loudest.getY() + 8.0, loudest.getZ());
        loudest = null;
        loudness = 0.0;
    }

    /** Insects like warm, dry summer days with little wind. */
    private static double insects(ClientLevel level, ClientNature nature, LocalWeather weather) {
        if (!nature.isActive()) return 0.0;
        SeasonBlend season = nature.snapshot().date().blend();
        long time = Math.floorMod(level.getDayTime(), 24000L);
        double day = Maths.smooth(1500.0, 4500.0, time) * Maths.smooth(12800.0, 11000.0, time);
        double warm = Maths.smooth(19.0, 27.0, nature.climate().celsius());
        double calm = Maths.smooth(11.0, 5.0, weather.windSpeed()) * (1.0 - weather.precipitation());
        return Maths.clamp01(season.summer() + weather.get(Value.HEAT)) * day * warm * calm;
    }

    /** Sheet lightning on the horizon: a flash without a bolt, and a long roll some seconds later. */
    private static void distantThunder(Minecraft minecraft, ClientLevel level, LocalWeather weather, double surface) {
        double thunder = weather.get(Value.THUNDER);
        RandomSource random = level.getRandom();
        if (thunder < 0.12 || surface < 0.4 || random.nextDouble() > thunder * 0.006) return;
        level.setSkyFlashTime(2);
        float volume = (float) ((0.25 + 0.5 * thunder) * surface * ClientSettings.get().volume());
        SimpleSoundInstance roll = new SimpleSoundInstance(ModSounds.DISTANT_THUNDER, SoundSource.WEATHER, volume,
                0.8F + random.nextFloat() * 0.3F, random, minecraft.player.getX(), minecraft.player.getY() + 20.0, minecraft.player.getZ());
        minecraft.getSoundManager().playDelayed(roll, 30 + random.nextInt(70));
    }

    /** Sets the volume of a loop, and starts it if necessary. Returns {@code null} while there is nothing to hear. */
    private LoopingSound play(Minecraft minecraft, SoundEvent event, double volume, double pitch) {
        double wanted = Maths.clamp(volume * ClientSettings.get().volume(), 0.0, 1.0);
        LoopingSound sound = loops.get(event);
        if (sound != null && (sound.isStopped() || !minecraft.getSoundManager().isActive(sound))) {
            loops.remove(event);
            sound = null;
        }
        if (sound == null) {
            if (wanted < 0.02) return null;
            sound = new LoopingSound(event, minecraft.level.getRandom());
            loops.put(event, sound);
            minecraft.getSoundManager().play(sound);
        }
        sound.aim(wanted, pitch);
        return sound;
    }

    /** Fades everything out, for example when the world is left. */
    void silence() {
        loops.values().forEach(sound -> sound.aim(0.0, 1.0));
        loops.clear();
        loudest = null;
        loudness = 0.0;
    }
}
