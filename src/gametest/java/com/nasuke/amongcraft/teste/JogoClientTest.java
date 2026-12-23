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
			s.runCommand("tp @a 0.5 112 44 facing 0.5 60 0.5");
			c.waitTicks(10);
			mundo.getConnection().waitForChunksRender();
			c.waitTicks(30);
			c.takeScreenshot("02_mapa_de_cima");
			s.runCommand("tp @a -7 72 12 facing 0.5 64 0.5");
			c.waitTicks(30);
			c.takeScreenshot("03_refeitorio");
			s.runCommand("tp @a -18 66.5 -22 facing -24 65 -26");
			c.waitTicks(30);
			c.takeScreenshot("04_motores");
			s.runCommand("tp @a -6 66.5 25 facing -10 65.5 24");
			c.waitTicks(30);
			c.takeScreenshot("05_eletrica");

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
				}
				Partida.iniciar(x, todos, Set.of(eu(x).getUUID()));
			});
			c.waitTicks(25);
			c.takeScreenshot("06_papel_impostor");
			s.runOnServer(x -> Partida.pular());
			exigir(s.computeOnServer(x -> Partida.fase() == Fase.JOGO), "não começou o jogo");
			c.takeScreenshot("06b_slot1_vazio");
			// Faca de arremesso: depois de 1 minuto
			s.runOnServer(x -> {
				eu(x).getInventory().setSelectedSlot(2);
				eu(x).connection.send(new net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket(2));
				for (int i = 0; i < 20 * 61; i++) Partida.tickDeTeste(x);
				boneco(x, 4).teleportTo(-12.5, Mapa.Y + 1, -1.5);
			});
			s.runCommand("tp @a -12.5 65 -9.5 facing -12.5 65 -1.5");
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
			s.runOnServer(x -> {
				ServerPlayer v = boneco(x, 0);
				v.teleportTo(-24.5, Mapa.Y + 1, -20.5);
				exigir(Partida.atacar(eu(x), v), "não matou o boneco");
			});
			s.runCommand("tp @a -21.5 65 -17.5 facing -24.5 64.6 -20.5");
			c.waitTicks(40);
			c.takeScreenshot("07_corpo");

			s.runOnServer(x -> {
				ServerPlayer achou = boneco(x, 1);
				achou.teleportTo(-23.5, Mapa.Y + 1, -20.5);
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
			s.runCommand(String.format(java.util.Locale.ROOT, "execute as @a at @s run tp @s ~ ~ ~ facing %.2f %.2f %.2f", alvo.x, alvo.y + 2.5, alvo.z));
			c.waitTicks(20);
			c.takeScreenshot("12_numeros_nas_cabecas");
			c.getInput().resizeWindow(608, 1080);
			c.waitTicks(20);
			c.takeScreenshot("13_vertical");
			c.getInput().resizeWindow(1280, 720);
			// Todos votaram: a reunião acaba sozinha 3 segundos depois.
			for (int i = 0; i < 200 && !s.computeOnServer(x -> Partida.fase() == Fase.RESULTADO); i++) c.waitTick();
			exigir(s.computeOnServer(x -> bonecos.get(3).equals(Partida.expulso())), "não expulsou quem tinha mais votos");
			c.waitTicks(30);
			c.takeScreenshot("14_expulso");
			c.getInput().resizeWindow(608, 1080);
			c.waitTicks(10);
			c.takeScreenshot("14b_expulso_vertical");
			c.getInput().resizeWindow(1280, 720);
			s.runOnServer(x -> Partida.pular());
			exigir(s.computeOnServer(x -> Partida.fase() == Fase.JOGO), "não voltou ao jogo");
			s.runOnServer(x -> {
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
