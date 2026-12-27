package dev.mechanicalrevolution.mechanics;

import java.util.Arrays;
import java.util.List;

import org.jetbrains.annotations.Nullable;

/**
 * A set of parts that are geared together and therefore share a single degree of freedom.
 *
 * <p>Every part's speed is a fixed multiple of the reference speed, so the whole network obeys one equation
 * of motion no matter how many parts it has:
 *
 * <pre>inertia · acceleration = drive(speed) − resistance(speed)</pre>
 *
 * <p>Torques and inertias are converted to the reference part once, when the network is built. A tick then
 * only has to look at the sources and the loads, never at the hundreds of shafts between them.
 *
 * <p>The equation is integrated with the backward Euler method. Its solution is found inside a bracket that
 * is known in advance, so the result stays stable for any combination of tiny shafts and huge engines.
 */
public final class MechanicalNetwork {
	/** How often torque flow and wear are evaluated. They need a pass over all parts, so not every tick. */
	static final int ANALYSIS_INTERVAL = 10;

	private static final int MAX_SOLVER_STEPS = 64;
	private static final double STEADY_TOLERANCE = 1.0e-4;
	private static final double WEAR_RECOVERY_PER_SECOND = 0.01;

	private final int id;
	private final MechanicalNode[] nodes;
	private final MechanicalNode[] sources;
	private final MechanicalNode[] loads;
	private final double inertia;
	private final double friction;
	private final double viscousDrag;
	private final boolean jammed;

	private double omega;
	private double acceleration;
	private double capacity;
	private double demand;
	private double power;
	private NetworkStatus status = NetworkStatus.IDLE;
	private int overloadTicks;
	private int cooldownTicks;
	private int ticksUntilAnalysis;

	/** Position in the graph's list, kept here so that removal is instant. */
	int listIndex = -1;

	MechanicalNetwork(int id, MechanicalNode[] nodes, boolean jammed) {
		this.id = id;
		this.nodes = nodes;
		this.jammed = jammed;

		double totalInertia = 0.0;
		double totalFriction = 0.0;
		double totalViscousDrag = 0.0;
		double momentum = 0.0;

		for (MechanicalNode node : nodes) {
			double factor = node.factor;
			totalInertia += node.spec.inertia() * factor * factor;
			totalFriction += node.spec.frictionTorque() * Math.abs(factor);
			totalViscousDrag += node.spec.viscousDrag() * factor * factor;
			momentum += node.spec.inertia() * factor * node.looseOmega;
		}

		this.inertia = totalInertia;
		this.friction = totalFriction;
		this.viscousDrag = totalViscousDrag;
		this.sources = Arrays.stream(nodes).filter(node -> node.source != null).toArray(MechanicalNode[]::new);
		this.loads = Arrays.stream(nodes).filter(node -> node.load != null).toArray(MechanicalNode[]::new);
		// Engaging a clutch is an inelastic collision: angular momentum survives, some energy turns into heat.
		this.omega = jammed ? 0.0 : momentum / totalInertia;
		this.status = jammed ? NetworkStatus.JAMMED : NetworkStatus.IDLE;
		// Spread the analysis of different networks over different ticks.
		this.ticksUntilAnalysis = id % ANALYSIS_INTERVAL;
	}

	public int id() {
		return id;
	}

	/** Signed speed of the reference part in rad/s. */
	public double omega() {
		return omega;
	}

	/** Change of {@link #omega()} during the last tick, in rad/s². */
	public double acceleration() {
		return acceleration;
	}

	public NetworkStatus status() {
		return status;
	}

	public int size() {
		return nodes.length;
	}

	/** Position in the list of networks, or -1 once this network has been replaced. */
	public int listIndex() {
		return listIndex;
	}

	/** All parts of the network. The first one is the reference part. */
	public List<MechanicalNode> nodes() {
		return List.of(nodes);
	}

	public NetworkSnapshot snapshot() {
		return new NetworkSnapshot(id, omega, capacity, demand, power, inertia, nodes.length, status);
	}

	/** Direct access for the graph, without copying. */
	MechanicalNode[] nodeArray() {
		return nodes;
	}

	void step(double dt, NetworkSettings settings, List<NetworkEvent> events) {
		if (jammed) {
			return;
		}

		if (omega == 0.0 && sources.length == 0) {
			// Nothing can happen here until the structure changes.
			acceleration = 0.0;
			capacity = 0.0;
			demand = 0.0;
			power = 0.0;
			status = NetworkStatus.IDLE;
			return;
		}

		if (cooldownTicks > 0 && --cooldownTicks == 0) {
			events.add(new NetworkEvent.Rearmed(id));
		}

		boolean engaged = cooldownTicks == 0;
		double before = omega;
		omega = solveSpeed(before, dt, engaged);
		acceleration = (omega - before) / dt;

		updateReadings(engaged);
		updateStatus(before, engaged, settings);
		updateProtection(settings, events);

		if (--ticksUntilAnalysis <= 0) {
			ticksUntilAnalysis = ANALYSIS_INTERVAL;
			analyseParts(ANALYSIS_INTERVAL * dt, engaged, settings, events);
		}
	}

	/**
	 * Finds the speed at the end of the tick.
	 *
	 * <p>With {@code u} as the speed in the direction of motion, the equation to solve is
	 * {@code g(u) = inertia · u / dt − push(u) + resistance(u) = 0}. Because sources never push harder at higher
	 * speed and loads never resist less, {@code g} only ever rises, and it rises at least as fast as
	 * {@code inertia / dt}. That gives an upper bound for the solution straight away.
	 */
	private double solveSpeed(double start, double dt, boolean engaged) {
		double inertiaPerSecond = inertia / dt;
		double push = inertiaPerSecond * start + (engaged ? driveTorque(0.0) : 0.0);
		double breakaway = resistingTorque(0.0);

		if (Math.abs(push) <= breakaway) {
			// Static friction holds the network, or brings it to rest within this tick.
			return 0.0;
		}

		double direction = Math.signum(push);
		double carried = inertiaPerSecond * start * direction;
		double low = 0.0;
		double lowValue = breakaway - Math.abs(push);
		double high = -lowValue / inertiaPerSecond;
		double highValue = residual(high, direction, carried, inertiaPerSecond, engaged);
		double tolerance = 1.0e-10 * (1.0 + high);
		int lastSide = 0;

		// Regula falsi with the Illinois modification: as safe as bisection, but usually done in a few steps.
		for (int step = 0; step < MAX_SOLVER_STEPS && high - low > tolerance && highValue > 0.0; step++) {
			double middle = high - highValue * (high - low) / (highValue - lowValue);

			if (!(middle > low && middle < high)) {
				middle = 0.5 * (low + high);
			}

			double value = residual(middle, direction, carried, inertiaPerSecond, engaged);

			if (value == 0.0) {
				return direction * middle;
			} else if (value > 0.0) {
				high = middle;
				highValue = value;

				if (lastSide == 1) {
					lowValue *= 0.5;
				}

				lastSide = 1;
			} else {
				low = middle;
				lowValue = value;

				if (lastSide == -1) {
					highValue *= 0.5;
				}

				lastSide = -1;
			}
		}

		return direction * high;
	}

	private double residual(double speed, double direction, double carried, double inertiaPerSecond, boolean engaged) {
		double push = engaged ? direction * driveTorque(direction * speed) : 0.0;
		return inertiaPerSecond * speed - carried - push + resistingTorque(speed);
	}

	/** Signed torque of all sources, converted to the reference part. */
	private double driveTorque(double atOmega) {
		double total = 0.0;

		for (MechanicalNode node : sources) {
			total += node.factor * node.source.torque(node.factor * atOmega);
		}

		return total;
	}

	/** Magnitude of friction and machine loads, converted to the reference part. */
	private double resistingTorque(double atSpeed) {
		double total = friction + viscousDrag * atSpeed;

		for (MechanicalNode node : loads) {
			double ratio = Math.abs(node.factor);
			total += ratio * node.load.resistance(ratio * atSpeed);
		}

		return total;
	}

	private void updateReadings(boolean engaged) {
		double prevailing = Math.signum(omega != 0.0 ? omega : driveTorque(0.0));
		double available = 0.0;
		double opposing = 0.0;
		double delivered = 0.0;

		if (engaged) {
			for (MechanicalNode node : sources) {
				TorqueSource source = node.source;
				double torque = node.factor * source.torque(node.factor * omega);
				delivered += torque;

				if (Math.signum(source.direction() * node.factor) == prevailing) {
					available += source.maxTorque() * Math.abs(node.factor);
				} else {
					// Two engines working against each other: the weaker one is just another load.
					opposing += Math.abs(torque);
				}
			}
		}

		capacity = available;
		demand = resistingTorque(Math.abs(omega)) + opposing;
		power = Math.max(0.0, delivered * omega);
	}

	private void updateStatus(double before, boolean engaged, NetworkSettings settings) {
		if (!engaged) {
			status = NetworkStatus.TRIPPED;
		} else if (omega == 0.0) {
			status = capacity > 0.0 ? NetworkStatus.STALLED : NetworkStatus.IDLE;
		} else if (capacity > 0.0 && demand > capacity * settings.stressLimit() * (1.0 + 1.0e-6)) {
			status = NetworkStatus.OVERLOADED;
		} else {
			double change = Math.abs(omega) - Math.abs(before);
			double threshold = STEADY_TOLERANCE * Math.max(1.0, Math.abs(omega));

			if (change > threshold) {
				status = NetworkStatus.ACCELERATING;
			} else if (change < -threshold) {
				status = NetworkStatus.COASTING;
			} else {
				status = NetworkStatus.RUNNING;
			}
		}
	}

	private void updateProtection(NetworkSettings settings, List<NetworkEvent> events) {
		if (status != NetworkStatus.OVERLOADED && status != NetworkStatus.STALLED) {
			overloadTicks = 0;
			return;
		}

		overloadTicks++;

		if (settings.protectionEnabled() && overloadTicks >= settings.overloadGraceTicks()) {
			events.add(new NetworkEvent.Tripped(id, capacity > 0.0 ? demand / capacity : 0.0));
			overloadTicks = 0;
			cooldownTicks = settings.tripCooldownTicks();
			status = NetworkStatus.TRIPPED;
		}
	}

	/**
	 * Works out how much torque passes through every part and wears down the one that is overloaded most.
	 *
	 * <p>Parts are stored in the order they were discovered, so each one comes after the part it hangs on.
	 * Walking backwards and adding up torques therefore yields the torque in every connection in one pass.
	 */
	private void analyseParts(double seconds, boolean engaged, NetworkSettings settings, List<NetworkEvent> events) {
		double[] flow = new double[nodes.length];
		double motion = Math.signum(omega);
		double resistanceShare = 1.0;

		if (omega == 0.0) {
			// Standing still, friction only pushes back as hard as it has to.
			double drive = engaged ? driveTorque(0.0) : 0.0;
			double breakaway = resistingTorque(0.0);
			motion = Math.signum(drive);
			resistanceShare = breakaway > 0.0 ? Math.abs(drive) / breakaway : 0.0;
		}

		for (int i = 0; i < nodes.length; i++) {
			MechanicalNode node = nodes[i];
			double ratio = Math.abs(node.factor);
			double speed = ratio * Math.abs(omega);
			double resistance = node.spec.frictionTorque() + node.spec.viscousDrag() * speed;
			double torque = -node.spec.inertia() * node.factor * node.factor * acceleration;

			if (node.load != null) {
				resistance += node.load.resistance(speed);
			}

			if (engaged && node.source != null) {
				torque += node.factor * node.source.torque(node.factor * omega);
			}

			flow[i] = torque - motion * resistanceShare * ratio * resistance;
			node.transmittedTorque = 0.0;
		}

		for (int i = nodes.length - 1; i > 0; i--) {
			MechanicalNode node = nodes[i];
			MechanicalNode parent = nodes[node.parentIndex];
			double torque = Math.abs(flow[i]);
			flow[node.parentIndex] += flow[i];
			node.transmittedTorque = Math.max(node.transmittedTorque, torque / Math.abs(node.factor));
			parent.transmittedTorque = Math.max(parent.transmittedTorque, torque / Math.abs(parent.factor));
		}

		if (settings.wearEnabled()) {
			wearWorstPart(seconds, settings, events);
		}
	}

	/** Only the weakest part suffers. Once it breaks, the rest of the machine is relieved. */
	private void wearWorstPart(double seconds, NetworkSettings settings, List<NetworkEvent> events) {
		MechanicalNode worst = null;
		double worstLoad = 1.0;

		for (MechanicalNode node : nodes) {
			double load = Math.max(node.torqueLoad(), node.speedLoad());

			if (load > worstLoad) {
				worst = node;
				worstLoad = load;
			}

			if (node.wear > 0.0 && load <= 1.0) {
				node.wear = Math.max(0.0, node.wear - WEAR_RECOVERY_PER_SECOND * seconds);
			}
		}

		if (worst == null) {
			return;
		}

		worst.wear += seconds * (worstLoad - 1.0) / settings.wearSecondsAtDouble();

		if (worst.wear >= 1.0) {
			worst.wear = 1.0;
			NetworkEvent.FailureCause cause = worst.torqueLoad() >= worst.speedLoad()
					? NetworkEvent.FailureCause.TORQUE
					: NetworkEvent.FailureCause.SPEED;
			events.add(new NetworkEvent.PartFailed(id, worst.id(), cause));
		}
	}

	/** Lets every part continue on its own at its current speed. */
	void dissolve() {
		for (MechanicalNode node : nodes) {
			node.detach();
		}
	}
}
