package com.nasuke.amongcraft.client.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;

import com.nasuke.amongcraft.AmongCraft;

/** Ao criar um mundo novo, o tipo "AmongCraft Us" já vem escolhido. */
@Mixin(WorldCreationUiState.class)
abstract class CriarMundoMixin {
	@Shadow
	public abstract List<WorldCreationUiState.WorldTypeEntry> getNormalPresetList();

	@Shadow
	public abstract void setWorldType(WorldCreationUiState.WorldTypeEntry tipo);

	@Inject(method = "<init>", at = @At("RETURN"))
	private void amongcraft$tipoPadrao(CallbackInfo ci) {
		for (WorldCreationUiState.WorldTypeEntry tipo : getNormalPresetList()) {
			if (tipo.preset() != null && tipo.preset().is(AmongCraft.TIPO_DE_MUNDO)) {
				setWorldType(tipo);
				return;
			}
		}
	}
}
