package com.nasuke.amongcraft.teste;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.gametest.v1.GameTest;

import com.nasuke.amongcraft.Config;
import com.nasuke.amongcraft.jogo.Fase;
import com.nasuke.amongcraft.jogo.Puzzle;
import com.nasuke.amongcraft.jogo.Tarefas;
import com.nasuke.amongcraft.jogo.Ventilacao;
import com.nasuke.amongcraft.jogo.Partida;
import com.nasuke.amongcraft.mapa.Mapa;
import com.nasuke.amongcraft.rede.ReuniaoPayload;

/** Regras da partida com 6 jogadores de mentira. */
public class PartidaGameTest {
	private static List<ServerPlayer> jogadores(GameTestHelper h, int n) {
		List<ServerPlayer> lista = new ArrayList<>();
		for (int i = 0; i < n; i++) lista.add(h.makeMockServerPlayerInLevel());
		return lista;
	}

	@GameTest(maxTicks = 400)
	public void partidaCompleta(GameTestHelper h) {
		var s = h.getLevel().getServer();
		double chegar = Config.get().puzzle_chegar_segundos;
		Config.get().puzzle_chegar_segundos = 100000; // Este teste é das regras de morte e votação: puzzles não atrapalham.
		Mapa.construir(s);
		h.assertTrue(Mapa.construido(s), "mapa não construído");
		h.assertTrue(Mapa.pedestais().size() == 12, "pedestais: " + Mapa.pedestais().size());

		List<ServerPlayer> js = jogadores(h, 6);
		ServerPlayer imp = js.get(0);
		Partida.iniciar(s, js, Set.of(imp.getUUID()));
		h.assertTrue(Partida.impostores().equals(Set.of(imp.getUUID())), "impostor errado");
		h.assertTrue(Partida.fase() == Fase.INICIO, "não começou");
		h.assertTrue(imp.getInventory().getItem(2).is(Items.IRON_SWORD), "faca fora do slot 3");
		h.assertTrue(imp.getInventory().getItem(1).is(Items.GOAT_HORN), "corneta do impostor fora do slot 2");
		h.assertTrue(imp.getInventory().getItem(0).isEmpty(), "slot 1 do impostor não está vazio");
		h.assertTrue(js.get(1).getInventory().getItem(1).is(Items.GOAT_HORN), "corneta fora do slot 2");
		h.assertTrue(imp.getInventory().getSelectedSlot() == 0, "não está no slot 1");
		imp.getInventory().setSelectedSlot(2);
		Partida.pular();
		h.assertTrue(Partida.fase() == Fase.JOGO, "não foi para o jogo: " + Partida.fase());

		// Recarga inicial: ainda não mata
		h.assertFalse(Partida.atacar(imp, js.get(1)), "matou durante a recarga");
		for (int i = 0; i < 20 * 16; i++) tick(s);
		h.assertFalse(Partida.atacar(js.get(1), js.get(2)), "tripulante matou");
		h.assertTrue(Partida.atacar(imp, js.get(1)), "não matou");
		h.assertFalse(Partida.vivos().contains(js.get(1).getUUID()), "morto continua vivo");
		h.assertTrue(Partida.corpos().size() == 1, "sem corpo");
		UUID corpo = Partida.corpos().iterator().next();
		h.assertTrue(s.overworld().getEntity(corpo) != null, "manequim do corpo não apareceu");
		h.assertFalse(Partida.atacar(imp, js.get(2)), "matou de novo sem recarga");

		// Alguém longe do corpo não reporta; perto, sim
		js.get(2).teleportTo(100, Mapa.Y + 1, 100);
		h.assertFalse(Partida.reportar(js.get(2)), "reportou de longe");
		var p = s.overworld().getEntity(corpo).position();
		js.get(2).teleportTo(p.x + 1, p.y, p.z);
		h.assertTrue(Partida.reportar(js.get(2)), "não reportou");
		h.assertTrue(Partida.fase() == Fase.ANUNCIO, "sem reunião");
		h.assertTrue(s.overworld().getEntity(corpo) == null, "corpo ficou depois da reunião");
		h.assertTrue(js.get(2).position().distanceTo(Mapa.pedestais().get(0)) < 20, "não foi para o refeitório");
		h.assertFalse(Partida.votar(js.get(2), imp.getUUID()), "votou durante o anúncio");
		Partida.pular();
		h.assertTrue(Partida.fase() == Fase.VOTACAO, "a reunião não abriu a votação");

		// Morto não vota; cada um vota uma vez
		h.assertFalse(Partida.votar(js.get(1), imp.getUUID()), "morto votou");
		h.assertTrue(Partida.votar(js.get(2), imp.getUUID()), "voto 1");
		h.assertFalse(Partida.votar(js.get(2), js.get(3).getUUID()), "votou duas vezes");
		h.assertTrue(Partida.votar(js.get(3), imp.getUUID()), "voto 2");
		h.assertTrue(Partida.votar(js.get(4), imp.getUUID()), "voto 3");
		h.assertTrue(Partida.votar(js.get(5), ReuniaoPayload.PULAR), "pulo");
		h.assertTrue(Partida.votosEm(imp.getUUID()) == 3, "contagem");
		Partida.pular();
		h.assertTrue(Partida.fase() == Fase.RESULTADO, "sem resultado");
		h.assertTrue(imp.getUUID().equals(Partida.expulso()), "não expulsou o impostor");
		Partida.pular();
		h.assertTrue(Partida.fase() == Fase.FIM && Partida.venceuTripulacao(), "tripulação não venceu");
		Partida.pular();
		h.assertTrue(Partida.fase() == Fase.PARADA, "não voltou ao saguão");

		// Segunda partida: faca de arremesso (1 minuto), depois mata até empatar e vence
		Partida.iniciar(s, js, Set.of(imp.getUUID()));
		imp.getInventory().setSelectedSlot(2);
		Partida.pular();
		imp.teleportTo(-12.5, Mapa.Y + 1, -8.5);
		imp.setYRot(0);
		imp.setXRot(0);
		js.get(1).teleportTo(-12.5, Mapa.Y + 1, -3.5);
		for (int i = 0; i < 20 * 50; i++) tick(s);
		h.assertFalse(Partida.arremessar(imp), "jogou a faca antes de 1 minuto");
		for (int i = 0; i < 20 * 11; i++) tick(s);
		h.assertTrue(Partida.arremessar(imp), "não jogou a faca");
		h.assertFalse(Partida.arremessar(imp), "jogou duas facas seguidas");
		for (int i = 0; i < 20 && Partida.vivos().contains(js.get(1).getUUID()); i++) tick(s);
		h.assertFalse(Partida.vivos().contains(js.get(1).getUUID()), "a faca não acertou");
		h.assertTrue(Partida.corpos().size() == 1, "a faca não deixou corpo");
		h.assertTrue(Partida.temFacaNasCostas(Partida.corpos().iterator().next()), "o corpo não ficou com a faca nas costas");
		// Faca na parede não mata ninguém
		imp.setYRot(90);
		for (int i = 0; i < 20 * 61; i++) tick(s);
		h.assertTrue(Partida.arremessar(imp), "não jogou a segunda faca");
		for (int i = 0; i < 30; i++) tick(s);
		h.assertTrue(Partida.vivos().size() == 5, "a faca na parede matou alguém");
		h.assertTrue(Partida.facasNaParede() == 1, "a faca não ficou presa na parede");
		for (int i = 0; i < 20 * 31; i++) tick(s);
		h.assertTrue(Partida.facasNaParede() == 0, "a faca não saiu da parede depois de 30 s");
		for (int k = 1; k <= 4; k++) {
			for (int i = 0; i < 20 * 26; i++) tick(s);
			Partida.atacar(imp, js.get(k));
			if (Partida.fase() != Fase.JOGO) break;
		}
		h.assertTrue(Partida.fase() == Fase.FIM && !Partida.venceuTripulacao(), "impostor não venceu: " + Partida.fase());
		Partida.encerrar(s);

		// Empate na votação: ninguém sai
		Partida.iniciar(s, js, Set.of(imp.getUUID()));
		Partida.pular();
		h.assertTrue(Partida.emergencia(js.get(3)), "botão de emergência");
		h.assertFalse(Partida.rodando() && Partida.fase() == Fase.JOGO, "reunião não começou");
		Partida.pular();
		Partida.votar(js.get(1), js.get(2).getUUID());
		Partida.votar(js.get(2), js.get(1).getUUID());
		Partida.pular();
		h.assertTrue(Partida.expulso() == null, "empate expulsou alguém");
		Partida.pular();
		h.assertTrue(Partida.fase() == Fase.JOGO, "não voltou ao jogo");
		h.assertFalse(Partida.emergencia(js.get(3)), "segunda emergência");
		Partida.encerrar(s);
		Config.get().puzzle_chegar_segundos = chegar;
		h.succeed();
	}

	@GameTest(maxTicks = 400)
	public void puzzlesEVentilacao(GameTestHelper h) {
		var s = h.getLevel().getServer();
		Mapa.construir(s);
		h.assertTrue(Mapa.estacoes().size() == 11, "puzzles no mapa: " + Mapa.estacoes().size());
		h.assertTrue(Mapa.ventilacoes().size() == 7, "ventilações no mapa: " + Mapa.ventilacoes().size());
		for (Mapa.Ponto e : Mapa.estacoes()) {
			h.assertTrue(s.overworld().getBlockState(e.pos()).is(Blocks.LODESTONE), "sem bloco de puzzle em " + e.sala());
			h.assertTrue(Puzzle.daSala(e.sala()) != null, "sala sem puzzle: " + e.sala());
		}

		List<ServerPlayer> js = jogadores(h, 6);
		ServerPlayer imp = js.get(0);

		// /among impostor: vale só para a próxima partida
		Partida.definirProximosImpostores(List.of(js.get(4).getUUID()));
		Partida.iniciar(s, js, Set.of());
		h.assertTrue(Partida.impostores().equals(Set.of(js.get(4).getUUID())), "o escolhido não virou impostor");
		Partida.encerrar(s);
		h.assertTrue(Partida.proximosImpostores().isEmpty(), "a escolha continuou valendo");

		Partida.iniciar(s, js, Set.of(imp.getUUID()));
		Partida.pular();
		for (int i = 0; i < 20 * 7; i++) tick(s);
		Set<Puzzle> vistos = new HashSet<>();
		for (int k = 1; k < 6; k++) {
			Puzzle pz = Tarefas.puzzleDe(js.get(k).getUUID());
			h.assertTrue(pz != null, "tripulante sem puzzle");
			h.assertTrue(vistos.add(pz), "dois jogadores mandados para o mesmo puzzle: " + pz);
		}
		h.assertTrue(Tarefas.puzzleDe(imp.getUUID()) == null, "o impostor recebeu puzzle");

		// Fazer o puzzle: errar tira 1 coração, completar dá descanso
		ServerPlayer a = js.get(1);
		Puzzle pa = Tarefas.puzzleDe(a.getUUID());
		h.assertTrue(Tarefas.clicou(a, Mapa.estacao(pa.sala).pos()), "não reconheceu o bloco do puzzle");
		h.assertTrue(Tarefas.estado(a.getUUID()) == Tarefas.Estado.FAZENDO, "não abriu o puzzle");
		Tarefas.resultado(a, false);
		h.assertTrue(a.getHealth() == 18, "o choque não tirou 1 coração: " + a.getHealth());
		Tarefas.resultado(a, true);
		h.assertTrue(Tarefas.estado(a.getUUID()) == Tarefas.Estado.DESCANSO, "não foi descansar");

		// Não dá para fazer o puzzle de outro
		ServerPlayer b = js.get(2);
		Tarefas.clicou(a, Mapa.estacao(Tarefas.puzzleDe(b.getUUID()).sala).pos());
		h.assertTrue(Tarefas.estado(a.getUUID()) == Tarefas.Estado.DESCANSO, "abriu o puzzle de outro");

		// Não chegou em 1 minuto: perde 3 corações
		for (int i = 0; i < 20 * 61; i++) tick(s);
		h.assertTrue(b.getHealth() == 14, "o atraso não tirou 3 corações: " + b.getHealth());

		// Corações acabaram: morre e fica o corpo
		ServerPlayer c = js.get(3);
		for (int i = 0; i < 20 * 15 && Tarefas.estado(c.getUUID()) != Tarefas.Estado.INDO; i++) tick(s);
		h.assertTrue(Tarefas.estado(c.getUUID()) == Tarefas.Estado.INDO, "não recebeu outro puzzle depois de falhar");
		c.setHealth(2);
		Tarefas.clicou(c, Mapa.estacao(Tarefas.puzzleDe(c.getUUID()).sala).pos());
		int corposAntes = Partida.corpos().size();
		Tarefas.resultado(c, false);
		h.assertFalse(Partida.vivos().contains(c.getUUID()), "não morreu sem corações");
		h.assertTrue(Partida.corpos().size() == corposAntes + 1, "morte por choque sem corpo");
		h.assertTrue(Tarefas.puzzleDe(c.getUUID()) == null, "morto continua com puzzle");

		// Ventilação: só o impostor, recarga de 10 s
		Mapa.Ponto v0 = Mapa.ventilacoes().get(0), v3 = Mapa.ventilacoes().get(3);
		imp.teleportTo(v0.pos().getX() + 0.5, v0.pos().getY() + 0.2, v0.pos().getZ() + 0.5);
		js.get(1).teleportTo(v0.pos().getX() + 0.5, v0.pos().getY() + 0.2, v0.pos().getZ() + 0.5);
		h.assertFalse(Ventilacao.usar(js.get(1), 3), "tripulante usou a ventilação");
		h.assertTrue(Ventilacao.usar(imp, 3), "o impostor não usou a ventilação");
		h.assertTrue(imp.position().distanceTo(Vec3.atCenterOf(v3.pos())) < 2, "não saiu na ventilação escolhida");
		h.assertFalse(Ventilacao.usar(imp, 0), "usou de novo sem recarga");
		for (int i = 0; i < 20 * 11; i++) tick(s);
		h.assertTrue(Ventilacao.usar(imp, 0), "a recarga da ventilação não voltou");
		Partida.encerrar(s);
		h.succeed();
	}

	private static void tick(net.minecraft.server.MinecraftServer s) {
		// Avança só a recarga, sem esperar o servidor de verdade.
		Partida.tickDeTeste(s);
	}
}
