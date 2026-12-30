package dev.dynamicnature.configuration.gui;

import dev.dynamicnature.shaders.ShaderSupport;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;

/**
 * The settings menu of the mod. It opens with a key.
 *
 * <p>This first screen only shows the pages. {@link PageScreen} shows the options of one page.</p>
 */
public final class NatureConfigScreen extends OptionsSubScreen {
    private static final int BUTTON_WIDTH = 150;
    private static final int LINE_WIDTH = 310;

    public NatureConfigScreen(Screen parent) {
        super(parent, Minecraft.getInstance().options, Component.translatable("config.dynamicnature.title"));
    }

    @Override
    protected void addOptions() {
        if (list == null) return;
        addPages(true, "config.dynamicnature.world");
        addPages(false, "config.dynamicnature.personal");
    }

    private void addPages(boolean world, String heading) {
        list.addSmall(line(Component.translatable(heading), font), null);
        List<AbstractWidget> buttons = new ArrayList<>();
        for (OptionPage page : OptionPage.values()) {
            if (page.belongsToWorld() != world) continue;
            buttons.add(Button.builder(page.title(), button -> minecraft.setScreen(new PageScreen(this, page))).width(BUTTON_WIDTH).build());
        }
        for (int i = 0; i < buttons.size(); i += 2) {
            list.addSmall(buttons.get(i), i + 1 < buttons.size() ? buttons.get(i + 1) : null);
        }
    }

    /** One line of text across both columns. */
    private static StringWidget line(Component text, Font font) {
        return new StringWidget(LINE_WIDTH, Button.DEFAULT_HEIGHT, text, font);
    }

    /** All options of one page. */
    static final class PageScreen extends OptionsSubScreen {
        private final OptionPage page;

        PageScreen(Screen parent, OptionPage page) {
            super(parent, Minecraft.getInstance().options, page.title());
            this.page = page;
        }

        @Override
        protected void addOptions() {
            if (list == null) return;
            // On a foreign server these switches would do nothing, and the player should know that.
            boolean foreignServer = minecraft.getConnection() != null && !minecraft.hasSingleplayerServer();
            if (page.belongsToWorld() && foreignServer) {
                list.addSmall(line(Component.translatable("config.dynamicnature.foreign_server"), font), null);
            }
            if (page == OptionPage.SHADERS) {
                list.addSmall(line(shaderMod(), font), null);
            }
            list.addSmall(page.createOptions());
        }

        private static Component shaderMod() {
            return ShaderSupport.detectedName()
                    .map(name -> Component.translatable("config.dynamicnature.shader_mod", name))
                    .orElseGet(() -> Component.translatable("config.dynamicnature.no_shader_mod"));
        }

        /** Called by Minecraft when the screen closes in any way. */
        @Override
        public void removed() {
            super.removed();
            page.save();
        }
    }
}
