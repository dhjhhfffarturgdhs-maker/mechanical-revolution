package dev.mechanicalrevolution.camera;

/**
 * Where a camera looks.
 *
 * @param yaw   direction in degrees like that of players: 0 is south, 90 is west
 * @param pitch angle in degrees below the horizon
 * @param zoom  0 for a wide view and up to {@link #ZOOMS} - 1 for things far away
 */
public record CameraPose(double yaw, double pitch, int zoom) {
	public static final int ZOOMS = 3;
	public static final double STEEPEST = 85;
	/** Width of the picture in degrees for every zoom. */
	private static final double[] WIDTHS = {75, 38, 18};
	/** A camera that looks around swings to both sides by this angle. */
	private static final double SWING = 45;
	private static final double SWING_TICKS = 240;

	public CameraPose {
		yaw = yaw - 360 * Math.floor((yaw + 180) / 360);
		pitch = Math.clamp(pitch, -STEEPEST, STEEPEST);
		zoom = Math.clamp(zoom, 0, ZOOMS - 1);
	}

	/** Width of the picture in degrees. */
	public double width() {
		return WIDTHS[zoom];
	}

	/** Half the width of the picture at a distance of one block. */
	double spread() {
		return Math.tan(Math.toRadians(width() / 2));
	}

	public CameraPose turned(double yawBy, double pitchBy) {
		return new CameraPose(yaw + yawBy, pitch + pitchBy, zoom);
	}

	public CameraPose zoomed(int newZoom) {
		return new CameraPose(yaw, pitch, newZoom);
	}

	/** The pose at some moment of a camera that looks around. */
	public CameraPose swinging(double ticks) {
		return turned(SWING * Math.sin(2 * Math.PI * (ticks % SWING_TICKS) / SWING_TICKS), 0);
	}

	/** Vectors to the right, up and forward, three numbers each. */
	double[] axes() {
		double turn = Math.toRadians(yaw);
		double tilt = Math.toRadians(pitch);
		double sine = Math.sin(turn);
		double cosine = Math.cos(turn);
		return new double[] {-cosine, 0, -sine, -sine * Math.sin(tilt), Math.cos(tilt), cosine * Math.sin(tilt),
				-sine * Math.cos(tilt), -Math.sin(tilt), cosine * Math.cos(tilt)};
	}

	/** Whether something in this direction is inside the picture. Height is that of the picture divided by its width. */
	public boolean contains(double dx, double dy, double dz, double height) {
		double[] axes = axes();
		double depth = dx * axes[6] + dy * axes[7] + dz * axes[8];
		double limit = depth * spread();
		return depth > 0 && Math.abs(dx * axes[0] + dy * axes[1] + dz * axes[2]) <= limit
				&& Math.abs(dx * axes[3] + dy * axes[4] + dz * axes[5]) <= limit * height;
	}
}
