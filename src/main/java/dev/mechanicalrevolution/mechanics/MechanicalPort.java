package dev.mechanicalrevolution.mechanics;

import java.util.Objects;

/**
 * One place where a part can hand rotation to a neighbour.
 *
 * <p>Two parts are only connected when <em>both</em> list each other with the same {@link Coupling}.
 * That makes connections impossible to get half right: a shaft pointing at the side of a machine that has
 * no socket there simply does not connect.
 *
 * <p>The {@code gain} is the speed at the connection for each unit of the part's own speed. For meshing
 * gears it is the pitch radius (the speed of the teeth), for a plain axle it is {@code 1}, and for the
 * output of a gearbox it is the gear ratio. The speed ratio between two connected parts follows from
 * comparing their gains, so gear ratios never have to be entered twice.
 *
 * @param target   id of the neighbour
 * @param coupling how the rotation is passed on
 * @param gain     connection speed per unit of the part's own speed; negative when the part reverses it
 * @param kind     what this side offers, for example a gear of a certain size and axis
 * @param partner  the kind the other side has to offer
 */
public record MechanicalPort(long target, Coupling coupling, double gain, int kind, int partner) {
	public MechanicalPort {
		Objects.requireNonNull(coupling, "coupling");

		if (!Double.isFinite(gain) || gain == 0.0) {
			throw new IllegalArgumentException("Port gain must be finite and non-zero, got " + gain);
		}
	}

	/** Whether two ports that point at each other can be joined. */
	public boolean fits(MechanicalPort other) {
		return coupling == other.coupling && kind == other.partner && partner == other.kind;
	}

	/** An axle connection that turns at the part's own speed. */
	public static MechanicalPort shaft(long target) {
		return new MechanicalPort(target, Coupling.SHAFT, 1.0, 0, 0);
	}

	/** An axle connection behind a gear stage. */
	public static MechanicalPort shaft(long target, double ratio) {
		return new MechanicalPort(target, Coupling.SHAFT, ratio, 0, 0);
	}

	/** Meshing teeth on a gear with the given pitch radius in blocks. */
	public static MechanicalPort mesh(long target, double pitchRadius) {
		return new MechanicalPort(target, Coupling.MESH, pitchRadius, 0, 0);
	}
}
