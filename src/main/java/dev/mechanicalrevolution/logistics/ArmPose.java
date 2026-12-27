package dev.mechanicalrevolution.logistics;

/**
 * Joint angles of the mechanical arm. The arm turns on its base and has two equally long beams, so for every point in reach
 * there is exactly one pose with the elbow up.
 *
 * @param turn     turn of the base around the vertical axis, 0 looks south (positive z), in radians
 * @param shoulder angle of the lower beam against the vertical, leaning towards the claw
 * @param elbow    angle of the upper beam against the vertical
 */
public record ArmPose(double turn, double shoulder, double elbow) {
	/** Length of each beam in blocks. */
	public static final double BEAM = 2.8;
	/** Height of the shoulder above the floor of the block. */
	public static final double SHOULDER_HEIGHT = 0.8;
	private static final double LIFT = 0.9;

	/** A point relative to the shoulder in cylinder coordinates. */
	public record Point(double turn, double distance, double height) {
		public static Point of(double x, double y, double z) {
			return new Point(Math.atan2(x, z), Math.hypot(x, z), y);
		}

		/** Moves on an arc to another point: around the base the short way, and up and over whatever stands in between. */
		public Point towards(Point target, double progress) {
			// Starts and stops gently.
			double eased = progress * progress * (3 - 2 * progress);
			double way = Math.IEEEremainder(target.turn - turn, 2 * Math.PI);
			return new Point(turn + way * eased, distance + (target.distance - distance) * eased,
					height + (target.height - height) * eased + LIFT * Math.sin(Math.PI * eased));
		}
	}

	/** Finds the angles with which the claw reaches a point. Points out of reach are approached as far as possible. */
	public static ArmPose reaching(Point point) {
		double straight = Math.clamp(Math.hypot(point.distance, point.height), 0.2, 2 * BEAM - 0.01);
		// Angle of the direct line to the claw, measured from the vertical.
		double line = Math.atan2(point.distance, point.height);
		double bend = Math.acos(straight / (2 * BEAM));
		return new ArmPose(point.turn, line - bend, line + bend);
	}

	/** Distance of the claw from the axis of the base. */
	public double clawDistance() {
		return BEAM * (Math.sin(shoulder) + Math.sin(elbow));
	}

	/** Height of the claw above the shoulder. */
	public double clawHeight() {
		return BEAM * (Math.cos(shoulder) + Math.cos(elbow));
	}
}
