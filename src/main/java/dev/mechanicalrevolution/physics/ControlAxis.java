package dev.mechanicalrevolution.physics;

/**
 * Which pilot input moves an aerodynamic surface. The simulation works out by itself which way each surface has
 * to move, so an elevator works at the tail as well as in front of the wing.
 */
public enum ControlAxis {
	/** A fixed wing or fin. */
	NONE,
	/** Elevator: moves the nose up and down. */
	PITCH,
	/** Rudder: moves the nose left and right. */
	YAW,
	/** Aileron: banks the aircraft. */
	ROLL
}
