package com.nasuke.amongcraft.rede;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.nasuke.amongcraft.AmongCraft;

/** Título grande no meio da tela, que diminui para caber até na tela vertical. Cores em 0xRRGGBB. {@code embaixo} deixa o meio da tela livre para a mão. */
public record TituloPayload(String titulo, int cor, String sub, int corSub, int ticks, boolean embaixo) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<TituloPayload> TYPE = new CustomPacketPayload.Type<>(AmongCraft.id("titulo"));
	public static final StreamCodec<RegistryFriendlyByteBuf, TituloPayload> CODEC = StreamCodec.of(
			(buf, p) -> {
				buf.writeUtf(p.titulo);
				buf.writeInt(p.cor);
				buf.writeUtf(p.sub);
				buf.writeInt(p.corSub);
				buf.writeVarInt(p.ticks);
				buf.writeBoolean(p.embaixo);
			},
			buf -> new TituloPayload(buf.readUtf(), buf.readInt(), buf.readUtf(), buf.readInt(), buf.readVarInt(), buf.readBoolean()));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
