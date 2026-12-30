package dev.dynamicnature.test;

import dev.dynamicnature.configuration.ConfigFiles;
import dev.dynamicnature.configuration.SceneQuality;
import dev.dynamicnature.rendering.ClientNature;
import dev.dynamicnature.rendering.Hook;
import dev.dynamicnature.shaders.scene.SceneShaders;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;

/** What all tests in a real game window need. */
@SuppressWarnings("UnstableApiUsage")
final class Stage {
    /** Ticks until the shadow maps are drawn and faded in. */
    private static final int SHADERS_NEED = 45;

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
        context.runOnClient(minecraft -> {
            minecraft.options.renderDistance().set(chunks);
            minecraft.options.simulationDistance().set(5);
            minecraft.options.framerateLimit().set(260);
            minecraft.gui.getChat().clearMessages(true);
        });
        context.waitTicks(5);
    }

    /** Lets the server run through some time as fast as it can. Then the client hears what has become of the weather. */
    static void hurry(ClientGameTestContext context, TestServerContext server, int ticks) {
        server.runCommand("tick sprint " + ticks);
        context.waitTicks(3);
        for (int i = 0; i < 5000 && server.computeOnServer(running -> running.tickRateManager().isSprinting()); i++) context.waitTicks(5);
        server.runCommand("dn reload");
        context.waitTicks(60);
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
        check(context.computeOnClient(minecraft -> ClientNature.get().isActive()), "the client has not heard of the weather");
    }

    static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
