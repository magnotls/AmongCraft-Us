package com.nasuke.amongcraft;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import net.fabricmc.loader.api.FabricLoader;

/** Ajustes em config/amongcraft.json. Tempos em segundos. */
public class Config {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static Config atual = new Config();

	public int versao = 4;
	/** 0 = automático: 1 impostor até 7 jogadores, 2 a partir de 8. */
	public int impostores = 0;
	/** Tempo para o impostor poder matar de novo. */
	public double recarga_ataque_segundos = 25;
	/** Tempo até o primeiro ataque da partida e logo depois de cada reunião. */
	public double recarga_inicial_segundos = 15;
	/** Tempo da reunião: dá para votar desde o começo; acaba antes se todos votarem. */
	public double reuniao_segundos = 60;
	/** Tempo para o impostor poder jogar a faca de novo (também conta desde o começo da partida). */
	public double recarga_arremesso_segundos = 60;
	/** Quantas reuniões de emergência (botão vermelho) cada jogador pode chamar por partida. */
	public int reunioes_por_jogador = 1;
	/** Distância máxima, em blocos, entre a corneta e o corpo para reportar. */
	public double distancia_corneta = 6;
	/** Ao expulsar alguém, diz se ele era ou não o impostor. */
	public boolean revelar_expulso = true;
	public int minimo_jogadores = 3;
	/** Radar do impostor: quanto tempo ele enxerga e quanto demora para voltar depois que acaba. */
	public double radar_segundos = 10;
	public double recarga_radar_segundos = 45;
	/** Recarga da ventilação do impostor. */
	public double recarga_ventilacao_segundos = 10;
	/** Quanto tempo a faca jogada fica presa na parede (só enfeite). */
	public double faca_na_parede_segundos = 30;

	public static Config get() {
		return atual;
	}

	public static int ticks(double segundos) {
		return Math.max(1, (int) Math.round(segundos * 20));
	}

	public static void carregar() {
		Path arquivo = FabricLoader.getInstance().getConfigDir().resolve("amongcraft.json");

		try {
			if (Files.exists(arquivo)) {
				Config lida = GSON.fromJson(Files.readString(arquivo), Config.class);
				if (lida != null) atual = lida;
			}
		} catch (IOException | JsonParseException e) {
			AmongCraft.LOG.warn("Não deu para ler {}, usando os valores padrão", arquivo, e);
		}

		salvar();
	}

	public static void salvar() {
		Path arquivo = FabricLoader.getInstance().getConfigDir().resolve("amongcraft.json");

		try {
			Files.createDirectories(arquivo.getParent());
			Files.writeString(arquivo, GSON.toJson(atual));
		} catch (IOException e) {
			AmongCraft.LOG.warn("Não deu para salvar {}", arquivo, e);
		}
	}
}
