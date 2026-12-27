package dev.mechanicalrevolution.aviation;

/** What a block does for an aircraft, with its mass in kg and how much air resistance a block of it causes. */
public enum PartKind {
	AIRFRAME(18, 0.15, 0.5),
	/** Includes the pilot. */
	COCKPIT(140, 0.15, 0.5),
	/** Includes a passenger. */
	SEAT(90, 0.3, 0.5),
	WING(9, 0, 0),
	AILERON(10, 0, 0),
	TAILPLANE(6, 0, 0),
	ELEVATOR(7, 0, 0),
	TAIL_FIN(6, 0, 0),
	RUDDER(7, 0, 0),
	PISTON_ENGINE(150, 0.2, 0.5),
	TURBINE_ENGINE(130, 0.2, 0.5),
	PROPELLER(20, 0, 0.1),
	LARGE_PROPELLER(45, 0, 0.1),
	MAIN_ROTOR(130, 0.3, 0.3),
	LARGE_MAIN_ROTOR(260, 0.3, 0.3),
	TAIL_ROTOR(15, 0.1, 0.1),
	LANDING_GEAR(15, 0.08, 0.1),
	LANDING_SKID(6, 0.05, 0.1),
	DRIVE_WHEEL(35, 0.1, 0.3),
	PONTOON(20, 0.12, 0.4),
	/** Four steel wheels with their frame. */
	RAIL_BOGIE(160, 0.2, 0.4),
	COUPLER(30, 0.05, 0.1),
	FUEL_TANK(15, 0.15, 0.5),
	ENVELOPE(1.2, 0.12, 0.3),
	/** Any other block. The mass is given separately. */
	CARGO(50, 0.6, 0.8);

	private final double mass;
	private final double frontDrag;
	private final double sideDrag;

	PartKind(double mass, double frontDrag, double sideDrag) {
		this.mass = mass;
		this.frontDrag = frontDrag;
		this.sideDrag = sideDrag;
	}

	public double mass() {
		return mass;
	}

	double frontDrag() {
		return frontDrag;
	}

	double sideDrag() {
		return sideDrag;
	}

	public boolean isEngine() {
		return this == PISTON_ENGINE || this == TURBINE_ENGINE;
	}

	public boolean isPropeller() {
		return this == PROPELLER || this == LARGE_PROPELLER;
	}

	public boolean isMainRotor() {
		return this == MAIN_ROTOR || this == LARGE_MAIN_ROTOR;
	}

	boolean isHorizontalSurface() {
		return this == WING || this == AILERON || this == TAILPLANE || this == ELEVATOR;
	}

	boolean isVerticalSurface() {
		return this == TAIL_FIN || this == RUDDER;
	}

	/** Whether a part that points in this direction, seen from the vehicle, does its work. */
	boolean isAligned(Blueprint.Cell front) {
		if (this == DRIVE_WHEEL) {
			// Driven wheels look the same from both sides.
			return front.z() != 0;
		}

		return !(isHorizontalSurface() || isVerticalSurface() || this == LANDING_GEAR || this == PONTOON) || front.z() > 0;
	}
}
