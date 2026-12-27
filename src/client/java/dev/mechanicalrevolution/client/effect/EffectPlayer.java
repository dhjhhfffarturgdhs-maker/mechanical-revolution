package dev.mechanicalrevolution.client.effect;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

import org.jetbrains.annotations.Nullable;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import dev.mechanicalrevolution.client.MechanicalRevolutionClient;
import dev.mechanicalrevolution.config.ClientConfig;
import dev.mechanicalrevolution.network.ClientBridge;
import dev.mechanicalrevolution.network.EffectPayloads;

/** Plays the sounds and shows the particles of machines, as loud and as many as the player likes. */
public final class EffectPlayer {
	private EffectPlayer() {
	}

	public static void initialize() {
		ClientBridge.setEffects(EffectPlayer::wishes);
		ClientPlayNetworking.registerGlobalReceiver(EffectPayloads.Noise.TYPE, (noise, context) -> play(context.client().level, noise));
		ClientPlayNetworking.registerGlobalReceiver(EffectPayloads.Burst.TYPE, (burst, context) -> show(context.client().level, burst));
	}

	private static ClientBridge.Effects wishes() {
		ClientConfig config = MechanicalRevolutionClient.config();
		return new ClientBridge.Effects(config.machineVolume() / 100.0F, config.particles() / 100.0F);
	}

	private static void play(@Nullable ClientLevel level, EffectPayloads.Noise noise) {
		float volume = noise.volume() * wishes().volume();

		if (level != null && volume > 0) {
			level.playLocalSound(noise.at().x, noise.at().y, noise.at().z, noise.sound(), SoundSource.BLOCKS, volume, noise.pitch(), false);
		}
	}

	private static void show(@Nullable ClientLevel level, EffectPayloads.Burst burst) {
		if (level == null) {
			return;
		}

		RandomSource random = level.getRandom();
		double wanted = burst.count() * wishes().particles();
		// A rest of half a particle becomes a whole one half of the time.
		int count = (int) Math.floor(wanted + random.nextDouble());

		for (int particle = 0; particle < count; particle++) {
			level.addParticle(burst.particle(), burst.at().x + random.nextGaussian() * burst.spread().x,
					burst.at().y + random.nextGaussian() * burst.spread().y, burst.at().z + random.nextGaussian() * burst.spread().z,
					random.nextGaussian() * burst.speed(), random.nextGaussian() * burst.speed(), random.nextGaussian() * burst.speed());
		}
	}
}
