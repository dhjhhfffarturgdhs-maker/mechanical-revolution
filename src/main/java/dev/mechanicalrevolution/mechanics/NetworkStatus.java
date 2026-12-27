package dev.mechanicalrevolution.mechanics;

/** What a mechanical network is doing, in the order a player should worry about it. */
public enum NetworkStatus {
	/** Nothing drives the network and it stands still. */
	IDLE,
	/** Turning at a steady speed. */
	RUNNING,
	/** Speeding up. */
	ACCELERATING,
	/** Slowing down because the drive is gone or weaker than before. */
	COASTING,
	/** The machines need more torque than the sources can deliver, so the speed is collapsing. */
	OVERLOADED,
	/** A source is pushing but cannot turn the network at all. */
	STALLED,
	/** The overload protection has disengaged the sources for a while. */
	TRIPPED,
	/** Gears demand two different speeds from the same part, so nothing can turn. */
	JAMMED;

	/** Whether the player has to change something before the network can work again. */
	public boolean isFault() {
		return this == OVERLOADED || this == STALLED || this == TRIPPED || this == JAMMED;
	}
}
