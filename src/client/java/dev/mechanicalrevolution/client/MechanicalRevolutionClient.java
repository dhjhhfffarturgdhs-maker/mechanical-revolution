package dev.mechanicalrevolution.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.client.gui.ItemExplanations;
import dev.mechanicalrevolution.client.gui.SettingsAccess;
import dev.mechanicalrevolution.client.render.BlockLayers;
import dev.mechanicalrevolution.config.ClientConfig;
import dev.mechanicalrevolution.config.ConfigFile;

/** Entry point for everything a dedicated server does not need: graphics, texts and personal settings. */
public final class MechanicalRevolutionClient implements ClientModInitializer {
	private static final ConfigFile<ClientConfig> CONFIG = new ConfigFile<>(
			FabricLoader.getInstance().getConfigDir().resolve(MechanicalRevolution.MOD_ID + "-client.json"),
			new ClientConfig());

	static {
		// Read together with this class, because the language files may be needed before onInitializeClient runs.
		CONFIG.load();
	}

	@Override
	public void onInitializeClient() {
		BlockLayers.initialize();
		ItemExplanations.initialize();
		SettingsAccess.initialize();
	}

	public static ClientConfig config() {
		return CONFIG.content();
	}

	public static void saveConfig() {
		CONFIG.save();
	}
}
