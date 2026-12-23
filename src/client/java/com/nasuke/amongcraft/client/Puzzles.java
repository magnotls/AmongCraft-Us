package com.nasuke.amongcraft.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import com.nasuke.amongcraft.jogo.Puzzle;

/** Os 11 puzzles. Coordenadas dentro do painel de 240 x 172 (conteúdo a partir de y = 32). */
final class Puzzles {
	private Puzzles() {
	}

	static Jogo criar(Puzzle tipo, Random r, TelaPuzzle tela) {
		Jogo j = switch (tipo) {
			case NUMEROS -> new Numeros(r);
			case FIOS -> new Fios(r);
			case ANEIS -> new Aneis(r);
			case TANQUE -> new Tanque();
			case PAINEIS -> new Paineis(r);
			case RUMO -> new Rumo(r);
			case CODIGO -> new Codigo(r);
			case ALVOS -> new Alvos(r);
			case LIXO -> new Lixo(r);
			case EXAME -> new Exame();
			case SEQUENCIA -> new Sequencia(r);
		};
		j.tela = tela;
		return j;
	}

	abstract static class Jogo {
		TelaPuzzle tela;

		abstract String dica(float t);

		abstract void desenhar(GuiGraphicsExtractor g, int mx, int my, float t);

		void clique(int x, int y) {
		}

		void arrastar(int x, int y) {
		}

		void soltar(int x, int y) {
		}

		void erro() {
			tela.erro();
		}

		void completo() {
			tela.completo();
		}
	}

	// ------------------------------------------------------------ desenho

	static void ret(GuiGraphicsExtractor g, int x, int y, int l, int a, int cor) {
		g.fill(x, y, x + l, y + a, cor);
	}

	static void caixa(GuiGraphicsExtractor g, int x, int y, int l, int a, int cor, int borda) {
		g.fill(x, y, x + l, y + a, borda);
		g.fill(x + 1, y + 1, x + l - 1, y + a - 1, cor);
	}

	static void circulo(GuiGraphicsExtractor g, float cx, float cy, float r, int cor) {
		for (int dy = (int) -r; dy <= r; dy++) {
			int w = (int) Math.sqrt(Math.max(0, r * r - dy * dy));
			g.fill((int) cx - w, (int) cy + dy, (int) cx + w + 1, (int) cy + dy + 1, cor);
		}
	}

	static void linha(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, int esp, int cor) {
		float dx = x1 - x0, dy = y1 - y0;
		int n = (int) Math.max(1, Math.ceil(Math.hypot(dx, dy)));
		for (int i = 0; i <= n; i++) {
			int x = Math.round(x0 + dx * i / n), y = Math.round(y0 + dy * i / n);
			g.fill(x - esp / 2, y - esp / 2, x - esp / 2 + esp, y - esp / 2 + esp, cor);
		}
	}

	static boolean dentro(int x, int y, int rx, int ry, int l, int a) {
		return x >= rx && x < rx + l && y >= ry && y < ry + a;
	}

	static void texto(GuiGraphicsExtractor g, String s, float x, float y, float escala, int cor) {
		Desenho.texto(g, s, x, y, escala, cor, 220);
	}

	// ------------------------------------------------------------ 1. Números de 1 a 10

	static final class Numeros extends Jogo {
		final int[] num = new int[10];
		final boolean[] ok = new boolean[10];
		int prox = 1;

		Numeros(Random r) {
			List<Integer> l = new ArrayList<>();
			for (int i = 1; i <= 10; i++) l.add(i);
			Collections.shuffle(l, r);
			for (int i = 0; i < 10; i++) num[i] = l.get(i);
		}

		int x(int i) {
			return 17 + i % 5 * 42;
		}

		int y(int i) {
			return 48 + i / 5 * 52;
		}

		String dica(float t) {
			return "Clique de 1 a 10, em ordem";
		}

		void desenhar(GuiGraphicsExtractor g, int mx, int my, float t) {
			for (int i = 0; i < 10; i++) {
				boolean em = dentro(mx, my, x(i), y(i), 38, 46);
				caixa(g, x(i), y(i), 38, 46, ok[i] ? 0xFF2EA84F : em ? 0xFF9DB4E6 : 0xFF7088BE, 0xFF20283A);
				texto(g, String.valueOf(num[i]), x(i) + 19, y(i) + 15, 2, ok[i] ? 0xFFFFFFFF : 0xFF10162A);
			}
		}

		void clique(int x, int y) {
			for (int i = 0; i < 10; i++) {
				if (!dentro(x, y, x(i), y(i), 38, 46) || ok[i]) continue;

				if (num[i] == prox) {
					ok[i] = true;
					TelaPuzzle.clique();
					if (++prox > 10) completo();
				} else {
					java.util.Arrays.fill(ok, false);
					prox = 1;
					erro();
				}
				return;
			}
		}
	}

	// ------------------------------------------------------------ 2. Fios

	static final class Fios extends Jogo {
		static final int[] COR = {0xFFE53935, 0xFF2565EE, 0xFFFDD835, 0xFFE040FB};
		final int[] direita = {0, 1, 2, 3};
		final boolean[] ligado = new boolean[4];
		int arrasto = -1;
		int mx;
		int my;

		Fios(Random r) {
			List<Integer> l = new ArrayList<>(List.of(0, 1, 2, 3));
			do Collections.shuffle(l, r); while (l.equals(List.of(0, 1, 2, 3)));
			for (int i = 0; i < 4; i++) direita[i] = l.get(i);
		}

		static int y(int i) {
			return 48 + i * 32;
		}

		int yDireita(int cor) {
			for (int j = 0; j < 4; j++) if (direita[j] == cor) return y(j);
			return 0;
		}

		String dica(float t) {
			return "Arraste cada fio até a ponta da mesma cor";
		}

		void desenhar(GuiGraphicsExtractor g, int mx0, int my0, float t) {
			ret(g, 8, 36, 14, 128, 0xFF3A3F4A);
			ret(g, 218, 36, 14, 128, 0xFF3A3F4A);
			for (int i = 0; i < 4; i++) if (ligado[i]) linha(g, 34, y(i), 206, yDireita(i), 6, COR[i]);
			if (arrasto >= 0) linha(g, 34, y(arrasto), mx, my, 6, COR[arrasto]);

			for (int i = 0; i < 4; i++) {
				ret(g, 8, y(i) - 4, 26, 8, COR[i]);
				ret(g, 32, y(i) - 3, 5, 6, 0xFFC0742E);
				ret(g, 206, y(i) - 4, 26, 8, COR[direita[i]]);
				ret(g, 203, y(i) - 3, 5, 6, 0xFFC0742E);
			}
		}

		void clique(int x, int y) {
			for (int i = 0; i < 4; i++) {
				if (!ligado[i] && x >= 6 && x <= 44 && Math.abs(y - y(i)) <= 9) {
					arrasto = i;
					mx = x;
					my = y;
				}
			}
		}

		void arrastar(int x, int y) {
			mx = x;
			my = y;
		}

		void soltar(int x, int y) {
			if (arrasto < 0) return;
			for (int j = 0; j < 4; j++) {
				if (x >= 192 && x <= 234 && Math.abs(y - y(j)) <= 11) {
					if (direita[j] == arrasto) {
						ligado[arrasto] = true;
						TelaPuzzle.clique();
						if (ligado[0] && ligado[1] && ligado[2] && ligado[3]) completo();
					} else {
						erro();
					}
				}
			}
			arrasto = -1;
		}
	}

	// ------------------------------------------------------------ 3. Anéis 1, 2 e 3

	static final class Aneis extends Jogo {
		static final int[] CY = {58, 102, 146};
		static final int[] COR = {0xFFF2C12E, 0xFF2F6FE0, 0xFF5FE0E8};
		static final float[] VELOCIDADE = {150, 240, 340};
		final float[] inicio = new float[3];
		final boolean[] travado = new boolean[3];
		int atual;
		float t0;

		Aneis(Random r) {
			for (int i = 0; i < 3; i++) inicio[i] = 60 + r.nextInt(240);
		}

		float angulo(int i, float t) {
			if (travado[i]) return 0;
			if (i != atual) return inicio[i];
			return (inicio[i] + VELOCIDADE[i] * (t - t0)) % 360;
		}

		String dica(float t) {
			return "Aperte o botão preto quando o marcador passar na linha";
		}

		void desenhar(GuiGraphicsExtractor g, int mx, int my, float t) {
			for (int i = 0; i < 3; i++) {
				int cx = 70, cy = CY[i];
				circulo(g, cx, cy, 18, travado[i] ? 0xFF3FD07A : COR[i]);
				circulo(g, cx, cy, 12, 0xFFD9DCE2);
				texto(g, String.valueOf(i + 1), cx + 0.5f, cy - 6, 1.5f, 0xFF1A1A1A);
				// A linha: o conector à direita do anel
				ret(g, cx + 19, cy - 3, 34, 6, 0xFF4A4F5A);
				ret(g, cx + 17, cy - 1, 4, 2, 0xFFFFFFFF);
				double a = Math.toRadians(angulo(i, t));
				float px = cx + (float) Math.cos(a) * 15, py = cy + (float) Math.sin(a) * 15;
				ret(g, (int) px - 4, (int) py - 4, 8, 8, 0xFF22252B);
				ret(g, (int) px - 3, (int) py - 3, 6, 6, travado[i] ? 0xFF3FD07A : 0xFF55595F);
				// Luz e botão preto
				caixa(g, 150, cy - 19, 64, 8, travado[i] ? COR[i] : 0xFF050505, 0xFF8A8F99);
				boolean em = i == atual && dentro(mx, my, 156, cy - 7, 52, 18);
				caixa(g, 156, cy - 7, 52, 18, 0xFF0A0A0A, i == atual ? (em ? 0xFFFFFFFF : 0xFFB0B4BC) : 0xFF3A3D44);
			}
		}

		void clique(int x, int y) {
			if (atual > 2 || !dentro(x, y, 156, CY[atual] - 7, 52, 18)) return;
			float t = tela.t();
			float a = angulo(atual, t);
			float dist = Math.min(a, 360 - a);

			if (dist <= 16) {
				travado[atual] = true;
				TelaPuzzle.clique();
				atual++;
				t0 = t;
				if (atual > 2) completo();
			} else {
				erro();
			}
		}
	}

	// ------------------------------------------------------------ 4. Encher o tanque

	static final class Tanque extends Jogo {
		static final float MIN = 0.68f, MAX = 0.84f;
		float nivel;
		boolean enchendo;
		float ultimo = -1;

		String dica(float t) {
			return "Segure o botão e solte na faixa verde";
		}

		void desenhar(GuiGraphicsExtractor g, int mx, int my, float t) {
			float dt = ultimo < 0 ? 0 : t - ultimo;
			ultimo = t;

			if (enchendo) {
				nivel += dt * 0.42f;
				if (nivel >= 1) {
					nivel = 0;
					enchendo = false;
					erro();
				}
			}

			caixa(g, 86, 38, 48, 124, 0xFF0C0F14, 0xFF9AA0AA);
			int h = (int) (120 * nivel);
			ret(g, 88, 160 - h, 44, h, 0xFFF09A2A);
			int y1 = 160 - (int) (120 * MAX), y0 = 160 - (int) (120 * MIN);
			ret(g, 134, y1, 8, y0 - y1, 0xFF3FD07A);
			ret(g, 80, y1, 6, y0 - y1, 0xFF3FD07A);
			boolean em = dentro(mx, my, 156, 84, 64, 32);
			caixa(g, 156, 84, 64, 32, enchendo ? 0xFF303030 : 0xFF0A0A0A, em ? 0xFFFFFFFF : 0xFF8A8F99);
			texto(g, "SEGURAR", 188, 96, 1, 0xFFFFFFFF);
		}

		void clique(int x, int y) {
			if (dentro(x, y, 156, 84, 64, 32)) enchendo = true;
		}

		void soltar(int x, int y) {
			if (!enchendo) return;
			enchendo = false;

			if (nivel >= MIN && nivel <= MAX) {
				completo();
			} else {
				nivel = 0;
				erro();
			}
		}
	}

	// ------------------------------------------------------------ 5. Acender os painéis

	static final class Paineis extends Jogo {
		final boolean[] aceso = new boolean[9];

		Paineis(Random r) {
			java.util.Arrays.fill(aceso, true);
			int apagar = 4 + r.nextInt(3);
			while (apagar > 0) {
				int i = r.nextInt(9);
				if (aceso[i]) {
					aceso[i] = false;
					apagar--;
				}
			}
		}

		int x(int i) {
			return 48 + i % 3 * 50;
		}

		int y(int i) {
			return 40 + i / 3 * 42;
		}

		String dica(float t) {
			return "Clique nos painéis apagados para acender todos";
		}

		void desenhar(GuiGraphicsExtractor g, int mx, int my, float t) {
			for (int i = 0; i < 9; i++) {
				boolean em = !aceso[i] && dentro(mx, my, x(i), y(i), 44, 36);
				caixa(g, x(i), y(i), 44, 36, aceso[i] ? 0xFF3FD07A : em ? 0xFF7A2A2A : 0xFF4A1A1A, 0xFF0B0E13);
				if (aceso[i]) ret(g, x(i) + 6, y(i) + 6, 32, 6, 0xFFB6FFD0);
			}
		}

		void clique(int x, int y) {
			for (int i = 0; i < 9; i++) {
				if (!aceso[i] && dentro(x, y, x(i), y(i), 44, 36)) {
					aceso[i] = true;
					TelaPuzzle.clique();
					boolean todos = true;
					for (boolean b : aceso) todos &= b;
					if (todos) completo();
				}
			}
		}
	}

	// ------------------------------------------------------------ 6. Acertar o rumo

	static final class Rumo extends Jogo {
		static final int CX = 120, CY = 100;
		float nx;
		float ny;
		boolean arrastando;

		Rumo(Random r) {
			double a = r.nextDouble() * Math.PI * 2;
			nx = CX + (float) Math.cos(a) * 70;
			ny = CY + (float) Math.sin(a) * 44;
		}

		String dica(float t) {
			return "Arraste a nave até o centro do alvo";
		}

		void desenhar(GuiGraphicsExtractor g, int mx, int my, float t) {
			ret(g, 20, 36, 200, 128, 0xFF0D1B33);
			for (int x = 40; x < 220; x += 20) ret(g, x, 36, 1, 128, 0xFF16294A);
			for (int y = 56; y < 164; y += 20) ret(g, 20, y, 200, 1, 0xFF16294A);
			circulo(g, CX, CY, 11, 0xFF3FD07A);
			circulo(g, CX, CY, 8, 0xFF0D1B33);
			ret(g, CX - 16, CY, 33, 1, 0xFF3FD07A);
			ret(g, CX, CY - 16, 1, 33, 0xFF3FD07A);
			circulo(g, nx, ny, 7, 0xFFFFFFFF);
			circulo(g, nx, ny, 4, 0xFF5CE1FF);
		}

		void clique(int x, int y) {
			arrastando = Math.hypot(x - nx, y - ny) <= 12;
		}

		void arrastar(int x, int y) {
			if (!arrastando) return;
			nx = Math.max(26, Math.min(214, x));
			ny = Math.max(42, Math.min(158, y));
		}

		void soltar(int x, int y) {
			if (!arrastando) return;
			arrastando = false;
			if (Math.hypot(nx - CX, ny - CY) <= 9) {
				nx = CX;
				ny = CY;
				completo();
			}
		}
	}

	// ------------------------------------------------------------ 7. Digitar o código

	static final class Codigo extends Jogo {
		static final String[] TECLAS = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "C", "0", ""};
		final String codigo;
		String digitado = "";

		Codigo(Random r) {
			codigo = String.format("%04d", r.nextInt(10000));
		}

		int x(int i) {
			return 124 + i % 3 * 34;
		}

		int y(int i) {
			return 62 + i / 3 * 26;
		}

		String dica(float t) {
			return "Digite o código escrito no papel";
		}

		void desenhar(GuiGraphicsExtractor g, int mx, int my, float t) {
			caixa(g, 16, 50, 84, 74, 0xFFF3E7C4, 0xFFB8A57A);
			texto(g, "CÓDIGO", 58, 58, 0.9f, 0xFF6B5A3A);
			texto(g, codigo, 58, 80, 2.2f, 0xFF2A2218);
			caixa(g, 120, 36, 104, 22, 0xFF050805, 0xFF8A8F99);
			texto(g, (digitado + "____").substring(0, 4).replace("", " ").trim(), 172, 42, 1.4f, 0xFF4CFF7A);

			for (int i = 0; i < 12; i++) {
				if (TECLAS[i].isEmpty()) continue;
				boolean em = dentro(mx, my, x(i), y(i), 30, 22);
				caixa(g, x(i), y(i), 30, 22, em ? 0xFF4A5060 : 0xFF2E333D, 0xFF0B0E13);
				texto(g, TECLAS[i], x(i) + 15, y(i) + 7, 1, TECLAS[i].equals("C") ? 0xFFFF7070 : 0xFFFFFFFF);
			}
		}

		void clique(int x, int y) {
			for (int i = 0; i < 12; i++) {
				if (TECLAS[i].isEmpty() || !dentro(x, y, x(i), y(i), 30, 22)) continue;
				TelaPuzzle.clique();

				if (TECLAS[i].equals("C")) {
					digitado = "";
				} else {
					digitado += TECLAS[i];
					if (digitado.length() == 4) {
						if (digitado.equals(codigo)) completo();
						else {
							digitado = "";
							erro();
						}
					}
				}
			}
		}
	}

	// ------------------------------------------------------------ 8. Tiro ao alvo

	static final class Alvos extends Jogo {
		final Random r;
		int acertos;
		int ax;
		int ay;

		Alvos(Random r) {
			this.r = r;
			novo();
		}

		void novo() {
			int x, y;
			do {
				x = 30 + r.nextInt(180);
				y = 50 + r.nextInt(100);
			} while (Math.hypot(x - ax, y - ay) < 50);
			ax = x;
			ay = y;
		}

		String dica(float t) {
			return "Acerte 5 alvos (" + acertos + "/5) — errar dá choque";
		}

		void desenhar(GuiGraphicsExtractor g, int mx, int my, float t) {
			ret(g, 14, 36, 212, 128, 0xFF1C2230);
			circulo(g, ax, ay, 12, 0xFFE53935);
			circulo(g, ax, ay, 8, 0xFFFFFFFF);
			circulo(g, ax, ay, 4, 0xFFE53935);
		}

		void clique(int x, int y) {
			if (!dentro(x, y, 14, 36, 212, 128)) return;

			if (Math.hypot(x - ax, y - ay) <= 14) {
				TelaPuzzle.clique();
				if (++acertos >= 5) completo();
				else novo();
			} else {
				erro();
			}
		}
	}

	// ------------------------------------------------------------ 9. Jogar o lixo fora

	static final class Lixo extends Jogo {
		static final int[] COR = {0xFF6D4C2F, 0xFF4E7A3A, 0xFF7A7A7A, 0xFF8A6A3A, 0xFF3A5A6A, 0xFF5A3A2A};
		final float[][] pos = new float[6][2];
		final boolean[] fora = new boolean[6];
		int arrasto = -1;

		Lixo(Random r) {
			for (int i = 0; i < 6; i++) {
				pos[i][0] = 22 + r.nextInt(110);
				pos[i][1] = 42 + r.nextInt(106);
			}
		}

		String dica(float t) {
			return "Arraste o lixo até a lixeira";
		}

		void desenhar(GuiGraphicsExtractor g, int mx, int my, float t) {
			caixa(g, 162, 66, 56, 92, 0xFF4A4F5A, 0xFF1A1D22);
			ret(g, 158, 58, 64, 8, 0xFF5E6470);
			for (int x = 172; x < 212; x += 10) ret(g, x, 74, 3, 76, 0xFF3A3F48);
			for (int i = 0; i < 6; i++) if (!fora[i]) caixa(g, (int) pos[i][0] - 7, (int) pos[i][1] - 7, 14, 14, COR[i], 0xFF101010);
		}

		void clique(int x, int y) {
			for (int i = 5; i >= 0; i--) {
				if (!fora[i] && Math.abs(x - pos[i][0]) <= 9 && Math.abs(y - pos[i][1]) <= 9) {
					arrasto = i;
					return;
				}
			}
		}

		void arrastar(int x, int y) {
			if (arrasto < 0) return;
			pos[arrasto][0] = x;
			pos[arrasto][1] = y;
		}

		void soltar(int x, int y) {
			if (arrasto < 0) return;
			if (dentro((int) pos[arrasto][0], (int) pos[arrasto][1], 156, 54, 68, 108)) {
				fora[arrasto] = true;
				TelaPuzzle.clique();
				boolean todos = true;
				for (boolean b : fora) todos &= b;
				if (todos) completo();
			}
			arrasto = -1;
		}
	}

	// ------------------------------------------------------------ 10. Exame

	static final class Exame extends Jogo {
		static final float DURACAO = 10;
		float comecou = -1;

		String dica(float t) {
			return comecou < 0 ? "Aperte para começar o exame" : "Exame em andamento... não feche!";
		}

		void desenhar(GuiGraphicsExtractor g, int mx, int my, float t) {
			// Cruz da enfermaria
			ret(g, 108, 46, 24, 64, 0xFFE53935);
			ret(g, 88, 66, 64, 24, 0xFFE53935);

			if (comecou < 0) {
				boolean em = dentro(mx, my, 80, 122, 80, 26);
				caixa(g, 80, 122, 80, 26, em ? 0xFF2E9E4F : 0xFF237A3C, 0xFF0B0E13);
				texto(g, "COMEÇAR", 120, 131, 1, 0xFFFFFFFF);
				return;
			}

			float p = Math.min(1, (t - comecou) / DURACAO);
			caixa(g, 30, 126, 180, 16, 0xFF050805, 0xFF8A8F99);
			ret(g, 32, 128, (int) (176 * p), 12, 0xFF4CFF7A);
			texto(g, (int) (p * 100) + "%", 120, 146, 1, 0xFFFFFFFF);
			if (p >= 1) completo();
		}

		void clique(int x, int y) {
			if (comecou < 0 && dentro(x, y, 80, 122, 80, 26)) {
				comecou = tela.t();
				TelaPuzzle.clique();
			}
		}
	}

	// ------------------------------------------------------------ 11. Sequência de luzes

	static final class Sequencia extends Jogo {
		static final float PASSO = 0.6f;
		final int[] seq = new int[4];
		float mostrarDesde = 0.5f;
		int indice;
		int luzClique = -1;
		float tClique;

		Sequencia(Random r) {
			for (int i = 0; i < 4; i++) {
				do seq[i] = r.nextInt(9); while (i > 0 && seq[i] == seq[i - 1]);
			}
		}

		boolean mostrando(float t) {
			return t < mostrarDesde + PASSO * 4 + 0.2f;
		}

		int x(int i) {
			return 58 + i % 3 * 43;
		}

		int y(int i) {
			return 38 + i / 3 * 43;
		}

		String dica(float t) {
			return mostrando(t) ? "Observe as luzes..." : "Agora repita a sequência (" + indice + "/4)";
		}

		void desenhar(GuiGraphicsExtractor g, int mx, int my, float t) {
			int acesa = -1;
			if (mostrando(t) && t >= mostrarDesde) {
				int passo = (int) ((t - mostrarDesde) / PASSO);
				float dentroDoPasso = (t - mostrarDesde) % PASSO;
				if (passo < 4 && dentroDoPasso < PASSO * 0.7f) acesa = seq[passo];
			}
			if (luzClique >= 0 && t - tClique < 0.2f) acesa = luzClique;

			for (int i = 0; i < 9; i++) {
				boolean em = !mostrando(t) && dentro(mx, my, x(i), y(i), 38, 38);
				caixa(g, x(i), y(i), 38, 38, i == acesa ? 0xFFFFE066 : em ? 0xFF3A4458 : 0xFF262C38, 0xFF0B0E13);
			}
		}

		void clique(int x, int y) {
			float t = tela.t();
			if (mostrando(t)) return;

			for (int i = 0; i < 9; i++) {
				if (!dentro(x, y, x(i), y(i), 38, 38)) continue;
				luzClique = i;
				tClique = t;

				if (seq[indice] == i) {
					TelaPuzzle.clique();
					if (++indice >= 4) completo();
				} else {
					indice = 0;
					mostrarDesde = t + 0.6f;
					erro();
				}
				return;
			}
		}
	}
}
