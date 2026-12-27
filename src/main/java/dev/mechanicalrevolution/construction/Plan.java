package dev.mechanicalrevolution.construction;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import dev.mechanicalrevolution.blockentity.Adjustable;
import dev.mechanicalrevolution.entity.WeldEntity;
import dev.mechanicalrevolution.motion.MovingStructure;
import dev.mechanicalrevolution.motion.StructureRotation;

/**
 * A copy of a building: which block stands where and how machines are set, but nothing that is inside of them. Never changes
 * once it exists.
 */
public final class Plan {
	/** Longest side in blocks. */
	public static final int LONGEST = 48;
	public static final int MOST_BLOCKS = 4096;

	public static final Codec<Plan> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			BlockPos.CODEC.fieldOf("size").forGetter(plan -> plan.size),
			Codec.INT.fieldOf("look").forGetter(plan -> plan.look.get2DDataValue()),
			BlockState.CODEC.listOf().fieldOf("blocks").forGetter(plan -> plan.palette),
			Codec.INT_STREAM.fieldOf("cells").forGetter(plan -> Arrays.stream(RunLength.pack(plan.cells))),
			Codec.INT_STREAM.fieldOf("settings").forGetter(plan -> Arrays.stream(plan.settings)),
			Codec.INT_STREAM.fieldOf("welds").forGetter(plan -> Arrays.stream(plan.welds))).apply(instance, Plan::read));

	/**
	 * One block of the building.
	 *
	 * @param pos     place, counted from the lowest corner
	 * @param setting what an adjustable machine is set to, or null
	 */
	public record Entry(BlockPos pos, BlockState state, @Nullable Integer setting) {
	}

	/** Either a plan or the reason why there is none. */
	public record Outcome(@Nullable Plan plan, @Nullable String problem) {
	}

	private final BlockPos size;
	private final Direction look;
	private final List<BlockState> palette;
	/** Number of the block in the palette plus one, or 0. First along x, then z and finally y. */
	private final int[] cells;
	/** Pairs of a cell and the setting of the machine there. */
	private final int[] settings;
	/** Six numbers for the corners of every weld. */
	private final int[] welds;
	private final int hash;

	private Plan(BlockPos size, Direction look, List<BlockState> palette, int[] cells, int[] settings, int[] welds) {
		this.size = size;
		this.look = look;
		this.palette = List.copyOf(palette);
		this.cells = cells;
		this.settings = settings;
		this.welds = welds;
		hash = 31 * (31 * (31 * size.hashCode() + this.palette.hashCode()) + Arrays.hashCode(cells)) + Arrays.hashCode(settings);
	}

	private static Plan read(BlockPos size, int look, List<BlockState> palette, IntStream cells, IntStream settings, IntStream welds) {
		BlockPos inside = new BlockPos(Math.clamp(size.getX(), 1, LONGEST), Math.clamp(size.getY(), 1, LONGEST), Math.clamp(size.getZ(), 1, LONGEST));
		return new Plan(inside, Direction.from2DDataValue(look), palette, RunLength.unpack(cells.toArray(), inside.getX() * inside.getY() * inside.getZ()),
				settings.toArray(), welds.toArray());
	}

	/**
	 * Copies everything between two corners.
	 *
	 * @param look direction in which the player looks
	 */
	public static Outcome capture(Level level, BlockPos first, BlockPos second, Direction look) {
		BlockPos low = new BlockPos(Math.min(first.getX(), second.getX()), Math.min(first.getY(), second.getY()), Math.min(first.getZ(), second.getZ()));
		BlockPos size = new BlockPos(Math.abs(first.getX() - second.getX()) + 1, Math.abs(first.getY() - second.getY()) + 1,
				Math.abs(first.getZ() - second.getZ()) + 1);

		if (Math.max(size.getX(), Math.max(size.getY(), size.getZ())) > LONGEST) {
			return new Outcome(null, "too_large");
		}

		Map<BlockState, Integer> palette = new LinkedHashMap<>();
		List<Integer> settings = new ArrayList<>();
		int[] cells = new int[size.getX() * size.getY() * size.getZ()];
		int blocks = 0;

		for (int cell = 0; cell < cells.length; cell++) {
			BlockPos pos = low.offset(place(size, cell));
			BlockState state = BuildingBlocks.clean(level.getBlockState(pos));

			if (state == null) {
				continue;
			}

			if (++blocks > MOST_BLOCKS) {
				return new Outcome(null, "too_many");
			}

			cells[cell] = palette.computeIfAbsent(state, key -> palette.size()) + 1;

			if (level.getBlockEntity(pos) instanceof Adjustable adjustable) {
				settings.add(cell);
				settings.add(adjustable.value());
			}
		}

		return blocks == 0 ? new Outcome(null, "empty") : new Outcome(new Plan(size, look, List.copyOf(palette.keySet()), cells,
				settings.stream().mapToInt(Integer::intValue).toArray(), findWelds(level, low, size)), null);
	}

	private static boolean isInside(BlockPos pos, BlockPos size) {
		return pos.getX() >= 0 && pos.getX() < size.getX() && pos.getY() >= 0 && pos.getY() < size.getY() && pos.getZ() >= 0 && pos.getZ() < size.getZ();
	}

	/** All welds that lie completely inside. */
	private static int[] findWelds(Level level, BlockPos low, BlockPos size) {
		AABB space = new AABB(low.getX(), low.getY(), low.getZ(), low.getX() + size.getX(), low.getY() + size.getY(), low.getZ() + size.getZ());
		List<Integer> result = new ArrayList<>();

		for (WeldEntity weld : level.getEntitiesOfClass(WeldEntity.class, space)) {
			List<BlockPos> corners = List.of(weld.from().subtract(low), weld.to().subtract(low));

			if (corners.stream().allMatch(corner -> isInside(corner, size))) {
				corners.forEach(corner -> result.addAll(List.of(corner.getX(), corner.getY(), corner.getZ())));
			}
		}

		return result.stream().mapToInt(Integer::intValue).toArray();
	}

	private static BlockPos place(BlockPos size, int cell) {
		int layer = size.getX() * size.getZ();
		return new BlockPos(cell % size.getX(), cell / layer, cell % layer / size.getX());
	}

	/** Direction in which the original was copied. */
	public Direction look() {
		return look;
	}

	/** Length of the sides after some quarter turns. */
	public BlockPos size(int quarters) {
		return quarters % 2 == 0 ? size : new BlockPos(size.getZ(), size.getY(), size.getX());
	}

	/** Number of blocks. */
	public int count() {
		return (int) Arrays.stream(cells).filter(cell -> cell > 0 && cell <= palette.size()).count();
	}

	/** How far a turned building has to be moved so that its lowest corner is the origin again. */
	private BlockPos shift(int quarters) {
		BlockPos corner = StructureRotation.turn(new BlockPos(size.getX() - 1, 0, size.getZ() - 1), Direction.Axis.Y, quarters);
		return new BlockPos(-Math.min(0, corner.getX()), 0, -Math.min(0, corner.getZ()));
	}

	/** Welds of the turned building. */
	public List<MovingStructure.Weld> welds(int quarters) {
		List<MovingStructure.Weld> result = new ArrayList<>();

		for (int at = 0; at + 5 < welds.length; at += 6) {
			BlockPos from = new BlockPos(welds[at], welds[at + 1], welds[at + 2]);
			BlockPos to = new BlockPos(welds[at + 3], welds[at + 4], welds[at + 5]);
			result.add(new MovingStructure.Weld(StructureRotation.turn(from, Direction.Axis.Y, quarters).offset(shift(quarters)),
					StructureRotation.turn(to, Direction.Axis.Y, quarters).offset(shift(quarters))));
		}

		return result;
	}

	/** All blocks of the turned building in the order in which they are best placed, from the bottom to the top. */
	public List<Entry> entries(int quarters) {
		Map<Integer, Integer> values = new LinkedHashMap<>();

		for (int pair = 0; pair + 1 < settings.length; pair += 2) {
			values.put(settings[pair], settings[pair + 1]);
		}

		BlockPos shift = shift(quarters);
		List<Entry> result = new ArrayList<>();

		for (int cell = 0; cell < cells.length; cell++) {
			if (cells[cell] > 0 && cells[cell] <= palette.size()) {
				result.add(new Entry(StructureRotation.turn(place(size, cell), Direction.Axis.Y, quarters).offset(shift),
						StructureRotation.turn(palette.get(cells[cell] - 1), Direction.Axis.Y, quarters), values.get(cell)));
			}
		}

		return result;
	}

	@Override
	public boolean equals(Object other) {
		return this == other || other instanceof Plan plan && hash == plan.hash && look == plan.look && size.equals(plan.size)
				&& palette.equals(plan.palette) && Arrays.equals(cells, plan.cells) && Arrays.equals(settings, plan.settings)
				&& Arrays.equals(welds, plan.welds);
	}

	@Override
	public int hashCode() {
		return hash;
	}
}
