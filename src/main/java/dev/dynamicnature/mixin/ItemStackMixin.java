package dev.dynamicnature.mixin;

import dev.dynamicnature.temperature.TemperatureSystem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Notices when a player has finished eating or drinking something, while it is still in the hand. */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
    @Inject(method = "finishUsingItem", at = @At("HEAD"))
    private void dynamicnature$warmOrCool(Level level, LivingEntity eater, CallbackInfoReturnable<ItemStack> result) {
        if (eater instanceof ServerPlayer player) TemperatureSystem.onConsumed(player, (ItemStack) (Object) this);
    }
}
