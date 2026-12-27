package dev.mechanicalrevolution.physics;

/** Position, motion and mass of a solid object. All rotations happen around its centre of mass. */
public final class RigidBody {
	private double mass;
	private Matrix3 inertia;
	private Vector3 position = Vector3.ZERO;
	private Vector3 velocity = Vector3.ZERO;
	private Rotation rotation = Rotation.IDENTITY;
	private Vector3 angularVelocity = Vector3.ZERO;

	public RigidBody(double mass, Matrix3 inertia) {
		setMass(mass, inertia);
	}

	public void setMass(double mass, Matrix3 inertia) {
		if (!(mass > 0.0)) {
			throw new IllegalArgumentException("Mass must be positive, got " + mass);
		}

		this.mass = mass;
		this.inertia = inertia;
	}

	/**
	 * Advances the body.
	 *
	 * @param force     total force in world space
	 * @param torque    total torque around the centre of mass in vehicle space
	 * @param addedMass mass of the air that has to move along, relevant for balloons only
	 */
	public void step(Vector3 force, Vector3 torque, double addedMass, double dt) {
		velocity = velocity.plus(force, dt / (mass + addedMass));
		position = position.plus(velocity, dt);
		turn(torque, dt);
	}

	/**
	 * Turns the body using its angular momentum in world space, which only a torque can change. Unlike updating the
	 * turning rate directly, this neither pumps energy into a tumbling vehicle nor drains it.
	 */
	private void turn(Vector3 torque, double dt) {
		Vector3 momentum = angularMomentum().plus(rotation.toWorld(torque), dt);
		Rotation halfway = rotation.turned(rateFor(momentum, rotation), 0.5 * dt);
		rotation = rotation.turned(rateFor(momentum, halfway), dt);
		angularVelocity = rateFor(momentum, rotation);
	}

	private Vector3 rateFor(Vector3 worldMomentum, Rotation orientation) {
		return inertia.solve(orientation.toBody(worldMomentum));
	}

	/** Velocity in world space of a point fixed to the body, given relative to the centre of mass. */
	public Vector3 velocityAt(Vector3 bodyOffset) {
		return velocity.plus(rotation.toWorld(angularVelocity.cross(bodyOffset)));
	}

	/** World position of a point fixed to the body, given relative to the centre of mass. */
	public Vector3 toWorldPoint(Vector3 bodyOffset) {
		return position.plus(rotation.toWorld(bodyOffset));
	}

	public double kineticEnergy() {
		return 0.5 * mass * velocity.lengthSquared() + 0.5 * angularVelocity.dot(inertia.times(angularVelocity));
	}

	/** Angular momentum in world space. */
	public Vector3 angularMomentum() {
		return rotation.toWorld(inertia.times(angularVelocity));
	}

	public double mass() {
		return mass;
	}

	public Matrix3 inertia() {
		return inertia;
	}

	/** World position of the centre of mass. */
	public Vector3 position() {
		return position;
	}

	public void setPosition(Vector3 position) {
		this.position = position;
	}

	/** Velocity in world space in m/s. */
	public Vector3 velocity() {
		return velocity;
	}

	public void setVelocity(Vector3 velocity) {
		this.velocity = velocity;
	}

	public Rotation rotation() {
		return rotation;
	}

	public void setRotation(Rotation rotation) {
		this.rotation = rotation.normalized();
	}

	/** Turning rate in vehicle space in rad/s. */
	public Vector3 angularVelocity() {
		return angularVelocity;
	}

	public void setAngularVelocity(Vector3 angularVelocity) {
		this.angularVelocity = angularVelocity;
	}
}
