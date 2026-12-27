package dev.mechanicalrevolution.client.render;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.vertex.PoseStack;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/** Draws everything that moves on a block. What that is depends on the {@link Layout} registered for the block. */
public class MovingPartRenderer<T extends BlockEntity> implements BlockEntityRenderer<T, MovingPartRenderer.State> {
	/** Says which parts a block has and where they are right now. */
	@FunctionalInterface
	public interface Layout<T extends BlockEntity> {
		void collect(T block, float partialTick, PartCollector parts);
	}

	/** Everything needed to draw one block in one frame. */
	public static class State extends BlockEntityRenderState {
		private final PartCollector parts = new PartCollector();
	}

	private static final Map<Block, Layout<BlockEntity>> LAYOUTS = new HashMap<>();

	private final boolean large;

	/**
	 * @param large whether parts reach far beyond the block, so that they have to be drawn even when the block is out of view
	 */
	public MovingPartRenderer(boolean large) {
		this.large = large;
	}

	@SuppressWarnings("unchecked")
	public static <T extends BlockEntity> void setLayout(Layout<T> layout, Block... blocks) {
		for (Block block : blocks) {
			LAYOUTS.put(block, (Layout<BlockEntity>) layout);
		}
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(T block, State state, float partialTick, Vec3 camera,
			@Nullable ModelFeatureRenderer.CrumblingOverlay breaking) {
		BlockEntityRenderer.super.extractRenderState(block, state, partialTick, camera, breaking);
		state.parts.clear();
		collect(block, partialTick, state.parts);
	}

	/** Finds the moving parts of a block. Also works for blocks that belong to no world. */
	public static void collect(BlockEntity block, float partialTick, PartCollector parts) {
		Layout<BlockEntity> layout = LAYOUTS.get(block.getBlockState().getBlock());

		if (layout != null) {
			layout.collect(block, partialTick, parts);
		}
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		state.parts.submit(poseStack, collector, state.lightCoords);
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return large;
	}

	@Override
	public int getViewDistance() {
		return 96;
	}
}
