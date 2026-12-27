package dev.mechanicalrevolution.mechanics;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import org.jetbrains.annotations.Nullable;

/**
 * All mechanical parts of one world and the networks they form.
 *
 * <p>This class knows nothing about Minecraft: parts are identified by plain numbers and describe their
 * connections with {@link MechanicalPort}s. The game layer adds a part when a block is loaded, removes it when
 * the block is gone, and calls {@link #tick} once per server tick.
 *
 * <p>Networks are only searched again where something changed. A factory that merely runs costs one small
 * calculation per network and tick, regardless of how many shafts it contains.
 */
public final class MechanicalGraph {
	private static final double FACTOR_TOLERANCE = 1.0e-6;

	private final Long2ObjectOpenHashMap<MechanicalNode> nodes = new Long2ObjectOpenHashMap<>();
	private final List<MechanicalNetwork> networks = new ArrayList<>();
	private final LongLinkedOpenHashSet dirty = new LongLinkedOpenHashSet();
	private final List<MechanicalNetwork> rebuilt = new ArrayList<>();
	private NetworkSettings settings;
	private int nextNetworkId = 1;

	public MechanicalGraph() {
		this(NetworkSettings.DEFAULT);
	}

	public MechanicalGraph(NetworkSettings settings) {
		this.settings = Objects.requireNonNull(settings, "settings");
	}

	public void setSettings(NetworkSettings settings) {
		this.settings = Objects.requireNonNull(settings, "settings");
	}

	/**
	 * Adds a part or replaces everything about an existing one except its speed and wear.
	 *
	 * @param ports  the neighbours this part could connect to; ports without a matching partner are ignored
	 * @param source what drives the part, or null
	 * @param load   what the part has to work against besides friction, or null
	 */
	public MechanicalNode put(long id, MechanicalSpec spec, Collection<MechanicalPort> ports,
			@Nullable TorqueSource source, @Nullable MechanicalLoad load) {
		Objects.requireNonNull(spec, "spec");
		MechanicalNode node = nodes.get(id);

		if (node == null) {
			node = new MechanicalNode(id, spec);
			nodes.put(id, node);
		} else {
			invalidate(node);
		}

		node.spec = spec;
		node.ports = ports.toArray(MechanicalPort[]::new);
		node.source = source;
		node.load = load;
		dirty.add(id);
		return node;
	}

	/** Changes the connections of a part, for example when a clutch engages. */
	public void setPorts(long id, Collection<MechanicalPort> ports) {
		MechanicalNode node = nodes.get(id);

		if (node != null) {
			invalidate(node);
			node.ports = ports.toArray(MechanicalPort[]::new);
			dirty.add(id);
		}
	}

	/** Sets the speed of a part that was just loaded from a save file. Has no effect once it is in a network. */
	public void restoreSpeed(long id, double omega) {
		MechanicalNode node = nodes.get(id);

		if (node != null && node.network == null) {
			node.looseOmega = omega;
		}
	}

	/**
	 * Slows down everything on one side of a part at once, as strong brake pads would do. Does nothing when that side is slower
	 * already, so it never creates energy. Takes effect when it is called between a change of the part and the next tick.
	 *
	 * @param id     the part whose speed is given
	 * @param except neighbour on the side that keeps its speed
	 * @param omega  new speed of the part in rad/s
	 */
	public void brake(long id, long except, double omega) {
		MechanicalNode start = nodes.get(id);

		if (start == null || start.network != null || Math.abs(omega) >= Math.abs(start.looseOmega)) {
			return;
		}

		List<MechanicalNode> open = new ArrayList<>(List.of(start));
		LongLinkedOpenHashSet seen = new LongLinkedOpenHashSet();
		seen.add(id);
		seen.add(except);
		start.looseOmega = omega;

		for (int index = 0; index < open.size(); index++) {
			MechanicalNode node = open.get(index);

			for (MechanicalPort port : node.ports) {
				MechanicalNode other = nodes.get(port.target());

				if (other == null || seen.contains(other.id())) {
					continue;
				}

				for (MechanicalPort reply : other.ports) {
					if (reply.target() == node.id() && reply.fits(port) && seen.add(other.id())) {
						invalidate(other);
						other.looseOmega = node.looseOmega * port.coupling().sign() * port.gain() / reply.gain();
						open.add(other);
					}
				}
			}
		}
	}

	public void remove(long id) {
		MechanicalNode node = nodes.get(id);

		if (node != null) {
			invalidate(node);
			nodes.remove(id);
			dirty.remove(id);
		}
	}

	public @Nullable MechanicalNode node(long id) {
		return nodes.get(id);
	}

	public int nodeCount() {
		return nodes.size();
	}

	/** Networks as of the last tick. */
	public List<MechanicalNetwork> networks() {
		return Collections.unmodifiableList(networks);
	}

	/** Networks that were built during the last tick, so that players can be told about the new structure. */
	public List<MechanicalNetwork> rebuiltNetworks() {
		return Collections.unmodifiableList(rebuilt);
	}

	/**
	 * Applies structural changes and advances every network.
	 *
	 * @param dt time step in seconds
	 * @return what happened, in order
	 */
	public List<NetworkEvent> tick(double dt) {
		List<NetworkEvent> events = new ArrayList<>();
		rebuilt.clear();

		while (!dirty.isEmpty()) {
			MechanicalNode start = nodes.get(dirty.removeFirstLong());

			if (start != null && start.network == null) {
				build(start, events);
			}
		}

		for (MechanicalNetwork network : networks) {
			network.step(dt, settings, events);
		}

		return events;
	}

	/** Collects everything connected to a part and works out the gear ratios on the way. */
	private void build(MechanicalNode start, List<NetworkEvent> events) {
		List<MechanicalNode> members = new ArrayList<>();
		// Parts already collected carry their future index; everything else has to be told apart from them.
		var indices = new Long2ObjectOpenHashMap<Integer>();
		NetworkEvent.Jammed jam = null;
		int networkId = nextNetworkId++;

		start.factor = 1.0;
		start.parentIndex = -1;
		members.add(start);
		indices.put(start.id(), Integer.valueOf(0));

		for (int index = 0; index < members.size(); index++) {
			MechanicalNode node = members.get(index);

			for (MechanicalPort port : node.ports) {
				MechanicalNode other = nodes.get(port.target());

				if (other == null || other == node) {
					continue;
				}

				for (MechanicalPort reply : other.ports) {
					if (reply.target() != node.id() || !reply.fits(port)) {
						continue;
					}

					double factor = node.factor * port.coupling().sign() * port.gain() / reply.gain();

					if (!indices.containsKey(other.id())) {
						// Absorb the neighbour's network. Its members are all reachable from here.
						invalidate(other);
						other.factor = factor;
						other.parentIndex = index;
						indices.put(other.id(), Integer.valueOf(members.size()));
						members.add(other);
					} else if (jam == null && !sameSpeed(other.factor, factor)) {
						jam = new NetworkEvent.Jammed(networkId, node.id(), other.id());
					}
				}
			}
		}

		MechanicalNetwork network = new MechanicalNetwork(networkId, members.toArray(MechanicalNode[]::new), jam != null);

		for (MechanicalNode node : members) {
			node.network = network;
		}

		network.listIndex = networks.size();
		networks.add(network);
		rebuilt.add(network);

		if (jam != null) {
			events.add(jam);
		}
	}

	private static boolean sameSpeed(double first, double second) {
		return Math.abs(first - second) <= FACTOR_TOLERANCE * Math.max(Math.abs(first), Math.abs(second));
	}

	/** Takes a part's network apart and schedules everything that was in it for a new search. */
	private void invalidate(MechanicalNode node) {
		MechanicalNetwork network = node.network;

		if (network != null) {
			for (MechanicalNode member : network.nodeArray()) {
				dirty.add(member.id());
			}

			dissolve(network);
		}
	}

	private void dissolve(MechanicalNetwork network) {
		network.dissolve();
		int last = networks.size() - 1;
		MechanicalNetwork moved = networks.get(last);
		networks.set(network.listIndex, moved);
		moved.listIndex = network.listIndex;
		networks.remove(last);
		network.listIndex = -1;
	}
}
