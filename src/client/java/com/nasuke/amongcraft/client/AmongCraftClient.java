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
import com.nasuke.amongcraft.rede.Pacotes;
import com.nasuke.amongcraft.rede.ReuniaoPayload;
import com.nasuke.amongcraft.rede.TituloPayload;

public class AmongCraftClient implements ClientModInitializer {
	private static final KeyMapping.Category CATEGORIA = KeyMapping.Category.register(AmongCraft.id("geral"));
	private static final KeyMapping VOTAR = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.amongcraft.abrir_votacao", InputConstants.Type.KEYBOARD, InputConstants.KEY_F, CATEGORIA));

	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(ReuniaoPayload.TYPE, (estado, contexto) -> EstadoReuniao.receber(estado));
		ClientPlayNetworking.registerGlobalReceiver(TituloPayload.TYPE, (titulo, contexto) -> Titulo.receber(titulo));
		ClientPlayNetworking.registerGlobalReceiver(Pacotes.Visao.TYPE, (v, contexto) -> Visao.receber(v));
		ClientPlayNetworking.registerGlobalReceiver(Pacotes.Veredito.TYPE, (v, contexto) -> LuvaNaTela.receber(v));
		ClientPlayNetworking.registerGlobalReceiver(Pacotes.MenuVentilacao.TYPE, (m, contexto) -> {
			if (m.atual() >= 0 && m.atual() < m.saidas().size()) contexto.client().gui.setScreen(new TelaVentilacao(m.saidas(), m.atual()));
		});
		ClientPlayConnectionEvents.DISCONNECT.register((conexao, cliente) -> cliente.execute(() -> {
			EstadoReuniao.receber(ReuniaoPayload.nenhuma());
			Titulo.limpar();
			LuvaNaTela.limpar();
			Visao.desligar();
		}));
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, AmongCraft.id("reuniao"), Placar::desenhar);
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, AmongCraft.id("luva"), LuvaNaTela::desenhar);
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, AmongCraft.id("titulo"), Titulo::desenhar);

		ClientTickEvents.END_CLIENT_TICK.register(cliente -> {
			Visao.tick();

			while (VOTAR.consumeClick()) {
				if (cliente.player != null && cliente.gui.screen() == null && EstadoReuniao.atual().emReuniao()
						&& EstadoReuniao.atual().fase() != com.nasuke.amongcraft.jogo.Fase.RESULTADO) {
					cliente.gui.setScreen(new TelaVotacao());
				}
			}
		});
	}
}
