package com.nasuke.amongcraft.client;

import java.util.Set;

import net.minecraft.world.entity.Entity;

import com.nasuke.amongcraft.rede.Pacotes;

/** O radar do impostor: quem aparece contornado através das paredes, só na tela dele. */
public final class Visao {
	private static Set<java.util.UUID> alvos = Set.of();
	private static Set<java.util.UUID> parceiros = Set.of();
	private static int restam;

	private Visao() {
	}

	/** Também usado pelo teste automático. */
	public static void receber(Pacotes.Visao v) {
		alvos = Set.copyOf(v.alvos());
		parceiros = Set.copyOf(v.parceiros());
		restam = v.ticks();
	}

	static void desligar() {
		restam = 0;
	}

	static void tick() {
		if (restam > 0) restam--;
	}

	public static boolean ligada() {
		return restam > 0;
	}

	public static boolean aparece(Entity e) {
		return restam > 0 && (alvos.contains(e.getUUID()) || parceiros.contains(e.getUUID()));
	}

	/** Alvos em vermelho, o parceiro em azul. */
	public static int cor(Entity e) {
		return parceiros.contains(e.getUUID()) ? 0x3FA9FF : 0xFF3030;
	}
}
