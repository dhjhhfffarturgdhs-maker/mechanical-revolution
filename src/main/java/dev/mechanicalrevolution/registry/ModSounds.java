package dev.mechanicalrevolution.registry;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

import dev.mechanicalrevolution.MechanicalRevolution;

/** Sound events. The files behind them are listed in {@code sounds.json}. */
public final class ModSounds {
	public static final SoundEvent WRENCH_USE = register("item.wrench.use");
	public static final SoundEvent FORGE_HAMMER_STRIKE = register("item.forge_hammer.strike");

	private ModSounds() {
	}

	private static SoundEvent register(String name) {
		Identifier id = MechanicalRevolution.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	/** Loads this class so that everything above is registered. */
	public static void initialize() {
	}
}
