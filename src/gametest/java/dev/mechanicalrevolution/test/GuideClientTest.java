package dev.mechanicalrevolution.test;

import java.util.List;
import java.util.Set;

import net.minecraft.client.gui.screens.Screen;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import dev.mechanicalrevolution.client.guide.GuideScreen;

/** Opens every page of the encyclopedia in a running game, which draws all 3D scenes and recipes, and takes some pictures. */
@SuppressWarnings("UnstableApiUsage")
public class GuideClientTest implements FabricClientGameTest {
	private static final Set<String> PHOTOGRAPHED = Set.of("tutorial_power", "tutorial_airplane", "cogwheel", "press", "conveyor", "cockpit");

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			List<String> pages = context.computeOnClient(minecraft -> GuideScreen.pageNames());

			if (pages.size() < 90) {
				throw new AssertionError("The encyclopedia has only " + pages.size() + " pages");
			}

			for (String page : pages) {
				context.runOnClient(minecraft -> GuideScreen.open(page));
				context.waitTicks(2);

				if (PHOTOGRAPHED.contains(page)) {
					context.takeScreenshot("guide-" + page);
				}

				Class<? extends Screen> shown = context.computeOnClient(minecraft -> minecraft.screen == null ? null : minecraft.screen.getClass());

				if (shown != GuideScreen.class) {
					throw new AssertionError("The page " + page + " does not stay open");
				}
			}

			context.setScreen(() -> null);
		}
	}
}
