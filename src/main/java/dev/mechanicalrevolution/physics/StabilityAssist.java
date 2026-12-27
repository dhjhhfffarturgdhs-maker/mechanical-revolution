package dev.mechanicalrevolution.physics;

/**
 * Turns the pilot's wishes into control deflections.
 *
 * <p>It has no powers of its own: everything it does goes through the same control surfaces the pilot has. An
 * aircraft without a tail, or one that is too slow for its rudders to bite, cannot be saved by it.
 */
final class StabilityAssist {
	private static final double MAX_ROLL_RATE = 1.3;
	private static final double MAX_PITCH_RATE = 0.7;
	private static final double DEADBAND = 0.05;
	private static final double SAFE_ANGLE_OF_ATTACK = Math.toRadians(12);
	private static final double MAX_ROTOR_ATTITUDE = Math.toRadians(22);

	private double heldPitch;
	private boolean holdingPitch;
	private double pitchTrim;
	private double yawTrim;
	private double rollTrim;
	private double hoverPitch;
	private double hoverRoll;
	private double leanForward;
	private double leanSideways;

	/** Deflections from -1 to 1 in the pilot's sense: nose up, nose right, right wing down. */
	record Output(double pitch, double yaw, double roll) {
	}

	/** Stick position that balances a helicopter as long as nothing else disturbs it. */
	void setHoverTrim(double pitch, double roll) {
		hoverPitch = pitch;
		hoverRoll = roll;
	}

	/** Forgets everything learned, for example after a landing. */
	void reset() {
		holdingPitch = false;
		pitchTrim = 0.0;
		yawTrim = 0.0;
		rollTrim = 0.0;
		leanForward = 0.0;
		leanSideways = 0.0;
	}

	Output direct(FlightControls controls) {
		reset();
		return new Output(controls.pitch(), controls.yaw(), controls.roll());
	}

	/**
	 * @param airflow velocity through the air in vehicle space
	 */
	Output fixedWing(FlightControls controls, Rotation rotation, Vector3 rate, Vector3 airflow, boolean onGround,
			double dt) {
		double airspeed = airflow.length();
		// Control surfaces bite harder at speed, so smaller deflections are enough.
		double authority = Math.clamp(400.0 / Math.max(airspeed * airspeed, 1.0), 0.12, 2.0);
		double pitch = rotation.pitch();
		double roll = rotation.roll();
		double pitchRate = -rate.x();
		double yawRate = -rate.y();
		double rollRate = rate.z();

		double wantedRollRate;

		if (Math.abs(controls.roll()) > DEADBAND) {
			wantedRollRate = controls.roll() * MAX_ROLL_RATE;
		} else {
			wantedRollRate = Math.clamp(-1.2 * roll, -0.8, 0.8);
		}

		double rollError = wantedRollRate - rollRate;

		// Learns the small deflection that cancels the twist of the propeller.
		if (onGround) {
			rollTrim *= Math.exp(-dt);
		} else if (Math.abs(roll) < 0.35 && Math.abs(controls.roll()) <= DEADBAND) {
			rollTrim = Math.clamp(rollTrim + rollError * 0.5 * authority * dt, -0.3, 0.3);
		}

		double rollOut = Math.clamp(rollTrim + rollError * 0.9 * authority, -1.0, 1.0);

		double wantedPitchRate;

		if (Math.abs(controls.pitch()) > DEADBAND || onGround) {
			wantedPitchRate = controls.pitch() * MAX_PITCH_RATE;
			holdingPitch = false;
		} else {
			if (!holdingPitch) {
				heldPitch = Math.clamp(pitch, -1.2, 1.2);
				holdingPitch = true;
			}

			wantedPitchRate = Math.clamp(1.6 * (heldPitch - pitch), -0.5, 0.5);

			if (Math.abs(roll) < 1.2) {
				// In a banked turn the nose has to be pulled around the corner.
				wantedPitchRate += Atmosphere.GRAVITY / Math.max(airspeed, 8.0) * Math.sin(roll) * Math.tan(roll);
			}
		}

		double angleOfAttack = Math.atan2(-airflow.y(), airflow.z());

		if (airspeed > 5.0 && airflow.z() > 0.0 && !onGround) {
			double excess = Math.abs(angleOfAttack) - SAFE_ANGLE_OF_ATTACK;

			if (excess > 0.0) {
				wantedPitchRate -= Math.signum(angleOfAttack) * excess * 6.0;
				heldPitch = pitch;
			}
		}

		double pitchError = wantedPitchRate - pitchRate;

		if (onGround) {
			pitchTrim *= Math.exp(-dt);
		} else {
			pitchTrim = Math.clamp(pitchTrim + pitchError * 1.5 * authority * dt, -0.8, 0.8);
		}

		double pitchOut = Math.clamp(pitchTrim + pitchError * 1.4 * authority, -1.0, 1.0);

		// Keep the nose pointing into the airflow; the pilot can still ask for a slip.
		double sideslip = airspeed > 3.0 ? Math.atan2(-airflow.x(), airflow.z()) : 0.0;
		double yawOut = controls.yaw() + (0.9 * sideslip - 0.5 * yawRate) * authority;
		return new Output(pitchOut, Math.clamp(yawOut, -1.0, 1.0), rollOut);
	}

	/**
	 * Helicopters: the stick sets the attitude. Letting go brings the machine to a hover.
	 *
	 * @param velocity velocity over the ground in world space
	 */
	Output rotorcraft(FlightControls controls, Rotation rotation, Vector3 rate, Vector3 velocity, boolean onGround,
			double dt) {
		Rotation heading = Rotation.fromFlightAngles(rotation.yaw(), 0, 0);
		Vector3 drift = heading.toBody(velocity);

		// A tilted disc pulls sideways. The machine learns how far it has to lean to stay in one place.
		if (Math.abs(controls.pitch()) <= DEADBAND && Math.abs(drift.z()) < 8.0) {
			leanForward = Math.clamp(leanForward + 0.012 * drift.z() * dt, -0.3, 0.3);
		}

		if (Math.abs(controls.roll()) <= DEADBAND && Math.abs(drift.x()) < 8.0) {
			leanSideways = Math.clamp(leanSideways + 0.012 * drift.x() * dt, -0.3, 0.3);
		}

		double wantedPitch = leanForward + attitude(controls.pitch(), drift.z());
		double wantedRoll = leanSideways + attitude(controls.roll(), drift.x());
		double pitchError = wantedPitch - rotation.pitch();
		double rollError = wantedRoll - rotation.roll();
		double yawError = controls.yaw() * 1.2 + rate.y();

		if (onGround) {
			reset();
		} else {
			// The balance point is never exactly under the rotor, so the disc has to be tilted a little all the time.
			pitchTrim = Math.clamp(pitchTrim + 0.9 * pitchError * dt, -0.6, 0.6);
			rollTrim = Math.clamp(rollTrim + 0.9 * rollError * dt, -0.6, 0.6);
			yawTrim = Math.clamp(yawTrim + 1.2 * yawError * dt, -1.0, 1.0);
		}

		double pitchOut = hoverPitch + pitchTrim + 2.2 * pitchError + 0.7 * rate.x();
		double rollOut = hoverRoll + rollTrim + 2.2 * rollError - 0.7 * rate.z();
		double yawOut = yawTrim + 0.8 * yawError;
		return new Output(Math.clamp(pitchOut, -1.0, 1.0), Math.clamp(yawOut, -1.0, 1.0), Math.clamp(rollOut, -1.0, 1.0));
	}

	/** Leans the way the pilot wants, or against the drift when the stick is centred. */
	private static double attitude(double stick, double drift) {
		if (Math.abs(stick) > DEADBAND) {
			return stick * MAX_ROTOR_ATTITUDE;
		}

		return Math.clamp(0.05 * drift, -0.5 * MAX_ROTOR_ATTITUDE, 0.5 * MAX_ROTOR_ATTITUDE);
	}
}
