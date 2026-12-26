package com.nasuke.amongcraft.jogo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.joml.Matrix4f;

import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import com.nasuke.amongcraft.mapa.Mapa;

/**
 * A luva branca gigante que desce do céu, pega o expulso, solta na lava e dá o veredito: joinha se era o
 * impostor, "não" com o dedo se não era. É feita de block_display, todos no mesmo ponto (o punho), e cada
 * parte tem a sua matriz. O jogador vai montado num item_display invisível, para o movimento ficar liso.
 */
final class Mao {
	/** Momentos da cena, em ticks. */
	private static final int CHEGOU = 9;
	private static final int FECHOU = 13;
	private static final int LEVANTOU = 21;
	private static final int EM_CIMA = 33;
	static final int SOLTOU = 54;
	static final int VEREDITO = 66;
	private static final int SOBE = 98;
	static final int FIM = 110;

	/** Tamanho de uma unidade do modelo, em blocos: a luva inteira tem uns 5 blocos. */
	private static final float ESCALA = 0.28f;
	/** Do punho até os pés de quem está preso. */
	private static final double PES = 4.4;
	private static final double AFASTA = 0.4;
	private static final double SUBIDA = 3.2;

	/** Um dedo: x, y, z da base, abertura, dobra da 1ª e da 2ª parte, comprimento. */
	private record Pose(float giro, float dx, float dy, float[][] dedos) {
		static Pose entre(Pose a, Pose b, float t) {
			float[][] d = new float[4][7];
			for (int i = 0; i < 4; i++) for (int k = 0; k < 7; k++) d[i][k] = lerp(a.dedos[i][k], b.dedos[i][k], t);
			return new Pose(lerp(a.giro, b.giro, t), lerp(a.dx, b.dx, t), lerp(a.dy, b.dy, t), d);
		}
	}

	private static final Pose ABERTA = new Pose(180, 0, 0, new float[][] {
			{-3, 6.6f, -1.2f, 14, -30, 26, 4.2f}, {0, 6.6f, -1.2f, 0, -30, 26, 4.2f}, {3, 6.6f, -1.2f, -14, -30, 26, 4.2f}, {3.6f, 4, 1.8f, -8, 66, -30, 4.2f}});
	private static final Pose FECHADA = new Pose(180, 0, 0, new float[][] {
			{-3, 6.6f, -1.2f, 9, -26, 62, 4.6f}, {0, 6.6f, -1.2f, 0, -26, 62, 4.6f}, {3, 6.6f, -1.2f, -9, -26, 62, 4.6f}, {3.4f, 4.6f, 1.8f, 12, 42, -66, 4.2f}});
	private static final Pose JOINHA = new Pose(90, 0, -5, new float[][] {
			{-3, 6.4f, 0, 0, 92, 88, 3.4f}, {0, 6.4f, 0, 0, 92, 88, 3.4f}, {3, 6.4f, 0, 0, 92, 88, 3.4f}, {3.6f, 2.6f, .6f, -88, 0, 0, 4.4f}});
	private static final Pose NAO = new Pose(0, -1, -6, new float[][] {
			{-3, 6.4f, 0, 0, 92, 88, 3.4f}, {0, 6.4f, 0, 0, 92, 88, 3.4f}, {3, 6.6f, 0, 0, 0, 0, 4.4f}, {4, 1.6f, 2.9f, 62, 4, 0, 4.4f}});

	private static final int PARTES = 11;
	private static final List<UUID> caixas = new ArrayList<>();
	private static UUID assento;
	private static UUID presa;
	private static Vec3 origem;
	private static Vec3 pos;
	private static float yaw;
	private static boolean revelar;
	private static boolean impostor;
	private static String ultimaPose = "";

	private Mao() {
	}

	/** Começa a cena. {@code de} = pedestal do expulso. */
	static void comecar(MinecraftServer s, ServerPlayer p, Vec3 de, boolean revela, boolean eraImpostor) {
		limpar();
		presa = p.getUUID();
		origem = de;
		revelar = revela;
		impostor = eraImpostor;
		yaw = (float) Math.atan2(0.5 - de.x, 0.5 - de.z);
		pos = punho(de).add(0, 13, 0);
		assento = UUID.randomUUID();
		Mapa.comando(s, String.format(Locale.ROOT, "summon minecraft:item_display %.3f %.3f %.3f {UUID:%s,teleport_duration:1,Tags:[\"acu_mao\"]}",
				de.x, de.y + 0.6, de.z, Partida.uuidNbt(assento)));

		String[] m = matrizes(ABERTA, 0);
		for (int i = 0; i < m.length; i++) {
			UUID id = UUID.randomUUID();
			caixas.add(id);
			boolean vermelha = i / 3 == 1;
			Mapa.comando(s, String.format(Locale.ROOT,
					"summon minecraft:block_display %.3f %.3f %.3f {UUID:%s,teleport_duration:1,interpolation_duration:1,brightness:{sky:15,block:15},view_range:3f,"
							+ "Glowing:1b,glow_color_override:1315860,block_state:{Name:\"minecraft:%s\"},transformation:%s,Tags:[\"acu_mao\"]}",
					pos.x, pos.y, pos.z, Partida.uuidNbt(id), vermelha ? "red_concrete" : "white_concrete", m[i]));
		}
		ultimaPose = String.join("", m);
		Partida.somParaTodos("minecraft:block.beacon.deactivate", 0.5f);
	}

	/** Uma parte da cena. {@code t} = ticks desde o começo. */
	static void tick(MinecraftServer s, int t, ServerPlayer p) {
		if (caixas.isEmpty()) return;
		Vec3 lava = new Vec3(0.5, origem.y + SUBIDA, 0.5);

		// Onde estão os pés do preso
		Vec3 pes = origem;
		if (t > FECHOU) pes = pes.add(0, SUBIDA * suave((t - FECHOU) / (float) (LEVANTOU - FECHOU)), 0);
		if (t > LEVANTOU) pes = pes.lerp(lava, suave((t - LEVANTOU) / (float) (EM_CIMA - LEVANTOU)));

		// A luva
		if (t <= CHEGOU) pos = punho(pes).add(0, 13 * (1 - suave(t / (float) CHEGOU)), 0);
		else if (t <= SOLTOU + 3) pos = punho(pes);
		else if (t <= SOBE) pos = new Vec3(0.5, lava.y + PES - 3.2 * suave((t - SOLTOU - 3) / 9f), 0.5);
		else pos = pos.add(0, 0.25 * (t - SOBE), 0);

		Pose gesto = !revelar ? ABERTA : impostor ? JOINHA : NAO;
		Pose pose = t <= CHEGOU ? ABERTA
				: t <= SOLTOU ? Pose.entre(ABERTA, FECHADA, suave((t - CHEGOU) / (float) (FECHOU - CHEGOU)))
				: t <= SOLTOU + 4 ? Pose.entre(FECHADA, ABERTA, (t - SOLTOU) / 4f)
				: Pose.entre(ABERTA, gesto, suave((t - SOLTOU - 4) / 7f));
		float balanco = 0;
		if (t > EM_CIMA && t <= SOLTOU) balanco = 5 * (float) Math.sin((t - EM_CIMA) * 0.75);
		if (t > VEREDITO && revelar) balanco = impostor ? 0 : 20 * (float) Math.sin((t - VEREDITO) * 0.62);
		if (t > VEREDITO && t <= SOBE && revelar && impostor) pos = pos.add(0, 0.25 * Math.abs(Math.sin((t - VEREDITO) * 0.35)) - 0.12, 0);

		// No veredito a luva encara cada jogador, de qualquer lado do círculo.
		if (t == SOLTOU + 5) {
			yaw = 0;
			ultimaPose = "";
		}
		String[] m = matrizes(pose, balanco);
		String junta = String.join("", m);
		boolean mudou = !junta.equals(ultimaPose);
		ultimaPose = junta;
		String extra = t == SOLTOU + 5 ? "billboard:\"vertical\"," : "";
		for (int i = 0; i < caixas.size(); i++) {
			if (mudou) Mapa.comando(s, "data merge entity " + caixas.get(i) + " {" + extra + "start_interpolation:0,interpolation_duration:1,transformation:" + m[i] + "}");
			mover(s, caixas.get(i), pos);
		}

		if (p != null) levar(s, t, p, pes);
		sons(s, t, pes);
	}

	private static void levar(MinecraftServer s, int t, ServerPlayer p, Vec3 pes) {
		if (t == FECHOU) {
			Partida.maoVazia(p);
			p.getInventory().clearContent();
		}

		if (t >= FECHOU && t < SOLTOU) {
			mover(s, assento, pes.add(0, 0.6, 0));
			Entity e = s.overworld().getEntity(assento);
			if (e != null && p.getVehicle() != e) Mapa.comando(s, "ride " + p.getUUID() + " mount " + assento);
			if (p.getVehicle() == null) Partida.teleportar(p, pes, p.getYRot());
			else if (t % 3 == 0) Partida.barra(p, Component.empty()); // Tira o "aperte Shift para descer".
		} else if (t == SOLTOU) {
			p.stopRiding();
			Partida.teleportar(p, new Vec3(0.5, pes.y, 0.5), p.getYRot());
			Partida.apagarEntidade(assento);
		} else if (t > SOLTOU) {
			// Afunda: não dá para nadar nem para sair pelos lados.
			Vec3 q = p.position();
			if (Math.abs(q.x - 0.5) > 1.1 || Math.abs(q.z - 0.5) > 1.1) Partida.teleportar(p, new Vec3(0.5, Math.min(q.y, Mapa.Y + 0.3), 0.5), p.getYRot());
			if (q.y < Mapa.Y + 1.2) p.connection.send(new ClientboundSetEntityMotionPacket(p.getId(), new Vec3((0.5 - q.x) * 0.2, -0.12, (0.5 - q.z) * 0.2)));
		}
	}

	private static void sons(MinecraftServer s, int t, Vec3 pes) {
		if (t == FECHOU) Partida.somParaTodos("minecraft:entity.iron_golem.attack", 0.6f);
		if (t == LEVANTOU) Partida.somParaTodos("minecraft:entity.ender_dragon.flap", 0.7f);
		if (t == SOLTOU) Partida.somParaTodos("minecraft:entity.item.pickup", 0.5f);
		if (t == SOLTOU + 10) {
			Partida.somParaTodos("minecraft:item.bucket.empty_lava", 0.8f);
			Partida.somParaTodos("minecraft:entity.generic.burn", 1);
			Mapa.comando(s, "particle minecraft:lava 0.5 " + (Mapa.Y + 1.1) + " 0.5 0.8 0.2 0.8 0 40 force");
			Mapa.comando(s, "particle minecraft:large_smoke 0.5 " + (Mapa.Y + 1.3) + " 0.5 0.7 0.3 0.7 0.02 25 force");
		}
		if (t == VEREDITO && revelar) Partida.somParaTodos(impostor ? "minecraft:entity.player.levelup" : "minecraft:entity.villager.no", impostor ? 1.1f : 0.8f);
	}

	private static Vec3 punho(Vec3 pes) {
		return pes.add(-Math.sin(yaw) * AFASTA, PES, -Math.cos(yaw) * AFASTA);
	}

	private static void mover(MinecraftServer s, UUID id, Vec3 para) {
		Entity e = s.overworld().getEntity(id);
		if (e != null && e.position().distanceToSqr(para) > 1e-8) e.teleportTo(para.x, para.y, para.z);
	}

	static boolean ativa() {
		return !caixas.isEmpty();
	}

	static void limpar() {
		caixas.forEach(Partida::apagarEntidade);
		caixas.clear();
		if (assento != null) {
			ServerPlayer p = presa == null ? null : Partida.jogador(presa);
			if (p != null && p.isPassenger()) p.stopRiding();
			Partida.apagarEntidade(assento);
		}
		assento = null;
		presa = null;
	}

	// ---------------------------------------------------------------- modelo

	/** Cada parte são 3 caixas cruzadas: dá o degrau nos cantos, com cara de luva fofa. */
	private static String[] matrizes(Pose p, float balanco) {
		String[] s = new String[PARTES * 3];
		Matrix4f base = new Matrix4f().rotateY(yaw).scale(ESCALA).rotateZ(rad(p.giro + balanco)).translate(0, p.dy, 0).translate(p.dx, 0, 0);
		int n = 0;
		n = parte(s, n, base, 0, -4.2f, 0, 7.4f, 1.6f, 5.6f, .4f);
		n = parte(s, n, base, 0, -2.6f, 0, 8.6f, 2.6f, 6.6f, .5f);
		n = parte(s, n, base, 0, 3, 0, 9, 8.4f, 4.6f, .7f);

		for (float[] d : p.dedos) {
			float l = d[6];
			Matrix4f a = new Matrix4f(base).translate(d[0], d[1], d[2]).rotateZ(rad(d[3])).rotateX(rad(d[4]));
			n = parte(s, n, a, 0, l / 2, 0, 2.7f, l + .8f, 2.7f, .35f);
			Matrix4f b = a.translate(0, l, 0).rotateX(rad(d[5]));
			n = parte(s, n, b, 0, l * .45f, 0, 2.62f, l * .95f + .6f, 2.62f, .35f);
		}
		return s;
	}

	private static int parte(String[] s, int n, Matrix4f m, float x, float y, float z, float l, float a, float p, float g) {
		s[n++] = caixa(m, x, y, z, l, a - 2 * g, p - 2 * g);
		s[n++] = caixa(m, x, y, z, l - 2 * g, a, p - 2 * g);
		s[n++] = caixa(m, x, y, z, l - 2 * g, a - 2 * g, p);
		return n;
	}

	private static String caixa(Matrix4f m, float x, float y, float z, float l, float a, float p) {
		Matrix4f q = new Matrix4f(m).translate(x - l / 2, y - a / 2, z - p / 2).scale(l, a, p);
		StringBuilder b = new StringBuilder("[");
		for (int linha = 0; linha < 4; linha++) {
			for (int col = 0; col < 4; col++) {
				if (b.length() > 1) b.append(',');
				b.append(String.format(Locale.ROOT, "%.4ff", q.get(col, linha)));
			}
		}
		return b.append(']').toString();
	}

	private static float rad(float g) {
		return (float) Math.toRadians(g);
	}

	private static float lerp(float a, float b, float t) {
		return a + (b - a) * t;
	}

	private static float suave(float t) {
		t = Math.max(0, Math.min(1, t));
		return t * t * (3 - 2 * t);
	}
}
