package dev.mechanicalrevolution.motion;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.blockentity.electric.InsulatorBlockEntity;
import dev.mechanicalrevolution.entity.WeldEntity;
import dev.mechanicalrevolution.registry.ModTags;

/** Finds the blocks that belong together, takes them out of the world and puts them back. */
public final class StructureAssembler {
	/** Keeps neighbours, drops and shapes quiet while many blocks change at once. */
	private static final int SILENT = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

	/** Either a structure or the reason why there is none. */
	public record Outcome(@Nullable MovingStructure structure, @Nullable String problem) {
	}

	private StructureAssembler() {
	}

	/**
	 * Collects everything connected with a block. Blocks stick together when both are frames, such as trusses and casings, or
	 * when they lie in the same welded space.
	 *
	 * @param start  the first block, which becomes the origin of the structure
	 * @param mover  the block that will move the structure; it always stays behind
	 * @param limit  largest number of blocks
	 */
	public static Outcome collect(ServerLevel level, BlockPos start, BlockPos mover, int limit) {
		if (level.getBlockState(start).isAir()) {
			return new Outcome(null, "nothing");
		}

		List<WeldEntity> welds = level.getEntitiesOfClass(WeldEntity.class, new AABB(start).inflate(96));
		Set<BlockPos> seen = new HashSet<>();
		Deque<BlockPos> open = new ArrayDeque<>();
		List<BlockPos> found = new ArrayList<>();
		seen.add(start);
		open.add(start);

		while (!open.isEmpty()) {
			BlockPos pos = open.removeFirst();
			BlockState state = level.getBlockState(pos);

			if (state.getDestroySpeed(level, pos) < 0 || state.is(ModTags.IMMOVABLE)) {
				return new Outcome(null, "immovable");
			}

			found.add(pos);

			if (found.size() > limit) {
				return new Outcome(null, "too_large");
			}

			for (Direction side : Direction.values()) {
				BlockPos next = pos.relative(side);

				if (!seen.contains(next) && !next.equals(mover)) {
					BlockState neighbour = level.getBlockState(next);

					if (!neighbour.isAir() && neighbour.getFluidState().isEmpty() && belongTogether(state, pos, neighbour, next, side, welds)) {
						seen.add(next);
						open.addLast(next);
					}
				}
			}
		}

		Set<WeldEntity> used = new HashSet<>();
		welds.stream().filter(weld -> found.stream().anyMatch(weld::contains)).forEach(used::add);
		List<MovingStructure.Part> parts = new ArrayList<>();

		for (BlockPos pos : found) {
			BlockEntity blockEntity = level.getBlockEntity(pos);
			CompoundTag data = blockEntity == null ? null : blockEntity.saveWithFullMetadata(level.registryAccess());
			parts.add(new MovingStructure.Part(pos.subtract(start), level.getBlockState(pos), data));
		}

		return new Outcome(new MovingStructure(parts, used.stream()
				.map(weld -> new MovingStructure.Weld(weld.from().subtract(start), weld.to().subtract(start))).toList()), null);
	}

	private static boolean belongTogether(BlockState first, BlockPos firstPos, BlockState second, BlockPos secondPos, Direction side,
			List<WeldEntity> welds) {
		return first.is(ModTags.FRAMES) && second.is(ModTags.FRAMES) || isOtherHalf(first, second, side)
				|| welds.stream().anyMatch(weld -> weld.contains(firstPos) && weld.contains(secondPos));
	}

	/** Doors, tall plants and beds consist of two blocks that must never be separated. */
	private static boolean isOtherHalf(BlockState first, BlockState second, Direction side) {
		if (first.getBlock() != second.getBlock()) {
			return false;
		}

		if (first.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
			return side == (first.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN);
		}

		if (first.hasProperty(BlockStateProperties.BED_PART)) {
			Direction head = first.getValue(BlockStateProperties.HORIZONTAL_FACING);
			return side == (first.getValue(BlockStateProperties.BED_PART) == BedPart.FOOT ? head : head.getOpposite());
		}

		return false;
	}

	/** Takes the blocks of a structure out of the world. */
	public static void lift(ServerLevel level, MovingStructure structure, BlockPos origin) {
		level.getEntitiesOfClass(WeldEntity.class, structure.bounds().move(origin.getX(), origin.getY(), origin.getZ()).inflate(1),
				weld -> structure.welds().contains(new MovingStructure.Weld(weld.from().subtract(origin), weld.to().subtract(origin))))
				.forEach(WeldEntity::discard);

		for (MovingStructure.Part part : structure.parts()) {
			BlockPos pos = origin.offset(part.pos());

			if (level.getBlockEntity(pos) instanceof InsulatorBlockEntity insulator) {
				insulator.cutAll();
			}

			// Without its block entity a chest has nothing left to spill.
			level.removeBlockEntity(pos);
		}

		for (MovingStructure.Part part : structure.parts()) {
			level.setBlock(origin.offset(part.pos()), Blocks.AIR.defaultBlockState(), SILENT);
		}

		for (MovingStructure.Part part : structure.parts()) {
			level.updateNeighborsAt(origin.offset(part.pos()), part.state().getBlock(), null);
		}
	}

	/**
	 * Puts a structure back onto the grid. Blocks whose place is taken drop as items.
	 *
	 * @param origin   where the first block goes
	 * @param axis     axis around which the structure has been turned
	 * @param quarters number of quarter turns
	 */
	public static void put(ServerLevel level, MovingStructure structure, BlockPos origin, Direction.Axis axis, int quarters) {
		List<BlockPos> placed = new ArrayList<>();

		for (MovingStructure.Part part : structure.parts()) {
			BlockPos pos = origin.offset(StructureRotation.turn(part.pos(), axis, quarters));
			BlockState state = StructureRotation.turn(part.state(), axis, quarters);

			if (!isFree(level, pos)) {
				Block.dropResources(state, level, pos, null);
				continue;
			}

			level.setBlock(pos, state, SILENT);
			placed.add(pos);

			if (part.data() != null && level.getBlockEntity(pos) instanceof BlockEntity blockEntity) {
				try (ProblemReporter.ScopedCollector problems = new ProblemReporter.ScopedCollector(MechanicalRevolution.LOGGER)) {
					blockEntity.loadWithComponents(TagValueInput.create(problems, level.registryAccess(), part.data()));
				}

				blockEntity.setChanged();
			}
		}

		for (MovingStructure.Weld weld : structure.welds()) {
			level.addFreshEntity(new WeldEntity(level, origin.offset(StructureRotation.turn(weld.from(), axis, quarters)),
					origin.offset(StructureRotation.turn(weld.to(), axis, quarters))));
		}

		for (BlockPos pos : placed) {
			BlockState state = level.getBlockState(pos);
			level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
			level.updateNeighborsAt(pos, state.getBlock(), null);
		}
	}

	/** Whether a moving block may enter a place. */
	public static boolean isFree(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.isAir() || state.canBeReplaced() || state.getCollisionShape(level, pos).isEmpty() && !state.hasBlockEntity();
	}

	/** Whether all parts of a structure can move one block further. */
	public static boolean canAdvance(ServerLevel level, MovingStructure structure, BlockPos origin, Direction direction) {
		for (MovingStructure.Part part : structure.front(direction)) {
			BlockPos next = origin.offset(part.pos()).relative(direction);

			if (!isFree(level, next)) {
				return false;
			}
		}

		return true;
	}
}
