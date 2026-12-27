package dev.mechanicalrevolution.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Loads and saves settings as JSON.
 *
 * @param <T> the settings kept in the file
 */
public final class ConfigFile<T extends ConfigFile.Content> {
	private static final Logger LOGGER = LoggerFactory.getLogger("mechanical_revolution/config");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	/** Settings that know how to turn themselves into JSON and back. */
	public interface Content {
		/** Takes over all valid entries and keeps the current value of everything else. */
		void read(JsonObject json);

		void write(JsonObject json);
	}

	private final Path path;
	private final T content;

	/**
	 * @param content settings filled with their default values
	 */
	public ConfigFile(Path path, T content) {
		this.path = path;
		this.content = content;
	}

	public T content() {
		return content;
	}

	/** Reads the file if there is one, then writes it back so that new settings show up in it. */
	public void load() {
		if (Files.exists(path)) {
			try {
				if (JsonParser.parseString(Files.readString(path)) instanceof JsonObject json) {
					content.read(json);
				} else {
					setAside("it does not contain a JSON object");
				}
			} catch (IOException exception) {
				LOGGER.warn("Could not read {}, using default settings", path, exception);
				return;
			} catch (JsonParseException exception) {
				setAside(exception.getMessage());
			}
		}

		save();
	}

	/** Keeps a broken file next to the new one, so that nobody loses their settings to a typing mistake. */
	private void setAside(String reason) {
		Path copy = path.resolveSibling(path.getFileName() + ".broken");
		LOGGER.warn("{} is damaged ({}). It was renamed to {} and default settings are used", path, reason, copy);

		try {
			Files.move(path, copy, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException exception) {
			LOGGER.warn("Could not rename {}", path, exception);
		}
	}

	/** Writes to a temporary file first, so that a crash cannot leave half a file behind. */
	public void save() {
		JsonObject json = new JsonObject();
		content.write(json);
		Path temporary = path.resolveSibling(path.getFileName() + ".tmp");

		try {
			Files.createDirectories(path.toAbsolutePath().getParent());
			Files.writeString(temporary, GSON.toJson(json) + System.lineSeparator());
			Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException exception) {
			LOGGER.warn("Could not save {}", path, exception);
		}
	}
}
