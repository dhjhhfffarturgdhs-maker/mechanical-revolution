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

	public static final SoundEvent PART_BREAK = register("block.part.break");
	public static final SoundEvent OVERLOAD = register("block.network.overload");
	public static final SoundEvent STEAM = register("block.boiler.steam");
	public static final SoundEvent STEAM_ENGINE = register("block.steam_engine.stroke");
	public static final SoundEvent ENGINE = register("block.engine.run");
	public static final SoundEvent TRAIN_HORN = register("entity.train.horn");
	public static final SoundEvent RAIL_CLACK = register("entity.train.clack");
	public static final SoundEvent PRESS = register("block.press.strike");
	public static final SoundEvent GRIND = register("block.machine.grind");
	public static final SoundEvent SAW = register("block.saw.cut");
	public static final SoundEvent CLUNK = register("block.machine.clunk");
	public static final SoundEvent TAPE = register("block.packer.tape");
	public static final SoundEvent SCREW = register("block.assembler.screw");
	public static final SoundEvent HUM = register("block.electric.hum");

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
