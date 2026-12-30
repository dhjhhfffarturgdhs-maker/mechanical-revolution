package dev.dynamicnature.test;

import dev.dynamicnature.configuration.ClientSettings;
import dev.dynamicnature.configuration.gui.NatureConfigScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Opens the settings menu and each of its pages, in all three languages. */
@SuppressWarnings("UnstableApiUsage")
public class MenuClientTest implements FabricClientGameTest {
    private static final String[] PAGES = {"seasons", "weather", "tornado", "temperature", "environment", "performance", "effects", "display", "scene", "shaders"};

    @Override
    public void runTest(ClientGameTestContext context) {
        Stage.large(context);
        ClientSettings before = context.computeOnClient(minecraft -> ClientSettings.get());
        for (String language : new String[] {"uk_ua", "ru_ru", "en_us"}) {
            Stage.language(context, language);
            context.setScreen(() -> new NatureConfigScreen(null));
            context.waitTicks(2);
            context.takeScreenshot("menu-" + language);
            for (String page : PAGES) {
                Stage.press(context, "config.dynamicnature.page." + page);
                context.waitTicks(2);
                if (language.equals("uk_ua") || page.equals("scene")) context.takeScreenshot("menu-" + language + "-" + page);
                context.runOnClient(minecraft -> minecraft.screen.onClose());
                context.waitTicks(1);
                Stage.check(context.computeOnClient(minecraft -> minecraft.screen instanceof NatureConfigScreen), page + " does not lead back to the menu");
            }
            context.setScreen(() -> null);
        }
        Stage.check(context.computeOnClient(minecraft -> ClientSettings.get()).equals(before), "looking at the pages has changed a setting");
    }
}
