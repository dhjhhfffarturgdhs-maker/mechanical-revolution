package dev.dynamicnature.rendering;

import com.mojang.blaze3d.platform.InputConstants;
import dev.dynamicnature.DynamicNature;
import dev.dynamicnature.configuration.ClientSettings;
import dev.dynamicnature.configuration.ConfigFiles;
import dev.dynamicnature.configuration.SceneQuality;
import dev.dynamicnature.configuration.gui.NatureConfigScreen;
import dev.dynamicnature.localization.Messages;
import dev.dynamicnature.particles.ParticleBudget;
import dev.dynamicnature.registry.ModEntities;
import dev.dynamicnature.shaders.scene.SceneShaders;
import dev.dynamicnature.temperature.LocalClimate;
import dev.dynamicnature.tornado.TornadoEntity;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.phys.Vec3;

/** Connects the client side of the mod with the game and keeps the order in which the effects run. */
public final class ClientEvents {
    private static final SceneryRefresh SCENERY = new SceneryRefresh();
    private static final TornadoEffects TORNADOES = new TornadoEffects();
    private static final Soundscape SOUNDS = new Soundscape();
    /** After this many ticks in a world every hook must have been used at least once. */
    private static final int CHECK_HOOKS_AFTER = 200;

    private static final KeyMapping.Category KEYS = KeyMapping.Category.register(DynamicNature.id("main"));
    /** Three keys side by side that neither Minecraft nor Iris nor Mechanical Revolution uses. */
    private static final KeyMapping TOGGLE_SHADERS = new KeyMapping("key.dynamicnature.switch_shaders", InputConstants.KEY_Y, KEYS);
    private static final KeyMapping TOGGLE_HUD = new KeyMapping("key.dynamicnature.switch_panel", InputConstants.KEY_U, KEYS);
    private static final KeyMapping OPEN_SETTINGS = new KeyMapping("key.dynamicnature.open_settings", InputConstants.KEY_I, KEYS);

    private static SceneQuality lastQuality = SceneQuality.MEDIUM;
    private static boolean inWorld;
    private static int ticks;

    private ClientEvents() {}

    public static void register() {
        KeyBindingHelper.registerKeyBinding(OPEN_SETTINGS);
        KeyBindingHelper.registerKeyBinding(TOGGLE_HUD);
        KeyBindingHelper.registerKeyBinding(TOGGLE_SHADERS);

        SeasonalFoliage.register();
        LeaningPlant.register();
        EntityRenderers.register(ModEntities.TORNADO, TornadoRenderer::new);
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, DynamicNature.id("body"), NatureHud::renderBody);
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, DynamicNature.id("panel"), NatureHud::renderPanel);
        ResourceManagerReloadListener reload = resources -> SceneShaders.reload();
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloader(DynamicNature.id("shaders"), reload);

        ClientTickEvents.START_CLIENT_TICK.register(ParticleBudget::refill);
        ClientTickEvents.END_CLIENT_TICK.register(ClientEvents::afterTick);
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((minecraft, level) -> enterWorld());
        TornadoEntity.setClientTick(ClientEvents::onTornado);
    }

    /** Runs after the world has moved: first the weather is computed, then everything that depends on it. */
    private static void afterTick(Minecraft minecraft) {
        if (ticks++ % ConfigFiles.CHECK_INTERVAL == 0) ConfigFiles.checkClient();
        handleKeys(minecraft);
        ClientLevel level = minecraft.level;
        if (level == null && inWorld) leaveWorld();
        if (level == null || minecraft.player == null || minecraft.isPaused()) return;
        prepare(minecraft);

        Vec3 camera = camera(minecraft);
        TORNADOES.finishTick();
        ClientNature.get().tick(level, camera);
        SCENERY.tick(minecraft, level);
        AmbientEffects.tick(minecraft, level, camera);
        SceneShaders.tick(level, camera);
        ClientWind.tick(minecraft.player);
        SOUNDS.tick(minecraft, level);
        NatureHud.tick();
    }

    /** Makes sure that the own rain renderer is in place. Another mod may have replaced it, or the game was reloaded. */
    private static void prepare(Minecraft minecraft) {
        if (!(minecraft.levelRenderer.weatherEffectRenderer instanceof PrecipitationRenderer)) {
            minecraft.levelRenderer.weatherEffectRenderer = new PrecipitationRenderer();
        }
        if (minecraft.player.tickCount == CHECK_HOOKS_AFTER) Hook.report();
    }

    private static void handleKeys(Minecraft minecraft) {
        while (TOGGLE_HUD.consumeClick()) NatureHud.toggle();
        while (TOGGLE_SHADERS.consumeClick()) toggleShaders(minecraft);
        while (OPEN_SETTINGS.consumeClick()) {
            if (minecraft.screen == null) minecraft.setScreen(new NatureConfigScreen(null));
        }
    }

    /** Switches between "off" and the quality that was used last. */
    private static void toggleShaders(Minecraft minecraft) {
        SceneQuality current = ClientSettings.get().scene().quality();
        if (current.isOn()) lastQuality = current;
        SceneQuality chosen = current.isOn() ? SceneQuality.OFF : lastQuality;
        ConfigFiles.chooseSceneQuality(chosen);
        if (minecraft.player != null) minecraft.player.displayClientMessage(Messages.shaders(chosen), true);
    }

    private static void onTornado(TornadoEntity tornado) {
        TORNADOES.tick(tornado);
        SOUNDS.hear(tornado, camera(Minecraft.getInstance()));
    }

    private static Vec3 camera(Minecraft minecraft) {
        return minecraft.gameRenderer.getMainCamera().position();
    }

    /** Called before the first packet about the new world arrives. Everything that is known belongs to the old one. */
    private static void enterWorld() {
        leaveWorld();
        inWorld = true;
    }

    private static void leaveWorld() {
        inWorld = false;
        ClientNature.get().forget();
        LocalClimate.forgetZones();
        SceneShaders.forget();
        SCENERY.reset();
        SOUNDS.silence();
        NatureHud.reset();
    }
}
