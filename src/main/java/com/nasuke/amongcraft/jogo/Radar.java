package com.nasuke.amongcraft.jogo;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import com.nasuke.amongcraft.Config;
import com.nasuke.amongcraft.rede.Pacotes;

/** O radar do impostor (slot 4): por alguns segundos ele vê os tripulantes através das paredes. */
public final class Radar {
	/** Ticks até acabar o efeito / até poder usar de novo (a recarga só anda depois que o efeito acaba). */
	private static final Map<UUID, Integer> ativo = new HashMap<>();
	private static final Map<UUID, Integer> recarga = new HashMap<>();

	private Radar() {
	}

	static void limpar() {
		for (UUID id : ativo.keySet()) desligar(id);
		ativo.clear();
		recarga.clear();
	}

	static ItemStack item() {
		ItemStack i = new ItemStack(Items.ENDER_EYE);
		i.set(DataComponents.ITEM_NAME, Component.literal("Radar").withStyle(ChatFormatting.LIGHT_PURPLE));
		return i;
	}

	/** Começo da partida ou volta de uma reunião: o relógio continua de onde parou. */
	static void comecarJogo() {
		int cheia = Config.ticks(Config.get().recarga_radar_segundos);

		for (UUID id : Partida.impostores()) {
			recarga.putIfAbsent(id, cheia);
			ServerPlayer p = Partida.jogador(id);
			if (p != null) mostrarRecarga(p, recarga.get(id));
		}
	}

	/** A reunião começou: quem estava usando o radar perde o resto do efeito. */
	static void reuniao() {
		for (UUID id : List.copyOf(ativo.keySet())) acabar(id);
	}

	static void tick(int agora) {
		for (UUID id : recarga.keySet()) if (!ativo.containsKey(id)) recarga.merge(id, 0, (t, z) -> Math.max(0, t - 1));

		for (UUID id : List.copyOf(ativo.keySet())) {
			int falta = ativo.merge(id, -1, Integer::sum);
			ServerPlayer p = Partida.jogador(id);

			if (falta <= 0 || p == null || !Partida.vivos().contains(id)) {
				acabar(id);
				continue;
			}

			if (falta % 10 == 0) enviar(p, falta);
			// Os tripulantes ouvem um coração batendo: foram vistos, mas não sabem por quem.
			if (falta % 20 == 0) for (ServerPlayer v : alvos()) Partida.som(v, "minecraft:entity.warden.heartbeat", 1);
		}
	}

	/** Clicou com o olho na mão. @return se ligou */
	public static boolean usar(ServerPlayer p) {
		UUID id = p.getUUID();
		if (Partida.fase() != Fase.JOGO || !Partida.impostores().contains(id) || !Partida.vivos().contains(id) || ativo.containsKey(id)) return false;

		int falta = recarga.getOrDefault(id, 0);
		if (falta > 0) {
			Partida.barra(p, Component.literal("👁 Radar em " + (falta + 19) / 20 + "s").withStyle(ChatFormatting.GRAY));
			return false;
		}

		int dura = Config.ticks(Config.get().radar_segundos);
		ativo.put(id, dura);
		recarga.put(id, Config.ticks(Config.get().recarga_radar_segundos));
		mostrarRecarga(p, dura + recarga.get(id));
		enviar(p, dura);
		Partida.som(p, "minecraft:block.beacon.power_select", 1.4f);
		Partida.maoVazia(p);
		return true;
	}

	public static boolean ligado(UUID id) {
		return ativo.containsKey(id);
	}

	static int recarga(UUID id) {
		return recarga.getOrDefault(id, 0);
	}

	private static void acabar(UUID id) {
		ativo.remove(id);
		desligar(id);
	}

	private static void desligar(UUID id) {
		ServerPlayer p = Partida.jogador(id);
		if (p != null) Partida.mandar(p, new Pacotes.Visao(0, List.of(), List.of()));
	}

	private static List<ServerPlayer> alvos() {
		return Partida.vivos().stream().filter(v -> !Partida.impostores().contains(v)).map(Partida::jogador).filter(java.util.Objects::nonNull).toList();
	}

	private static void enviar(ServerPlayer p, int ticks) {
		List<UUID> parceiros = Partida.impostores().stream().filter(i -> !i.equals(p.getUUID()) && Partida.vivos().contains(i)).toList();
		Partida.mandar(p, new Pacotes.Visao(ticks, alvos().stream().map(ServerPlayer::getUUID).toList(), parceiros));
	}

	/** O ícone do olho escurece e vai clareando, como a pérola do Ender. */
	private static void mostrarRecarga(ServerPlayer p, int ticks) {
		if (ticks > 0) p.getCooldowns().addCooldown(item(), ticks);
	}
}
