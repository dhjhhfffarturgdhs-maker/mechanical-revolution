package dev.mechanicalrevolution.client.localization;

import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.locale.Language;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.client.MechanicalRevolutionClient;
import dev.mechanicalrevolution.localization.LanguageChoice;

/**
 * The texts of this mod in the language chosen in its settings.
 *
 * <p>Minecraft can only show one language at a time. This class keeps the mod's own language file ready, and
 * {@code ClientLanguageMixin} asks it first whenever a text is needed. Texts of the game and of other mods are not
 * affected.
 */
public final class ModTranslations {
	private static volatile Map<String, String> texts = Map.of();

	private ModTranslations() {
	}

	/**
	 * Reads the language file again. Called whenever Minecraft loads its own languages.
	 *
	 * @param gameLanguages language codes the game is about to load; the last one is the player's choice
	 */
	public static void load(ResourceManager resources, List<String> gameLanguages) {
		LanguageChoice choice = MechanicalRevolutionClient.config().language();
		String code = choice.resolve(gameLanguages.isEmpty() ? null : gameLanguages.getLast());
		Map<String, String> loaded = new HashMap<>();

		// Resource packs may replace single texts, so files of all packs are read, the most important one last.
		for (Resource resource : resources.getResourceStack(MechanicalRevolution.id("lang/" + code + ".json"))) {
			try (InputStream stream = resource.open()) {
				Language.loadFromJson(stream, loaded::put);
			} catch (Exception exception) {
				MechanicalRevolution.LOGGER.warn("Could not read the language file {}", code, exception);
			}
		}

		texts = Map.copyOf(loaded);
	}

	/** The mod's text for a key, or null when the key belongs to the game or another mod. */
	public static @Nullable String find(String key) {
		return texts.get(key);
	}

	/** Switches the language of the mod at once and remembers the choice. */
	public static void choose(LanguageChoice choice) {
		MechanicalRevolutionClient.config().setLanguage(choice);
		MechanicalRevolutionClient.saveConfig();

		// Reloading only the languages takes a fraction of a second and makes every text on screen refresh itself.
		Minecraft minecraft = Minecraft.getInstance();
		minecraft.getLanguageManager().onResourceManagerReload(minecraft.getResourceManager());
	}
}
