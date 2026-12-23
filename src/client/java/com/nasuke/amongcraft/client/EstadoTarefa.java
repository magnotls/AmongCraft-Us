package com.nasuke.amongcraft.client;

import net.minecraft.client.Minecraft;

import com.nasuke.amongcraft.rede.Pacotes;

/** O puzzle atual deste jogador, como o servidor mandou. */
public final class EstadoTarefa {
	private static Pacotes.Tarefa atual = Pacotes.Tarefa.nenhuma();

	private EstadoTarefa() {
	}

	public static Pacotes.Tarefa atual() {
		return atual;
	}

	/** Também usado pelo teste automático. */
	public static void receber(Pacotes.Tarefa t) {
		atual = t;
		Minecraft c = Minecraft.getInstance();
		// Não está mais fazendo o puzzle (acabou o tempo, morreu...): fecha a janela.
		if (t.estado() != 2 && c.gui.screen() instanceof TelaPuzzle tela && !tela.terminou() && !tela.deMentira) c.gui.setScreen(null);
	}
}
