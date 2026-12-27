package dev.mechanicalrevolution.client.guide;

import java.io.Reader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.jetbrains.annotations.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import dev.mechanicalrevolution.MechanicalRevolution;

/** All pages and pictures of the encyclopedia, read when it is opened for the first time. */
final class GuideLibrary {
	/** A group of pages with a tab of its own. */
	record Category(String id, Identifier icon) {
		ItemStack iconStack() {
			return GuidePage.stack(icon);
		}
	}

	private static @Nullable GuideLibrary instance;

	private final List<Category> categories = new ArrayList<>();
	private final Map<String, GuidePage> pages = new LinkedHashMap<>();
	private final Map<String, JsonObject> sources = new HashMap<>();
	private final Map<String, GuideScene> scenes = new HashMap<>();
	private final Map<Identifier, GuidePage> byItem = new HashMap<>();

	private GuideLibrary() {
	}

	static GuideLibrary get() {
		if (instance == null) {
			instance = new GuideLibrary();
			instance.load();
		}

		return instance;
	}

	private void load() {
		Identifier file = MechanicalRevolution.id("guide/library.json");

		try (Reader reader = Minecraft.getInstance().getResourceManager().openAsReader(file)) {
			read(JsonParser.parseReader(reader).getAsJsonObject());
		} catch (Exception exception) {
			// The game must not stop because of a damaged resource pack.
			MechanicalRevolution.LOGGER.error("Could not read the encyclopedia", exception);
		}
	}

	private void read(JsonObject json) {
		for (JsonElement element : json.getAsJsonArray("categories")) {
			JsonObject category = element.getAsJsonObject();
			categories.add(new Category(category.get("id").getAsString(), Identifier.parse(category.get("icon").getAsString())));
		}

		for (JsonElement element : json.getAsJsonArray("pages")) {
			JsonObject page = element.getAsJsonObject();
			GuidePage read = new GuidePage(page.get("id").getAsString(), page.get("category").getAsString(),
					Identifier.parse(page.get("icon").getAsString()), page.get("titled").getAsBoolean(),
					strings(page.getAsJsonArray("items")).stream().map(Identifier::parse).toList(), strings(page.getAsJsonArray("sections")),
					strings(page.getAsJsonArray("steps")), strings(page.getAsJsonArray("scenes")), strings(page.getAsJsonArray("related")));
			pages.put(read.id(), read);
			read.items().forEach(item -> byItem.put(item, read));
		}

		json.getAsJsonObject("scenes").entrySet().forEach(entry -> sources.put(entry.getKey(), entry.getValue().getAsJsonObject()));
	}

	private static List<String> strings(JsonArray array) {
		List<String> result = new ArrayList<>();
		array.forEach(element -> result.add(element.getAsString()));
		return List.copyOf(result);
	}

	List<Category> categories() {
		return categories;
	}

	/** The page for players who open the encyclopedia for the first time, or null when it could not be read. */
	@Nullable GuidePage first() {
		return pages.values().stream().findFirst().orElse(null);
	}

	/** A page by its own name or by the name of a block or item it explains. */
	@Nullable GuidePage find(String name) {
		GuidePage page = pages.get(name);
		return page != null ? page : byItem.get(name.contains(":") ? Identifier.parse(name) : MechanicalRevolution.id(name));
	}

	@Nullable GuidePage explaining(Identifier item) {
		return byItem.get(item);
	}

	List<String> pageNames() {
		return List.copyOf(pages.keySet());
	}

	List<GuidePage> pagesOf(String category) {
		return pages.values().stream().filter(page -> page.category().equals(category)).toList();
	}

	/** Pages that contain a word, the best ones first. */
	List<GuidePage> search(String query) {
		String wanted = query.strip().toLowerCase(Locale.ROOT);
		Map<GuidePage, Integer> ranks = new LinkedHashMap<>();
		pages.values().forEach(page -> ranks.put(page, page.rank(wanted)));
		return pages.values().stream().filter(page -> ranks.get(page) > 0).sorted(Comparator.comparingInt((GuidePage page) -> -ranks.get(page))).toList();
	}

	/** Scenes are only built when somebody looks at them. */
	@Nullable GuideScene scene(String name) {
		JsonObject source = sources.get(name);
		return source == null ? null : scenes.computeIfAbsent(name, key -> GuideScene.read(source));
	}
}
