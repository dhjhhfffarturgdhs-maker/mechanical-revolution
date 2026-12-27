package dev.mechanicalrevolution.entity;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import dev.mechanicalrevolution.block.aviation.SeatBlock;
import dev.mechanicalrevolution.motion.MovingFrame;
import dev.mechanicalrevolution.physics.Vector3;
import dev.mechanicalrevolution.registry.ModEntities;

/**
 * The place on a seat, either on an ordinary block or on board of a moving structure. It has no picture of its own. Seats are
 * never saved, whoever carries them makes new ones.
 */
public class SeatEntity extends Entity {
	/** Entity number of the structure that carries the seat, or -1 for a block in the world. */
	private static final EntityDataAccessor<Integer> CARRIER = SynchedEntityData.defineId(SeatEntity.class, EntityDataSerializers.INT);
	/** Position of the block, in the coordinates of the carrier if there is one. */
	private static final EntityDataAccessor<BlockPos> PLACE = SynchedEntityData.defineId(SeatEntity.class, EntityDataSerializers.BLOCK_POS);
	private static final double CUSHION = 0.4;

	private Vec3 before = Vec3.ZERO;

	public SeatEntity(EntityType<? extends SeatEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public SeatEntity(Level level, @Nullable FrameEntity carrier, BlockPos place) {
		this(ModEntities.SEAT, level);
		entityData.set(CARRIER, carrier == null ? -1 : carrier.getId());
		entityData.set(PLACE, place.immutable());
	}

	/** The seat on a block of the world, if somebody uses it. */
	public static @Nullable SeatEntity find(Level level, BlockPos pos) {
		List<SeatEntity> seats = level.getEntitiesOfClass(SeatEntity.class, new AABB(pos),
				seat -> seat.entityData.get(CARRIER) < 0 && seat.place().equals(pos));
		return seats.isEmpty() ? null : seats.getFirst();
	}

	/** Lets somebody sit down on a block. */
	public static boolean sit(ServerLevel level, BlockPos pos, Player player) {
		if (find(level, pos) != null) {
			return false;
		}

		SeatEntity seat = new SeatEntity(level, null, pos);
		seat.follow();
		level.addFreshEntity(seat);
		return player.startRiding(seat);
	}

	public BlockPos place() {
		return entityData.get(PLACE);
	}

	/** The moving structure below, if there is one. */
	public @Nullable FrameEntity carrier() {
		return level().getEntity(entityData.get(CARRIER)) instanceof FrameEntity frame && !frame.isRemoved() ? frame : null;
	}

	/** Sets the place where an entity was one tick ago, from which its movement is drawn. */
	private static void setPrevious(Entity entity, Vec3 position) {
		entity.xo = position.x;
		entity.yo = position.y;
		entity.zo = position.z;
		entity.xOld = position.x;
		entity.yOld = position.y;
		entity.zOld = position.z;
	}

	/** Goes where the block is now. Can be called several times in a tick. */
	void follow() {
		BlockPos place = place();
		Vector3 cushion = new Vector3(place.getX() + 0.5, place.getY() + CUSHION, place.getZ() + 0.5);
		FrameEntity carrier = carrier();
		MovingFrame now = carrier == null ? null : carrier.frame();
		MovingFrame previous = carrier == null ? null : carrier.previousFrame();
		Vector3 from = previous == null ? cushion : previous.toWorld(cushion);
		Vector3 to = now == null ? cushion : now.toWorld(cushion);
		before = new Vec3(from.x(), from.y(), from.z());
		setPos(to.x(), to.y(), to.z());
		setPrevious(this, before);
		getPassengers().forEach(this::positionRider);
	}

	@Override
	public void tick() {
		FrameEntity carrier = carrier();

		if (carrier != null) {
			carrier.attach(this);
		}

		if (!level().isClientSide() && isUseless(carrier)) {
			discard();
			return;
		}

		follow();
	}

	private boolean isUseless(@Nullable FrameEntity carrier) {
		if (entityData.get(CARRIER) < 0) {
			return tickCount > 5 && !isVehicle() || !(level().getBlockState(place()).getBlock() instanceof SeatBlock);
		}

		return carrier == null || carrier.structure().part(place()) == null;
	}

	/** Moves everybody to another seat. */
	void handOver(SeatEntity other) {
		for (Entity passenger : List.copyOf(getPassengers())) {
			passenger.startRiding(other, true, false);
		}
	}

	@Override
	protected void positionRider(Entity passenger, MoveFunction move) {
		if (hasPassenger(passenger)) {
			Vec3 hips = passenger.getVehicleAttachmentPoint(this);
			move.accept(passenger, getX() - hips.x, getY() - hips.y, getZ() - hips.z);

			// Entities are ticked in any order. Setting both ends of the movement here keeps the view smooth in every case.
			if (level().isClientSide()) {
				setPrevious(passenger, before.subtract(hips));
			}
		}
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand) {
		FrameEntity carrier = carrier();

		if (carrier instanceof AircraftEntity aircraft) {
			InteractionResult result = aircraft.useOnSeat(player, hand, this);

			if (result != InteractionResult.PASS) {
				return result;
			}
		}

		if (isVehicle() || player.isSecondaryUseActive()) {
			return InteractionResult.PASS;
		}

		if (!level().isClientSide()) {
			player.startRiding(this);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	protected void addPassenger(Entity passenger) {
		super.addPassenger(passenger);

		if (carrier() instanceof AircraftEntity aircraft) {
			aircraft.boarded(this, passenger);
		}
	}

	@Override
	protected void removePassenger(Entity passenger) {
		super.removePassenger(passenger);

		if (carrier() instanceof AircraftEntity aircraft) {
			aircraft.left(this, passenger);
		}
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		return new Vec3(getX(), getY() + 0.7, getZ());
	}

	@Override
	public boolean isPickable() {
		return !isRemoved() && entityData.get(CARRIER) >= 0;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(CARRIER, -1);
		builder.define(PLACE, BlockPos.ZERO);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}

	/** The structure tells its seats where they are. */
	@Override
	public void moveOrInterpolateTo(Vec3 position, float yRot, float xRot) {
	}

	@Override
	public void moveOrInterpolateTo(Vec3 position) {
	}

	@Override
	public void moveOrInterpolateTo(float yRot, float xRot) {
	}
}
