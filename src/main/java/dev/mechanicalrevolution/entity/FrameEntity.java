package dev.mechanicalrevolution.entity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.block.aviation.SeatBlock;
import dev.mechanicalrevolution.motion.CapsuleCollider;
import dev.mechanicalrevolution.motion.MovingFrame;
import dev.mechanicalrevolution.motion.MovingStructure;
import dev.mechanicalrevolution.motion.StructureRotation;
import dev.mechanicalrevolution.network.ClientBridge;
import dev.mechanicalrevolution.physics.Rotation;
import dev.mechanicalrevolution.physics.Vector3;
import dev.mechanicalrevolution.registry.ModEntities;

/**
 * A group of blocks that has left the grid. This class knows where the blocks are, keeps creatures outside of them and
 * carries those who stand on them. What makes the blocks move is up to the subclasses.
 */
public abstract class FrameEntity extends Entity {
	/** Ticks until news from the server have reached a player and his answer is back. */
	private static final double PLAYER_DELAY = 5;
	/** Whatever moves further than this within one tick has not moved but jumped. */
	private static final double LONGEST_STEP = 8;
	/** Cosine of the largest angle within one tick. */
	private static final double WIDEST_TURN = 0.7;
	/** How far the ground below a creature may sink in one tick without letting it float. */
	private static final double STICKY = 0.1;
	private static final EntityDataAccessor<MovingStructure> STRUCTURE = SynchedEntityData.defineId(FrameEntity.class,
			ModEntities.STRUCTURE_DATA);

	/** Position of a creature on the structure at the end of the last tick, and the speed it was carried with. */
	private record Contact(Vector3 local, Vec3 carried) {
	}

	private final Map<Entity, Contact> riders = new WeakHashMap<>();
	private final Map<BlockPos, BlockEntity> blockEntities = new LinkedHashMap<>();
	protected final BoardTools tools = new BoardTools(this);
	private final Map<BlockPos, SeatEntity> seats = new LinkedHashMap<>();
	private final InterpolationHandler ignoredPositions = new IgnoredPositions(this);
	private MovingFrame frame = new MovingFrame(Vector3.ZERO, Vector3.ZERO, Rotation.IDENTITY);
	private MovingFrame previousFrame = frame;
	private boolean placed;

	protected FrameEntity(EntityType<? extends FrameEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public MovingStructure structure() {
		return entityData.get(STRUCTURE);
	}

	protected void setStructure(MovingStructure structure) {
		entityData.set(STRUCTURE, structure);
	}

	public MovingFrame frame() {
		return frame;
	}

	public MovingFrame previousFrame() {
		return previousFrame;
	}

	/** Puts the structure somewhere without any movement in between. */
	public void place(MovingFrame there) {
		placed = true;
		frame = there;
		previousFrame = there;
		riders.clear();
		setPos(there.position().x(), there.position().y(), there.position().z());
		seats.values().forEach(SeatEntity::follow);
	}

	/** Whether the structure already knows where it is. */
	protected boolean isPlaced() {
		return placed;
	}

	private boolean isJump(MovingFrame next) {
		return next.position().minus(frame.position()).length() > LONGEST_STEP || isTurnedFar(next, Vector3.UP) || isTurnedFar(next, Vector3.FORWARD);
	}

	private boolean isTurnedFar(MovingFrame next, Vector3 direction) {
		return frame.rotation().toWorld(direction).dot(next.rotation().toWorld(direction)) < WIDEST_TURN;
	}

	/** Moves the structure to its place in this tick and takes everybody along. */
	public void advance(MovingFrame next) {
		if (!placed || isJump(next)) {
			// A jump must not hurl anybody who happens to stand there.
			place(next);
			return;
		}

		previousFrame = frame;
		frame = next;
		setPos(next.position().x(), next.position().y(), next.position().z());
		seats.values().removeIf(Entity::isRemoved);

		for (SeatEntity seat : seats.values()) {
			seat.follow();
			seat.getPassengers().stream().filter(this::isTurnedHere).forEach(this::turn);
		}

		moveCreatures();
	}

	/** Every player looks around on his own computer, everybody else is controlled by the server. */
	private boolean isTurnedHere(Entity entity) {
		return entity instanceof Player player ? level().isClientSide() && player.isLocalPlayer() : !level().isClientSide();
	}

	/** Called by the seats on both sides, so that they move together with the structure. */
	void attach(SeatEntity seat) {
		seats.put(seat.place(), seat);
	}

	/** The part of a longer vehicle that is saved and knows all others. */
	FrameEntity lead() {
		return this;
	}

	/** Number of this part within a longer vehicle. */
	int carNumber() {
		return 0;
	}

	/** The part of a longer vehicle with a certain number, or null while it does not exist yet. */
	@Nullable FrameEntity car(int number) {
		return this;
	}

	public @Nullable SeatEntity seat(BlockPos place) {
		return seats.get(place);
	}

	protected List<SeatEntity> seats() {
		return List.copyOf(seats.values());
	}

	/** Makes sure that every seat can be used. */
	private void addMissingSeats(ServerLevel level) {
		seats.values().removeIf(Entity::isRemoved);

		for (MovingStructure.Part part : structure().parts()) {
			if (part.state().getBlock() instanceof SeatBlock && !seats.containsKey(part.pos())) {
				SeatEntity seat = new SeatEntity(level, this, part.pos());
				attach(seat);
				seat.follow();
				level.addFreshEntity(seat);
			}
		}
	}

	/** People who sat on a block before it started to move stay seated. */
	protected void takeOverSeats(ServerLevel level, BlockPos origin) {
		addMissingSeats(level);

		for (SeatEntity seat : List.copyOf(seats.values())) {
			SeatEntity before = SeatEntity.find(level, origin.offset(seat.place()));

			if (before != null) {
				before.handOver(seat);
			}
		}
	}

	/** The same the other way round, after the blocks are back in the world. */
	protected void seatEveryone(ServerLevel level, BlockPos origin, Direction.Axis axis, int quarters) {
		for (SeatEntity seat : List.copyOf(seats.values())) {
			if (seat.isVehicle()) {
				BlockPos pos = origin.offset(StructureRotation.turn(seat.place(), axis, quarters));

				if (level.getBlockState(pos).getBlock() instanceof SeatBlock) {
					SeatEntity after = new SeatEntity(level, null, pos);
					after.follow();
					level.addFreshEntity(after);
					seat.handOver(after);
				}
			}

			seat.discard();
		}
	}

	@Override
	public void tick() {
		super.tick();

		if (level() instanceof ServerLevel server && tickCount % 20 == 1) {
			addMissingSeats(server);
		}
	}

	@Override
	public void remove(RemovalReason reason) {
		super.remove(reason);

		if (!level().isClientSide()) {
			List.copyOf(seats.values()).forEach(SeatEntity::discard);
		}
	}

	/** Puts everybody who stood on the structure onto the blocks it has just become. */
	protected void setDown() {
		riders.keySet().forEach(Footing::find);
		riders.clear();
	}

	@Override
	public void onRemoval(RemovalReason reason) {
		super.onRemoval(reason);

		// On this side the list only ever contains the player himself.
		if (level().isClientSide() && !riders.isEmpty()) {
			ClientBridge.structureIsGone();
		}
	}

	private void moveCreatures() {
		Level level = level();
		AABB reach = getBoundingBox().inflate(1.0);
		Set<Entity> present = new HashSet<>();

		for (Entity entity : level.getEntities(this, reach, this::isCarried)) {
			if (entity instanceof ServerPlayer player) {
				support(player);
			} else {
				present.add(entity);
				moveCreature(entity);
			}
		}

		// Whoever is no longer close, for example after a teleport, is forgotten.
		riders.keySet().retainAll(present);
	}

	/**
	 * Players move themselves. As there is no block below them, their computer only tells the server that they are in the air.
	 * So the server has to notice on its own who stands on the structure: he is no cheater who flies, and a long way down is no
	 * fall.
	 */
	private void support(ServerPlayer player) {
		player.connection.resetFlyingTicks();

		if (player.fallDistance <= 0) {
			return;
		}

		Vector3 feet = vector(player.position());
		Vector3 local = frame.toLocal(feet);
		double rising = frame.toWorld(local).minus(previousFrame.toWorld(local)).y();
		// He still sees the structure where it was a moment ago. In a fast lift he therefore seems to float above it or to sink in.
		double above = 0.2 + Math.clamp(PLAYER_DELAY * rising, 0.0, 1.2);
		double below = 0.6 + Math.clamp(-PLAYER_DELAY * rising, 0.0, 2.0);
		double radius = player.getBbWidth() / 2;
		CapsuleCollider.Result result = CapsuleCollider.move(frame.toLocal(feet.plus(Vector3.UP, above)), frame.toLocal(feet.plus(Vector3.UP, -below)),
				frame.rotation().toBody(Vector3.UP), radius, 2 * radius, point -> structure().boxesNear(level(), point));

		if (result.ground() != null) {
			endFall(player);
		}
	}

	private boolean isCarried(Entity entity) {
		if (entity.isSpectator() || entity.isPassenger() || entity instanceof FrameEntity || entity instanceof WeldEntity
				|| entity instanceof SeatEntity
				|| !entity.isAlive()) {
			return false;
		}

		return entity instanceof Player player ? !level().isClientSide() || player.isLocalPlayer() : !level().isClientSide();
	}

	private static Vector3 vector(Vec3 vec) {
		return new Vector3(vec.x, vec.y, vec.z);
	}

	private void moveCreature(Entity entity) {
		Contact contact = riders.get(entity);
		Vector3 now = vector(entity.position());
		Vector3 up = frame.rotation().toBody(Vector3.UP);
		Vector3 from;
		Vector3 to;

		if (contact == null) {
			from = previousFrame.toLocal(new Vector3(entity.xo, entity.yo, entity.zo));
			to = frame.toLocal(now);
		} else {
			// Standing on something means moving along with it. What is left is the creature's own movement.
			from = contact.local;
			Vector3 carried = frame.toWorld(contact.local).minus(previousFrame.toWorld(contact.local));
			to = frame.toLocal(now.plus(carried));

			if (entity.getDeltaMovement().y <= 0) {
				// Its feet stay on ground that sinks. Otherwise it would float and land again every few ticks.
				to = to.plus(up, -STICKY);
			}
		}

		double radius = Math.max(0.1, entity.getBbWidth() / 2);
		double height = Math.max(2 * radius, entity.getBbHeight());
		CapsuleCollider.Result result = CapsuleCollider.move(from, to, up, radius, height,
				point -> structure().boxesNear(level(), point));

		if (!result.touched()) {
			if (contact != null) {
				release(entity, contact);
			}

			return;
		}

		Vector3 goal = frame.toWorld(result.position());
		Vector3 way = goal.minus(now);
		entity.move(MoverType.SHULKER, new Vec3(way.x(), way.y(), way.z()));
		Vec3 speed = entity.getDeltaMovement();

		if (result.ground() == null) {
			// Walls take away the part of the speed that points into them.
			Vector3 push = goal.minus(frame.toWorld(to));
			double length = push.length();

			if (length > 1.0e-4) {
				Vector3 normal = push.times(1 / length);
				double into = Math.min(0, vector(speed).dot(normal));
				entity.setDeltaMovement(speed.x - normal.x() * into, speed.y - normal.y() * into, speed.z - normal.z() * into);
			}

			if (contact != null) {
				release(entity, contact);
			}

			return;
		}

		land(entity, speed);
		Vector3 local = frame.toLocal(vector(entity.position()));
		Vector3 moved = frame.toWorld(local).minus(previousFrame.toWorld(local));
		riders.put(entity, new Contact(local, new Vec3(moved.x(), moved.y(), moved.z())));
		turn(entity);
	}

	private static void land(Entity entity, Vec3 speed) {
		endFall(entity);
		entity.setDeltaMovement(speed.x, Math.max(0, speed.y), speed.z);
		entity.setOnGround(true);
	}

	private static void endFall(Entity entity) {
		if (entity.fallDistance > 3 && entity.level() instanceof ServerLevel && entity instanceof LivingEntity) {
			entity.causeFallDamage(entity.fallDistance, 1.0F, entity.damageSources().fall());
		}

		entity.resetFallDistance();
	}

	/** Lets a creature go that has jumped off or was pushed away. It keeps the speed it had. */
	private void release(Entity entity, Contact contact) {
		riders.remove(entity);
		entity.setDeltaMovement(entity.getDeltaMovement().add(contact.carried));
	}

	/** Whoever stands on a turning platform turns with it. */
	private void turn(Entity entity) {
		Vector3 before = previousFrame.rotation().toWorld(Vector3.FORWARD);
		Vector3 after = frame.rotation().toWorld(Vector3.FORWARD);

		if (Math.abs(before.y()) < 0.01 && Math.abs(after.y()) < 0.01) {
			double turned = Math.atan2(after.x(), after.z()) - Math.atan2(before.x(), before.z());
			float degrees = (float) Math.toDegrees(Math.IEEEremainder(turned, 2 * Math.PI));

			if (degrees != 0) {
				// Minecraft counts angles clockwise when seen from above.
				entity.setYRot(entity.getYRot() - degrees);
				entity.yRotO -= degrees;
				entity.setYHeadRot(entity.getYHeadRot() - degrees);
			}
		}
	}

	/** Large enough for every position in which the structure could be, so that it is always found and drawn. */
	@Override
	protected AABB makeBoundingBox(Vec3 position) {
		if (entityData == null || frame == null) {
			return new AABB(position, position);
		}

		double radius = structure().radiusAround(frame.pivot());
		return new AABB(position, position).inflate(radius);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
		super.onSyncedDataUpdated(accessor);

		if (STRUCTURE.equals(accessor)) {
			structureChanged();
			setBoundingBox(makeBoundingBox(position()));
		}
	}

	/** Copies of the block entities on board: containers on the server, pictures for the players. */
	public Collection<BlockEntity> blockEntities() {
		return blockEntities.values();
	}

	protected @Nullable BlockEntity blockEntity(BlockPos place) {
		return blockEntities.get(place);
	}

	/** Called on both sides after the blocks have arrived. */
	protected void structureChanged() {
		blockEntities.clear();

		for (MovingStructure.Part part : structure().parts()) {
			if (part.state().getBlock() instanceof EntityBlock block) {
				BlockEntity blockEntity = block.newBlockEntity(part.pos(), part.state());

				if (blockEntity != null) {
					blockEntity.setLevel(level());
					load(blockEntity, part.data());
					blockEntities.put(part.pos(), blockEntity);
				}
			}
		}

		tools.refresh();
	}

	private void load(BlockEntity blockEntity, @Nullable CompoundTag data) {
		if (data != null) {
			try (ProblemReporter.ScopedCollector problems = new ProblemReporter.ScopedCollector(MechanicalRevolution.LOGGER)) {
				blockEntity.loadWithComponents(TagValueInput.create(problems, level().registryAccess(), data));
			}
		}
	}

	/** The structure with everything that has been put into its containers on the way. */
	protected MovingStructure withCurrentData() {
		List<MovingStructure.Part> parts = new ArrayList<>();

		for (MovingStructure.Part part : structure().parts()) {
			BlockEntity blockEntity = blockEntities.get(part.pos());
			CompoundTag data = blockEntity == null ? part.data() : blockEntity.saveWithFullMetadata(level().registryAccess());
			parts.add(new MovingStructure.Part(part.pos(), part.state(), data));
		}

		return new MovingStructure(parts, structure().welds());
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(STRUCTURE, MovingStructure.EMPTY);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	/** Every side calculates the movement itself, so positions sent by the usual way would only disturb. */
	@Override
	public InterpolationHandler getInterpolation() {
		return ignoredPositions;
	}

	@Override
	public boolean isPickable() {
		return false;
	}
}
