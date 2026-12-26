package com.nasuke.amongcraft.mapa;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;

/** As portas do labirinto se fecham sozinhas: logo depois que alguém passa, ou após um tempo se ninguém passar. */
public final class Portas {
	private static final int SEM_NINGUEM = 100;

	private static final class Aberta {
		boolean passou;
		int tempo;
	}

	private static final Map<BlockPos, Aberta> abertas = new HashMap<>();

	private Portas() {
	}

	public static void limpar() {
		abertas.clear();
	}

	public static void tick(ServerLevel m, Collection<ServerPlayer> jogadores) {
		for (Labirinto.Porta p : Mapa.labirinto().portas) {
			BlockPos pos = new BlockPos(p.x(), Mapa.Y + 1, p.z());
			if (!m.isLoaded(pos)) continue;
			BlockState b = m.getBlockState(pos);

			if (!(b.getBlock() instanceof DoorBlock porta) || !b.getValue(DoorBlock.OPEN)) {
				abertas.remove(pos);
				continue;
			}

			Aberta a = abertas.computeIfAbsent(pos, x -> new Aberta());
			boolean noVao = false;
			for (ServerPlayer j : jogadores) {
				// Metade do bloco da porta + metade do corpo: enquanto encosta no vão, ela não fecha em cima dele.
				if (!j.isSpectator() && Math.abs(j.getX() - p.x() - 0.5) < 0.82 && Math.abs(j.getZ() - p.z() - 0.5) < 0.82 && Math.abs(j.getY() - pos.getY()) < 2) noVao = true;
			}

			if (noVao) {
				a.passou = true;
				a.tempo = 0;
			} else if (a.passou || ++a.tempo >= SEM_NINGUEM) {
				porta.setOpen(null, m, b, pos, false);
				abertas.remove(pos);
			}
		}
	}
}
