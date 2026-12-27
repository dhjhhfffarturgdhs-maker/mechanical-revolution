package dev.mechanicalrevolution.power;

/** Everything that only takes electricity, with the watts it needs. The devices and the encyclopedia read them from here. */
public enum Appliance {
	LAMP("electric_lamp", 60),
	FURNACE("electric_furnace", 3000),
	BOARD("display_board", 40),
	TERMINAL("stock_terminal", 100),
	PACKER("packer", 100),
	CAMERA("camera", 30),
	MONITOR("monitor", 100);

	private final String id;
	private final double watts;

	Appliance(String id, double watts) {
		this.id = id;
		this.watts = watts;
	}

	/** Name of the block. */
	public String id() {
		return id;
	}

	public double watts() {
		return watts;
	}
}
