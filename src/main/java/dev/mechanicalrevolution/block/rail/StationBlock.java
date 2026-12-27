package dev.mechanicalrevolution.block.rail;

import java.util.Locale;
import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.block.SimpleEntityBlock;
import dev.mechanicalrevolution.block.WrenchTarget;
import dev.mechanicalrevolution.network.ClientBridge;

/** Lies below a rail. Trains with an autopilot stop above it, and it can fill or empty their containers. */
public class StationBlock extends SimpleEntityBlock implements WrenchTarget {
	/** What the station does with the cargo of a train. */
	public enum Mode implements StringRepresentable {
		STOP, LOAD, UNLOAD;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	public static final EnumProperty<Mode> MODE = EnumProperty.create("mode", Mode.class);
	/** Whether a train stands above it. */
	public static final BooleanProperty LIT = BlockStateProperties.LIT;

	public StationBlock(Properties properties, Supplier<? extends BlockEntityType<?>> type) {
		super(properties, type);
		registerDefaultState(stateDefinition.any().setValue(MODE, Mode.STOP).setValue(LIT, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(MODE, LIT);
	}

	@Override
	public void onWrench(BlockState state, Level level, BlockPos pos, Player player) {
		BlockState changed = state.cycle(MODE);
		level.setBlock(pos, changed, Block.UPDATE_ALL);
		player.displayClientMessage(Component.translatable("message." + MechanicalRevolution.MOD_ID + ".station."
				+ changed.getValue(MODE).getSerializedName()), true);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level.isClientSide()) {
			ClientBridge.openAdjustment(pos);
		}

		return InteractionResult.SUCCESS;
	}
}
