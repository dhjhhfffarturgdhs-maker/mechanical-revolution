package dev.mechanicalrevolution.physics;

/**
 * A propeller with fixed pitch.
 *
 * <p>Thrust is greatest at standstill and fades as the aircraft approaches the speed at which the blades would
 * simply screw themselves through the air. A coarse pitch suits fast aircraft, a fine pitch heavy lifting.
 */
public final class Propeller implements DrivenRotor {
	private static final double REFERENCE_PITCH = 0.8;

	/**
	 * @param position   hub position in vehicle space
	 * @param axis       direction of thrust
	 * @param diameter   diameter in blocks
	 * @param pitchRatio distance screwed forward per turn divided by the diameter, usually 0.5 to 1.2
	 * @param blades     number of blades
	 * @param inertia    moment of inertia in kg·m²
	 * @param gearRatio  propeller speed divided by engine speed
	 * @param spin       +1 or -1, turning direction around the axis
	 */
	public record Shape(Vector3 position, Vector3 axis, double diameter, double pitchRatio, int blades, double inertia,
			double gearRatio, int spin) {
		public Shape {
			axis = axis.normalized();

			if (!(diameter > 0 && pitchRatio > 0 && blades >= 2 && inertia > 0 && gearRatio > 0)) {
				throw new IllegalArgumentException("Impossible propeller");
			}

			spin = spin < 0 ? -1 : 1;
		}
	}

	private final Shape shape;
	private final double thrustCoefficient;
	private final double powerCoefficient;
	private final double zeroThrustAdvance;
	private final double zeroPowerAdvance;

	private double health = 1.0;
	private double omega;
	private double inflow;
	private double density = Atmosphere.SEA_LEVEL_DENSITY;

	public Propeller(Shape shape) {
		this.shape = shape;
		double pitch = shape.pitchRatio() / REFERENCE_PITCH;
		double bladeFactor = Math.pow(shape.blades() / 2.0, 0.8);
		this.thrustCoefficient = 0.10 * Math.sqrt(pitch) * bladeFactor;
		this.powerCoefficient = 0.045 * Math.pow(pitch, 1.4) * bladeFactor;
		this.zeroThrustAdvance = 0.9 * pitch;
		this.zeroPowerAdvance = 1.1 * zeroThrustAdvance;
	}

	/** Tells the propeller how the air moves before the engine is simulated. */
	void setAirflow(Vector3 motion, double density) {
		this.inflow = motion.dot(shape.axis());
		this.density = density;
	}

	/** Thrust in newtons along the axis. Negative when a slow propeller holds the aircraft back. */
	public double thrust() {
		double turns = omega / (2.0 * Math.PI);
		double diameter = shape.diameter();
		double slip = turns - inflow / (diameter * zeroThrustAdvance);
		return density * Math.pow(diameter, 4) * thrustCoefficient * condition() * turns * slip;
	}

	@Override
	public double resistingTorque(double atOmega) {
		if (health <= 0.0) {
			return 0.0;
		}

		double turns = atOmega / (2.0 * Math.PI);
		double diameter = shape.diameter();
		double windmill = Math.max(0.0, inflow) / (diameter * zeroPowerAdvance);
		// The airflow can keep a turning propeller going but not start a stopped engine.
		double share = Math.abs(turns) / (Math.abs(turns) + 2.0);
		double effective = turns * Math.abs(turns) - share * windmill * windmill;
		return density * Math.pow(diameter, 5) * powerCoefficient / (2.0 * Math.PI) * effective * (2.0 - condition());
	}

	/** Bent blades pull less and are harder to turn. A destroyed propeller does nothing at all. */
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
