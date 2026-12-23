package com.nasuke.amongcraft;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.presets.WorldPreset;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import com.nasuke.amongcraft.jogo.Partida;
import com.nasuke.amongcraft.jogo.Tarefas;
import com.nasuke.amongcraft.jogo.Ventilacao;
import com.nasuke.amongcraft.rede.Pacotes;
import com.nasuke.amongcraft.mapa.Mapa;
import com.nasuke.amongcraft.rede.ReuniaoPayload;
import com.nasuke.amongcraft.rede.VotoPayload;

public class AmongCraft implements ModInitializer {
	public static final String ID = "amongcraft";
	public static final Logger LOG = LoggerFactory.getLogger("AmongCraft Us");
	/** O tipo de mundo "AmongCraft Us": vazio, e o mapa aparece sozinho. */
	public static final ResourceKey<WorldPreset> TIPO_DE_MUNDO = ResourceKey.create(Registries.WORLD_PRESET, id("amongcraft"));

	public static Identifier id(String caminho) {
		return Identifier.fromNamespaceAndPath(ID, caminho);
	}

	@Override
	public void onInitialize() {
		Config.carregar();
		Mapa.carregar();
		PayloadTypeRegistry.clientboundPlay().register(ReuniaoPayload.TYPE, ReuniaoPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(com.nasuke.amongcraft.rede.TituloPayload.TYPE, com.nasuke.amongcraft.rede.TituloPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(VotoPayload.TYPE, VotoPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(VotoPayload.TYPE, (voto, contexto) -> Partida.votar(contexto.player(), voto.alvo()));
		PayloadTypeRegistry.clientboundPlay().register(Pacotes.Tarefa.TYPE, Pacotes.Tarefa.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Pacotes.AbrirPuzzle.TYPE, Pacotes.AbrirPuzzle.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Pacotes.MenuVentilacao.TYPE, Pacotes.MenuVentilacao.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Pacotes.ResultadoPuzzle.TYPE, Pacotes.ResultadoPuzzle.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Pacotes.UsarVentilacao.TYPE, Pacotes.UsarVentilacao.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Pacotes.ResultadoPuzzle.TYPE, (r, c) -> Tarefas.resultado(c.player(), r.completou()));
		ServerPlayNetworking.registerGlobalReceiver(Pacotes.UsarVentilacao.TYPE, (r, c) -> Ventilacao.usar(c.player(), r.destino()));
		Partida.registrar();
		Comandos.registrar();
	}
}
