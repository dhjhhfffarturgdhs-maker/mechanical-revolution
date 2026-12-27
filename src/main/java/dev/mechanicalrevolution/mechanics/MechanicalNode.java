package dev.mechanicalrevolution.mechanics;

import java.util.List;

import org.jetbrains.annotations.Nullable;

/** One part inside a {@link MechanicalGraph}. Created and updated through the graph. */
public final class MechanicalNode {
	private static final MechanicalPort[] NO_PORTS = {};

	private final long id;

	MechanicalSpec spec;
	MechanicalPort[] ports = NO_PORTS;
	@Nullable TorqueSource source;
	@Nullable MechanicalLoad load;

	/** Null only between a structural change and the next tick. */
	@Nullable MechanicalNetwork network;
	/** Own speed divided by the speed of the network's reference part. */
	double factor = 1.0;
	/** Index of the part this one was reached from, or -1 for the reference part. Always smaller than the own index. */
	int parentIndex = -1;
	/** Speed carried over while the part is between networks, so that changes never reset a spinning machine. */
	double looseOmega;
	double transmittedTorque;
	double wear;

	MechanicalNode(long id, MechanicalSpec spec) {
		this.id = id;
		this.spec = spec;
	}

	public long id() {
		return id;
	}

	public MechanicalSpec spec() {
		return spec;
	}

	public List<MechanicalPort> ports() {
		return List.of(ports);
	}

	/** Signed speed of this part in rad/s. */
	public double omega() {
		return network == null ? looseOmega : network.omega() * factor;
	}

	/** Signed speed of this part in revolutions per minute. */
	public double rpm() {
		return RotationUnits.radPerSecondToRpm(omega());
	}

	/** Own speed divided by the speed of the network's reference part. Negative when it turns the other way. */
	public double factor() {
		return factor;
	}

	/** Torque in N·m passing through this part, measured on its own axle. Refreshed a few times per second. */
	public double transmittedTorque() {
		return transmittedTorque;
	}

	/** Transmitted torque divided by what the part is rated for. Above {@code 1} the part wears out. */
	public double torqueLoad() {
		return transmittedTorque / spec.maxTorque();
	}

	/** Speed divided by what the part is rated for. Above {@code 1} the part wears out. */
	public double speedLoad() {
		return Math.abs(omega()) / spec.maxRadPerSecond();
	}

	/** Accumulated wear from {@code 0} (new) to {@code 1} (broken). */
	public double wear() {
		return wear;
	}

	/** Restores wear from a save file. */
	public void setWear(double wear) {
		this.wear = Math.clamp(wear, 0.0, 1.0);
	}

	/** The network this part belongs to, or null between a structural change and the next tick. */
	public @Nullable MechanicalNetwork network() {
		return network;
	}

	/** Leaves the current network but keeps turning at the same speed until the next one is built. */
	void detach() {
		looseOmega = omega();
		network = null;
		parentIndex = -1;
	}
}
