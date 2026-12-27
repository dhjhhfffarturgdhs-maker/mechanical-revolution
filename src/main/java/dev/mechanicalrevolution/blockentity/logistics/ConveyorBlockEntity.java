package dev.mechanicalrevolution.blockentity.logistics;

import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;

import dev.mechanicalrevolution.block.logistics.BeltBlock;
import dev.mechanicalrevolution.blockentity.ClientTicking;
import dev.mechanicalrevolution.blockentity.Demonstrable;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.config.ServerConfig;
import dev.mechanicalrevolution.logistics.CargoLine;
import dev.mechanicalrevolution.logistics.CargoLine.Cargo;
import dev.mechanicalrevolution.logistics.ConveyorShape;
import dev.mechanicalrevolution.mechanics.MechanicalLoad;
import dev.mechanicalrevolution.mechanics.RotationUnits;
import dev.mechanicalrevolution.registry.ModItems;

/**
 * Carries items. Server and players simulate the same movement, so nothing is sent while items just run from belt to belt.
 * News are only sent when something is added or taken away, plus a correction every two seconds.
 */
public class ConveyorBlockEntity extends KineticBlockEntity implements ServerTicking, ClientTicking, Inspectable, Demonstrable {
	/** Radius of the rollers in blocks: the belt runs as fast as their surface. */
	private static final double ROLLER_RADIUS = 0.25;
	private static final double BELT_FRICTION = 0.4;
	private static final double FRICTION_PER_ITEM = 0.8;
	private static final double GRIP = 0.45;
	private static final int CORRECTION_INTERVAL = 40;
	private static final int DELIVERY_INTERVAL = 4;
	private static final double PARCEL_LENGTH = 0.62;

	private final CargoLine<ItemStack> line = new CargoLine<>(stack -> stack.is(ModItems.PARCEL) ? PARCEL_LENGTH : CargoLine.SPACING);
	private final MechanicalLoad load = speed -> BELT_FRICTION + FRICTION_PER_ITEM * line.cargo().size();
	private double speedFactor = 1.0;
	/** Players have to hear about a change at once. */
	private boolean changed;
	/** Something changed that players can work out themselves. */
	private boolean moved;

	public ConveyorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	@Override
	public MechanicalLoad mechanicalLoad() {
		return load;
	}

	public CargoLine<ItemStack> line() {
		return line;
	}

	@Override
	public void demonstrate() {
		demonstrate(new ItemStack(Items.IRON_INGOT));
	}

	@Override
	public void demonstrate(ItemStack example) {
		line.add(example, 0.5, 0);
	}

	public Direction travel() {
		return getBlockState().getValue(BeltBlock.FACING);
	}

	public ConveyorShape shape() {
		return ((BeltBlock) getBlockState().getBlock()).shape(getBlockState());
	}

	/** Speed of the belt in blocks per second. */
	public double beltSpeed() {
		return Math.abs(omega()) * ROLLER_RADIUS * speedFactor;
	}

	@Override
	public void serverTick(ServerLevel level) {
		speedFactor = ServerConfig.get().get(ServerConfig.Option.CONVEYOR_SPEED);
		advance(level);
		long time = level.getGameTime() + worldPosition.asLong();

		if (time % 5 == 0 && !shape().isVertical()) {
			pickUp(level);
		}

		if (changed || moved && time % CORRECTION_INTERVAL == 0) {
			changed = false;
			moved = false;
			sync();
		}
	}

	@Override
	public void clientTick() {
		if (level != null) {
			advance(level);
		}
	}

	private void advance(Level level) {
		double speed = beltSpeed();

		if (speed < 0.01) {
			return;
		}

		if (!line.isEmpty()) {
			line.advance(speed * RotationUnits.TICK_SECONDS / shape().length(), exitPosition(level), lineAhead(level),
					(cargo, overshoot) -> pass(level, cargo, overshoot));
			setChanged();
		}

		if (!shape().isVertical()) {
			carryEntities(level, speed * RotationUnits.TICK_SECONDS);
		}
	}

	/** Lifts and drops leave in the middle unless the shaft goes on. */
	private double exitPosition(Level level) {
		return shape().isVertical() && !shaftGoesOn(level) ? 0.5 : 1.0;
	}

	private boolean shaftGoesOn(Level level) {
		return belt(level, nextInShaft()) instanceof ConveyorBlockEntity next && next.shape() == shape();
	}

	private BlockPos nextInShaft() {
		return shape() == ConveyorShape.LIFT ? worldPosition.above() : worldPosition.below();
	}

	static @Nullable ConveyorBlockEntity belt(Level level, BlockPos pos) {
		return level.getBlockEntity(pos) instanceof ConveyorBlockEntity belt ? belt : null;
	}

	private BlockPos target(Direction direction) {
		BlockPos beside = worldPosition.relative(direction);
		return shape() == ConveyorShape.RISING ? beside.above() : beside;
	}

	/** The belt next to this one. One that leads down starts a block lower. */
	private @Nullable ConveyorBlockEntity nextBelt(Level level, Direction direction) {
		BlockPos target = target(direction);
		ConveyorBlockEntity next = belt(level, target);
		return next == null && belt(level, target.below()) instanceof ConveyorBlockEntity lower && lower.shape() == ConveyorShape.FALLING
				&& lower.travel() == direction ? lower : next;
	}

	/** The line that goes on where this one ends, so that loads do not touch where two blocks meet. */
	protected @Nullable CargoLine<ItemStack> lineAhead(Level level) {
		if (shape().isVertical()) {
			return shaftGoesOn(level) && belt(level, nextInShaft()) instanceof ConveyorBlockEntity next ? next.line : null;
		}

		ConveyorBlockEntity next = nextBelt(level, travel());
		return next != null && next.entry(travel()) == 0 ? next.line : null;
	}

	/** Hands an item over at the end of the belt. */
	protected boolean pass(Level level, Cargo<ItemStack> cargo, double overshoot) {
		if (shape().isVertical() && shaftGoesOn(level)) {
			return passToBelt(belt(level, nextInShaft()), cargo, overshoot, shape() == ConveyorShape.LIFT ? Direction.UP : Direction.DOWN);
		}

		return pass(level, cargo, overshoot, travel());
	}

	/** Hands an item over to whatever is next to this block in a horizontal direction. */
	protected boolean pass(Level level, Cargo<ItemStack> cargo, double overshoot, Direction direction) {
		ConveyorBlockEntity next = nextBelt(level, direction);

		if (next != null) {
			return passToBelt(next, cargo, overshoot * shape().length(), direction);
		}

		return level instanceof ServerLevel server && deliver(server, cargo, target(direction), direction);
	}

	/** Whether there is a belt or a container next to this block that things can go into. */
	protected boolean leadsSomewhere(Level level, Direction direction) {
		ConveyorBlockEntity next = nextBelt(level, direction);
		return next != null ? next.entry(direction) >= 0 : ItemStorage.SIDED.find(level, target(direction), direction.getOpposite()) != null;
	}

	private boolean passToBelt(ConveyorBlockEntity next, Cargo<ItemStack> cargo, double overshoot, Direction direction) {
		if (!next.receive(cargo.load(), direction, overshoot, cargo.side(), false)) {
			return false;
		}

		moved = true;
		return true;
	}

	/** Puts an item into a container or drops it at the open end. */
	private boolean deliver(ServerLevel server, Cargo<ItemStack> cargo, BlockPos target, Direction direction) {
		if (server.getGameTime() % DELIVERY_INTERVAL != 0) {
			return false;
		}

		Storage<ItemVariant> storage = ItemStorage.SIDED.find(server, target, direction.getOpposite());
		ItemStack stack = cargo.load();

		if (storage != null) {
			try (Transaction transaction = Transaction.openOuter()) {
				long inserted = storage.insert(ItemVariant.of(stack), stack.getCount(), transaction);
				transaction.commit();

				if (inserted > 0) {
					stack.shrink((int) inserted);
					changed = true;
				}
			}

			return stack.isEmpty();
		}

		if (!server.getBlockState(target).getCollisionShape(server, target).isEmpty()) {
			return false;
		}

		Vec3 end = place(1.0, 0.0);
		ItemEntity dropped = new ItemEntity(server, end.x, end.y + 0.1, end.z, stack);
		double push = 0.12 + beltSpeed() * 0.03;
		dropped.setDeltaMovement(direction.getStepX() * push, 0.05, direction.getStepZ() * push);
		server.addFreshEntity(dropped);
		changed = true;
		return true;
	}

	/** Position on the belt at which something coming from a certain direction arrives, or -1 when it cannot. */
	private double entry(Direction direction) {
		ConveyorShape shape = shape();
		Direction travel = travel();

		if (shape.isVertical()) {
			return direction == Direction.UP || direction == Direction.DOWN ? 0.0 : direction == travel.getOpposite() ? -1 : 0.5;
		}

		if (direction == travel.getOpposite()) {
			return -1; // Head-on
		}

		Direction from = switch (shape) {
			case LEFT -> travel.getClockWise();
			case RIGHT -> travel.getCounterClockWise();
			default -> travel;
		};

		if (direction == from) {
			return 0.0;
		}

		return shape == ConveyorShape.RISING || shape == ConveyorShape.FALLING ? -1 : 0.5;
	}

	/**
	 * Takes an item.
	 *
	 * @param direction in which it moves
	 * @param overshoot how far in blocks it has already moved into this block
	 * @param side      distance from the middle of the belt it comes from
	 * @param news      whether players cannot know about this item yet
	 * @return whether there was room
	 */
	public boolean receive(ItemStack stack, Direction direction, double overshoot, double side, boolean news) {
		double entry = entry(direction);

		if (entry < 0) {
			return false;
		}

		double position = Math.min(0.9, entry + (entry == 0 ? overshoot / shape().length() : 0));

		if (!line.hasRoom(stack, position)) {
			return false;
		}

		// Joining from the side means starting at the edge of the belt: coming from the left when moving to the right.
		double start = entry == 0 || shape().isVertical() ? side : direction == travel().getClockWise() ? 0.5
				: direction == travel().getCounterClockWise() ? -0.5 : 0.0;
		line.add(stack, position, start);
		moved = true;
		changed |= news;
		setChanged();
		return true;
	}

	/** Whether {@link #receive} would work right now. */
	public boolean hasRoomFrom(Direction direction, ItemStack stack) {
		double entry = entry(direction);
		return entry >= 0 && line.hasRoom(stack, entry);
	}

	/** Takes the first matching item off the belt, or returns an empty stack. */
	public ItemStack take(Predicate<ItemStack> wanted, int count) {
		for (Cargo<ItemStack> cargo : List.copyOf(line.cargo())) {
			if (wanted.test(cargo.load())) {
				ItemStack taken = cargo.load().split(count);

				if (cargo.load().isEmpty()) {
					line.remove(cargo);
				}

				changed = true;
				setChanged();
				return taken;
			}
		}

		return ItemStack.EMPTY;
	}

	/** Exchanges an item on the belt for another one, for example because it has been washed on its way. */
	public void exchange(Cargo<ItemStack> cargo, ItemStack stack) {
		cargo.setLoad(stack);
		changed = true;
		setChanged();
	}

	/** Turns a position on the belt into one in the world. */
	public Vec3 place(double position, double side) {
		ConveyorShape.Point point = shape().at(position, side);
		double x = point.x() - 0.5;
		double z = point.z() - 0.5;
		double turnedX = switch (travel()) {
			case SOUTH -> x;
			case NORTH -> -x;
			case EAST -> z;
			default -> -z;
		};
		double turnedZ = switch (travel()) {
			case SOUTH -> z;
			case NORTH -> -z;
			case EAST -> -x;
			default -> x;
		};
		return new Vec3(worldPosition.getX() + 0.5 + turnedX, worldPosition.getY() + point.y(), worldPosition.getZ() + 0.5 + turnedZ);
	}

	private AABB surface() {
		boolean slope = shape() == ConveyorShape.RISING || shape() == ConveyorShape.FALLING;
		return new AABB(worldPosition.getX(), worldPosition.getY() + ConveyorShape.SURFACE - 0.05, worldPosition.getZ(),
				worldPosition.getX() + 1, worldPosition.getY() + (slope ? 1.7 : 0.75), worldPosition.getZ() + 1);
	}

	/** Items that fall onto the belt become cargo. */
	private void pickUp(ServerLevel level) {
		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, surface(), ItemEntity::isAlive)) {
			if (!item.onGround() || !line.hasRoom(item.getItem(), 0.5)) {
				continue;
			}

			line.add(item.getItem().copy(), 0.5, 0.0);
			item.discard();
			changed = true;
			setChanged();
		}
	}

	/** Moves everybody standing on the belt. Players do this on their own computer. */
	private void carryEntities(Level level, double distance) {
		Vec3 from = place(0.4, 0);
		Vec3 to = place(0.6, 0);
		Vec3 push = new Vec3(to.x - from.x, 0, to.z - from.z).normalize().scale(distance * GRIP);
		Class<? extends Entity> kind = level.isClientSide() ? Player.class : Entity.class;

		for (Entity entity : level.getEntitiesOfClass(kind, surface(), Entity::onGround)) {
			boolean ownPlayer = entity instanceof Player player && player.isLocalPlayer();

			if (level.isClientSide() ? ownPlayer : !(entity instanceof Player)) {
				entity.setDeltaMovement(entity.getDeltaMovement().add(push));
			}
		}
	}

	protected void markChanged() {
		changed = true;
		setChanged();
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		lines.accept("belt_speed", String.format(Locale.ROOT, "%.1f", beltSpeed()));
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);

		if (level != null) {
			line.cargo().forEach(cargo -> Containers.dropItemStack(level, pos.getX(), pos.getY() + 0.5, pos.getZ(), cargo.load()));
			line.clear();
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putDouble("SpeedFactor", speedFactor);
		ValueOutput.ValueOutputList list = output.childrenList("Cargo");

		for (Cargo<ItemStack> cargo : line.cargo()) {
			ValueOutput entry = list.addChild();
			entry.store("Item", ItemStack.CODEC, cargo.load());
			entry.putDouble("Position", cargo.position());
			entry.putDouble("Side", cargo.side());
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		speedFactor = input.getDoubleOr("SpeedFactor", 1.0);
		line.clear();

		for (ValueInput entry : input.childrenListOrEmpty("Cargo")) {
			entry.read("Item", ItemStack.CODEC).ifPresent(stack ->
					line.add(stack, entry.getDoubleOr("Position", 0), entry.getDoubleOr("Side", 0)));
		}
	}
}
