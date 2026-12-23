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

		// Reunião começou: fecha puzzle e ventilação.
		if (novo.emReuniao() && (cliente.gui.screen() instanceof TelaPuzzle || cliente.gui.screen() instanceof TelaVentilacao)) cliente.gui.setScreen(null);

		if (novo.fase() == Fase.VOTACAO && antes != Fase.VOTACAO && novo.possoVotar() && cliente.gui.screen() == null) {
			cliente.gui.setScreen(new TelaVotacao());
		} else if (!novo.emReuniao() && cliente.gui.screen() instanceof TelaVotacao) {
			cliente.gui.setScreen(null);
		}
	}
}
