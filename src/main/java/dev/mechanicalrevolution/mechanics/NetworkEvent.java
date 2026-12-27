package dev.mechanicalrevolution.mechanics;

/** Things a network reports to the game so that it can play sounds, spawn particles or break blocks. */
public sealed interface NetworkEvent {
	/** The network the event happened in. */
	int networkId();

	/** The overload protection disengaged the sources. */
	record Tripped(int networkId, double stress) implements NetworkEvent {
	}

	/** The overload protection engaged the sources again. */
	record Rearmed(int networkId) implements NetworkEvent {
	}

	/** Two gear paths demand different speeds from the same part. */
	record Jammed(int networkId, long firstNode, long secondNode) implements NetworkEvent {
	}

	/** A part wore out from carrying too much torque or turning too fast. */
	record PartFailed(int networkId, long node, FailureCause cause) implements NetworkEvent {
	}

	/** Why a part failed. */
	enum FailureCause {
		TORQUE,
		SPEED
	}
}
