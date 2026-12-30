package dev.dynamicnature.rendering;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.dynamicnature.DynamicNature;
import dev.dynamicnature.shaders.ShaderSupport;
import dev.dynamicnature.shaders.scene.SceneShaders;
import dev.dynamicnature.tornado.TornadoEntity;
import dev.dynamicnature.tornado.TornadoField;
import dev.dynamicnature.util.Colors;
import dev.dynamicnature.util.Maths;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.phys.AABB;

/**
 * Draws the funnel of a tornado.
 *
 * <p>There is no model file. Every frame the funnel is calculated anew: rings of points, one above the other, joined to
 * a skin. Three such skins of different width turn inside each other at different speeds, and this makes the funnel look
 * deep and alive. It bends, it sways, and it grows down from the cloud when the tornado is born.</p>
 */
public final class TornadoRenderer extends EntityRenderer<TornadoEntity, TornadoRenderer.State> {
    private static final Identifier TEXTURE = DynamicNature.id("textures/entity/tornado.png");
    /** Like Minecraft's own way of drawing transparent creatures, only with less fog. */
    private static final RenderType FUNNEL = RenderType.create("dynamicnature_funnel",
            RenderSetup.builder(RenderPipelines.register(RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET)
                            .withLocation(DynamicNature.id("pipeline/funnel"))
                            .withFragmentShader(DynamicNature.id("core/funnel"))
                            .withSampler("Sampler1")
                            .withBlend(BlendFunction.TRANSLUCENT)
                            .withCull(false)
                            .build()))
                    .withTexture("Sampler0", TEXTURE)
                    .useLightmap()
                    .useOverlay()
                    .sortOnUpload()
                    .createRenderSetup());
    /** Shader packs of other mods only know the ways of drawing that Minecraft has itself. */
    private static final RenderType FUNNEL_FOR_SHADER_PACKS = RenderTypes.entityTranslucent(TEXTURE);

    /** The visible funnel is narrower than the ring of the strongest wind, most of all at the ground. */
    private static final double WIDTH_AT_GROUND = 0.42;
    private static final double WIDTH_AT_CLOUD = 0.88;
    /** The picture is repeated this many times around the funnel. The number of segments must be a multiple of it. */
    private static final int REPEAT = 4;
    private static final double FAR = 130.0;
    /** How many blocks of the funnel are hidden in the clouds. */
    private static final double IN_THE_CLOUDS = 12.0;
    /** The funnel is stretched at most this much to reach the clouds. */
    private static final double LONGEST = 1.7;

    /** One of the skins: its width, opacity, turning speed and how strongly it is twisted. */
    private record Skin(double width, double opacity, double spin, double twist) {}

    private static final Skin[] SKINS = {
            new Skin(0.60, 0.98, 0.34, 5.2),
            new Skin(0.82, 0.82, 0.25, 4.1),
            new Skin(1.05, 0.46, 0.17, 3.0)
    };

    public TornadoRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    /** Everything the drawing needs. It is filled once per frame, so that drawing never has to touch the world. */
    public static final class State extends EntityRenderState {
        private double core;
        private double height;
        private double strength;
        private double touchdown;
        private double time;
        private double distance;
        private double phase;
        private boolean softTop;
    }

    /** The funnel hangs from the clouds, and they are not always at the same height above the ground. */
    static double visibleHeight(TornadoEntity tornado) {
        double own = tornado.scale().height();
        double clouds = Minecraft.getInstance().gameRenderer.getMainCamera().attributeProbe().getValue(EnvironmentAttributes.CLOUD_HEIGHT, 1.0F);
        return Maths.clamp(clouds + IN_THE_CLOUDS - tornado.getY(), own * 0.75, own * LONGEST);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(TornadoEntity tornado, State state, float partialTick) {
        super.extractRenderState(tornado, state, partialTick);
        state.core = tornado.scale().coreRadius();
        state.height = visibleHeight(tornado);
        // The built-in shaders draw their clouds around the top. Without them it has to dissolve by itself.
        state.softTop = !SceneShaders.drawsClouds();
        state.strength = tornado.strength(partialTick);
        state.touchdown = tornado.touchdown(partialTick);
        state.time = tornado.tickCount + partialTick;
        state.distance = Math.sqrt(state.distanceToCameraSq);
        state.phase = tornado.getId() * 1.7;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, poseStack, collector, camera);
        if (state.strength < 0.02 || state.touchdown < 0.02) return;

        // Far away nobody can count the corners, so there are fewer of them.
        boolean far = state.distance > FAR;
        int segments = far ? 12 : 24;
        int rings = far ? 12 : 26;
        int skins = far ? 2 : SKINS.length;
        RenderType type = ShaderSupport.isShaderPackActive() ? FUNNEL_FOR_SHADER_PACKS : FUNNEL;
        for (int i = 0; i < skins; i++) {
            Skin skin = SKINS[i];
            collector.submitCustomGeometry(poseStack, type, (pose, vertices) -> drawSkin(state, skin, segments, rings, pose, vertices));
        }
    }

    private static void drawSkin(State state, Skin skin, int segments, int rings, PoseStack.Pose pose, VertexConsumer vertices) {
        // Level 0 is the ground, level 1 the cloud. While the funnel is growing, its lower part is still missing.
        double lowest = 1.0 - state.touchdown;
        for (int ring = 0; ring < rings; ring++) {
            double lower = Maths.lerp((double) ring / rings, lowest, 1.0);
            double upper = Maths.lerp((double) (ring + 1) / rings, lowest, 1.0);
            float vLower = 1.0F - (float) (ring % 6) / 6.0F;
            float vUpper = vLower - 1.0F / 6.0F;
            int colorLower = color(state, skin, lower, lowest);
            int colorUpper = color(state, skin, upper, lowest);
            for (int segment = 0; segment < segments; segment++) {
                int perPicture = segments / REPEAT;
                float u0 = (float) (segment % perPicture) / perPicture;
                float u1 = u0 + 1.0F / perPicture;
                double a0 = segment * Maths.TWO_PI / segments;
                double a1 = (segment + 1) * Maths.TWO_PI / segments;
                corner(state, skin, pose, vertices, a0, lower, u0, vLower, colorLower);
                corner(state, skin, pose, vertices, a1, lower, u1, vLower, colorLower);
                corner(state, skin, pose, vertices, a1, upper, u1, vUpper, colorUpper);
                corner(state, skin, pose, vertices, a0, upper, u0, vUpper, colorUpper);
            }
        }
    }

    private static void corner(State state, Skin skin, PoseStack.Pose pose, VertexConsumer vertices,
                               double angle, double level, float u, float v, int color) {
        // Counter-clockwise from above, the same direction as the wind in TornadoField.
        double turned = angle - state.time * skin.spin - level * skin.twist;
        double bulge = 1.0 + 0.10 * Math.sin(angle * 3.0 + state.time * 0.11 + level * 9.0);
        double radius = TornadoField.radiusAt(level, state.core) * Maths.lerp(level, WIDTH_AT_GROUND, WIDTH_AT_CLOUD) * skin.width * bulge * Maths.lerp(state.strength, 0.35, 1.0);
        double nx = Math.cos(turned);
        double nz = Math.sin(turned);
        double x = nx * radius + bend(state, level, 0.0);
        double z = nz * radius + bend(state, level, 2.1);
        vertices.addVertex(pose, (float) x, (float) (level * state.height), (float) z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(state.lightCoords)
                .setNormal(pose, (float) nx, 0.25F, (float) nz);
    }

    /** Lets the middle of the funnel swing like a rope that is fixed at both ends. */
    private static double bend(State state, double level, double offset) {
        double free = Math.sin(level * Math.PI);
        // Thin tornadoes swing like a rope, wide ones stand almost upright.
        double swing = Math.min(state.core, 3.5 + state.core * 0.25);
        return free * swing * (1.1 * Math.sin(state.time * 0.021 + level * 2.6 + state.phase + offset)
                + 0.45 * Math.sin(state.time * 0.057 + level * 5.3 + offset * 2.0));
    }

    /**
     * Brown with dust near the ground, where it stands in front of the bright horizon, and pale above, where the clouds
     * behind it are dark. The ends fade out softly.
     */
    private static int color(State state, Skin skin, double level, double lowest) {
        int body = Colors.lerpRgb(Maths.smooth(0.0, 0.45, level), 0xFF4E4236, 0xFF6C6D6B);
        body = Colors.lerpRgb(Maths.smooth(0.40, 1.0, level), body, 0xFF8E9294);
        double foot = lowest > 0.01 ? Maths.smooth(lowest, lowest + 0.12, level) : 1.0;
        double top = state.softTop ? Maths.smooth(1.0, 0.74, level) : 1.0;
        double alpha = 255.0 * skin.opacity * foot * top * Maths.smooth(0.0, 0.35, state.strength);
        return Colors.argb(alpha, Colors.red(body), Colors.green(body), Colors.blue(body));
    }

    /** The visible size, which is much larger than the box that the entity has in the game. */
    @Override
    protected AABB getBoundingBoxForCulling(TornadoEntity tornado) {
        double radius = TornadoField.radiusAt(1.0, tornado.scale().coreRadius()) + tornado.scale().coreRadius() * 2.0;
        return new AABB(tornado.getX() - radius, tornado.getY() - 2.0, tornado.getZ() - radius,
                tornado.getX() + radius, tornado.getY() + tornado.scale().height() * LONGEST, tornado.getZ() + radius);
    }
}
