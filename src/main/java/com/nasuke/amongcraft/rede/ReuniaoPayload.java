package com.nasuke.amongcraft.rede;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import com.nasuke.amongcraft.AmongCraft;
import com.nasuke.amongcraft.jogo.Fase;

/**
 * O que cada jogador precisa saber da reunião para desenhar o menu de votação e o placar de quem pulou.
 *
 * @param meuVoto   em quem este jogador votou ({@link #NINGUEM} se ainda não votou)
 * @param possoVotar está vivo e ainda não votou
 */
public record ReuniaoPayload(Fase fase, int segundos, int pulos, String chamou, UUID meuVoto, boolean possoVotar,
		List<Candidato> candidatos) implements CustomPacketPayload {
	public static final UUID PULAR = new UUID(0, 1);
	public static final UUID NINGUEM = new UUID(0, 0);
	public static final CustomPacketPayload.Type<ReuniaoPayload> TYPE = new CustomPacketPayload.Type<>(AmongCraft.id("reuniao"));

	public record Candidato(UUID id, String nome, int votos, boolean vivo) {
	}

	public static final StreamCodec<RegistryFriendlyByteBuf, ReuniaoPayload> CODEC = StreamCodec.of(
			(buf, p) -> {
				buf.writeEnum(p.fase);
				buf.writeVarInt(p.segundos);
				buf.writeVarInt(p.pulos);
				buf.writeUtf(p.chamou);
				buf.writeUUID(p.meuVoto);
				buf.writeBoolean(p.possoVotar);
				buf.writeVarInt(p.candidatos.size());

				for (Candidato c : p.candidatos) {
					buf.writeUUID(c.id());
					buf.writeUtf(c.nome());
					buf.writeVarInt(c.votos());
					buf.writeBoolean(c.vivo());
				}
			},
			buf -> new ReuniaoPayload(buf.readEnum(Fase.class), buf.readVarInt(), buf.readVarInt(), buf.readUtf(), buf.readUUID(),
					buf.readBoolean(), lerCandidatos(buf)));

	private static List<Candidato> lerCandidatos(RegistryFriendlyByteBuf buf) {
		int n = Math.min(buf.readVarInt(), 32);
		List<Candidato> lista = new ArrayList<>(n);
		for (int i = 0; i < n; i++) lista.add(new Candidato(buf.readUUID(), buf.readUtf(), buf.readVarInt(), buf.readBoolean()));
		return List.copyOf(lista);
	}

	public static ReuniaoPayload nenhuma() {
		return new ReuniaoPayload(Fase.PARADA, 0, 0, "", NINGUEM, false, List.of());
	}

	public boolean emReuniao() {
		return fase.reuniao();
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
