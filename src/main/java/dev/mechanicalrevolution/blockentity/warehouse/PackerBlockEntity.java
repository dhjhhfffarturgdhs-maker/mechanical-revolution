package dev.mechanicalrevolution.blockentity.warehouse;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.item.base.SingleStackStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;

import dev.mechanicalrevolution.block.SimpleEntityBlock;
import dev.mechanicalrevolution.block.warehouse.PackerBlock;
import dev.mechanicalrevolution.blockentity.Adjustable;
import dev.mechanicalrevolution.blockentity.Demonstrable;
import dev.mechanicalrevolution.blockentity.Named;
import dev.mechanicalrevolution.blockentity.Usable;
import dev.mechanicalrevolution.blockentity.electric.ElectronicBlockEntity;
import dev.mechanicalrevolution.item.ParcelItem;
import dev.mechanicalrevolution.network.ClientBridge;
import dev.mechanicalrevolution.network.WorldEffects;
import dev.mechanicalrevolution.power.Appliance;
import dev.mechanicalrevolution.rail.Timetable;
import dev.mechanicalrevolution.registry.ModBlockEntities;
import dev.mechanicalrevolution.registry.ModSounds;
import dev.mechanicalrevolution.warehouse.Parcel;
import dev.mechanicalrevolution.warehouse.Warehouse;

/**
 * Turns goods from the storage behind it into parcels, or the other way round. It works for all terminals with its number, and
 * while it gets a signal it packs whatever it finds.
 */
public class PackerBlockEntity extends ElectronicBlockEntity
		implements Usable, Adjustable, Named, Demonstrable, SimpleEntityBlock.FillLevel {
	/** Time a parcel needs from one end to the other. */
	public static final int DURATION = 16;
	/** Ticks between two attempts to find something to do. */
	private static final int INTERVAL = 5;

	private int number = 1;
	private String address = "";
	private ItemStack parcel = ItemStack.EMPTY;
	private long since;
	private boolean changed;
	/** Progress in a picture of the encyclopedia, where no time passes. */
	private double shown = 0.75;

	/** The place for one parcel. Belts, hoppers and loaders reach it from every side. */
	private final SingleStackStorage box = new SingleStackStorage() {
		@Override
		protected ItemStack getStack() {
			return parcel;
		}

		@Override
		protected void setStack(ItemStack stack) {
			parcel = stack;
		}

		@Override
		protected boolean canInsert(ItemVariant item) {
			return accepts(item);
		}

		@Override
		protected boolean canExtract(ItemVariant item) {
			return !isUnpacking() && !isMoving();
		}

		@Override
		protected int getCapacity(ItemVariant item) {
			return 1;
		}

		@Override
		protected void onFinalCommit() {
			startMoving();
		}
	};

	public PackerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.PACKER, pos, state, Appliance.PACKER);
	}

	public SingleStackStorage box() {
		return box;
	}

	public ItemStack parcel() {
		return parcel;
	}

	public boolean isUnpacking() {
		return getBlockState().getValue(PackerBlock.UNPACKING);
	}

	private Direction front() {
		return getBlockState().getValue(PackerBlock.FACING);
	}

	/** Whether this is a parcel it has to open. */
	private boolean accepts(ItemVariant item) {
		Parcel content = ParcelItem.read(item.toStack());
		return isUnpacking() && content != null && ParcelItem.mayLeaveAt(address, item);
	}

	private void startMoving() {
		since = level == null ? 0 : level.getGameTime();
		changed = true;
		setChanged();
	}

	private boolean isMoving() {
		return level != null && level.getGameTime() - since < DURATION;
	}

	/** How far the parcel has come, from 0 to 1. */
	public double progress(float partialTick) {
		return level == null ? shown : Math.clamp((level.getGameTime() - since + partialTick) / DURATION, 0.0, 1.0);
	}

	private @Nullable Storage<ItemVariant> storage(ServerLevel server, Direction side) {
		return ItemStorage.SIDED.find(server, worldPosition.relative(side), side.getOpposite());
	}

	/** The storage it belongs to. */
	public @Nullable Storage<ItemVariant> goods(ServerLevel server) {
		return storage(server, front().getOpposite());
	}

	@Override
	public void serverTick(ServerLevel server) {
		super.serverTick(server);

		if (changed) {
			changed = false;
			sync();
			server.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
		}

		if (!isRunning()) {
			return;
		}

		if (!isUnpacking()) {
			Warehouse.report(server, this);
		}

		if (!parcel.isEmpty() && isMoving() || (server.getGameTime() + worldPosition.asLong()) % INTERVAL != 0) {
			return;
		}

		if (isUnpacking()) {
			if (parcel.isEmpty()) {
				StorageUtil.move(storage(server, front()), box, this::accepts, 1, null);
			} else {
				unpack(server);
			}
		} else if (parcel.isEmpty()) {
			pack(server);
		} else {
			send(server);
		}
	}

	// ---------------------------------------------------------------------------------------------------- packing

	private void pack(ServerLevel server) {
		Storage<ItemVariant> goods = goods(server);

		if (goods == null) {
			return;
		}

		if (server.hasNeighborSignal(worldPosition)) {
			List<ItemStack> content = takeAnything(goods);

			if (!content.isEmpty()) {
				hold(server, ParcelItem.pack(address, content));
			}

			return;
		}

		for (StockTerminalBlockEntity terminal : Warehouse.terminals(server, number, worldPosition)) {
			ItemStack packed = terminal.fill(goods);

			if (!packed.isEmpty()) {
				hold(server, packed);
				return;
			}
		}
	}

	private static List<ItemStack> takeAnything(Storage<ItemVariant> goods) {
		List<ItemStack> result = new ArrayList<>();

		try (Transaction transaction = Transaction.openOuter()) {
			for (StorageView<ItemVariant> slot : goods.nonEmptyViews()) {
				ItemVariant item = slot.getResource();

				if (ParcelItem.mayPack(item)) {
					int taken = (int) slot.extract(item, Math.min(slot.getAmount(), item.toStack().getMaxStackSize()), transaction);

					if (taken > 0) {
						result.add(item.toStack(taken));
					}
				}

				if (result.size() == Parcel.SLOTS) {
					break;
				}
			}

			transaction.commit();
		}

		return result;
	}

	private void hold(ServerLevel server, ItemStack packed) {
		parcel = packed;
		startMoving();
		WorldEffects.sound(server, worldPosition, ModSounds.TAPE, 0.7, 1);
	}

	/** Lays the finished parcel on whatever is in front, or drops it. */
	private void send(ServerLevel server) {
		Direction front = front();
		Storage<ItemVariant> target = storage(server, front);

		if (target != null) {
			StorageUtil.move(box, target, item -> true, 1, null);
			return;
		}

		BlockPos outside = worldPosition.relative(front);

		if (server.getBlockState(outside).getCollisionShape(server, outside).isEmpty()) {
			Vec3 middle = outside.getCenter();
			ItemEntity dropped = new ItemEntity(server, middle.x - 0.3 * front.getStepX(), middle.y - 0.3, middle.z - 0.3 * front.getStepZ(), parcel);
			dropped.setDeltaMovement(front.getStepX() * 0.12, 0.05, front.getStepZ() * 0.12);
			server.addFreshEntity(dropped);
			parcel = ItemStack.EMPTY;
			startMoving();
		}
	}

	// -------------------------------------------------------------------------------------------------- unpacking

	/** Puts as much as possible into the storage and keeps the rest. */
	private void unpack(ServerLevel server) {
		Parcel content = ParcelItem.read(parcel);
		Storage<ItemVariant> goods = goods(server);

		if (goods == null) {
			return;
		}

		List<ItemStack> rest = new ArrayList<>();
		boolean moved = content == null || content.content().isEmpty();

		if (content != null) {
			try (Transaction transaction = Transaction.openOuter()) {
				for (ItemStack stack : content.content()) {
					int inserted = (int) goods.insert(ItemVariant.of(stack), stack.getCount(), transaction);
					moved |= inserted > 0;

					if (inserted < stack.getCount()) {
						rest.add(stack.copyWithCount(stack.getCount() - inserted));
					}
				}

				transaction.commit();
			}
		}

		if (rest.isEmpty()) {
			parcel = ItemStack.EMPTY;
			changed = true;
			WorldEffects.sound(server, worldPosition, ModSounds.TAPE, 0.7, 0.8);
			WorldEffects.burst(server, worldPosition.relative(front()), 0.5, ParticleTypes.CLOUD, 3, 0.2, 0.1, 0.01);
		} else if (moved) {
			parcel = ParcelItem.pack(content.address(), rest);
		}

		if (moved) {
			setChanged();
		}
	}

	// ----------------------------------------------------------------------------------------------------- players

	/** Lets players put in a parcel by hand. */
	@Override
	public InteractionResult useItem(Player player, InteractionHand hand, ItemStack stack, Direction side) {
		if (!parcel.isEmpty() || !accepts(ItemVariant.of(stack))) {
			return InteractionResult.PASS;
		}

		if (level != null && !level.isClientSide()) {
			parcel = stack.split(1);
			startMoving();
		}

		return InteractionResult.SUCCESS;
	}

	/** Shows the settings, or gives the parcel to a sneaking player. */
	@Override
	public InteractionResult useEmptyHand(Player player, Direction side) {
		if (level == null) {
			return InteractionResult.PASS;
		}

		if (player.isShiftKeyDown() && !parcel.isEmpty()) {
			if (!level.isClientSide()) {
				player.getInventory().placeItemBackInInventory(parcel);
				parcel = ItemStack.EMPTY;
				startMoving();
			}
		} else if (level.isClientSide()) {
			ClientBridge.openAdjustment(worldPosition);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);

		if (level != null) {
			Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), parcel);
			parcel = ItemStack.EMPTY;
		}
	}

	/** Comparators notice a parcel. */
	@Override
	public double fillLevel() {
		return parcel.isEmpty() ? 0 : 1;
	}

	@Override
	public void demonstrate() {
		parcel = ParcelItem.pack("", List.of());
	}

	/** Moves the parcel of a block that belongs to no world. */
	public void show(double progress) {
		shown = progress;
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		super.inspect(lines);
		lines.accept(isUnpacking() ? "packer_unpacking" : "packer_packing", "");
		lines.accept(!address.isEmpty() ? "packer_address" : isUnpacking() ? "packer_any_address" : "packer_no_address", address);

		if (!isUnpacking()) {
			lines.accept("warehouse_number", Integer.toString(number));
		}

		if (!parcel.isEmpty()) {
			lines.accept("packer_busy", "");
		}
	}

	// ---------------------------------------------------------------------------------------------------- settings

	@Override
	public String givenName() {
		return address;
	}

	@Override
	public void setGivenName(String name) {
		address = Timetable.cleanName(name);
		sync();
	}

	@Override
	public boolean mayBeNameless() {
		return true;
	}

	@Override
	public String nameLabel() {
		return "address";
	}

	@Override
	public int minValue() {
		return 1;
	}

	@Override
	public int maxValue() {
		return Warehouse.HIGHEST_NUMBER;
	}

	@Override
	public int valueStep() {
		return 1;
	}

	@Override
	public int value() {
		return number;
	}

	@Override
	public void setValue(int value) {
		number = value;
		sync();
	}

	@Override
	public String valueName() {
		return "warehouse";
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("Number", number);
		output.putString("Address", address);
		output.putLong("Since", since);

		if (!parcel.isEmpty()) {
			output.store("Parcel", ItemStack.CODEC, parcel);
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		number = input.getIntOr("Number", 1);
		address = input.getStringOr("Address", "");
		since = input.getLongOr("Since", 0);
		parcel = input.read("Parcel", ItemStack.CODEC).orElse(ItemStack.EMPTY);
	}
}
