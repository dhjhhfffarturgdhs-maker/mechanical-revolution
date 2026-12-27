package dev.mechanicalrevolution.client.render;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import com.mojang.blaze3d.vertex.PoseStack;

import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import dev.mechanicalrevolution.entity.ContraptionEntity;
import dev.mechanicalrevolution.entity.FrameEntity;
import dev.mechanicalrevolution.motion.MovingFrame;
import dev.mechanicalrevolution.motion.MovingStructure;
import dev.mechanicalrevolution.physics.Rotation;
import dev.mechanicalrevolution.physics.Vector3;

/** Draws structures that have left the grid, block by block with the models of the ordinary blocks. */
public class ContraptionRenderer<T extends FrameEntity> extends EntityRenderer<T, ContraptionRenderer.State> {
	/** One block with the light at its present place. */
	private record Piece(MovingStructure.Part part, int light) {
	}

	/** A block entity such as a chest or a gear that draws itself. */
	private record Extra(BlockPos pos, BlockEntityRenderer<BlockEntity, BlockEntityRenderState> renderer, BlockEntityRenderState state) {
	}

	/** Everything needed to draw one structure in one frame. */
	public static class State extends EntityRenderState {
		protected final Quaternionf rotation = new Quaternionf();
		protected Vector3 pivot = Vector3.ZERO;
		private final List<Piece> pieces = new ArrayList<>();
		private final List<Extra> extras = new ArrayList<>();
	}

	private static final Map<MovingStructure, List<MovingStructure.Part>> VISIBLE = new WeakHashMap<>();

	public ContraptionRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	static Quaternionf quaternion(Rotation rotation) {
		return new Quaternionf((float) rotation.x(), (float) rotation.y(), (float) rotation.z(), (float) rotation.w());
	}

	@Override
	public void extractRenderState(T entity, State state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		MovingFrame frame = entity.frame();
		state.rotation.set(quaternion(entity.previousFrame().rotation())).slerp(quaternion(frame.rotation()), partialTick);
		state.pivot = frame.pivot();
		state.pieces.clear();
		state.extras.clear();
		Level level = entity.level();

		for (MovingStructure.Part part : VISIBLE.computeIfAbsent(entity.structure(), ContraptionRenderer::visibleParts)) {
			state.pieces.add(new Piece(part, light(level, frame, part.pos())));
		}

		if (entity instanceof ContraptionEntity contraption) {
			for (BlockEntity blockEntity : contraption.blockEntities()) {
				addExtra(level, frame, blockEntity, partialTick, state);
			}
		}
	}

	private static int light(Level level, MovingFrame frame, BlockPos pos) {
		Vector3 centre = frame.toWorld(new Vector3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5));
		return LevelRenderer.getLightColor(level, BlockPos.containing(centre.x(), centre.y(), centre.z()));
	}

	/** Leaves out blocks that are hidden behind six others. */
	private static List<MovingStructure.Part> visibleParts(MovingStructure structure) {
		List<MovingStructure.Part> result = new ArrayList<>();

		for (MovingStructure.Part part : structure.parts()) {
			boolean open = false;

			for (Direction side : Direction.values()) {
				MovingStructure.Part neighbour = structure.part(part.pos().relative(side));
				open |= neighbour == null || !neighbour.state().isSolidRender();
			}

			if (open && part.state().getRenderShape() == RenderShape.MODEL) {
				result.add(part);
			}
		}

		return result;
	}

	@SuppressWarnings("unchecked")
	private static void addExtra(Level level, MovingFrame frame, BlockEntity blockEntity, float partialTick, State state) {
		@Nullable BlockEntityRenderer<BlockEntity, BlockEntityRenderState> renderer = (BlockEntityRenderer<BlockEntity, BlockEntityRenderState>)
				(BlockEntityRenderer<?, ?>) Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(blockEntity);

		if (renderer != null) {
			BlockEntityRenderState extra = renderer.createRenderState();
			renderer.extractRenderState(blockEntity, extra, partialTick, Vec3.ZERO, null);
			extra.lightCoords = light(level, frame, blockEntity.getBlockPos());
			state.extras.add(new Extra(blockEntity.getBlockPos(), renderer, extra));
		}
	}

	@Override
	public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		poseStack.mulPose(state.rotation);
		poseStack.translate(-state.pivot.x(), -state.pivot.y(), -state.pivot.z());

		for (Piece piece : state.pieces) {
			BlockPos pos = piece.part.pos();
			poseStack.pushPose();
			poseStack.translate(pos.getX(), pos.getY(), pos.getZ());
			collector.submitBlock(poseStack, piece.part.state(), piece.light, OverlayTexture.NO_OVERLAY, 0);
			poseStack.popPose();
		}

		for (Extra extra : state.extras) {
			poseStack.pushPose();
			poseStack.translate(extra.pos.getX(), extra.pos.getY(), extra.pos.getZ());
			extra.renderer.submit(extra.state, poseStack, collector, camera);
			poseStack.popPose();
		}

		submitMovingParts(state, poseStack, collector);
		poseStack.popPose();
	}

	/** For subclasses that have more to draw than blocks. The matrix has its origin at the first block. */
	protected void submitMovingParts(State state, PoseStack poseStack, SubmitNodeCollector collector) {
	}
}
