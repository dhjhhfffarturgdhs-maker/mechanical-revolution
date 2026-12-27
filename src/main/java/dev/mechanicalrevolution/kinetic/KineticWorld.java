package dev.mechanicalrevolution.kinetic;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerWorldEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.config.ServerConfig;
import dev.mechanicalrevolution.mechanics.MechanicalGraph;
import dev.mechanicalrevolution.mechanics.MechanicalNetwork;
import dev.mechanicalrevolution.mechanics.MechanicalNode;
import dev.mechanicalrevolution.mechanics.NetworkEvent;
import dev.mechanicalrevolution.mechanics.NetworkSnapshot;
import dev.mechanicalrevolution.mechanics.NetworkStatus;
import dev.mechanicalrevolution.mechanics.RotationUnits;
import dev.mechanicalrevolution.network.KineticPayloads;
import dev.mechanicalrevolution.network.WorldEffects;
import dev.mechanicalrevolution.registry.ModSounds;

/**
 * Connects the kinetic blocks of one dimension with the rotation simulation and tells players about it.
 *
 * <p>Players are not sent the speed of every single shaft. They learn once which network a block belongs to and how fast it
 * turns compared with that network. After that, one small number per network is enough.
 */
public final class KineticWorld {
	private static final Map<ServerLevel, KineticWorld> WORLDS = new IdentityHashMap<>();
	private static final int SPEED_INTERVAL = 2;

	private final ServerLevel level;
	private final MechanicalGraph graph = new MechanicalGraph(ServerConfig.get().networkSettings());
	private final Long2ObjectOpenHashMap<KineticBlockEntity> blocks = new Long2ObjectOpenHashMap<>();
	private final Map<Integer, Sent> sent = new java.util.HashMap<>();
	private int ticks;

	/** What players know about a network. */
	private static final class Sent {
		private double omega;
		private double stress;
		private NetworkStatus status = NetworkStatus.IDLE;
	}

	private KineticWorld(ServerLevel level) {
		this.level = level;
	}

	public static KineticWorld get(ServerLevel level) {
		return WORLDS.computeIfAbsent(level, KineticWorld::new);
	}

	public static void initialize() {
		ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((blockEntity, level) -> {
			if (blockEntity instanceof KineticBlockEntity kinetic) {
				get(level).add(kinetic);
			}
		});
		ServerBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((blockEntity, level) -> {
			if (blockEntity instanceof KineticBlockEntity kinetic) {
				get(level).remove(kinetic);
			}
		});
		ServerTickEvents.END_WORLD_TICK.register(level -> {
			KineticWorld world = WORLDS.get(level);

			if (world != null) {
				world.tick();
			}
		});
		ServerWorldEvents.UNLOAD.register((server, level) -> WORLDS.remove(level));
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> welcome(handler.getPlayer()));
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, from, to) -> welcome(player));
	}

	private static void welcome(ServerPlayer player) {
		KineticWorld world = WORLDS.get(player.level());

		if (world != null) {
			List<KineticPayloads.Speed> speeds = new ArrayList<>();

			for (MechanicalNetwork network : world.graph.networks()) {
				speeds.add(speed(network));
			}

			ServerPlayNetworking.send(player, new KineticPayloads.Speeds(true, speeds));
		}
	}

	private static KineticPayloads.Speed speed(MechanicalNetwork network) {
		NetworkSnapshot snapshot = network.snapshot();
		return new KineticPayloads.Speed(network.id(), (float) snapshot.omega(), (float) snapshot.stress(), snapshot.status());
	}

	private void add(KineticBlockEntity block) {
		long id = block.getBlockPos().asLong();
		blocks.put(id, block);
		put(block);
		graph.restoreSpeed(id, block.savedOmega());
		graph.node(id).setWear(block.savedWear());
	}

	private void put(KineticBlockEntity block) {
		PortList ports = new PortList(block.getBlockPos());
		block.addPorts(ports);
		graph.put(block.getBlockPos().asLong(), block.mechanicalSpec(), ports.ports(), block.torqueSource(),
				block.mechanicalLoad());
	}

	private void remove(KineticBlockEntity block) {
		long id = block.getBlockPos().asLong();

		if (blocks.get(id) == block) {
			blocks.remove(id);
			graph.remove(id);
		}
	}

	/** Call when connections, source or load of a block have changed. */
	public void refresh(KineticBlockEntity block) {
		if (blocks.get(block.getBlockPos().asLong()) == block) {
			put(block);
		}
	}

	/**
	 * Slows down everything on one side of a block at once. Call right after its connections have changed.
	 *
	 * @param except neighbour on the side that keeps its speed
	 * @param omega  new speed of the block in rad/s
	 */
	public void brake(BlockPos pos, BlockPos except, double omega) {
		graph.brake(pos.asLong(), except.asLong(), omega);
	}

	/** Simulation data of a block, or null while it is not loaded. */
	public MechanicalNode node(BlockPos pos) {
		return graph.node(pos.asLong());
	}

	private void tick() {
		graph.setSettings(ServerConfig.get().networkSettings());

		for (NetworkEvent event : graph.tick(RotationUnits.TICK_SECONDS)) {
			handle(event);
		}

		List<ServerPlayer> players = List.copyOf(PlayerLookup.world(level));

		for (MechanicalNetwork network : graph.rebuiltNetworks()) {
			assign(network, players);
		}

		forgetOldNetworks(players);

		if (++ticks % SPEED_INTERVAL == 0) {
			sendSpeeds(players);
		}
	}

	private void assign(MechanicalNetwork network, List<ServerPlayer> players) {
		if (network.listIndex() < 0) {
			return; // Replaced again within the same tick.
		}

		List<KineticPayloads.Member> members = new ArrayList<>(network.size());

		for (MechanicalNode node : network.nodes()) {
			KineticBlockEntity block = blocks.get(node.id());

			if (block != null) {
				block.setNetwork(network.id(), (float) node.factor());
				members.add(new KineticPayloads.Member(BlockPos.of(node.id()), (float) node.factor()));
			}
		}

		KineticPayloads.Structure payload = new KineticPayloads.Structure(speed(network), members);
		players.forEach(player -> ServerPlayNetworking.send(player, payload));
		Sent known = new Sent();
		known.omega = network.omega();
		known.status = network.status();
		sent.put(network.id(), known);
	}

	private void forgetOldNetworks(List<ServerPlayer> players) {
		if (graph.rebuiltNetworks().isEmpty() && sent.size() == graph.networks().size()) {
			return;
		}

		Set<Integer> current = new HashSet<>();
		graph.networks().forEach(network -> current.add(network.id()));
		List<Integer> gone = sent.keySet().stream().filter(id -> !current.contains(id)).toList();

		if (!gone.isEmpty()) {
			gone.forEach(sent::remove);
			players.forEach(player -> ServerPlayNetworking.send(player, new KineticPayloads.Gone(gone)));
		}
	}

	private void sendSpeeds(List<ServerPlayer> players) {
		List<KineticPayloads.Speed> changed = new ArrayList<>();

		for (MechanicalNetwork network : graph.networks()) {
			Sent known = sent.computeIfAbsent(network.id(), id -> new Sent());
			NetworkSnapshot snapshot = network.snapshot();
			double difference = Math.abs(snapshot.omega() - known.omega);
			boolean stopped = snapshot.omega() == 0.0 && known.omega != 0.0;

			if (stopped || difference > 0.02 + 0.01 * Math.abs(known.omega) || known.status != snapshot.status()
					|| Math.abs(snapshot.stress() - known.stress) > 0.02) {
				known.omega = snapshot.omega();
				known.stress = snapshot.stress();
				known.status = snapshot.status();
				changed.add(speed(network));
			}
		}

		if (!changed.isEmpty()) {
			players.forEach(player -> ServerPlayNetworking.send(player, new KineticPayloads.Speeds(false, changed)));
		}
	}

	private void handle(NetworkEvent event) {
		switch (event) {
			case NetworkEvent.Tripped tripped -> atSources(tripped.networkId(), pos -> {
				WorldEffects.sound(level, pos, ModSounds.OVERLOAD, 0.7, 1);
				WorldEffects.burst(level, pos, 1, ParticleTypes.LARGE_SMOKE, 6, 0.2, 0.1, 0.02);
			});
			case NetworkEvent.Rearmed rearmed -> atSources(rearmed.networkId(),
					pos -> level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.5F, 0.8F));
			case NetworkEvent.Jammed jammed -> {
				sparks(BlockPos.of(jammed.firstNode()));
				sparks(BlockPos.of(jammed.secondNode()));
			}
			case NetworkEvent.PartFailed failed -> {
				BlockPos pos = BlockPos.of(failed.node());

				if (ServerConfig.get().partsBreak()) {
					sparks(pos);
					WorldEffects.sound(level, pos, ModSounds.PART_BREAK, 1, 1);
					level.destroyBlock(pos, true);
				} else {
					graph.node(failed.node()).setWear(0.9);
				}
			}
		}
	}

	private void atSources(int networkId, java.util.function.Consumer<BlockPos> action) {
		for (MechanicalNetwork network : graph.networks()) {
			if (network.id() == networkId) {
				network.nodes().stream().map(node -> blocks.get(node.id()))
						.filter(block -> block != null && block.torqueSource() != null)
						.limit(8).forEach(block -> action.accept(block.getBlockPos()));
				return;
			}
		}
	}

	private void sparks(BlockPos pos) {
		WorldEffects.burst(level, pos, 0.5, ParticleTypes.CRIT, 12, 0.3, 0.3, 0.1);
	}
}
