package dev.mechanicalrevolution.mechanics;

/**
 * Something that drives a mechanical network: a crank, a water wheel, an engine.
 *
 * <p>The values may change from tick to tick (a throttle moves, the wind drops), but within one tick the
 * torque must not increase when {@code omega} increases. Every real engine governor and every wheel in a
 * stream behaves this way, and the network solver relies on it to find the one stable speed.
 */
public interface TorqueSource {
	/**
	 * Torque in N·m applied to the source's own shaft.
	 *
	 * @param omega signed speed of that shaft in rad/s
	 * @return signed torque; positive pushes towards positive speeds
	 */
	double torque(double omega);

	/** Largest torque magnitude in N·m the source can currently deliver. Used to work out network stress. */
	double maxTorque();

	/** Direction the source pushes in: {@code +1}, {@code -1}, or {@code 0} while it is switched off. */
	int direction();
}
