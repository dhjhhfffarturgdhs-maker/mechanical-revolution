package dev.mechanicalrevolution.camera;

import dev.mechanicalrevolution.physics.Rotation;
import dev.mechanicalrevolution.physics.Vector3;

/** A train, an aircraft or a lift: blocks with a grid of their own that moves through the world. */
public final class Structure implements Guest {
	/** Blocks of a structure. */
	public interface Grid {
		/** The body at a place of the structure, or null. */
		Body body(int x, int y, int z);
	}

	private final Grid grid;
	private final int[] low;
	private final int[] high;
	private final Vector3 pivot;
	private final Vector3 position;
	private final Rotation rotation;
	private final double radius;
	private final int light;

	/**
	 * @param low      lowest coordinates of all blocks
	 * @param high     highest coordinates of all blocks
	 * @param pivot    point of the structure that lies at the position
	 * @param rotation turns the structure around its pivot
	 */
	public Structure(Grid grid, int[] low, int[] high, Vector3 pivot, Vector3 position, Rotation rotation, int light) {
		this.grid = grid;
		this.low = low.clone();
		this.high = high.clone();
		this.pivot = pivot;
		this.position = position;
		this.rotation = rotation;
		double far = 0;

		for (int corner = 0; corner < 8; corner++) {
			double x = ((corner & 1) == 0 ? low[0] : high[0] + 1) - pivot.x();
			double y = ((corner & 2) == 0 ? low[1] : high[1] + 1) - pivot.y();
			double z = ((corner & 4) == 0 ? low[2] : high[2] + 1) - pivot.z();
			far = Math.max(far, Math.sqrt(x * x + y * y + z * z));
		}

		radius = far;
		this.light = light;
	}

	@Override
	public boolean meet(double ox, double oy, double oz, double dx, double dy, double dz, double limit, Meeting meeting) {
		double wx = ox - position.x();
		double wy = oy - position.y();
		double wz = oz - position.z();
		double along = -(wx * dx + wy * dy + wz * dz);

		if (along < -radius || along - radius > limit || wx * wx + wy * wy + wz * wz - along * along > radius * radius) {
			return false;
		}

		Vector3 start = rotation.toBody(new Vector3(wx, wy, wz)).plus(pivot);
		Vector3 way = rotation.toBody(new Vector3(dx, dy, dz));
		double[] from = {start.x(), start.y(), start.z()};
		double[] step = {way.x(), way.y(), way.z()};
		double enter = 0;
		double leave = limit;

		for (int axis = 0; axis < 3; axis++) {
			if (Math.abs(step[axis]) < 1.0e-9) {
				if (from[axis] < low[axis] || from[axis] > high[axis] + 1) {
					return false;
				}
			} else {
				double first = (low[axis] - from[axis]) / step[axis];
				double second = (high[axis] + 1 - from[axis]) / step[axis];
				enter = Math.max(enter, Math.min(first, second));
				leave = Math.min(leave, Math.max(first, second));
			}
		}

		return enter < leave && walk(from, step, enter, leave, meeting);
	}

	/** Goes through the blocks of the structure. */
	private boolean walk(double[] from, double[] step, double enter, double leave, Meeting meeting) {
		int[] cell = new int[3];
		double[] next = new double[3];
		double[] per = new double[3];

		for (int axis = 0; axis < 3; axis++) {
			cell[axis] = Math.clamp((int) Math.floor(from[axis] + (enter + 1.0e-7) * step[axis]), low[axis], high[axis]);
			per[axis] = Math.abs(step[axis]) < 1.0e-9 ? Double.MAX_VALUE : Math.abs(1 / step[axis]);
			next[axis] = per[axis] == Double.MAX_VALUE ? Double.MAX_VALUE : (cell[axis] + (step[axis] > 0 ? 1 : 0) - from[axis]) / step[axis];
		}

		double entered = enter;

		while (entered < leave) {
			int axis = next[0] < next[1] ? next[0] < next[2] ? 0 : 2 : next[1] < next[2] ? 1 : 2;
			Body body = grid.body(cell[0], cell[1], cell[2]);

			if (body != null && meetBody(body, cell, from, step, entered, Math.min(next[axis], leave), meeting)) {
				return true;
			}

			entered = next[axis];
			next[axis] += per[axis];
			cell[axis] += step[axis] > 0 ? 1 : -1;

			if (cell[axis] < low[axis] || cell[axis] > high[axis]) {
				return false;
			}
		}

		return false;
	}

	private static boolean meetBody(Body body, int[] cell, double[] from, double[] step, double entered, double leaves, Meeting meeting) {
		double x = from[0] - cell[0];
		double y = from[1] - cell[1];
		double z = from[2] - cell[2];

		if (!body.isCube()) {
			return Figure.nearest(body.faces(), x, y, z, step[0], step[1], step[2], entered - 1.0e-6, leaves + 1.0e-6, meeting);
		}

		for (int side = 0; side < 6; side++) {
			if (Figure.nearest(body.side(side), x, y, z, step[0], step[1], step[2], entered - 1.0e-6, leaves + 1.0e-6, meeting)) {
				return true;
			}
		}

		return false;
	}

	@Override
	public int light() {
		return light;
	}
}
