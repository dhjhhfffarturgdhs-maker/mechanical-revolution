package dev.mechanicalrevolution.physics;

/**
 * Readings for the cockpit instruments.
 *
 * @param airspeed      speed through the air in m/s
 * @param altitude      height of the centre of mass in blocks
 * @param verticalSpeed climb rate in m/s
 * @param heading       compass heading in degrees, 0 is north, 90 is east
 * @param pitch         nose above the horizon in degrees
 * @param roll          bank angle in degrees, positive to the right
 * @param engineRpm     speed of the first engine
 * @param engineTemperature temperature of the hottest engine in °C
 * @param throttle      lever position from 0 to 1
 * @param fuel          remaining fuel from 0 to 1
 * @param condition     average condition of all parts from 0 to 1
 * @param loadFactor    vertical acceleration felt by the pilot in g
 * @param stalled       whether a wing has lost its lift
 * @param onGround      whether a wheel or the hull touches the ground
 */
public record FlightTelemetry(double airspeed, double altitude, double verticalSpeed, double heading, double pitch,
		double roll, double engineRpm, double engineTemperature, double throttle, double fuel, double condition,
		double loadFactor, boolean stalled, boolean onGround) {
}
