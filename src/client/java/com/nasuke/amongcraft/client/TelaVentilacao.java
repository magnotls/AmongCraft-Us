package com.nasuke.amongcraft.client;

import java.util.List;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import com.nasuke.amongcraft.rede.Pacotes;

/** Menu da ventilação: o impostor escolhe por qual saída vai aparecer. */
public class TelaVentilacao extends Screen {
	private final List<String> saidas;
	private final int atual;
	private float e = 1;

	public TelaVentilacao(List<String> saidas, int atual) {
		super(Component.literal("Ventilação"));
		this.saidas = saidas;
		this.atual = atual;
	}

	private int yBotao(int i) {
		return 46 + i * 24;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
		super.extractRenderState(g, mx, my, delta);
		e = Desenho.ampliar(width, height);
		float l = width / e;
		int x0 = (int) (l / 2) - 70;
		mx = (int) (mx / e);
		my = (int) (my / e);
		g.pose().pushMatrix();
		g.pose().scale(e);
		Desenho.texto(g, "VENTILAÇÃO", l / 2f, 12, 2, Desenho.VERMELHO, l - 10);
		Desenho.texto(g, "Você está em: " + saidas.get(atual) + " — escolha a saída", l / 2f, 32, 1, 0xFFB8C4D6, l - 10);

		for (int i = 0; i < saidas.size(); i++) {
			boolean aqui = i == atual;
			boolean em = !aqui && mx >= x0 && mx < x0 + 140 && my >= yBotao(i) && my < yBotao(i) + 20;
			Desenho.painel(g, x0, yBotao(i), 140, 20, aqui ? 0xFF2A2A2A : 0xF01B2230, em ? 0xFFFFFFFF : 0xFF3A4458);
			Desenho.texto(g, saidas.get(i), x0 + 70, yBotao(i) + 6, 1, aqui ? 0xFF777777 : 0xFFFFFFFF, 130);
		}

		g.pose().popMatrix();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent ev, boolean duplo) {
		double mx = ev.x() / e, my = ev.y() / e;
		int x0 = (int) (width / e / 2) - 70;

		for (int i = 0; i < saidas.size(); i++) {
			if (i != atual && mx >= x0 && mx < x0 + 140 && my >= yBotao(i) && my < yBotao(i) + 20) {
				ClientPlayNetworking.send(new Pacotes.UsarVentilacao(i));
				onClose();
				return true;
			}
		}

		return super.mouseClicked(ev, duplo);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
