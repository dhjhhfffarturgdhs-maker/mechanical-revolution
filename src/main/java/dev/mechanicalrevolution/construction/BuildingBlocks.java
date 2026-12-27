package dev.mechanicalrevolution.construction;

import java.util.Set;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.shapes.CollisionContext;

import dev.mechanicalrevolution.MechanicalRevolution;

/** Rules for copying single blocks: what a copy keeps, what it costs and how it is placed. */
public final class BuildingBlocks {
	/** Several of these in one block cost several items. */
	private static final Set<String> AMOUNTS = Set.of("candles", "pickles", "eggs", "layers", "flower_amount", "segment_amount");
	/** Numbers and switches a player chooses while building. All others tell what has happened to the block since. */
	private static final Set<String> CHOSEN = Set.of("north", "east", "south", "west", "up", "down", "open", "inverted", "hanging", "attached", "delay",
			"rotation", "note");
	/** What the machines of this mod switch themselves. */
	private static final Set<String> SWITCHED = Set.of("lit", "powered", "power");
	/** Keeps the first half of a door quiet until the second one stands. */
	private static final int SILENT = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

	private BuildingBlocks() {
	}

	/**
	 * What a plan remembers of a block. Crops start again as seeds, cauldrons are empty and lamps are off, so that building from
	 * a plan never gives anything away for free. Returns null for blocks that nobody can place, and for the second half of
	 * doors and beds, which comes with the first one.
	 */
	public static @Nullable BlockState clean(BlockState state) {
		Block block = state.getBlock();

		if (state.isAir() || block.asItem() == Items.AIR || isSecondHalf(state)) {
			return null;
		}

		if (block instanceof AbstractCauldronBlock) {
			return Blocks.CAULDRON.defaultBlockState();
		}

		boolean own = BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(MechanicalRevolution.MOD_ID);
		BlockState result = block.defaultBlockState();

		for (Property<?> property : state.getProperties()) {
			if (isKept(property, own)) {
				result = copy(state, result, property);
			}
		}

		// Leaves placed by somebody do not wither.
		return result.hasProperty(BlockStateProperties.PERSISTENT) ? result.setValue(BlockStateProperties.PERSISTENT, true) : result;
	}

	private static boolean isKept(Property<?> property, boolean own) {
		Class<?> type = property.getValueClass();

		if (type != Boolean.class && type != Integer.class) {
			return true; // Directions, halves and shapes.
		}

		String name = property.getName();
		return CHOSEN.contains(name) || AMOUNTS.contains(name) || own && !SWITCHED.contains(name) && !name.equals("waterlogged");
	}

	private static <T extends Comparable<T>> BlockState copy(BlockState from, BlockState to, Property<T> property) {
		return to.setValue(property, from.getValue(property));
	}

	private static boolean isSecondHalf(BlockState state) {
		return state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER
				|| state.hasProperty(BlockStateProperties.BED_PART) && state.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD;
	}

	/** The items a block is made of. */
	public static ItemStack cost(BlockState state) {
		int count = 1;

		for (Property<?> property : state.getProperties()) {
			Object value = state.getValue(property);

			if (value instanceof Integer number && AMOUNTS.contains(property.getName())) {
				count = number;
			} else if (value == SlabType.DOUBLE) {
				count = 2;
			}
		}

		return new ItemStack(state.getBlock(), count);
	}

	/** Whether a block stands as the plan wants it. Connections and open doors do not matter. */
	public static boolean matches(BlockState actual, BlockState wanted) {
		if (actual.getBlock() != wanted.getBlock()) {
			return false;
		}

		for (Property<?> property : wanted.getProperties()) {
			Class<?> type = property.getValueClass();
			boolean matters = type == Direction.class || type == Direction.Axis.class || type == Half.class || type == SlabType.class
					|| AMOUNTS.contains(property.getName());

			if (matters && !actual.getValue(property).equals(wanted.getValue(property))) {
				return false;
			}
		}

		return true;
	}

	/** Whether nothing solid, no creature and no missing support is in the way. */
	public static boolean canPlace(ServerLevel level, BlockPos pos, BlockState state) {
		BlockPos second = secondPlace(pos, state);
		return level.getBlockState(pos).canBeReplaced() && (second == null || level.getBlockState(second).canBeReplaced()) && state.canSurvive(level, pos)
				&& level.isUnobstructed(state, pos, CollisionContext.empty());
	}

	/** Where the other half of a door or bed goes, or null. */
	private static @Nullable BlockPos secondPlace(BlockPos pos, BlockState state) {
		return state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) ? pos.above()
				: state.hasProperty(BlockStateProperties.BED_PART) ? pos.relative(state.getValue(BlockStateProperties.HORIZONTAL_FACING)) : null;
	}

	/** Places a block and lets it connect with its neighbours. The caller has asked {@link #canPlace} before. */
	public static void place(ServerLevel level, BlockPos pos, BlockState state) {
		BlockPos second = secondPlace(pos, state);

		if (second == null) {
			BlockState fitted = Block.updateFromNeighbourShapes(state, level, pos);
			level.setBlock(pos, fitted.isAir() ? state : fitted, Block.UPDATE_ALL);
		} else {
			BlockState half = state.hasProperty(BlockStateProperties.BED_PART) ? state.setValue(BlockStateProperties.BED_PART, BedPart.HEAD)
					: state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
			level.setBlock(pos, state, SILENT);
			level.setBlock(second, half, SILENT);
			level.updateNeighborsAt(pos, state.getBlock(), null);
			level.updateNeighborsAt(second, state.getBlock(), null);
		}

		// Machines learn whether they stand next to a signal.
		level.neighborChanged(pos, state.getBlock(), null);
	}
}
