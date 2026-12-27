package dev.mechanicalrevolution.client.render;

import java.util.List;

import org.joml.Matrix4f;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.RenderShape;

import dev.mechanicalrevolution.block.MovingPartBlock.Part;
import dev.mechanicalrevolution.blockentity.machine.BuilderBlockEntity;
import dev.mechanicalrevolution.blockentity.machine.MachineBlockEntity;
import dev.mechanicalrevolution.client.kinetic.ClientKinetics;
import dev.mechanicalrevolution.construction.BuildingBlocks;
import dev.mechanicalrevolution.construction.Plan;
import dev.mechanicalrevolution.registry.ModBlocks;

/** Moving parts of the machines and the items lying inside them. */
final class MachineLayouts {
	private static final float PIXEL = 1.0F / 16;
	private static final float PREVIEW_SIZE = 0.55F;

	private MachineLayouts() {
	}

	/** Draws what is special about a machine. The matrix has its origin in the centre and its front to the south. */
	@FunctionalInterface
	private interface Inside {
		void collect(MachineBlockEntity machine, double angle, Matrix4f base, PartCollector parts);
	}

	static void initialize() {
		layout((machine, angle, base, parts) -> {
			double stroke = machine.isBusy() ? 0.5 - 0.5 * Math.cos(angle) : 0;
			part(parts, Part.PRESS_HEAD, base, 0, (float) (-4.6 * stroke), 0);
			lyingItem(parts, machine.shownItem(), base, -2.2F);
		}, ModBlocks.PRESS);
		layout((machine, angle, base, parts) -> {
			parts.add(Part.SAW_BLADE, PartCollector.uncentred(at(base, 0, 1, 4).rotateX((float) wrap(angle * 4))
					.rotateZ((float) (-Math.PI / 2))));
			lyingItem(parts, machine.shownItem(), base, 3.3F);
		}, ModBlocks.SAW);
		layout((machine, angle, base, parts) -> {
			float dip = machine.isBusy() ? (float) Math.sin(angle * 0.5) : 1;
			parts.add(Part.WHISK, PartCollector.uncentred(at(base, 0, dip, 0).rotateY((float) wrap(angle * 1.5))));
		}, ModBlocks.MIXER);
		layout((machine, angle, base, parts) -> {
			for (int side = -1; side <= 1; side += 2) {
				parts.add(Part.ROLLER, PartCollector.uncentred(at(base, 0, 3.6F, side * 3.4F).rotateX((float) wrap(side * angle))
						.rotateZ((float) (-Math.PI / 2))));
			}

			lyingItem(parts, machine.shownItem(), base, 7.2F);
		}, ModBlocks.CRUSHER);
		layout((machine, angle, base, parts) -> parts.add(Part.IMPELLER,
				PartCollector.uncentred(at(base, 0, 5.4F, 0).rotateY((float) wrap(angle * 3)))), ModBlocks.INDUSTRIAL_FURNACE);
		layout((machine, angle, base, parts) -> parts.add(Part.DRUM, PartCollector.uncentred(at(base, 0, 0, 1.6F)
				.rotateZ((float) wrap(machine.isBusy() ? angle : 0)).rotateX((float) (Math.PI / 2)))), ModBlocks.WASHING_MACHINE);
		layout((machine, angle, base, parts) -> parts.add(Part.BOWL,
				PartCollector.uncentred(at(base, 0, 0, 0).rotateY((float) wrap(angle * 4)))), ModBlocks.CENTRIFUGE);
		layout((machine, angle, base, parts) -> {
			for (int side = -1; side <= 1; side += 2) {
				parts.add(Part.FORMING_ROLL, PartCollector.uncentred(at(base, 0, side * 2.3F, 3.6F)
						.rotateX((float) wrap(side * angle)).rotateZ((float) (-Math.PI / 2))));
			}
		}, ModBlocks.METAL_FORMER);
		layout((machine, angle, base, parts) -> {
			parts.add(Part.GRINDSTONE, PartCollector.uncentred(at(base, 0, 3.4F, 0).rotateX((float) wrap(angle * 2))
					.rotateZ((float) (-Math.PI / 2))));
			standingItem(parts, machine.shownItem(), at(base, 0, 6.5F, 5.6F).rotateX(0.6F), 0.3F);
		}, ModBlocks.INDUSTRIAL_GRINDER);
		layout((machine, angle, base, parts) -> {
			double stroke = machine.isBusy() ? 0.5 - 0.5 * Math.cos(angle) : 0;
			part(parts, Part.CRAFTING_HAND, base, 0, (float) (-2.8 * stroke), 0);
			lyingItem(parts, machine.shownItem(), base, 2.2F);
		}, ModBlocks.MECHANICAL_CRAFTER);
		layout((machine, angle, base, parts) -> {
			double stroke = machine.isBusy() ? 0.5 - 0.5 * Math.cos(angle * 0.7) : 0;
			part(parts, Part.NOZZLE, base, 0, (float) (-2.4 * stroke), 0);
			standingItem(parts, machine.shownItem(), at(base, 0, -2.4F, 0), 0.42F);
		}, ModBlocks.FILLER);
		layout((machine, angle, base, parts) -> {
			double stroke = machine.isBusy() ? 0.5 - 0.5 * Math.cos(angle * 0.8) : 0;
			parts.add(Part.SPINDLE, PartCollector.uncentred(at(base, 0, (float) (-3 * stroke), 0).rotateY((float) wrap(machine.isBusy() ? angle * 5 : 0))));
			lyingItem(parts, machine.shownItem(), base, -1.6F);
		}, ModBlocks.ASSEMBLER);
		layout((machine, angle, base, parts) -> parts.add(Part.REEL, PartCollector.uncentred(at(base, 0, 0, 6.5F)
				.rotateX((float) wrap(angle)).rotateZ((float) (-Math.PI / 2)))), ModBlocks.HARVESTER);

		MovingPartRenderer.setLayout(MachineLayouts::builder, ModBlocks.BUILDER);

		// These work on whatever is in front of them. Their shaft comes in from the back.
		MovingPartRenderer.<MachineBlockEntity>setLayout((machine, partial, parts) -> {
			Direction front = KineticLayouts.front(machine);
			KineticLayouts.axleEnds(machine, partial, parts);
			parts.spin(Part.DRILL_HEAD, front, ClientKinetics.angle(machine, partial) * 2);
		}, ModBlocks.DRILL);
		MovingPartRenderer.<MachineBlockEntity>setLayout((machine, partial, parts) -> {
			Direction front = KineticLayouts.front(machine);
			KineticLayouts.axleEnds(machine, partial, parts);
			parts.spin(Part.FAN_BLADES, front, ClientKinetics.angle(machine, partial) * 2);
		}, ModBlocks.FAN);
		MovingPartRenderer.<MachineBlockEntity>setLayout((machine, partial, parts) -> {
			KineticLayouts.axleEnds(machine, partial, parts);
			double angle = ClientKinetics.angle(machine, partial);
			float reach = machine.isBusy() ? (float) (0.5 - 0.5 * Math.cos(angle)) * 9 : 0;
			Matrix4f base = PartCollector.centred().mul(PartCollector.front(KineticLayouts.front(machine)));
			parts.add(Part.HAND, PartCollector.uncentred(at(base, 0, 0, reach).rotateX((float) (Math.PI / 2))));
			standingItem(parts, machine.shownItem(), at(base, 0, 0, reach + 9.5F), 0.4F);
		}, ModBlocks.DEPLOYER);
	}

	/** The head of the building machine looks at the next block. Everything that is missing floats at its place, only smaller. */
	private static void builder(BuilderBlockEntity machine, float partial, PartCollector parts) {
		Direction axle = KineticLayouts.front(machine).getClockWise();
		double angle = ClientKinetics.angle(machine, partial);
		parts.spin(Part.SHAFT_STUB, axle, angle);
		parts.spin(Part.SHAFT_STUB, axle.getOpposite(), angle);
		List<Plan.Entry> missing = machine.preview();
		Matrix4f head = new Matrix4f().translation(0.5F, 1.0F, 0.5F).rotate(machine.aim(missing.isEmpty() ? null : machine.offset(missing.getFirst())));
		parts.add(Part.BUILDER_HEAD, PartCollector.uncentred(head));

		for (Plan.Entry entry : missing) {
			BlockPos place = machine.offset(entry);
			Matrix4f pose = new Matrix4f().translation(place.getX() + 0.5F, place.getY() + 0.5F, place.getZ() + 0.5F).scale(PREVIEW_SIZE);

			if (entry.state().getRenderShape() == RenderShape.INVISIBLE) {
				parts.addItem(BuildingBlocks.cost(entry.state()), pose);
			} else {
				parts.add(entry.state(), PartCollector.uncentred(pose));
			}
		}
	}

	private static void layout(Inside inside, net.minecraft.world.level.block.Block block) {
		MovingPartRenderer.<MachineBlockEntity>setLayout((machine, partial, parts) -> {
			Direction front = KineticLayouts.front(machine);
			Direction axle = front.getClockWise();
			double angle = ClientKinetics.angle(machine, partial);
			parts.spin(Part.SHAFT_STUB, axle, angle);
			parts.spin(Part.SHAFT_STUB, axle.getOpposite(), angle);
			// The x axis of the turned model points along the shaft for two fronts and against it for the other two.
			double own = front == Direction.SOUTH || front == Direction.WEST ? angle : -angle;
			inside.collect(machine, own, PartCollector.centred().mul(PartCollector.front(front)), parts);
		}, block);
	}

	private static double wrap(double angle) {
		return angle % (2 * Math.PI);
	}

	private static Matrix4f at(Matrix4f base, float x, float y, float z) {
		return new Matrix4f(base).translate(x * PIXEL, y * PIXEL, z * PIXEL);
	}

	private static void part(PartCollector parts, Part part, Matrix4f base, float x, float y, float z) {
		parts.add(part, PartCollector.uncentred(at(base, x, y, z)));
	}

	/** An item lying flat, for example on an anvil. The height is measured from the centre of the block. */
	static void lyingItem(PartCollector parts, ItemStack stack, Matrix4f base, float height) {
		parts.addItem(stack, at(base, 0, height, 0).rotateX((float) (-Math.PI / 2)).scale(0.5F));
	}

	static void standingItem(PartCollector parts, ItemStack stack, Matrix4f pose, float scale) {
		parts.addItem(stack, pose.scale(scale));
	}
}
