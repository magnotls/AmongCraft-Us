package com.nasuke.amongcraft.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import com.nasuke.amongcraft.jogo.Puzzle;
import com.nasuke.amongcraft.rede.Pacotes;

/** No alto da tela, durante o jogo: para onde ir, qual puzzle e quanto tempo falta. */
final class AvisoTarefa {
	private AvisoTarefa() {
	}

	static void desenhar(GuiGraphicsExtractor g, DeltaTracker tempo) {
		Minecraft c = Minecraft.getInstance();
		Pacotes.Tarefa t = EstadoTarefa.atual();
		if (c.player == null || t.estado() == 0 || EstadoReuniao.atual().emReuniao() || c.gui.screen() instanceof TelaPuzzle) return;

		float e = Desenho.ampliar(g.guiWidth(), g.guiHeight());
		float l = g.guiWidth() / e;
		g.pose().pushMatrix();
		g.pose().scale(e);
		float x = l / 2f;
		Puzzle p = t.puzzle() >= 0 && t.puzzle() < Puzzle.values().length ? Puzzle.values()[t.puzzle()] : null;
		int corTempo = t.segundos() <= 10 ? Desenho.VERMELHO : 0xFFFFFFFF;

		if (t.estado() == 3) {
			Desenho.texto(g, "Descanse: " + t.segundos() + "s", x, 6, 1, 0xFFB8C4D6, l - 10);
		} else if (p != null) {
			Desenho.texto(g, "PUZZLE: " + p.nome, x, 5, 1.3f, Desenho.AMARELO, l - 10);
			int metros = (int) Math.sqrt(c.player.distanceToSqr(t.x() + 0.5, t.y() + 0.5, t.z() + 0.5));

			if (t.estado() == 1) {
				Desenho.texto(g, "Vá até " + p.sala + " · " + metros + " m · " + t.segundos() + "s", x, 19, 1, corTempo, l - 10);
			} else {
				Desenho.texto(g, "Volte ao puzzle! " + t.segundos() + "s", x, 19, 1, Desenho.VERMELHO, l - 10);
			}
		}

		g.pose().popMatrix();
	}
}
