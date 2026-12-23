package com.nasuke.amongcraft.rede;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.nasuke.amongcraft.AmongCraft;

/** Mensagens dos puzzles e da ventilação. */
public final class Pacotes {
	private Pacotes() {
	}

	/**
	 * Estado do puzzle do jogador, para o aviso no alto da tela.
	 *
	 * @param estado 0 nenhum, 1 indo até lá, 2 fazendo, 3 descansando
	 * @param puzzle número do {@link com.nasuke.amongcraft.jogo.Puzzle} (ou -1)
	 */
	public record Tarefa(int estado, int puzzle, int x, int y, int z, int segundos) implements CustomPacketPayload {
		public static final Type<Tarefa> TYPE = new Type<>(AmongCraft.id("tarefa"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Tarefa> CODEC = StreamCodec.of(
				(b, p) -> {
					b.writeVarInt(p.estado);
					b.writeVarInt(p.puzzle + 1);
					b.writeInt(p.x);
					b.writeInt(p.y);
					b.writeInt(p.z);
					b.writeVarInt(p.segundos);
				},
				b -> new Tarefa(b.readVarInt(), b.readVarInt() - 1, b.readInt(), b.readInt(), b.readInt(), b.readVarInt()));

		public static Tarefa nenhuma() {
			return new Tarefa(0, -1, 0, 0, 0, 0);
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Servidor → jogador: abre o puzzle (ou fecha, com puzzle -1). */
	public record AbrirPuzzle(int puzzle, long semente) implements CustomPacketPayload {
		public static final Type<AbrirPuzzle> TYPE = new Type<>(AmongCraft.id("abrir_puzzle"));
		public static final StreamCodec<RegistryFriendlyByteBuf, AbrirPuzzle> CODEC = StreamCodec.of(
				(b, p) -> {
					b.writeVarInt(p.puzzle + 1);
					b.writeLong(p.semente);
				},
				b -> new AbrirPuzzle(b.readVarInt() - 1, b.readLong()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Jogador → servidor: errou (choque) ou completou o puzzle. */
	public record ResultadoPuzzle(boolean completou) implements CustomPacketPayload {
		public static final Type<ResultadoPuzzle> TYPE = new Type<>(AmongCraft.id("resultado_puzzle"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ResultadoPuzzle> CODEC = StreamCodec.of(
				(b, p) -> b.writeBoolean(p.completou), b -> new ResultadoPuzzle(b.readBoolean()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Servidor → impostor: abre o menu da ventilação. */
	public record MenuVentilacao(List<String> saidas, int atual) implements CustomPacketPayload {
		public static final Type<MenuVentilacao> TYPE = new Type<>(AmongCraft.id("menu_ventilacao"));
		public static final StreamCodec<RegistryFriendlyByteBuf, MenuVentilacao> CODEC = StreamCodec.of(
				(b, p) -> {
					b.writeVarInt(p.saidas.size());
					p.saidas.forEach(b::writeUtf);
					b.writeVarInt(p.atual);
				},
				b -> {
					int n = Math.min(b.readVarInt(), 32);
					List<String> l = new ArrayList<>();
					for (int i = 0; i < n; i++) l.add(b.readUtf());
					return new MenuVentilacao(List.copyOf(l), b.readVarInt());
				});

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Impostor → servidor: sair por esta ventilação. */
	public record UsarVentilacao(int destino) implements CustomPacketPayload {
		public static final Type<UsarVentilacao> TYPE = new Type<>(AmongCraft.id("usar_ventilacao"));
		public static final StreamCodec<RegistryFriendlyByteBuf, UsarVentilacao> CODEC = StreamCodec.of(
				(b, p) -> b.writeVarInt(p.destino), b -> new UsarVentilacao(b.readVarInt()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}
}
