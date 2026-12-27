package dev.mechanicalrevolution.camera;

import java.util.List;

/** A creature or a thing that stands somewhere and has turned around its vertical axis. */
public final class Figure implements Guest {
	private final Face[] faces;
	private final double x;
	private final double y;
	private final double z;
	private final double sine;
	private final double cosine;
	private final double middle;
	private final double radius;
	private final int light;
	private final boolean warm;

	/**
	 * @param faces  its shape, standing on the origin and looking south
	 * @param height its height in blocks
	 * @param reach  how far its shape reaches to the sides
	 * @param yaw    direction in degrees like that of players
	 * @param warm   whether it is alive
	 */
	public Figure(List<Face> faces, double height, double reach, double x, double y, double z, double yaw, int light, boolean warm) {
		this.faces = faces.toArray(Face[]::new);
		this.x = x;
		this.y = y;
		this.z = z;
		sine = Math.sin(Math.toRadians(yaw));
		cosine = Math.cos(Math.toRadians(yaw));
		middle = height / 2;
		radius = Math.sqrt(middle * middle + 2 * reach * reach);
		this.light = light;
		this.warm = warm;
	}

	@Override
	public boolean meet(double ox, double oy, double oz, double dx, double dy, double dz, double limit, Meeting meeting) {
		double wx = ox - x;
		double wy = oy - y;
		double wz = oz - z;
		double along = -(wx * dx + (wy - middle) * dy + wz * dz);
		double squared = wx * wx + (wy - middle) * (wy - middle) + wz * wz - along * along;

		if (along < -radius || along - radius > limit || squared > radius * radius) {
			return false;
		}

		// Turns the ray instead of the figure.
		double lx = wx * cosine + wz * sine;
		double lz = wz * cosine - wx * sine;
		double ldx = dx * cosine + dz * sine;
		double ldz = dz * cosine - dx * sine;
		return nearest(faces, lx, wy, lz, ldx, dy, ldz, 0, limit, meeting);
	}

	/** Finds the nearest face without a hole at the point where the ray meets it. */
	static boolean nearest(Face[] faces, double ox, double oy, double oz, double dx, double dy, double dz, double from, double limit, Meeting meeting) {
		boolean found = false;
		meeting.distance = limit;

		for (Face face : faces) {
			double distance = face.distance(ox, oy, oz, dx, dy, dz);

			// Of two faces in the same place the later one lies on top.
			if (distance > from && (distance < meeting.distance || found && distance <= meeting.distance + 1.0e-6)) {
				int color = face.color(ox + distance * dx, oy + distance * dy, oz + distance * dz);

				if (color >>> 24 > 0x20) {
					found = true;
					meeting.distance = distance;
					meeting.color = color;
					meeting.shade = face.shade();
					meeting.glow = face.glow();
				}
			}
		}

		return found;
	}

	@Override
	public int light() {
		return light;
	}

	@Override
	public boolean isWarm() {
		return warm;
	}
}
