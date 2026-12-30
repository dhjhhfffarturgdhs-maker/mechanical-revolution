package dev.dynamicnature;

import dev.dynamicnature.configuration.ConfigFiles;
import dev.dynamicnature.particles.NatureParticles;
import dev.dynamicnature.rendering.ClientEvents;
import dev.dynamicnature.rendering.ClientNature;
import dev.dynamicnature.shaders.ShaderSupport;
import dev.dynamicnature.simulation.NatureView;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;

/** The entrance of the client part. Fabric only calls it on computers that have a screen, never on a dedicated server. */
public final class DynamicNatureClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ConfigFiles.loadClient();
        NatureView.setClientSource(ClientNature::view);
        ClientNature.get().listen();
        NatureParticles.register();
        ClientEvents.register();
        // Shader mods are only asked when all mods have finished their own start.
        ClientLifecycleEvents.CLIENT_STARTED.register(minecraft -> ShaderSupport.detect());
    }
}
