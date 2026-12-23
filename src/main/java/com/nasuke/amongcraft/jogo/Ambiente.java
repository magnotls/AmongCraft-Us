package com.nasuke.amongcraft.jogo;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import com.nasuke.amongcraft.mapa.Mapa;

/** Sempre meio-dia, sem chuva, sem monstros, sem fome e sem nomes em cima das cabeças. */
final class Ambiente {
	private Ambiente() {
	}

	static void preparar(MinecraftServer s) {
		for (String r : new String[] {"spawn_mobs false", "advance_time false", "advance_weather false", "keep_inventory true"}) Mapa.comando(s, "gamerule " + r);
		Mapa.comando(s, "time set noon");
		Mapa.comando(s, "weather clear");
		Mapa.comando(s, "team add acu");
		Mapa.comando(s, "team modify acu nametagVisibility never");
		Mapa.comando(s, "team modify acu collisionRule never");
	}

	static void entrar(MinecraftServer s, ServerPlayer p) {
		Mapa.comando(s, "team join acu " + p.getGameProfile().name());
	}

	static void segundo(MinecraftServer s) {
		for (ServerPlayer p : s.getPlayerList().getPlayers()) {
			// Fome fixa em 17: dá para correr, mas a vida não se regenera (coração perdido não volta).
			p.getFoodData().setFoodLevel(17);
			p.getFoodData().setSaturation(0);
			// Caiu no vazio de alguma forma: volta para o refeitório.
			if (p.getY() < Mapa.Y - 30) Partida.irParaOSaguao(p);
		}
	}
}
