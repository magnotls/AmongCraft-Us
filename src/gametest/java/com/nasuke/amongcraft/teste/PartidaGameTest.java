package com.nasuke.amongcraft.teste;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

import net.fabricmc.fabric.api.gametest.v1.GameTest;

import com.nasuke.amongcraft.jogo.Fase;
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
		// Faca na parede não mata ninguém
		imp.setYRot(90);
		for (int i = 0; i < 20 * 61; i++) tick(s);
		h.assertTrue(Partida.arremessar(imp), "não jogou a segunda faca");
		for (int i = 0; i < 30; i++) tick(s);
		h.assertTrue(Partida.vivos().size() == 5, "a faca na parede matou alguém");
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
		h.succeed();
	}

	private static void tick(net.minecraft.server.MinecraftServer s) {
		// Avança só a recarga, sem esperar o servidor de verdade.
		Partida.tickDeTeste(s);
	}
}
