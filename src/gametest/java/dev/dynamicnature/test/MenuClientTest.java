package dev.dynamicnature.test;

import dev.dynamicnature.configuration.ClientSettings;
import dev.dynamicnature.configuration.gui.NatureConfigScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;

/** Opens the settings menu and each of its pages, in all three languages. */
@SuppressWarnings("UnstableApiUsage")
public class MenuClientTest implements FabricClientGameTest {
    private static final String[] PAGES = {"seasons", "weather", "tornado", "temperature", "environment", "performance", "effects", "display", "scene", "shaders"};

    @Override
    public void runTest(ClientGameTestContext context) {
        Stage.large(context);
        ClientSettings before = context.computeOnClient(minecraft -> ClientSettings.get());
        for (String language : new String[] {"uk_ua", "ru_ru", "en_us"}) {
            context.runOnClient(minecraft -> {
                minecraft.getLanguageManager().setSelected(language);
                minecraft.options.languageCode = language;
                minecraft.reloadResourcePacks();
            });
            context.waitFor(minecraft -> minecraft.getOverlay() == null, 20 * 120);
            context.setScreen(() -> new NatureConfigScreen(null));
            context.waitTicks(2);
            context.takeScreenshot("menu-" + language);
            for (String page : PAGES) {
                press(context, "config.dynamicnature.page." + page);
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

    private static void press(ClientGameTestContext context, String key) {
        boolean pressed = context.computeOnClient(minecraft -> {
            String text = Component.translatable(key).getString();
            Stage.check(!text.equals(key), key + " is not translated");
            for (AbstractWidget widget : widgets(minecraft.screen)) {
                if (widget instanceof Button button && button.getMessage().getString().equals(text)) {
                    button.onPress(new MouseButtonInfo(0, 0));
                    return true;
                }
            }
            return false;
        });
        Stage.check(pressed, "there is no button for " + key);
    }

    private static List<AbstractWidget> widgets(ContainerEventHandler parent) {
        List<AbstractWidget> found = new ArrayList<>();
        for (GuiEventListener child : parent.children()) {
            if (child instanceof AbstractWidget widget) found.add(widget);
            if (child instanceof ContainerEventHandler container) found.addAll(widgets(container));
        }
        return found;
    }
}
