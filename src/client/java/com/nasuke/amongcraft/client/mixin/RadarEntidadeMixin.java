package com.nasuke.amongcraft.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.world.entity.Entity;

import com.nasuke.amongcraft.client.Visao;

/** Radar: cor do contorno, e aparece a qualquer distância. */
@Mixin(Entity.class)
abstract class RadarEntidadeMixin {
	@Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
	private void amongcraft$cor(CallbackInfoReturnable<Integer> cir) {
		Entity e = (Entity) (Object) this;
		if (e.level().isClientSide() && Visao.aparece(e)) cir.setReturnValue(Visao.cor(e));
	}

	@Inject(method = "shouldRenderAtSqrDistance", at = @At("HEAD"), cancellable = true)
	private void amongcraft$longe(double distancia, CallbackInfoReturnable<Boolean> cir) {
		Entity e = (Entity) (Object) this;
		if (e.level().isClientSide() && Visao.aparece(e)) cir.setReturnValue(true);
	}
}
