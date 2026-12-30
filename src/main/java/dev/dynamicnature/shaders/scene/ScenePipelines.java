package dev.dynamicnature.shaders.scene;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.dynamicnature.DynamicNature;
import dev.dynamicnature.configuration.SceneQuality;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.RenderPipelines;

/**
 * The programs for the graphics card. A pipeline names the shader files and lists what they read: pictures ("samplers")
 * and blocks of numbers ("uniforms"). The lists must match the shader files, and a test checks that they do.
 */
final class ScenePipelines {
    private final List<RenderPipeline> all = new ArrayList<>();
    private final String folder;

    final RenderPipeline shadow;
    final RenderPipeline air;
    final RenderPipeline airBlur;
    final RenderPipeline clouds;
    final RenderPipeline cloudsBlur;
    final RenderPipeline world;
    final RenderPipeline glowPick;
    final RenderPipeline glowSideways;
    final RenderPipeline glowUpwards;
    final RenderPipeline finish;

    ScenePipelines(SceneQuality quality) {
        folder = "scene/" + quality.id() + "/";
        shadow = keep(RenderPipeline.builder()
                .withLocation(DynamicNature.id(folder + "shadow"))
                .withVertexShader(DynamicNature.id("core/shadow"))
                .withFragmentShader(DynamicNature.id("core/shadow"))
                .withSampler("BlockSampler")
                .withUniform("NatureLight", UniformType.UNIFORM_BUFFER)
                .withUniform("NatureSection", UniformType.UNIFORM_BUFFER)
                .withVertexFormat(DefaultVertexFormat.BLOCK, VertexFormat.Mode.QUADS)
                .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                .withDepthWrite(true)
                .withColorWrite(false)
                .withCull(false)
                .build());
        air = keep(screen("air", "air", "DepthSampler", "NoiseSampler", "SunMapSampler", "SkyMapSampler")
                .withShaderDefine("AIR_STEPS", quality.airSteps()).withShaderDefine("CORNER_SAMPLES", quality.cornerSamples()).build());
        airBlur = keep(screen("air_blur", "air_blur", "AirSampler", "DepthSampler").build());
        clouds = keep(screen("clouds", "clouds", "DepthSampler", "NoiseSampler", "BillowSampler")
                .withShaderDefine("CLOUD_STEPS", quality.cloudSteps()).build());
        cloudsBlur = keep(screen("clouds_blur", "clouds_blur", "CloudSampler").build());
        world = keep(screen("world", "world", "SceneSampler", "DepthSampler", "AirSampler", "CloudSampler", "NoiseSampler", "BillowSampler",
                "SunMapSampler", "SkyMapSampler").withUniform("Fog", UniformType.UNIFORM_BUFFER)
                .withShaderDefine("MIRROR_STEPS", quality.mirrorSteps()).build());
        glowPick = keep(screen("glow_pick", "glow_pick", "LitSampler").build());
        glowSideways = keep(screen("glow_sideways", "glow_blur", "GlowSampler").withShaderDefine("SIDEWAYS").build());
        glowUpwards = keep(screen("glow_upwards", "glow_blur", "GlowSampler").build());
        finish = keep(screen("finish", "finish", "LitSampler", "DepthSampler", "GlowSampler", "WideGlowSampler", "NoiseSampler", "BillowSampler").build());
    }

    /** A program that fills the whole picture. */
    private RenderPipeline.Builder screen(String name, String file, String... samplers) {
        RenderPipeline.Builder builder = RenderPipeline.builder(RenderPipelines.POST_PROCESSING_SNIPPET)
                .withLocation(DynamicNature.id(folder + name))
                .withVertexShader(DynamicNature.id("post/screen"))
                .withFragmentShader(DynamicNature.id("post/" + file))
                .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                .withUniform("NatureFrame", UniformType.UNIFORM_BUFFER)
                .withCull(false);
        for (String sampler : samplers) builder.withSampler(sampler);
        return builder;
    }

    private RenderPipeline keep(RenderPipeline pipeline) {
        all.add(pipeline);
        return pipeline;
    }

    /**
     * Hands all programs to the graphics driver. That takes a moment, and it is better to wait once here than in the
     * middle of the game.
     *
     * @throws IllegalStateException if the driver rejects one of them; the reason is in the log
     */
    void compile() {
        for (RenderPipeline pipeline : all) {
            if (!RenderSystem.getDevice().precompilePipeline(pipeline).isValid()) {
                throw new IllegalStateException("The graphics driver rejected " + pipeline.getLocation());
            }
        }
    }
}
