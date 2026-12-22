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
	private static final int ESPACO = 6;
	private int COLUNAS = 4;
	private int CARTAO_L = 104;
	private int CARTAO_A = 40;
	private int BOTAO_L = 100;
	private float e = 1;
	private int L;
	private int A;
	private UUID escolhido;

	public TelaVotacao() {
		super(Component.literal("Votação"));
	}

	/** Cabe tudo na tela: 4, 3 ou 2 colunas e cartões mais baixos se faltar altura. */
	private void medir() {
		e = Desenho.ampliar(width, height);
		L = (int) (width / e);
		A = (int) (height / e);
		int n = Math.max(1, r().candidatos().size());
		COLUNAS = L >= 4 * 96 + 3 * ESPACO + 12 ? 4 : L >= 3 * 96 + 2 * ESPACO + 12 ? 3 : 2;
		CARTAO_L = Math.min(104, (L - 12 - (COLUNAS - 1) * ESPACO) / COLUNAS);
		int linhas = (n + COLUNAS - 1) / COLUNAS;
		int sobra = A - y0() - 40;
		CARTAO_A = Math.max(22, Math.min(40, sobra / linhas - ESPACO));
		BOTAO_L = Math.min(100, (L - 30) / 2);
	}

	private ReuniaoPayload r() {
		return EstadoReuniao.atual();
	}

	private int x0() {
		return L / 2 - (COLUNAS * CARTAO_L + (COLUNAS - 1) * ESPACO) / 2;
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
		medir();
		g.pose().pushMatrix();
		g.pose().scale(e);
		mx = (int) (mx / e);
		my = (int) (my / e);
		ReuniaoPayload r = r();
		Placar.desenharTopo(g, r, L / 2f, 8);
		String dica = r.fase() == Fase.DISCUSSAO ? "Conversem! A votação já vai começar"
				: r.possoVotar() ? "Quem é o impostor?" : r.meuVoto().equals(ReuniaoPayload.NINGUEM) ? "Você não vota" : "Você já votou";
		Desenho.texto(g, dica, L / 2f, 38, 1, 0xFFB8C4D6, L - 10);

		List<ReuniaoPayload.Candidato> lista = r.candidatos();
		for (int i = 0; i < lista.size(); i++) {
			ReuniaoPayload.Candidato c = lista.get(i);
			int x = x0() + i % COLUNAS * (CARTAO_L + ESPACO);
			int y = y0() + i / COLUNAS * (CARTAO_A + ESPACO);
			boolean emCima = podeEscolher(c) && mx >= x && mx < x + CARTAO_L && my >= y && my < y + CARTAO_A;
			boolean meu = c.id().equals(r.meuVoto());
			int borda = c.id().equals(escolhido) || meu ? Desenho.AMARELO : emCima ? 0xFFFFFFFF : 0xFF3A4458;
			Desenho.painel(g, x, y, CARTAO_L, CARTAO_A, c.vivo() ? 0xF01B2230 : 0xC0101218, borda);
			int lado = CARTAO_A - 12;
			float meio = x + lado + 10 + (CARTAO_L - lado - 14) / 2f;
			float esp = CARTAO_L - lado - 16;
			float ty = y + CARTAO_A / 2f - (CARTAO_A >= 34 ? 10 : 4);
			Desenho.rosto(g, c.id(), x + 6, y + 6, lado, c.vivo() ? 0xFFFFFFFF : 0xFF555555);
			Desenho.texto(g, c.nome(), meio, ty, 1, c.vivo() ? 0xFFFFFFFF : 0xFF777777, esp);
			float ty2 = CARTAO_A >= 34 ? ty + 13 : ty;
			if (!c.vivo()) Desenho.texto(g, "MORTO", meio, ty2, 0.8f, 0xFFAA4444, esp);
			if (meu) Desenho.texto(g, "SEU VOTO", meio, ty2, 0.8f, Desenho.AMARELO, esp);

			if (c.votos() > 0) {
				// Bolinha com o número de votos, como na cabeça do jogador.
				int bx = x + 6 + (CARTAO_A - 12), by = y - 3; // No canto do rosto, longe do nome.
				g.fill(bx - 8, by - 1, bx + 9, by + 16, 0xFF0E0B14);
				g.fill(bx - 7, by, bx + 8, by + 15, Desenho.AMARELO);
				Desenho.texto(g, String.valueOf(c.votos()), bx + 0.5f, by + 3.5f, 1, 0xFF1A1200, 20);
			}
		}

		if (r.possoVotar()) {
			botao(g, mx, my, L / 2 - BOTAO_L - 8, yBotoes(), "VOTAR", escolhido != null, 0xFF2E7D32);
			botao(g, mx, my, L / 2 + 8, yBotoes(), "PULAR", true, 0xFF455A64);
		} else if (r.meuVoto().equals(ReuniaoPayload.PULAR)) {
			Desenho.texto(g, "Você pulou", L / 2f, yBotoes() + 6, 1.2f, Desenho.AMARELO, L);
		}

		g.pose().popMatrix();
	}

	private void botao(GuiGraphicsExtractor g, int mx, int my, int x, int y, String texto, boolean ativo, int cor) {
		boolean emCima = ativo && mx >= x && mx < x + BOTAO_L && my >= y && my < y + 22;
		Desenho.painel(g, x, y, BOTAO_L, 22, ativo ? cor : 0xFF2A2A2A, emCima ? 0xFFFFFFFF : 0xFF0E0B14);
		Desenho.texto(g, texto, x + BOTAO_L / 2f, y + 7, 1, ativo ? 0xFFFFFFFF : 0xFF777777, BOTAO_L - 4);
	}

	private boolean podeEscolher(ReuniaoPayload.Candidato c) {
		return r().possoVotar() && c.vivo();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent evento, boolean duplo) {
		medir();
		double mx = evento.x() / e, my = evento.y() / e;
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
			if (escolhido != null && mx >= L / 2 - BOTAO_L - 8 && mx < L / 2 - 8) {
				votar(escolhido);
				return true;
			}

			if (mx >= L / 2 + 8 && mx < L / 2 + 8 + BOTAO_L) {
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
