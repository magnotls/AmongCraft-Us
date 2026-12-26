package com.nasuke.amongcraft.mapa;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.phys.Vec3;

import com.nasuke.amongcraft.AmongCraft;

/**
 * Constrói o mapa no mundo: o labirinto de salinhas (diferente em cada mundo) e o refeitório no centro, com a
 * lava aberta e um pedestal para cada jogador. O centro da lava é x = 0, z = 0 e o chão é y = 64.
 */
public final class Mapa {
	public static final int Y = 64;
	public static final int MAXIMO_DE_JOGADORES = 12;
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
	private static final int VENTILACOES_NO_MAPA = 7;
	/** Escondido no fundo da lava: diz que o mapa deste mundo já é o labirinto. */
	private static final BlockPos MARCA = new BlockPos(0, Y - 2, 0);

	/** Sala → chão e enfeites, na ordem dos cantos. "*2" = dois de altura. */
	private static final Map<String, String[]> TEMAS = new LinkedHashMap<>();

	static {
		TEMAS.put("MOTORES", new String[] {"smooth_stone", "blast_furnace*2", "blast_furnace*2", "iron_block*2", "water_cauldron", "furnace", "furnace"});
		TEMAS.put("REATOR", new String[] {"polished_deepslate", "sea_lantern*2", "sea_lantern*2", "observer*2", "dispenser", "iron_block"});
		TEMAS.put("ELÉTRICA", new String[] {"polished_andesite", "redstone_block*2", "iron_block*2", "observer*2", "note_block", "redstone_lamp"});
		TEMAS.put("ARMAS", new String[] {"oak_planks", "target*2", "target*2", "anvil", "grindstone", "smithing_table"});
		TEMAS.put("ESCUDOS", new String[] {"calcite", "prismarine*2", "prismarine*2", "glowstone", "dark_prismarine*2"});
		TEMAS.put("NAVEGAÇÃO", new String[] {"dark_oak_planks", "cartography_table", "lectern", "cartography_table", "note_block", "bookshelf*2"});
		TEMAS.put("ENFERMARIA", new String[] {"snow_block", "red_concrete", "white_concrete*2", "brewing_stand", "water_cauldron", "potted_azalea_bush"});
		TEMAS.put("ADMIN", new String[] {"spruce_planks", "bookshelf*2", "lectern", "cartography_table", "bookshelf*2", "chest"});
		TEMAS.put("COMUNICAÇÃO", new String[] {"smooth_stone", "jukebox", "end_rod", "note_block*2", "end_rod", "observer"});
		TEMAS.put("DEPÓSITO", new String[] {"oak_planks", "barrel*2", "barrel*2", "barrel", "chest", "hay_block", "barrel"});
		TEMAS.put("LABORATÓRIO", new String[] {"smooth_quartz", "brewing_stand", "sea_lantern*2", "water_cauldron", "bookshelf*2", "brewing_stand"});
		TEMAS.put("COZINHA", new String[] {"birch_planks", "smoker*2", "furnace*2", "crafting_table", "cake", "barrel"});
		TEMAS.put("DORMITÓRIO", new String[] {"spruce_planks", "white_wool", "white_wool", "bookshelf*2", "potted_poppy", "red_wool", "red_wool"});
		TEMAS.put("OFICINA", new String[] {"stone_bricks", "crafting_table", "smithing_table", "anvil", "stonecutter", "grindstone"});
		TEMAS.put("ESTUFA", new String[] {"moss_block", "flowering_azalea", "azalea", "potted_fern", "flowering_azalea", "melon", "pumpkin"});
		TEMAS.put("CÂMERAS", new String[] {"polished_blackstone", "observer*2", "black_concrete*2", "lectern", "observer*2", "black_concrete"});
		TEMAS.put("OXIGÊNIO", new String[] {"packed_ice", "azalea", "prismarine*2", "water_cauldron", "azalea", "sea_lantern"});
		TEMAS.put("CARGA", new String[] {"stripped_oak_log", "barrel*2", "hay_block*2", "chest", "barrel", "hay_block"});
		TEMAS.put("PONTE", new String[] {"cut_copper", "lectern", "note_block", "copper_block*2", "lodestone", "jukebox"});
		TEMAS.put("CAPELA", new String[] {"purpur_block", "bookshelf*2", "enchanting_table", "amethyst_block*2", "potted_poppy", "bookshelf"});
	}

	public record Ponto(String sala, BlockPos pos) {
	}

	private static Labirinto labirinto;
	private static final List<Ponto> VENTILACOES = new ArrayList<>();

	private Mapa() {
	}

	/** Sorteia o desenho a partir da semente do mundo (o mesmo mundo dá sempre o mesmo mapa). */
	public static void gerar(long semente) {
		labirinto = new Labirinto(semente, List.copyOf(TEMAS.keySet()));

		// Ventilação nas salas com nome mais afastadas umas das outras
		VENTILACOES.clear();
		List<Labirinto.Sala> comNome = new ArrayList<>(labirinto.salas.stream().filter(s -> !s.nome.isEmpty()).toList());
		while (VENTILACOES.size() < VENTILACOES_NO_MAPA && !comNome.isEmpty()) {
			Labirinto.Sala melhor = comNome.get(0);
			double maior = -1;
			for (Labirinto.Sala s : comNome) {
				double perto = 1e9;
				for (Ponto v : VENTILACOES) perto = Math.min(perto, Math.hypot(v.pos.getX() - s.centro().x(), v.pos.getZ() - s.centro().z()));
				if (!VENTILACOES.isEmpty() && perto > maior) {
					maior = perto;
					melhor = s;
				}
			}
			comNome.remove(melhor);
			VENTILACOES.add(new Ponto(melhor.nome, new BlockPos(melhor.centro().x() + 2, Y + 1, melhor.centro().z() + 2)));
		}
	}

	public static Labirinto labirinto() {
		return labirinto;
	}

	// ---------------------------------------------------------------- lugares

	/** Pedestais em volta da lava para esta quantidade de jogadores (em pé em cima deles), no sentido do relógio. */
	public static List<Vec3> pedestais(int jogadores) {
		int n = Math.max(0, Math.min(MAXIMO_DE_JOGADORES, jogadores));
		double raio = n <= 8 ? 4 : 5;
		List<Vec3> l = new ArrayList<>();
		for (int k = 0; k < n; k++) {
			double a = 2 * Math.PI * k / n;
			l.add(new Vec3(Math.round(raio * Math.sin(a)) + 0.5, Y + 2, Math.round(-raio * Math.cos(a)) + 0.5));
		}
		return l;
	}

	/** Deixa no centro exatamente esta quantidade de pedestais. */
	public static void colocarPedestais(MinecraftServer servidor, int jogadores) {
		if (!construido(servidor)) return;
		ServerLevel m = servidor.overworld();
		Set<BlockPos> querem = new HashSet<>();
		for (Vec3 v : pedestais(jogadores)) querem.add(BlockPos.containing(v.x, Y + 1, v.z));
		for (int n = 1; n <= MAXIMO_DE_JOGADORES; n++) {
			for (Vec3 v : pedestais(n)) {
				BlockPos p = BlockPos.containing(v.x, Y + 1, v.z);
				BlockState novo = querem.contains(p) ? Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState() : Blocks.AIR.defaultBlockState();
				if (m.getBlockState(p) != novo) m.setBlock(p, novo, FLAGS);
			}
		}
	}

	/** Quantos pedestais existem agora (para os testes). */
	public static int contarPedestais(MinecraftServer servidor) {
		int n = 0;
		for (int x = -6; x <= 6; x++) {
			for (int z = -6; z <= 6; z++) if (servidor.overworld().getBlockState(new BlockPos(x, Y + 1, z)).is(Blocks.CHISELED_QUARTZ_BLOCK)) n++;
		}
		return n;
	}

	/** Salas para os jogadores nascerem, uma para cada, bem espalhadas. */
	public static List<Vec3> salasEspalhadas(int quantas, Random r) {
		List<Vec3> todas = new ArrayList<>();
		for (Labirinto.Sala s : labirinto.salas) todas.add(new Vec3(s.centro().x() + 0.5, Y + 1, s.centro().z() + 0.5));
		Collections.shuffle(todas, r);
		List<Vec3> escolhidas = new ArrayList<>();

		while (escolhidas.size() < quantas && !todas.isEmpty()) {
			// Entre alguns candidatos sorteados, fica o mais longe de quem já tem lugar.
			Vec3 melhor = null;
			double maior = -1;
			for (Vec3 c : todas.subList(0, Math.min(8, todas.size()))) {
				double perto = escolhidas.stream().mapToDouble(c::distanceTo).min().orElse(1);
				if (perto > maior) {
					maior = perto;
					melhor = c;
				}
			}
			todas.remove(melhor);
			Collections.shuffle(todas, r);
			escolhidas.add(melhor);
		}

		return escolhidas;
	}

	/** O botão vermelho da reunião de emergência. */
	public static BlockPos botao() {
		return new BlockPos(7, Y + 2, 0);
	}

	/** Lugar de espera antes da partida: na praça, ao sul da lava. */
	public static Vec3 saguao() {
		return new Vec3(0.5, Y + 1, 7.5);
	}

	public static boolean naLava(Vec3 p) {
		return Math.abs(p.x - 0.5) < 1.7 && Math.abs(p.z - 0.5) < 1.7 && p.y < Y + 0.95 && p.y > Y - 3;
	}

	public static List<Ponto> ventilacoes() {
		return VENTILACOES;
	}

	// ---------------------------------------------------------------- construção

	/** Mundo do tipo AmongCraft Us: plano sem nenhuma camada. */
	public static boolean mundoVazio(MinecraftServer servidor) {
		return servidor.overworld().getChunkSource().getGenerator() instanceof FlatLevelSource plano
				&& plano.settings().getLayers().stream().allMatch(BlockState::isAir);
	}

	public static boolean construido(MinecraftServer servidor) {
		return servidor.overworld().getBlockState(MARCA).is(Blocks.CRYING_OBSIDIAN);
	}

	public static void construir(MinecraftServer servidor) {
		ServerLevel m = servidor.overworld();
		long inicio = System.currentTimeMillis();
		Random r = new Random(servidor.overworld().getSeed());
		int lim = Labirinto.METADE;
		BlockState parede = Blocks.QUARTZ_BRICKS.defaultBlockState();

		// Limpa tudo antes (para poder reconstruir por cima de um mapa velho)
		for (int z = -lim - 3; z <= lim + 3; z++) for (int x = -lim - 3; x <= lim + 3; x++) coluna(m, x, z, Y - 3, Y + 8, Blocks.AIR.defaultBlockState());

		for (int z = -lim; z <= lim; z++) {
			for (int x = -lim; x <= lim; x++) {
				switch (labirinto.tipo(x, z)) {
					case PAREDE -> coluna(m, x, z, Y, Y + 4, parede);
					case PASSAGEM -> {
						por(m, x, Y, z, Blocks.SMOOTH_QUARTZ.defaultBlockState());
						coluna(m, x, z, Y + 3, Y + 4, parede);
					}
					case PORTA -> {
						por(m, x, Y, z, Blocks.OAK_PLANKS.defaultBlockState());
						coluna(m, x, z, Y + 3, Y + 4, parede);
					}
					case CHAO -> por(m, x, Y, z, Blocks.GRASS_BLOCK.defaultBlockState());
					case REFEITORIO -> por(m, x, Y, z, chaoDaPraca(x, z));
				}
			}
		}

		for (Labirinto.Porta p : labirinto.portas) {
			BlockState porta = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, p.noX() ? Direction.EAST : Direction.SOUTH);
			por(m, p.x(), Y + 1, p.z(), porta.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
			por(m, p.x(), Y + 2, p.z(), porta.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
		}

		enfeitarPraca(m);
		for (Labirinto.Sala s : labirinto.salas) enfeitarSala(m, s, r);
		for (Ponto v : VENTILACOES) {
			coluna(m, v.pos.getX(), v.pos.getZ(), Y + 1, Y + 3, Blocks.AIR.defaultBlockState());
			m.setBlock(v.pos, Blocks.IRON_TRAPDOOR.defaultBlockState(), FLAGS);
		}

		comando(servidor, "kill @e[type=minecraft:text_display,tag=acu_nome]");
		for (Labirinto.Sala s : labirinto.salas) {
			if (s.nome.isEmpty()) continue;
			comando(servidor, String.format(Locale.ROOT,
					"summon minecraft:text_display %.2f %.2f %.2f {Tags:[\"acu_nome\"],billboard:\"center\",shadow:1b,"
							+ "text:{text:\"%s\",color:\"white\",bold:true},background:1073741824,view_range:0.25f,"
							+ "transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[1.3f,1.3f,1.3f]}}",
					s.centro().x() + 0.5, Y + 3.6, s.centro().z() + 0.5, s.nome));
		}

		Vec3 s = saguao();
		comando(servidor, String.format(Locale.ROOT, "setworldspawn %d %d %d", (int) Math.floor(s.x), (int) s.y, (int) Math.floor(s.z)));
		AmongCraft.LOG.info("Mapa construído em {} ms: {} salas, {} portas", System.currentTimeMillis() - inicio, labirinto.salas.size(), labirinto.portas.size());
	}

	private static BlockState chaoDaPraca(int x, int z) {
		double d = Math.hypot(x, z);
		if (Math.max(Math.abs(x), Math.abs(z)) == 2) return Blocks.POLISHED_BLACKSTONE.defaultBlockState();
		if (d <= 7.5) return bloco((x + z) % 2 == 0 ? "polished_deepslate" : "polished_andesite");
		if (d <= 8.4) return Blocks.GOLD_BLOCK.defaultBlockState();
		boolean caminho = Math.abs(z) > 6 && Math.abs(Math.abs(x) - 3) <= 1 || Math.abs(x) > 6 && Math.abs(Math.abs(z) - 3) <= 1;
		return (caminho ? Blocks.SMOOTH_QUARTZ : Blocks.GRASS_BLOCK).defaultBlockState();
	}

	private static void enfeitarPraca(ServerLevel m) {
		// Poço de lava 3x3, aberto, com fundo e lados fechados para não escorrer
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				boolean lava = Math.abs(x) <= 1 && Math.abs(z) <= 1;
				coluna(m, x, z, Y - 2, Y - 1, Blocks.OBSIDIAN.defaultBlockState());
				if (lava) coluna(m, x, z, Y - 1, Y, Blocks.LAVA.defaultBlockState());
			}
		}
		m.setBlock(MARCA, Blocks.CRYING_OBSIDIAN.defaultBlockState(), FLAGS);

		BlockState folha = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
		for (int sx = -1; sx <= 1; sx += 2) {
			for (int sz = -1; sz <= 1; sz += 2) {
				int ax = 9 * sx, az = 9 * sz;
				for (int i = -1; i <= 1; i++) {
					for (int j = -1; j <= 1; j++) {
						por(m, ax + i, Y + 1, az + j, Blocks.QUARTZ_BRICKS.defaultBlockState());
						por(m, ax + i, Y + 4, az + j, folha);
						if (i == 0 || j == 0) por(m, ax + i, Y + 5, az + j, folha);
					}
				}
				coluna(m, ax, az, Y + 1, Y + 4, Blocks.OAK_LOG.defaultBlockState());
				por(m, ax, Y + 6, az, folha);
				// Poste de luz
				coluna(m, 6 * sx, 6 * sz, Y + 1, Y + 2, Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState());
				por(m, 6 * sx, Y + 3, 6 * sz, Blocks.SHROOMLIGHT.defaultBlockState());
				// Flores
				por(m, 10 * sx, Y + 1, 6 * sz, bloco("flowering_azalea"));
				por(m, 6 * sx, Y + 1, 10 * sz, bloco("flowering_azalea"));
				por(m, 7 * sx, Y + 1, 10 * sz, bloco("dandelion"));
				por(m, 10 * sx, Y + 1, 7 * sz, bloco("pink_tulip"));
				por(m, 11 * sx, Y + 1, 7 * sz, bloco("dandelion"));
				por(m, 7 * sx, Y + 1, 11 * sz, bloco("pink_tulip"));
			}
		}

		// Bancos virados para a lava
		for (int i = -1; i <= 1; i++) {
			por(m, i, Y + 1, -10, banco(Direction.NORTH));
			por(m, i, Y + 1, 10, banco(Direction.SOUTH));
			por(m, -10, Y + 1, i, banco(Direction.WEST));
			por(m, 10, Y + 1, i, banco(Direction.EAST));
		}

		BlockPos b = botao();
		m.setBlock(b.below(), Blocks.QUARTZ_PILLAR.defaultBlockState(), FLAGS);
		m.setBlock(b, Blocks.CRIMSON_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.FLOOR), FLAGS);
	}

	private static BlockState banco(Direction costas) {
		return Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, costas);
	}

	/** Cantos e vizinhos dos cantos: o meio de cada parede fica livre por causa das portas. */
	private static final int[][] LUGARES = {{-2, -2}, {2, -2}, {-2, 2}, {2, 2}, {-1, -2}, {2, -1}, {1, 2}};

	private static void enfeitarSala(ServerLevel m, Labirinto.Sala s, Random r) {
		int cx = s.centro().x(), cz = s.centro().z();

		if (!s.nome.isEmpty()) {
			String[] tema = TEMAS.get(s.nome);
			for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) por(m, cx + x, Y, cz + z, bloco(tema[0]));
			for (int k = 1; k < tema.length && k <= LUGARES.length; k++) enfeite(m, cx + LUGARES[k - 1][0], cz + LUGARES[k - 1][1], tema[k]);
			return;
		}

		// Passagens: um ou dois enfeites simples num canto
		String[] simples = {"potted_fern", "barrel", "oak_leaves", "azalea", "potted_poppy", "barrel*2", "flowering_azalea", "lantern", "hay_block", "bookshelf*2"};
		for (Labirinto.Celula c : s.celulas) {
			int quantos = r.nextInt(3);
			for (int k = 0; k < quantos; k++) {
				int[] l = LUGARES[r.nextInt(4)];
				enfeite(m, c.x() + l[0], c.z() + l[1], simples[r.nextInt(simples.length)]);
			}
		}
	}

	private static void enfeite(ServerLevel m, int x, int z, String o) {
		boolean dois = o.endsWith("*2");
		BlockState b = bloco(dois ? o.substring(0, o.length() - 2) : o);
		if (b.hasProperty(LeavesBlock.PERSISTENT)) b = b.setValue(LeavesBlock.PERSISTENT, true);
		coluna(m, x, z, Y + 1, dois ? Y + 2 : Y + 1, b);
	}

	/** Bloco pelo nome do jogo. */
	public static BlockState bloco(String nome) {
		Block b = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(nome));
		if (b == Blocks.AIR) AmongCraft.LOG.error("Bloco desconhecido: {}", nome);
		return b.defaultBlockState();
	}

	/** Nomes de bloco usados nos enfeites que não existem no jogo (para os testes). */
	public static List<String> blocosErrados() {
		List<String> errados = new ArrayList<>();
		for (String[] t : TEMAS.values()) for (String o : t) if (bloco(o.replace("*2", "")).isAir()) errados.add(o);
		return errados;
	}

	private static void por(ServerLevel m, int x, int y, int z, BlockState b) {
		m.setBlock(new BlockPos(x, y, z), b, FLAGS);
	}

	private static void coluna(ServerLevel m, int x, int z, int y0, int y1, BlockState b) {
		for (int y = y0; y <= y1; y++) por(m, x, y, z, b);
	}

	public static void comando(MinecraftServer servidor, String comando) {
		servidor.getCommands().performPrefixedCommand(servidor.createCommandSourceStack().withSuppressedOutput(), comando);
	}
}
