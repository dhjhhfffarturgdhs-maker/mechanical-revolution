package dev.mechanicalrevolution.blockentity.electric;

import java.util.List;
import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import dev.mechanicalrevolution.block.electric.CameraBlock;
import dev.mechanicalrevolution.blockentity.Named;
import dev.mechanicalrevolution.blockentity.Usable;
import dev.mechanicalrevolution.camera.CameraPose;
import dev.mechanicalrevolution.camera.Watch;
import dev.mechanicalrevolution.network.ClientBridge;
import dev.mechanicalrevolution.power.Appliance;
import dev.mechanicalrevolution.rail.Timetable;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Knows where its camera looks and watches for visitors. The picture itself is made by the computers of the players. */
public class CameraBlockEntity extends ElectronicBlockEntity implements Usable, Named {
	/** Height of the picture divided by its width. */
	public static final double PICTURE_HEIGHT = 0.75;
	/** Ticks between two looks for visitors. */
	private static final int WATCH_INTERVAL = 5;
	private static final double WATCH_RANGE = 24;
	private static final double FIRST_PITCH = 25;
	/** Distance between the axle of the head and the glass in front of it. */
	private static final double LENS = 0.36;

	private String name = "";
	private CameraPose pose = new CameraPose(0, FIRST_PITCH, 0);
	private boolean swinging;
	private Watch watch = Watch.NOBODY;

	public CameraBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.CAMERA, pos, state, Appliance.CAMERA);
	}

	/** Used once when it is placed. */
	public void lookTowards(double yaw) {
		pose = new CameraPose(yaw, FIRST_PITCH, 0);
		sync();
	}

	/** Its direction as the players have chosen it. */
	public CameraPose pose() {
		return pose;
	}

	/** Where it looks right now. A swinging camera moves on its own, but only with electricity. */
	public CameraPose pose(float partialTick) {
		return swinging && isRunning() && level != null ? pose.swinging(level.getGameTime() + (double) partialTick) : pose;
	}

	public boolean isSwinging() {
		return swinging;
	}

	public Watch watch() {
		return watch;
	}

	public void watchForNext() {
		watch = watch.next();
		sync();
	}

	/** Turns the head of a camera that belongs to no world. */
	public void show(double yaw) {
		pose = new CameraPose(yaw, pose.pitch(), pose.zoom());
	}

	/** Takes over everything that players can choose in the window. */
	public void setUp(String newName, CameraPose newPose, boolean swings, Watch newWatch) {
		name = Timetable.cleanName(newName);
		pose = newPose;
		swinging = swings;
		watch = newWatch;
		sync();
	}

	/** The point on which its head turns, measured from the corner of the block. */
	public Vec3 axle() {
		Direction facing = getBlockState().getValue(CameraBlock.FACING);
		return new Vec3(0.5 + 0.06 * facing.getStepX(), 0.5 + 0.06 * facing.getStepY(), 0.5 + 0.06 * facing.getStepZ());
	}

	/** The point in the world from which the picture is taken. */
	public Vec3 eye(CameraPose now) {
		double turn = Math.toRadians(now.yaw());
		double tilt = Math.toRadians(now.pitch());
		Vec3 axle = axle();
		return new Vec3(worldPosition.getX() + axle.x - LENS * Math.sin(turn) * Math.cos(tilt), worldPosition.getY() + axle.y - LENS * Math.sin(tilt),
				worldPosition.getZ() + axle.z + LENS * Math.cos(turn) * Math.cos(tilt));
	}

	@Override
	public void serverTick(ServerLevel server) {
		super.serverTick(server);

		if ((server.getGameTime() + worldPosition.asLong()) % WATCH_INTERVAL != 0) {
			return;
		}

		boolean alarm = isRunning() && watch != Watch.NOBODY && seesVisitor(server);

		if (getBlockState().getValue(CameraBlock.POWERED) != alarm) {
			server.setBlock(worldPosition, getBlockState().setValue(CameraBlock.POWERED, alarm), Block.UPDATE_ALL);
		}
	}

	private boolean isWanted(LivingEntity creature) {
		if (creature.isSpectator() || creature.isInvisible() || !creature.isAlive()) {
			return false;
		}

		boolean player = creature instanceof Player;
		boolean monster = creature.getType().getCategory() == MobCategory.MONSTER;
		return switch (watch) {
			case NOBODY -> false;
			case PLAYERS -> player;
			case MONSTERS -> monster;
			case ANIMALS -> !player && !monster;
			case EVERYBODY -> true;
		};
	}

	private boolean seesVisitor(ServerLevel server) {
		CameraPose now = pose(0);
		Vec3 eye = eye(now);
		List<LivingEntity> candidates = server.getEntitiesOfClass(LivingEntity.class, new AABB(worldPosition).inflate(WATCH_RANGE), this::isWanted);

		for (LivingEntity creature : candidates) {
			Vec3 middle = creature.getBoundingBox().getCenter();
			Vec3 way = middle.subtract(eye);
			double distance = way.length();

			if (distance < WATCH_RANGE && now.contains(way.x, way.y, way.z, PICTURE_HEIGHT) && isFree(server, eye, middle, distance)) {
				return true;
			}
		}

		return false;
	}

	/** Whether no wall stands between the camera and somebody. Glass is no wall. */
	private static boolean isFree(ServerLevel server, Vec3 eye, Vec3 target, double distance) {
		// The first part of the way lies in the block of the camera itself.
		double start = Math.min(1, 0.9 / Math.max(distance, 0.9));
		Vec3 from = eye.add(target.subtract(eye).scale(start));
		return server.clip(new ClipContext(from, target, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, CollisionContext.empty()))
				.getType() == HitResult.Type.MISS;
	}

	@Override
	public InteractionResult useEmptyHand(Player player, Direction side) {
		if (level != null && level.isClientSide()) {
			ClientBridge.openMonitor(worldPosition);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		super.inspect(lines);

		if (!name.isEmpty()) {
			lines.accept("camera_name", name);
		}

		lines.accept("camera_watch_" + watch.key(), "");
	}

	@Override
	public String givenName() {
		return name;
	}

	@Override
	public void setGivenName(String newName) {
		name = Timetable.cleanName(newName);
		sync();
	}

	@Override
	public boolean mayBeNameless() {
		return true;
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putString("Name", name);
		output.putDouble("Yaw", pose.yaw());
		output.putDouble("Pitch", pose.pitch());
		output.putInt("Zoom", pose.zoom());
		output.putBoolean("Swinging", swinging);
		output.putInt("Watch", watch.ordinal());
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		name = input.getStringOr("Name", "");
		pose = new CameraPose(input.getDoubleOr("Yaw", 0), input.getDoubleOr("Pitch", FIRST_PITCH), input.getIntOr("Zoom", 0));
		swinging = input.getBooleanOr("Swinging", false);
		watch = Watch.of(input.getIntOr("Watch", 0));
	}
}
