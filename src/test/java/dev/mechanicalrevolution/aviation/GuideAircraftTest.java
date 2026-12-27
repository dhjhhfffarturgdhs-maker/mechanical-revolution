package dev.mechanicalrevolution.aviation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import dev.mechanicalrevolution.aviation.Blueprint.Cell;
import dev.mechanicalrevolution.aviation.Blueprint.Component;
import dev.mechanicalrevolution.power.CombustionEngine;

/** The vehicles shown in the encyclopedia have to work, because players build exactly these. */
class GuideAircraftTest {
	/** What AircraftPlan calculates for blocks as hard as our machines. */
	private static final double MACHINE_MASS = 25 + 25 * 3.0;

	static Blueprint fromGuide(String scene) throws IOException {
		Path library = Path.of("src/main/resources/assets/mechanical_revolution/guide/library.json");
		JsonObject scenes = JsonParser.parseString(Files.readString(library)).getAsJsonObject().getAsJsonObject("scenes");
		List<Component> parts = new ArrayList<>();

		for (JsonElement entry : scenes.getAsJsonObject(scene).getAsJsonArray("blocks")) {
			JsonArray block = entry.getAsJsonArray();

			if (block.get(3).getAsString().startsWith("minecraft:") || block.get(3).getAsString().endsWith("train_station")) {
				continue;
			}

			String name = block.get(3).getAsString().replace("mechanical_revolution:", "").replace("aircraft_tank", "fuel_tank").replace("red_envelope", "envelope")
					.replace("passenger_seat", "seat");
			name = name.endsWith("_airframe") ? "airframe" : name;
			boolean cargo = name.equals("steel_container") || name.equals("drill");
			PartKind kind = cargo ? PartKind.CARGO : PartKind.valueOf(name.toUpperCase(Locale.ROOT));
			Cell front = kind == PartKind.TAIL_ROTOR ? new Cell(-1, 0, 0) : kind.isMainRotor() ? new Cell(0, 1, 0) : new Cell(0, 0, 1);
			// The nose points north in the pictures, so left is west.
			Cell cell = new Cell(-block.get(0).getAsInt(), block.get(1).getAsInt(), -block.get(2).getAsInt());
			parts.add(cargo ? new Component(kind, cell, front, MACHINE_MASS) : Component.of(kind, cell, front));
		}

		return new Blueprint(parts);
	}

	@ParameterizedTest
	@CsvSource({"trainer, AIRPLANE", "helicopter, HELICOPTER", "airship, AIRSHIP", "car, CAR", "miner, CAR", "boat, BOAT"})
	void picturesShowVehiclesThatWork(String scene, PreflightCheck.Type type) throws IOException {
		PreflightCheck check = PreflightCheck.of(fromGuide(scene), 1);
		System.out.println(scene + " " + check.lines());
		assertEquals(type, check.type());
		assertTrue(check.lines().stream().allMatch(line -> line.level() == PreflightCheck.Level.GOOD || line.level() == PreflightCheck.Level.INFO),
				"nothing to complain about: " + check.lines());
	}

	@Test
	void theTrainOfTheLessonClimbsEverySlope() throws IOException {
		Blueprint train = fromGuide("train");
		double mass = train.parts().values().stream().mapToDouble(Component::mass).sum();
		List<CombustionEngine.Design> engines = train.parts().values().stream().map(Component::kind).filter(PartKind::isEngine).map(Blueprint::engine).toList();
		PreflightCheck check = PreflightCheck.ofTrain(mass, engines, 1, (int) train.count(PartKind.FUEL_TANK), 1);
		System.out.println("train " + check.lines());
		assertEquals(PreflightCheck.Type.TRAIN, check.type());
		assertTrue(check.isReady());
		assertEquals(4, train.count(PartKind.RAIL_BOGIE));
		assertEquals(2, train.count(PartKind.COUPLER));
	}

	@Test
	void theLessonPromisesTheRightNumbers() throws IOException {
		PreflightCheck check = PreflightCheck.of(fromGuide("trainer"), 1);
		assertEquals("775", check.line("mass").value());
		assertEquals("24", check.line("balance_good").value());
	}
}
