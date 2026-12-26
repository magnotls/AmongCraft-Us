package com.nasuke.amongcraft.teste;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;

import com.nasuke.amongcraft.AmongCraft;
import com.nasuke.amongcraft.client.TelaVotacao;
import com.nasuke.amongcraft.jogo.Fase;
import com.nasuke.amongcraft.jogo.Partida;
import com.nasuke.amongcraft.mapa.Mapa;
import com.nasuke.amongcraft.rede.ReuniaoPayload;

/** Cria um mundo como um jogador faria, confere o mapa e joga uma partida com 5 bonecos, tirando prints. */
@SuppressWarnings("UnstableApiUsage")
public class JogoClientTest implements FabricClientGameTest {
	private static final String[] NOMES = {"Bia_Teste", "Caio_Teste", "Duda_Teste", "Enzo_Teste", "Lia_Teste"};
	private static String tipoEscolhido = "?";
	private static final List<UUID> bonecos = new ArrayList<>();
	private static final List<ServerPlayer> bonecosP = new ArrayList<>();

	@Override
	public void runTest(ClientGameTestContext c) {
		c.getInput().resizeWindow(1280, 720);
		c.runOnClient(cliente -> {
			cliente.options.guiScale().set(3);
			cliente.options.renderDistance().set(6);
		});

		try (TestSingleplayerContext mundo = c.worldBuilder().setUseConsistentSettings(false)
				.adjustSettings(a -> tipoEscolhido = a.getWorldType().preset() == null ? "nenhum"
						: a.getWorldType().preset().unwrapKey().map(k -> k.identifier().toString()).orElse("?"))
				.create()) {
			System.out.println("TESTE|tipo de mundo padrão: " + tipoEscolhido);
			exigir(tipoEscolhido.equals(AmongCraft.TIPO_DE_MUNDO.identifier().toString()), "o tipo AmongCraft Us não veio escolhido: " + tipoEscolhido);
			TestServerContext s = mundo.getServer();
			exigir(s.computeOnServer(Mapa::construido), "o mapa não foi criado sozinho");
			exigir(s.computeOnServer(Mapa::mundoVazio), "o mundo não é vazio");
			mundo.getConnection().waitForChunksRender();
			c.waitTicks(20);
			c.takeScreenshot("01_saguao");

			s.runCommand("gamemode spectator @a");
			s.runCommand("tp @a[limit=1] 0.5 108 46 facing 0.5 60 4.5");
			c.waitTicks(10);
			mundo.getConnection().waitForChunksRender();
			c.waitTicks(30);
			c.takeScreenshot("02_mapa_de_cima");
			s.runCommand("tp @a[limit=1] -7 74 13 facing 0.5 64 0.5");
			c.waitTicks(20);
			c.takeScreenshot("03_refeitorio");
			for (String sala : new String[] {"MOTORES", "ELÉTRICA", "COZINHA", "ESTUFA"}) {
				s.runCommand(s.computeOnServer(x -> {
					var q = Mapa.labirinto().salas.stream().filter(z -> z.nome.equals(sala)).findFirst().orElseThrow().centro();
					return String.format(java.util.Locale.ROOT, "tp @a[limit=1] %d 69.5 %d facing %d 65 %d", q.x() + 3, q.z() + 4, q.x(), q.z() - 1);
				}));
				c.waitTicks(20);
				c.takeScreenshot("04_sala_" + sala.toLowerCase(java.util.Locale.ROOT).replace("é", "e"));
			}

			// Partida: o jogador de verdade é o impostor, com 5 bonecos de tripulantes
			s.runOnServer(x -> {
				bonecos.clear();
				bonecosP.clear();
				List<ServerPlayer> todos = new ArrayList<>(x.getPlayerList().getPlayers());
				for (String n : NOMES) {
					FakePlayer f = FakePlayer.get(x.overworld(), new GameProfile(UUID.nameUUIDFromBytes(n.getBytes()), n));
					bonecos.add(f.getUUID());
					bonecosP.add(f);
					todos.add(f);
					// Os bonecos aparecem de verdade no mundo, para os prints e o radar.
					x.getPlayerList().broadcastAll(net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(f)));
					x.overworld().addNewPlayer(f);
					Mapa.comando(x, "team join acu " + n);
				}
				Partida.iniciar(x, todos, Set.of(eu(x).getUUID()));
			});
			c.waitTicks(25);
			c.takeScreenshot("06_papel_impostor");
			s.runOnServer(x -> Partida.pular());
			exigir(s.computeOnServer(x -> Partida.fase() == Fase.JOGO), "não começou o jogo");
			c.waitTicks(20);
			c.takeScreenshot("06b_slot1_vazio");
			// Radar: contorno vermelho através das paredes, só para o impostor
			s.runOnServer(x -> {
				for (int i = 0; i < 20 * 46; i++) Partida.tickDeTeste(x);
				boneco(x, 1).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ENDER_EYE));
				boneco(x, 2).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
				exigir(com.nasuke.amongcraft.jogo.Radar.usar(eu(x)), "o radar não ligou");
			});
			var longe = s.computeOnServer(x -> boneco(x, 0).position());
			s.runCommand(String.format(java.util.Locale.ROOT, "execute as @a[limit=1] at @s run tp @s ~ ~ ~ facing %.1f %.1f %.1f", longe.x, longe.y + 1, longe.z));
			c.waitTicks(15);
			c.takeScreenshot("06c_radar_ligado");
			exigir(c.computeOnClient(cliente -> com.nasuke.amongcraft.client.Visao.ligada()), "a visão não chegou na tela");
			System.out.println("TESTE|bonecos na tela: " + c.computeOnClient(cliente -> bonecos.stream().filter(b -> cliente.level.getEntity(b) != null).count()));
			for (UUID b : bonecos) {
				String erro = c.computeOnClient(cliente -> {
					var e = cliente.level.getEntity(b);
					if (e == null) return "boneco não apareceu";
					if (!cliente.shouldEntityAppearGlowing(e)) return "sem contorno";
					return e.getTeamColor() == 0xFF3030 ? "" : "cor errada " + e.getTeamColor();
				});
				exigir(erro.isEmpty(), "radar: " + erro);
			}
			// Faca de arremesso: depois de 1 minuto
			s.runOnServer(x -> {
				eu(x).getInventory().setSelectedSlot(2);
				eu(x).connection.send(new net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket(2));
				for (int i = 0; i < 20 * 61; i++) Partida.tickDeTeste(x);
				boneco(x, 4).teleportTo(5.5, Mapa.Y + 1, -7.5);
			});
			s.runCommand("tp @a[limit=1] -6.5 65 -7.5 facing 5.5 65 -7.5");
			c.waitTicks(15);
			s.runOnServer(x -> {
				System.out.println("TESTE|eu em " + eu(x).position() + " olhando " + eu(x).getLookAngle() + ", boneco em " + boneco(x, 4).position()
						+ " caixa " + boneco(x, 4).getBoundingBox() + " vivos " + Partida.vivos().contains(bonecos.get(4)));
				exigir(Partida.arremessar(eu(x)), "não jogou a faca");
			});
			c.waitTicks(1);
			c.takeScreenshot("07a_faca_voando_1");
			c.waitTicks(1);
			c.takeScreenshot("07a_faca_voando_2");
			c.waitTicks(20);
			exigir(s.computeOnServer(x -> !Partida.vivos().contains(bonecos.get(4))), "a faca não acertou o boneco");
			c.takeScreenshot("07b_faca_acertou");
			exigir(s.computeOnServer(x -> Partida.corpos().stream().anyMatch(Partida::temFacaNasCostas)), "sem faca nas costas");
			s.runCommand("tp @a[limit=1] 3 65 -6 facing 5.5 65 -7.5");
			c.waitTicks(15);
			c.takeScreenshot("07c_faca_nas_costas");
			// Faca na parede
			s.runOnServer(x -> {
				for (int i = 0; i < 20 * 61; i++) Partida.tickDeTeste(x);
			});
			s.runCommand("tp @a[limit=1] -1.5 65 -8.5 facing -1.5 65 -20");
			c.waitTicks(10);
			s.runOnServer(x -> exigir(Partida.arremessar(eu(x)), "não jogou a segunda faca"));
			c.waitTicks(10);
			exigir(s.computeOnServer(x -> Partida.facasNaParede()) == 1, "a faca não ficou na parede");
			s.runCommand("tp @a[limit=1] -3.5 65 -9.5 facing -1.5 66.2 -11.5");
			c.waitTicks(10);
			c.takeScreenshot("07d_faca_na_parede");
			// O radar na mão dos outros não aparece; a faca, sim
			exigir(c.computeOnClient(cliente -> cliente.level.getEntity(bonecos.get(1)) instanceof net.minecraft.world.entity.player.Player p && p.getMainHandItem().isEmpty()), "dá para ver o radar na mão dos outros");
			// Ventilação
			var v0 = Mapa.ventilacoes().get(0).pos();
			var v3 = Mapa.ventilacoes().get(3).pos();
			s.runCommand(String.format(java.util.Locale.ROOT, "tp @a[limit=1] %.1f %.1f %.1f facing %d 65 %d", v0.getX() + 1.5, v0.getY() + 0.0, v0.getZ() + 0.5, v0.getX(), v0.getZ()));
			c.waitTicks(10);
			c.takeScreenshot("07e_alcapao_ventilacao");
			s.runOnServer(x -> exigir(com.nasuke.amongcraft.jogo.Ventilacao.clicou(eu(x), v0), "não reconheceu a ventilação"));
			s.runCommand(String.format(java.util.Locale.ROOT, "tp @a[limit=1] %.1f %.1f %.1f", v0.getX() + 0.5, v0.getY() + 0.2, v0.getZ() + 0.5));
			c.waitFor(cliente -> cliente.gui.screen() instanceof com.nasuke.amongcraft.client.TelaVentilacao, 100);
			c.waitTicks(5);
			c.takeScreenshot("07f_menu_ventilacao");
			c.runOnClient(cliente -> {
				net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.nasuke.amongcraft.rede.Pacotes.UsarVentilacao(3));
				cliente.gui.setScreen(null);
			});
			c.waitTicks(20);
			exigir(s.computeOnServer(x -> eu(x).position().distanceTo(net.minecraft.world.phys.Vec3.atCenterOf(v3)) < 2), "não saiu na ventilação escolhida");
			c.takeScreenshot("07g_saiu_na_ventilacao");
			s.runOnServer(x -> {
				ServerPlayer v = boneco(x, 0);
				v.teleportTo(3.5, Mapa.Y + 1, 9.5);
				exigir(Partida.atacar(eu(x), v), "não matou o boneco");
			});
			s.runCommand("tp @a[limit=1] 2.5 65 6.5 facing 3.5 64.6 9.5");
			c.waitTicks(40);
			c.takeScreenshot("07_corpo");

			s.runOnServer(x -> {
				ServerPlayer achou = boneco(x, 1);
				achou.teleportTo(4.5, Mapa.Y + 1, 9.5);
				exigir(Partida.reportar(achou), "não reportou");
			});
			c.waitTicks(12);
			c.takeScreenshot("08_reuniao");
			s.runOnServer(x -> Partida.pular());
			c.waitFor(cliente -> cliente.gui.screen() instanceof TelaVotacao, 100);
			s.runOnServer(x -> {
				Partida.votar(boneco(x, 1), bonecos.get(3));
				Partida.votar(boneco(x, 2), bonecos.get(3));
				Partida.votar(boneco(x, 3), ReuniaoPayload.PULAR);
				exigir(Mapa.contarPedestais(x) == 4, "pedestais: " + Mapa.contarPedestais(x));
			});
			c.waitTicks(30);
			c.takeScreenshot("10_votacao");
			c.getInput().resizeWindow(608, 1080);
			c.waitTicks(15);
			c.takeScreenshot("10b_votacao_vertical");
			c.getInput().resizeWindow(1280, 720);
			c.waitTicks(10);
			c.runOnClient(cliente -> TelaVotacao.votar(bonecos.get(3)));
			c.waitTicks(30);
			exigir(s.computeOnServer(x -> Partida.votosEm(bonecos.get(3))) == 3, "o voto pelo menu não chegou");
			c.takeScreenshot("11_votou");
			c.runOnClient(cliente -> cliente.gui.setScreen(null));
			var alvo = s.computeOnServer(x -> Partida.pedestalDe(bonecos.get(3)));
			s.runCommand(String.format(java.util.Locale.ROOT, "execute as @a[limit=1] at @s run tp @s ~ ~ ~ facing %.2f %.2f %.2f", alvo.x, alvo.y + 2.5, alvo.z));
			c.waitTicks(20);
			c.takeScreenshot("12_numeros_nas_cabecas");
			c.getInput().resizeWindow(608, 1080);
			c.waitTicks(20);
			c.takeScreenshot("13_vertical");
			c.getInput().resizeWindow(1280, 720);
			// Todos votaram: a reunião acaba sozinha 3 segundos depois.
			for (int i = 0; i < 200 && !s.computeOnServer(x -> Partida.fase() == Fase.RESULTADO); i++) c.waitTick();
			exigir(s.computeOnServer(x -> bonecos.get(3).equals(Partida.expulso())), "não expulsou quem tinha mais votos");
			// A mão, momento por momento, vista do pedestal
			exigir(s.computeOnServer(x -> eu(x).getInventory().getSelectedSlot()) == 0, "faca na mão durante a reunião");
			s.runCommand("execute as @a[limit=1] at @s run tp @s ~ ~ ~ facing 0.5 68.8 0.5");
			String[] cenas = {"14a_desce", "14b_agarra", "14c_levanta", "14d_leva", "14e_em_cima", "14f_solta", "14g_vai_embora", "14h_nao_1", "14i_nao_2", "14j_nao_3", "14k_nao_4"};
			int[] espera = {6, 7, 6, 6, 12, 14, 4, 6, 1, 8, 4};
			for (int i = 0; i < cenas.length; i++) {
				c.waitTicks(espera[i]);
				c.takeScreenshot(cenas[i]);
			}
			for (int i = 0; i < 200 && s.computeOnServer(x -> Partida.fase() == Fase.RESULTADO); i++) c.waitTick();
			exigir(s.computeOnServer(x -> Partida.fase() == Fase.JOGO), "não voltou ao jogo");
			s.runOnServer(x -> {
				exigir(eu(x).getInventory().getSelectedSlot() == 0, "não voltou para o slot 1 depois da reunião");
				eu(x).getInventory().setSelectedSlot(2);
				for (int k = 1; k <= 4 && Partida.fase() == Fase.JOGO; k++) {
					if (!Partida.vivos().contains(bonecos.get(k))) continue;
					for (int i = 0; i < 20 * 26; i++) Partida.tickDeTeste(x);
					Partida.atacar(eu(x), boneco(x, k));
				}
			});
			exigir(s.computeOnServer(x -> Partida.fase() == Fase.FIM && !Partida.venceuTripulacao()), "o impostor não venceu");
			c.waitTicks(25);
			c.takeScreenshot("15_vitoria");
			s.runOnServer(x -> Partida.encerrar(x));
			c.waitTicks(10);

			// Agora o expulso é o próprio jogador: a câmera dele, o joinha e a tela em pé
			s.runOnServer(x -> {
				List<ServerPlayer> todos = new ArrayList<>(bonecosP);
				todos.add(eu(x));
				Partida.iniciar(x, todos, Set.of(eu(x).getUUID()));
				Partida.pular();
				exigir(Partida.emergencia(boneco(x, 0)), "sem emergência");
				Partida.pular();
				for (int k = 0; k < 5; k++) Partida.votar(boneco(x, k), eu(x).getUUID());
				Partida.votar(eu(x), ReuniaoPayload.PULAR);
				exigir(Mapa.contarPedestais(x) == 6, "pedestais: " + Mapa.contarPedestais(x));
			});
			for (int i = 0; i < 200 && !s.computeOnServer(x -> Partida.fase() == Fase.RESULTADO); i++) c.waitTick();
			c.waitTicks(2);
			exigir(c.computeOnClient(cliente -> cliente.gui.screen() == null), "o menu de votação ficou por cima da cena");
			c.waitTicks(18);
			c.takeScreenshot("16a_preso_em_primeira_pessoa");
			exigir(s.computeOnServer(x -> eu(x).isPassenger()), "o jogador não foi preso pela mão");
			c.waitTicks(20);
			c.takeScreenshot("16b_em_cima_da_lava");
			c.waitTicks(22);
			c.takeScreenshot("16c_dentro_da_lava");
			exigir(s.computeOnServer(x -> Math.hypot(eu(x).getX() - 0.5, eu(x).getZ() - 0.5) < 1.5 && eu(x).getY() < Mapa.Y + 1.5), "não caiu na lava");
			c.waitTicks(7);
			c.takeScreenshot("16c2_afundou");
			exigir(s.computeOnServer(x -> eu(x).isInLava() || !Partida.vivos().contains(eu(x).getUUID())), "não afundou na lava");
			for (int i = 0; i < 60 && s.computeOnServer(x -> Partida.vivos().contains(eu(x).getUUID())); i++) c.waitTick();
			s.runCommand("tp @a[limit=1] 5.5 68 8.5 facing 0.5 69.2 0.5");
			c.getInput().resizeWindow(608, 1080);
			c.waitTicks(5);
			c.takeScreenshot("16d_joinha_vertical");
			c.getInput().resizeWindow(1280, 720);
			c.waitTicks(3);
			c.takeScreenshot("16e_joinha");
			for (int i = 0; i < 200 && !s.computeOnServer(x -> Partida.fase() == Fase.FIM); i++) c.waitTick();
			exigir(s.computeOnServer(x -> Partida.fase() == Fase.FIM && Partida.venceuTripulacao()), "a tripulação não venceu");
			s.runOnServer(x -> Partida.encerrar(x));
			c.waitTicks(10);
			System.out.println("TESTE|tudo certo");
		}
	}

	private static ServerPlayer eu(MinecraftServer x) {
		return x.getPlayerList().getPlayers().get(0);
	}

	private static ServerPlayer boneco(MinecraftServer x, int i) {
		return bonecosP.get(i);
	}

	private static void exigir(boolean ok, String erro) {
		if (!ok) throw new AssertionError(erro);
	}
}
