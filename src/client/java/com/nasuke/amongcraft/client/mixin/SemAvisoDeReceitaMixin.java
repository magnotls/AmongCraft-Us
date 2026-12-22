package com.nasuke.amongcraft.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.gui.components.toasts.RecipeToast;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;

/** Esconde o aviso "Nova receita desbloqueada" (aparece ao receber a faca e a corneta e polui o vídeo). */
@Mixin(ToastManager.class)
abstract class SemAvisoDeReceitaMixin {
	@Inject(method = "addToast", at = @At("HEAD"), cancellable = true)
	private void amongcraft$semReceita(Toast aviso, CallbackInfo ci) {
		if (aviso instanceof RecipeToast) ci.cancel();
	}
}
