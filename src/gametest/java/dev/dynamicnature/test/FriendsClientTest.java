package dev.dynamicnature.test;

import dev.dynamicnature.configuration.SceneQuality;
import dev.dynamicnature.shaders.ShaderSupport;
import dev.dynamicnature.shaders.scene.SceneShaders;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

/**
 * Plays together with Sodium and Iris. While a shader pack is active, the built-in shaders must step aside, and afterwards
 * they must come back. Without these two mods, the test has nothing to do.
 */
@SuppressWarnings("UnstableApiUsage")
public class FriendsClientTest implements FabricClientGameTest {
    private static final String PACK = "DynamicNatureTest";

    @Override
    public void runTest(ClientGameTestContext context) {
        if (!FabricLoader.getInstance().isModLoaded("iris") || !FabricLoader.getInstance().isModLoaded("sodium")) {
            System.out.println("The test with Sodium and Iris is skipped, because they are not here");
            return;
        }
        System.out.println("playing with " + FabricLoader.getInstance().getAllMods().stream().map(ModContainer::getMetadata)
                .filter(mod -> !mod.getId().startsWith("fabric") && !mod.getType().equals("builtin"))
                .map(mod -> mod.getName() + " " + mod.getVersion()).sorted().toList());
        writeShaderPack();
        Scenery.visit(context, (scenery, server) -> {
            Stage.checkConnections(context);
            String found = context.computeOnClient(minecraft -> ShaderSupport.detectedName().orElse("nothing"));
            Stage.check(found.equals("Iris API"), "the mod has found " + found);

            scenery.go(scenery.west(), 2);
            scenery.weather("autumn", 50, "clear 0.4", 8000, 1200);
            scenery.picture("friends-autumn", SceneQuality.MEDIUM);

            Stage.shaders(context, SceneQuality.MEDIUM);
            scenery.weather("summer", 50, "thunderstorm 0.8", 6000, 1200);
            switchPack(context, true);
            Stage.check(context.computeOnClient(minecraft -> ShaderSupport.isShaderPackActive()), "the shader pack is not active");
            Stage.check(!context.computeOnClient(minecraft -> SceneShaders.isActive()), "the built-in shaders do not step aside");
            Stage.check(context.computeOnClient(minecraft -> ShaderSupport.useCompatibleEffects()), "the effects do not get simpler");
            Stage.large(context);
            context.waitTicks(20);
            Stage.picture(context, "friends-shader-pack-storm");
            Stage.small(context);

            server.runCommand("dn weather tornado 1 60");
            server.runCommand("summon dynamicnature:tornado " + scenery.west().ahead(60.0));
            context.waitTicks(400);
            Stage.large(context);
            context.waitTicks(10);
            Stage.picture(context, "friends-shader-pack-tornado");
            Stage.small(context);
            server.runCommand("kill @e[type=dynamicnature:tornado]");

            switchPack(context, false);
            Stage.check(context.computeOnClient(minecraft -> SceneShaders.isActive()), "the built-in shaders do not come back");
            Stage.picture(context, "friends-built-in-again");
        });
    }

    /** Uses the public API of Iris, and one method that is not public to choose the pack. */
    private static void switchPack(ClientGameTestContext context, boolean on) {
        context.runOnClient(minecraft -> {
            try {
                Object config = Class.forName("net.irisshaders.iris.Iris").getMethod("getIrisConfig").invoke(null);
                config.getClass().getMethod("setShaderPackName", String.class).invoke(config, PACK);
                Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                Object settings = api.getMethod("getConfig").invoke(api.getMethod("getInstance").invoke(null));
                Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig").getMethod("setShadersEnabledAndApply", boolean.class).invoke(settings, on);
            } catch (ReflectiveOperationException problem) {
                throw new AssertionError("cannot switch the shader pack", problem);
            }
        });
        context.waitTicks(60);
    }

    /** A very small shader pack. It makes the picture red when Minecraft tells it that it is raining. */
    private static void writeShaderPack() {
        Path folder = FabricLoader.getInstance().getGameDir().resolve("shaderpacks").resolve(PACK).resolve("shaders");
        try {
            Files.createDirectories(folder);
            Files.writeString(folder.resolve("gbuffers_basic.vsh"), """
                    #version 120
                    varying vec4 tint;
                    void main() {
                        gl_Position = ftransform();
                        tint = gl_Color;
                    }
                    """);
            Files.writeString(folder.resolve("gbuffers_basic.fsh"), """
                    #version 120
                    varying vec4 tint;
                    void main() {
                        gl_FragData[0] = tint;
                    }
                    """);
            Files.writeString(folder.resolve("gbuffers_textured.vsh"), """
                    #version 120
                    varying vec2 place;
                    varying vec2 light;
                    varying vec4 tint;
                    void main() {
                        gl_Position = ftransform();
                        place = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
                        light = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;
                        tint = gl_Color;
                    }
                    """);
            Files.writeString(folder.resolve("gbuffers_textured.fsh"), """
                    #version 120
                    uniform sampler2D gtexture;
                    uniform sampler2D lightmap;
                    varying vec2 place;
                    varying vec2 light;
                    varying vec4 tint;
                    void main() {
                        vec4 color = texture2D(gtexture, place) * tint * texture2D(lightmap, light);
                        if (color.a < 0.1) discard;
                        gl_FragData[0] = color;
                    }
                    """);
            Files.writeString(folder.resolve("final.vsh"), """
                    #version 120
                    varying vec2 place;
                    void main() {
                        gl_Position = ftransform();
                        place = gl_MultiTexCoord0.st;
                    }
                    """);
            Files.writeString(folder.resolve("final.fsh"), """
                    #version 120
                    uniform sampler2D colortex0;
                    uniform float rainStrength;
                    varying vec2 place;
                    void main() {
                        vec3 color = texture2D(colortex0, place).rgb;
                        gl_FragColor = vec4(color * mix(vec3(1.0), vec3(1.3, 0.7, 0.7), rainStrength), 1.0);
                    }
                    """);
        } catch (IOException problem) {
            throw new AssertionError("cannot write the shader pack", problem);
        }
    }
}
