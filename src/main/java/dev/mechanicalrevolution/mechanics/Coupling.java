package dev.mechanicalrevolution.mechanics;

/** How two neighbouring parts pass rotation to each other. */
public enum Coupling {
	/** The parts share an axle, so both turn the same way. */
	SHAFT(1),
	/** The parts have meshing teeth, so they turn in opposite directions. */
	MESH(-1);

	private final int sign;

	Coupling(int sign) {
		this.sign = sign;
	}

	/** {@code +1} when the coupling keeps the direction of rotation, {@code -1} when it reverses it. */
	public int sign() {
		return sign;
	}
}
