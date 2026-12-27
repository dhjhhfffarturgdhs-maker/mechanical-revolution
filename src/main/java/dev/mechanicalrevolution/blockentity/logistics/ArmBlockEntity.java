package dev.mechanicalrevolution.blockentity.logistics;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;

import dev.mechanicalrevolution.blockentity.ClientTicking;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.blockentity.RedstoneListener;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.logistics.ArmPoint;
import dev.mechanicalrevolution.mechanics.MechanicalLoad;
import dev.mechanicalrevolution.registry.ModBlockEntities;
import dev.mechanicalrevolution.registry.ModComponents;

/**
 * Carries items between the places it was taught. The movement is divided into phases that take a time depending on the
 * speed; players only hear when a new phase begins and draw the movement themselves.
 */
public class ArmBlockEntity extends KineticBlockEntity
		implements ServerTicking, ClientTicking, Filtered, RedstoneListener, Inspectable {
	private static final double TICKS_PER_SWING = 24;
	private static final int ITEMS_PER_SWING = 16;
	private static final double TORQUE = 30;

	private final ItemFilter filter = new ItemFilter(this::setChanged);
	private final MechanicalLoad load = speed -> isMoving() ? TORQUE : 1;
	private List<ArmPoint> points = List.of();
	private ItemStack held = ItemStack.EMPTY;
	/** Place the claw is leaving, or null for the resting position. */
	private @Nullable BlockPos from;
	/** Place the claw is moving to, or null while there is nothing to do. */
	private @Nullable BlockPos to;
	private double progress;
	private double previousProgress;
	private int nextTarget;
	private boolean stopped;

	public ArmBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.MECHANICAL_ARM, pos, state);
	}

	@Override
	public ItemFilter filter() {
		return filter;
	}

	@Override
	public MechanicalLoad mechanicalLoad() {
		return load;
	}

	public ItemStack held() {
		return held;
	}

	public @Nullable BlockPos from() {
		return from;
	}

	public @Nullable BlockPos to() {
		return to;
	}

	public double progress(float partialTick) {
		return previousProgress + (progress - previousProgress) * partialTick;
	}

	/** Sets the whole movement from outside, for pictures that belong to no world. */
	public void show(@Nullable BlockPos from, BlockPos to, double progress, ItemStack held) {
		this.from = from;
		this.to = to;
		this.progress = progress;
		previousProgress = progress;
		this.held = held;
	}

	private boolean isMoving() {
		return to != null;
	}

	@Override
	public void onRedstone(boolean powered) {
		stopped = powered;
	}

	private void swing() {
		previousProgress = progress;

		if (isMoving()) {
			progress = Math.min(1.0, progress + Math.min(4.0, Math.abs(rpm()) / 64) / TICKS_PER_SWING);
		}
	}

	@Override
	public void clientTick() {
		swing();
	}

	@Override
	public void serverTick(ServerLevel level) {
		swing();

		if (to == null) {
			if (!stopped && level.getGameTime() % 10 == 0 && Math.abs(rpm()) >= 8) {
				moveTo(held.isEmpty() ? findSource(level) : findTarget(level));
			}

			return;
		}

		if (progress < 1.0) {
			return;
		}

		ArmPoint reached = points.stream().filter(point -> point.pos().equals(to)).findFirst().orElse(null);
		from = to;
		to = null;
		progress = 0;

		if (reached != null) {
			if (held.isEmpty()) {
				held = take(level, reached);
			} else {
				put(level, reached);
			}
		}

		ArmPoint next = stopped ? null : held.isEmpty() ? findSource(level) : findTarget(level);

		if (next != null) {
			to = next.pos();
		}

		previousProgress = 0;
		sync();
	}

	private void moveTo(@Nullable ArmPoint point) {
		if (point != null) {
			to = point.pos();
			progress = 0;
			previousProgress = 0;
			sync();
		}
	}

	private @Nullable Storage<ItemVariant> storage(ServerLevel level, ArmPoint point) {
		return ItemStorage.SIDED.find(level, point.pos(), point.side());
	}

	/** Whether there is a target with room for some of an item. */
	private boolean hasTargetFor(ServerLevel level, ItemStack stack) {
		return filter.test(stack) && points.stream().filter(ArmPoint::target).anyMatch(point -> accepts(level, point, stack));
	}

	private boolean accepts(ServerLevel level, ArmPoint point, ItemStack stack) {
		Storage<ItemVariant> storage = storage(level, point);
		return storage != null && StorageUtil.simulateInsert(storage, ItemVariant.of(stack), stack.getCount(), null) > 0;
	}

	private @Nullable ArmPoint findSource(ServerLevel level) {
		for (ArmPoint point : points) {
			if (point.target()) {
				continue;
			}

			if (level.getBlockEntity(point.pos()) instanceof ConveyorBlockEntity belt) {
				if (belt.line().cargo().stream().anyMatch(cargo -> hasTargetFor(level, cargo.load()))) {
					return point;
				}
			} else {
				Storage<ItemVariant> storage = storage(level, point);

				if (storage != null && findGoods(level, storage) != null) {
					return point;
				}
			}
		}

		return null;
	}

	/**
	 * The first thing in a storage that can be taken out and that a target wants. Fabric has a helper for this, but it keeps a
	 * transaction open while it asks, and then the targets could not be tried out.
	 */
	private @Nullable ItemVariant findGoods(ServerLevel level, Storage<ItemVariant> storage) {
		for (StorageView<ItemVariant> slot : storage.nonEmptyViews()) {
			ItemVariant item = slot.getResource();

			if (hasTargetFor(level, item.toStack()) && StorageUtil.simulateExtract(slot, item, 1, null) > 0) {
				return item;
			}
		}

		return null;
	}

	/** Goes through all targets in turn, so that several machines are supplied evenly. */
	private @Nullable ArmPoint findTarget(ServerLevel level) {
		List<ArmPoint> targets = points.stream().filter(ArmPoint::target).toList();

		for (int attempt = 0; attempt < targets.size(); attempt++) {
			int index = (nextTarget + attempt) % targets.size();

			if (accepts(level, targets.get(index), held)) {
				nextTarget = index + 1;
				return targets.get(index);
			}
		}

		return null;
	}

	private ItemStack take(ServerLevel level, ArmPoint point) {
		if (level.getBlockEntity(point.pos()) instanceof ConveyorBlockEntity belt) {
			return belt.take(stack -> hasTargetFor(level, stack), ITEMS_PER_SWING);
		}

		Storage<ItemVariant> storage = storage(level, point);

		if (storage == null) {
			return ItemStack.EMPTY;
		}

		ItemVariant item = findGoods(level, storage);

		if (item == null) {
			return ItemStack.EMPTY;
		}

		try (Transaction transaction = Transaction.openOuter()) {
			long taken = storage.extract(item, Math.min(ITEMS_PER_SWING, item.toStack().getMaxStackSize()), transaction);
			transaction.commit();
			return taken == 0 ? ItemStack.EMPTY : item.toStack((int) taken);
		}
	}

	private void put(ServerLevel level, ArmPoint point) {
		Storage<ItemVariant> storage = storage(level, point);

		if (storage != null) {
			TransferBlockEntity.insert(storage, held);
		}
	}

	/** Takes over what the item has learned. Places that are too far away are forgotten. */
	@Override
	protected void applyImplicitComponents(DataComponentGetter components) {
		super.applyImplicitComponents(components);
		points = new ArrayList<>(components.getOrDefault(ModComponents.ARM_POINTS, List.of())).stream()
				.filter(point -> point.isInReach(worldPosition)).toList();
	}

	@Override
	protected void collectImplicitComponents(DataComponentMap.Builder components) {
		super.collectImplicitComponents(components);

		if (!points.isEmpty()) {
			components.set(ModComponents.ARM_POINTS, points);
		}
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		lines.accept("arm_sources", String.valueOf(points.stream().filter(point -> !point.target()).count()));
		lines.accept("arm_targets", String.valueOf(points.stream().filter(ArmPoint::target).count()));
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);

		if (level != null) {
			Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), held);
			held = ItemStack.EMPTY;
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		filter.save(output);
		output.store("Points", ArmPoint.LIST_CODEC, points);
		output.store("Held", ItemStack.OPTIONAL_CODEC, held);
		output.storeNullable("From", BlockPos.CODEC, from);
		output.storeNullable("To", BlockPos.CODEC, to);
		output.putDouble("Progress", progress);
		output.putBoolean("Stopped", stopped);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		filter.load(input);
		points = input.read("Points", ArmPoint.LIST_CODEC).orElse(List.of());
		held = input.read("Held", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
		from = input.read("From", BlockPos.CODEC).orElse(null);
		to = input.read("To", BlockPos.CODEC).orElse(null);
		progress = input.getDoubleOr("Progress", 0);
		previousProgress = progress;
		stopped = input.getBooleanOr("Stopped", false);
	}
}
