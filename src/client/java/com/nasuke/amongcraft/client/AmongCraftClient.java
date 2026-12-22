package com.nasuke.amongcraft.client;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

import com.nasuke.amongcraft.AmongCraft;
import com.nasuke.amongcraft.rede.ReuniaoPayload;

public class AmongCraftClient implements ClientModInitializer {
	private static final KeyMapping.Category CATEGORIA = KeyMapping.Category.register(AmongCraft.id("geral"));
	private static final KeyMapping VOTAR = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.amongcraft.votar", InputConstants.Type.KEYBOARD, InputConstants.KEY_V, CATEGORIA));

	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(ReuniaoPayload.TYPE, (estado, contexto) -> EstadoReuniao.receber(estado));
		ClientPlayConnectionEvents.DISCONNECT.register((conexao, cliente) -> cliente.execute(() -> EstadoReuniao.receber(ReuniaoPayload.nenhuma())));
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, AmongCraft.id("reuniao"), Placar::desenhar);

		ClientTickEvents.END_CLIENT_TICK.register(cliente -> {
			while (VOTAR.consumeClick()) {
				if (cliente.player != null && cliente.gui.screen() == null && EstadoReuniao.atual().emReuniao()) {
					cliente.gui.setScreen(new TelaVotacao());
				}
			}
		});
	}
}
