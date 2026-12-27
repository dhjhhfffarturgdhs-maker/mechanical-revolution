package dev.mechanicalrevolution.aviation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import dev.mechanicalrevolution.aviation.Blueprint.Cell;
import dev.mechanicalrevolution.aviation.Blueprint.Component;

/** Aircraft made of blocks the way players would build them. */
final class BuiltAircraft {
	private static final Map<Character, PartKind> LETTERS = Map.ofEntries(Map.entry('#', PartKind.AIRFRAME), Map.entry('C', PartKind.COCKPIT),
			Map.entry('S', PartKind.SEAT), Map.entry('W', PartKind.WING), Map.entry('a', PartKind.AILERON), Map.entry('T', PartKind.TAILPLANE),
			Map.entry('e', PartKind.ELEVATOR), Map.entry('F', PartKind.TAIL_FIN), Map.entry('r', PartKind.RUDDER),
			Map.entry('E', PartKind.PISTON_ENGINE), Map.entry('X', PartKind.TURBINE_ENGINE), Map.entry('p', PartKind.PROPELLER),
			Map.entry('P', PartKind.LARGE_PROPELLER), Map.entry('M', PartKind.MAIN_ROTOR), Map.entry('L', PartKind.LARGE_MAIN_ROTOR),
			Map.entry('t', PartKind.TAIL_ROTOR), Map.entry('o', PartKind.LANDING_GEAR), Map.entry('=', PartKind.LANDING_SKID),
			Map.entry('u', PartKind.PONTOON), Map.entry('f', PartKind.FUEL_TANK), Map.entry('B', PartKind.ENVELOPE), Map.entry('K', PartKind.CARGO),
			Map.entry('O', PartKind.DRIVE_WHEEL));

	private final List<Component> parts = new ArrayList<>();

	/**
	 * Adds a layer. The first row is the nose, the middle column is the centre line.
	 *
	 * @param nose place of the first row
	 */
	BuiltAircraft layer(int y, int nose, String... rows) {
		for (int row = 0; row < rows.length; row++) {
			int middle = rows[row].length() / 2;

			for (int column = 0; column < rows[row].length(); column++) {
				PartKind kind = LETTERS.get(rows[row].charAt(column));

				if (kind != null) {
					Cell front = kind == PartKind.TAIL_ROTOR ? new Cell(1, 0, 0) : kind.isMainRotor() ? new Cell(0, 1, 0) : new Cell(0, 0, 1);
					// Seen from above with the nose at the top, left is left.
					parts.add(Component.of(kind, new Cell(middle - column, y, nose - row), front));
				}
			}
		}

		return this;
	}

	/** Hangs a load under the rotor or the wing. */
	void load(double kilograms) {
		if (kilograms > 0) {
			parts.add(new Component(PartKind.CARGO, new Cell(0, -1, -1), new Cell(0, 0, 1), kilograms));
		}
	}

	Blueprint blueprint() {
		return new Blueprint(parts);
	}

	/** One engine, about 750 kg, eleven blocks wide. The aircraft of the tutorial. */
	static BuiltAircraft trainer() {
		return new BuiltAircraft()
				.layer(0, 4,
						"     p     ",
						"     E     ",
						"     f     ",
						"WWWWW#WWWWW",
						"aaWWWCWWWaa",
						"     #     ",
						"     #     ",
						"     #     ",
						"   TT#TT   ",
						"   ee#ee   ")
				.layer(1, -4, "F", "r")
				.layer(2, -4, "F", "r")
				.layer(-1, 3, " o ", "   ", "   ", "o o");
	}

	/** Two engines in front of the wings, two passengers. */
	static BuiltAircraft twin() {
		return new BuiltAircraft()
				.layer(0, 4,
						"   p   #   p   ",
						"   E   #   E   ",
						"   #   f   #   ",
						"WWWWWWWCWWWWWWW",
						"WWWWWWWSWWWWWWW",
						"aaaWWWWSWWWWaaa",
						"       #       ",
						"       #       ",
						"       #       ",
						"       #       ",
						"    TTT#TTT    ",
						"    eee#eee    ")
				.layer(1, -6, "F", "r")
				.layer(2, -6, "F", "r")
				.layer(3, -6, "F", "r")
				.layer(-1, 3, "    o    ", "         ", "         ", "         ", " o     o ");
	}

	/** The trainer on four pontoons. */
	static BuiltAircraft seaplane() {
		BuiltAircraft result = trainer();
		result.parts.removeIf(part -> part.kind() == PartKind.LANDING_GEAR);
		return result.layer(-1, 2, "u u", "u u", "# #", "u u", "u u");
	}

	static BuiltAircraft helicopter() {
		return new BuiltAircraft()
				.layer(0, 1, "C", "#", "#", "#", "#", "#", "#", "Ft")
				.layer(1, 1, "#", "X", "f")
				.layer(2, 0, "M")
				.layer(-1, 1, "= =", "###", "= =");
	}

	/** Two rotors that turn against each other instead of a tail rotor. */
	static BuiltAircraft tandem() {
		return new BuiltAircraft()
				.layer(0, 5, "C", "#", "#", "S", "#", "f", "S", "#", "#", "#", "#")
				.layer(1, 4, "X", " ", " ", " ", " ", " ", " ", " ", "X")
				.layer(2, 4, "M", " ", " ", " ", " ", " ", " ", " ", "M")
				.layer(-1, 4, "o o", "   ", "   ", "   ", "   ", "   ", "   ", "   ", "o o");
	}

	/** A small open car with one engine on four wheels. */
	static BuiltAircraft car() {
		return new BuiltAircraft().layer(0, 2, "#E#", "#f#", "#C#", "###", "#S#").layer(-1, 2, "O O", "   ", "   ", "   ", "O O");
	}

	/** A heavy truck with six wheels and a turbine. */
	static BuiltAircraft truck() {
		return new BuiltAircraft().layer(0, 2, "#C#", "#X#", "#f#", "KKK", "KKK", "KKK", "KKK")
				.layer(-1, 2, "O#O", " # ", " # ", " # ", "O#O", " # ", "O#O");
	}

	/** A flat boat on six pontoons with a propeller at the stern. */
	static BuiltAircraft boat() {
		return new BuiltAircraft().layer(0, 3, " # ", "#C#", "#S#", "#f#", "###", " # ").layer(1, -1, "E", "p").layer(-1, 3, "u u", "u u", "   ", "   ", "u u", "u u");
	}

	/** A hollow envelope of 7 by 5 by 13 blocks with a small gondola and two engines at its sides. */
	static BuiltAircraft airship() {
		BuiltAircraft result = new BuiltAircraft()
				.layer(0, 3, "  #  ", " #C# ", "p#f#p", "E###E", "  #  ")
				.layer(-1, 2, "o o", "   ", "   ", " o ")
				.layer(1, 2, " # ", "   ", "   ", " # ");

		for (int y = 2; y <= 6; y++) {
			String full = "BBBBBBB";
			String edge = " BBBBB ";
			String open = "B     B";
			boolean shell = y == 2 || y == 6;
			String[] rows = new String[13];

			for (int row = 0; row < rows.length; row++) {
				boolean end = row == 0 || row == rows.length - 1;
				rows[row] = shell || end ? shell && end ? edge : full : open;
			}

			result.layer(y, 6, rows);
		}

		// Tail surfaces behind the envelope.
		result.layer(4, -7, "TT BBB TT".replace("BBB", "#F#"), "ee  r  ee");
		result.layer(5, -7, "F", "r").layer(3, -7, "F", "r");
		return result;
	}
}
