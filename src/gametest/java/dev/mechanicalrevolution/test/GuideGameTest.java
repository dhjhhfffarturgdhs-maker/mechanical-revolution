package dev.mechanicalrevolution.test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;

import net.fabricmc.fabric.api.gametest.v1.GameTest;

import dev.mechanicalrevolution.blockentity.KineticBlockEntity;
import dev.mechanicalrevolution.registry.ModBlocks;

/**
 * Builds pictures of the encyclopedia in the real game. Whatever turns in a picture has to turn here too, with the same speed
 * and in the same direction.
 */
public class GuideGameTest {
	/** Ticks each picture stands when all of them are set up one after the other. */
	private static final int SHOW = 40;

	/** One block of a picture. */
	record Placed(BlockPos pos, BlockState state, double speed) {
	}

	private static JsonObject scenes() {
		String file = "/assets/mechanical_revolution/guide/library.json";

		try (Reader reader = new InputStreamReader(Objects.requireNonNull(ModBlocks.class.getResourceAsStream(file)), StandardCharsets.UTF_8)) {
			return JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("scenes");
		} catch (IOException exception) {
			throw new IllegalStateException(exception);
		}
	}

	/** Reads a picture and moves it so that its lowest corner is at the given place. */
	static List<Placed> scene(String name, BlockPos corner) {
		JsonArray painted = scenes().getAsJsonObject(name).getAsJsonArray("blocks");
		List<Placed> blocks = new ArrayList<>();
		int[] least = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE};

		for (JsonElement element : painted) {
			for (int axis = 0; axis < 3; axis++) {
				least[axis] = Math.min(least[axis], element.getAsJsonArray().get(axis).getAsInt());
			}
		}

		for (JsonElement element : painted) {
			JsonArray entry = element.getAsJsonArray();
			String kind = entry.get(3).getAsString();
			Block block = kind.equals("~water") ? Blocks.WATER : BuiltInRegistries.BLOCK.getValue(Identifier.parse(kind));
			// The test has no power station, but the creative motor turns the same way.
			BlockState state = (block == ModBlocks.ELECTRIC_MOTOR ? ModBlocks.CREATIVE_MOTOR : block).defaultBlockState();

			for (String pair : entry.get(4).getAsString().split(",")) {
				if (pair.contains("=")) {
					state = with(state, pair.split("=")[0], pair.split("=")[1]);
				}
			}

			blocks.add(new Placed(corner.offset(entry.get(0).getAsInt() - least[0], entry.get(1).getAsInt() - least[1],
					entry.get(2).getAsInt() - least[2]), state, entry.get(5).getAsDouble()));
		}

		return blocks;
	}

	/** Sets up one picture after the other. Every block has to stay where it is painted, and nothing may fall off. */
	@GameTest(maxTicks = 5000, structure = "mechanical_revolution_test:airfield", skyAccess = true)
	public void everyPictureCanBeBuilt(GameTestHelper helper) {
		List<String> names = List.copyOf(scenes().keySet());
		List<String> faults = new ArrayList<>();

		for (int index = 0; index < names.size(); index++) {
			String name = names.get(index);
			List<Placed> blocks = new ArrayList<>(scene(name, new BlockPos(4, 2, 4)));
			// Without its shore the water of a lake would run over the whole field.
			blocks.removeIf(placed -> placed.state.is(Blocks.WATER));
			blocks.sort(Comparator.comparingInt(placed -> placed.pos.getY()));
			helper.runAfterDelay(1 + index * SHOW, () -> setUp(helper, blocks));
			helper.runAfterDelay((index + 1) * SHOW, () -> {
				for (Placed placed : blocks) {
					BlockState found = helper.getBlockState(placed.pos);

					if (!found.is(placed.state.getBlock())) {
						faults.add(name + ": " + placed.state + " has become " + found);
					}
				}

				AABB field = new AABB(helper.absolutePos(BlockPos.ZERO)).minmax(new AABB(helper.absolutePos(new BlockPos(23, 20, 23))));
				helper.getLevel().getEntitiesOfClass(Entity.class, field).forEach(Entity::discard);
				// The upper ones first, so that nothing falls down.
				blocks.reversed().forEach(placed -> helper.setBlock(placed.pos, Blocks.AIR));
			});
		}

		helper.runAfterDelay((names.size() + 1) * SHOW, () -> {
			helper.assertTrue(faults.isEmpty(), String.join("; ", faults));
			helper.succeed();
		});
	}

	private static void setUp(GameTestHelper helper, List<Placed> blocks) {
		for (Placed placed : blocks) {
			if (placed.state.is(BlockTags.RAILS) && helper.getBlockState(placed.pos.below()).isAir()) {
				helper.setBlock(placed.pos.below(), Blocks.GRAVEL);
			}

			helper.setBlock(placed.pos, placed.state);
		}

		// What hangs on a wall may have come before the wall.
		for (Placed placed : blocks) {
			if (helper.getBlockState(placed.pos).isAir()) {
				helper.setBlock(placed.pos, placed.state);
			}
		}
	}

	private static BlockState with(BlockState state, String name, String value) {
		return with(state, Objects.requireNonNull(state.getBlock().getStateDefinition().getProperty(name), name), value);
	}

	private static <T extends Comparable<T>> BlockState with(BlockState state, Property<T> property, String value) {
		return state.setValue(property, property.getValue(value).orElseThrow());
	}

	private static void turnsAsPainted(GameTestHelper helper, String name) {
		List<Placed> blocks = scene(name, new BlockPos(1, 2, 1));
		blocks.forEach(placed -> helper.setBlock(placed.pos, placed.state));
		helper.succeedWhen(() -> {
			Map<BlockPos, KineticBlockEntity> turning = new LinkedHashMap<>();

			for (Placed placed : blocks) {
				// An accumulator belongs to the same family as machines, but nothing in it turns.
				if (!placed.state.is(ModBlocks.ACCUMULATOR)
						&& helper.getLevel().getBlockEntity(helper.absolutePos(placed.pos)) instanceof KineticBlockEntity kinetic) {
					turning.put(placed.pos, kinetic);
				}
			}

			double motor = turning.values().iterator().next().rpm();
			helper.assertTrue(Math.abs(motor) > 30, "the motor only reaches " + motor + " RPM");

			for (Placed placed : blocks) {
				if (turning.containsKey(placed.pos)) {
					double expected = motor * placed.speed;
					double actual = turning.get(placed.pos).rpm();
					helper.assertTrue(Math.abs(actual - expected) < 0.04 * Math.abs(expected) + 1,
							name + ": " + placed.state + " turns at " + actual + " instead of " + expected + " RPM");
				}
			}
		});
	}

	@GameTest(maxTicks = 200)
	public void shafts(GameTestHelper helper) {
		turnsAsPainted(helper, "shaft_line");
	}

	@GameTest(maxTicks = 200)
	public void smallGears(GameTestHelper helper) {
		turnsAsPainted(helper, "gears_small");
	}

	@GameTest(maxTicks = 200)
	public void differentGears(GameTestHelper helper) {
		turnsAsPainted(helper, "gears_ratio");
	}

	@GameTest(maxTicks = 200)
	public void largeGears(GameTestHelper helper) {
		turnsAsPainted(helper, "gears_large");
	}

	@GameTest(maxTicks = 200)
	public void chains(GameTestHelper helper) {
		turnsAsPainted(helper, "chain");
	}

	@GameTest(maxTicks = 200)
	public void gearbox(GameTestHelper helper) {
		turnsAsPainted(helper, "gearbox_line");
	}

	@GameTest(maxTicks = 200)
	public void corner(GameTestHelper helper) {
		turnsAsPainted(helper, "corner");
	}

	@GameTest(maxTicks = 200)
	public void reverser(GameTestHelper helper) {
		turnsAsPainted(helper, "reverser_line");
	}

	@GameTest(maxTicks = 200)
	public void sensor(GameTestHelper helper) {
		turnsAsPainted(helper, "sensor_line");
	}

	@GameTest(maxTicks = 200)
	public void flywheel(GameTestHelper helper) {
		turnsAsPainted(helper, "flywheel_line");
	}

	@GameTest(maxTicks = 200)
	public void clutch(GameTestHelper helper) {
		turnsAsPainted(helper, "clutch_line");
	}

	@GameTest(maxTicks = 200)
	public void brake(GameTestHelper helper) {
		turnsAsPainted(helper, "brake_line");
	}

	@GameTest(maxTicks = 200)
	public void conveyor(GameTestHelper helper) {
		turnsAsPainted(helper, "conveyor_line");
	}

	@GameTest(maxTicks = 200)
	public void displayBoard(GameTestHelper helper) {
		turnsAsPainted(helper, "board_scene");
	}

	@GameTest(maxTicks = 200)
	public void filler(GameTestHelper helper) {
		turnsAsPainted(helper, "filler_line");
	}

	@GameTest(maxTicks = 200)
	public void builder(GameTestHelper helper) {
		turnsAsPainted(helper, "builder_scene");
	}
}
