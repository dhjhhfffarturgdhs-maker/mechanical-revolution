package dev.dynamicnature.shaders.scene;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.framegraph.FramePass;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.RenderTargetDescriptor;
import com.mojang.blaze3d.resource.ResourceHandle;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.logging.LogUtils;
import dev.dynamicnature.DynamicNature;
import dev.dynamicnature.configuration.ClientSettings;
import dev.dynamicnature.configuration.SceneQuality;
import dev.dynamicnature.configuration.SceneSettings;
import dev.dynamicnature.localization.Messages;
import dev.dynamicnature.rendering.Hook;
import dev.dynamicnature.shaders.ShaderSupport;
import java.util.OptionalInt;
import java.util.function.Consumer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.state.LevelRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.slf4j.Logger;

/**
 * The shaders that belong to this mod. They need no other mod.
 *
 * <p>Minecraft first draws its picture as always. Before the hand and the menus are drawn on top, a mixin calls
 * this class. It sends the finished picture through several small programs, one after the other:</p>
 * <ol>
 *   <li>{@code shadow}: the world as the sun sees it, for the shadows</li>
 *   <li>{@code air}: mist, light shafts and dark corners, on a smaller picture</li>
 *   <li>{@code clouds}: clouds and northern lights, on a smaller picture</li>
 *   <li>{@code world}: puts light, shadow, water, puddles, clouds and mist together</li>
 *   <li>{@code glow}: everything bright, blurred</li>
 *   <li>{@code finish}: glow, colours of the season, drops on the view</li>
 * </ol>
 *
 * <p>Safety comes first: if anything goes wrong, the shaders switch themselves off, and the normal picture stays.</p>
 */
public final class SceneShaders {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final SceneShaders INSTANCE = new SceneShaders();
    private static final Identifier NOISE = DynamicNature.id("textures/effect/noise.png");
    private static final Identifier BILLOW = DynamicNature.id("textures/effect/billow.png");

    private static final int ROOF_PIXELS = 1024;
    private static final double ROOF_RADIUS = 112.0;
    private static final double ROOF_REACH = 320.0;
    private static final double SUN_REACH = 200.0;
    /** Ticks after which a finished map is drawn again. The sun moves slowly, and roofs change rarely. */
    private static final int SUN_PAUSE = 4;
    private static final int ROOF_PAUSE = 50;
    private static final double ROOF_MOVES = 24.0;
    private static final double FADE_IN = 1.0 / 20.0;

    private final SceneObserver observer = new SceneObserver();
    private final SceneFrame frame = new SceneFrame();
    /** The quality that failed. Another one may still work, so only this one stays off. */
    private SceneQuality broken = SceneQuality.OFF;
    private SceneQuality loaded = SceneQuality.OFF;
    private @Nullable ScenePipelines programs;
    private @Nullable MappableRingBuffer numbers;
    private @Nullable ShadowMap sunMap;
    private @Nullable ShadowMap roofMap;
    private int ticks;
    private int nextSunMap;
    private int nextRoofMap;
    private double ready;

    /** Pictures that were drawn without a problem since the game started. */
    private int painted;

    /**
     * The pictures between the steps. Minecraft lends them for one frame and reuses them afterwards.
     *
     * @param distances the picture whose depth is used. With "Improved Transparency", water is not in the main picture
     */
    private record Buffers(ResourceHandle<RenderTarget> main, ResourceHandle<RenderTarget> distances,
                           ResourceHandle<RenderTarget> airRaw, ResourceHandle<RenderTarget> air,
                           ResourceHandle<RenderTarget> cloudsRaw, ResourceHandle<RenderTarget> clouds, ResourceHandle<RenderTarget> lit,
                           ResourceHandle<RenderTarget> glow, ResourceHandle<RenderTarget> glowSwap,
                           ResourceHandle<RenderTarget> wideGlow, ResourceHandle<RenderTarget> wideSwap) {}

    private SceneShaders() {}

    /** Whether the shaders are drawing at the moment. They step aside for a shader pack of another mod. */
    public static boolean isActive() {
        SceneQuality quality = settings().quality();
        return quality.isOn() && quality != INSTANCE.broken && !ShaderSupport.isShaderPackActive();
    }

    /** Whether Minecraft's own clouds must be left out, because these shaders draw better ones. */
    public static boolean drawsClouds() {
        return isActive() && settings().clouds();
    }

    /** Called when the resource packs have changed: everything is loaded again, also after an error. */
    public static void reload() {
        INSTANCE.broken = SceneQuality.OFF;
        INSTANCE.loaded = SceneQuality.OFF;
    }

    public static void tick(ClientLevel level, Vec3 camera) {
        INSTANCE.ticks++;
        if (isActive()) INSTANCE.observer.tick(level, camera);
        INSTANCE.ready = Math.min(1.0, INSTANCE.ready + FADE_IN);
    }

    /** Called when a world is left. */
    public static void forget() {
        INSTANCE.observer.forget();
        INSTANCE.forgetMaps();
    }

    /** How many pictures these shaders have drawn so far. */
    public static int painted() {
        return INSTANCE.painted;
    }

    private static SceneSettings settings() {
        return ClientSettings.get().scene();
    }

    /**
     * Called by a mixin in every frame, after Minecraft has planned all steps of its own picture and before it draws them.
     * Adds one more step at the end of the plan, and tells which pictures that step needs.
     */
    public static void addTo(FrameGraphBuilder frame, LevelTargetBundle bundle, LevelRenderState state, DeltaTracker delta) {
        Hook.SHADERS.use();
        if (!isActive()) return;
        RenderTarget main = bundle.main.get();
        FramePass pass = frame.addPass("dynamicnature:scene");
        bundle.main = pass.readsAndWrites(bundle.main);
        ResourceHandle<RenderTarget> distances = bundle.main;
        if (bundle.translucent != null) {
            pass.reads(bundle.translucent);
            distances = bundle.translucent;
        }

        int divisor = settings().quality().airDivisor();
        RenderTargetDescriptor full = size(main, 1);
        RenderTargetDescriptor small = size(main, divisor);
        RenderTargetDescriptor quarter = size(main, 4);
        RenderTargetDescriptor eighth = size(main, 8);
        Buffers buffers = new Buffers(bundle.main, distances,
                pass.createsInternal("dynamicnature_air_raw", small), pass.createsInternal("dynamicnature_air", small),
                pass.createsInternal("dynamicnature_clouds_raw", small), pass.createsInternal("dynamicnature_clouds", small),
                pass.createsInternal("dynamicnature_lit", full),
                pass.createsInternal("dynamicnature_glow", quarter), pass.createsInternal("dynamicnature_glow_swap", quarter),
                pass.createsInternal("dynamicnature_wide_glow", eighth), pass.createsInternal("dynamicnature_wide_swap", eighth));
        float partialTick = delta.getGameTimeDeltaPartialTick(false);
        pass.executes(() -> INSTANCE.paint(buffers, state, partialTick));
    }

    private static RenderTargetDescriptor size(RenderTarget main, int divisor) {
        return new RenderTargetDescriptor(Math.max(1, main.width / divisor), Math.max(1, main.height / divisor), false, 0);
    }

    private void paint(Buffers pictures, LevelRenderState state, float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) return;
        try {
            SceneSettings settings = settings();
            load(settings.quality());
            observer.observe(frame, minecraft, level, state.cameraRenderState, partialTick, settings);
            if (SceneObserver.hasSky(level)) {
                paintMaps(minecraft, level, state.cameraRenderState.pos, settings);
            } else {
                forgetMaps();
            }
            draw(minecraft, pictures, state.cameraRenderState.pos, settings.quality());
            painted++;
        } catch (RuntimeException | LinkageError problem) {
            // A LinkageError means that another version of Minecraft or another mod has changed something this relies on.
            fail(minecraft, problem);
        }
    }

    private void load(SceneQuality quality) {
        if (loaded == quality && programs != null) return;
        unload();
        programs = new ScenePipelines(quality);
        programs.compile();
        numbers = new MappableRingBuffer(() -> "Dynamic Nature numbers", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, SceneFrame.BYTES);
        sunMap = new ShadowMap("sun", quality.shadowPixels(), quality.sectionsPerFrame(), ChunkSectionLayer.SOLID, ChunkSectionLayer.CUTOUT);
        roofMap = new ShadowMap("roofs", ROOF_PIXELS, quality.sectionsPerFrame(), ChunkSectionLayer.SOLID);
        loaded = quality;
        LOGGER.info("Built-in shaders are ready, quality {}", quality.id());
    }

    private void unload() {
        if (numbers != null) numbers.close();
        if (sunMap != null) sunMap.close();
        if (roofMap != null) roofMap.close();
        numbers = null;
        sunMap = null;
        roofMap = null;
        programs = null;
        loaded = SceneQuality.OFF;
        nextSunMap = 0;
        nextRoofMap = 0;
        ready = 0.0;
    }

    private void forgetMaps() {
        if (sunMap != null) sunMap.forget();
        if (roofMap != null) roofMap.forget();
        nextSunMap = 0;
        nextRoofMap = 0;
        ready = 0.0;
    }

    /** Keeps both maps fresh, but never works on more than one of them in the same frame. */
    private void paintMaps(Minecraft minecraft, ClientLevel level, Vec3 eyes, SceneSettings settings) {
        if (programs == null || sunMap == null || roofMap == null) return;
        if (roofMap.isBusy()) {
            roofMap.paint(minecraft, programs.shadow);
        } else if (sunMap.isBusy()) {
            boolean firstMap = sunMap.view() == null;
            sunMap.paint(minecraft, programs.shadow);
            if (firstMap) ready = 0.0;
        } else if (roofMap.view() == null || ticks >= nextRoofMap || roofMap.view().distanceTo(eyes.x, eyes.y, eyes.z) > ROOF_MOVES) {
            roofMap.begin(minecraft, level, new ShadowView(eyes.x, eyes.y, eyes.z, new Vector3f(0.0F, 1.0F, 0.0F), ROOF_RADIUS, ROOF_REACH));
            nextRoofMap = ticks + ROOF_PAUSE;
        } else if (settings.shadows() && ticks >= nextSunMap && observer.light().strength() > 0.0) {
            sunMap.begin(minecraft, level, new ShadowView(eyes.x, eyes.y, eyes.z, observer.light().direction(), settings.quality().shadowRadius(), SUN_REACH));
            nextSunMap = ticks + SUN_PAUSE;
        } else if (!settings.shadows() || observer.light().strength() <= 0.0) {
            sunMap.forget();
        }
    }

    private void draw(Minecraft minecraft, Buffers pictures, Vec3 eyes, SceneQuality quality) {
        if (programs == null || numbers == null || sunMap == null || roofMap == null) return;
        SceneObserver.describeMaps(frame, eyes, sunMap, roofMap, ready, quality);
        try (GpuBuffer.MappedView memory = RenderSystem.getDevice().createCommandEncoder().mapBuffer(numbers.currentBuffer(), false, true)) {
            frame.writeTo(memory.data());
        }

        GpuSampler smooth = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        GpuSampler exact = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        GpuSampler endless = RenderSystem.getSamplerCache().getRepeat(FilterMode.LINEAR);
        GpuTextureView noise = minecraft.getTextureManager().getTexture(NOISE).getTextureView();
        GpuTextureView billow = minecraft.getTextureManager().getTexture(BILLOW).getTextureView();
        GpuTextureView depth = pictures.distances().get().getDepthTextureView();
        if (depth == null) throw new IllegalStateException("The picture has no depth");
        GpuTextureView sunDepth = sunMap.depth();
        GpuTextureView roofDepth = roofMap.depth();
        Consumer<RenderPass> distance = pass -> pass.bindTexture("DepthSampler", depth, exact);
        Consumer<RenderPass> random = pass -> pass.bindTexture("NoiseSampler", noise, endless);
        Consumer<RenderPass> patterns = random.andThen(pass -> pass.bindTexture("BillowSampler", billow, endless));
        Consumer<RenderPass> maps = pass -> {
            pass.bindTexture("SunMapSampler", sunDepth, exact);
            pass.bindTexture("SkyMapSampler", roofDepth, exact);
        };

        fill("air", programs.air, pictures.airRaw(), distance.andThen(random).andThen(maps));
        fill("air blur", programs.airBlur, pictures.air(), picture("AirSampler", pictures.airRaw(), exact).andThen(distance));
        fill("clouds", programs.clouds, pictures.cloudsRaw(), distance.andThen(patterns));
        fill("clouds blur", programs.cloudsBlur, pictures.clouds(), picture("CloudSampler", pictures.cloudsRaw(), smooth));
        fill("world", programs.world, pictures.lit(), picture("SceneSampler", pictures.main(), smooth)
                .andThen(picture("AirSampler", pictures.air(), exact)).andThen(picture("CloudSampler", pictures.clouds(), smooth))
                .andThen(distance).andThen(patterns).andThen(maps));
        fill("glow", programs.glowPick, pictures.glow(), picture("LitSampler", pictures.lit(), smooth));
        fill("glow sideways", programs.glowSideways, pictures.glowSwap(), picture("GlowSampler", pictures.glow(), smooth));
        fill("glow upwards", programs.glowUpwards, pictures.glow(), picture("GlowSampler", pictures.glowSwap(), smooth));
        fill("wide glow sideways", programs.glowSideways, pictures.wideSwap(), picture("GlowSampler", pictures.glow(), smooth));
        fill("wide glow upwards", programs.glowUpwards, pictures.wideGlow(), picture("GlowSampler", pictures.wideSwap(), smooth));
        fill("finish", programs.finish, pictures.main(), picture("LitSampler", pictures.lit(), smooth)
                .andThen(picture("GlowSampler", pictures.glow(), smooth)).andThen(picture("WideGlowSampler", pictures.wideGlow(), smooth))
                .andThen(distance).andThen(patterns));
        numbers.rotate();
    }

    private static Consumer<RenderPass> picture(String sampler, ResourceHandle<RenderTarget> source, GpuSampler how) {
        return pass -> pass.bindTexture(sampler, source.get().getColorTextureView(), how);
    }

    /** Runs one program for every pixel of a picture. */
    private void fill(String name, RenderPipeline program, ResourceHandle<RenderTarget> target, Consumer<RenderPass> inputs) {
        if (numbers == null) return;
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "Dynamic Nature " + name, target.get().getColorTextureView(), OptionalInt.empty())) {
            pass.setPipeline(program);
            RenderSystem.bindDefaultUniforms(pass);
            pass.setUniform("NatureFrame", numbers.currentBuffer());
            inputs.accept(pass);
            pass.draw(0, 3);
        }
    }

    private void fail(Minecraft minecraft, Throwable problem) {
        broken = settings().quality();
        LOGGER.error("The built-in shaders do not work here and are switched off. The game goes on without them", problem);
        try {
            unload();
        } catch (RuntimeException | LinkageError second) {
            LOGGER.warn("Could not free the memory of the shaders", second);
        }
        if (minecraft.player != null) {
            minecraft.player.displayClientMessage(Messages.text("shaders_failed"), false);
        }
    }
}
