package dev.mechanicalrevolution.physics;

/** An immutable 3×3 matrix stored as three rows. Mostly used for moments of inertia. */
public record Matrix3(Vector3 row0, Vector3 row1, Vector3 row2) {
	public static final Matrix3 ZERO = new Matrix3(Vector3.ZERO, Vector3.ZERO, Vector3.ZERO);

	public static Matrix3 diagonal(double x, double y, double z) {
		return new Matrix3(new Vector3(x, 0, 0), new Vector3(0, y, 0), new Vector3(0, 0, z));
	}

	/** Moment of inertia of a solid box around its centre. */
	public static Matrix3 boxInertia(double mass, Vector3 size) {
		double xx = size.x() * size.x();
		double yy = size.y() * size.y();
		double zz = size.z() * size.z();
		return diagonal(mass * (yy + zz) / 12.0, mass * (xx + zz) / 12.0, mass * (xx + yy) / 12.0);
	}

	/** Moment of inertia of a point mass at the given offset (the parallel axis theorem). */
	public static Matrix3 pointInertia(double mass, Vector3 r) {
		double square = r.lengthSquared();
		return new Matrix3(
				new Vector3(mass * (square - r.x() * r.x()), -mass * r.x() * r.y(), -mass * r.x() * r.z()),
				new Vector3(-mass * r.x() * r.y(), mass * (square - r.y() * r.y()), -mass * r.y() * r.z()),
				new Vector3(-mass * r.x() * r.z(), -mass * r.y() * r.z(), mass * (square - r.z() * r.z())));
	}

	public Matrix3 plus(Matrix3 other) {
		return new Matrix3(row0.plus(other.row0), row1.plus(other.row1), row2.plus(other.row2));
	}

	public Matrix3 minus(Matrix3 other) {
		return new Matrix3(row0.minus(other.row0), row1.minus(other.row1), row2.minus(other.row2));
	}

	public Vector3 times(Vector3 v) {
		return new Vector3(row0.dot(v), row1.dot(v), row2.dot(v));
	}

	/** Solves {@code this · result = v}. */
	public Vector3 solve(Vector3 v) {
		Vector3 c0 = row1.cross(row2);
		Vector3 c1 = row2.cross(row0);
		Vector3 c2 = row0.cross(row1);
		double determinant = row0.dot(c0);

		if (Math.abs(determinant) < 1.0e-30) {
			return Vector3.ZERO;
		}

		return c0.times(v.x()).plus(c1, v.y()).plus(c2, v.z()).times(1.0 / determinant);
	}
}
