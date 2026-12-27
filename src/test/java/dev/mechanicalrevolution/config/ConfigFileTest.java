package dev.mechanicalrevolution.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.mechanicalrevolution.localization.LanguageChoice;

class ConfigFileTest {
	@TempDir
	Path folder;

	private Path path;

	@BeforeEach
	void choosePath() {
		path = folder.resolve("config").resolve("test.json");
	}

	private ClientConfig load() {
		ConfigFile<ClientConfig> file = new ConfigFile<>(path, new ClientConfig());
		file.load();
		return file.content();
	}

	private void write(String text) throws IOException {
		Files.createDirectories(path.getParent());
		Files.writeString(path, text);
	}

	@Test
	void createsTheFileWithDefaults() throws IOException {
		ClientConfig config = load();
		assertEquals(LanguageChoice.AUTO, config.language());
		assertTrue(config.itemExplanations());
		assertTrue(Files.readString(path).contains("\"language\": \"auto\""));
	}

	@Test
	void remembersChanges() {
		ConfigFile<ClientConfig> file = new ConfigFile<>(path, new ClientConfig());
		file.load();
		file.content().setLanguage(LanguageChoice.RUSSIAN);
		file.content().setItemExplanations(false);
		file.save();

		ClientConfig again = load();
		assertEquals(LanguageChoice.RUSSIAN, again.language());
		assertFalse(again.itemExplanations());
		assertFalse(Files.exists(path.resolveSibling("test.json.tmp")), "no temporary files stay behind");
	}

	@Test
	void aWrongEntryOnlyResetsItself() throws IOException {
		write("{\"language\": 7, \"itemExplanations\": false, \"somethingElse\": [1, 2]}");
		ClientConfig config = load();
		assertEquals(LanguageChoice.AUTO, config.language());
		assertFalse(config.itemExplanations());
	}

	@Test
	void aBrokenFileIsKeptForItsOwner() throws IOException {
		write("{\"language\": \"ru_ru\", ");
		assertEquals(LanguageChoice.AUTO, load().language());
		assertEquals("{\"language\": \"ru_ru\", ", Files.readString(path.resolveSibling("test.json.broken")));
		assertTrue(Files.readString(path).contains("auto"));

		write("[]");
		load();
		assertEquals("[]", Files.readString(path.resolveSibling("test.json.broken")));
	}
}
