package dev.dynamicnature;

import com.mojang.logging.LogUtils;
import dev.dynamicnature.configuration.ConfigFiles;
import dev.dynamicnature.networking.Network;
import dev.dynamicnature.registry.ModEntities;
import dev.dynamicnature.registry.ModItems;
import dev.dynamicnature.registry.ModParticles;
import dev.dynamicnature.registry.ModSounds;
import dev.dynamicnature.simulation.NatureEvents;
import dev.dynamicnature.temperature.TemperatureSystem;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;

/**
 * The entrance of the mod. Fabric finds the name of this class in {@code fabric.mod.json} and calls it once at startup.
 *
 * <p>Nothing happens here except introducing the parts of the mod to the game. A good place to start reading is
 * {@link dev.dynamicnature.simulation.NatureSimulation}, the heart of everything.</p>
 */
public final class DynamicNature implements ModInitializer {
    public static final String MOD_ID = "dynamicnature";
    public static final Logger LOGGER = LogUtils.getLogger();

    @Override
    public void onInitialize() {
        ModSounds.register();
        ModParticles.register();
        ModEntities.register();
        ModItems.register();

        ConfigFiles.loadCommon();
        Network.register();
        TemperatureSystem.register();
        NatureEvents.register();
        LOGGER.info("Dynamic Nature is ready");
    }

    /** Makes a name that belongs to this mod, for example {@code dynamicnature:tornado}. */
    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
