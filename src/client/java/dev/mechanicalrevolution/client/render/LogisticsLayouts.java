package dev.mechanicalrevolution.client.render;

import java.util.Map;

import org.joml.Matrix4f;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;

import dev.mechanicalrevolution.block.MovingPartBlock.Part;
import dev.mechanicalrevolution.block.PowerCableBlock;
import dev.mechanicalrevolution.block.logistics.CrateBlock;
import dev.mechanicalrevolution.block.warehouse.PackerBlock;
import dev.mechanicalrevolution.blockentity.fluid.PipeBlockEntity;
import dev.mechanicalrevolution.blockentity.fluid.TankBlockEntity;
import dev.mechanicalrevolution.blockentity.logistics.ArmBlockEntity;
import dev.mechanicalrevolution.blockentity.logistics.ConveyorBlockEntity;
import dev.mechanicalrevolution.blockentity.logistics.CrateBlockEntity;
import dev.mechanicalrevolution.blockentity.warehouse.PackerBlockEntity;
import dev.mechanicalrevolution.client.kinetic.ClientKinetics;
import dev.mechanicalrevolution.fluid.ModFluids;
import dev.mechanicalrevolution.logistics.ArmPose;
import dev.mechanicalrevolution.logistics.CargoLine.Cargo;
import dev.mechanicalrevolution.logistics.ConveyorShape;
import dev.mechanicalrevolution.registry.ModBlocks;
import dev.mechanicalrevolution.registry.ModItems;

/** Belts with their cargo, the arm, crates, and the liquid in pipes and tanks. */
final class LogisticsLayouts {
	private static final int SLATS = 4;
	private static final double ROLLER_RADIUS = 0.25;
	private static final float PIXEL = 1.0F / 16;
	private static final ArmPose.Point RESTING = new ArmPose.Point(0, 1.3, 1.0);

	private LogisticsLayouts() {
	}

	static void initialize() {
		MovingPartRenderer.setLayout(LogisticsLayouts::conveyor, ModBlocks.CONVEYOR);
		MovingPartRenderer.<ConveyorBlockEntity>setLayout((belt, partial, parts) -> rollers(belt, partial, parts), ModBlocks.SPLITTER,
				ModBlocks.MERGER, ModBlocks.SORTER);
		MovingPartRenderer.setLayout(KineticLayouts::axleEnds, ModBlocks.LOADER, ModBlocks.UNLOADER, ModBlocks.COLLECTOR,
				ModBlocks.MECHANICAL_PUMP);
		MovingPartRenderer.setLayout(LogisticsLayouts::crate, ModBlocks.CRATE);
		MovingPartRenderer.setLayout(LogisticsLayouts::packer, ModBlocks.PACKER);
		MovingPartRenderer.setLayout(LogisticsLayouts::arm, ModBlocks.MECHANICAL_ARM);
		MovingPartRenderer.setLayout(LogisticsLayouts::pipe, ModBlocks.FLUID_PIPE, ModBlocks.VALVE, ModBlocks.FLUID_FILTER);
		MovingPartRenderer.setLayout(LogisticsLayouts::tank, ModBlocks.FLUID_TANK);
	}

	private static void rollers(ConveyorBlockEntity belt, float partial, PartCollector parts) {
		Direction axle = belt.travel().getClockWise();
		parts.spin(Part.BELT_ROLLER, axle, ClientKinetics.angle(belt, partial));
	}

	/** Matrix at a point of the belt that looks along the direction of travel. */
	private static Matrix4f onBelt(ConveyorBlockEntity belt, ConveyorShape.Point point) {
		return PartCollector.centred().mul(PartCollector.front(belt.travel()))
				.translate((float) point.x() - 0.5F, (float) point.y() - 0.5F, (float) point.z() - 0.5F)
				.rotateY((float) point.turn()).rotateX((float) -point.slope());
	}

	private static void conveyor(ConveyorBlockEntity belt, float partial, PartCollector parts) {
		rollers(belt, partial, parts);
		ConveyorShape shape = belt.shape();
		// The belt always runs forwards, whichever way its shaft turns.
		double way = Math.abs(ClientKinetics.angle(belt, partial)) * ROLLER_RADIUS / shape.length() * SLATS;
		double shift = way - Math.floor(way);

		for (int slat = 0; slat < SLATS; slat++) {
			Matrix4f pose = onBelt(belt, shape.at((slat + shift) / SLATS, 0));

			if (shape.isVertical()) {
				pose.translate(0, 0, -5 * PIXEL).rotateX((float) (-Math.PI / 2));
			} else if (shape.isCurve()) {
				pose.scale(1, 1, 0.8F);
			}

			parts.add(Part.SLAT, PartCollector.uncentred(pose));
		}

		for (Cargo<ItemStack> cargo : belt.line().cargo()) {
			Matrix4f pose = onBelt(belt, shape.at(cargo.position(partial), cargo.side(partial))).translate(0, 0.05F, 0);

			if (cargo.load().is(ModItems.PARCEL)) {
				parts.add(Part.PARCEL, PartCollector.uncentred(pose.translate(0, 0.46F, 0)));
				continue;
			}

			int copies = cargo.load().getCount() > 32 ? 3 : cargo.load().getCount() > 1 ? 2 : 1;

			for (int copy = 0; copy < copies; copy++) {
				parts.addItem(cargo.load(), new Matrix4f(pose).translate(copy * 0.03F, copy * 0.045F, copy * -0.02F)
						.rotateX((float) (-Math.PI / 2)).scale(0.5F));
			}
		}
	}

	private static void crate(CrateBlockEntity crate, float partial, PartCollector parts) {
		if (crate.content().amount == 0) {
			return;
		}

		Matrix4f front = PartCollector.centred().mul(PartCollector.front(crate.getBlockState().getValue(CrateBlock.FACING)))
				.translate(0, 0, 0.5F + 0.02F);
		parts.addItem(crate.content().variant.toStack(), new Matrix4f(front).translate(0, 0.09F, 0).scale(0.45F, 0.45F, 0.02F));
		parts.addText(String.valueOf(crate.content().amount), new Matrix4f(front).translate(0, -0.21F, 0).scale(1.0F / 64, -1.0F / 64, 1.0F / 64),
				0xFFFFF1BF, false);
	}

	/** The parcel slides out of the tunnel until its middle is where a belt takes over, or the other way round. */
	private static void packer(PackerBlockEntity packer, float partial, PartCollector parts) {
		if (!packer.parcel().isEmpty()) {
			double way = packer.isUnpacking() ? 1 - packer.progress(partial) : packer.progress(partial);
			Matrix4f pose = PartCollector.centred().mul(PartCollector.front(packer.getBlockState().getValue(PackerBlock.FACING)));
			parts.add(Part.PARCEL, PartCollector.uncentred(pose.translate(0, 0.505F, (float) way * 0.5F)));
		}
	}

	private static ArmPose.Point point(ArmBlockEntity arm, BlockPos pos) {
		BlockPos own = arm.getBlockPos();
		// The claw stops just above the target.
		return ArmPose.Point.of(pos.getX() - own.getX(), pos.getY() - own.getY() + 1.15 - ArmPose.SHOULDER_HEIGHT, pos.getZ() - own.getZ());
	}

	private static void arm(ArmBlockEntity arm, float partial, PartCollector parts) {
		KineticLayouts.axleEnds(arm, partial, parts);
		ArmPose.Point from = arm.from() == null ? RESTING : point(arm, arm.from());
		ArmPose.Point claw = arm.to() == null ? from : from.towards(point(arm, arm.to()), arm.progress(partial));
		ArmPose pose = ArmPose.reaching(claw);
		Matrix4f base = PartCollector.centred().rotateY((float) pose.turn());
		parts.add(Part.ARM_BASE, PartCollector.uncentred(new Matrix4f(base)));
		Matrix4f lower = new Matrix4f(base).translate(0, (float) ArmPose.SHOULDER_HEIGHT - 0.5F, 0);
		parts.add(Part.ARM_BEAM, beam(new Matrix4f(lower).rotateX((float) pose.shoulder())));
		lower.translate(0, (float) (ArmPose.BEAM * Math.cos(pose.shoulder())), (float) (ArmPose.BEAM * Math.sin(pose.shoulder())));
		parts.add(Part.ARM_BEAM, beam(new Matrix4f(lower).rotateX((float) pose.elbow())));
		lower.translate(0, (float) (ArmPose.BEAM * Math.cos(pose.elbow())), (float) (ArmPose.BEAM * Math.sin(pose.elbow())));
		parts.add(Part.ARM_CLAW, PartCollector.uncentred(new Matrix4f(lower)));
		parts.addItem(arm.held(), lower.translate(0, -0.35F, 0).scale(0.45F));
	}

	/** The beam model is 1.5 blocks long and starts in the middle of its block. */
	private static Matrix4f beam(Matrix4f joint) {
		return PartCollector.uncentred(joint.scale(1, (float) (ArmPose.BEAM / 1.5), 1));
	}

	private static Part liquid(FluidVariant variant) {
		Fluid fluid = variant.getFluid();

		if (fluid == Fluids.WATER) {
			return Part.LIQUID_WATER;
		} else if (fluid == Fluids.LAVA) {
			return Part.LIQUID_LAVA;
		} else if (fluid == ModFluids.BIOFUEL.source()) {
			return Part.LIQUID_BIOFUEL;
		} else if (fluid == ModFluids.LUBRICANT.source()) {
			return Part.LIQUID_LUBRICANT;
		}

		return Part.LIQUID_OTHER;
	}

	/** Places a full cube so that it fills a box, given in pixels. */
	private static Matrix4f box(float x0, float y0, float z0, float x1, float y1, float z1) {
		return new Matrix4f().translation(x0 * PIXEL, y0 * PIXEL, z0 * PIXEL)
				.scale((x1 - x0) * PIXEL, (y1 - y0) * PIXEL, (z1 - z0) * PIXEL);
	}

	private static void pipe(PipeBlockEntity pipe, float partial, PartCollector parts) {
		FluidVariant flowing = pipe.flowing();

		if (flowing.isBlank()) {
			return;
		}

		Part liquid = liquid(flowing);
		parts.add(liquid, box(6.2F, 6.2F, 6.2F, 9.8F, 9.8F, 9.8F));

		for (Map.Entry<Direction, BooleanProperty> arm : PowerCableBlock.ARMS.entrySet()) {
			if (pipe.getBlockState().getValue(arm.getValue())) {
				Direction side = arm.getKey();
				float x = side.getStepX() * 5.0F;
				float y = side.getStepY() * 5.0F;
				float z = side.getStepZ() * 5.0F;
				float alongX = side.getAxis() == Direction.Axis.X ? 3 : 1.6F;
				float alongY = side.getAxis() == Direction.Axis.Y ? 3 : 1.6F;
				float alongZ = side.getAxis() == Direction.Axis.Z ? 3 : 1.6F;
				parts.add(liquid, box(8 + x - alongX, 8 + y - alongY, 8 + z - alongZ, 8 + x + alongX, 8 + y + alongY, 8 + z + alongZ));
			}
		}
	}

	private static void tank(TankBlockEntity tank, float partial, PartCollector parts) {
		if (tank.tank().amount > 0) {
			parts.add(liquid(tank.tank().variant), box(1.4F, 0.6F, 1.4F, 14.6F, 0.6F + 14.8F * (float) tank.fillLevel(), 14.6F));
		}
	}
}
