package dev.mechanicalrevolution.kinetic;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import dev.mechanicalrevolution.mechanics.Coupling;
import dev.mechanicalrevolution.mechanics.MechanicalPort;

/** Collects the places where a block can pass rotation on. Speeds are positive around the positive axis direction. */
public final class PortList {
	private static final int CHAIN = 10;
	private static final int BELT = 20;
	private static final int AXES = 3;

	private final BlockPos pos;
	private final List<MechanicalPort> ports = new ArrayList<>();

	public PortList(BlockPos pos) {
		this.pos = pos;
	}

	public BlockPos pos() {
		return pos;
	}

	public List<MechanicalPort> ports() {
		return ports;
	}

	/** An axle end on one side. */
	public PortList axle(Direction side, double gain) {
		ports.add(MechanicalPort.shaft(pos.relative(side).asLong(), gain));
		return this;
	}

	public PortList axle(Direction side) {
		return axle(side, 1.0);
	}

	/** Axle ends on both sides. */
	public PortList axle(Direction.Axis axis) {
		return axle(Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE))
				.axle(Direction.fromAxisAndDirection(axis, Direction.AxisDirection.NEGATIVE));
	}

	/** Teeth all around. */
	public PortList gear(Direction.Axis axis, GearSize size) {
		for (GearSize.Mesh mesh : size.meshes()) {
			ports.add(new MechanicalPort(offset(axis, mesh.u(), mesh.v()).asLong(), Coupling.MESH, size.radius(),
					gearKind(axis, size), gearKind(axis, mesh.partner())));
		}

		return this;
	}

	/** A chain to the four neighbours, which then turn the same way. */
	public PortList chain(Direction.Axis axis) {
		int kind = CHAIN + axis.ordinal();

		for (int step = -1; step <= 1; step += 2) {
			ports.add(new MechanicalPort(offset(axis, step, 0).asLong(), Coupling.SHAFT, 1.0, kind, kind));
			ports.add(new MechanicalPort(offset(axis, 0, step).asLong(), Coupling.SHAFT, 1.0, kind, kind));
		}

		return this;
	}

	/** The belt that leads on to the next conveyor. */
	public PortList beltTo(BlockPos next) {
		ports.add(new MechanicalPort(next.asLong(), Coupling.SHAFT, 1.0, BELT, BELT + 1));
		return this;
	}

	/** Lets a conveyor at the given place lead to this one. */
	public PortList beltFrom(BlockPos previous) {
		ports.add(new MechanicalPort(previous.asLong(), Coupling.SHAFT, 1.0, BELT + 1, BELT));
		return this;
	}

	private static int gearKind(Direction.Axis axis, GearSize size) {
		return size.ordinal() * AXES + axis.ordinal();
	}

	private BlockPos offset(Direction.Axis axis, int u, int v) {
		return switch (axis) {
			case X -> pos.offset(0, u, v);
			case Y -> pos.offset(u, 0, v);
			case Z -> pos.offset(u, v, 0);
		};
	}
}
