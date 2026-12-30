package dev.dynamicnature.test;

import dev.dynamicnature.configuration.ClientConfig;
import dev.dynamicnature.configuration.ConfigFiles;
import dev.dynamicnature.configuration.SceneQuality;
import dev.dynamicnature.rendering.ClientNature;
import dev.dynamicnature.rendering.Hook;
import dev.dynamicnature.shaders.scene.SceneShaders;
import dev.dynamicnature.simulation.FastForward;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** What all tests in a real game window need. */
@SuppressWarnings("UnstableApiUsage")
final class Stage {
    /** Ticks until the shadow maps are drawn and faded in. */
    private static final int SHADERS_NEED = 45;
    /** Three minutes. */
    static final int PATIENCE = 3 * 60 * 20;

    private Stage() {}

    /** A small window needs little time for drawing. The server gets it instead, and worlds open faster. */
    static void small(ClientGameTestContext context) {
        context.getInput().resizeWindow(427, 240);
        context.waitTicks(2);
    }

    static void large(ClientGameTestContext context) {
        context.getInput().resizeWindow(1280, 720);
        context.waitTicks(2);
    }

    static void prepare(ClientGameTestContext context, TestServerContext server, String mode, int chunks) {
        server.runCommand("gamemode " + mode + " @a");
        settings(context, chunks);
    }

    /** Settings of the player at this computer. */
    static void settings(ClientGameTestContext context, int chunks) {
        context.runOnClient(minecraft -> {
            // This computer is so slow that the mod would leave out most of the particles.
            ClientConfig.ADAPTIVE.set(false);
            ConfigFiles.applyClient();
            minecraft.options.renderDistance().set(chunks);
            minecraft.options.simulationDistance().set(5);
            minecraft.options.framerateLimit().set(260);
            // Nobody touches the mouse here. Otherwise the game would slow down to ten pictures per second after a while.
            minecraft.options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
            // Also tells the server how far the player wants to see. Without that it would not send more chunks.
            minecraft.options.save();
            minecraft.gui.getChat().clearMessages(true);
        });
        context.waitTicks(5);
    }

    static void language(ClientGameTestContext context, String language) {
        context.runOnClient(minecraft -> {
            minecraft.getLanguageManager().setSelected(language);
            minecraft.options.languageCode = language;
            minecraft.reloadResourcePacks();
        });
        context.waitFor(minecraft -> minecraft.getOverlay() == null, 20 * 120);
    }

    /** Presses a button of the open screen, also one in a list. */
    static void press(ClientGameTestContext context, String key) {
        boolean pressed = context.computeOnClient(minecraft -> {
            String text = Component.translatable(key).getString();
            check(!text.equals(key), key + " is not translated");
            for (AbstractWidget widget : widgets(minecraft.screen)) {
                if (widget instanceof Button button && button.getMessage().getString().equals(text)) {
                    button.onPress(new MouseButtonInfo(0, 0));
                    return true;
                }
            }
            return false;
        });
        check(pressed, "there is no button for " + key);
    }

    /** All texts of the open screen. */
    static String texts(ClientGameTestContext context) {
        return context.computeOnClient(minecraft -> widgets(minecraft.screen).stream()
                .map(widget -> widget.getMessage().getString()).collect(Collectors.joining("\n")));
    }

    private static List<AbstractWidget> widgets(ContainerEventHandler parent) {
        List<AbstractWidget> found = new ArrayList<>();
        for (GuiEventListener child : parent.children()) {
            if (child instanceof AbstractWidget widget) found.add(widget);
            if (child instanceof ContainerEventHandler container) found.addAll(widgets(container));
        }
        return found;
    }

    /** Lets some time pass for the weather, but not for the player. */
    static void hurry(ClientGameTestContext context, TestServerContext server, int ticks) {
        for (int done = 0; done < ticks; done += 100) {
            server.runOnServer(running -> FastForward.run(running, 100));
            context.waitTick();
        }
        // The client hears of it within a second, and lets the picture follow slowly.
        context.waitTicks(130);
    }

    /**
     * Waits until the land around the camera is there and drawn. The test framework waits for a square of chunks. A server
     * sends a circle, so with a normal view distance the corners would never come.
     */
    static void waitForLand(ClientGameTestContext context, TestSingleplayerContext world) {
        context.waitFor(minecraft -> {
            ChunkPos middle = minecraft.player.chunkPosition();
            int radius = minecraft.options.getEffectiveRenderDistance() - 1;
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x * x + z * z > radius * radius) continue;
                    if (minecraft.level.getChunkSource().getChunk(middle.x + x, middle.z + z, ChunkStatus.FULL, false) == null) return false;
                }
            }
            return true;
        }, PATIENCE);
        world.getClientWorld().waitForChunksRender(false, PATIENCE);
    }

    /** Gives the game time to redraw the land, but not forever: while it is snowing, there is always something new. */
    static void waitForQuiet(ClientGameTestContext context) {
        for (int i = 0; i < 60 && !context.computeOnClient(minecraft -> minecraft.levelRenderer.hasRenderedAllSections()); i++) context.waitTicks(10);
    }

    static void shaders(ClientGameTestContext context, SceneQuality quality) {
        context.runOnClient(minecraft -> ConfigFiles.chooseSceneQuality(quality));
    }

    /** Shows or hides everything that is drawn on top of the world. */
    static void display(ClientGameTestContext context, boolean visible) {
        context.runOnClient(minecraft -> minecraft.options.hideGui = !visible);
    }

    /** Takes the same picture without and with the built-in shaders. */
    static void compare(ClientGameTestContext context, String name, SceneQuality quality) {
        shaders(context, SceneQuality.OFF);
        large(context);
        context.waitTicks(3);
        picture(context, name + "-0-without");
        shaders(context, quality);
        int before = context.computeOnClient(minecraft -> SceneShaders.painted());
        long start = System.nanoTime();
        context.waitTicks(SHADERS_NEED);
        int painted = context.computeOnClient(minecraft -> SceneShaders.painted()) - before;
        double milliseconds = (System.nanoTime() - start) / 1e6 / Math.max(1, painted);
        System.out.printf("%s: %d pictures with %s shaders, %.0f ms each on this computer without a graphics card%n", name, painted, quality, milliseconds);
        picture(context, name + "-1-with");
        small(context);
        check(context.computeOnClient(minecraft -> SceneShaders.isActive()), name + ": the shaders have switched themselves off, see the log");
        // The clouds of the game without shaders need time until they are there again.
        shaders(context, SceneQuality.OFF);
        check(painted > 5, name + ": the shaders have drawn only " + painted + " pictures");
    }

    /** Takes a picture and makes sure that something can be seen on it. */
    static void picture(ClientGameTestContext context, String name) {
        Path file = context.takeScreenshot(name);
        try {
            BufferedImage image = ImageIO.read(file.toFile());
            int brightest = 0;
            int darkest = 255;
            for (int y = 0; y < image.getHeight(); y += 9) {
                for (int x = 0; x < image.getWidth(); x += 9) {
                    int rgb = image.getRGB(x, y);
                    int light = ((rgb >> 16 & 255) + (rgb >> 8 & 255) + (rgb & 255)) / 3;
                    brightest = Math.max(brightest, light);
                    darkest = Math.min(darkest, light);
                }
            }
            check(brightest - darkest > 6, name + ": the picture has only one colour");
        } catch (IOException problem) {
            throw new AssertionError("cannot read the picture " + file, problem);
        }
    }

    /** All mixins must have found their place, and the client must know the weather of the server. */
    static void checkConnections(ClientGameTestContext context) {
        String missing = context.computeOnClient(minecraft -> Hook.missing().toString());
        check(missing.equals("[]"), "these mixins never ran: " + missing);
        checkKeys(context);
        check(context.computeOnClient(minecraft -> ClientNature.get().isActive()), "the client has not heard of the weather");
    }

    /** None of the own keys may be used by Minecraft or by another mod that is here. */
    static void checkKeys(ClientGameTestContext context) {
        String doubles = context.computeOnClient(minecraft -> {
            StringBuilder found = new StringBuilder();
            for (KeyMapping own : minecraft.options.keyMappings) {
                if (!own.getName().startsWith("key.dynamicnature.")) continue;
                for (KeyMapping other : minecraft.options.keyMappings) {
                    // Debug keys only work together with F3.
                    if (other == own || other.getCategory() == KeyMapping.Category.DEBUG) continue;
                    if (other.getDefaultKey().equals(own.getDefaultKey())) found.append(own.getName()).append(" = ").append(other.getName()).append("; ");
                }
            }
            return found.toString();
        });
        check(doubles.isEmpty(), "keys are used twice: " + doubles);
    }

    static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
