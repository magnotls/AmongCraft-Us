package com.nasuke.amongcraft.client;

import java.util.Random;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import com.nasuke.amongcraft.AmongCraft;
import com.nasuke.amongcraft.rede.Pacotes;

/**
 * O veredito na tela, no jeito do totem da imortalidade: a luva vem girando de baixo, cresce no meio da tela,
 * faz o gesto (joinha com um pulinho, ou "não" balançando o dedo) e vai embora.
 */
public final class LuvaNaTela {
	private static final Identifier JOINHA = AmongCraft.id("textures/gui/mao_joinha.png");
	private static final Identifier NAO = AmongCraft.id("textures/gui/mao_nao.png");
	private static final int ENTRA = 9;
	private static final int SAI = 7;
	private static final int FAISCAS = 46;
	private static Pacotes.Veredito atual;
	private static long inicio;

	private LuvaNaTela() {
	}

	static void receber(Pacotes.Veredito v) {
		atual = v;
		inicio = agora();
	}

	static void limpar() {
		atual = null;
	}

	/** Para o teste automático. */
	public static boolean aparecendo() {
		return atual != null;
	}

	private static long agora() {
		var mundo = Minecraft.getInstance().level;
		return mundo == null ? 0 : mundo.getGameTime();
	}

	static void desenhar(GuiGraphicsExtractor g, DeltaTracker tempo) {
		if (atual == null) return;
		float t = agora() - inicio + tempo.getGameTimeDeltaPartialTick(false);

		if (t > atual.ticks()) {
			atual = null;
			return;
		}

		float l = g.guiWidth(), a = g.guiHeight();
		float lado = Math.min(l * 0.8f, a * 0.5f);
		float cx = l / 2, cy = a * 0.35f;
		float entra = Mth.clamp(t / ENTRA, 0, 1);
		float sai = Mth.clamp((t - (atual.ticks() - SAI)) / SAI, 0, 1);
		faiscas(g, t, cx, cy, lado);

		// Entrada: sobe de baixo, crescendo, com duas voltas em torno de si; passa um pouco do tamanho e assenta.
		float e = 1 - (1 - entra) * (1 - entra) * (1 - entra);
		float escala = Mth.lerp(e, 0.15f, 1) + 0.18f * Mth.sin(Mth.clamp((t - ENTRA * 0.6f) / 8, 0, 1) * Mth.PI);
		float volta = Mth.cos((1 - e) * Mth.PI * 4);
		float y = Mth.lerp(e, a * 1.1f, cy);
		float angulo = 0;

		if (t > ENTRA) {
			float k = t - ENTRA;
			if (atual.era()) {
				escala += 0.07f * Math.abs(Mth.sin(k * 0.32f)) * (1 - sai);
				angulo = 0.06f * Mth.sin(k * 0.32f);
			} else {
				angulo = 0.36f * Mth.sin(k * 0.62f);
			}
		}

		// Saída: encolhe e some para cima.
		escala *= 1 - sai * sai;
		y -= sai * sai * a * 0.25f;
		if (escala < 0.02f) return;

		g.pose().pushMatrix();
		// Balança pelo punho, não pelo meio da luva.
		float punho = atual.era() ? 0 : lado * 0.4f;
		g.pose().translate(cx, y + punho * escala);
		g.pose().rotate(angulo);
		g.pose().scale(escala * (Math.abs(volta) < 0.04f ? 0.04f : Math.abs(volta)), escala);
		int q = Math.round(lado);
		g.blit(RenderPipelines.GUI_TEXTURED, atual.era() ? JOINHA : NAO, -q / 2, -q / 2 - Math.round(punho), 0, 0, q, q, 512, 512, 512, 512, 0xFFFFFFFF);
		g.pose().popMatrix();
	}

	/** Quadradinhos saltando de trás da luva, como as partículas do totem. */
	private static void faiscas(GuiGraphicsExtractor g, float t, float cx, float cy, float lado) {
		Random r = new Random(inicio);
		int[] cores = atual.era() ? new int[] {0x7CFF9E, 0xFFE24A, 0x35D06A} : new int[] {0xFF4D4D, 0xFFA23A, 0xC21F2E};

		for (int i = 0; i < FAISCAS; i++) {
			float nasce = ENTRA * 0.5f + r.nextFloat() * 12, dura = 14 + r.nextFloat() * 12;
			double dir = r.nextDouble() * Math.PI * 2;
			float forca = lado * (0.35f + r.nextFloat() * 0.75f);
			int cor = cores[r.nextInt(cores.length)], tam = Math.max(2, Math.round(lado * (0.012f + r.nextFloat() * 0.02f)));
			float k = (t - nasce) / dura;
			if (k <= 0 || k >= 1) continue;
			float s = 1 - (1 - k) * (1 - k);
			int x = Math.round(cx + (float) Math.cos(dir) * forca * s);
			int y = Math.round(cy + (float) Math.sin(dir) * forca * s + lado * 0.35f * k * k);
			g.fill(x, y, x + tam, y + tam, (int) ((1 - k * k) * 255) << 24 | cor);
		}
	}
}
