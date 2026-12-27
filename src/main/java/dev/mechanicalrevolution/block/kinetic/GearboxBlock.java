package dev.mechanicalrevolution.block.kinetic;

import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.block.WrenchTarget;
import dev.mechanicalrevolution.kinetic.PortList;
import dev.mechanicalrevolution.mechanics.MechanicalSpec;

/** Changes speed and torque between its back and its front. The wrench selects the gear. */
public class GearboxBlock extends FacingKineticBlock implements WrenchTarget {
	private static final double[] RATIOS = {0.25, 1.0 / 3.0, 0.5, 2.0, 3.0, 4.0};
	private static final String[] NAMES = {"1:4", "1:3", "1:2", "2:1", "3:1", "4:1"};
	public static final IntegerProperty GEAR = IntegerProperty.create("gear", 0, RATIOS.length - 1);

	public GearboxBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
		super(properties, type);
		registerDefaultState(defaultBlockState().setValue(GEAR, 2));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(GEAR);
	}

	@Override
	public MechanicalSpec mechanicalSpec(BlockState state) {
		return steel(1.5, 1.0);
	}

	/** Speed of the front compared with the back. */
	public static double ratio(BlockState state) {
		return RATIOS[state.getValue(GEAR)];
	}

	@Override
	public void addPorts(BlockState state, PortList ports) {
		Direction front = state.getValue(FACING);
		ports.axle(front.getOpposite()).axle(front, ratio(state));
	}

	@Override
	public void onWrench(BlockState state, Level level, BlockPos pos, Player player) {
		BlockState changed = state.cycle(GEAR);
		level.setBlock(pos, changed, Block.UPDATE_ALL);
		player.displayClientMessage(Component.translatable("message." + MechanicalRevolution.MOD_ID + ".gearbox",
				NAMES[changed.getValue(GEAR)]), true);
	}
}
