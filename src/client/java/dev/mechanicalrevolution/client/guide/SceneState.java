package dev.mechanicalrevolution.client.guide;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.state.pip.PictureInPictureRenderState;

/**
 * A scene at its place on the screen.
 *
 * @param yaw   angle in radians from which it is seen
 * @param scale pixels per block
 */
record SceneState(GuideScene scene, float yaw, float scale, int x0, int y0, int x1, int y1, @Nullable ScreenRectangle scissorArea,
		@Nullable ScreenRectangle bounds) implements PictureInPictureRenderState {
	/**
	 * @param visible part of the screen outside which nothing is drawn
	 */
	SceneState(GuideScene scene, float yaw, int x, int y, int width, int height, ScreenRectangle visible) {
		this(scene, yaw, scene.scale(width, height), x, y, x + width, y + height, visible,
				PictureInPictureRenderState.getBounds(x, y, x + width, y + height, visible));
	}
}
