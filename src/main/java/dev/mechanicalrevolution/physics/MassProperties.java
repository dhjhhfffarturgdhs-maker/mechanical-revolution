package dev.mechanicalrevolution.physics;

/** Total mass, balance point and moment of inertia of everything a vehicle is built from. */
public record MassProperties(double mass, Vector3 centre, Matrix3 inertia) {
	/** Adds up parts one by one. */
	public static final class Builder {
		private double mass;
		private Vector3 weighted = Vector3.ZERO;
		private Matrix3 aroundOrigin = Matrix3.ZERO;

		/** Adds a box-shaped part. */
		public Builder add(double partMass, Vector3 position, Vector3 size) {
			if (partMass > 0.0) {
				mass += partMass;
				weighted = weighted.plus(position, partMass);
				aroundOrigin = aroundOrigin.plus(Matrix3.boxInertia(partMass, size))
						.plus(Matrix3.pointInertia(partMass, position));
			}

			return this;
		}

		public MassProperties build() {
			if (!(mass > 0.0)) {
				throw new IllegalStateException("A vehicle needs at least one part with mass");
			}

			Vector3 centre = weighted.times(1.0 / mass);
			return new MassProperties(mass, centre, aroundOrigin.minus(Matrix3.pointInertia(mass, centre)));
		}
	}
}
