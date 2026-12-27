package dev.mechanicalrevolution.client.render;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import dev.mechanicalrevolution.block.MovingPartBlock.Part;
import dev.mechanicalrevolution.blockentity.electric.InsulatorBlockEntity;
import dev.mechanicalrevolution.blockentity.electric.SolarBlockEntity;
import dev.mechanicalrevolution.power.WireCurve;
import dev.mechanicalrevolution.registry.ModBlocks;

/** Wires between insulators and solar panels that follow the sun. */
final class ElectricLayouts {
	/** Height of the axle on which the large panel turns. */
	private static final float AXLE = 22.0F / 16;

	private ElectricLayouts() {
	}

	static void initialize() {
		MovingPartRenderer.setLayout(ElectricLayouts::wires, ModBlocks.INSULATOR);
		MovingPartRenderer.<SolarBlockEntity>setLayout((solar, partial, parts) -> parts.add(Part.SOLAR_WING, PartCollector.uncentred(
				new Matrix4f().translation(0.5F, AXLE, 0.5F).rotateZ((float) solar.tilt()))), ModBlocks.SOLAR_TRACKER);
	}

	/** Both ends know the wire, but only one of them draws it. */
	private static void wires(InsulatorBlockEntity insulator, float partial, PartCollector parts) {
		for (BlockPos other : insulator.wires()) {
			if (insulator.getBlockPos().compareTo(other) < 0) {
				wire(insulator.head(), insulator.curve(other), parts);
			}
		}
	}

	private static void wire(Vec3 start, WireCurve curve, PartCollector parts) {
		int count = curve.parts();
		WireCurve.Point from = curve.point(0);

		for (int part = 1; part <= count; part++) {
			WireCurve.Point to = curve.point((double) part / count);
			Vector3f way = new Vector3f((float) (to.x() - from.x()), (float) (to.y() - from.y()), (float) (to.z() - from.z()));
			// The model is one block long and points to the south.
			parts.add(Part.WIRE, new Matrix4f().translation((float) (start.x + from.x()), (float) (start.y + from.y()), (float) (start.z + from.z()))
					.rotate(new Quaternionf().rotationTo(new Vector3f(0, 0, 1), way)).scale(1, 1, way.length()).translate(-0.5F, -0.5F, 0));
			from = to;
		}
	}
}
