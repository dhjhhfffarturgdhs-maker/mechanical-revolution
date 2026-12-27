package dev.mechanicalrevolution.mechanics;

/** Something that consumes mechanical power: a press, a pump, a generator, a brake. */
@FunctionalInterface
public interface MechanicalLoad {
	/**
	 * Torque in N·m that resists the motion.
	 *
	 * <p>The value at zero speed is the torque needed to break the machine away from standstill. It must not
	 * be negative and must not decrease as the speed grows.
	 *
	 * @param speed unsigned speed of the machine's own shaft in rad/s
	 */
	double resistance(double speed);
}
