package dev.mechanicalrevolution.physics;

/**
 * An immutable vector.
 *
 * <p>World space uses Minecraft's axes: x points east, y up and z south. Vehicle space is right-handed as well:
 * x points to the pilot's <b>left</b>, y up and z forward. A vehicle with no rotation faces south, just like an
 * entity with yaw 0.
 */
public record Vector3(double x, double y, double z) {
	public static final Vector3 ZERO = new Vector3(0, 0, 0);
	public static final Vector3 LEFT = new Vector3(1, 0, 0);
	public static final Vector3 UP = new Vector3(0, 1, 0);
	public static final Vector3 FORWARD = new Vector3(0, 0, 1);

	public Vector3 plus(Vector3 other) {
		return new Vector3(x + other.x, y + other.y, z + other.z);
	}

	/** Returns {@code this + other * scale}. */
	public Vector3 plus(Vector3 other, double scale) {
		return new Vector3(x + other.x * scale, y + other.y * scale, z + other.z * scale);
	}

	public Vector3 minus(Vector3 other) {
		return new Vector3(x - other.x, y - other.y, z - other.z);
	}

	public Vector3 times(double scale) {
		return new Vector3(x * scale, y * scale, z * scale);
	}

	public Vector3 negated() {
		return new Vector3(-x, -y, -z);
	}

	public double dot(Vector3 other) {
		return x * other.x + y * other.y + z * other.z;
	}

	public Vector3 cross(Vector3 other) {
		return new Vector3(y * other.z - z * other.y, z * other.x - x * other.z, x * other.y - y * other.x);
	}

	public double lengthSquared() {
		return dot(this);
	}

	public double length() {
		return Math.sqrt(dot(this));
	}

	/** The vector scaled to length 1, or zero when it is too short to have a direction. */
	public Vector3 normalized() {
		double length = length();
		return length < 1.0e-12 ? ZERO : times(1.0 / length);
	}

	public boolean isFinite() {
		return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z);
	}
}
