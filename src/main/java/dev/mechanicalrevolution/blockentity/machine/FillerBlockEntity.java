package dev.mechanicalrevolution.blockentity.machine;

import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorageUtil;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.InventoryStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.storage.base.CombinedStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;

import dev.mechanicalrevolution.blockentity.Usable;
import dev.mechanicalrevolution.machine.MachineKind;
import dev.mechanicalrevolution.network.WorldEffects;
import dev.mechanicalrevolution.recipe.MachineInput;
import dev.mechanicalrevolution.recipe.MachineRecipe;
import dev.mechanicalrevolution.recipe.ModRecipes;
import dev.mechanicalrevolution.registry.ModBlockEntities;
import dev.mechanicalrevolution.registry.ModSounds;

/**
 * Pours liquids from its left tank into empty buckets and bottles, and empties full ones into its right tank. This needs no
 * recipes: every container that other mods have made known works as well. Recipes tell it what becomes of other things when a
 * liquid is poured over them.
 */
public class FillerBlockEntity extends MachineBlockEntity implements Usable {
	private static final int TANK_BUCKETS = 4;
	/** Time for one container at 64 RPM in ticks. */
	private static final int TICKS = 24;

	private final FluidTank supply = new FluidTank(TANK_BUCKETS, true, this::setChanged);
	private final FluidTank drain = new FluidTank(TANK_BUCKETS, false, this::setChanged);
	private final List<FluidTank> tanks = List.of(supply, drain);
	private boolean changed = true;
	/** What it is working on, or null. */
	private @Nullable Pouring current;

	/**
	 * What happens to one item.
	 *
	 * @param result what it becomes
	 * @param liquid what is poured
	 * @param amount droplets that leave the left tank, or a negative number for droplets that enter the right one
	 * @param ticks  duration at 64 RPM
	 */
	private record Pouring(ItemStack result, FluidVariant liquid, long amount, int ticks) {
	}

	public FillerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.FILLER, pos, state, MachineKind.FILLER);
	}

	@Override
	public List<FluidTank> tanks() {
		return tanks;
	}

	/** Access for pipes. */
	public Storage<FluidVariant> fluidStorage() {
		return new CombinedStorage<>(tanks);
	}

	@Override
	public void setChanged() {
		super.setChanged();
		changed = true;
	}

	/** The container under the nozzle, as seen by the liquids. Works on a copy, so nothing real changes. */
	private static @Nullable Storage<FluidVariant> inside(SimpleContainer table) {
		return ContainerItemContext.ofSingleSlot(InventoryStorage.of(table, null).getSlot(0)).find(FluidStorage.ITEM);
	}

	@Override
	protected boolean accepts(int slot, ItemStack stack) {
		return inside(new SimpleContainer(stack.copyWithCount(1))) != null
				|| !(level instanceof ServerLevel server) || ModRecipes.all(server, kind()).stream().anyMatch(known -> known.uses(stack));
	}

	/** What to do with the waiting item, or null. */
	private @Nullable Pouring next(ServerLevel server) {
		Pouring pouring = pour();
		return pouring == null ? pourOver(server) : pouring;
	}

	/** Looks for a recipe. All recipes of this machine turn one item and a liquid into another item. */
	private @Nullable Pouring pourOver(ServerLevel server) {
		MachineInput input = new MachineInput(items().subList(0, 1), supply.amount > 0 ? supply.variant.getFluid() : Fluids.EMPTY, supply.amount);

		for (MachineRecipe recipe : ModRecipes.all(server, kind())) {
			if (recipe.fluid().isPresent() && recipe.inputs().size() == 1 && recipe.inputs().getFirst().count() == 1 && recipe.results().size() == 1
					&& recipe.select(input) != null) {
				return new Pouring(recipe.results().getFirst().item().copy(), supply.variant, recipe.fluid().get().droplets(), recipe.ticks());
			}
		}

		return null;
	}

	/** Tries to empty the waiting container, or to fill it when it is empty. Returns null when neither works. */
	private @Nullable Pouring pour() {
		if (getItem(0).isEmpty()) {
			return null;
		}

		SimpleContainer table = new SimpleContainer(getItem(0).copyWithCount(1));
		Storage<FluidVariant> inside = inside(table);

		if (inside == null) {
			return null;
		}

		try (Transaction transaction = Transaction.openOuter()) {
			for (StorageView<FluidVariant> view : inside.nonEmptyViews()) {
				FluidVariant liquid = view.getResource();
				long amount = view.getAmount();

				if (drain.fits(liquid, amount) && inside.extract(liquid, amount, transaction) == amount) {
					transaction.commit();
					return new Pouring(table.getItem(0), liquid, -amount, TICKS);
				}

				return null; // Full, but there is no room for its liquid.
			}

			FluidVariant liquid = supply.variant;
			long amount = supply.amount == 0 ? 0 : inside.insert(liquid, supply.amount, transaction);

			if (amount > 0) {
				transaction.commit();
				return new Pouring(table.getItem(0), liquid, amount, TICKS);
			}
		}

		return null;
	}

	private boolean hasRoom(ItemStack result) {
		for (int slot = kind().firstOutput(); slot < kind().firstOutput() + kind().outputs(); slot++) {
			ItemStack present = getItem(slot);

			if (present.isEmpty() || ItemStack.isSameItemSameComponents(present, result)
					&& present.getCount() + result.getCount() <= getMaxStackSize(present)) {
				return true;
			}
		}

		return result.isEmpty();
	}

	@Override
	protected boolean work(ServerLevel level, double rate) {
		if (changed) {
			changed = false;
			Pouring next = next(level);
			current = next != null && hasRoom(next.result) ? next : null;
		}

		if (current == null) {
			progress = 0;
			return false;
		}

		progress += rate / current.ticks;

		if (progress >= 1.0) {
			progress = Math.min(progress - 1.0, 0.5);
			finish(level);
			changed = true;
		}

		return true;
	}

	private void finish(ServerLevel level) {
		Pouring done = next(level);

		if (done == null || !hasRoom(done.result)) {
			return;
		}

		if (done.amount > 0) {
			supply.remove(done.amount);
		} else {
			drain.add(done.liquid, -done.amount);
		}

		getItem(0).shrink(1);
		outputOrDrop(level, done.result);
		WorldEffects.sound(level, worldPosition, ModSounds.CLUNK, 0.3, 1.4);
		sync();
	}

	@Override
	protected void showWork(ServerLevel level) {
		WorldEffects.burst(level, worldPosition, 0.6, ParticleTypes.SPLASH, 4, 0.1, 0.05, 0.02);
	}

	/** Lets players fill and empty the tanks with buckets. Containers for the machine itself go into its window. */
	@Override
	public InteractionResult useItem(Player player, InteractionHand hand, ItemStack stack, Direction side) {
		if (FluidStorageUtil.interactWithFluidStorage(fluidStorage(), player, hand)) {
			sync();
			return InteractionResult.SUCCESS;
		}

		return InteractionResult.PASS;
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		super.inspect(lines);

		for (FluidTank tank : tanks) {
			lines.accept(tank.isInput() ? "tank_in" : "tank_out", String.format(Locale.ROOT, "%.2f", (double) tank.amount / FluidConstants.BUCKET));
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		supply.writeData(output.child("Supply"));
		drain.writeData(output.child("Drain"));
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		supply.readData(input.childOrEmpty("Supply"));
		drain.readData(input.childOrEmpty("Drain"));
		changed = true;
	}
}
