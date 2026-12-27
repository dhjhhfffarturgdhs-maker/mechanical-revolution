package dev.mechanicalrevolution.registry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.MenuType;

import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.logistics.FilterMenu;
import dev.mechanicalrevolution.machine.MachineMenu;

/** Types of all windows with item slots. */
public final class ModMenus {
	public static final MenuType<MachineMenu> MACHINE = Registry.register(BuiltInRegistries.MENU, MechanicalRevolution.id("machine"),
			new ExtendedScreenHandlerType<>(MachineMenu::new, MachineMenu.Opening.CODEC));

	public static final MenuType<FilterMenu> FILTER = Registry.register(BuiltInRegistries.MENU, MechanicalRevolution.id("filter"),
			new ExtendedScreenHandlerType<>(FilterMenu::new, BlockPos.STREAM_CODEC));

	private ModMenus() {
	}

	/** Loads this class so that everything above is registered. */
	public static void initialize() {
	}
}
