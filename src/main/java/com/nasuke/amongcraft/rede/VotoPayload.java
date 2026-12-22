package com.nasuke.amongcraft.rede;

import java.util.UUID;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.nasuke.amongcraft.AmongCraft;

/** O voto de um jogador. {@code alvo} igual a {@link ReuniaoPayload#PULAR} é pular. */
public record VotoPayload(UUID alvo) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<VotoPayload> TYPE = new CustomPacketPayload.Type<>(AmongCraft.id("voto"));
	public static final StreamCodec<RegistryFriendlyByteBuf, VotoPayload> CODEC = StreamCodec.of(
			(buf, p) -> buf.writeUUID(p.alvo), buf -> new VotoPayload(buf.readUUID()));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
