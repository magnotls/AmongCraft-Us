package com.nasuke.amongcraft.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import com.nasuke.amongcraft.jogo.Fase;
import com.nasuke.amongcraft.rede.ReuniaoPayload;

/** No alto, no meio da tela: fase da reunião, tempo e quantos pularam. */
final class Placar {
	private Placar() {
	}

	static void desenhar(GuiGraphicsExtractor g, DeltaTracker tempo) {
		ReuniaoPayload r = EstadoReuniao.atual();
		Minecraft cliente = Minecraft.getInstance();
		if (!r.emReuniao() || r.fase() == Fase.ANUNCIO || cliente.gui.screen() instanceof TelaVotacao) return;
		float e = Desenho.ampliar(g.guiWidth(), g.guiHeight());
		float l = g.guiWidth() / e;
		g.pose().pushMatrix();
		g.pose().scale(e);
		desenharTopo(g, r, l / 2f, 6);
		if (r.fase() == Fase.VOTACAO && r.possoVotar()) Desenho.texto(g, "Aperte V para votar", l / 2f, 44, 1, 0xFFFFFFFF, l - 10);
		g.pose().popMatrix();
	}

	/** Usado também no menu de votação. */
	static void desenharTopo(GuiGraphicsExtractor g, ReuniaoPayload r, float x, int y) {
		String fase = switch (r.fase()) {
			case DISCUSSAO -> "DISCUSSÃO";
			case VOTACAO -> "VOTAÇÃO";
			case RESULTADO -> "RESULTADO";
			default -> "REUNIÃO";
		};
		String tempo = r.fase() == Fase.RESULTADO ? "" : "  " + r.segundos() + "s";
		int cor = r.fase() == Fase.VOTACAO && r.segundos() <= 10 ? Desenho.VERMELHO : 0xFFFFFFFF;
		Desenho.texto(g, fase + tempo, x, y, 1.6f, cor, 2 * x - 8);

		if (r.fase() != Fase.DISCUSSAO) {
			Desenho.texto(g, "PULARAM: " + r.pulos(), x, y + 17, 1.3f, Desenho.AMARELO, 2 * x - 8);
		}
	}
}
