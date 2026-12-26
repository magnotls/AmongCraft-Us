package com.nasuke.amongcraft.mapa;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * O desenho do mapa, sorteado pela semente do mundo: 10 x 10 células de 5x5 (parede de 1 entre elas) com o
 * refeitório no meio. Todas as salas se ligam e nenhuma tem menos de duas saídas.
 * Coordenadas já do mundo: o centro da lava é (0, 0).
 */
public final class Labirinto {
	public static final int CELULAS = 10;
	private static final int PASSO = 6;
	/** O mapa vai de -METADE até +METADE. */
	public static final int METADE = CELULAS * PASSO / 2;

	public enum Tipo { PAREDE, CHAO, PORTA, PASSAGEM, REFEITORIO }

	public record Celula(int i, int j) {
		/** Centro da célula no mundo. */
		public int x() {
			return i * PASSO + PASSO / 2 - METADE;
		}

		public int z() {
			return j * PASSO + PASSO / 2 - METADE;
		}
	}

	/** Porta entre duas células; {@code noX} = a pessoa atravessa andando no eixo X. */
	public record Porta(int x, int z, boolean noX, Celula a, Celula b) {
	}

	public static final class Sala {
		public final List<Celula> celulas = new ArrayList<>();
		public String nome = "";
		public int saidas;

		public Celula centro() {
			return celulas.get(0);
		}
	}

	private static final int TAM = 2 * METADE + 1;
	private final Tipo[][] grade = new Tipo[TAM][TAM];
	public final List<Sala> salas = new ArrayList<>();
	public final List<Porta> portas = new ArrayList<>();
	private final Map<Celula, Sala> dona = new HashMap<>();

	public Labirinto(long semente, List<String> nomes) {
		Random r = new Random(semente * 31 + 7);
		for (Tipo[] linha : grade) Arrays.fill(linha, Tipo.PAREDE);

		List<Celula> celulas = new ArrayList<>();
		for (int j = 0; j < CELULAS; j++) for (int i = 0; i < CELULAS; i++) if (!refeitorio(i, j)) celulas.add(new Celula(i, j));

		// Salas, algumas com duas células
		for (Celula c : celulas) {
			if (dona.containsKey(c)) continue;
			Sala s = new Sala();
			s.celulas.add(c);
			dona.put(c, s);
			salas.add(s);
			Celula v = r.nextBoolean() ? new Celula(c.i + 1, c.j) : new Celula(c.i, c.j + 1);

			if (r.nextFloat() < 0.15f && existe(v) && !dona.containsKey(v)) {
				s.celulas.add(v);
				dona.put(v, s);
			}
		}

		for (Sala s : salas) {
			for (Celula c : s.celulas) preencher(c.x() - 2, c.z() - 2, c.x() + 2, c.z() + 2, Tipo.CHAO);
			if (s.celulas.size() == 2) {
				Celula a = s.celulas.get(0), b = s.celulas.get(1);
				int mx = (a.x() + b.x()) / 2, mz = (a.z() + b.z()) / 2;
				if (a.j == b.j) preencher(mx, mz - 2, mx, mz + 2, Tipo.CHAO);
				else preencher(mx - 2, mz, mx + 2, mz, Tipo.CHAO);
			}
		}

		// Refeitório com duas saídas em cada lado
		preencher(-11, -11, 11, 11, Tipo.REFEITORIO);
		for (int d : new int[] {-3, 3}) {
			for (int lado : new int[] {-12, 12}) {
				grade[lado + METADE][d + METADE] = Tipo.PASSAGEM;
				grade[d + METADE][lado + METADE] = Tipo.PASSAGEM;
				dona.get(celulaEm(d, lado + Integer.signum(lado) * 3)).saidas++;
				dona.get(celulaEm(lado + Integer.signum(lado) * 3, d)).saidas++;
			}
		}

		// Portas: primeiro um caminho que liga tudo, depois portas a mais
		Set<Celula> visto = new HashSet<>(Set.of(celulas.get(0)));
		ArrayDeque<Celula> pilha = new ArrayDeque<>(visto);
		while (!pilha.isEmpty()) {
			Celula c = pilha.peek();
			List<Celula> livres = vizinhas(c).stream().filter(v -> !visto.contains(v)).toList();
			if (livres.isEmpty()) {
				pilha.pop();
				continue;
			}
			Celula v = livres.get(r.nextInt(livres.size()));
			visto.add(v);
			pilha.push(v);
			abrir(c, v);
		}
		for (Celula c : celulas) for (Celula v : vizinhas(c)) if (r.nextFloat() < 0.2f) abrir(c, v);

		// Ninguém fica encurralado: toda sala tem pelo menos duas saídas
		for (Sala s : salas) {
			List<Celula[]> opcoes = new ArrayList<>();
			for (Celula c : s.celulas) for (Celula v : vizinhas(c)) opcoes.add(new Celula[] {c, v});
			Collections.shuffle(opcoes, r);
			for (Celula[] o : opcoes) if (s.saidas < 2) abrir(o[0], o[1]);
		}

		// Nomes nas salas de uma célula só
		List<Sala> simples = new ArrayList<>(salas.stream().filter(s -> s.celulas.size() == 1).toList());
		Collections.shuffle(simples, r);
		for (int k = 0; k < nomes.size() && k < simples.size(); k++) simples.get(k).nome = nomes.get(k);
	}

	private static boolean refeitorio(int i, int j) {
		return i >= 3 && i <= 6 && j >= 3 && j <= 6;
	}

	private static boolean existe(Celula c) {
		return c.i >= 0 && c.j >= 0 && c.i < CELULAS && c.j < CELULAS && !refeitorio(c.i, c.j);
	}

	private static List<Celula> vizinhas(Celula c) {
		return List.of(new Celula(c.i + 1, c.j), new Celula(c.i - 1, c.j), new Celula(c.i, c.j + 1), new Celula(c.i, c.j - 1))
				.stream().filter(Labirinto::existe).toList();
	}

	private static Celula celulaEm(int x, int z) {
		return new Celula(Math.floorDiv(x + METADE, PASSO), Math.floorDiv(z + METADE, PASSO));
	}

	private void preencher(int x0, int z0, int x1, int z1, Tipo t) {
		for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) grade[z + METADE][x + METADE] = t;
	}

	private void abrir(Celula a, Celula b) {
		if (dona.get(a) == dona.get(b)) return;
		int x = (a.x() + b.x()) / 2, z = (a.z() + b.z()) / 2;
		if (tipo(x, z) != Tipo.PAREDE) return;
		grade[z + METADE][x + METADE] = Tipo.PORTA;
		portas.add(new Porta(x, z, a.j == b.j, a, b));
		dona.get(a).saidas++;
		dona.get(b).saidas++;
	}

	public Tipo tipo(int x, int z) {
		return Math.abs(x) > METADE || Math.abs(z) > METADE ? null : grade[z + METADE][x + METADE];
	}

	/** Para os testes: de qualquer lugar dá para chegar a qualquer lugar? */
	public boolean tudoLigado() {
		boolean[][] visto = new boolean[TAM][TAM];
		ArrayDeque<int[]> fila = new ArrayDeque<>(List.of(new int[] {0, 0}));
		visto[METADE][METADE] = true;
		while (!fila.isEmpty()) {
			int[] p = fila.poll();
			for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				int x = p[0] + d[0], z = p[1] + d[1];
				Tipo t = tipo(x, z);
				if (t == null || t == Tipo.PAREDE || visto[z + METADE][x + METADE]) continue;
				visto[z + METADE][x + METADE] = true;
				fila.add(new int[] {x, z});
			}
		}
		for (Sala s : salas) for (Celula c : s.celulas) if (!visto[c.z() + METADE][c.x() + METADE]) return false;
		return true;
	}
}
