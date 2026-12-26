package com.nasuke.amongcraft.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

import com.nasuke.amongcraft.rede.TituloPayload;

/** Título grande no meio da tela, que encolhe para caber (inclusive na tela vertical dos Shorts). */
final class Titulo {
	private static TituloPayload atual;
	private static long inicio;

	private Titulo() {
	}

	static void receber(TituloPayload t) {
		atual = t;
		inicio = agora();
	}

	static void limpar() {
		atual = null;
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

		float alfa = Mth.clamp(Math.min(t / 5f, (atual.ticks() - t) / 12f), 0, 1);
		float pop = 1 + 0.25f * (1 - Mth.clamp(t / 6f, 0, 1));
		int a = (int) (alfa * 255) << 24;
		float e = Desenho.ampliar(g.guiWidth(), g.guiHeight());
		float meio = g.guiWidth() / e / 2f;
		float y = g.guiHeight() / e * (atual.embaixo() ? 0.60f : 0.30f);
		float largura = g.guiWidth() / e - 16;
		g.pose().pushMatrix();
		g.pose().scale(e);
		Desenho.texto(g, atual.titulo(), meio, y, (atual.embaixo() ? 3 : 4) * pop, a | atual.cor(), largura);
		Desenho.texto(g, atual.sub(), meio, y + (atual.embaixo() ? 30 : 40), 1.6f, a | atual.corSub(), largura);
		g.pose().popMatrix();
	}
}
