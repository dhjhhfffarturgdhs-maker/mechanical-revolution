package dev.mechanicalrevolution.physics;

/**
 * Orientation of a vehicle as a unit quaternion. Unlike three separate angles it has no gimbal lock, so loops
 * and rolls work in every attitude.
 */
public record Rotation(double w, double x, double y, double z) {
	public static final Rotation IDENTITY = new Rotation(1, 0, 0, 0);

	/** Right-handed rotation around an axis of length 1. */
	public static Rotation around(Vector3 axis, double angle) {
		double sin = Math.sin(0.5 * angle);
		return new Rotation(Math.cos(0.5 * angle), axis.x() * sin, axis.y() * sin, axis.z() * sin);
	}

	/**
	 * Builds an orientation from flight angles in radians.
	 *
	 * @param yaw   heading, 0 is south and positive values turn right, like Minecraft's yaw
	 * @param pitch nose up is positive
	 * @param roll  right wing down is positive
	 */
	public static Rotation fromFlightAngles(double yaw, double pitch, double roll) {
		return around(Vector3.UP, -yaw).times(around(Vector3.LEFT, -pitch)).times(around(Vector3.FORWARD, roll));
	}

	/** Combines two rotations. The other one is applied first. */
	public Rotation times(Rotation o) {
		return new Rotation(
				w * o.w - x * o.x - y * o.y - z * o.z,
				w * o.x + x * o.w + y * o.z - z * o.y,
				w * o.y - x * o.z + y * o.w + z * o.x,
				w * o.z + x * o.y - y * o.x + z * o.w);
	}

	/** Converts a direction from vehicle space to world space. */
	public Vector3 toWorld(Vector3 v) {
		// v + 2 q × (q × v + w v)
		double cx = y * v.z() - z * v.y() + w * v.x();
		double cy = z * v.x() - x * v.z() + w * v.y();
		double cz = x * v.y() - y * v.x() + w * v.z();
		return new Vector3(
				v.x() + 2.0 * (y * cz - z * cy),
				v.y() + 2.0 * (z * cx - x * cz),
				v.z() + 2.0 * (x * cy - y * cx));
	}

	/** Converts a direction from world space to vehicle space. */
	public Vector3 toBody(Vector3 v) {
		return new Rotation(w, -x, -y, -z).toWorld(v);
	}

	/** The orientation after turning for a while at a constant rate given in vehicle space. */
	public Rotation turned(Vector3 bodyRate, double seconds) {
		double speed = bodyRate.length();

		if (speed * seconds < 1.0e-12) {
			return this;
		}

		return times(around(bodyRate.times(1.0 / speed), speed * seconds)).normalized();
	}

	/** The opposite rotation. */
	public Rotation inverse() {
		return new Rotation(w, -x, -y, -z);
	}

	/** A rotation between this one and another one, 0 for this and 1 for the other. */
	public Rotation blend(Rotation other, double share) {
		// Both signs of a quaternion mean the same rotation; the shorter way is the right one.
		double sign = w * other.w + x * other.x + y * other.y + z * other.z < 0 ? -share : share;
		double keep = 1 - share;
		return new Rotation(keep * w + sign * other.w, keep * x + sign * other.x, keep * y + sign * other.y, keep * z + sign * other.z)
				.normalized();
	}

	public Rotation normalized() {
		double scale = 1.0 / Math.sqrt(w * w + x * x + y * y + z * z);
		return new Rotation(w * scale, x * scale, y * scale, z * scale);
	}

	/** Heading in radians: 0 is south, positive is clockwise seen from above. */
	public double yaw() {
		Vector3 forward = toWorld(Vector3.FORWARD);
		return Math.atan2(-forward.x(), forward.z());
	}

	/** Angle of the nose above the horizon in radians. */
	public double pitch() {
		return Math.asin(Math.clamp(toWorld(Vector3.FORWARD).y(), -1.0, 1.0));
	}

	/** Bank angle in radians. Positive means the right wing is down. */
	public double roll() {
		return Math.atan2(toWorld(Vector3.LEFT).y(), toWorld(Vector3.UP).y());
	}

	public boolean isFinite() {
		return Double.isFinite(w) && Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z);
	}
}
