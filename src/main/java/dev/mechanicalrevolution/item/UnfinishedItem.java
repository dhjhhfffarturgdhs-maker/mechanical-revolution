package dev.mechanicalrevolution.item;

import java.util.function.Consumer;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import dev.mechanicalrevolution.MechanicalRevolution;
import dev.mechanicalrevolution.registry.ModComponents;

/** Something that travels along an assembly line. It remembers how many steps it has behind it. */
public class UnfinishedItem extends Item {
	private static final int FULL_BAR = 13;
	private static final int BRASS = 0xD9A441;

	private final int steps;

	/**
	 * @param steps number of steps until it is finished, the last one included
	 */
	public UnfinishedItem(Properties properties, int steps) {
		super(properties.component(ModComponents.ASSEMBLY_STEP, 1));
		this.steps = steps;
	}

	/** How many steps an item has behind it, or 0 for everything that has nothing to do with assembly lines. */
	public static int step(ItemStack stack) {
		return stack.getOrDefault(ModComponents.ASSEMBLY_STEP, 0);
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		return true;
	}

	@Override
	public int getBarWidth(ItemStack stack) {
		return Math.clamp(Math.round((float) FULL_BAR * step(stack) / steps), 1, FULL_BAR);
	}

	@Override
	public int getBarColor(ItemStack stack) {
		return BRASS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		lines.accept(Component.translatable("message." + MechanicalRevolution.MOD_ID + ".unfinished.progress", step(stack), steps));
	}
}
