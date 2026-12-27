package dev.mechanicalrevolution.physics;

import java.util.Objects;

/**
 * A piece of wing, tail or rudder.
 *
 * <p>Air meeting the surface at a small angle produces lift that grows with the angle and with the square of the
 * speed. Beyond the stall angle the flow breaks away, lift collapses and drag soars. The model covers every
 * angle, so tail slides and tumbling behave sensibly as well.
 */
public final class AeroSurface {
	private static final double STALL_ANGLE = Math.toRadians(15);
	private static final double STALL_WIDTH = Math.toRadians(8);
	private static final double PROFILE_DRAG = 0.012;
	private static final double SPAN_EFFICIENCY = 0.8;
	private static final double CONTROL_EFFECTIVENESS = 0.6;

	/**
	 * @param position       where the lift acts, a quarter of the way back from the leading edge
	 * @param forward        direction from the trailing to the leading edge
	 * @param normal         direction of positive lift
	 * @param area           area in m²
	 * @param aspectRatio    span divided by depth of the whole wing this piece belongs to; slender wings are better
	 * @param camber         lift coefficient at zero angle, for curved wing profiles
	 * @param control        pilot input that deflects the surface
	 * @param maxDeflection  largest deflection in radians
	 */
	public record Shape(Vector3 position, Vector3 forward, Vector3 normal, double area, double aspectRatio,
			double camber, ControlAxis control, double maxDeflection) {
		public Shape {
			Objects.requireNonNull(position, "position");
			Objects.requireNonNull(control, "control");
			forward = forward.normalized();
			// Remove any part of the normal that points along the chord.
			normal = normal.minus(forward.times(normal.dot(forward))).normalized();

			if (forward.equals(Vector3.ZERO) || normal.equals(Vector3.ZERO)) {
				throw new IllegalArgumentException("A surface needs two different directions");
			}

			if (!(area > 0.0) || !(aspectRatio > 0.0)) {
				throw new IllegalArgumentException("A surface needs a positive area and aspect ratio");
			}
		}

		public static Shape fixed(Vector3 position, Vector3 forward, Vector3 normal, double area, double aspectRatio,
				double camber) {
			return new Shape(position, forward, normal, area, aspectRatio, camber, ControlAxis.NONE, 0.0);
		}

		/** Lift gained per radian of angle of attack. */
		public double liftSlope() {
			return 2.0 * Math.PI * aspectRatio / (aspectRatio + 2.0);
		}

		/** Highest lift coefficient before the flow breaks away. */
		public double maxLiftCoefficient() {
			return camber + liftSlope() * STALL_ANGLE;
		}
	}

	private final Shape shape;
	private double health = 1.0;
	private double angleOfAttack;
	private double attachment = 1.0;

	public AeroSurface(Shape shape) {
		this.shape = shape;
	}

	/**
	 * Computes the force on the surface.
	 *
	 * @param motion     velocity of the surface through the air, in vehicle space
	 * @param density    air density in kg/m³
	 * @param deflection control deflection in radians; positive increases lift along the normal
	 * @return force in newtons in vehicle space
	 */
	public Vector3 force(Vector3 motion, double density, double deflection) {
		double along = motion.dot(shape.forward());
		double across = motion.dot(shape.normal());
		double speedSquared = along * along + across * across;

		if (speedSquared < 1.0e-6) {
			angleOfAttack = 0.0;
			attachment = 1.0;
			return Vector3.ZERO;
		}

		double speed = Math.sqrt(speedSquared);
		angleOfAttack = Math.atan2(-across, along);
		double angle = angleOfAttack + CONTROL_EFFECTIVENESS * deflection;
		attachment = attachedFlow(angle);

		double smooth = shape.camber() + shape.liftSlope() * angle;
		double sin = Math.sin(angle);
		double lift = attachment * smooth + (1.0 - attachment) * 2.0 * sin * Math.cos(angle);
		double drag = PROFILE_DRAG + 0.05 * (1.0 - health)
				+ attachment * smooth * smooth / (Math.PI * SPAN_EFFICIENCY * shape.aspectRatio())
				+ (1.0 - attachment) * 2.0 * sin * sin;

		// Lift is perpendicular to the motion, drag opposes it.
		double scale = 0.5 * density * speed * shape.area() * remainingArea();
		double alongForce = scale * (-across * lift - along * drag);
		double acrossForce = scale * (along * lift - across * drag);
		return shape.forward().times(alongForce).plus(shape.normal(), acrossForce);
	}

	/** Holes let the air through. A destroyed surface is gone. */
	private double remainingArea() {
		return health <= 0.0 ? 0.0 : 0.15 + 0.85 * health;
	}

	/** 1 while the air follows the surface, 0 when it has broken away completely. */
	private static double attachedFlow(double angle) {
		double beyond = Math.clamp((Math.abs(angle) - STALL_ANGLE) / STALL_WIDTH, 0.0, 1.0);
		return 1.0 - beyond * beyond * (3.0 - 2.0 * beyond);
	}

	public Shape shape() {
		return shape;
	}

	/** Angle in radians at which the air met the surface during the last step. */
	public double angleOfAttack() {
		return angleOfAttack;
	}

	/** Whether the flow has broken away. */
	public boolean isStalled() {
		return attachment < 0.6;
	}

	public double health() {
		return health;
	}

	public void setHealth(double health) {
		this.health = Math.clamp(health, 0.0, 1.0);
	}
}
