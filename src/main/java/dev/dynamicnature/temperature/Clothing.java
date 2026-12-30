package dev.dynamicnature.temperature;

import dev.dynamicnature.registry.ModTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * How well somebody is dressed.
 *
 * <p>Which clothes are warm is not written here but in the item tags {@code warm_clothing}, {@code light_warm_clothing}
 * and {@code cool_clothing}, so a data pack can add the armour of any other mod.</p>
 *
 * @param cold degrees of additional cold the clothes can take
 * @param heat degrees of additional heat the clothes can take; negative for thick clothes
 */
public record Clothing(double cold, double heat) {
    private static final double WARM = 9.0;
    private static final double LIGHT = 5.0;
    private static final double COOL = 6.0;

    public static Clothing of(LivingEntity wearer) {
        double cold = 0.0;
        double heat = 0.0;
        for (Part part : Part.values()) {
            ItemStack stack = wearer.getItemBySlot(part.slot);
            if (stack.isEmpty()) continue;
            if (stack.is(ModTags.WARM_CLOTHING)) {
                cold += WARM * part.share;
                heat -= 3.0 * part.share;
            } else if (stack.is(ModTags.LIGHT_WARM_CLOTHING)) {
                cold += LIGHT * part.share;
                heat -= 1.2 * part.share;
            } else if (stack.is(ModTags.COOL_CLOTHING)) {
                heat += COOL * part.share;
            }
        }
        return new Clothing(cold, heat);
    }

    /** A coat covers more of the body than boots, so it counts more. The shares add up to 4. */
    private enum Part {
        HEAD(EquipmentSlot.HEAD, 0.9),
        CHEST(EquipmentSlot.CHEST, 1.4),
        LEGS(EquipmentSlot.LEGS, 1.1),
        FEET(EquipmentSlot.FEET, 0.6);

        private final EquipmentSlot slot;
        private final double share;

        Part(EquipmentSlot slot, double share) {
            this.slot = slot;
            this.share = share;
        }
    }
}
