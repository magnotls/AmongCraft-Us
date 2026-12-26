package com.nasuke.amongcraft.client;

import net.minecraft.client.Minecraft;

import com.nasuke.amongcraft.jogo.Fase;
import com.nasuke.amongcraft.rede.ReuniaoPayload;

/** O último estado da reunião que o servidor mandou. Abre e fecha o menu de votação sozinho. */
public final class EstadoReuniao {
	private static ReuniaoPayload atual = ReuniaoPayload.nenhuma();

	private EstadoReuniao() {
	}

	public static ReuniaoPayload atual() {
		return atual;
	}

	public static void receber(ReuniaoPayload novo) {
		Fase antes = atual.fase();
		atual = novo;
		Minecraft cliente = Minecraft.getInstance();
		if (cliente.player == null) return;

		// Reunião começou: fecha a ventilação.
		if (novo.emReuniao() && cliente.gui.screen() instanceof TelaVentilacao) cliente.gui.setScreen(null);

		// Saiu o resultado: o menu fecha para todo mundo ver a cena da mão.
		if (novo.fase() == Fase.VOTACAO && antes != Fase.VOTACAO && novo.possoVotar() && cliente.gui.screen() == null) {
			cliente.gui.setScreen(new TelaVotacao());
		} else if (novo.fase() != Fase.ANUNCIO && novo.fase() != Fase.VOTACAO && cliente.gui.screen() instanceof TelaVotacao) {
			cliente.gui.setScreen(null);
		}
	}
}
