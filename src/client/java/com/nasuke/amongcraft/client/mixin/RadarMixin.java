package com.nasuke.amongcraft.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

import com.nasuke.amongcraft.client.Visao;

/** Radar: o contorno aparece só para quem ligou. */
@Mixin(Minecraft.class)
abstract class RadarMixin {
	@Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
	private void amongcraft$radar(Entity e, CallbackInfoReturnable<Boolean> cir) {
		if (Visao.aparece(e)) cir.setReturnValue(true);
	}
}
