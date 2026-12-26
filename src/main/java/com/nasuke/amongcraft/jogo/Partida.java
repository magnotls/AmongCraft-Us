package com.nasuke.amongcraft.jogo;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import com.nasuke.amongcraft.AmongCraft;
import com.nasuke.amongcraft.Config;
import com.nasuke.amongcraft.mapa.Mapa;
import com.nasuke.amongcraft.mapa.Portas;
import com.nasuke.amongcraft.rede.Pacotes;
import com.nasuke.amongcraft.rede.ReuniaoPayload;
import com.nasuke.amongcraft.rede.TituloPayload;

/** Uma partida: papéis, ataques, corpos, reuniões, votação, expulsão e fim. Tudo roda no servidor. */
public final class Partida {
	private static final int ANUNCIO = 50;
	private static final int INICIO = 100;
	/** Reunião sem expulso: só o aviso. Com expulso, vale a cena da {@link Mao}. */
	private static final int NINGUEM_SAIU = 60;
	private static final int FIM = 180;
	private static final int SLOT_CORNETA = 1;
	private static final int SLOT_FACA = 2;
	private static final int SLOT_RADAR = 3;

	private static MinecraftServer servidor;
	private static boolean mapaPronto;
	private static Fase fase = Fase.PARADA;
	private static int restam;
	/** Na ordem de entrada; a posição na lista é o pedestal de cada um. */
	private static final Map<UUID, ServerPlayer> jogadores = new LinkedHashMap<>();
	private static final Map<UUID, Integer> pedestal = new HashMap<>();
	/** Os pedestais que existem agora: um para cada vivo na última reunião. */
	private static List<Vec3> lugares = List.of();
	private static final Set<UUID> impostores = new HashSet<>();
	private static final Set<UUID> vivos = new HashSet<>();
	private static final Map<UUID, Integer> recarga = new HashMap<>();
	private static final Map<UUID, Integer> recargaArremesso = new HashMap<>();
	private static final List<FacaVoando> facas = new ArrayList<>();
	/** Facas presas na parede (só enfeite), com o tempo que falta para sumir. */
	private static final List<FacaVoando> presas = new ArrayList<>();
	/** Corpo → faca espetada nas costas. */
	private static final Map<UUID, UUID> facaNasCostas = new HashMap<>();
	/** Escolhidos com /among impostor para a próxima partida. */
	private static final Set<UUID> proximosImpostores = new HashSet<>();
	private static final Map<UUID, Integer> emergencias = new HashMap<>();
	/** Entidade do corpo → posição. */
	private static final Map<UUID, Vec3> corpos = new HashMap<>();
	/** Quem votou → em quem (ou {@link ReuniaoPayload#PULAR}). */
	private static final Map<UUID, UUID> votos = new LinkedHashMap<>();
	/** Pedestal → número flutuante em cima da cabeça. */
	private static final Map<Integer, UUID> placas = new HashMap<>();
	private static String chamou = "";
	private static UUID expulso;
	private static boolean venceuTripulacao;

	private Partida() {
	}

	public static void registrar() {
		ServerTickEvents.END_SERVER_TICK.register(Partida::tick);
		ServerLifecycleEvents.SERVER_STARTED.register(s -> {
			servidor = s;
			Ambiente.preparar(s);
			Mapa.gerar(s.overworld().getSeed());
			if (Mapa.mundoVazio(s) && !Mapa.construido(s)) Mapa.construir(s);
			mapaPronto = Mapa.construido(s);
			Portas.limpar();
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> limpar());
		ServerPlayConnectionEvents.JOIN.register((conexao, envio, s) -> {
			ServerPlayer p = conexao.player;
			Ambiente.entrar(s, p);
			if (p.isPassenger()) p.stopRiding();

			if (rodando()) {
				// Quem entra (ou volta) no meio da partida só assiste.
				vivos.remove(p.getUUID());
				p.setGameMode(GameType.SPECTATOR);
				teleportar(p, Mapa.saguao(), 0);
				enviar(p);
			} else if (Mapa.construido(s)) {
				irParaOSaguao(p);
				Mapa.colocarPedestais(s, s.getPlayerList().getPlayers().size());
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((conexao, s) -> {
			UUID id = conexao.player.getUUID();
			if (!rodando()) Mapa.colocarPedestais(s, (int) s.getPlayerList().getPlayers().stream().filter(j -> !j.getUUID().equals(id)).count());
			if (!rodando() || !jogadores.containsKey(id)) return;
			if (votos.containsKey(id)) votos.remove(id);
			vivos.remove(id);
			if (fase == Fase.JOGO) verificarVitoria();
		});
		// Ninguém se machuca: só morre quem o impostor pega.
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entidade, fonte, dano) -> !(entidade instanceof ServerPlayer));
		AttackEntityCallback.EVENT.register((p, mundo, mao, alvo, acerto) -> {
			if (mundo.isClientSide()) return InteractionResult.PASS;
			if (alvo instanceof ServerPlayer vitima && p instanceof ServerPlayer atacante) {
				atacar(atacante, vitima);
				return InteractionResult.FAIL;
			}
			return corpos.containsKey(alvo.getUUID()) ? InteractionResult.FAIL : InteractionResult.PASS;
		});
		UseEntityCallback.EVENT.register((p, mundo, mao, alvo, acerto) -> {
			if (mundo.isClientSide() || !corpos.containsKey(alvo.getUUID())) return InteractionResult.PASS;
			if (p instanceof ServerPlayer j) reportar(j);
			return InteractionResult.SUCCESS;
		});
		UseItemCallback.EVENT.register((p, mundo, mao) -> {
			if (!mundo.isClientSide() && p instanceof ServerPlayer j && j.getItemInHand(mao).is(Items.IRON_SWORD) && fase == Fase.JOGO) {
				arremessar(j);
				return InteractionResult.PASS;
			}

			if (!mundo.isClientSide() && p instanceof ServerPlayer j && j.getItemInHand(mao).is(Items.ENDER_EYE) && rodando()) {
				Radar.usar(j);
				return InteractionResult.FAIL; // Nada de jogar o olho do Ender.
			}

			if (!mundo.isClientSide() && p instanceof ServerPlayer j && j.getItemInHand(mao).is(Items.GOAT_HORN) && fase == Fase.JOGO) {
				if (corpoPerto(j) != null) {
					reportar(j);
				} else {
					barra(j, Component.literal("Nenhum corpo por perto").withStyle(ChatFormatting.GRAY));
				}
			}
			return InteractionResult.PASS;
		});
		UseBlockCallback.EVENT.register((p, mundo, mao, acerto) -> {
			if (mundo.isClientSide() || !(p instanceof ServerPlayer j)) return InteractionResult.PASS;
			if (acerto.getBlockPos().equals(Mapa.botao())) emergencia(j);
			if (Ventilacao.clicou(j, acerto.getBlockPos())) return InteractionResult.SUCCESS;
			return InteractionResult.PASS;
		});
	}

	// ---------------------------------------------------------------- consultas

	public static boolean rodando() {
		return fase != Fase.PARADA;
	}

	public static Fase fase() {
		return fase;
	}

	public static Set<UUID> impostores() {
		return Collections.unmodifiableSet(impostores);
	}

	public static Set<UUID> vivos() {
		return Collections.unmodifiableSet(vivos);
	}

	public static Collection<UUID> corpos() {
		return Collections.unmodifiableSet(corpos.keySet());
	}

	public static UUID expulso() {
		return expulso;
	}

	public static boolean venceuTripulacao() {
		return venceuTripulacao;
	}

	/** Onde o jogador fica na reunião (para os testes). */
	public static Vec3 pedestalDe(UUID id) {
		Integer i = pedestal.get(id);
		return i == null ? Mapa.saguao() : lugares.get(i);
	}

	public static int votosEm(UUID alvo) {
		return (int) votos.values().stream().filter(alvo::equals).count();
	}

	/** Para os testes: termina a fase atual agora. */
	public static void pular() {
		if (!rodando()) return;
		restam = 1;
		tick(servidor);
	}

	/** Para os testes: um tick da partida. */
	public static void tickDeTeste(MinecraftServer s) {
		tick(s);
	}

	// ---------------------------------------------------------------- começo e fim

	public static void iniciar(MinecraftServer s, List<ServerPlayer> todos, Set<UUID> forcarImpostores) {
		limpar();
		servidor = s;
		if (!Mapa.construido(s)) Mapa.construir(s);
		mapaPronto = true;
		List<ServerPlayer> lista = new ArrayList<>(todos);
		RandomSource sorte = s.overworld().getRandom();
		Collections.shuffle(lista, new java.util.Random(sorte.nextLong()));
		int max = Math.min(lista.size(), Mapa.MAXIMO_DE_JOGADORES);

		for (int i = 0; i < max; i++) {
			ServerPlayer p = lista.get(i);
			jogadores.put(p.getUUID(), p);
			vivos.add(p.getUUID());
			emergencias.put(p.getUUID(), Config.get().reunioes_por_jogador);
		}

		// Impostores: os forçados (testes) ou sorteados.
		int quantos = Config.get().impostores > 0 ? Config.get().impostores : (max >= 8 ? 2 : 1);
		quantos = Math.max(1, Math.min(quantos, (max - 1) / 2));
		Set<UUID> escolhidos = new HashSet<>(forcarImpostores.isEmpty() ? proximosImpostores : forcarImpostores);
		escolhidos.retainAll(jogadores.keySet());
		proximosImpostores.clear();
		impostores.addAll(escolhidos);
		List<UUID> ordem = new ArrayList<>(jogadores.keySet());
		Collections.shuffle(ordem, new java.util.Random(sorte.nextLong()));
		for (UUID id : ordem) if (impostores.size() < quantos && escolhidos.isEmpty()) impostores.add(id);

		for (ServerPlayer p : jogadores.values()) {
			p.setGameMode(GameType.ADVENTURE);
			p.getInventory().clearContent();
			p.setHealth(p.getMaxHealth());

			if (impostores.contains(p.getUUID())) {
				ItemStack faca = new ItemStack(Items.IRON_SWORD);
				faca.set(DataComponents.ITEM_NAME, Component.literal("Faca").withStyle(ChatFormatting.RED));
				p.getInventory().setItem(SLOT_FACA, faca);
				p.getInventory().setItem(SLOT_RADAR, Radar.item());
				p.getInventory().setItem(SLOT_CORNETA, corneta());
				List<String> parceiros = impostores.stream().filter(id -> !id.equals(p.getUUID())).map(id -> nome(jogadores.get(id))).toList();
				titulo(p, "IMPOSTOR", VERMELHO, parceiros.isEmpty() ? "Elimine a tripulação sem ser descoberto"
						: "Seu parceiro: " + String.join(", ", parceiros), CINZA, INICIO);
			} else {
				p.getInventory().setItem(SLOT_CORNETA, corneta());
				titulo(p, "TRIPULANTE", CIANO, impostores.size() == 1 ? "Há 1 impostor entre nós"
						: "Há " + impostores.size() + " impostores entre nós", CINZA, INICIO);
			}
		}

		// Todo mundo com a mão vazia (slot 1): ninguém vê a faca na mão do impostor.
		jogadores.values().forEach(Partida::maoVazia);
		irParaOsPedestais();
		somParaTodos("minecraft:block.beacon.activate", 1);
		mudar(Fase.INICIO, INICIO);
		AmongCraft.LOG.info("Partida começou com {} jogadores, impostores: {}", jogadores.size(),
				impostores.stream().map(id -> nome(jogadores.get(id))).toList());
	}

	/** Seleciona o slot 1, que é sempre vazio. */
	static void maoVazia(ServerPlayer p) {
		p.getInventory().setSelectedSlot(0);
		p.connection.send(new ClientboundSetHeldSlotPacket(0));
	}

	private static ItemStack corneta() {
		ItemStack corneta = new ItemStack(Items.GOAT_HORN);
		corneta.set(DataComponents.ITEM_NAME, Component.literal("Corneta do Among").withStyle(ChatFormatting.YELLOW));
		return corneta;
	}

	/** Volta todo mundo ao normal e apaga tudo da partida. */
	public static void encerrar(MinecraftServer s) {
		servidor = s;
		boolean havia = rodando();
		for (ServerPlayer p : s.getPlayerList().getPlayers()) {
			if (havia) {
				p.getInventory().clearContent();
				irParaOSaguao(p);
			}
		}
		limpar();
		Mapa.colocarPedestais(s, s.getPlayerList().getPlayers().size());
		s.getPlayerList().getPlayers().forEach(Partida::enviar);
	}

	private static void limpar() {
		if (servidor != null) {
			apagarCorpos();
			placas.values().forEach(Partida::apagarEntidade);
			presas.forEach(f -> apagarEntidade(f.entidade));
			Mao.limpar();
			Radar.limpar();
		}
		fase = Fase.PARADA;
		restam = 0;
		jogadores.clear();
		pedestal.clear();
		impostores.clear();
		vivos.clear();
		recarga.clear();
		recargaArremesso.clear();
		presas.clear();
		Ventilacao.limpar();
		facas.forEach(f -> apagarEntidade(f.entidade));
		facas.clear();
		emergencias.clear();
		corpos.clear();
		votos.clear();
		placas.clear();
		chamou = "";
		expulso = null;
	}

	/** Lugar de espera no refeitório, no modo aventura (ninguém quebra o mapa). */
	public static void irParaOSaguao(ServerPlayer p) {
		if (p.gameMode() == GameType.SURVIVAL || p.gameMode() == GameType.SPECTATOR) p.setGameMode(GameType.ADVENTURE);
		Vec3 s = Mapa.saguao();
		teleportar(p, s, 180);
		p.setHealth(p.getMaxHealth());
	}

	/** /among impostor: quem será impostor na próxima partida (vazio = sorteio). */
	public static void definirProximosImpostores(Collection<UUID> ids) {
		proximosImpostores.clear();
		proximosImpostores.addAll(ids);
	}

	public static Set<UUID> proximosImpostores() {
		return Collections.unmodifiableSet(proximosImpostores);
	}

	public static ServerPlayer jogador(UUID id) {
		return jogadores.get(id);
	}

	public static MinecraftServer servidor() {
		return servidor;
	}

	/** Manda uma mensagem do mod (ignora jogadores de teste sem conexão). */
	public static void mandar(ServerPlayer p, net.minecraft.network.protocol.common.custom.CustomPacketPayload pacote) {
		try {
			if (ServerPlayNetworking.canSend(p, pacote.type())) ServerPlayNetworking.send(p, pacote);
		} catch (RuntimeException e) {
			// Jogador de teste.
		}
	}

	/** Som só para um jogador. */
	public static void som(ServerPlayer p, String som, float tom) {
		Mapa.comando(servidor, String.format(Locale.ROOT, "execute as %s at @s run playsound %s master @s ~ ~ ~ 1 %.2f", p.getUUID(), som, tom));
	}

	// ---------------------------------------------------------------- o jogo

	private static void tick(MinecraftServer s) {
		if (s == null) return;
		servidor = s;
		if (s.getTickCount() % 20 == 0) Ambiente.segundo(s);
		if (mapaPronto) {
			tirarDaLava(s);
			// Junta os da partida com os que estão no mundo (os bonecos dos testes não entram na lista do servidor).
			Set<ServerPlayer> todos = new HashSet<>(s.getPlayerList().getPlayers());
			todos.addAll(jogadores.values());
			Portas.tick(s.overworld(), todos);
		}
		if (fase == Fase.PARADA) return;
		facasPresas();

		switch (fase) {
			case JOGO -> {
				recarga.replaceAll((id, t) -> Math.max(0, t - 1));
				recargaArremesso.replaceAll((id, t) -> Math.max(0, t - 1));
				voarFacas();
				devolverDaMaoSecundaria();
				Radar.tick(s.getTickCount());
				Ventilacao.tick();
				if (s.getTickCount() % 10 == 0) avisarImpostores();
			}
			case INICIO, ANUNCIO, VOTACAO -> prender();
			case RESULTADO -> {
				prender();
				if (expulso != null) {
					int t = Mao.FIM - restam;
					Mao.tick(s, t, vivos.contains(expulso) ? jogadores.get(expulso) : null);
					if (t == Mao.VEREDITO) veredito();
					if (t == Mao.VEREDITO + 12) cairNaLava();
				}
			}
			default -> {
			}
		}

		if (fase.reuniao() && s.getTickCount() % 20 == 0) enviarTodos();
		if (--restam > 0) return;

		switch (fase) {
			case INICIO -> comecarJogo();
			case ANUNCIO -> {
				somParaTodos("minecraft:block.note_block.pling", 1.4f);
				mudar(Fase.VOTACAO, Config.ticks(Config.get().reuniao_segundos));
			}
			case VOTACAO -> apurar();
			case RESULTADO -> {
				if (expulso != null && vivos.contains(expulso)) cairNaLava();
				Mao.limpar();
				placas.values().forEach(Partida::apagarEntidade);
				placas.clear();
				if (!verificarVitoria()) comecarJogo();
			}
			case FIM -> encerrar(s);
			default -> {
			}
		}
	}

	private static void mudar(Fase nova, int ticks) {
		fase = nova;
		restam = ticks;
		enviarTodos();
	}

	private static void comecarJogo() {
		int r = Config.ticks(Config.get().recarga_inicial_segundos);
		for (UUID id : impostores) recarga.put(id, r);
		// Arremesso: 1 minuto desde o começo; depois de uma reunião, no mínimo a recarga inicial.
		int ra = Config.ticks(Config.get().recarga_arremesso_segundos);
		for (UUID id : impostores) recargaArremesso.merge(id, ra, (velho, novo) -> Math.max(velho, r));
		facas.forEach(f -> apagarEntidade(f.entidade));
		facas.clear();
		votos.clear();
		expulso = null;
		Radar.comecarJogo();
		espalhar();
		mudar(Fase.JOGO, Integer.MAX_VALUE);
	}

	/** Cada um começa numa sala diferente, longe dos outros e com a mão vazia. */
	private static void espalhar() {
		List<UUID> ordem = new ArrayList<>(vivos);
		java.util.Random r = new java.util.Random(servidor.overworld().getRandom().nextLong());
		Collections.shuffle(ordem, r);
		List<Vec3> salas = Mapa.salasEspalhadas(ordem.size(), r);

		for (int i = 0; i < ordem.size(); i++) {
			ServerPlayer p = jogadores.get(ordem.get(i));
			if (p == null) continue;
			teleportar(p, salas.get(i), r.nextInt(4) * 90);
			maoVazia(p);
		}
	}

	/** A lava é aberta: quem cair nela sem ter sido expulso volta para a praça. */
	private static void tirarDaLava(MinecraftServer s) {
		if (fase == Fase.RESULTADO) return;
		for (ServerPlayer p : s.getPlayerList().getPlayers()) {
			if (p.gameMode() == GameType.SPECTATOR || !Mapa.naLava(p.position())) continue;
			double x = p.getX() - 0.5, z = p.getZ() - 0.5, d = Math.max(0.01, Math.hypot(x, z));
			teleportar(p, d < 0.1 ? Mapa.saguao() : new Vec3(0.5 + x / d * 3, Mapa.Y + 1, 0.5 + z / d * 3), p.getYRot());
			p.clearFire();
		}
	}

	private static void avisarImpostores() {
		for (UUID id : impostores) {
			ServerPlayer p = jogadores.get(id);
			if (p == null || !vivos.contains(id)) continue;
			int t = recarga.getOrDefault(id, 0);
			int ta = recargaArremesso.getOrDefault(id, 0);
			Component ataque = t <= 0 ? Component.literal("⚔ Ataque pronto").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
					: Component.literal("⚔ Ataque em " + (t + 19) / 20 + "s").withStyle(ChatFormatting.GRAY);
			Component jogar = ta <= 0 ? Component.literal("🗡 Arremesso pronto").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
					: Component.literal("🗡 Arremesso em " + (ta + 19) / 20 + "s").withStyle(ChatFormatting.GRAY);
			int tr = Radar.recarga(id);
			Component radar = Radar.ligado(id) ? Component.literal("👁 Radar ligado").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
					: tr <= 0 ? Component.literal("👁 Radar pronto").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)
					: Component.literal("👁 Radar em " + (tr + 19) / 20 + "s").withStyle(ChatFormatting.GRAY);
			barra(p, Component.empty().append(ataque).append(Component.literal("   ")).append(jogar).append(Component.literal("   ")).append(radar));
		}
	}

	/** O impostor acertou alguém com a faca. @return se matou */
	public static boolean atacar(ServerPlayer atacante, ServerPlayer vitima) {
		UUID a = atacante.getUUID();
		UUID v = vitima.getUUID();
		if (fase != Fase.JOGO || !impostores.contains(a) || impostores.contains(v) || !vivos.contains(a) || !vivos.contains(v)) return false;
		if (!atacante.getMainHandItem().is(Items.IRON_SWORD) || recarga.getOrDefault(a, 0) > 0) return false;

		recarga.put(a, Config.ticks(Config.get().recarga_ataque_segundos));
		matar(vitima, Causa.FACA);
		return true;
	}

	/** Do que o jogador morreu. Os outros só veem o corpo: a não ser a faca nas costas, não dá para saber. */
	public enum Causa { FACA, ARREMESSO }

	private static void matar(ServerPlayer vitima, Causa causa) {
		vivos.remove(vitima.getUUID());
		Vec3 pos = new Vec3(vitima.getX(), Math.floor(vitima.getY() + 0.01), vitima.getZ());
		UUID corpo = criarCorpo(vitima, pos);
		corpos.put(corpo, pos);
		if (causa == Causa.ARREMESSO) facaNasCostas.put(corpo, criarFacaNasCostas(pos, vitima.getYRot()));
		som(pos, "minecraft:entity.player.attack.crit", 1);
		som(pos, "minecraft:entity.player.hurt", 0.8f);

		vitima.getInventory().clearContent();
		vitima.setGameMode(GameType.SPECTATOR);
		titulo(vitima, "VOCÊ MORREU", VERMELHO, "Agora você é um fantasma: só assista", CINZA, 80);
		verificarVitoria();
	}

	/** A faca espetada nas costas de quem morreu pela faca voadora. Some junto com o corpo. */
	private static UUID criarFacaNasCostas(Vec3 pos, float yaw) {
		UUID id = UUID.randomUUID();
		Mapa.comando(servidor, String.format(Locale.ROOT,
				"summon minecraft:item_display %.3f %.3f %.3f {UUID:%s,Rotation:[%.1ff,0f],brightness:{sky:15,block:15},"
						+ "item:{id:\"minecraft:iron_sword\",count:1},item_display:\"fixed\",Tags:[\"acu_faca\"],"
						+ "transformation:{left_rotation:[0f,0.7071f,0f,0.7071f],right_rotation:[0f,0f,0.9239f,0.3827f],translation:[0f,0f,0f],scale:[0.8f,0.8f,0.8f]}}",
				pos.x, pos.y + 0.75, pos.z, uuidNbt(id), yaw));
		return id;
	}

	private static void apagarCorpos() {
		corpos.keySet().forEach(Partida::apagarEntidade);
		facaNasCostas.values().forEach(Partida::apagarEntidade);
		corpos.clear();
		facaNasCostas.clear();
	}

	/** O corpo foi morto pela faca voadora? (para os testes) */
	public static boolean temFacaNasCostas(UUID corpo) {
		return facaNasCostas.containsKey(corpo);
	}

	public static int facasNaParede() {
		return presas.size();
	}

	// ---------------------------------------------------------------- faca de arremesso

	private static final class FacaVoando {
		final UUID entidade;
		final UUID dono;
		Vec3 pos;
		final Vec3 dir;
		double andou;
		int idade;

		FacaVoando(UUID entidade, UUID dono, Vec3 pos, Vec3 dir) {
			this.entidade = entidade;
			this.dono = dono;
			this.pos = pos;
			this.dir = dir;
		}
	}

	private static final double VELOCIDADE_FACA = 1.6;
	private static final double ALCANCE_FACA = 200;

	/** O impostor clicou com o botão direito segurando a faca. @return se jogou */
	public static boolean arremessar(ServerPlayer p) {
		UUID id = p.getUUID();
		if (fase != Fase.JOGO || !impostores.contains(id) || !vivos.contains(id) || !p.getMainHandItem().is(Items.IRON_SWORD)) return false;

		int falta = recargaArremesso.getOrDefault(id, 0);
		if (falta > 0) {
			barra(p, Component.literal("🗡 A faca volta em " + (falta + 19) / 20 + "s").withStyle(ChatFormatting.GRAY));
			return false;
		}

		recargaArremesso.put(id, Config.ticks(Config.get().recarga_arremesso_segundos));
		Vec3 dir = p.getLookAngle().normalize();
		Vec3 inicio = p.getEyePosition().add(dir.scale(1.2)).add(0, -0.25, 0);
		UUID faca = UUID.randomUUID();
		float yaw = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
		float pitch = (float) -Math.toDegrees(Math.asin(dir.y));
		Mapa.comando(servidor, String.format(Locale.ROOT,
				"summon minecraft:item_display %.3f %.3f %.3f {UUID:%s,Rotation:[%.1ff,%.1ff],teleport_duration:2,brightness:{sky:15,block:15},item:{id:\"minecraft:iron_sword\",count:1},"
						+ "item_display:\"fixed\",interpolation_duration:1,transformation:{left_rotation:[0f,0.3827f,0f,0.9239f],right_rotation:[0f,0f,-0.9239f,0.3827f],"
						+ "translation:[0f,0f,0f],scale:[0.9f,0.9f,0.9f]},Tags:[\"acu_faca\"]}",
				inicio.x, inicio.y, inicio.z, uuidNbt(faca), yaw, pitch));
		facas.add(new FacaVoando(faca, id, inicio, dir));
		som(inicio, "minecraft:item.trident.throw", 1.3f);
		return true;
	}

	private static void facasPresas() {
		for (var it = presas.iterator(); it.hasNext();) {
			FacaVoando f = it.next();
			if (--f.andou > 0) continue;
			apagarEntidade(f.entidade);
			it.remove();
		}
	}

	private static void voarFacas() {
		ServerLevel mundo = servidor.overworld();

		for (var it = facas.iterator(); it.hasNext();) {
			FacaVoando f = it.next();
			boolean parou = false;

			// Anda em passinhos para não atravessar paredes nem jogadores.
			for (int k = 0; k < 12 && !parou; k++) {
				f.pos = f.pos.add(f.dir.scale(VELOCIDADE_FACA / 12));
				f.andou += VELOCIDADE_FACA / 12;
				net.minecraft.core.BlockPos bp = net.minecraft.core.BlockPos.containing(f.pos);
				var forma = mundo.getBlockState(bp).getCollisionShape(mundo, bp);
				boolean bateu = forma.toAabbs().stream().anyMatch(caixa -> caixa.move(bp).contains(f.pos));

				for (UUID v : List.copyOf(vivos)) {
					if (impostores.contains(v)) continue;
					ServerPlayer alvo = jogadores.get(v);

					if (alvo != null && alvo.getBoundingBox().inflate(0.3).contains(f.pos)) {
						som(f.pos, "minecraft:item.trident.hit", 1);
						matar(alvo, Causa.ARREMESSO);
						parou = true;
						break;
					}
				}

				if (!parou && (bateu || f.andou > ALCANCE_FACA)) {
					som(f.pos, "minecraft:item.trident.hit_ground", 1.2f);
					parou = true;

					if (bateu) {
						// Fica espetada na parede por um tempo.
						f.pos = f.pos.subtract(f.dir.scale(0.35));
						Entity e = mundo.getEntity(f.entidade);
						if (e != null) e.teleportTo(f.pos.x, f.pos.y, f.pos.z);
						f.andou = Config.ticks(Config.get().faca_na_parede_segundos);
						presas.add(f);
					}
				}
			}

			if (parou || fase != Fase.JOGO) {
				if (!presas.contains(f)) apagarEntidade(f.entidade);
				it.remove();
				if (fase != Fase.JOGO) return;
			} else {
				Entity e = mundo.getEntity(f.entidade);
				if (e != null) e.teleportTo(f.pos.x, f.pos.y, f.pos.z);
				// Gira no ar, de ponta a ponta.
				double ang = Math.toRadians(-135 - 70 * ++f.idade) / 2;
				Mapa.comando(servidor, String.format(Locale.ROOT,
						"data merge entity %s {start_interpolation:0,interpolation_duration:1,transformation:{left_rotation:[0f,0.3827f,0f,0.9239f],"
								+ "right_rotation:[0f,0f,%.4ff,%.4ff],translation:[0f,0f,0f],scale:[0.9f,0.9f,0.9f]}}",
						f.entidade, Math.sin(ang), Math.cos(ang)));
				Mapa.comando(servidor, String.format(Locale.ROOT, "particle minecraft:crit %.2f %.2f %.2f 0 0 0 0 1 force", f.pos.x, f.pos.y, f.pos.z));
			}
		}
	}

	/** Se alguém trocar a faca ou a corneta para a mão secundária (tecla F), devolve para o slot dela. */
	private static void devolverDaMaoSecundaria() {
		for (UUID id : vivos) {
			ServerPlayer p = jogadores.get(id);
			if (p == null) continue;
			ItemStack mao = p.getOffhandItem();
			if (mao.isEmpty()) continue;
			int slot = mao.is(Items.IRON_SWORD) ? SLOT_FACA : mao.is(Items.GOAT_HORN) ? SLOT_CORNETA : mao.is(Items.ENDER_EYE) ? SLOT_RADAR : -1;
			if (slot < 0 || !p.getInventory().getItem(slot).isEmpty()) continue;
			p.getInventory().setItem(slot, mao.copy());
			p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, ItemStack.EMPTY);
		}
	}

	/** O corpo deitado no chão: um manequim com a pele de quem morreu. */
	private static UUID criarCorpo(ServerPlayer vitima, Vec3 pos) {
		UUID id = UUID.randomUUID();
		StringBuilder perfil = new StringBuilder("{name:\"").append(nome(vitima)).append('"');
		GameProfile gp = vitima.getGameProfile();
		Collection<Property> texturas = gp.properties().get("textures");

		if (!texturas.isEmpty()) {
			Property t = texturas.iterator().next();
			perfil.append(",id:").append(uuidNbt(gp.id())).append(",properties:[{name:\"textures\",value:\"").append(t.value()).append('"');
			if (t.signature() != null) perfil.append(",signature:\"").append(t.signature()).append('"');
			perfil.append("}]");
		}

		perfil.append('}');
		Mapa.comando(servidor, String.format(Locale.ROOT,
				"summon minecraft:mannequin %.3f %.3f %.3f {UUID:%s,Rotation:[%.1ff,0f],profile:%s,pose:\"swimming\",immovable:1b,"
						+ "hide_description:1b,Invulnerable:1b,Silent:1b,Tags:[\"acu_corpo\"]}",
				pos.x, pos.y, pos.z, uuidNbt(id), vitima.getYRot(), perfil));
		return id;
	}

	static String uuidNbt(UUID id) {
		long m = id.getMostSignificantBits(), l = id.getLeastSignificantBits();
		return "[I;" + (int) (m >> 32) + "," + (int) m + "," + (int) (l >> 32) + "," + (int) l + "]";
	}

	private static UUID corpoPerto(ServerPlayer p) {
		double max = Config.get().distancia_corneta;
		for (var e : corpos.entrySet()) if (e.getValue().distanceTo(p.position()) <= max) return e.getKey();
		return null;
	}

	/** Achou um corpo (clicando nele ou tocando a corneta perto). */
	public static boolean reportar(ServerPlayer p) {
		if (fase != Fase.JOGO || !vivos.contains(p.getUUID()) || corpos.isEmpty()) return false;
		if (corpoPerto(p) == null) return false;
		comecarReuniao(p);
		return true;
	}

	/** Apertou o botão vermelho do refeitório. */
	public static boolean emergencia(ServerPlayer p) {
		if (fase != Fase.JOGO || !vivos.contains(p.getUUID())) return false;
		int sobram = emergencias.getOrDefault(p.getUUID(), 0);

		if (sobram <= 0) {
			barra(p, Component.literal("Você já usou sua reunião de emergência").withStyle(ChatFormatting.GRAY));
			return false;
		}

		emergencias.put(p.getUUID(), sobram - 1);
		comecarReuniao(p);
		return true;
	}

	private static void comecarReuniao(ServerPlayer quem) {
		chamou = nome(quem);
		apagarCorpos();
		Radar.reuniao();
		votos.clear();
		expulso = null;
		irParaOsPedestais();

		for (ServerPlayer p : jogadores.values()) {
			titulo(p, "REUNIÃO", AMARELO, "Por: " + chamou, CINZA, ANUNCIO + 10);
			// Mão vazia e sem os tempos na tela: na reunião ninguém vê a faca do impostor.
			maoVazia(p);
			barra(p, Component.empty());
			if (vivos.contains(p.getUUID())) p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 35, 0, false, false, false));
		}

		somParaTodos("minecraft:block.bell.use", 0.8f);
		somParaTodos("minecraft:item.goat_horn.sound.0", 1);

		for (UUID id : vivos) {
			int i = pedestal.get(id);
			Vec3 pp = lugares.get(i);
			UUID placa = UUID.randomUUID();
			placas.put(i, placa);
			Mapa.comando(servidor, String.format(Locale.ROOT,
					"summon minecraft:text_display %.2f %.2f %.2f {UUID:%s,Tags:[\"acu_placa\"],billboard:\"center\",text:\"\",background:0,shadow:1b,"
							+ "transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[4f,4f,4f]}}",
					pp.x, pp.y + 2.4, pp.z, uuidNbt(placa)));
		}

		mudar(Fase.ANUNCIO, ANUNCIO);
	}

	public static boolean votar(ServerPlayer p, UUID alvo) {
		UUID id = p.getUUID();
		if (fase != Fase.VOTACAO || !vivos.contains(id) || votos.containsKey(id)) return false;
		if (!alvo.equals(ReuniaoPayload.PULAR) && !vivos.contains(alvo)) return false;

		votos.put(id, alvo);
		if (!alvo.equals(ReuniaoPayload.PULAR)) atualizarPlaca(alvo);
		somParaTodos("minecraft:block.note_block.hat", 1.6f);
		// Todos votaram: acaba logo.
		if (votos.size() >= vivos.size()) restam = Math.min(restam, 60);
		enviarTodos();
		return true;
	}

	private static void atualizarPlaca(UUID alvo) {
		UUID placa = placas.get(pedestal.get(alvo));
		if (placa == null) return;
		Mapa.comando(servidor, "data merge entity " + placa + " {text:{text:\"" + votosEm(alvo) + "\",color:\"yellow\",bold:true}}");
	}

	private static void apurar() {
		Map<UUID, Integer> contagem = new HashMap<>();
		int pulos = 0;

		for (UUID alvo : votos.values()) {
			if (alvo.equals(ReuniaoPayload.PULAR)) pulos++;
			else contagem.merge(alvo, 1, Integer::sum);
		}

		int maior = contagem.values().stream().max(Integer::compare).orElse(0);
		List<UUID> primeiros = contagem.entrySet().stream().filter(e -> e.getValue() == maior).map(Map.Entry::getKey).toList();
		expulso = maior > pulos && primeiros.size() == 1 ? primeiros.get(0) : null;

		String t, sub;
		int corSub = CINZA;
		if (expulso == null) {
			t = "NINGUÉM SAIU";
			sub = maior == 0 && pulos == 0 ? "Ninguém votou" : maior > 0 && maior == pulos || primeiros.size() > 1 ? "Empate" : "A maioria pulou";
		} else {
			// Se era ou não o impostor só aparece depois da queda, junto com o gesto da mão.
			t = nome(jogadores.get(expulso)).toUpperCase(Locale.ROOT);
			sub = "Foi o mais votado";
		}

		for (ServerPlayer p : jogadores.values()) titulo(p, t, 0xFFFFFF, sub, corSub, expulso == null ? NINGUEM_SAIU : 30);

		if (expulso == null) {
			somParaTodos("minecraft:block.note_block.bass", 1);
			mudar(Fase.RESULTADO, NINGUEM_SAIU);
			return;
		}

		UUID placa = placas.remove(pedestal.get(expulso));
		if (placa != null) apagarEntidade(placa);
		ServerPlayer p = jogadores.get(expulso);
		if (p != null) Mao.comecar(servidor, p, pedestalDe(expulso));
		mudar(Fase.RESULTADO, Mao.FIM);
	}

	/** Joinha ou "não" na tela de cada um, como o totem da imortalidade, com o destaque embaixo. */
	private static void veredito() {
		if (!Config.get().revelar_expulso) return;
		boolean era = impostores.contains(expulso);
		String nome = nome(jogadores.get(expulso)).toUpperCase(Locale.ROOT);
		for (ServerPlayer p : jogadores.values()) titulo(p, era ? "ERA O IMPOSTOR" : "NÃO ERA O IMPOSTOR", era ? VERDE : VERMELHO, nome, 0xFFFFFF, Mao.FIM - Mao.VEREDITO);
		for (ServerPlayer p : jogadores.values()) mandar(p, new Pacotes.Veredito(era, Mao.FIM - Mao.VEREDITO));
		somParaTodos("minecraft:item.totem.use", era ? 1.2f : 0.8f);
		somParaTodos(era ? "minecraft:entity.player.levelup" : "minecraft:entity.villager.no", era ? 1.1f : 0.8f);
	}

	private static void cairNaLava() {
		ServerPlayer p = jogadores.get(expulso);
		vivos.remove(expulso);
		if (p == null) return;
		p.getInventory().clearContent();
		p.setGameMode(GameType.SPECTATOR);
		p.clearFire();
	}

	/** @return se a partida acabou */
	private static boolean verificarVitoria() {
		long imp = vivos.stream().filter(impostores::contains).count();
		long trip = vivos.size() - imp;
		if (imp > 0 && imp < trip) return false;
		if (fase == Fase.FIM) return true;

		venceuTripulacao = imp == 0;
		String nomes = String.join(", ", impostores.stream().map(id -> nome(jogadores.get(id))).toList());
		String t = venceuTripulacao ? "TRIPULAÇÃO VENCEU" : impostores.size() == 1 ? "IMPOSTOR VENCEU" : "IMPOSTORES VENCERAM";
		String sub = (impostores.size() == 1 ? "Impostor: " : "Impostores: ") + nomes;
		for (ServerPlayer p : jogadores.values()) titulo(p, t, venceuTripulacao ? CIANO : VERMELHO, sub, CINZA, FIM);
		somParaTodos("minecraft:ui.toast.challenge_complete", 1);
		placas.values().forEach(Partida::apagarEntidade);
		placas.clear();
		mudar(Fase.FIM, FIM);
		return true;
	}

	// ---------------------------------------------------------------- pedestais

	private static void irParaOsPedestais() {
		// Um pedestal para cada vivo, nem um a mais.
		lugares = Mapa.pedestais(vivos.size());
		Mapa.colocarPedestais(servidor, vivos.size());
		pedestal.clear();
		for (UUID id : jogadores.keySet()) if (vivos.contains(id)) pedestal.put(id, pedestal.size());

		for (UUID id : vivos) {
			ServerPlayer p = jogadores.get(id);
			if (p == null) continue;
			Vec3 pp = lugares.get(pedestal.get(id));
			teleportar(p, pp, olharParaOCentro(pp));
			p.clearFire();
		}
	}

	private static float olharParaOCentro(Vec3 p) {
		return (float) Math.toDegrees(Math.atan2(-(0.5 - p.x), 0.5 - p.z));
	}

	/** Na reunião ninguém sai do lugar (mas pode olhar em volta). */
	private static void prender() {
		for (UUID id : vivos) {
			ServerPlayer p = jogadores.get(id);
			if (p == null || id.equals(expulso) && fase == Fase.RESULTADO) continue;
			Vec3 pp = lugares.get(pedestal.get(id));
			if (p.position().distanceToSqr(pp) > 0.09) teleportar(p, pp, p.getYRot());
		}
	}

	// ---------------------------------------------------------------- rede e avisos

	private static void enviarTodos() {
		if (servidor == null) return;
		for (ServerPlayer p : servidor.getPlayerList().getPlayers()) enviar(p);
	}

	public static void enviar(ServerPlayer p) {
		ReuniaoPayload estado;

		if (!fase.reuniao()) {
			estado = ReuniaoPayload.nenhuma();
		} else {
			List<ReuniaoPayload.Candidato> lista = new ArrayList<>();
			for (var e : jogadores.entrySet()) {
				lista.add(new ReuniaoPayload.Candidato(e.getKey(), nome(e.getValue()), votosEm(e.getKey()), vivos.contains(e.getKey())));
			}
			int pulos = votosEm(ReuniaoPayload.PULAR);
			UUID meu = votos.getOrDefault(p.getUUID(), ReuniaoPayload.NINGUEM);
			boolean posso = fase == Fase.VOTACAO && vivos.contains(p.getUUID()) && !votos.containsKey(p.getUUID());
			estado = new ReuniaoPayload(fase, (restam + 19) / 20, pulos, chamou, meu, posso, lista);
		}

		try {
			if (ServerPlayNetworking.canSend(p, ReuniaoPayload.TYPE)) ServerPlayNetworking.send(p, estado);
		} catch (RuntimeException e) {
			// Jogador de teste sem conexão de verdade.
		}
	}

	private static String nome(ServerPlayer p) {
		return p == null ? "?" : p.getGameProfile().name();
	}

	private static final int VERMELHO = 0xFF4D4D;
	private static final int VERDE = 0x7CFF9E;
	private static final int CIANO = 0x5CE1FF;
	private static final int AMARELO = 0xFFD43B;
	private static final int CINZA = 0xC8CDD6;

	private static void titulo(ServerPlayer p, String t, int cor, String sub, int corSub, int ticks) {
		try {
			if (ServerPlayNetworking.canSend(p, TituloPayload.TYPE)) {
				ServerPlayNetworking.send(p, new TituloPayload(t, cor, sub, corSub, ticks, fase == Fase.VOTACAO || fase == Fase.RESULTADO));
				return;
			}
		} catch (RuntimeException e) {
			return; // Jogador de teste sem conexão de verdade.
		}

		// Sem o mod: título comum do jogo.
		p.connection.send(new ClientboundSetTitlesAnimationPacket(5, Math.max(10, ticks - 20), 15));
		p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(sub).withColor(corSub)));
		p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(t).withColor(cor)));
	}

	public static void barra(ServerPlayer p, Component texto) {
		p.connection.send(new ClientboundSetActionBarTextPacket(texto));
	}

	static void somParaTodos(String som, float tom) {
		Mapa.comando(servidor, String.format(Locale.ROOT, "execute as @a at @s run playsound %s master @s ~ ~ ~ 1 %.2f", som, tom));
	}

	private static void som(Vec3 p, String som, float tom) {
		Mapa.comando(servidor, String.format(Locale.ROOT, "playsound %s player @a %.2f %.2f %.2f 1 %.2f", som, p.x, p.y, p.z, tom));
	}

	public static void teleportar(ServerPlayer p, Vec3 pos, float yaw) {
		p.teleportTo((ServerLevel) p.level(), pos.x, pos.y, pos.z, Set.<Relative>of(), yaw, 0, false);
	}

	static void apagarEntidade(UUID id) {
		if (servidor == null) return;
		Entity e = servidor.overworld().getEntity(id);
		if (e != null) e.discard();
	}
}
