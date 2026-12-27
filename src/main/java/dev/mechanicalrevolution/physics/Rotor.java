package dev.mechanicalrevolution.physics;

/**
 * A helicopter rotor with adjustable blade pitch.
 *
 * <p>Combines blade element theory with momentum theory: the blades push air down, and the air they already set
 * in motion makes them less effective. That gives the familiar behaviour for free: hovering costs more power than
 * slow forward flight, the ground cushion helps close to the surface, and with a dead engine the air streaming up
 * through the disc keeps the rotor turning.
 */
public final class Rotor implements DrivenRotor {
	private static final double LIFT_SLOPE = 5.7;
	private static final double BLADE_DRAG = 0.012;
	/** Thrust per blade area beyond which the blades stall. */
	private static final double MAX_BLADE_LOADING = 0.15;
	private static final double INFLOW_LAG = 0.12;
	private static final double FLAP_LAG = 0.08;
	private static final double FLAP_PER_ADVANCE = 0.12;
	/** Distance from hub to flapping hinge as a share of the radius; it gives the cyclic stick its bite. */
	private static final double HINGE_OFFSET = 0.12;

	/** What the rotor is for. */
	public enum Role {
		/** Carries the helicopter; its pitch follows the collective lever, its tilt the stick. */
		MAIN,
		/** Keeps the helicopter from spinning; its pitch follows the pedals. */
		TAIL
	}

	/**
	 * @param position   hub position in vehicle space
	 * @param axis       direction of thrust at positive pitch
	 * @param radius     radius in blocks
	 * @param blades     number of blades
	 * @param chord      blade depth in blocks
	 * @param inertia    moment of inertia in kg·m²
	 * @param gearRatio  rotor speed divided by engine speed
	 * @param spin       +1 or -1, turning direction around the axis
	 * @param minPitch   lowest blade pitch in radians
	 * @param maxPitch   highest blade pitch in radians
	 * @param maxTilt    largest tilt of the disc in radians
	 */
	public record Shape(Role role, Vector3 position, Vector3 axis, double radius, int blades, double chord,
			double inertia, double gearRatio, int spin, double minPitch, double maxPitch, double maxTilt) {
		public Shape {
			axis = axis.normalized();

			if (!(radius > 0 && blades >= 2 && chord > 0 && inertia > 0 && gearRatio > 0 && maxPitch > minPitch)) {
				throw new IllegalArgumentException("Impossible rotor");
			}

			spin = spin < 0 ? -1 : 1;
		}

		double discArea() {
			return Math.PI * radius * radius;
		}

		/** Share of the disc that is covered by blades. */
		double solidity() {
			return blades * chord / (Math.PI * radius);
		}
	}

	private final Shape shape;

	private double health = 1.0;
	private double omega;
	private double density = Atmosphere.SEA_LEVEL_DENSITY;
	private double climb;
	private Vector3 sideways = Vector3.ZERO;
	private double pitch;
	private double inducedVelocity;
	private double tiltForward;
	private double tiltLeft;
	private double groundFactor = 1.0;

	public Rotor(Shape shape) {
		this.shape = shape;
	}

	/**
	 * Tells the rotor how it moves and what the pilot wants.
	 *
	 * @param motion            hub velocity through the air in vehicle space
	 * @param bodyRate          turning rate of the vehicle
	 * @param collective        blade pitch from 0 (lowest) to 1 (highest)
	 * @param cyclicForward     wanted forward tilt of the disc from -1 to 1
	 * @param cyclicLeft        wanted tilt to the left from -1 to 1
	 * @param heightAboveGround height of the hub over the ground in blocks
	 */
	void update(Vector3 motion, double density, Vector3 bodyRate, double collective, double cyclicForward,
			double cyclicLeft, double heightAboveGround, double dt) {
		this.density = density;
		this.climb = motion.dot(shape.axis());
		this.sideways = motion.minus(shape.axis().times(climb));
		this.pitch = shape.minPitch() + Math.clamp(collective, 0.0, 1.0) * (shape.maxPitch() - shape.minPitch());

		double nearness = shape.radius() / (4.0 * Math.max(heightAboveGround, 0.4 * shape.radius()));
		this.groundFactor = 1.0 - Math.min(0.35, nearness * nearness);

		double tipSpeed = tipSpeed(omega);
		double advance = tipSpeed > 1.0 ? Math.min(0.5, sideways.length() / tipSpeed) : 0.0;
		Vector3 drift = sideways.normalized();

		// The disc leans back against the wind and lags behind when the fuselage rotates under it.
		double wantedForward = cyclicForward * shape.maxTilt() - FLAP_PER_ADVANCE * advance * drift.z()
				- FLAP_LAG * bodyRate.x();
		double wantedLeft = cyclicLeft * shape.maxTilt() - FLAP_PER_ADVANCE * advance * drift.x()
				+ FLAP_LAG * bodyRate.z();
		double blend = 1.0 - Math.exp(-dt / FLAP_LAG);
		tiltForward += (wantedForward - tiltForward) * blend;
		tiltLeft += (wantedLeft - tiltLeft) * blend;

		updateInducedVelocity(dt);
	}

	/** The air needs a moment to get moving, which is why helicopters react softly to the collective. */
	private void updateInducedVelocity(double dt) {
		double thrust = thrust(omega);
		double discDensity = 2.0 * density * shape.discArea();
		double hover = Math.sqrt(Math.abs(thrust) / discDensity);
		double through = climb + inducedVelocity;
		double flow = Math.sqrt(sideways.lengthSquared() + through * through);
		double target = groundFactor * thrust / (discDensity * Math.max(flow, 0.6 * hover + 0.05));
		inducedVelocity += (target - inducedVelocity) * (1.0 - Math.exp(-dt / INFLOW_LAG));
	}

	private double tipSpeed(double atOmega) {
		return Math.abs(atOmega) * shape.radius();
	}

	private double thrust(double atOmega) {
		double tipSpeed = tipSpeed(atOmega);

		if (tipSpeed < 1.0) {
			return 0.0;
		}

		double advance = Math.min(0.5, sideways.length() / tipSpeed);
		double through = (climb + inducedVelocity) / tipSpeed;
		double loading = 0.5 * LIFT_SLOPE * (pitch / 3.0 * (1.0 + 1.5 * advance * advance) - 0.5 * through);
		loading = Math.clamp(loading, -MAX_BLADE_LOADING, MAX_BLADE_LOADING);
		return loading * shape.solidity() * density * shape.discArea() * tipSpeed * tipSpeed * condition();
	}

	/** Thrust in newtons along the tilted disc axis. */
	public double thrust() {
		return thrust(omega);
	}

	/** Force on the hub in vehicle space. */
	Vector3 force() {
		double tipSpeed = tipSpeed(omega);
		double bladeDrag = 0.5 * shape.solidity() * BLADE_DRAG * density * shape.discArea() * tipSpeed;
		return discAxis().times(thrust()).plus(sideways, -bladeDrag);
	}

	/** Torque of the tilted disc on the hub in vehicle space, without the reaction to the engine. */
	Vector3 hubTorque() {
		return shape.axis().cross(discAxis()).times(HINGE_OFFSET * shape.radius() * Math.abs(thrust()));
	}

	private Vector3 discAxis() {
		if (shape.role() == Role.TAIL) {
			return shape.axis();
		}

		return shape.axis().plus(Vector3.FORWARD, tiltForward).plus(Vector3.LEFT, tiltLeft).normalized();
	}

	@Override
	public double resistingTorque(double atOmega) {
		double tipSpeed = tipSpeed(atOmega);

		if (tipSpeed < 1.0 || health <= 0.0) {
			return 0.0;
		}

		double advance = Math.min(0.5, sideways.length() / tipSpeed);
		double induced = thrust(atOmega) * (climb + inducedVelocity) / Math.abs(atOmega);
		double profile = density * shape.discArea() * tipSpeed * tipSpeed * shape.radius() * shape.solidity()
				* BLADE_DRAG / 8.0 * (1.0 + 4.65 * advance * advance) * (2.0 - condition());
		return induced + profile;
	}

	/** Bent blades lift less and are harder to turn. A destroyed rotor does nothing at all. */
	private double condition() {
		return health <= 0.0 ? 0.0 : 0.1 + 0.9 * health;
	}

	@Override
	public double inertia() {
		return shape.inertia();
	}

	@Override
	public double gearRatio() {
		return shape.gearRatio();
	}

	@Override
	public void setOmega(double omega) {
		this.omega = omega;
	}

	public double omega() {
		return omega;
	}

	public Shape shape() {
		return shape;
	}

	public double health() {
		return health;
	}

	public void setHealth(double health) {
		this.health = Math.clamp(health, 0.0, 1.0);
	}
}
