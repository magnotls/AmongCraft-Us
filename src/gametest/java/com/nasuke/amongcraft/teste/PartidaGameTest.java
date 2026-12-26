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

import com.nasuke.amongcraft.jogo.Fase;
import com.nasuke.amongcraft.jogo.Radar;
import com.nasuke.amongcraft.jogo.Ventilacao;
import com.nasuke.amongcraft.jogo.Partida;
import com.nasuke.amongcraft.mapa.Labirinto;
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
		Mapa.gerar(1);
		Mapa.construir(s);
		h.assertTrue(Mapa.construido(s), "mapa não construído");

		List<ServerPlayer> js = jogadores(h, 6);
		ServerPlayer imp = js.get(0);
		Partida.iniciar(s, js, Set.of(imp.getUUID()));
		h.assertTrue(Partida.impostores().equals(Set.of(imp.getUUID())), "impostor errado");
		h.assertTrue(Partida.fase() == Fase.INICIO, "não começou");
		h.assertTrue(Mapa.contarPedestais(s) == 6, "pedestais com 6 jogadores: " + Mapa.contarPedestais(s));
		h.assertTrue(imp.getInventory().getItem(3).is(Items.ENDER_EYE), "radar fora do slot 4");
		h.assertTrue(js.get(1).getInventory().getItem(3).isEmpty(), "tripulante com radar");
		h.assertTrue(imp.getInventory().getItem(2).is(Items.IRON_SWORD), "faca fora do slot 3");
		h.assertTrue(imp.getInventory().getItem(1).is(Items.GOAT_HORN), "corneta do impostor fora do slot 2");
		h.assertTrue(imp.getInventory().getItem(0).isEmpty(), "slot 1 do impostor não está vazio");
		h.assertTrue(js.get(1).getInventory().getItem(1).is(Items.GOAT_HORN), "corneta fora do slot 2");
		h.assertTrue(imp.getInventory().getSelectedSlot() == 0, "não está no slot 1");
		Partida.pular();
		h.assertTrue(Partida.fase() == Fase.JOGO, "não foi para o jogo: " + Partida.fase());
		// Cada um numa sala diferente, longe do centro
		for (int a = 0; a < 6; a++) {
			h.assertTrue(Math.max(Math.abs(js.get(a).getX()), Math.abs(js.get(a).getZ())) > 12, "nasceu na praça: " + js.get(a).position());
			for (int b = 0; b < a; b++) h.assertTrue(js.get(a).position().distanceTo(js.get(b).position()) > 5, "dois na mesma sala");
		}
		imp.getInventory().setSelectedSlot(2);
		// A lava é aberta: quem anda até ela volta para a praça
		js.get(5).teleportTo(0.9, Mapa.Y, 0.5);
		tick(s);
		h.assertTrue(!Mapa.naLava(js.get(5).position()) && Partida.vivos().contains(js.get(5).getUUID()), "ficou na lava");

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
		h.assertTrue(js.get(2).position().distanceTo(new Vec3(0.5, Mapa.Y + 2, 0.5)) < 6, "não foi para o pedestal");
		h.assertTrue(Mapa.contarPedestais(s) == 5, "pedestais com 5 vivos: " + Mapa.contarPedestais(s));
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
		// A mão: pega, leva até a lava, solta e ele não sai mais
		for (int i = 0; i < 45; i++) tick(s);
		h.assertTrue(s.overworld().getEntities((net.minecraft.world.entity.Entity) null, new net.minecraft.world.phys.AABB(-20, 60, -20, 20, 90, 20),
				e -> e.entityTags().contains("acu_mao")).size() >= 33, "a mão não apareceu");
		h.assertTrue(Math.hypot(imp.getX() - 0.5, imp.getZ() - 0.5) < 0.6 && imp.getY() > Mapa.Y + 4, "a mão não levou o expulso para cima da lava: " + imp.position());
		h.assertTrue(Partida.vivos().contains(imp.getUUID()), "morreu antes de cair");
		for (int i = 0; i < 38; i++) tick(s);
		h.assertTrue(s.overworld().getEntities((net.minecraft.world.entity.Entity) null, new net.minecraft.world.phys.AABB(-20, 60, -20, 20, 110, 20),
				e -> e.entityTags().contains("acu_mao")).isEmpty(), "a mão não foi embora");
		h.assertFalse(Partida.vivos().contains(imp.getUUID()), "não morreu na lava");
		Partida.pular();
		h.assertTrue(Partida.fase() == Fase.FIM && Partida.venceuTripulacao(), "tripulação não venceu");
		Partida.pular();
		h.assertTrue(Partida.fase() == Fase.PARADA, "não voltou ao saguão");

		// Segunda partida: faca de arremesso (1 minuto), depois mata até empatar e vence
		Partida.iniciar(s, js, Set.of(imp.getUUID()));
		Partida.pular();
		imp.getInventory().setSelectedSlot(2);
		imp.teleportTo(-6.5, Mapa.Y + 1, -7.5);
		imp.setYRot(-90);
		imp.setXRot(0);
		js.get(1).teleportTo(-1.5, Mapa.Y + 1, -7.5);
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
		imp.teleportTo(-1.5, Mapa.Y + 1, -7.5);
		imp.setYRot(180);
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
		h.succeed();
	}

	@GameTest(maxTicks = 400)
	public void labirintos(GameTestHelper h) {
		h.assertTrue(Mapa.blocosErrados().isEmpty(), "blocos que não existem: " + Mapa.blocosErrados());
		String anterior = "";

		for (long semente = 1; semente <= 300; semente++) {
			Mapa.gerar(semente);
			Labirinto l = Mapa.labirinto();
			h.assertTrue(l.tudoLigado(), "salas isoladas na semente " + semente);
			for (Labirinto.Sala x : l.salas) h.assertTrue(x.saidas >= 2, "sala com uma porta só na semente " + semente);
			h.assertTrue(l.salas.stream().filter(x -> !x.nome.isEmpty()).count() == 20, "faltam salas com nome na semente " + semente);
			h.assertTrue(Mapa.ventilacoes().size() == 7, "ventilações: " + Mapa.ventilacoes().size());
			String desenho = l.portas.toString();
			h.assertFalse(desenho.equals(anterior), "dois mundos com o mesmo labirinto");
			anterior = desenho;
		}

		for (int n = 1; n <= 12; n++) h.assertTrue(new HashSet<>(Mapa.pedestais(n)).size() == n, "pedestais repetidos com " + n);
		Mapa.gerar(5);
		String a = Mapa.labirinto().portas.toString();
		Mapa.gerar(5);
		h.assertTrue(a.equals(Mapa.labirinto().portas.toString()), "o mesmo mundo mudou de labirinto");
		h.succeed();
	}

	@GameTest(maxTicks = 400)
	public void radarEVentilacao(GameTestHelper h) {
		var s = h.getLevel().getServer();
		Mapa.gerar(2);
		Mapa.construir(s);
		for (Mapa.Ponto v : Mapa.ventilacoes()) h.assertTrue(s.overworld().getBlockState(v.pos()).is(Blocks.IRON_TRAPDOOR), "sem alçapão em " + v.sala());
		List<ServerPlayer> js = jogadores(h, 6);
		ServerPlayer imp = js.get(0);

		// /among impostor: vale só para a próxima partida
		Partida.definirProximosImpostores(List.of(js.get(4).getUUID()));
		Partida.iniciar(s, js, Set.of());
		h.assertTrue(Partida.impostores().equals(Set.of(js.get(4).getUUID())), "o escolhido não virou impostor");
		Partida.encerrar(s);
		h.assertTrue(Partida.proximosImpostores().isEmpty(), "a escolha continuou valendo");

		// Radar: 45 s até o primeiro, 10 s ligado, 45 s de recarga depois
		Partida.iniciar(s, js, Set.of(imp.getUUID()));
		Partida.pular();
		h.assertFalse(Radar.usar(imp), "radar pronto cedo demais");
		for (int i = 0; i < 20 * 45; i++) tick(s);
		h.assertFalse(Radar.usar(js.get(1)), "tripulante usou o radar");
		imp.getInventory().setSelectedSlot(3);
		h.assertTrue(Radar.usar(imp), "o radar não ligou");
		h.assertTrue(imp.getInventory().getSelectedSlot() == 0, "não voltou para o slot 1");
		for (int i = 0; i < 20 * 9; i++) tick(s);
		h.assertTrue(Radar.ligado(imp.getUUID()), "o radar durou menos de 10 s");
		for (int i = 0; i < 20 * 2; i++) tick(s);
		h.assertFalse(Radar.ligado(imp.getUUID()), "o radar durou mais de 10 s");
		for (int i = 0; i < 20 * 40; i++) tick(s);
		h.assertFalse(Radar.usar(imp), "a recarga foi menor que 45 s");
		for (int i = 0; i < 20 * 6; i++) tick(s);
		h.assertTrue(Radar.usar(imp), "o radar não recarregou");

		// Porta: fica aberta com alguém no vão e fecha assim que ele passa
		Labirinto.Porta pt = Mapa.labirinto().portas.get(0);
		var pp = new net.minecraft.core.BlockPos(pt.x(), Mapa.Y + 1, pt.z());
		var door = net.minecraft.world.level.block.DoorBlock.OPEN;
		((net.minecraft.world.level.block.DoorBlock) Blocks.OAK_DOOR).setOpen(null, s.overworld(), s.overworld().getBlockState(pp), pp, true);
		for (int i = 0; i < 20; i++) tick(s);
		h.assertTrue(s.overworld().getBlockState(pp).getValue(door), "a porta fechou antes de alguém passar");
		js.get(2).teleportTo(pt.x() + 0.5, Mapa.Y + 1, pt.z() + 0.5);
		for (int i = 0; i < 10; i++) tick(s);
		h.assertTrue(s.overworld().getBlockState(pp).getValue(door), "a porta fechou em cima do jogador");
		js.get(2).teleportTo(pt.x() + (pt.noX() ? 1.5 : 0.5), Mapa.Y + 1, pt.z() + (pt.noX() ? 0.5 : 1.5));
		tick(s);
		h.assertFalse(s.overworld().getBlockState(pp).getValue(door), "a porta não fechou depois que ele passou");
		h.assertFalse(s.overworld().getBlockState(pp.above()).getValue(door), "a parte de cima da porta ficou aberta");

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
