package com.nasuke.amongcraft.client;

import java.util.List;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import com.nasuke.amongcraft.jogo.Fase;
import com.nasuke.amongcraft.rede.ReuniaoPayload;
import com.nasuke.amongcraft.rede.VotoPayload;

/** Menu de votação: o rosto de cada jogador. Clicou, confirmou, votou. */
public class TelaVotacao extends Screen {
	private static final int COLUNAS = 4;
	private static final int CARTAO_L = 104;
	private static final int CARTAO_A = 40;
	private static final int ESPACO = 6;
	private UUID escolhido;

	public TelaVotacao() {
		super(Component.literal("Votação"));
	}

	private ReuniaoPayload r() {
		return EstadoReuniao.atual();
	}

	private int x0() {
		return width / 2 - (COLUNAS * CARTAO_L + (COLUNAS - 1) * ESPACO) / 2;
	}

	private int y0() {
		return 52;
	}

	private int linhas() {
		return Math.max(1, (r().candidatos().size() + COLUNAS - 1) / COLUNAS);
	}

	private int yBotoes() {
		return y0() + linhas() * (CARTAO_A + ESPACO) + 6;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
		super.extractRenderState(g, mx, my, delta);
		ReuniaoPayload r = r();
		Placar.desenharTopo(g, r, width / 2f, 8);
		String dica = r.fase() == Fase.DISCUSSAO ? "Conversem! A votação já vai começar"
				: r.possoVotar() ? "Quem é o impostor?" : r.meuVoto().equals(ReuniaoPayload.NINGUEM) ? "Você não vota" : "Você já votou";
		Desenho.texto(g, dica, width / 2f, 38, 1, 0xFFB8C4D6, width - 10);

		List<ReuniaoPayload.Candidato> lista = r.candidatos();
		for (int i = 0; i < lista.size(); i++) {
			ReuniaoPayload.Candidato c = lista.get(i);
			int x = x0() + i % COLUNAS * (CARTAO_L + ESPACO);
			int y = y0() + i / COLUNAS * (CARTAO_A + ESPACO);
			boolean emCima = podeEscolher(c) && mx >= x && mx < x + CARTAO_L && my >= y && my < y + CARTAO_A;
			boolean meu = c.id().equals(r.meuVoto());
			int borda = c.id().equals(escolhido) || meu ? Desenho.AMARELO : emCima ? 0xFFFFFFFF : 0xFF3A4458;
			Desenho.painel(g, x, y, CARTAO_L, CARTAO_A, c.vivo() ? 0xF01B2230 : 0xC0101218, borda);
			Desenho.rosto(g, c.id(), x + 6, y + 6, 28, c.vivo() ? 0xFFFFFFFF : 0xFF555555);
			Desenho.texto(g, c.nome(), x + 38 + (CARTAO_L - 44) / 2f, y + 10, 1, c.vivo() ? 0xFFFFFFFF : 0xFF777777, CARTAO_L - 44);
			if (!c.vivo()) Desenho.texto(g, "MORTO", x + 38 + (CARTAO_L - 44) / 2f, y + 23, 0.8f, 0xFFAA4444, CARTAO_L - 44);
			if (meu) Desenho.texto(g, "SEU VOTO", x + 38 + (CARTAO_L - 44) / 2f, y + 23, 0.8f, Desenho.AMARELO, CARTAO_L - 44);

			if (c.votos() > 0) {
				// Bolinha com o número de votos, como na cabeça do jogador.
				int bx = x + CARTAO_L - 13, by = y - 5;
				g.fill(bx - 8, by - 1, bx + 9, by + 16, 0xFF0E0B14);
				g.fill(bx - 7, by, bx + 8, by + 15, Desenho.AMARELO);
				Desenho.texto(g, String.valueOf(c.votos()), bx + 0.5f, by + 3.5f, 1, 0xFF1A1200, 20);
			}
		}

		if (r.possoVotar()) {
			botao(g, mx, my, width / 2 - 108, yBotoes(), "VOTAR", escolhido != null, 0xFF2E7D32);
			botao(g, mx, my, width / 2 + 8, yBotoes(), "PULAR", true, 0xFF455A64);
		} else if (r.meuVoto().equals(ReuniaoPayload.PULAR)) {
			Desenho.texto(g, "Você pulou", width / 2f, yBotoes() + 6, 1.2f, Desenho.AMARELO, width);
		}
	}

	private void botao(GuiGraphicsExtractor g, int mx, int my, int x, int y, String texto, boolean ativo, int cor) {
		boolean emCima = ativo && mx >= x && mx < x + 100 && my >= y && my < y + 22;
		Desenho.painel(g, x, y, 100, 22, ativo ? cor : 0xFF2A2A2A, emCima ? 0xFFFFFFFF : 0xFF0E0B14);
		Desenho.texto(g, texto, x + 50, y + 7, 1, ativo ? 0xFFFFFFFF : 0xFF777777, 96);
	}

	private boolean podeEscolher(ReuniaoPayload.Candidato c) {
		return r().possoVotar() && c.vivo();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent evento, boolean duplo) {
		double mx = evento.x(), my = evento.y();
		List<ReuniaoPayload.Candidato> lista = r().candidatos();

		for (int i = 0; i < lista.size(); i++) {
			int x = x0() + i % COLUNAS * (CARTAO_L + ESPACO);
			int y = y0() + i / COLUNAS * (CARTAO_A + ESPACO);

			if (podeEscolher(lista.get(i)) && mx >= x && mx < x + CARTAO_L && my >= y && my < y + CARTAO_A) {
				escolhido = lista.get(i).id().equals(escolhido) ? null : lista.get(i).id();
				clique();
				return true;
			}
		}

		if (r().possoVotar() && my >= yBotoes() && my < yBotoes() + 22) {
			if (escolhido != null && mx >= width / 2 - 108 && mx < width / 2 - 8) {
				votar(escolhido);
				return true;
			}

			if (mx >= width / 2 + 8 && mx < width / 2 + 108) {
				votar(ReuniaoPayload.PULAR);
				return true;
			}
		}

		return super.mouseClicked(evento, duplo);
	}

	/** Também usado pelo teste automático. */
	public static void votar(UUID alvo) {
		ClientPlayNetworking.send(new VotoPayload(alvo));
		clique();
	}

	private static void clique() {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
