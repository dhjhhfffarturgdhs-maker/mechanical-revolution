package dev.mechanicalrevolution.blockentity.power;

import java.util.Locale;
import java.util.function.BiConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.base.SingleFluidStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;

import dev.mechanicalrevolution.blockentity.FuelBurner;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.ItemHolder;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.blockentity.Usable;
import dev.mechanicalrevolution.power.SteamBoiler;
import dev.mechanicalrevolution.registry.ModBlockEntities;
import dev.mechanicalrevolution.registry.ModItems;
import dev.mechanicalrevolution.registry.ModSounds;

/** Heats water with furnace fuel. Steam engines next to it draw the steam. */
public class SteamBoilerBlockEntity extends KineticBlockEntity implements ServerTicking, Usable, Inspectable, ItemHolder {
	/** Water in one bucket as counted by the simulation. */
	public static final double KILOGRAMS_PER_BUCKET = 5.0;
	private static final double CAPACITY = 8 * KILOGRAMS_PER_BUCKET;
	private static final double FIRE_POWER = 600_000;
	private static final double RELIEF_PRESSURE = 10.0;

	private final SteamBoiler boiler = new SteamBoiler(CAPACITY, RELIEF_PRESSURE);
	private final NonNullList<ItemStack> items = NonNullList.withSize(1, ItemStack.EMPTY);
	private final FuelBurner burner = new FuelBurner(this, 0);
	private final SingleFluidStorage inlet = new SingleFluidStorage() {
		@Override
		protected long getCapacity(FluidVariant variant) {
			return Math.max(0, (long) (freeWater() / KILOGRAMS_PER_BUCKET * FluidConstants.BUCKET));
		}

		@Override
		protected boolean canInsert(FluidVariant variant) {
			return variant.isOf(Fluids.WATER);
		}

		@Override
		protected boolean canExtract(FluidVariant variant) {
			return false;
		}

		@Override
		protected void onFinalCommit() {
			// The pipe's water becomes part of the simulated water at once.
			boiler.fill(amount * KILOGRAMS_PER_BUCKET / FluidConstants.BUCKET);
			amount = 0;
			variant = FluidVariant.blank();
			setChanged();
		}
	};
	private double requestedSteam;

	public SteamBoilerBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.STEAM_BOILER, pos, state);
	}

	@Override
	public NonNullList<ItemStack> items() {
		return items;
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return level != null && level.fuelValues().isFuel(stack);
	}

	/** Absolute pressure in bar. */
	public double pressure() {
		return boiler.isDamaged() ? 1.0 : boiler.pressure();
	}

	/** Called by engines every tick with the steam volume in m³ per second they use. */
	public void drawSteam(double volume) {
		requestedSteam += volume;
	}

	/** Free space in kilograms of water. */
	private double freeWater() {
		return boiler.waterCapacity() - boiler.water();
	}

	/** Pipes can push water in, but steam does not come back out. */
	public Storage<FluidVariant> waterInlet() {
		return inlet;
	}

	@Override
	public void serverTick(ServerLevel level) {
		// Banking the fire saves fuel once the pressure is high enough.
		boolean wanted = !boiler.isDamaged() && boiler.pressure() < 0.95 * RELIEF_PRESSURE;
		boolean burning = burner.tick(level, wanted);
		boiler.step(0.05, burning ? FIRE_POWER : 0.0, requestedSteam);
		requestedSteam = 0.0;

		if (level.getGameTime() % 20 == 0) {
			sync();

			if (burning) {
				particles(level, ParticleTypes.SMOKE, 3);
			}

			if (boiler.isVenting()) {
				particles(level, ParticleTypes.CLOUD, 8);
				level.playSound(null, worldPosition, ModSounds.STEAM, SoundSource.BLOCKS, 0.5F, 1.0F);
			}

			if (boiler.isLowOnWater() && burning) {
				particles(level, ParticleTypes.LAVA, 2);
			}
		}
	}

	private void particles(ServerLevel level, net.minecraft.core.particles.ParticleOptions type, int count) {
		level.sendParticles(type, worldPosition.getX() + 0.5, worldPosition.getY() + 1.05, worldPosition.getZ() + 0.5, count,
				0.2, 0.05, 0.2, 0.02);
	}

	@Override
	public InteractionResult useItem(Player player, InteractionHand hand, ItemStack stack, Direction side) {
		if (level == null) {
			return InteractionResult.PASS;
		}

		if (stack.is(Items.WATER_BUCKET) && freeWater() >= KILOGRAMS_PER_BUCKET) {
			if (!level.isClientSide()) {
				boiler.fill(KILOGRAMS_PER_BUCKET);

				if (!player.hasInfiniteMaterials()) {
					player.setItemInHand(hand, new ItemStack(Items.BUCKET));
				}

				sync();
			}

			return InteractionResult.SUCCESS;
		}

		if (stack.is(ModItems.STEEL_PLATE) && boiler.isDamaged()) {
			if (!level.isClientSide()) {
				boiler.restore(boiler.water(), 20, 20);
				stack.consume(1, player);
				sync();
			}

			return InteractionResult.SUCCESS;
		}

		if (canPlaceItem(0, stack)) {
			if (!level.isClientSide()) {
				ItemStack rest = store(stack, 0, 1);

				if (!player.hasInfiniteMaterials()) {
					player.setItemInHand(hand, rest);
				}

				sync();
			}

			return InteractionResult.SUCCESS;
		}

		return InteractionResult.PASS;
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		lines.accept("pressure", String.format(Locale.ROOT, "%.1f / %.0f", boiler.pressure(), RELIEF_PRESSURE));
		lines.accept("temperature", String.format(Locale.ROOT, "%.0f", boiler.temperature()));
		lines.accept("water", String.format(Locale.ROOT, "%.0f %%", 100 * boiler.water() / boiler.waterCapacity()));
		lines.accept("fuel_items", String.valueOf(items.getFirst().getCount()));

		if (boiler.isDamaged()) {
			lines.accept("boiler_damaged", "");
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, items);
		burner.save(output);
		output.putDouble("Water", boiler.water());
		output.putDouble("Temperature", boiler.temperature());
		output.putDouble("TubeTemperature", boiler.tubeTemperature());
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		items.clear();
		ContainerHelper.loadAllItems(input, items);
		burner.load(input);
		boiler.restore(input.getDoubleOr("Water", 0), input.getDoubleOr("Temperature", 20),
				input.getDoubleOr("TubeTemperature", 20));
	}
}
