package dev.mechanicalrevolution.entity;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.aviation.AircraftPlan;
import dev.mechanicalrevolution.aviation.PartKind;
import dev.mechanicalrevolution.block.aviation.DirectedPartBlock;
import dev.mechanicalrevolution.motion.MovingFrame;
import dev.mechanicalrevolution.motion.MovingStructure;
import dev.mechanicalrevolution.physics.Vector3;
import dev.mechanicalrevolution.rail.CarPose;
import dev.mechanicalrevolution.rail.LevelTrack;
import dev.mechanicalrevolution.rail.RailRoute;

/** A car as the locomotive knows it: its blocks, its place in the train and the entity that shows it. */
final class TrainCar {
	private MovingStructure structure;
	/** Direction of the car that points forward along the route. */
	private final Vector3 axis;
	private final Vector3 first;
	private final Vector3 last;
	/** Places of the first and the last bogie, seen from the first bogie of the locomotive. */
	private final double front;
	private final double rear;
	private final double mass;
	private @Nullable TrainEntity entity;

	private TrainCar(MovingStructure structure, Vector3 axis, Vector3 first, Vector3 last, double front, double rear) {
		this.structure = structure;
		this.axis = axis;
		this.first = first;
		this.last = last;
		this.front = front;
		this.rear = rear;
		mass = structure.parts().stream().mapToDouble(part -> AircraftPlan.mass(part.state())).sum();
	}

	/** Positions of all bogies in the order of the blocks, which is the same on both sides. */
	static List<BlockPos> bogies(MovingStructure structure) {
		return structure.parts().stream().filter(part -> AircraftPlan.kind(part.state()) == PartKind.RAIL_BOGIE).map(MovingStructure.Part::pos).toList();
	}

	/** Where a bogie touches the rails: in the middle of its block, on the floor of the block below. */
	static Vector3 contact(BlockPos bogie) {
		return new Vector3(bogie.getX() + 0.5, bogie.getY() - 1, bogie.getZ() + 0.5);
	}

	/**
	 * Looks for the wheels of a car on the route.
	 *
	 * @param origin where the blocks of the structure are in the world
	 * @return the car, or null if a bogie does not stand on this route
	 */
	static @Nullable TrainCar find(MovingStructure structure, BlockPos origin, RailRoute route) {
		List<BlockPos> bogies = bogies(structure);
		BlockPos front = null;
		BlockPos rear = null;
		double most = Double.NEGATIVE_INFINITY;
		double least = Double.POSITIVE_INFINITY;

		for (BlockPos bogie : bogies) {
			double place = route.find(LevelTrack.cell(origin.offset(bogie).below()));

			if (Double.isNaN(place)) {
				return null;
			}

			if (place > most) {
				most = place;
				front = bogie;
			}

			if (place < least) {
				least = place;
				rear = bogie;
			}
		}

		if (front == null) {
			return null;
		}

		Vector3 way = route.at(most + 0.4).minus(route.at(least - 0.4));
		Direction forward = Direction.getApproximateNearest(way.x(), 0, way.z());
		return new TrainCar(structure, new Vector3(forward.getStepX(), 0, forward.getStepZ()), contact(front), contact(rear), most, least);
	}

	/** Couplers of other cars in the world that look at those of this one across a gap of one block. */
	static List<BlockPos> neighbours(BlockGetter level, MovingStructure structure, BlockPos origin) {
		List<BlockPos> result = new ArrayList<>();

		for (MovingStructure.Part part : structure.parts()) {
			if (AircraftPlan.kind(part.state()) == PartKind.COUPLER) {
				Direction front = part.state().getValue(DirectedPartBlock.FACING);
				BlockPos next = origin.offset(part.pos()).relative(front, 2);
				BlockState other = level.getBlockState(next);

				if (AircraftPlan.kind(other) == PartKind.COUPLER && other.getValue(DirectedPartBlock.FACING) == front.getOpposite()) {
					result.add(next);
				}
			}
		}

		return result;
	}

	/** Position and rotation when the first bogie of the locomotive is at a place of the route. */
	MovingFrame frame(RailRoute route, double reference, Vector3 pivot) {
		return CarPose.of(pivot, first, last, axis, route, reference + front, reference + rear);
	}

	/** Direction of the car that points forward along the route. */
	Vector3 axis() {
		return axis;
	}

	/** Place of a point of the car on straight track, seen from the first bogie of the locomotive. */
	double place(Vector3 point) {
		return front + point.minus(first).dot(axis);
	}

	double front() {
		return front;
	}

	double rear() {
		return rear;
	}

	double mass() {
		return mass;
	}

	@Nullable TrainEntity entity() {
		return entity;
	}

	void show(TrainEntity shown) {
		entity = shown;
	}

	/** Forgets an entity that is gone, but not what lies in its containers. */
	void hide() {
		if (entity != null) {
			structure = entity.withCurrentData();
			entity = null;
		}
	}

	/** Blocks with everything in them. */
	MovingStructure structure() {
		return entity == null ? structure : entity.withCurrentData();
	}

	/** Blocks of parts that stick out furthest beyond the bogies in a direction along the train. */
	double overhang(boolean forward) {
		Vector3 end = forward ? first : last;
		double furthest = 0.5;

		for (MovingStructure.Part part : structure.parts()) {
			double way = new Vector3(part.pos().getX() + 0.5, 0, part.pos().getZ() + 0.5).minus(new Vector3(end.x(), 0, end.z())).dot(axis);
			furthest = Math.max(furthest, (forward ? way : -way) + 0.5);
		}

		return furthest;
	}

	private static void save(ValueOutput output, String name, Vector3 vector) {
		output.putDouble(name + "X", vector.x());
		output.putDouble(name + "Y", vector.y());
		output.putDouble(name + "Z", vector.z());
	}

	private static Vector3 load(ValueInput input, String name) {
		return new Vector3(input.getDoubleOr(name + "X", 0), input.getDoubleOr(name + "Y", 0), input.getDoubleOr(name + "Z", 0));
	}

	void save(ValueOutput output) {
		structure().save(output);
		save(output, "Axis", axis);
		save(output, "First", first);
		save(output, "Last", last);
		output.putDouble("Front", front);
		output.putDouble("Rear", rear);
	}

	static TrainCar load(ValueInput input) {
		return new TrainCar(MovingStructure.load(input), load(input, "Axis"), load(input, "First"), load(input, "Last"), input.getDoubleOr("Front", 0),
				input.getDoubleOr("Rear", 0));
	}
}
