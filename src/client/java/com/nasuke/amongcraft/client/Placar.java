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
		desenharTopo(g, r, g.guiWidth() / 2f, 6);

		if (r.fase() == Fase.VOTACAO && r.possoVotar()) {
			Desenho.texto(g, "Aperte V para votar", g.guiWidth() / 2f, g.guiHeight() - 72, 1, 0xFFFFFFFF, g.guiWidth() - 10);
		}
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
		Desenho.texto(g, fase + tempo, x, y, 1.6f, cor, 300);

		if (r.fase() != Fase.DISCUSSAO) {
			Desenho.texto(g, "PULARAM: " + r.pulos(), x, y + 17, 1.3f, Desenho.AMARELO, 300);
		}
	}
}
