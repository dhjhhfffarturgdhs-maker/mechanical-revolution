package dev.mechanicalrevolution.physics;

/** Something an engine turns: a propeller or a helicopter rotor. */
interface DrivenRotor {
	/** Torque in N·m needed to keep turning at a speed in the airflow of the current step. */
	double resistingTorque(double omega);

	/** Moment of inertia around the own axle in kg·m². */
	double inertia();

	/** Own speed divided by engine speed. */
	double gearRatio();

	void setOmega(double omega);
}
