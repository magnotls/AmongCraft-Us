package com.nasuke.amongcraft.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** O radar na mão de outro jogador não aparece: para os outros a mão dele está vazia. */
@Mixin(ClientPacketListener.class)
abstract class MaoSecretaMixin {
	@Inject(method = "handleSetEquipment", at = @At("RETURN"))
	private void amongcraft$semRadar(ClientboundSetEquipmentPacket pacote, CallbackInfo ci) {
		Minecraft c = Minecraft.getInstance();
		if (c.level == null || !(c.level.getEntity(pacote.getEntity()) instanceof Player p) || p == c.player) return;
		for (EquipmentSlot s : new EquipmentSlot[] {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
			if (p.getItemBySlot(s).is(Items.ENDER_EYE)) p.setItemSlot(s, ItemStack.EMPTY);
		}
	}
}
