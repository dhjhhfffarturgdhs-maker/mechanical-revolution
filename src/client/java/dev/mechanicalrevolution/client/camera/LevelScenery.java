package dev.mechanicalrevolution.client.camera;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import dev.mechanicalrevolution.camera.Body;
import dev.mechanicalrevolution.camera.Scenery;

/** The part of the world that the player's computer knows. */
final class LevelScenery implements Scenery {
	private final ClientLevel level;
	private final BodyShop shop;
	private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
	private int chunkX = Integer.MIN_VALUE;
	private int chunkZ;
	private @Nullable LevelChunk chunk;

	LevelScenery(ClientLevel level, BodyShop shop) {
		this.level = level;
		this.shop = shop;
	}

	/** Rays stay in the same chunk for a while, so it pays off to remember the last one. */
	private @Nullable LevelChunk chunk(int x, int z) {
		if (x != chunkX || z != chunkZ) {
			chunkX = x;
			chunkZ = z;
			chunk = level.getChunkSource().getChunkNow(x, z);
		}

		return chunk;
	}

	@Override
	public boolean isEmpty(int x, int y, int z) {
		LevelChunk found = chunk(x, z);
		int section = level.getSectionIndexFromSectionY(y);
		return found == null || section < 0 || section >= level.getSectionsCount() || found.getSection(section).hasOnlyAir();
	}

	@Override
	public @Nullable Body body(int x, int y, int z) {
		LevelChunk found = chunk(x >> 4, z >> 4);

		if (found == null) {
			return null;
		}

		BlockState state = found.getBlockState(pos.set(x, y, z));
		return state.isAir() ? null : shop.body(state, level, pos);
	}

	@Override
	public int light(int x, int y, int z) {
		pos.set(x, y, z);
		return level.getBrightness(LightLayer.SKY, pos) << 4 | level.getBrightness(LightLayer.BLOCK, pos);
	}
}
