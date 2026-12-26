package com.nasuke.amongcraft.rede;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.nasuke.amongcraft.AmongCraft;

/** Mensagens do radar e da ventilação. */
public final class Pacotes {
	private Pacotes() {
	}

	/** Servidor → impostor: quem aparece através das paredes, e por quantos ticks (0 = desliga). */
	public record Visao(int ticks, List<UUID> alvos, List<UUID> parceiros) implements CustomPacketPayload {
		public static final Type<Visao> TYPE = new Type<>(AmongCraft.id("visao"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Visao> CODEC = StreamCodec.of(
				(b, p) -> {
					b.writeVarInt(p.ticks);
					escrever(b, p.alvos);
					escrever(b, p.parceiros);
				},
				b -> new Visao(b.readVarInt(), ler(b), ler(b)));

		private static void escrever(RegistryFriendlyByteBuf b, List<UUID> l) {
			b.writeVarInt(l.size());
			l.forEach(b::writeUUID);
		}

		private static List<UUID> ler(RegistryFriendlyByteBuf b) {
			int n = Math.min(b.readVarInt(), 64);
			List<UUID> l = new ArrayList<>();
			for (int i = 0; i < n; i++) l.add(b.readUUID());
			return List.copyOf(l);
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Servidor → todos: a luva na tela, joinha (era o impostor) ou "não". */
	public record Veredito(boolean era, int ticks) implements CustomPacketPayload {
		public static final Type<Veredito> TYPE = new Type<>(AmongCraft.id("veredito"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Veredito> CODEC = StreamCodec.of(
				(b, p) -> {
					b.writeBoolean(p.era);
					b.writeVarInt(p.ticks);
				},
				b -> new Veredito(b.readBoolean(), b.readVarInt()));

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
