package dev.mechanicalrevolution.client.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.server.packs.resources.ResourceManager;

import dev.mechanicalrevolution.client.localization.ModTranslations;

/** Lets the mod use its own language, independent of the language of the game. */
@Mixin(ClientLanguage.class)
abstract class ClientLanguageMixin {
	@Inject(method = "loadFrom", at = @At("HEAD"))
	private static void mechanicalRevolution$loadTexts(ResourceManager resources, List<String> languages,
			boolean rightToLeft, CallbackInfoReturnable<ClientLanguage> info) {
		ModTranslations.load(resources, languages);
	}

	@Inject(method = "getOrDefault", at = @At("HEAD"), cancellable = true)
	private void mechanicalRevolution$findText(String key, String fallback, CallbackInfoReturnable<String> info) {
		String text = ModTranslations.find(key);

		if (text != null) {
			info.setReturnValue(text);
		}
	}

	@Inject(method = "has", at = @At("HEAD"), cancellable = true)
	private void mechanicalRevolution$hasText(String key, CallbackInfoReturnable<Boolean> info) {
		if (ModTranslations.find(key) != null) {
			info.setReturnValue(true);
		}
	}
}
