package com.nasuke.amongcraft.jogo;

import java.util.ArrayList;
import java.util.EnumMap;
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
import net.minecraft.util.RandomSource;

import com.nasuke.amongcraft.Config;
import com.nasuke.amongcraft.mapa.Mapa;
import com.nasuke.amongcraft.rede.Pacotes;

/**
 * Os puzzles da tripulação. Cada sala tem um puzzle e só pode estar reservada para um jogador por vez:
 * ninguém é mandado para a mesma sala nem faz o mesmo puzzle ao mesmo tempo. O impostor não recebe puzzles.
 */
public final class Tarefas {
	public enum Estado { NENHUMA, INDO, FAZENDO, DESCANSO }

	private static final class Tarefa {
		Estado estado = Estado.DESCANSO;
		Puzzle puzzle;
		Puzzle anterior;
		int restam;
	}

	private static final Map<UUID, Tarefa> tarefas = new HashMap<>();
	private static final Map<Puzzle, UUID> reservas = new EnumMap<>(Puzzle.class);

	private Tarefas() {
	}

	public static Estado estado(UUID id) {
		Tarefa t = tarefas.get(id);
		return t == null ? Estado.NENHUMA : t.estado;
	}

	public static Puzzle puzzleDe(UUID id) {
		Tarefa t = tarefas.get(id);
		return t == null || t.estado == Estado.DESCANSO ? null : t.puzzle;
	}

	public static void limpar() {
		tarefas.clear();
		reservas.clear();
	}

	/** Começo da partida: cada tripulante recebe o primeiro puzzle em poucos segundos (um pouco espalhado). */
	public static void iniciar(List<UUID> tripulantes, RandomSource sorte) {
		limpar();
		for (UUID id : tripulantes) {
			Tarefa t = new Tarefa();
			t.restam = 40 + sorte.nextInt(80);
			tarefas.put(id, t);
		}
	}

	public static void tick(MinecraftServer s) {
		RandomSource sorte = s.overworld().getRandom();

		for (var e : tarefas.entrySet()) {
			UUID id = e.getKey();
			Tarefa t = e.getValue();
			ServerPlayer p = Partida.jogador(id);
			if (p == null || !Partida.vivos().contains(id) || t.estado == Estado.NENHUMA) continue;
			t.restam--;

			switch (t.estado) {
				case DESCANSO -> {
					if (t.restam <= 0) atribuir(id, t, p, sorte);
				}
				case INDO -> {
					if (s.getTickCount() % 10 == 0) marcar(s, p, t.puzzle);
					if (t.restam <= 0) falhar(p, t, "Você não chegou a tempo no puzzle");
				}
				case FAZENDO -> {
					if (t.restam <= 0) {
						Partida.mandar(p, new Pacotes.AbrirPuzzle(-1, 0));
						falhar(p, t, "O tempo do puzzle acabou");
					}
				}
				default -> {
				}
			}

			if (!Partida.vivos().contains(id)) continue;
			if (s.getTickCount() % 20 == 0 || t.restam % 20 == 0) enviar(p, t);
		}
	}

	private static void atribuir(UUID id, Tarefa t, ServerPlayer p, RandomSource sorte) {
		List<Puzzle> livres = new ArrayList<>();
		Puzzle aqui = salaPerto(p);

		for (Puzzle pz : Puzzle.values()) {
			if (reservas.containsKey(pz) || Mapa.estacao(pz.sala) == null) continue;
			if (pz == aqui || pz == t.anterior) continue;
			livres.add(pz);
		}

		if (livres.isEmpty()) {
			t.restam = 40; // Tudo ocupado: tenta de novo em 2 segundos.
			return;
		}

		t.puzzle = livres.get(sorte.nextInt(livres.size()));
		reservas.put(t.puzzle, id);
		t.estado = Estado.INDO;
		t.restam = Config.ticks(Config.get().puzzle_chegar_segundos);
		Partida.som(p, "minecraft:block.note_block.chime", 1.2f);
		Partida.barra(p, Component.literal("Novo puzzle: " + t.puzzle.nome + " — " + t.puzzle.sala).withStyle(ChatFormatting.YELLOW));
		enviar(p, t);
	}

	/** Puzzle da sala onde o jogador está (o bloco de puzzle mais perto, até 12 blocos). */
	private static Puzzle salaPerto(ServerPlayer p) {
		Puzzle melhor = null;
		double menor = 12 * 12;

		for (Mapa.Ponto e : Mapa.estacoes()) {
			double d = e.pos().distToCenterSqr(p.position());
			if (d < menor) {
				menor = d;
				melhor = Puzzle.daSala(e.sala());
			}
		}

		return melhor;
	}

	/** Partículas no bloco do puzzle, que só o próprio jogador vê. */
	private static void marcar(MinecraftServer s, ServerPlayer p, Puzzle pz) {
		Mapa.Ponto e = Mapa.estacao(pz.sala);
		if (e == null) return;
		BlockPos b = e.pos();
		Mapa.comando(s, String.format(Locale.ROOT, "particle minecraft:happy_villager %.1f %.1f %.1f 0.35 0.45 0.35 0 6 force %s",
				b.getX() + 0.5, b.getY() + 0.9, b.getZ() + 0.5, p.getGameProfile().name()));
	}

	private static void falhar(ServerPlayer p, Tarefa t, String motivo) {
		liberar(t);
		t.estado = Estado.DESCANSO;
		t.restam = Config.ticks(Config.get().puzzle_pausa_depois_de_falhar_segundos);
		Partida.barra(p, Component.literal("⚡ " + motivo).withStyle(ChatFormatting.RED));
		Partida.ferir(p, Config.get().coracoes_por_falha);
		if (Partida.vivos().contains(p.getUUID())) enviar(p, t);
	}

	private static void liberar(Tarefa t) {
		if (t.puzzle != null) reservas.remove(t.puzzle);
		t.anterior = t.puzzle;
		t.puzzle = null;
	}

	/** Clicou num bloco de puzzle. @return se o bloco é um bloco de puzzle */
	public static boolean clicou(ServerPlayer p, BlockPos pos) {
		Puzzle pz = null;
		for (Mapa.Ponto e : Mapa.estacoes()) if (e.pos().equals(pos)) pz = Puzzle.daSala(e.sala());
		if (pz == null) return false;
		if (Partida.fase() != Fase.JOGO || !Partida.vivos().contains(p.getUUID())) return true;
		Tarefa t = tarefas.get(p.getUUID());

		if (t == null || t.puzzle != pz || (t.estado != Estado.INDO && t.estado != Estado.FAZENDO)) {
			Partida.barra(p, Component.literal("Este puzzle não é seu").withStyle(ChatFormatting.GRAY));
			return true;
		}

		if (t.estado == Estado.INDO) {
			t.estado = Estado.FAZENDO;
			t.restam = Config.ticks(Config.get().puzzle_fazer_segundos);
		}

		Partida.mandar(p, new Pacotes.AbrirPuzzle(pz.ordinal(), p.getRandom().nextLong()));
		enviar(p, t);
		return true;
	}

	/** O menu do puzzle avisou: errou (choque) ou completou. */
	public static void resultado(ServerPlayer p, boolean completou) {
		Tarefa t = tarefas.get(p.getUUID());
		if (t == null || t.estado != Estado.FAZENDO || Partida.fase() != Fase.JOGO) return;

		if (!completou) {
			Partida.som(p, "minecraft:entity.lightning_bolt.impact", 2f);
			Partida.ferir(p, Config.get().coracoes_por_erro);
			return;
		}

		liberar(t);
		t.estado = Estado.DESCANSO;
		t.restam = Config.ticks(Config.get().puzzle_descanso_segundos);
		Partida.som(p, "minecraft:entity.player.levelup", 1.4f);
		Partida.barra(p, Component.literal("✔ Puzzle completo!").withStyle(ChatFormatting.GREEN));
		enviar(p, t);
	}

	/** Na reunião todos vão ao refeitório: quem tinha puzzle ganha 1 minuto de novo para voltar até ele. */
	public static void reuniao() {
		for (var e : tarefas.entrySet()) {
			Tarefa t = e.getValue();
			ServerPlayer p = Partida.jogador(e.getKey());

			if (t.estado == Estado.INDO || t.estado == Estado.FAZENDO) {
				t.estado = Estado.INDO;
				t.restam = Config.ticks(Config.get().puzzle_chegar_segundos);
			}

			if (p != null) Partida.mandar(p, new Pacotes.AbrirPuzzle(-1, 0));
		}
	}

	public static void morreu(UUID id) {
		Tarefa t = tarefas.remove(id);
		if (t != null) liberar(t);
		ServerPlayer p = Partida.jogador(id);

		if (p != null) {
			Partida.mandar(p, new Pacotes.AbrirPuzzle(-1, 0));
			Partida.mandar(p, Pacotes.Tarefa.nenhuma());
		}
	}

	private static void enviar(ServerPlayer p, Tarefa t) {
		int estado = switch (t.estado) {
			case INDO -> 1;
			case FAZENDO -> 2;
			case DESCANSO -> 3;
			default -> 0;
		};
		BlockPos b = t.puzzle == null || Mapa.estacao(t.puzzle.sala) == null ? BlockPos.ZERO : Mapa.estacao(t.puzzle.sala).pos();
		Partida.mandar(p, new Pacotes.Tarefa(estado, t.puzzle == null ? -1 : t.puzzle.ordinal(), b.getX(), b.getY(), b.getZ(),
				Math.max(0, (t.restam + 19) / 20)));
	}
}
