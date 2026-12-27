package dev.mechanicalrevolution.blockentity.machine;

import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.fabricmc.fabric.api.transfer.v1.item.InventoryStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;

import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.blockentity.Demonstrable;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.ItemHolder;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.config.ServerConfig;
import dev.mechanicalrevolution.machine.MachineKind;
import dev.mechanicalrevolution.machine.MachineMenu;
import dev.mechanicalrevolution.mechanics.MechanicalLoad;
import dev.mechanicalrevolution.registry.ModItems;

/** Base of all powered machines: slots, window, speed, load and sound. Subclasses say what one tick of work means. */
public abstract class MachineBlockEntity extends KineticBlockEntity
		implements ServerTicking, ItemHolder, WorldlyContainer, ExtendedScreenHandlerFactory<MachineMenu.Opening>, Inspectable, Demonstrable {
	/** Speed at which machines need exactly the time given in their recipes. */
	private static final double REFERENCE_RPM = 64;
	private static final double SLOWEST_RPM = 8;
	private static final double MAX_RATE = 4;
	private static final double IDLE_SHARE = 0.04;
	private static final int PUSH_INTERVAL = 8;

	private final MachineKind kind;
	private final NonNullList<ItemStack> items;
	private boolean busy;
	private final MechanicalLoad load = speed -> workingTorque() * (busy ? 1.0 : IDLE_SHARE);
	private boolean sentBusy;
	private ItemStack sentItem = ItemStack.EMPTY;
	private int mode;
	/** Share of the current piece of work that is done. */
	protected double progress;

	/** Numbers for the window: progress in thousandths, whether the machine has work, the mode, and fuel in thousandths. */
	private final ContainerData data = new ContainerData() {
		@Override
		public int get(int index) {
			return switch (index) {
				case 0 -> (int) Math.round(1000 * Math.clamp(shownProgress(), 0.0, 1.0));
				case 1 -> busy ? 1 : 0;
				case 2 -> mode;
				default -> (int) Math.round(1000 * fuelLeft());
			};
		}

		@Override
		public void set(int index, int value) {
			// Only the server knows the truth.
		}

		@Override
		public int getCount() {
			return MachineMenu.DATA_COUNT;
		}
	};

	protected MachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, MachineKind kind) {
		super(type, pos, state);
		this.kind = kind;
		items = NonNullList.withSize(kind.slotCount(), ItemStack.EMPTY);
	}

	public MachineKind kind() {
		return kind;
	}

	/**
	 * Does one tick of work.
	 *
	 * @param rate speed of the machine, 1 at 64 RPM and 0 while it stands still
	 * @return whether there is something to do. Without work the machine hardly brakes its shaft
	 */
	protected abstract boolean work(ServerLevel level, double rate);

	/** Called about twice per second while working, for sounds and particles. */
	protected void showWork(ServerLevel level) {
	}

	/** Torque in N·m that is needed while there is work. */
	protected double workingTorque() {
		return kind.torque();
	}

	/** How fast it can work right now, 1 at 64 RPM and 0 while it stands still. */
	protected double workingSpeed() {
		double rpm = Math.abs(rpm());
		return rpm < SLOWEST_RPM ? 0.0 : Math.min(MAX_RATE, rpm / REFERENCE_RPM);
	}

	/** What the arrow in the window shows, from 0 to 1. */
	protected double shownProgress() {
		return progress;
	}

	protected double fuelLeft() {
		return 0.0;
	}

	/** Whether the machine has work, known on both sides. */
	public boolean isBusy() {
		return busy;
	}

	public int mode() {
		return mode;
	}

	/** Switches to the other way of working. */
	public void switchMode() {
		mode = 1 - mode;
		sync();
	}

	/** Tanks for the window, from left to right. */
	public List<FluidTank> tanks() {
		return List.of();
	}

	@Override
	public MechanicalLoad mechanicalLoad() {
		return load;
	}

	@Override
	public void serverTick(ServerLevel level) {
		double rate = workingSpeed() * ServerConfig.get().get(ServerConfig.Option.MACHINE_SPEED);
		busy = work(level, rate);

		if (busy && rate > 0 && (level.getGameTime() + worldPosition.asLong()) % 12 == 0) {
			showWork(level);
		}

		if (level.getGameTime() % PUSH_INTERVAL == 0 && kind.outputs() > 0) {
			pushOutputs(level);
		}

		ItemStack shown = shownItem();

		if (busy != sentBusy || !ItemStack.isSameItemSameComponents(shown, sentItem)) {
			sentBusy = busy;
			sentItem = shown.copy();
			sync();
		}
	}

	@Override
	public void demonstrate() {
		busy = true;
		ItemStack example = switch (kind) {
			case PRESS, FORMER -> new ItemStack(Items.IRON_INGOT);
			case SAW -> new ItemStack(Items.OAK_LOG);
			case CRUSHER -> new ItemStack(Items.RAW_IRON);
			case GRINDER -> new ItemStack(Items.IRON_SWORD);
			case DEPLOYER -> new ItemStack(Items.STONE);
			case FILLER -> new ItemStack(Items.BUCKET);
			case ASSEMBLER -> new ItemStack(ModItems.UNFINISHED_MECHANISM);
			default -> ItemStack.EMPTY;
		};

		if (!example.isEmpty()) {
			items.set(0, example);
		}
	}

	/** The item players see inside the machine. */
	public ItemStack shownItem() {
		return kind.inputs() == 0 ? ItemStack.EMPTY : items.getFirst();
	}

	/** Hands finished items to a chest, conveyor or other machine in front. */
	private void pushOutputs(ServerLevel level) {
		if (outputsEmpty()) {
			return;
		}

		Direction front = getBlockState().getValue(FacingKineticBlock.FACING);
		Storage<ItemVariant> target = ItemStorage.SIDED.find(level, worldPosition.relative(outputSide(front)),
				outputSide(front).getOpposite());

		if (target != null) {
			StorageUtil.move(InventoryStorage.of(this, outputSide(front)), target, variant -> true, 16, null);
		}
	}

	/** Machines that work on the block in front hand over their items at the back. */
	protected Direction outputSide(Direction front) {
		return front;
	}

	private boolean outputsEmpty() {
		for (int slot = kind.firstOutput(); slot < kind.firstOutput() + kind.outputs(); slot++) {
			if (!items.get(slot).isEmpty()) {
				return false;
			}
		}

		return true;
	}

	/** Puts a finished item into the output slots and returns what did not fit. */
	protected ItemStack output(ItemStack stack) {
		return store(stack, kind.firstOutput(), kind.firstOutput() + kind.outputs());
	}

	/** Stores items or drops them when there is no room. */
	protected void outputOrDrop(ServerLevel level, ItemStack stack) {
		ItemStack rest = output(stack);

		if (!rest.isEmpty()) {
			Block.popResource(level, worldPosition, rest);
		}
	}

	protected boolean outputsFull() {
		for (int slot = kind.firstOutput(); slot < kind.firstOutput() + kind.outputs(); slot++) {
			if (items.get(slot).isEmpty()) {
				return false;
			}
		}

		return true;
	}

	@Override
	public NonNullList<ItemStack> items() {
		return items;
	}

	/** Whether an input slot accepts an item. Checked on the server; clients let it through and get corrected. */
	protected boolean accepts(int slot, ItemStack stack) {
		return true;
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return switch (kind.places().get(slot).role()) {
			case INPUT -> accepts(slot, stack);
			case FUEL -> level != null && level.fuelValues().isFuel(stack);
			case OUTPUT, TEMPLATE -> false;
		};
	}

	@Override
	public int[] getSlotsForFace(Direction side) {
		int template = kind.templateSlot();
		return IntStream.range(0, template < 0 ? items.size() : template).toArray();
	}

	@Override
	public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
		return canPlaceItem(slot, stack);
	}

	@Override
	public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
		return kind.places().get(slot).role() == MachineKind.Role.OUTPUT;
	}

	@Override
	public boolean canTakeItem(Container target, int slot, ItemStack stack) {
		return kind.places().get(slot).role() == MachineKind.Role.OUTPUT;
	}

	/** Pictures of items are not real, so they must not fall out when the machine is broken. */
	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		for (int slot = kind.templateSlot(); slot >= 0 && slot < items.size(); slot++) {
			items.set(slot, ItemStack.EMPTY);
		}

		super.preRemoveSideEffects(pos, state);
	}

	@Override
	public Component getDisplayName() {
		return getBlockState().getBlock().getName();
	}

	@Override
	public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
		return new MachineMenu(id, inventory, this, kind, data, worldPosition);
	}

	@Override
	public MachineMenu.Opening getScreenOpeningData(ServerPlayer player) {
		return new MachineMenu.Opening(worldPosition, kind);
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		lines.accept(busy ? "machine_busy" : "machine_idle", "");

		if (!kind.isElectric()) {
			lines.accept("needed_torque", String.format(Locale.ROOT, "%.0f", workingTorque()));
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, items);
		output.putDouble("Progress", progress);
		output.putBoolean("Busy", busy);
		output.putInt("Mode", mode);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		items.clear();
		ContainerHelper.loadAllItems(input, items);
		progress = input.getDoubleOr("Progress", 0);
		busy = input.getBooleanOr("Busy", false);
		mode = input.getIntOr("Mode", 0);
	}
}
