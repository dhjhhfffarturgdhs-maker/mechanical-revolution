package dev.mechanicalrevolution.client.guide;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;

import org.joml.Matrix4f;
import org.joml.Quaternionf;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.RenderShape;

import net.fabricmc.fabric.api.client.rendering.v1.SpecialGuiElementRegistry;

import dev.mechanicalrevolution.block.MovingPartBlock.Part;
import dev.mechanicalrevolution.client.kinetic.ClientKinetics;
import dev.mechanicalrevolution.client.render.MovingPartRenderer;
import dev.mechanicalrevolution.client.render.PartCollector;

/** Draws the 3D pictures of the encyclopedia with the same models and moving parts as the world. */
final class SceneRenderer extends PictureInPictureRenderer<SceneState> {
	/** How far the camera looks down, in radians. */
	static final float TILT = (float) Math.toRadians(28);

	private SceneRenderer(MultiBufferSource.BufferSource buffers) {
		super(buffers);
	}

	/** Has to be called while the game starts. */
	static void register() {
		SpecialGuiElementRegistry.register(context -> new SceneRenderer(context.vertexConsumers()));
	}

	@Override
	public Class<SceneState> getRenderStateClass() {
		return SceneState.class;
	}

	/** Puts the origin into the middle of the picture. */
	@Override
	protected float getTranslateY(int height, int guiScale) {
		return height / 2.0F;
	}

	@Override
	protected void renderToTexture(SceneState state, PoseStack poseStack) {
		Minecraft minecraft = Minecraft.getInstance();
		minecraft.gameRenderer.getLighting().setupFor(Lighting.Entry.ITEMS_3D);
		FeatureRenderDispatcher dispatcher = minecraft.gameRenderer.getFeatureRenderDispatcher();
		SubmitNodeStorage storage = dispatcher.getSubmitNodeStorage();
		GuideScene scene = state.scene();
		scene.animate(ClientKinetics.demonstrationSeconds());
		poseStack.pushPose();
		// On the screen y points down and z away from the player, half a turn around x makes both right.
		poseStack.mulPose(new Quaternionf().rotationX((float) Math.PI + TILT).rotateY(state.yaw()));
		poseStack.translate(-scene.centreX(), -scene.centreY(), -scene.centreZ());

		for (GuideScene.Placed placed : scene.blocks()) {
			poseStack.pushPose();
			poseStack.translate(placed.pos().getX(), placed.pos().getY(), placed.pos().getZ());

			if (placed.water()) {
				PartCollector water = new PartCollector();
				water.add(Part.LIQUID_WATER, new Matrix4f().translation(0.01F, 0, 0.01F).scale(0.98F, 0.88F, 0.98F));
				water.submit(poseStack, storage, LightTexture.FULL_BRIGHT);
			} else if (placed.state().getRenderShape() == RenderShape.MODEL) {
				storage.submitBlock(poseStack, placed.state(), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
			}

			if (placed.blockEntity() != null) {
				PartCollector parts = new PartCollector(scene::stateAt, scene::blockEntityAt);
				MovingPartRenderer.collect(placed.blockEntity(), 1, parts);
				parts.submit(poseStack, storage, LightTexture.FULL_BRIGHT);
			}

			poseStack.popPose();
		}

		poseStack.popPose();
		dispatcher.renderAllFeatures();
	}

	@Override
	protected String getTextureLabel() {
		return "mechanical_revolution_scene";
	}
}
