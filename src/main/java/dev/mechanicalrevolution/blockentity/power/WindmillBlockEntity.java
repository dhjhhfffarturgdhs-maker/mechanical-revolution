package dev.mechanicalrevolution.blockentity.power;

import java.util.Locale;
import java.util.function.BiConsumer;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.block.kinetic.FacingKineticBlock;
import dev.mechanicalrevolution.blockentity.Demonstrable;
import dev.mechanicalrevolution.blockentity.Inspectable;
import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.blockentity.ServerTicking;
import dev.mechanicalrevolution.blockentity.Usable;
import dev.mechanicalrevolution.config.ServerConfig;
import dev.mechanicalrevolution.mechanics.TorqueSource;
import dev.mechanicalrevolution.power.DroopSource;
import dev.mechanicalrevolution.power.WindField;
import dev.mechanicalrevolution.power.Windmill;
import dev.mechanicalrevolution.registry.ModBlockEntities;
import dev.mechanicalrevolution.registry.ModItems;

/** The hub of a windmill. Players hang up to eight sails on it. */
public class WindmillBlockEntity extends KineticBlockEntity implements ServerTicking, Usable, Inspectable, Demonstrable {
	public static final int MAX_SAILS = 8;
	private static final double SAIL_AREA = 7.0;
	private static final double RADIUS = 5.0;
	private static final int INTERVAL = 10;

	private final DroopSource source = new DroopSource();
	private @Nullable WindField wind;
	private int sails;
	private double windSpeed;
	private double sentWindSpeed;
	private int cooldown;

	public WindmillBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.WINDMILL, pos, state);
	}

	@Override
	public TorqueSource torqueSource() {
		return source;
	}

	public int sails() {
		return sails;
	}

	@Override
	public void demonstrate() {
		sails = 6;
	}

	@Override
	public void serverTick(ServerLevel level) {
		if (--cooldown > 0) {
			return;
		}

		cooldown = INTERVAL;

		if (wind == null) {
			wind = new WindField(level.getSeed());
		}

		WindField.Weather weather = level.isThundering() ? WindField.Weather.THUNDER
				: level.isRaining() ? WindField.Weather.RAIN : WindField.Weather.CLEAR;
		windSpeed = isInTheOpen(level) ? wind.speed(level.getGameTime(), worldPosition.getY(), weather) : 0.0;
		double area = sails * SAIL_AREA * ServerConfig.get().get(ServerConfig.Option.POWER_GENERATION);
		// One or two sails catch little wind and turn unevenly.
		Windmill.update(source, sails < 2 ? 0 : windSpeed, area, RADIUS, 1);

		if (Math.abs(windSpeed - sentWindSpeed) > 0.5) {
			sentWindSpeed = windSpeed;
			sync();
		}
	}

	private boolean isInTheOpen(ServerLevel level) {
		Direction front = getBlockState().getValue(FacingKineticBlock.FACING);
		return front.getAxis().isHorizontal() && level.canSeeSky(worldPosition.relative(front).above(4));
	}

	@Override
	public InteractionResult useItem(Player player, InteractionHand hand, ItemStack stack, Direction side) {
		if (!stack.is(ModItems.SAIL) || sails >= MAX_SAILS) {
			return InteractionResult.PASS;
		}

		if (level != null && !level.isClientSide()) {
			sails++;
			stack.consume(1, player);
			level.playSound(null, worldPosition, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
			sync();
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState state) {
		super.preRemoveSideEffects(pos, state);

		if (level != null && sails > 0) {
			Block.popResource(level, pos, new ItemStack(ModItems.SAIL, sails));
		}
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		lines.accept("sails", sails + " / " + MAX_SAILS);
		lines.accept("wind", String.format(Locale.ROOT, "%.1f", windSpeed));
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("Sails", sails);
		output.putDouble("Wind", windSpeed);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		sails = input.getIntOr("Sails", 0);
		windSpeed = input.getDoubleOr("Wind", 0.0);
	}
}
