package dev.mechanicalrevolution.blockentity.electric;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiConsumer;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import dev.mechanicalrevolution.block.electric.MonitorBlock;
import dev.mechanicalrevolution.blockentity.Usable;
import dev.mechanicalrevolution.camera.MonitorWall;
import dev.mechanicalrevolution.electric.PowerNetwork;
import dev.mechanicalrevolution.network.ClientBridge;
import dev.mechanicalrevolution.power.Appliance;
import dev.mechanicalrevolution.registry.ModBlockEntities;

/** Finds all cameras in its power network. In a wall of monitors only the one in the lower left corner does the work. */
public class MonitorBlockEntity extends ElectronicBlockEntity implements Usable {
	public static final int MOST_FEEDS = 64;
	/** Seconds after which the next camera is shown. 0 stands for never. */
	private static final int[] PAUSES = {0, 5, 10, 30};
	private static final int INTERVAL = 20;

	/**
	 * A camera in the list.
	 *
	 * @param name    may be empty
	 * @param running whether it has electricity
	 */
	public record Feed(BlockPos pos, String name, boolean running) {
		private static final Codec<Feed> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				BlockPos.CODEC.fieldOf("pos").forGetter(Feed::pos), Codec.STRING.fieldOf("name").forGetter(Feed::name),
				Codec.BOOL.fieldOf("running").forGetter(Feed::running)).apply(instance, Feed::new));
	}

	private List<Feed> feeds = List.of();
	private @Nullable BlockPos chosen;
	private int pause;
	private boolean signal;
	private MonitorWall wall = new MonitorWall(0, 0, 1, 1);
	private long wallKnown = Long.MIN_VALUE;

	public MonitorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.MONITOR, pos, state, Appliance.MONITOR);
	}

	/** The monitor that decides what a wall shows. */
	public static @Nullable MonitorBlockEntity first(Level level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.getBlock() instanceof MonitorBlock && level.getBlockEntity(MonitorBlock.first(level, pos, state)) instanceof MonitorBlockEntity monitor
				? monitor : null;
	}

	/** Its place in a wall of monitors, looked up once per second. */
	public MonitorWall wall() {
		if (level != null && Math.abs(level.getGameTime() - wallKnown) >= INTERVAL) {
			wallKnown = level.getGameTime();
			wall = MonitorBlock.wall(level, worldPosition, getBlockState());
		}

		return wall;
	}

	public List<Feed> feeds() {
		return feeds;
	}

	/** Place of the camera that is shown, or null if there is none. */
	public @Nullable BlockPos chosen() {
		return chosen;
	}

	/** Number of the setting for the automatic change. */
	public int pause() {
		return pause;
	}

	public static int seconds(int pause) {
		return PAUSES[Math.floorMod(pause, PAUSES.length)];
	}

	public static int nextPause(int pause) {
		return Math.floorMod(pause + 1, PAUSES.length);
	}

	/** Shows a certain camera. Places without a camera of the network are ignored. */
	public void choose(BlockPos camera, int newPause) {
		if (find(camera) >= 0) {
			chosen = camera;
		}

		pause = Math.floorMod(newPause, PAUSES.length);
		sync();
	}

	private int find(@Nullable BlockPos camera) {
		for (int index = 0; index < feeds.size(); index++) {
			if (feeds.get(index).pos.equals(camera)) {
				return index;
			}
		}

		return -1;
	}

	/** Shows the camera after the present one. */
	public void showNext() {
		if (!feeds.isEmpty()) {
			chosen = feeds.get((find(chosen) + 1) % feeds.size()).pos;
			sync();
		}
	}

	@Override
	public void serverTick(ServerLevel server) {
		super.serverTick(server);
		boolean powered = server.hasNeighborSignal(worldPosition);

		if (powered != signal) {
			signal = powered;
			setChanged();
			MonitorBlockEntity first = powered && isRunning() ? first(server, worldPosition) : null;

			if (first != null) {
				first.showNext();
			}
		}

		if ((server.getGameTime() + worldPosition.asLong()) % INTERVAL != 0) {
			return;
		}

		List<Feed> found = wall().isFirst() ? search(server) : List.of();

		if (!found.equals(feeds)) {
			feeds = found;
			sync();
		}

		if (find(chosen) < 0 && (chosen != null || !feeds.isEmpty())) {
			chosen = feeds.isEmpty() ? null : feeds.getFirst().pos;
			sync();
		} else if (pause > 0 && isRunning() && feeds.size() > 1 && server.getGameTime() / INTERVAL % seconds(pause) == 0) {
			showNext();
		}
	}

	/** All cameras that can be reached through cables, the nearest ones first. */
	private List<Feed> search(ServerLevel server) {
		plug().update(server, worldPosition);
		List<Feed> result = new ArrayList<>();

		for (PowerNetwork network : plug().networks()) {
			for (BlockPos device : network.devices()) {
				if (server.isLoaded(device) && server.getBlockEntity(device) instanceof CameraBlockEntity camera) {
					result.add(new Feed(device, camera.givenName(), camera.isRunning()));
				}
			}
		}

		// The network lists its devices in a different order every time, but the players want to find theirs again.
		result.sort(Comparator.comparingDouble((Feed feed) -> feed.pos.distSqr(worldPosition)).thenComparing(Feed::pos));
		return List.copyOf(result.subList(0, Math.min(MOST_FEEDS, result.size())));
	}

	@Override
	public InteractionResult useEmptyHand(Player player, Direction side) {
		if (level == null) {
			return InteractionResult.PASS;
		} else if (level.isClientSide()) {
			if (isRunning()) {
				ClientBridge.openMonitor(worldPosition);
			}
		} else if (!isRunning()) {
			complain(player);
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	public void inspect(BiConsumer<String, String> lines) {
		super.inspect(lines);
		MonitorBlockEntity first = level == null ? this : first(level, worldPosition);

		if (first != null && isRunning()) {
			lines.accept("monitor_cameras", Integer.toString(first.feeds.size()));
		}
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.store("Feeds", Feed.CODEC.listOf(), feeds);
		output.storeNullable("Chosen", BlockPos.CODEC, chosen);
		output.putInt("Pause", pause);
		output.putBoolean("Signal", signal);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		feeds = input.read("Feeds", Feed.CODEC.listOf()).orElse(List.of());
		chosen = input.read("Chosen", BlockPos.CODEC).orElse(null);
		pause = Math.floorMod(input.getIntOr("Pause", 0), PAUSES.length);
		signal = input.getBooleanOr("Signal", false);
	}
}
