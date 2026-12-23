package com.nasuke.amongcraft.mapa;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.phys.Vec3;

import com.nasuke.amongcraft.AmongCraft;

/**
 * O mapa da nave, lido de amongcraft/mapa.txt (gerado por ferramentas/mapa.py) e construído com o
 * centro do refeitório em x = 0, z = 0 e o chão em y = 64.
 */
public final class Mapa {
	public static final int Y = 64;
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

	private static char[][] piso = new char[0][0];
	private static char[][] objetos = new char[0][0];
	private static final List<Nome> NOMES = new ArrayList<>();
	private static final List<Vec3> PEDESTAIS = new ArrayList<>();
	private static int centroX;
	private static int centroZ;
	private static BlockPos botao = BlockPos.ZERO;

	public record Nome(String texto, double x, double z) {
	}

	/** Um ponto com nome de sala: bloco do puzzle ou saída de ventilação. */
	public record Ponto(String sala, BlockPos pos) {
	}

	private static final List<Nome> ESTACOES_TXT = new ArrayList<>();
	private static final List<Nome> VENTILACOES_TXT = new ArrayList<>();
	private static final List<Ponto> ESTACOES = new ArrayList<>();
	private static final List<Ponto> VENTILACOES = new ArrayList<>();

	private Mapa() {
	}

	public static void carregar() {
		try (InputStream in = Mapa.class.getResourceAsStream("/amongcraft/mapa.txt")) {
			if (in == null) throw new IOException("mapa.txt não está no mod");
			List<String> pisoL = new ArrayList<>();
			List<String> objL = new ArrayList<>();
			String secao = "";
			BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));

			for (String linha; (linha = r.readLine()) != null;) {
				if (linha.startsWith("[")) {
					secao = linha;
				} else if (secao.equals("[piso]")) {
					pisoL.add(linha);
				} else if (secao.equals("[objetos]")) {
					objL.add(linha);
				} else if (!linha.isBlank() && (secao.equals("[nomes]") || secao.equals("[estacoes]") || secao.equals("[ventilacoes]"))) {
					String[] p = linha.split(";");
					Nome n = new Nome(p[0], Double.parseDouble(p[1]), Double.parseDouble(p[2]));
					(secao.equals("[nomes]") ? NOMES : secao.equals("[estacoes]") ? ESTACOES_TXT : VENTILACOES_TXT).add(n);
				}
			}

			piso = paraGrade(pisoL);
			objetos = paraGrade(objL);
		} catch (IOException | RuntimeException e) {
			AmongCraft.LOG.error("Não deu para ler o mapa", e);
			return;
		}

		// O centro do refeitório é o meio do poço de lava.
		int lx = 0, lz = 0, n = 0;
		for (int z = 0; z < piso.length; z++) {
			for (int x = 0; x < piso[z].length; x++) {
				if (piso[z][x] == 'L') {
					lx += x;
					lz += z;
					n++;
				}
			}
		}
		centroX = n == 0 ? piso.length / 2 : Math.round(lx / (float) n);
		centroZ = n == 0 ? piso.length / 2 : Math.round(lz / (float) n);

		for (int z = 0; z < objetos.length; z++) {
			for (int x = 0; x < objetos[z].length; x++) {
				if (objetos[z][x] == 'P') PEDESTAIS.add(new Vec3(mx(x) + 0.5, Y + 2, mz(z) + 0.5));
				if (objetos[z][x] == 'E') botao = new BlockPos(mx(x), Y + 2, mz(z));
			}
		}

		for (Nome n : ESTACOES_TXT) ESTACOES.add(new Ponto(n.texto(), new BlockPos(mx((int) n.x()), Y + 1, mz((int) n.z()))));
		for (Nome n : VENTILACOES_TXT) VENTILACOES.add(new Ponto(n.texto(), new BlockPos(mx((int) n.x()), Y + 1, mz((int) n.z()))));

		// Em volta do poço, no sentido do relógio a partir do norte.
		PEDESTAIS.sort(Comparator.comparingDouble(p -> Math.atan2(p.x - 0.5, -(p.z - 0.5))));
	}

	private static char[][] paraGrade(List<String> linhas) {
		char[][] g = new char[linhas.size()][];
		for (int i = 0; i < g.length; i++) g[i] = linhas.get(i).toCharArray();
		return g;
	}

	private static int mx(int x) {
		return x - centroX;
	}

	private static int mz(int z) {
		return z - centroZ;
	}

	private static char em(char[][] g, int x, int z) {
		return z >= 0 && z < g.length && x >= 0 && x < g[z].length ? g[z][x] : ' ';
	}

	/** Onde cada jogador fica na reunião, em pé em cima do pedestal. */
	public static List<Vec3> pedestais() {
		return PEDESTAIS;
	}

	/** O botão vermelho da reunião de emergência. */
	public static BlockPos botao() {
		return botao;
	}

	/** Lugar de espera antes da partida: no refeitório, ao sul do poço. */
	public static Vec3 saguao() {
		return new Vec3(0.5, Y + 1, 5.5);
	}

	/** Bem em cima do poço de lava: dali o expulso cai. */
	public static Vec3 acimaDaLava() {
		return new Vec3(0.5, Y + 5, 0.5);
	}

	/** O bloco de puzzle de cada sala. */
	public static List<Ponto> estacoes() {
		return ESTACOES;
	}

	public static Ponto estacao(String sala) {
		for (Ponto p : ESTACOES) if (p.sala().equals(sala)) return p;
		return null;
	}

	public static List<Ponto> ventilacoes() {
		return VENTILACOES;
	}

	public static List<Nome> nomes() {
		return NOMES;
	}

	/** Mundo do tipo AmongCraft Us: plano sem nenhuma camada. */
	public static boolean mundoVazio(MinecraftServer servidor) {
		return servidor.overworld().getChunkSource().getGenerator() instanceof FlatLevelSource plano
				&& plano.settings().getLayers().stream().allMatch(BlockState::isAir);
	}

	public static boolean construido(MinecraftServer servidor) {
		ServerLevel m = servidor.overworld();
		return !m.getBlockState(new BlockPos(0, Y, 5)).isAir() && m.getBlockState(new BlockPos(-10, Y + 2, -10)).is(Blocks.QUARTZ_BRICKS);
	}

	public static void construir(MinecraftServer servidor) {
		ServerLevel m = servidor.overworld();
		int tam = piso.length;
		long inicio = System.currentTimeMillis();
		List<BlockPos> cercas = new ArrayList<>();
		BlockState ar = Blocks.AIR.defaultBlockState();

		// Limpa tudo antes (para poder reconstruir por cima de um mapa velho)
		for (int z = -2; z < tam + 2; z++) {
			for (int x = -2; x < tam + 2; x++) {
				for (int y = Y - 2; y <= Y + 6; y++) m.setBlock(new BlockPos(mx(x), y, mz(z)), ar, FLAGS);
			}
		}

		for (int z = 0; z < tam; z++) {
			for (int x = 0; x < piso[z].length; x++) {
				char c = piso[z][x];
				int bx = mx(x), bz = mz(z);
				BlockState parede = Blocks.QUARTZ_BRICKS.defaultBlockState();

				switch (c) {
					case ' ' -> {
					}
					case '#' -> coluna(m, bx, bz, Y, Y + 4, parede);
					case 'x' -> {
						coluna(m, bx, bz, Y, Y + 1, parede);
						coluna(m, bx, bz, Y + 2, Y + 3, Blocks.GLASS.defaultBlockState());
						coluna(m, bx, bz, Y + 4, Y + 4, parede);
					}
					case 'A' -> {
						coluna(m, bx, bz, Y, Y, Blocks.GRASS_BLOCK.defaultBlockState());
						coluna(m, bx, bz, Y + 3, Y + 4, parede);
					}
					case 'D' -> {
						coluna(m, bx, bz, Y, Y, Blocks.OAK_PLANKS.defaultBlockState());
						boolean paredeNoX = ehParede(em(piso, x - 1, z)) && ehParede(em(piso, x + 1, z));
						Direction frente = paredeNoX ? Direction.SOUTH : Direction.EAST;
						BlockState porta = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, frente);
						m.setBlock(new BlockPos(bx, Y + 1, bz), porta.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), FLAGS);
						m.setBlock(new BlockPos(bx, Y + 2, bz), porta.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), FLAGS);
						coluna(m, bx, bz, Y + 3, Y + 4, parede);
					}
					case 'L' -> {
						coluna(m, bx, bz, Y - 2, Y - 1, Blocks.MAGMA_BLOCK.defaultBlockState());
						coluna(m, bx, bz, Y, Y, Blocks.LAVA.defaultBlockState());
					}
					default -> {
						coluna(m, bx, bz, Y, Y, chao(Character.toLowerCase(c)));
						if (Character.isUpperCase(c)) {
							boolean luz = Math.floorMod(bx, 4) == 1 && Math.floorMod(bz, 4) == 1;
							coluna(m, bx, bz, Y + 4, Y + 4, (luz ? Blocks.SEA_LANTERN : Blocks.SMOOTH_QUARTZ).defaultBlockState());
						}
					}
				}

				char o = em(objetos, x, z);
				switch (o) {
					case 'P' -> coluna(m, bx, bz, Y + 1, Y + 1, Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
					case 'E' -> {
						coluna(m, bx, bz, Y + 1, Y + 1, Blocks.QUARTZ_PILLAR.defaultBlockState());
						m.setBlock(new BlockPos(bx, Y + 2, bz), Blocks.CRIMSON_BUTTON.defaultBlockState()
								.setValue(ButtonBlock.FACE, AttachFace.FLOOR), FLAGS);
					}
					case 'f' -> {
						coluna(m, bx, bz, Y + 1, Y + 1, Blocks.CRIMSON_FENCE.defaultBlockState());
						cercas.add(new BlockPos(bx, Y + 1, bz));
					}
					case 'Z' -> coluna(m, bx, bz, Y + 1, Y + 1, Blocks.LODESTONE.defaultBlockState());
					case 'V' -> coluna(m, bx, bz, Y + 1, Y + 1, Blocks.IRON_TRAPDOOR.defaultBlockState());
					case 'U' -> {
						// Poste de luz: cerca com lanterna em cima.
						coluna(m, bx, bz, Y + 1, Y + 1, Blocks.CRIMSON_FENCE.defaultBlockState());
						coluna(m, bx, bz, Y + 2, Y + 2, Blocks.LANTERN.defaultBlockState());
					}
					case '.' -> {
					}
					default -> {
						BlockState b = objeto(o);
						if (o == 'x') for (int y = Y + 1; y <= Y + 2; y++) cercas.add(new BlockPos(bx, y, bz));
						if (b != null) coluna(m, bx, bz, Y + 1, Y + (alto(o) ? 2 : 1), b);
					}
				}
			}
		}

		// Cercas se ligando umas nas outras
		for (BlockPos p : cercas) m.setBlock(p, Block.updateFromNeighbourShapes(m.getBlockState(p), m, p), FLAGS);

		comando(servidor, "kill @e[type=minecraft:text_display,tag=acu_nome]");
		for (Nome n : NOMES) {
			comando(servidor, String.format(java.util.Locale.ROOT,
					"summon minecraft:text_display %.2f %d %.2f {Tags:[\"acu_nome\"],billboard:\"center\",shadow:1b,"
							+ "text:{text:\"%s\",color:\"white\",bold:true},background:1073741824,"
							+ "transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[1.6f,1.6f,1.6f]}}",
					mx(0) + n.x() + 0.5, Y + 3, mz(0) + n.z() + 0.5, n.texto()));
		}

		Vec3 s = saguao();
		comando(servidor, String.format(java.util.Locale.ROOT, "setworldspawn %d %d %d", (int) Math.floor(s.x), (int) s.y, (int) Math.floor(s.z)));
		AmongCraft.LOG.info("Mapa construído em {} ms", System.currentTimeMillis() - inicio);
	}

	private static boolean ehParede(char c) {
		return c == '#' || c == 'x';
	}

	private static void coluna(ServerLevel m, int x, int z, int y0, int y1, BlockState b) {
		for (int y = y0; y <= y1; y++) m.setBlock(new BlockPos(x, y, z), b, FLAGS);
	}

	private static BlockState chao(char c) {
		return (switch (c) {
			case 'o' -> Blocks.OAK_PLANKS;
			case 's' -> Blocks.SMOOTH_STONE;
			case 'w' -> Blocks.CALCITE;
			case 'v' -> Blocks.POLISHED_DEEPSLATE;
			case 'q' -> Blocks.SMOOTH_QUARTZ;
			default -> Blocks.GRASS_BLOCK;
		}).defaultBlockState();
	}

	private static boolean alto(char o) {
		return "BeiqkQx".indexOf(o) >= 0;
	}

	private static BlockState objeto(char o) {
		Block b = switch (o) {
			case 'b', 'B' -> Blocks.BARREL;
			case 'e' -> Blocks.BLAST_FURNACE;
			case 'i', 'I' -> Blocks.IRON_BLOCK;
			case 't' -> Blocks.TARGET;
			case 'm' -> Blocks.SNOW_BLOCK;
			case 'T' -> Blocks.CARTOGRAPHY_TABLE;
			case 'r' -> Blocks.SEA_LANTERN;
			case 'q' -> Blocks.PRISMARINE;
			case 'n' -> Blocks.NOTE_BLOCK;
			case 'k' -> Blocks.BOOKSHELF;
			case 'c' -> Blocks.CRAFTING_TABLE;
			case 'z' -> Blocks.SMOKER;
			case 'j' -> Blocks.JUKEBOX;
			case 'h' -> Blocks.HAY_BLOCK;
			case 'p' -> Blocks.POTTED_FERN;
			case 'a' -> Blocks.POTTED_AZALEA;
			case 'u' -> Blocks.LANTERN;
			case 'C' -> Blocks.OAK_STAIRS;
			case 'M' -> Blocks.MOSS_CARPET;
			case 'g' -> Blocks.GRINDSTONE;
			case 'A' -> Blocks.ANVIL;
			case 'G' -> Blocks.GLOWSTONE;
			case 'W' -> Blocks.WATER_CAULDRON;
			case 'K' -> Blocks.CHEST;
			case 'F' -> Blocks.FURNACE;
			case 'O' -> Blocks.OBSERVER;
			case 'D' -> Blocks.DISPENSER;
			case 'Q' -> Blocks.QUARTZ_PILLAR;
			case 'x' -> Blocks.IRON_BARS;
			case 'y' -> Blocks.LECTERN;
			case 'N' -> Blocks.END_ROD;
			default -> null;
		};
		return b == null ? null : b.defaultBlockState();
	}

	public static void comando(MinecraftServer servidor, String comando) {
		servidor.getCommands().performPrefixedCommand(servidor.createCommandSourceStack().withSuppressedOutput(), comando);
	}
}
