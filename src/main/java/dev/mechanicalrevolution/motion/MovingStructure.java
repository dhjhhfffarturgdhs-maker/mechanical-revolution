package dev.mechanicalrevolution.motion;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

import dev.mechanicalrevolution.physics.Vector3;

/** Blocks that have left the grid and move together. Positions are relative to the block next to the mover. */
public final class MovingStructure {
	/** One block with the data of its block entity. */
	public record Part(BlockPos pos, BlockState state, @Nullable CompoundTag data) {
	}

	/** A welded space, given by its two outer corners. */
	public record Weld(BlockPos from, BlockPos to) {
	}

	public static final StreamCodec<RegistryFriendlyByteBuf, MovingStructure> STREAM_CODEC = StreamCodec.of((buffer, structure) -> {
		buffer.writeVarInt(structure.parts.size());

		for (Part part : structure.parts.values()) {
			buffer.writeBlockPos(part.pos);
			buffer.writeVarInt(Block.getId(part.state));
			buffer.writeNbt(part.data);
		}
	}, buffer -> {
		List<Part> parts = new ArrayList<>();

		for (int left = buffer.readVarInt(); left > 0; left--) {
			parts.add(new Part(buffer.readBlockPos(), Block.stateById(buffer.readVarInt()), buffer.readNbt()));
		}

		return new MovingStructure(parts, List.of());
	});
	public static final MovingStructure EMPTY = new MovingStructure(List.of(), List.of());

	private final Map<BlockPos, Part> parts = new LinkedHashMap<>();
	private final List<Weld> welds;
	private final Map<BlockPos, List<SolidBox>> boxes = new HashMap<>();
	private BlockPos min = BlockPos.ZERO;
	private BlockPos max = BlockPos.ZERO;

	public MovingStructure(Collection<Part> parts, List<Weld> welds) {
		this.welds = List.copyOf(welds);
		boolean first = true;

		for (Part part : parts) {
			BlockPos pos = part.pos;
			this.parts.put(pos, part);
			min = first ? pos : new BlockPos(Math.min(min.getX(), pos.getX()), Math.min(min.getY(), pos.getY()), Math.min(min.getZ(), pos.getZ()));
			max = first ? pos : new BlockPos(Math.max(max.getX(), pos.getX()), Math.max(max.getY(), pos.getY()), Math.max(max.getZ(), pos.getZ()));
			first = false;
		}
	}

	public Collection<Part> parts() {
		return parts.values();
	}

	public @Nullable Part part(BlockPos pos) {
		return parts.get(pos);
	}

	public List<Weld> welds() {
		return welds;
	}

	public int size() {
		return parts.size();
	}

	/** Lowest corner. */
	public BlockPos min() {
		return min;
	}

	public BlockPos max() {
		return max;
	}

	/** Space the structure takes up in its own coordinates. */
	public AABB bounds() {
		return new AABB(min.getX(), min.getY(), min.getZ(), max.getX() + 1, max.getY() + 1, max.getZ() + 1);
	}

	/** Largest distance of any corner from a point. */
	public double radiusAround(Vector3 centre) {
		AABB bounds = bounds();
		double x = Math.max(Math.abs(bounds.minX - centre.x()), Math.abs(bounds.maxX - centre.x()));
		double y = Math.max(Math.abs(bounds.minY - centre.y()), Math.abs(bounds.maxY - centre.y()));
		double z = Math.max(Math.abs(bounds.minZ - centre.z()), Math.abs(bounds.maxZ - centre.z()));
		return Math.sqrt(x * x + y * y + z * z);
	}

	/** Solid boxes of all blocks within two blocks of a point. */
	public List<SolidBox> boxesNear(BlockGetter level, Vector3 point) {
		List<SolidBox> result = new ArrayList<>();
		BlockPos centre = BlockPos.containing(point.x(), point.y() + 0.9, point.z());

		for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-1, -2, -1), centre.offset(1, 2, 1))) {
			Part part = parts.get(pos);

			if (part != null) {
				result.addAll(boxes.computeIfAbsent(part.pos, key -> solidBoxes(level, part)));
			}
		}

		return result;
	}

	private static List<SolidBox> solidBoxes(BlockGetter level, Part part) {
		BlockPos pos = part.pos;
		return part.state.getCollisionShape(level, pos).toAabbs().stream().map(box -> new SolidBox(pos.getX() + box.minX,
				pos.getY() + box.minY, pos.getZ() + box.minZ, pos.getX() + box.maxX, pos.getY() + box.maxY, pos.getZ() + box.maxZ)).toList();
	}

	/** Parts that have no other part in front of them in a direction. Only they can bump into something. */
	public List<Part> front(Direction direction) {
		return parts.values().stream().filter(part -> !parts.containsKey(part.pos.relative(direction))).toList();
	}

	public void save(ValueOutput output) {
		ValueOutput.ValueOutputList list = output.childrenList("Blocks");

		for (Part part : parts.values()) {
			ValueOutput child = list.addChild();
			child.store("Pos", BlockPos.CODEC, part.pos);
			child.store("State", BlockState.CODEC, part.state);
			child.storeNullable("Data", CompoundTag.CODEC, part.data);
		}

		ValueOutput.ValueOutputList weldList = output.childrenList("Welds");

		for (Weld weld : welds) {
			ValueOutput child = weldList.addChild();
			child.store("From", BlockPos.CODEC, weld.from);
			child.store("To", BlockPos.CODEC, weld.to);
		}
	}

	public static MovingStructure load(ValueInput input) {
		List<Part> parts = new ArrayList<>();

		for (ValueInput child : input.childrenListOrEmpty("Blocks")) {
			child.read("Pos", BlockPos.CODEC).ifPresent(pos -> child.read("State", BlockState.CODEC).ifPresent(state ->
					parts.add(new Part(pos, state, child.read("Data", CompoundTag.CODEC).orElse(null)))));
		}

		List<Weld> welds = new ArrayList<>();

		for (ValueInput child : input.childrenListOrEmpty("Welds")) {
			child.read("From", BlockPos.CODEC).ifPresent(from -> child.read("To", BlockPos.CODEC).ifPresent(to ->
					welds.add(new Weld(from, to))));
		}

		return new MovingStructure(parts, welds);
	}
}
