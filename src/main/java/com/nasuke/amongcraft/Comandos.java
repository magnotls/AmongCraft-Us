package com.nasuke.amongcraft;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import com.nasuke.amongcraft.jogo.Partida;
import com.nasuke.amongcraft.mapa.Mapa;

public final class Comandos {
	private static final String PREFIXO = "§c[AmongCraft]§r ";

	private Comandos() {
	}

	public static void registrar() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registros, ambiente) -> dispatcher.register(
				Commands.literal("among").requires(Comandos::podeControlar)
						.then(Commands.literal("iniciar").executes(c -> {
							var servidor = c.getSource().getServer();
							var todos = servidor.getPlayerList().getPlayers();

							if (todos.size() < Config.get().minimo_jogadores) {
								c.getSource().sendFailure(Component.literal(PREFIXO + "Precisa de pelo menos " + Config.get().minimo_jogadores
										+ " jogadores (tem " + todos.size() + ")."));
								return 0;
							}

							Partida.iniciar(servidor, todos, java.util.Set.of());
							return 1;
						}))
						.then(Commands.literal("impostor")
								.then(Commands.literal("aleatorio").executes(c -> {
									Partida.definirProximosImpostores(java.util.List.of());
									c.getSource().sendSuccess(() -> Component.literal(PREFIXO + "Próxima partida: impostor sorteado."), false);
									return 1;
								}))
								.then(Commands.argument("jogadores", EntityArgument.players()).executes(c -> {
									var escolhidos = EntityArgument.getPlayers(c, "jogadores");
									Partida.definirProximosImpostores(escolhidos.stream().map(ServerPlayer::getUUID).toList());
									String nomes = String.join(", ", escolhidos.stream().map(j -> j.getGameProfile().name()).toList());
									// Só quem digitou vê a mensagem: os outros não descobrem.
									c.getSource().sendSuccess(() -> Component.literal(PREFIXO + "Na próxima partida o impostor será: " + nomes), false);
									return 1;
								})))
						.then(Commands.literal("parar").executes(c -> {
							boolean havia = Partida.rodando();
							Partida.encerrar(c.getSource().getServer());
							c.getSource().sendSuccess(() -> Component.literal(PREFIXO + (havia ? "Partida encerrada." : "Nenhuma partida rolando.")), true);
							return 1;
						}))
						.then(Commands.literal("mapa").executes(c -> {
							if (Partida.rodando()) {
								c.getSource().sendFailure(Component.literal(PREFIXO + "Termine a partida antes (/among parar)."));
								return 0;
							}

							Mapa.construir(c.getSource().getServer());
							c.getSource().getServer().getPlayerList().getPlayers().forEach(Partida::irParaOSaguao);
							c.getSource().sendSuccess(() -> Component.literal(PREFIXO + "Mapa reconstruído."), true);
							return 1;
						}))));
	}

	/** O dono do mundo sempre pode, mesmo sem cheats; em servidores, só operadores. */
	private static boolean podeControlar(CommandSourceStack fonte) {
		if (fonte.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) return true;
		ServerPlayer jogador = fonte.getPlayer();
		return jogador != null && fonte.getServer() != null && fonte.getServer().isSingleplayerOwner(jogador.nameAndId());
	}
}
