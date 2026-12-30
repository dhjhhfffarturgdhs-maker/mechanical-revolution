package dev.dynamicnature.temperature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.dynamicnature.DynamicNature;
import dev.dynamicnature.configuration.NatureSettings;
import dev.dynamicnature.networking.Network;
import dev.dynamicnature.registry.ModTags;
import dev.dynamicnature.simulation.NatureSnapshot;
import dev.dynamicnature.simulation.ServerNature;
import dev.dynamicnature.util.Maths;
import dev.dynamicnature.weather.ClimateZone;
import dev.dynamicnature.weather.WeatherSample;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;

/** Measures the temperature of every player once per second and applies the consequences. Runs on the server. */
public final class TemperatureSystem {
    private static final int INTERVAL = 20;
    /** Effects last a little longer than the interval, so that they do not flicker. */
    private static final int EFFECT_TICKS = 50;
    private static final int SECONDS_BETWEEN_DAMAGE = 3;
    private static final double HOUSE_CELSIUS = 17.0;
    private static final double DRINK_RELIEF = 0.30;

    /** What is saved together with a player. After a death everything starts anew. */
    private record Body(double temperature, double wetness) {
        private static final Body COMFORTABLE = new Body(0.0, 0.0);
        private static final Codec<Body> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.optionalFieldOf("body", 0.0).forGetter(Body::temperature),
                Codec.DOUBLE.optionalFieldOf("wetness", 0.0).forGetter(Body::wetness)
        ).apply(instance, Body::new));
    }

    private static final AttachmentType<Body> BODY = AttachmentRegistry.createPersistent(DynamicNature.id("body"), Body.CODEC);

    /** The last reading every player was sent, to send only changes. */
    private static final Map<UUID, ClimateReading> SENT = new ConcurrentHashMap<>();

    private TemperatureSystem() {}

    /** Loads this class before the first player is, so that Fabric knows what {@link Body} is when it reads the save. */
    public static void register() {}

    public static void tick(ServerPlayer player) {
        // The id spreads the players over different ticks, so that a full server has no peak every second.
        if ((player.tickCount + player.getId()) % INTERVAL != 0 || !player.isAlive()) return;

        ServerNature nature = ServerNature.get(player.level());
        if (nature == null) {
            send(player, ClimateReading.NONE);
            return;
        }
        TemperatureRules rules = NatureSettings.get().temperature();
        boolean active = rules.enabled() && !player.isCreative() && !player.isSpectator();
        ClimateReading reading = measure(player, nature.snapshot(), rules, active);
        player.setAttached(BODY, new Body(reading.body(), reading.wetness()));
        if (active) applyConsequences(player, reading.stage(), rules);
        send(player, reading);
    }

    private static ClimateReading measure(ServerPlayer player, NatureSnapshot nature, TemperatureRules rules, boolean active) {
        ServerLevel level = player.level();
        BlockPos head = BlockPos.containing(player.getEyePosition());
        ClimateZone zone = LocalClimate.zone(level, head);
        double open = LocalClimate.openAir(level, head, zone, nature.date().blend());
        WeatherSample weather = nature.sample(zone, open, player.getX(), player.getZ());

        boolean sheltered = LocalClimate.isSheltered(level, head);
        double cover = LocalClimate.cover(level, head);
        double celsius = TemperatureModel.underground(open + weather.temperature(), cover, player.getY());
        // Walls and a roof keep a part of the warmth, even without a fire.
        if (sheltered && cover < 0.5) celsius = Maths.lerp(0.30, celsius, HOUSE_CELSIUS);
        double surroundings = NearbyHeat.at(level, player.blockPosition());
        celsius += surroundings;
        double feelsLike = TemperatureModel.feelsLike(celsius, sheltered ? 0.0 : weather.windSpeed(), nature.air().humidity());

        Body before = body(player);
        double wetness = wetness(player, before.wetness, sheltered, weather, surroundings);
        if (!active) return new ClimateReading(false, celsius, feelsLike, 0.0, wetness);

        Clothing clothing = Clothing.of(player);
        double target = BodyTemperature.target(feelsLike, clothing.cold(), clothing.heat(), wetness, rules.difficulty());
        // Running keeps warm, but it is no good idea in the heat.
        if (player.isSprinting()) target += target < 0.0 ? 0.12 : target > 0.0 ? 0.08 : 0.0;
        double body = BodyTemperature.step(before.temperature, target, INTERVAL / 20.0);
        return new ClimateReading(true, celsius, feelsLike, body, wetness);
    }

    private static double wetness(ServerPlayer player, double before, boolean sheltered, WeatherSample weather, double surroundings) {
        if (player.isInWater()) return 1.0;
        double change = surroundings > 4.0 ? -0.08 : -0.02;
        if (!sheltered) change += weather.rain() * 0.10 + weather.snow() * 0.025;
        return Maths.clamp01(before + change);
    }

    private static void applyConsequences(ServerPlayer player, BodyTemperature.Stage stage, TemperatureRules rules) {
        if (rules.effects()) {
            switch (stage) {
                case COLD -> {
                    effect(player, MobEffects.SLOWNESS, 0);
                    effect(player, MobEffects.MINING_FATIGUE, 0);
                }
                case FREEZING -> {
                    effect(player, MobEffects.SLOWNESS, 1);
                    effect(player, MobEffects.MINING_FATIGUE, 1);
                    effect(player, MobEffects.WEAKNESS, 0);
                }
                case HOT -> player.causeFoodExhaustion(0.30F);
                case HEAT_STROKE -> {
                    effect(player, MobEffects.SLOWNESS, 0);
                    effect(player, MobEffects.WEAKNESS, 0);
                    player.causeFoodExhaustion(0.70F);
                }
                default -> { }
            }
        }
        if (!rules.damage() || player.tickCount / INTERVAL % SECONDS_BETWEEN_DAMAGE != 0) return;
        ServerLevel level = player.level();
        if (stage == BodyTemperature.Stage.FREEZING) {
            player.hurtServer(level, level.damageSources().freeze(), 1.0F);
        } else if (stage == BodyTemperature.Stage.HEAT_STROKE) {
            player.hurtServer(level, heatStroke(level), 1.0F);
        }
    }

    private static void effect(ServerPlayer player, Holder<MobEffect> effect, int amplifier) {
        player.addEffect(new MobEffectInstance(effect, EFFECT_TICKS, amplifier, true, false, true));
    }

    private static DamageSource heatStroke(ServerLevel level) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(ModTags.HEAT_STROKE));
    }

    /** Cold drinks help against heat, hot soups against cold. Which items count is decided by two item tags. */
    public static void onConsumed(ServerPlayer player, ItemStack stack) {
        Body now = body(player);
        if (now.temperature > 0.0 && stack.is(ModTags.REFRESHING)) {
            player.setAttached(BODY, new Body(Math.max(0.0, now.temperature - DRINK_RELIEF), now.wetness));
        } else if (now.temperature < 0.0 && stack.is(ModTags.WARMING)) {
            player.setAttached(BODY, new Body(Math.min(0.0, now.temperature + DRINK_RELIEF), now.wetness));
        }
    }

    private static Body body(ServerPlayer player) {
        return player.getAttachedOrElse(BODY, Body.COMFORTABLE);
    }

    private static void send(ServerPlayer player, ClimateReading reading) {
        ClimateReading last = SENT.get(player.getUUID());
        if (last != null && !reading.differsFrom(last)) return;
        SENT.put(player.getUUID(), reading);
        Network.sendClimate(player, reading);
    }

    /** The last measurement of a player, for the command. */
    public static ClimateReading lastReading(ServerPlayer player) {
        return SENT.getOrDefault(player.getUUID(), ClimateReading.NONE);
    }

    /** Forces a new packet, for example after a change of the dimension or when a player leaves. */
    public static void forget(ServerPlayer player) {
        SENT.remove(player.getUUID());
    }
}
