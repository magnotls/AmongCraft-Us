package com.nasuke.amongcraft.jogo;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import com.nasuke.amongcraft.Config;
import com.nasuke.amongcraft.mapa.Mapa;
import com.nasuke.amongcraft.rede.Pacotes;

/** A ventilação: só o impostor entra, escolhe a saída num menu e aparece lá. */
public final class Ventilacao {
	private static final Map<UUID, Integer> recarga = new HashMap<>();

	private Ventilacao() {
	}

	public static void limpar() {
		recarga.clear();
	}

	public static void tick() {
		recarga.replaceAll((id, t) -> Math.max(0, t - 1));
	}

	private static int indice(BlockPos pos) {
		List<Mapa.Ponto> v = Mapa.ventilacoes();
		for (int i = 0; i < v.size(); i++) if (v.get(i).pos().equals(pos)) return i;
		return -1;
	}

	/** Mais perto que 2,5 blocos de uma saída. */
	private static int perto(ServerPlayer p) {
		List<Mapa.Ponto> v = Mapa.ventilacoes();
		for (int i = 0; i < v.size(); i++) if (v.get(i).pos().distToCenterSqr(p.position()) < 2.5 * 2.5) return i;
		return -1;
	}

	private static boolean podeUsar(ServerPlayer p) {
		return Partida.fase() == Fase.JOGO && Partida.impostores().contains(p.getUUID()) && Partida.vivos().contains(p.getUUID());
	}

	/** Clicou num alçapão de ventilação. @return se era uma ventilação */
	public static boolean clicou(ServerPlayer p, BlockPos pos) {
		int i = indice(pos);
		if (i < 0) return false;
		if (!podeUsar(p)) return true;

		int falta = recarga.getOrDefault(p.getUUID(), 0);
		if (falta > 0) {
			Partida.barra(p, Component.literal("Ventilação em " + (falta + 19) / 20 + "s").withStyle(ChatFormatting.GRAY));
			return true;
		}

		Partida.mandar(p, new Pacotes.MenuVentilacao(Mapa.ventilacoes().stream().map(Mapa.Ponto::sala).toList(), i));
		return true;
	}

	/** Escolheu a saída no menu. @return se foi */
	public static boolean usar(ServerPlayer p, int destino) {
		List<Mapa.Ponto> v = Mapa.ventilacoes();
		int daqui = perto(p);
		if (!podeUsar(p) || daqui < 0 || destino < 0 || destino >= v.size() || destino == daqui) return false;
		if (recarga.getOrDefault(p.getUUID(), 0) > 0) return false;

		MinecraftServer s = Partida.servidor();
		BlockPos de = v.get(daqui).pos();
		BlockPos para = v.get(destino).pos();
		efeito(s, de);
		Partida.teleportar(p, new Vec3(para.getX() + 0.5, para.getY() + 0.2, para.getZ() + 0.5), p.getYRot());
		efeito(s, para);
		recarga.put(p.getUUID(), Config.ticks(Config.get().recarga_ventilacao_segundos));
		return true;
	}

	private static void efeito(MinecraftServer s, BlockPos b) {
		Mapa.comando(s, String.format(Locale.ROOT, "playsound minecraft:block.iron_trapdoor.open block @a %d %d %d 1 0.7", b.getX(), b.getY(), b.getZ()));
		Mapa.comando(s, String.format(Locale.ROOT, "particle minecraft:large_smoke %.1f %.1f %.1f 0.3 0.4 0.3 0.01 12 force",
				b.getX() + 0.5, b.getY() + 0.4, b.getZ() + 0.5));
	}
}
