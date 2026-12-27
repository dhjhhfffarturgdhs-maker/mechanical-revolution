package dev.mechanicalrevolution.client.camera;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.mojang.blaze3d.platform.NativeImage;

import org.jetbrains.annotations.Nullable;
import org.joml.Vector3fc;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;

import net.fabricmc.fabric.api.transfer.v1.client.fluid.FluidVariantRendering;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.camera.Body;
import dev.mechanicalrevolution.camera.Face;
import dev.mechanicalrevolution.camera.Raster;

/**
 * Translates the models and pictures of blocks into something that cameras can see. It uses the same files as the game, so
 * resource packs and other mods look right as well.
 */
final class BodyShop {
	private static final int SIDES = 6;
	/** Finer pictures would cost time and could not be recognised anyway. */
	private static final int FINEST = 32;
	private static final int LAVA = 0xFFD4651A;
	private static final int UNKNOWN = 0xFF8A8A8A;
	private static final float BRIGHTEST = 15;
	private static final Body NOTHING = Body.of(List.of());

	private final Map<BlockState, Body> bodies = new IdentityHashMap<>();
	private final Map<TextureAtlasSprite, Raster> rasters = new IdentityHashMap<>();

	/** What a block looks like, or null if nobody can see it. */
	@Nullable Body body(BlockState state, ClientLevel level, BlockPos pos) {
		Body known = bodies.get(state);

		if (known == null) {
			known = build(state, level, pos.immutable());
			bodies.put(state, known);
		}

		return known == NOTHING ? null : known;
	}

	private Body build(BlockState state, ClientLevel level, BlockPos pos) {
		Minecraft minecraft = Minecraft.getInstance();
		BlockStateModel model = minecraft.getBlockRenderer().getBlockModel(state);
		List<List<Face>> sides = new ArrayList<>();
		List<Face> all = new ArrayList<>();
		boolean closed = state.isSolidRender();
		// Shafts and wheels are drawn by a renderer, but their model is there as well.
		boolean hidden = state.getRenderShape() == RenderShape.INVISIBLE;

		if (!hidden || state.hasBlockEntity()) {
			for (Direction side : Direction.values()) {
				List<Face> faces = new ArrayList<>();

				for (BlockModelPart part : model.collectParts(RandomSource.create(1))) {
					part.getQuads(side).forEach(quad -> faces.add(face(quad, state, level, pos)));
				}

				closed &= !faces.isEmpty();
				sides.add(faces);
				all.addAll(faces);
			}

			for (BlockModelPart part : model.collectParts(RandomSource.create(1))) {
				part.getQuads(null).forEach(quad -> all.add(face(quad, state, level, pos)));
			}
		}

		if (closed && all.size() == sides.stream().mapToInt(List::size).sum()) {
			return Body.cube(sides);
		} else if (!all.isEmpty()) {
			return Body.of(all);
		}

		FluidState fluid = state.getFluidState();

		if (!fluid.isEmpty()) {
			return fluid.getType().isSame(Fluids.LAVA) ? Body.cube(Raster.of(LAVA), 1)
					: Body.liquid(FluidVariantRendering.getColor(FluidVariant.of(fluid.getType()), level, pos));
		}

		return hidden && !state.hasBlockEntity() ? NOTHING : outline(state, level, pos);
	}

	/** Chests, beds and signs draw themselves in a way of their own. A camera only sees their shape. */
	private Body outline(BlockState state, ClientLevel level, BlockPos pos) {
		Raster raster = raster(Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(state));
		List<Face> faces = new ArrayList<>();

		for (AABB box : state.getShape(level, pos).toAabbs()) {
			for (int side = 0; side < SIDES; side++) {
				faces.add(Face.side(side, new double[] {box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ}, raster, -1, state.getLightEmission() / BRIGHTEST));
			}
		}

		return faces.isEmpty() ? NOTHING : Body.of(faces);
	}

	private Face face(BakedQuad quad, BlockState state, ClientLevel level, BlockPos pos) {
		TextureAtlasSprite sprite = quad.sprite();
		double[] corners = new double[12];
		float[] places = new float[8];

		for (int corner = 0; corner < 4; corner++) {
			Vector3fc point = quad.position(corner);
			Direction.Axis axis = state.getRenderShape() == RenderShape.INVISIBLE && state.hasProperty(BlockStateProperties.AXIS)
					? state.getValue(BlockStateProperties.AXIS) : Direction.Axis.Y;
			// The models of shafts point up and are turned like the renderer turns them.
			corners[3 * corner] = axis == Direction.Axis.X ? point.y() : point.x();
			corners[3 * corner + 1] = axis == Direction.Axis.X ? 1 - point.x() : axis == Direction.Axis.Z ? 1 - point.z() : point.y();
			corners[3 * corner + 2] = axis == Direction.Axis.Z ? point.y() : point.z();
			long place = quad.packedUV(corner);
			places[2 * corner] = (UVPair.unpackU(place) - sprite.getU0()) / (sprite.getU1() - sprite.getU0());
			places[2 * corner + 1] = (UVPair.unpackV(place) - sprite.getV0()) / (sprite.getV1() - sprite.getV0());
		}

		int tint = quad.isTinted() ? 0xFF000000 | Minecraft.getInstance().getBlockColors().getColor(state, level, pos, quad.tintIndex()) : -1;
		return new Face(corners, places, raster(sprite), tint, quad.shade(), Math.max(quad.lightEmission(), state.getLightEmission()) / BRIGHTEST);
	}

	private Raster raster(TextureAtlasSprite sprite) {
		return rasters.computeIfAbsent(sprite, BodyShop::load);
	}

	/** Reads the first frame of a picture from its file. */
	private static Raster load(TextureAtlasSprite sprite) {
		Identifier name = sprite.contents().name();
		Optional<Resource> file = Minecraft.getInstance().getResourceManager().getResource(name.withPath("textures/" + name.getPath() + ".png"));

		if (file.isPresent()) {
			try (InputStream stream = file.get().open(); NativeImage image = NativeImage.read(stream)) {
				int width = Math.min(FINEST, sprite.contents().width());
				int height = Math.min(FINEST, sprite.contents().height());
				int[] pixels = new int[width * height];

				for (int index = 0; index < pixels.length; index++) {
					pixels[index] = image.getPixel(Math.min(image.getWidth() - 1, index % width * sprite.contents().width() / width),
							Math.min(image.getHeight() - 1, index / width * sprite.contents().height() / height));
				}

				return new Raster(width, height, pixels);
			} catch (IOException error) {
				MechanicalRevolution.LOGGER.warn("Cameras cannot read the picture {}", name, error);
			}
		}

		return Raster.of(UNKNOWN);
	}
}
