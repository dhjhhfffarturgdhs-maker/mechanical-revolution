package dev.mechanicalrevolution.blockentity.machine;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorageUtil;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.CombinedStorage;

import dev.mechanicalrevolution.blockentity.Usable;
import dev.mechanicalrevolution.machine.MachineKind;
import dev.mechanicalrevolution.recipe.MachineInput;
import dev.mechanicalrevolution.recipe.MachineRecipe;
import dev.mechanicalrevolution.recipe.ModRecipes;
import dev.mechanicalrevolution.registry.ModSounds;

/** A machine that turns items and liquids into others according to its recipes. */
public class ProcessingBlockEntity extends MachineBlockEntity implements Usable {
	private static final int TANK_BUCKETS = 4;

	private final @Nullable FluidTank inputTank;
	private final @Nullable FluidTank outputTank;
	private final List<FluidTank> tanks = new ArrayList<>();
	private @Nullable MachineRecipe recipe;
	private boolean changed = true;

	public ProcessingBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, MachineKind kind) {
		super(type, pos, state, kind);
		inputTank = kind.takesFluid() ? new FluidTank(TANK_BUCKETS, true, this::setChanged).accepting(this::acceptsFluid) : null;
		outputTank = kind.givesFluid() ? new FluidTank(TANK_BUCKETS, false, this::setChanged) : null;

		if (inputTank != null) {
			tanks.add(inputTank);
		}

		if (outputTank != null) {
			tanks.add(outputTank);
		}
	}

	@Override
	public List<FluidTank> tanks() {
		return tanks;
	}

	/** Access for pipes, or null for machines without tanks. */
	public @Nullable Storage<FluidVariant> fluidStorage() {
		return tanks.isEmpty() ? null : new CombinedStorage<>(tanks);
	}

	private boolean acceptsFluid(FluidVariant variant) {
		return !(level instanceof ServerLevel server) || ModRecipes.all(server, kind()).stream()
				.anyMatch(known -> known.fluid().isPresent() && known.fluid().get().fluid().isSame(variant.getFluid()));
	}

	@Override
	protected boolean accepts(int slot, ItemStack stack) {
		return !(level instanceof ServerLevel server) || knowsItem(server, stack);
	}

	protected boolean knowsItem(ServerLevel server, ItemStack stack) {
		return ModRecipes.all(server, kind()).stream().anyMatch(known -> known.uses(stack));
	}

	@Override
	public void setChanged() {
		super.setChanged();
		changed = true;
	}

	private MachineInput input() {
		boolean filled = inputTank != null && inputTank.amount > 0;
		return new MachineInput(items().subList(0, kind().inputs()), filled ? inputTank.variant.getFluid() : Fluids.EMPTY,
				filled ? inputTank.amount : 0);
	}

	/** Finds something to make from the present ingredients. */
	protected @Nullable MachineRecipe findRecipe(ServerLevel level) {
		MachineInput input = input();
		return input.isEmpty() ? null : ModRecipes.all(level, kind()).stream()
				.filter(known -> known.select(input) != null).findFirst().orElse(null);
	}

	private boolean resultsFit(MachineRecipe made) {
		int from = kind().firstOutput();
		int to = from + kind().outputs();
		int freeSlots = 0;

		for (int slot = from; slot < to; slot++) {
			freeSlots += getItem(slot).isEmpty() ? 1 : 0;
		}

		for (MachineRecipe.Result result : made.results()) {
			boolean stacks = false;

			for (int slot = from; slot < to; slot++) {
				ItemStack present = getItem(slot);
				stacks |= ItemStack.isSameItemSameComponents(present, result.item())
						&& present.getCount() + result.item().getCount() <= getMaxStackSize(present);
			}

			if (!stacks && --freeSlots < 0) {
				return false;
			}
		}

		return made.fluidResult().isEmpty() || outputTank != null
				&& outputTank.fits(FluidVariant.of(made.fluidResult().get().fluid()), made.fluidResult().get().droplets());
	}

	@Override
	protected boolean work(ServerLevel level, double rate) {
		if (changed) {
			changed = false;
			MachineRecipe found = findRecipe(level);

			if (found == null || !found.equals(recipe)) {
				progress = 0;
			}

			recipe = found != null && resultsFit(found) ? found : null;
		}

		if (recipe == null) {
			progress = 0;
			return false;
		}

		if (!isReady(level, rate)) {
			return true;
		}

		progress += rate / recipe.ticks();

		if (progress >= 1.0) {
			progress = Math.min(progress - 1.0, 0.5);
			finish(level, recipe);
			changed = true;
		}

		return true;
	}

	/** Lets a machine wait for something else than speed, for example for heat. */
	protected boolean isReady(ServerLevel level, double rate) {
		return true;
	}

	private void finish(ServerLevel level, MachineRecipe made) {
		int[] taken = made.select(input());

		if (taken == null) {
			return;
		}

		for (int slot = 0; slot < taken.length; slot++) {
			if (taken[slot] > 0) {
				ItemStack stack = getItem(slot);
				ItemStack remainder = stack.getRecipeRemainder();
				stack.shrink(taken[slot]);

				if (stack.isEmpty()) {
					setItem(slot, remainder);
				} else if (!remainder.isEmpty()) {
					outputOrDrop(level, remainder);
				}
			}
		}

		made.fluid().ifPresent(portion -> inputTank.remove(portion.droplets()));
		made.fluidResult().ifPresent(portion -> outputTank.add(FluidVariant.of(portion.fluid()), portion.droplets()));

		for (MachineRecipe.Result result : made.results()) {
			if (level.getRandom().nextFloat() < result.chance()) {
				outputOrDrop(level, result.item().copy());
			}
		}
	}

	@Override
	protected void showWork(ServerLevel level) {
		SoundEvent sound = switch (kind()) {
			case PRESS -> ModSounds.PRESS;
			case SAW -> ModSounds.SAW;
			case CRUSHER, GRINDER, CENTRIFUGE -> ModSounds.GRIND;
			default -> ModSounds.CLUNK;
		};
		level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 0.35F, 0.9F + level.getRandom().nextFloat() * 0.2F);
		ItemStack shown = shownItem();

		if (kind().takesFluid() && kind() != MachineKind.CENTRIFUGE) {
			level.sendParticles(ParticleTypes.SPLASH, worldPosition.getX() + 0.5, worldPosition.getY() + 0.95,
					worldPosition.getZ() + 0.5, 5, 0.2, 0.05, 0.2, 0.02);
		} else if (!shown.isEmpty()) {
			level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, shown.copyWithCount(1)), worldPosition.getX() + 0.5,
					worldPosition.getY() + 0.8, worldPosition.getZ() + 0.5, 5, 0.2, 0.1, 0.2, 0.03);
		}
	}

	/** Lets players fill and empty the tanks with buckets. */
	@Override
	public InteractionResult useItem(Player player, InteractionHand hand, ItemStack stack, Direction side) {
		Storage<FluidVariant> storage = fluidStorage();

		if (storage != null && FluidStorageUtil.interactWithFluidStorage(storage, player, hand)) {
			sync();
			return InteractionResult.SUCCESS;
		}

		return InteractionResult.PASS;
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		super.inspect(lines);

		for (FluidTank tank : tanks) {
			lines.accept(tank.isInput() ? "tank_in" : "tank_out",
					String.format(Locale.ROOT, "%.2f", (double) tank.amount / FluidConstants.BUCKET));
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);

		for (int i = 0; i < tanks.size(); i++) {
			tanks.get(i).writeData(output.child("Tank" + i));
		}
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);

		for (int i = 0; i < tanks.size(); i++) {
			tanks.get(i).readData(input.childOrEmpty("Tank" + i));
		}

		changed = true;
	}
}
