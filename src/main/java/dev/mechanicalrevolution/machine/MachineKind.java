package dev.mechanicalrevolution.machine;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.jetbrains.annotations.Nullable;

/**
 * All powered machines with their slots and the torque they need while working. The slots are described here once, so that
 * the block entity, the window and the encyclopedia can never disagree.
 */
public enum MachineKind {
	PRESS("press", "pressing", 1, 2, 60),
	SAW("saw", "sawing", 1, 3, 40),
	MIXER("mixer", "mixing", 6, 2, 45, Extra.FLUID_IN, Extra.FLUID_OUT),
	CRUSHER("crusher", "crushing", 1, 4, 110),
	FURNACE("industrial_furnace", "alloying", 3, 3, 15, Extra.FUEL),
	/** Uses the recipes of the industrial furnace. */
	ELECTRIC_FURNACE("electric_furnace", null, 3, 3, 0, Extra.ELECTRIC),
	WASHER("washing_machine", "washing", 1, 4, 25, Extra.FLUID_IN),
	CENTRIFUGE("centrifuge", "centrifuging", 1, 4, 70, Extra.FLUID_IN, Extra.FLUID_OUT),
	FORMER("metal_former", "forming", 1, 2, 90),
	GRINDER("industrial_grinder", "grinding", 1, 3, 55),
	CRAFTER("mechanical_crafter", null, 9, 3, 20, Extra.TEMPLATE),
	DRILL("drill", null, 0, 9, 80),
	HARVESTER("harvester", null, 0, 9, 35),
	DEPLOYER("deployer", null, 1, 9, 20, Extra.MODE),
	FILLER("filler", "filling", 1, 2, 20, Extra.FLUID_IN, Extra.FLUID_OUT),
	/** Its upper slot is for the thing on the assembly line, the lower one for what is added to it. */
	ASSEMBLER("assembler", "assembling", 2, 1, 35),
	FAN("fan", null, 0, 0, 25),
	BUILDER("builder", null, 10, 0, 45, Extra.PLAN, Extra.MODE),
	PUMP("mechanical_pump", null, 0, 0, 30);

	/** Special equipment of a machine. */
	private enum Extra {
		FLUID_IN, FLUID_OUT, FUEL, ELECTRIC, TEMPLATE, MODE, PLAN
	}

	/** What a slot is for. */
	public enum Role {
		INPUT, OUTPUT, FUEL,
		/** Holds a picture of an item instead of a real one. */
		TEMPLATE
	}

	/** One slot of the window. */
	public record Place(int index, int x, int y, Role role) {
	}

	private static final int SLOT = 18;

	private final String id;
	private final @Nullable String recipeType;
	private final int inputs;
	private final int outputs;
	private final double torque;
	private final List<Extra> extras;
	private final List<Place> places;

	MachineKind(String id, @Nullable String recipeType, int inputs, int outputs, double torque, Extra... extras) {
		this.id = id;
		this.recipeType = recipeType;
		this.inputs = inputs;
		this.outputs = outputs;
		this.torque = torque;
		this.extras = List.of(extras);
		places = List.copyOf(arrange());
	}

	/** Name of the block. */
	public String id() {
		return id;
	}

	/** Name of the recipe type, or null for machines that work on the world or use the recipes of another one. */
	public @Nullable String recipeType() {
		return recipeType;
	}

	/** The machine whose recipes it uses, usually itself. */
	public MachineKind cookbook() {
		return this == ELECTRIC_FURNACE ? FURNACE : this;
	}

	public int inputs() {
		return inputs;
	}

	public int outputs() {
		return outputs;
	}

	public int firstOutput() {
		return inputs;
	}

	/** Index of the fuel slot, or -1. */
	public int fuelSlot() {
		return extras.contains(Extra.FUEL) ? inputs + outputs : -1;
	}

	/** Index of the first template slot, or -1. */
	public int templateSlot() {
		return extras.contains(Extra.TEMPLATE) ? inputs + outputs : -1;
	}

	public int slotCount() {
		return places.size();
	}

	/** Whether it runs on electricity instead of a shaft. */
	public boolean isElectric() {
		return extras.contains(Extra.ELECTRIC);
	}

	/** Torque in N·m while working. */
	public double torque() {
		return torque;
	}

	public boolean takesFluid() {
		return extras.contains(Extra.FLUID_IN);
	}

	public boolean givesFluid() {
		return extras.contains(Extra.FLUID_OUT);
	}

	/** Whether the window shows an arrow from the input to the output. Other machines work on the world around them. */
	public boolean hasPath() {
		return inputs > 0 && !hasModes();
	}

	/** Whether the player can switch between two ways of working. */
	public boolean hasModes() {
		return extras.contains(Extra.MODE);
	}

	/** Positions of all slots in the window, in the order of the container. */
	public List<Place> places() {
		return places;
	}

	private List<Place> arrange() {
		List<Place> result = new ArrayList<>();

		if (extras.contains(Extra.TEMPLATE)) {
			grid(result, inputs, 68, 20, 3, Role.INPUT);
			grid(result, outputs, 146, 20, 1, Role.OUTPUT);
			grid(result, 9, 8, 20, 3, Role.TEMPLATE);
			return result;
		}

		if (extras.contains(Extra.PLAN)) {
			grid(result, 1, 12, 38, 1, Role.INPUT);
			grid(result, inputs - 1, 40, 20, 3, Role.INPUT);
			return result;
		}

		if (inputs == 0 || extras.contains(Extra.MODE)) {
			grid(result, inputs, 26, 38, 1, Role.INPUT);
			grid(result, outputs, 62, 20, 3, Role.OUTPUT);
			return result;
		}

		int columns = inputs > 3 ? 3 : 1;
		int rows = (inputs + columns - 1) / columns;
		boolean fuel = extras.contains(Extra.FUEL);
		grid(result, inputs, 62 - columns * SLOT + (inputs > 3 ? 18 : 0), 47 - rows * SLOT / 2, columns, Role.INPUT);
		int outputColumns = outputs > 3 ? 2 : 1;
		int outputRows = (outputs + outputColumns - 1) / outputColumns;
		grid(result, outputs, 112, 47 - outputRows * SLOT / 2, outputColumns, Role.OUTPUT);

		if (fuel) {
			result.add(new Place(result.size(), 80, 56, Role.FUEL));
		}

		return result;
	}

	private static void grid(List<Place> result, int count, int x, int y, int columns, Role role) {
		for (int i = 0; i < count; i++) {
			result.add(new Place(result.size(), x + i % columns * SLOT, y + i / columns * SLOT, role));
		}
	}

	@Override
	public String toString() {
		return name().toLowerCase(Locale.ROOT);
	}
}
