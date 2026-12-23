package com.nasuke.amongcraft.client;

import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;

/** Textos com contorno, painéis e o rosto dos jogadores. */
final class Desenho {
	static final int AMARELO = 0xFFFFD43B;
	static final int VERMELHO = 0xFFFF4D4D;

	private Desenho() {
	}

	/** Na tela em pé (Shorts) o jogo encolhe a interface: aqui o que é do mod cresce de volta. */
	static float ampliar(float largura, float altura) {
		return altura > largura ? Math.max(1f, Math.min(3f, largura / 220f)) : 1f;
	}

	/** Texto centrado em (x, y = topo), reduzido se não couber em {@code larguraMax}. */
	static void texto(GuiGraphicsExtractor g, String texto, float x, float y, float escala, int cor, float larguraMax) {
		if ((cor >>> 24) < 8 || texto.isEmpty()) return;
		Font fonte = Minecraft.getInstance().font;
		int largura = fonte.width(texto);
		float e = Math.min(escala, larguraMax / Math.max(1, largura));
		g.pose().pushMatrix();
		g.pose().translate(x, y + (escala - e) * 4);
		g.pose().scale(e);

		// Texto escuro (em fundo claro) fica sem contorno, senão borra.
		int soma = (cor >> 16 & 0xFF) + (cor >> 8 & 0xFF) + (cor & 0xFF);
		boolean contorno = soma > 260;

		for (int dx = -1; dx <= 1 && contorno; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				if (dx != 0 || dy != 0) g.text(fonte, texto, -largura / 2 + dx, dy, cor & 0xFF000000 | 0x0E0B14, false);
			}
		}

		g.text(fonte, texto, -largura / 2, 0, cor, false);
		g.pose().popMatrix();
	}

	static void painel(GuiGraphicsExtractor g, int x, int y, int l, int a, int fundo, int borda) {
		g.fill(x, y, x + l, y + a, borda);
		g.fill(x + 2, y + 2, x + l - 2, y + a - 2, fundo);
	}

	/** O rosto (com a camada do chapéu) da pele do jogador. */
	static void rosto(GuiGraphicsExtractor g, UUID id, int x, int y, int lado, int cor) {
		Identifier pele = pele(id);
		g.blit(RenderPipelines.GUI_TEXTURED, pele, x, y, 8, 8, lado, lado, 8, 8, 64, 64, cor);
		g.blit(RenderPipelines.GUI_TEXTURED, pele, x, y, 40, 8, lado, lado, 8, 8, 64, 64, cor);
	}

	private static Identifier pele(UUID id) {
		var conexao = Minecraft.getInstance().getConnection();
		PlayerInfo info = conexao == null ? null : conexao.getPlayerInfo(id);
		var skin = info != null ? info.getSkin() : DefaultPlayerSkin.get(id);
		return skin.body().texturePath();
	}
}
