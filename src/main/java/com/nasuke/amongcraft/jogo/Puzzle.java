package com.nasuke.amongcraft.jogo;

/** Os puzzles, um por sala. */
public enum Puzzle {
	NUMEROS("Números de 1 a 10", "ADMIN"),
	FIOS("Ligar os fios", "ELÉTRICA"),
	ANEIS("Anéis 1, 2 e 3", "REATOR"),
	TANQUE("Encher o tanque", "MOTORES"),
	PAINEIS("Acender os painéis", "ESCUDOS"),
	RUMO("Acertar o rumo", "NAVEGAÇÃO"),
	CODIGO("Digitar o código", "COMUNICAÇÃO"),
	ALVOS("Tiro ao alvo", "ARMAS"),
	LIXO("Jogar o lixo fora", "DEPÓSITO"),
	EXAME("Exame", "ENFERMARIA"),
	SEQUENCIA("Sequência de luzes", "REFEITÓRIO");

	public final String nome;
	public final String sala;

	Puzzle(String nome, String sala) {
		this.nome = nome;
		this.sala = sala;
	}

	public static Puzzle daSala(String sala) {
		for (Puzzle p : values()) if (p.sala.equals(sala)) return p;
		return null;
	}
}
