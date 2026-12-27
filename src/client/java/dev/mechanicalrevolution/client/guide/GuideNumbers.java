package dev.mechanicalrevolution.client.guide;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;

import dev.mechanicalrevolution.block.aviation.AircraftPartBlock;
import dev.mechanicalrevolution.block.kinetic.AxlePartBlock;
import dev.mechanicalrevolution.block.kinetic.KineticBlock;
import dev.mechanicalrevolution.machine.MachineKind;
import dev.mechanicalrevolution.mechanics.MechanicalSpec;
import dev.mechanicalrevolution.registry.ModBlocks;

/** Properties of a block, taken from the code that uses them, so that the encyclopedia can never be out of date. */
final class GuideNumbers {
	private GuideNumbers() {
	}

	private static String number(double value) {
		return value >= 10 || value == Math.rint(value) ? Long.toString(Math.round(value)) : Double.toString(Math.round(value * 100) / 100.0);
	}

	private static Component line(String name, double value) {
		return Component.translatable(GuidePage.KEY + "number." + name, number(value));
	}

	static List<Component> of(Block block) {
		List<Component> lines = new ArrayList<>();

		if (block instanceof KineticBlock kinetic) {
			MechanicalSpec spec = kinetic.mechanicalSpec(block.defaultBlockState());

			String name = BuiltInRegistries.BLOCK.getKey(block).getPath();

			for (MachineKind kind : MachineKind.values()) {
				if (kind.id().equals(name)) {
					lines.add(line("working_torque", kind.torque()));
				}
			}

			lines.add(line("max_rpm", spec.maxRpm()));
			lines.add(line("max_torque", spec.maxTorque()));

			if (block instanceof AxlePartBlock part) {
				if (part.design().gear() != null) {
					lines.add(line("teeth", part.design().gear().teeth()));
				}

				if (block == ModBlocks.FLYWHEEL) {
					lines.add(line("inertia", spec.inertia()));
				}
			}
		}

		if (block instanceof AircraftPartBlock part) {
			lines.add(line("mass", part.kind().mass()));
		}

		return lines;
	}
}
