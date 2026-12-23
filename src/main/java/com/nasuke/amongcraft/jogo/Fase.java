package com.nasuke.amongcraft.jogo;

public enum Fase {
	/** Sem partida: todos no refeitório esperando. */
	PARADA,
	/** Todos nos pedestais vendo o próprio papel. */
	INICIO,
	JOGO,
	/** Tela de "REUNIÃO" e todos indo para os pedestais. */
	ANUNCIO,
	/** Reunião: conversa e votação ao mesmo tempo. */
	VOTACAO,
	/** Mostra quem saiu e joga na lava. */
	RESULTADO,
	FIM;

	public boolean reuniao() {
		return this == ANUNCIO || this == VOTACAO || this == RESULTADO;
	}
}
