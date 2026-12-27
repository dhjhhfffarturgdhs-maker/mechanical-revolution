package dev.mechanicalrevolution.client.render;

import java.util.List;

import org.joml.Matrix4f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.block.MovingPartBlock.Part;
import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.block.redstone.DisplayBoardBlock;
import dev.mechanicalrevolution.block.redstone.SmoothLeverBlock;
import dev.mechanicalrevolution.blockentity.logistics.CatapultBlockEntity;
import dev.mechanicalrevolution.blockentity.redstone.DisplayBoardBlockEntity;
import dev.mechanicalrevolution.blockentity.redstone.ShownBlockEntity;
import dev.mechanicalrevolution.client.gui.Panels;
import dev.mechanicalrevolution.client.hud.Readings;
import dev.mechanicalrevolution.client.kinetic.ClientKinetics;
import dev.mechanicalrevolution.registry.ModBlocks;

/** Handles of levers, the arm of the catapult and the text of display boards. */
final class DeviceLayouts {
	private static final int MOST_LINES = 5;
	/** Size of the screen in blocks. */
	private static final float SCREEN = 0.84F;

	private DeviceLayouts() {
	}

	static void initialize() {
		MovingPartRenderer.setLayout(DeviceLayouts::lever, ModBlocks.SMOOTH_LEVER);
		MovingPartRenderer.setLayout(DeviceLayouts::catapult, ModBlocks.CATAPULT);
		MovingPartRenderer.setLayout(DeviceLayouts::board, ModBlocks.DISPLAY_BOARD);
	}

	private static void lever(ShownBlockEntity lever, float partial, PartCollector parts) {
		float angle = lever.glide((float) Math.toRadians(-50 + 100 * lever.getBlockState().getValue(SmoothLeverBlock.POWER) / 15.0));
		// The handle turns around an axle inside its flat box.
		parts.add(Part.SMOOTH_HANDLE, PartCollector.uncentred(PartCollector.centred()
				.mul(PartCollector.front(lever.getBlockState().getValue(SmoothLeverBlock.FACING))).translate(0, -4.5F / 16, 0).rotateX(-angle)));
	}

	private static void catapult(CatapultBlockEntity catapult, float partial, PartCollector parts) {
		Direction front = catapult.getBlockState().getValue(FacingKineticBlock.FACING);
		double angle = ClientKinetics.angle(catapult, partial);
		parts.spin(Part.SHAFT_STUB, front.getClockWise(), angle);
		parts.spin(Part.SHAFT_STUB, front.getCounterClockWise(), angle);
		// The hinge is at the front edge, so the plate throws forward.
		parts.add(Part.CATAPULT_ARM, PartCollector.uncentred(PartCollector.centred().mul(PartCollector.front(front))
				.translate(0, 6.5F / 16, 6.0F / 16).rotateX((float) Math.toRadians(75) * catapult.arm(partial))));
	}

	/** What a board has to say about the block behind it. */
	private static List<Readings.Line> lines(Level level, BlockPos pos, Direction front) {
		BlockPos behind = pos.relative(front.getOpposite());
		Readings readings = Readings.of(level.getBlockEntity(behind));

		if (readings != null) {
			return readings.lines();
		}

		// Behind anything else it measures the redstone signal that arrives at that block or at the board itself.
		int signal = Math.max(level.getBestNeighborSignal(pos), level.getBestNeighborSignal(behind));
		return List.of(new Readings.Line(Component.translatable("reading." + MechanicalRevolution.MOD_ID + ".signal", signal), Panels.WHITE));
	}

	private static void board(DisplayBoardBlockEntity board, float partial, PartCollector parts) {
		if (!board.isRunning() || PartCollector.isTravelling(board)) {
			return;
		}

		Direction front = board.getBlockState().getValue(DisplayBoardBlock.FACING);
		// Boards in the encyclopedia do not belong to any world and show an example.
		List<Readings.Line> lines = board.getLevel() == null ? parts.example(board.getBlockPos().relative(front.getOpposite()))
				: lines(board.getLevel(), board.getBlockPos(), front);
		lines = lines.subList(0, Math.min(MOST_LINES, lines.size()));
		Font font = Minecraft.getInstance().font;
		int widest = lines.stream().mapToInt(line -> font.width(line.text())).max().orElse(1);
		// All lines share the size at which the longest one just fits.
		float scale = Math.min(SCREEN / Math.max(widest, 24), SCREEN / (Readings.LINE_HEIGHT * Math.max(lines.size(), 3)));
		Matrix4f screen = PartCollector.centred().mul(PartCollector.front(front)).translate(0, 0, -4.9F / 16);

		for (int index = 0; index < lines.size(); index++) {
			float height = ((lines.size() - 1) / 2.0F - index) * Readings.LINE_HEIGHT * scale;
			parts.addText(lines.get(index).text().getString(), new Matrix4f(screen).translate(0, height, 0).scale(scale, -scale, scale),
					lines.get(index).color(), true);
		}
	}
}
