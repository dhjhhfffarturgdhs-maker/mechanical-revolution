package dev.mechanicalrevolution.aviation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;

import dev.mechanicalrevolution.aviation.Blueprint.Cell;
import dev.mechanicalrevolution.aviation.Blueprint.Component;
import dev.mechanicalrevolution.block.aviation.AircraftPartBlock;
import dev.mechanicalrevolution.motion.MovingStructure;
import dev.mechanicalrevolution.physics.Rotation;
import dev.mechanicalrevolution.physics.Vector3;
import dev.mechanicalrevolution.registry.ModTags;

/** Connects the blocks of a structure with the blueprint of the aircraft they form. The cockpit decides where the nose is. */
public final class AircraftPlan {
	private final BlockPos cockpit;
	private final Direction front;
	private final Blueprint blueprint;
	private final Map<Cell, BlockPos> places = new HashMap<>();

	private AircraftPlan(MovingStructure structure, MovingStructure.Part seat) {
		cockpit = seat.pos();
		front = ((AircraftPartBlock) seat.state().getBlock()).front(seat.state());
		List<Component> components = new ArrayList<>();

		for (MovingStructure.Part part : structure.parts()) {
			BlockPos offset = part.pos().subtract(cockpit);
			Cell cell = toBody(offset.getX(), offset.getY(), offset.getZ());
			PartKind kind = kind(part.state());
			Direction towards = part.state().getBlock() instanceof AircraftPartBlock block ? block.front(part.state()) : front;
			places.put(cell, part.pos());
			components.add(new Component(kind, cell, toBody(towards.getStepX(), towards.getStepY(), towards.getStepZ()), mass(kind, part.state())));
		}

		blueprint = new Blueprint(components);
	}

	/** The plan of a structure, or null if it has no cockpit. */
	public static @Nullable AircraftPlan of(MovingStructure structure) {
		for (MovingStructure.Part part : structure.parts()) {
			if (kind(part.state()) == PartKind.COCKPIT) {
				return new AircraftPlan(structure, part);
			}
		}

		return null;
	}

	/** What a block does for an aircraft. */
	public static PartKind kind(BlockState state) {
		return state.getBlock() instanceof AircraftPartBlock part ? part.kind() : state.is(ModTags.HULL) ? PartKind.AIRFRAME : PartKind.CARGO;
	}

	/** Mass of a block in kg when it is part of a vehicle. */
	public static double mass(BlockState state) {
		return mass(kind(state), state);
	}

	/** Hard materials are heavy. */
	private static double mass(PartKind kind, BlockState state) {
		return kind != PartKind.CARGO ? kind.mass()
				: 25 + 25 * Math.clamp(state.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO), 0.0F, 20.0F);
	}

	private Cell toBody(int x, int y, int z) {
		Direction left = front.getCounterClockWise();
		return new Cell(x * left.getStepX() + z * left.getStepZ(), y, x * front.getStepX() + z * front.getStepZ());
	}

	public Blueprint blueprint() {
		return blueprint;
	}

	/** Place of a component in the coordinates of the structure. */
	public @Nullable BlockPos place(Component component) {
		return places.get(component.cell());
	}

	public BlockPos cockpit() {
		return cockpit;
	}

	/** Middle of the cockpit in the coordinates of the structure. It is the origin of the blueprint. */
	public Vector3 pivot() {
		return new Vector3(cockpit.getX() + 0.5, cockpit.getY() + 0.5, cockpit.getZ() + 0.5);
	}

	/** Rotation from the axes of the aircraft to those of the structure. */
	public Rotation toStructure() {
		return Rotation.around(Vector3.UP, Math.atan2(front.getStepX(), front.getStepZ()));
	}
}
