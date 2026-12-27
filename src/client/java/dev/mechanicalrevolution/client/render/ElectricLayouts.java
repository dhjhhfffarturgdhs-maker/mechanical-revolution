package dev.mechanicalrevolution.client.render;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.block.electric.MonitorBlock;
import dev.mechanicalrevolution.block.MovingPartBlock.Part;
import dev.mechanicalrevolution.blockentity.electric.CameraBlockEntity;
import dev.mechanicalrevolution.blockentity.electric.InsulatorBlockEntity;
import dev.mechanicalrevolution.blockentity.electric.MonitorBlockEntity;
import dev.mechanicalrevolution.blockentity.electric.SolarBlockEntity;
import dev.mechanicalrevolution.camera.CameraPose;
import dev.mechanicalrevolution.camera.MonitorWall;
import dev.mechanicalrevolution.client.camera.CameraStudio;
import dev.mechanicalrevolution.client.gui.CameraViewScreen;
import dev.mechanicalrevolution.client.gui.Panels;
import dev.mechanicalrevolution.power.WireCurve;
import dev.mechanicalrevolution.registry.ModBlocks;

/** Wires between insulators, solar panels that follow the sun, heads of cameras and the pictures on monitors. */
final class ElectricLayouts {
	/** Height of the axle on which the large panel turns. */
	private static final float AXLE = 22.0F / 16;
	/** Width of the frame around a screen. */
	private static final float FRAME = 1.1F / 16;
	/** The picture lies in front of the frames between the monitors of a wall. */
	private static final float IN_FRONT = 0.004F;
	private static final float SHAPE = 4.0F / 3;
	private static final double FARTHEST = 40;

	private ElectricLayouts() {
	}

	static void initialize() {
		MovingPartRenderer.setLayout(ElectricLayouts::wires, ModBlocks.INSULATOR);
		MovingPartRenderer.<SolarBlockEntity>setLayout((solar, partial, parts) -> parts.add(Part.SOLAR_WING, PartCollector.uncentred(
				new Matrix4f().translation(0.5F, AXLE, 0.5F).rotateZ((float) solar.tilt()))), ModBlocks.SOLAR_TRACKER);
		MovingPartRenderer.setLayout(ElectricLayouts::camera, ModBlocks.CAMERA);
		MovingPartRenderer.setLayout(ElectricLayouts::monitor, ModBlocks.MONITOR);
	}

	/** Both ends know the wire, but only one of them draws it. */
	private static void wires(InsulatorBlockEntity insulator, float partial, PartCollector parts) {
		if (PartCollector.isTravelling(insulator)) {
			// The structure has torn itself loose from all wires.
			return;
		}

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

	private static void camera(CameraBlockEntity camera, float partial, PartCollector parts) {
		if (CameraViewScreen.isLookingThrough(camera.getBlockPos())) {
			return;
		}

		CameraPose pose = camera.pose(partial);
		Vec3 axle = camera.axle();
		parts.add(Part.CAMERA_HEAD, PartCollector.uncentred(new Matrix4f().translation((float) axle.x, (float) axle.y, (float) axle.z)
				.rotateY((float) -Math.toRadians(pose.yaw())).rotateX((float) Math.toRadians(pose.pitch()))));
	}

	/** The monitor in the lower left corner draws the picture for the whole wall. */
	private static void monitor(MonitorBlockEntity monitor, float partial, PartCollector parts) {
		// Without a world there is no camera either. The model shows a test picture instead.
		if (monitor.getLevel() == null || !monitor.isRunning() || PartCollector.isTravelling(monitor) || !monitor.wall().isFirst()) {
			return;
		}

		MonitorWall wall = monitor.wall();

		Minecraft minecraft = Minecraft.getInstance();
		Direction front = monitor.getBlockState().getValue(MonitorBlock.FACING);
		float width = wall.width() - 2 * FRAME;
		float height = wall.height() - 2 * FRAME;
		Matrix4f corner = PartCollector.centred().mul(PartCollector.front(front)).translate(FRAME - 0.5F, FRAME - 0.5F, IN_FRONT);
		BlockPos camera = monitor.chosen();
		boolean watched = isWatched(minecraft.player, monitor.getBlockPos(), front, wall);
		int detail = wall.width() * wall.height() > 1 ? CameraStudio.MEDIUM : CameraStudio.SMALL;
		// Nobody notices that a picture does not change when it is far away or behind him.
		Identifier picture = camera == null ? null : watched ? CameraStudio.picture(camera, detail) : CameraStudio.lastPicture(camera);

		if (picture == null && !watched) {
			return;
		}

		parts.addPicture(picture == null ? CameraStudio.noise() : picture, new Matrix4f(corner), width, height, SHAPE);
		label(monitor, camera, picture != null, corner, width, height, parts);
	}

	/** Whether the player is near enough, in front of the screen and does not turn his back to it. */
	private static boolean isWatched(@Nullable LocalPlayer player, BlockPos corner, Direction front, MonitorWall wall) {
		if (player == null) {
			return false;
		}

		Direction right = front.getCounterClockWise();
		Vec3 way = Vec3.atCenterOf(corner).add(right.getStepX() * (wall.width() - 1) / 2.0, (wall.height() - 1) / 2.0, right.getStepZ() * (wall.width() - 1) / 2.0)
				.subtract(player.getEyePosition());
		boolean isInFront = way.x * front.getStepX() + way.z * front.getStepZ() < 0;
		return isInFront && way.lengthSqr() < FARTHEST * FARTHEST && (way.lengthSqr() < 16 || player.getLookAngle().dot(way) > 0);
	}

	/** The name of the camera, or the reason why there is no picture. */
	private static void label(MonitorBlockEntity monitor, @Nullable BlockPos camera, boolean hasPicture, Matrix4f corner, float width, float height,
			PartCollector parts) {
		String key = "screen." + MechanicalRevolution.MOD_ID + ".monitor.";
		String text = camera == null ? Component.translatable(key + "no_cameras").getString() : hasPicture ? "" : Component.translatable(key + "no_signal").getString();
		boolean central = !text.isEmpty();

		if (!central) {
			text = monitor.feeds().stream().filter(feed -> feed.pos().equals(camera)).map(MonitorBlockEntity.Feed::name).findFirst().orElse("");
		}

		if (text.isEmpty()) {
			return;
		}

		int pixels = Minecraft.getInstance().font.width(text);
		float scale = Math.min(0.0085F * Math.min(3, Math.max(1, height)), (central ? 0.9F : 0.7F) * width / pixels);
		Matrix4f pose = new Matrix4f(corner).translate(central ? width / 2 : 0.05F * height + pixels * scale / 2, central ? height / 2 : 0.05F * height + 4 * scale, IN_FRONT);
		parts.addText(text, pose.scale(scale, -scale, scale), Panels.WHITE, true);
	}
}
