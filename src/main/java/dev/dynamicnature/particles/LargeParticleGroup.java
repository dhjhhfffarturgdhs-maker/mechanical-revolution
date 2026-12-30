package dev.dynamicnature.particles;

import net.fabricmc.fabric.api.client.particle.v1.ParticleRendererRegistry;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.QuadParticleGroup;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.ParticleGroupRenderState;
import net.minecraft.world.phys.AABB;

/**
 * Draws particles that are many blocks wide, such as storm clouds.
 *
 * <p>Minecraft leaves out a particle as soon as its centre is outside the picture. Nobody notices that with a spark, but
 * a whole cloud would suddenly vanish at the edge of the screen. This group looks at the full size instead.</p>
 */
final class LargeParticleGroup extends QuadParticleGroup {
    static final ParticleRenderType TYPE = new ParticleRenderType("dynamicnature:large");
    /** No particle of this mod reaches further than this from its centre. */
    private static final double REACH = 45.0;

    private LargeParticleGroup(ParticleEngine engine) {
        super(engine, TYPE);
    }

    static void register() {
        ParticleRendererRegistry.register(TYPE, LargeParticleGroup::new);
    }

    @Override
    public ParticleGroupRenderState extractRenderState(Frustum frustum, Camera camera, float partialTick) {
        return super.extractRenderState(new WideFrustum(frustum), camera, partialTick);
    }

    /** The visible area, but a point also counts as visible if something large around it would be. */
    private static final class WideFrustum extends Frustum {
        private WideFrustum(Frustum original) {
            super(original);
        }

        @Override
        public boolean pointInFrustum(double x, double y, double z) {
            return isVisible(new AABB(x - REACH, y - REACH, z - REACH, x + REACH, y + REACH, z + REACH));
        }
    }
}
