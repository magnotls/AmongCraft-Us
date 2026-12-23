package com.nasuke.amongcraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import com.nasuke.amongcraft.jogo.Puzzle;
import com.nasuke.amongcraft.rede.Pacotes;

/** A janela de um puzzle: painel no meio da tela que se ajusta ao tamanho (inclusive tela em pé). */
public class TelaPuzzle extends Screen {
	static final int L = 240;
	static final int A = 172;
	final Puzzle tipo;
	private final Puzzles.Jogo jogo;
	private final long inicio = System.nanoTime();
	private int choque;
	private int feito = -1;
	private float escala = 1;
	private float px;
	private float py;
	/** Para o teste automático: não manda nada ao servidor. */
	public boolean deMentira;

	public TelaPuzzle(Puzzle tipo, long semente) {
		super(Component.literal(tipo.nome));
		this.tipo = tipo;
		this.jogo = Puzzles.criar(tipo, new java.util.Random(semente), this);
	}

	float t() {
		return (System.nanoTime() - inicio) / 1e9f;
	}

	public boolean terminou() {
		return feito >= 0;
	}

	private void medir() {
		escala = Math.min(width * 0.94f / L, height * 0.86f / A);
		px = (width - L * escala) / 2;
		py = (height - A * escala) / 2;
	}

	private int lx(double mx) {
		return (int) Math.floor((mx - px) / escala);
	}

	private int ly(double my) {
		return (int) Math.floor((my - py) / escala);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
		super.extractRenderState(g, mx, my, delta);
		medir();
		g.pose().pushMatrix();
		g.pose().translate(px, py);
		g.pose().scale(escala);
		Desenho.painel(g, 0, 0, L, A, 0xF2262B36, 0xFF0E0B14);
		g.fill(6, 32, L - 6, A - 6, 0xFF141821);
		Desenho.texto(g, tipo.nome, L / 2f, 6, 1.2f, 0xFFFFFFFF, L - 60);
		Desenho.texto(g, jogo.dica(t()), L / 2f, 20, 0.85f, 0xFFB8C4D6, L - 16);

		Pacotes.Tarefa est = EstadoTarefa.atual();
		if (est.estado() == 2 && !terminou()) {
			Desenho.texto(g, est.segundos() + "s", L - 18, 6, 1.2f, est.segundos() <= 10 ? Desenho.VERMELHO : Desenho.AMARELO, 40);
		}

		jogo.desenhar(g, lx(mx), ly(my), t());

		if (choque > 0) {
			g.fill(0, 0, L, A, ((choque * 12) << 24) | 0xFFE233);
			Desenho.texto(g, "⚡ CHOQUE! ⚡", L / 2f, A / 2f - 12, 2.2f, 0xFFFFE233, L - 10);
		}

		if (feito >= 0) {
			g.fill(0, 0, L, A, 0x7020C060);
			Desenho.texto(g, "FEITO!", L / 2f, A / 2f - 14, 3, 0xFF7CFF9E, L - 10);
		}

		g.pose().popMatrix();
	}

	@Override
	public void tick() {
		if (choque > 0) choque--;
		if (feito >= 0 && ++feito > 18) onClose();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent e, boolean duplo) {
		if (feito < 0 && choque < 6) jogo.clique(lx(e.x()), ly(e.y()));
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
		if (feito < 0) jogo.arrastar(lx(e.x()), ly(e.y()));
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent e) {
		if (feito < 0) jogo.soltar(lx(e.x()), ly(e.y()));
		return true;
	}

	void erro() {
		if (feito >= 0) return;
		choque = 12;
		if (!deMentira) ClientPlayNetworking.send(new Pacotes.ResultadoPuzzle(false));
	}

	void completo() {
		if (feito >= 0) return;
		feito = 0;
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_LEVELUP, 1.4f));
		if (!deMentira) ClientPlayNetworking.send(new Pacotes.ResultadoPuzzle(true));
	}

	static void clique() {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.2f));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
