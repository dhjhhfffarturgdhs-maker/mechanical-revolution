package dev.mechanicalrevolution.client.camera;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

import com.mojang.blaze3d.platform.NativeImage;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.blockentity.electric.CameraBlockEntity;
import dev.mechanicalrevolution.camera.Ambience;
import dev.mechanicalrevolution.camera.CameraPose;
import dev.mechanicalrevolution.camera.Picture;
import dev.mechanicalrevolution.client.MechanicalRevolutionClient;

/**
 * Takes the pictures of all cameras that somebody is looking at right now. All of them share a small amount of time per tick,
 * so more monitors make the pictures change less often instead of slowing down the game.
 */
public final class CameraStudio {
	/** Width in dots of pictures on a single monitor, on a wall of monitors and in a window. The height is three quarters of it. */
	public static final int SMALL = 96;
	public static final int MEDIUM = 128;
	public static final int LARGE = 160;
	/** Nanoseconds per tick for all pictures together, for every percent the player allows. */
	private static final long BUDGET = 50_000;
	/** Cameras nobody has looked at for so many ticks take a rest, and later their pictures are thrown away. */
	private static final int REST = 10;
	private static final int FORGET = 200;
	private static final int NOISE_WIDTH = 64;
	private static final int NOISE_HEIGHT = 48;
	private static final Identifier NOISE = MechanicalRevolution.id("camera/noise");

	/** One camera with its picture. */
	private static final class Shot {
		private final BlockPos camera;
		private final Identifier id;
		private Picture picture = new Picture(SMALL, SMALL * 3 / 4);
		private @Nullable DynamicTexture texture;
		private int wish = SMALL;
		private long wishedAt;
		private long wanted;
		private boolean ready;

		private Shot(BlockPos camera) {
			this.camera = camera;
			id = MechanicalRevolution.id("camera/" + camera.getX() + "_" + camera.getY() + "_" + camera.getZ());
		}
	}

	private static final Map<BlockPos, Shot> SHOTS = new HashMap<>();
	private static final Deque<Shot> QUEUE = new ArrayDeque<>();
	private static final Random RANDOM = new Random();
	private static @Nullable ClientLevel world;
	private static BodyShop shop = new BodyShop();
	private static @Nullable Object shopMark;
	private static @Nullable DynamicTexture noise;
	private static long noiseWanted;

	private CameraStudio() {
	}

	public static void initialize() {
		ClientTickEvents.END_CLIENT_TICK.register(CameraStudio::tick);
	}

	/**
	 * The present picture of a camera, or null as long as there is none. Asking for it keeps the camera at work.
	 *
	 * @param width wanted width in dots
	 */
	public static @Nullable Identifier picture(BlockPos camera, int width) {
		ClientLevel level = Minecraft.getInstance().level;

		if (level == null || !(level.getBlockEntity(camera) instanceof CameraBlockEntity seen) || !seen.isRunning()) {
			return null;
		}

		Shot shot = SHOTS.get(camera);

		if (shot == null) {
			shot = new Shot(camera.immutable());
			SHOTS.put(shot.camera, shot);
			QUEUE.addLast(shot);
		}

		long now = level.getGameTime();
		shot.wanted = now;

		// The largest screen decides, until nobody looks at it any more.
		if (width >= shot.wish || now - shot.wishedAt > REST) {
			shot.wish = width;
			shot.wishedAt = now;
		}

		return shot.ready ? shot.id : null;
	}

	/** The last picture of a camera, or null. The camera does not take a new one because of that. */
	public static @Nullable Identifier lastPicture(BlockPos camera) {
		Shot shot = SHOTS.get(camera);
		return shot == null || !shot.ready ? null : shot.id;
	}

	/** Flickering grey dots for monitors without a camera. */
	public static Identifier noise() {
		ClientLevel level = Minecraft.getInstance().level;
		noiseWanted = level == null ? 0 : level.getGameTime();

		if (noise == null) {
			noise = new DynamicTexture(() -> "camera noise", new NativeImage(NOISE_WIDTH, NOISE_HEIGHT, false));
			Minecraft.getInstance().getTextureManager().register(NOISE, noise);
			flicker(noise);
		}

		return NOISE;
	}

	private static void flicker(DynamicTexture texture) {
		NativeImage image = texture.getPixels();

		if (image == null) {
			return;
		}

		for (int y = 0; y < NOISE_HEIGHT; y++) {
			int row = RANDOM.nextInt(24);

			for (int x = 0; x < NOISE_WIDTH; x++) {
				int grey = 24 + row + RANDOM.nextInt(90);
				image.setPixel(x, y, 0xFF000000 | grey << 16 | grey << 8 | grey);
			}
		}

		texture.upload();
	}

	private static void tick(Minecraft minecraft) {
		ClientLevel level = minecraft.level;

		if (level != world) {
			world = level;
			forgetAll(minecraft);
		}

		if (level == null || minecraft.isPaused()) {
			return;
		}

		long now = level.getGameTime();

		if (noise != null && now - noiseWanted < REST && now % 2 == 0) {
			flicker(noise);
		}

		QUEUE.removeIf(shot -> now - shot.wanted > FORGET && forget(minecraft, shot));
		long end = System.nanoTime() + BUDGET * MechanicalRevolutionClient.config().cameraSmoothness();

		for (int turn = QUEUE.size(); turn > 0 && System.nanoTime() < end; turn--) {
			Shot shot = QUEUE.removeFirst();
			QUEUE.addLast(shot);

			if (now - shot.wanted < REST) {
				work(minecraft, level, shot, end);
			}
		}
	}

	/** Takes as many lines as there is time for. */
	private static void work(Minecraft minecraft, ClientLevel level, Shot shot, long end) {
		if (!shot.picture.isTaking() && !begin(minecraft, level, shot)) {
			return;
		}

		// The clock of the game starts at six in the morning.
		int minutes = (int) ((level.getDayTime() / 1000.0 + 6) * 60 % (24 * 60));

		do {
			if (shot.picture.takeLine(minutes)) {
				publish(minecraft, shot);
				return;
			}
		} while (System.nanoTime() < end);
	}

	private static boolean begin(Minecraft minecraft, ClientLevel level, Shot shot) {
		if (!(level.getBlockEntity(shot.camera) instanceof CameraBlockEntity camera)) {
			return false;
		}

		// A new object means that the resource packs have changed, and with them the pictures of all blocks.
		Object mark = minecraft.getBlockRenderer().getBlockModelShaper().getParticleIcon(Blocks.STONE.defaultBlockState());

		if (mark != shopMark) {
			shopMark = mark;
			shop = new BodyShop();
		}

		if (shot.picture.width() != shot.wish) {
			shot.picture = new Picture(shot.wish, shot.wish * 3 / 4);
		}

		CameraPose pose = camera.pose(0);
		Vec3 eye = camera.eye(pose);
		LevelScenery scenery = new LevelScenery(level, shop);
		shot.picture.begin(scenery, ambience(level), Visitors.near(level, shop, scenery, eye), pose, eye.x, eye.y, eye.z);
		return true;
	}

	private static Ambience ambience(ClientLevel level) {
		if (level.dimension() == Level.NETHER) {
			return Ambience.without(0.22F, 0.05F, 0.04F);
		}

		return level.dimensionType().hasFixedTime() ? Ambience.without(0.07F, 0.05F, 0.1F) : Ambience.at(level.getDayTime(), level.getRainLevel(1));
	}

	private static void publish(Minecraft minecraft, Shot shot) {
		Picture picture = shot.picture;
		NativeImage image = shot.texture == null ? null : shot.texture.getPixels();

		if (image == null || image.getWidth() != picture.width()) {
			// The texture manager closes the old one when a new one takes its name.
			shot.texture = new DynamicTexture(() -> "camera picture", new NativeImage(picture.width(), picture.height(), false));
			minecraft.getTextureManager().register(shot.id, shot.texture);
			image = shot.texture.getPixels();
		}

		if (image != null) {
			int[] pixels = picture.pixels();

			for (int index = 0; index < pixels.length; index++) {
				image.setPixel(index % picture.width(), index / picture.width(), pixels[index]);
			}

			shot.texture.upload();
			shot.ready = true;
		}
	}

	private static boolean forget(Minecraft minecraft, Shot shot) {
		SHOTS.remove(shot.camera);

		if (shot.texture != null) {
			minecraft.getTextureManager().release(shot.id);
		}

		return true;
	}

	private static void forgetAll(Minecraft minecraft) {
		QUEUE.forEach(shot -> forget(minecraft, shot));
		QUEUE.clear();
		shop = new BodyShop();
	}
}
