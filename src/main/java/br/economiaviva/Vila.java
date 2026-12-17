package br.economiaviva;

import net.minecraft.block.*;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.block.entity.SignText;
import net.minecraft.block.enums.BedPart;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.world.Heightmap;
import net.minecraft.village.VillagerProfession;

import java.util.*;

/** Vila orgânica que acompanha o relevo; cada tema tem sua própria arquitetura. */
public final class Vila {
    public enum Tema {
        FAZENDEIRA("Vila Fazendeira", "Grão", Blocks.OAK_PLANKS, Blocks.OAK_LOG, Blocks.BRICK_STAIRS, Blocks.BRICKS,
                List.of(Items.WHEAT, Items.BREAD), List.of(Items.IRON_INGOT)),
        MINERADORA("Vila Mineradora", "Pepita", Blocks.COBBLESTONE, Blocks.STONE_BRICKS, Blocks.STONE_BRICK_STAIRS,
                Blocks.STONE_BRICKS, List.of(Items.IRON_INGOT, Items.COAL), List.of(Items.WHEAT, Items.BREAD)),
        LENHADORA("Vila Lenhadora", "Tora", Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_LOG, Blocks.DARK_OAK_STAIRS,
                Blocks.DARK_OAK_PLANKS, List.of(Items.STICK, Items.OAK_LOG), List.of(Items.PAPER)),
        PESQUEIRA("Vila Pesqueira", "Concha", Blocks.BIRCH_PLANKS, Blocks.BIRCH_LOG, Blocks.PRISMARINE_STAIRS,
                Blocks.PRISMARINE, List.of(Items.COD), List.of(Items.STICK)),
        BIBLIOTECA("Vila da Biblioteca", "Selo", Blocks.CALCITE, Blocks.DARK_OAK_LOG, Blocks.DARK_OAK_STAIRS,
                Blocks.DARK_OAK_PLANKS, List.of(Items.PAPER), List.of(Items.COAL));

        final String nome, moeda;
        final Block parede, canto, telhado, cume;
        final List<Item> sobra, falta;

        Tema(String nome, String moeda, Block parede, Block canto, Block telhado, Block cume,
             List<Item> sobra, List<Item> falta) {
            this.nome = nome;
            this.moeda = moeda;
            this.parede = parede;
            this.canto = canto;
            this.telhado = telhado;
            this.cume = cume;
            this.sobra = sobra;
            this.falta = falta;
        }

        /** Estoque extra permanente de cada tipo de vila. */
        static int ajuste(String area, String item) {
            for (Tema t : values()) {
                if (!area.startsWith(t.nome)) continue;
                if (t.sobra.stream().anyMatch(i -> Registries.ITEM.getId(i).toString().equals(item))) return 150;
                if (t.falta.stream().anyMatch(i -> Registries.ITEM.getId(i).toString().equals(item))) return -60;
            }
            return 0;
        }
    }

    private record Morador(RegistryKey<VillagerProfession> profissao, Block bancada) {}

    private static final List<Morador> MORADORES = List.of(
            new Morador(VillagerProfession.ARMORER, Blocks.BLAST_FURNACE),
            new Morador(VillagerProfession.BUTCHER, Blocks.SMOKER),
            new Morador(VillagerProfession.CARTOGRAPHER, Blocks.CARTOGRAPHY_TABLE),
            new Morador(VillagerProfession.CLERIC, Blocks.BREWING_STAND),
            new Morador(VillagerProfession.FARMER, Blocks.COMPOSTER),
            new Morador(VillagerProfession.FISHERMAN, Blocks.BARREL),
            new Morador(VillagerProfession.FLETCHER, Blocks.FLETCHING_TABLE),
            new Morador(VillagerProfession.LEATHERWORKER, Blocks.CAULDRON),
            new Morador(VillagerProfession.LIBRARIAN, Blocks.LECTERN),
            new Morador(VillagerProfession.MASON, Blocks.STONECUTTER),
            new Morador(VillagerProfession.SHEPHERD, Blocks.LOOM),
            new Morador(VillagerProfession.TOOLSMITH, Blocks.SMITHING_TABLE),
            new Morador(VillagerProfession.WEAPONSMITH, Blocks.GRINDSTONE));

    private static final String[] NOMES = {"Ana", "Bento", "Clara", "Davi", "Elisa", "Fábio", "Gabi", "Heitor",
            "Iara", "João", "Lia", "Miguel", "Nina", "Otávio", "Paula", "Rafa", "Sofia", "Tiago", "Vera", "Zeca"};


    static final int RAIO = 44;

    /** Altura do chão, ignorando árvores e plantas. */
    static int chao(ServerWorld w, int x, int z) {
        BlockPos.Mutable p = new BlockPos.Mutable(x, w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        while (p.getY() > w.getBottomY()) {
            BlockState s = w.getBlockState(p);
            boolean planta = s.isAir() || s.isIn(BlockTags.LOGS) || s.isIn(BlockTags.LEAVES)
                    || (s.isReplaceable() && s.getFluidState().isEmpty());
            if (!planta) break;
            p.move(Direction.DOWN);
        }
        return p.getY();
    }

    static void construir(ServerWorld world, BlockPos centro, Tema tema) {
        Random r = new Random(world.getSeed() ^ centro.asLong());
        List<BlockPos> ajustar = new ArrayList<>();
        List<String> nomes = new ArrayList<>(List.of(NOMES));
        Collections.shuffle(nomes, r);

        // Lotes espalhados sem grade, afastados uns dos outros e da praça
        List<BlockPos> lotes = new ArrayList<>();
        for (int t = 0; t < 6000 && lotes.size() < 18; t++) {
            double ang = r.nextDouble() * Math.PI * 2, dist = 14 + r.nextDouble() * 24;
            BlockPos c = centro.add((int) (Math.cos(ang) * dist), 0, (int) (Math.sin(ang) * dist));
            int minimo = t < 2500 ? 12 : 11;
            if (Math.max(Math.abs(c.getX() - centro.getX()), Math.abs(c.getZ() - centro.getZ())) >= 12
                    && lotes.stream().allMatch(o -> Math.max(Math.abs(o.getX() - c.getX()), Math.abs(o.getZ() - c.getZ())) >= minimo)) {
                lotes.add(c);
            }
        }

        cerca(world, centro, r, ajustar);
        for (int i = 0; i < lotes.size(); i++) {
            BlockPos c = lotes.get(i);
            int dx = centro.getX() - c.getX(), dz = centro.getZ() - c.getZ();
            Direction frente = Math.abs(dx) > Math.abs(dz)
                    ? (dx > 0 ? Direction.EAST : Direction.WEST) : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
            boolean banco = i == 13, feira = i == 14;
            int w = banco || feira ? 7 : 5 + 2 * r.nextInt(2);
            int d = banco || feira ? 7 : 5 + 2 * r.nextInt(2);
            int y = chao(world, c.getX(), c.getZ());
            if (tema == Tema.PESQUEIRA && !feira) y += 2; // palafitas
            Direction direita = frente.rotateYCounterclockwise();
            if (i >= 15) {
                // espaço vago: o primeiro é a loja do jogador, os outros são terrenos
                BlockPos vago = c.withY(chao(world, c.getX(), c.getZ()) + 1);
                set(world, vago, (i == 15 ? Cidade.balcao : Cidade.terreno).getDefaultState());
                if (i == 15) barraca(world, vago, ajustar);
                caminho(world, vago, centro, r);
                continue;
            }
            Lote l = new Lote(world, c.withY(y).offset(direita, -w / 2).offset(frente, -d / 2), direita, frente, ajustar);
            l.preparar(w, d, tema == Tema.PESQUEIRA ? Blocks.SPRUCE_FENCE : Blocks.COBBLESTONE);
            BlockPos porta = l.p(w / 2, 0, d);
            caminho(world, porta, centro, r);
            if (feira) {
                feira(l, tema);
                continue;
            }
            casa(l, w, d, tema, banco ? Blocks.CHEST : MORADORES.get(i).bancada(), r);
            escada(l, w / 2, d, tema);
            if (banco) {
                morador(world, l.p(w / 2, 1, d / 2), "Banqueiro " + nomes.get(i), VillagerProfession.NITWIT);
                l.placa(w / 2 + 1, d, "BANCO", tema.nome, "Moeda: " + tema.moeda);
            } else {
                VillagerEntity v = morador(world, l.p(w / 2, 1, d / 2), nomes.get(i), MORADORES.get(i).profissao());
                String prof = v == null ? "Aldeão" : Loja.emPortugues(Producao.profissao(v));
                l.placa(w / 2 + 1, d, "Casa de", nomes.get(i), prof);
            }
        }
        praca(world, centro, tema, ajustar);
        // Liga cercas, vidraças, muros e cantos de telhado
        ajustar.forEach(p -> set(world, p, Block.postProcessState(world.getBlockState(p), world, p)));

        Mercado m = Mercado.get(world);
        m.criarArea(centro.add(-RAIO, 0, -RAIO), centro.add(RAIO, 0, RAIO));
        m.nomear(centro, tema.nome + " " + centro.getX() + "," + centro.getZ());
    }

    /** Coordenadas locais de uma construção: x = largura, z = profundidade, porta em z = d-1. */
    private record Lote(ServerWorld w, BlockPos o, Direction direita, Direction frente, List<BlockPos> ajustar) {
        BlockPos p(int x, int y, int z) {
            return o.offset(direita, x).offset(frente, z).up(y);
        }

        void b(int x, int y, int z, BlockState s) {
            set(w, p(x, y, z), s);
            Block bl = s.getBlock();
            if (bl instanceof FenceBlock || bl instanceof PaneBlock || bl instanceof StairsBlock || bl instanceof WallBlock) {
                ajustar.add(p(x, y, z));
            }
        }

        void b(int x, int y, int z, Block bloco) {
            b(x, y, z, bloco.getDefaultState());
        }

        void preparar(int larg, int prof, Block fundacao) {
            for (int x = -2; x <= larg + 1; x++) {
                for (int z = -2; z <= prof + 1; z++) {
                    for (int y = 1; y <= 16; y++) b(x, y, z, Blocks.AIR);
                    if (x < 0 || z < 0 || x >= larg || z >= prof) continue;
                    boolean pilar = (x == 0 || x == larg - 1) && (z == 0 || z == prof - 1);
                    if (fundacao == Blocks.SPRUCE_FENCE && !pilar) continue;
                    BlockPos q = p(x, -1, z);
                    for (int i = 0; i < 12 && q.getY() > chao(w, q.getX(), q.getZ()); i++, q = q.down()) {
                        set(w, q, fundacao.getDefaultState());
                    }
                }
            }
        }

        void placa(int x, int z, String a, String b, String c) {
            BlockPos pos = p(x, 1, z);
            if (w.getBlockState(pos.down()).isAir()) set(w, pos.down(), Blocks.OAK_PLANKS.getDefaultState());
            int giro = frente == Direction.SOUTH ? 0 : frente == Direction.WEST ? 4 : frente == Direction.NORTH ? 8 : 12;
            set(w, pos, Blocks.OAK_SIGN.getDefaultState().with(SignBlock.ROTATION, giro));
            if (w.getBlockEntity(pos) instanceof SignBlockEntity s) {
                s.setText(new SignText().withMessage(0, Text.literal(a)).withMessage(1, Text.literal(b))
                        .withMessage(2, Text.literal(c)), true);
            }
        }
    }

    private static void casa(Lote l, int w, int d, Tema t, Block bancada, Random r) {
        int h = t == Tema.BIBLIOTECA ? 5 : t == Tema.MINERADORA ? 3 : 4;
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < d; z++) {
                l.b(x, 0, z, t == Tema.MINERADORA ? Blocks.STONE_BRICKS : Blocks.SPRUCE_PLANKS);
                boolean bx = x == 0 || x == w - 1, bz = z == 0 || z == d - 1;
                if (!bx && !bz) continue;
                for (int y = 1; y <= h; y++) {
                    boolean viga = y == h && (t == Tema.FAZENDEIRA || t == Tema.BIBLIOTECA);
                    Block parede = switch (t) {
                        case FAZENDEIRA -> Blocks.WHITE_TERRACOTTA;
                        case MINERADORA -> r.nextInt(4) == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE;
                        case LENHADORA -> Blocks.STRIPPED_SPRUCE_LOG;
                        case PESQUEIRA -> Blocks.BIRCH_PLANKS;
                        case BIBLIOTECA -> y == 1 ? Blocks.BRICKS : Blocks.CALCITE;
                    };
                    Block bloco = bx && bz ? t.canto : viga ? t.canto : parede;
                    boolean janela = y >= 2 && y <= (t == Tema.BIBLIOTECA ? 3 : 2) && !(bx && bz)
                            && (bx ? z % 2 == 0 : x % 2 == 1) && !(z == d - 1 && x == w / 2);
                    l.b(x, y, z, janela ? Blocks.GLASS_PANE : bloco);
                }
            }
        }
        Block escadaT = t.telhado;
        if (t == Tema.MINERADORA) {
            // Telhado reto com ameias e chaminé
            for (int x = 0; x < w; x++) {
                for (int z = 0; z < d; z++) {
                    l.b(x, h + 1, z, Blocks.STONE_BRICKS);
                    if ((x == 0 || z == 0 || x == w - 1 || z == d - 1) && (x + z) % 2 == 0) {
                        l.b(x, h + 2, z, Blocks.STONE_BRICK_WALL);
                    }
                }
            }
            for (int y = h + 2; y <= h + 4; y++) l.b(1, y, 1, Blocks.BRICKS);
            l.b(1, h + 5, 1, Blocks.CAMPFIRE);
        } else if (t == Tema.PESQUEIRA || t == Tema.BIBLIOTECA) {
            // Telhado de quatro águas
            for (int i = 0; i <= (Math.min(w, d) + 1) / 2; i++) {
                int x1 = i - 1, x2 = w - i, z1 = i - 1, z2 = d - i, y = h + 1 + i;
                for (int x = x1; x <= x2; x++) {
                    for (int z = z1; z <= z2; z++) {
                        Direction f = z == z1 ? l.frente : z == z2 ? l.frente.getOpposite()
                                : x == x1 ? l.direita : x == x2 ? l.direita.getOpposite() : null;
                        if (f != null) l.b(x, y, z, escadaT.getDefaultState().with(StairsBlock.FACING, f));
                    }
                }
                if (x2 - x1 <= 2 || z2 - z1 <= 2) {
                    for (int x = x1 + 1; x < x2; x++) for (int z = z1 + 1; z < z2; z++) l.b(x, y, z, t.cume);
                    break;
                }
            }
        } else {
            // Duas águas, com a cumeeira em um sentido ou no outro
            boolean girado = t == Tema.FAZENDEIRA && r.nextBoolean();
            int vao = girado ? w : d, comp = girado ? d : w;
            for (int i = 0; i <= vao / 2; i++) {
                for (int c = -1; c <= comp; c++) {
                    Direction f1 = girado ? l.direita : l.frente;
                    l.b(girado ? i - 1 : c, h + 1 + i, girado ? c : i - 1,
                            escadaT.getDefaultState().with(StairsBlock.FACING, f1));
                    l.b(girado ? vao - i : c, h + 1 + i, girado ? c : vao - i,
                            escadaT.getDefaultState().with(StairsBlock.FACING, f1.getOpposite()));
                }
                for (int a = i; a < vao - i; a++) {
                    l.b(girado ? a : 0, h + 1 + i, girado ? 0 : a, t.canto);
                    l.b(girado ? a : comp - 1, h + 1 + i, girado ? comp - 1 : a, t.canto);
                }
            }
            for (int c = -1; c <= comp; c++) l.b(girado ? vao / 2 : c, h + 1 + vao / 2, girado ? c : vao / 2, t.cume);
        }

        // Detalhes de cada estilo
        if (t == Tema.LENHADORA) {
            for (int x = 0; x < w; x++) if (x != w / 2 && x != w / 2 + 1) l.b(x, 1, d, Blocks.STRIPPED_OAK_WOOD);
        } else if (t == Tema.FAZENDEIRA) {
            for (int x = 0; x < w; x++) if (x < w / 2 - 1) l.b(x, 1, d, r.nextBoolean() ? Blocks.AZALEA : Blocks.HAY_BLOCK);
        } else if (t == Tema.PESQUEIRA) {
            l.b(0, 1, d, Blocks.BARREL);
        }

        BlockState porta = (t == Tema.BIBLIOTECA ? Blocks.DARK_OAK_DOOR : Blocks.SPRUCE_DOOR).getDefaultState()
                .with(DoorBlock.FACING, l.frente.getOpposite());
        l.b(w / 2, 1, d - 1, porta.with(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        l.b(w / 2, 2, d - 1, porta.with(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        BlockState cama = Blocks.RED_BED.getDefaultState().with(BedBlock.FACING, l.frente.getOpposite());
        l.b(1, 1, 2, cama.with(BedBlock.PART, BedPart.FOOT));
        l.b(1, 1, 1, cama.with(BedBlock.PART, BedPart.HEAD));
        l.b(w - 2, 1, 1, bancada);
        l.b(w - 2, 1, 2, Blocks.BOOKSHELF);
        l.b(1, 1, d - 2, Blocks.FLOWER_POT);
        l.b(w / 2, h, d / 2, Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING, true));
        l.b(w / 2, h + 1, d / 2, t.cume);
        BlockState veneziana = Blocks.SPRUCE_TRAPDOOR.getDefaultState()
                .with(TrapdoorBlock.FACING, l.frente).with(TrapdoorBlock.OPEN, true);
        for (int x : new int[]{0, w - 1}) {
            l.b(x, 2, d, veneziana);
            l.b(x, 1, -1, Blocks.OAK_FENCE);
            l.b(x, 2, -1, Blocks.LANTERN);
        }
        Block[] flores = {Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.ALLIUM, Blocks.OXEYE_DAISY};
        for (int z = 1; z < d - 1; z++) {
            for (int x : new int[]{-1, w}) {
                l.b(x, 0, z, Blocks.GRASS_BLOCK);
                if (r.nextInt(3) > 0) l.b(x, 1, z, flores[r.nextInt(flores.length)]);
            }
        }
        Block movel = bancada == Blocks.LECTERN || bancada == Blocks.CARTOGRAPHY_TABLE ? Blocks.BOOKSHELF
                : bancada == Blocks.BLAST_FURNACE || bancada == Blocks.GRINDSTONE || bancada == Blocks.SMITHING_TABLE
                ? Blocks.ANVIL : bancada == Blocks.COMPOSTER || bancada == Blocks.SMOKER ? Blocks.HAY_BLOCK : Blocks.BARREL;
        l.b(1, 1, d - 2, movel);
        l.b(w - 2, 1, d - 2, Blocks.OAK_FENCE);
        l.b(w - 2, 2, d - 2, Blocks.OAK_PRESSURE_PLATE);
        l.b(w / 2, 1, d / 2 + 1, Blocks.RED_CARPET);
    }

    /** Imobiliária: ergue uma casa vazia no terreno e a deixa à venda. */
    static void casaAVenda(ServerWorld world, BlockPos terreno, Direction frente, Tema tema, String vendedor) {
        List<BlockPos> ajustar = new ArrayList<>();
        Direction direita = frente.rotateYCounterclockwise();
        Lote l = new Lote(world, terreno.down().offset(direita, -2).offset(frente, -2), direita, frente, ajustar);
        set(world, terreno, Blocks.AIR.getDefaultState());
        l.preparar(5, 5, Blocks.COBBLESTONE);
        casa(l, 5, 5, tema, Blocks.CRAFTING_TABLE, new Random(terreno.asLong()));
        escada(l, 2, 5, tema);
        l.placa(3, 5, "À VENDA", "para novos", "moradores");
        ajustar.forEach(p -> set(world, p, Block.postProcessState(world.getBlockState(p), world, p)));
        Mercado m = Mercado.get(world);
        m.casas.put(Cidade.texto(l.p(2, 1, 2)), vendedor + ";" + Cidade.texto(l.p(3, 1, 1)) + ";" + Cidade.texto(l.p(3, 1, 5)));
        m.markDirty();
    }

    /** Um morador novo ocupa a casa, com nome e emprego. */
    static String mudanca(ServerWorld world, BlockPos casa, BlockPos bancada, BlockPos placa) {
        Random r = new Random();
        Morador novo = MORADORES.get(r.nextInt(MORADORES.size()));
        String nome = NOMES[r.nextInt(NOMES.length)];
        set(world, bancada, novo.bancada().getDefaultState());
        morador(world, casa, nome, novo.profissao());
        if (world.getBlockEntity(placa) instanceof SignBlockEntity s) {
            s.setText(new SignText().withMessage(0, Text.literal("Casa de")).withMessage(1, Text.literal(nome)), true);
        }
        return nome;
    }

    /** Barraca listrada em volta do balcão do jogador. */
    private static void barraca(ServerWorld w, BlockPos p, List<BlockPos> ajustar) {
        for (int x = -2; x <= 2; x++) {
            for (int z = -1; z <= 1; z++) {
                set(w, p.add(x, -1, z), Blocks.SPRUCE_PLANKS.getDefaultState());
                for (int y = 0; y <= 4; y++) if (x != 0 || y != 0 || z != 0) set(w, p.add(x, y, z), Blocks.AIR.getDefaultState());
                set(w, p.add(x, 3, z), (x % 2 == 0 ? Blocks.RED_WOOL : Blocks.WHITE_WOOL).getDefaultState());
            }
        }
        for (int x : new int[]{-2, 2}) {
            for (int z : new int[]{-1, 1}) {
                for (int y = 0; y <= 2; y++) {
                    set(w, p.add(x, y, z), Blocks.OAK_FENCE.getDefaultState());
                    ajustar.add(p.add(x, y, z));
                }
            }
            set(w, p.add(x / 2, 0, 0), Blocks.BARREL.getDefaultState());
            set(w, p.add(x / 2, 2, 0), Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING, true));
        }
        set(w, p.add(0, 0, 1), Blocks.OAK_SIGN.getDefaultState());
        escrever(w, p.add(0, 0, 1), "Loja", "(sem dono)", "");
    }

    static void escrever(ServerWorld w, BlockPos p, String a, String b, String c) {
        if (w.getBlockEntity(p) instanceof SignBlockEntity s) {
            s.setText(new SignText().withMessage(0, Text.literal(a)).withMessage(1, Text.literal(b))
                    .withMessage(2, Text.literal(c)), true);
        }
    }

    /** Quadro de avisos com os preços do dia. */
    static void quadro(ServerWorld w, BlockPos centro) {
        String[][] itens = {{"minecraft:bread", "Pão"}, {"minecraft:iron_ingot", "Ferro"}, {"minecraft:paper", "Papel"}};
        Mercado m = Mercado.get(w);
        BlockPos base = centro.withY(chao(w, centro.getX(), centro.getZ()) + 1);
        for (int i = 0; i < 3; i++) {
            BlockPos p = base.add(i - 1, 0, -5);
            if (!(w.getBlockEntity(p) instanceof SignBlockEntity)) {
                if (!w.getBlockState(p).isReplaceable()) continue;
                set(w, p, Blocks.OAK_SIGN.getDefaultState());
            }
            int preco = Loja.unitario(Loja.precoBase(itens[i][0]), m.bruto(centro, itens[i][0]));
            escrever(w, p, "Preço de hoje", itens[i][1], preco + " moedas");
        }
    }

    /** Procura um quadrado de 11x11 só com terreno natural; devolve null se não houver. */
    static BlockPos vaga(ServerWorld world, BlockPos centro, Random r) {
        for (int t = 0; t < 1500; t++) {
            double ang = r.nextDouble() * Math.PI * 2;
            double dist = 14 + r.nextDouble() * (t < 900 ? 26 : 50); // depois tenta fora da cerca
            BlockPos c = centro.add((int) (Math.cos(ang) * dist), 0, (int) (Math.sin(ang) * dist));
            if (livre(world, c)) return c;
        }
        return null;
    }

    private static boolean livre(ServerWorld world, BlockPos c) {
        int base = chao(world, c.getX(), c.getZ());
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                if (!world.isChunkLoaded((c.getX() + x) >> 4, (c.getZ() + z) >> 4)) return false;
                int y = chao(world, c.getX() + x, c.getZ() + z);
                if (Math.abs(y - base) > 4) return false;
                // telhado, cerca, horta ou rua: já tem construção ali
                BlockState s = world.getBlockState(new BlockPos(c.getX() + x, y, c.getZ() + z));
                if (!(s.isOf(Blocks.GRASS_BLOCK) || s.isOf(Blocks.DIRT) || s.isOf(Blocks.COARSE_DIRT)
                        || s.isOf(Blocks.PODZOL) || s.isOf(Blocks.SAND) || s.isOf(Blocks.RED_SAND)
                        || s.isOf(Blocks.STONE) || s.isOf(Blocks.GRAVEL) || s.isOf(Blocks.SNOW_BLOCK))) return false;
            }
        }
        return true;
    }

    /** Prédio de um ofício novo, com o seu trabalhador. */
    static void anexo(ServerWorld world, BlockPos centro, Tema tema, String cargo, Block bancada) {
        Random r = new Random();
        BlockPos c = vaga(world, centro, r);
        if (c == null) return;
        List<BlockPos> ajustar = new ArrayList<>();
        Lote l = new Lote(world, c.withY(chao(world, c.getX(), c.getZ())).add(-2, 0, -2),
                Direction.EAST, Direction.SOUTH, ajustar);
        l.preparar(5, 5, Blocks.COBBLESTONE);
        casa(l, 5, 5, tema, bancada, r);
        escada(l, 2, 5, tema);
        String nome = NOMES[r.nextInt(NOMES.length)];
        morador(world, l.p(2, 1, 2), cargo + " " + nome, VillagerProfession.NITWIT);
        l.placa(3, 5, cargo, nome, tema.nome);
        ajustar.forEach(p -> set(world, p, Block.postProcessState(world.getBlockState(p), world, p)));
    }

    static void torre(ServerWorld world, BlockPos centro) {
        BlockPos c = vaga(world, centro, new Random());
        if (c == null) return;
        BlockPos base = c.withY(chao(world, c.getX(), c.getZ()));
        for (int y = 1; y <= 12; y++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    boolean parede = Math.abs(x) == 2 || Math.abs(z) == 2;
                    boolean porta = y <= 2 && x == 0 && z == 2;
                    Block b = y == 10 ? Blocks.SPRUCE_PLANKS : y < 10 && parede && !porta ? Blocks.STONE_BRICKS
                            : y == 11 && parede && (x + z) % 2 == 0 ? Blocks.STONE_BRICKS : Blocks.AIR;
                    set(world, base.add(x, y, z), b.getDefaultState());
                }
            }
        }
        set(world, base.add(0, 11, 0), Blocks.LANTERN.getDefaultState());
        EntityType.IRON_GOLEM.spawn(world, base.add(0, 1, 4), SpawnReason.EVENT);
    }

    static void postes(ServerWorld world, BlockPos centro) {
        for (int g = 0; g < 360; g += 45) {
            int x = centro.getX() + (int) (Math.cos(Math.toRadians(g)) * 9);
            int z = centro.getZ() + (int) (Math.sin(Math.toRadians(g)) * 9);
            BlockPos p = new BlockPos(x, chao(world, x, z), z);
            if (!world.getBlockState(p.up()).isReplaceable()) continue;
            set(world, p.up(), Blocks.COBBLESTONE_WALL.getDefaultState());
            set(world, p.up(2), Blocks.COBBLESTONE_WALL.getDefaultState());
            set(world, p.up(3), Blocks.LANTERN.getDefaultState());
        }
    }

    /** Degraus da porta até o chão. */
    private static void escada(Lote l, int x, int d, Tema t) {
        for (int i = 0; i < 4; i++) {
            BlockPos p = l.p(x, -i, d + i);
            if (p.getY() <= chao(l.w, p.getX(), p.getZ())) break;
            l.b(x, -i, d + i, t.telhado.getDefaultState().with(StairsBlock.FACING, l.frente.getOpposite()));
        }
    }

    private static void caminho(ServerWorld w, BlockPos de, BlockPos ate, Random r) {
        int x = de.getX(), z = de.getZ();
        for (int i = 0; i < 90 && (Math.abs(x - ate.getX()) > 3 || Math.abs(z - ate.getZ()) > 3); i++) {
            int dx = ate.getX() - x, dz = ate.getZ() - z;
            if (r.nextInt(Math.abs(dx) + Math.abs(dz) + 1) < Math.abs(dx)) x += Integer.signum(dx);
            else z += Integer.signum(dz);
            pisar(w, x, z);
            pisar(w, x + 1, z);
        }
    }

    private static void pisar(ServerWorld w, int x, int z) {
        BlockPos p = new BlockPos(x, chao(w, x, z), z);
        BlockState s = w.getBlockState(p);
        if (s.isOf(Blocks.GRASS_BLOCK) || s.isOf(Blocks.DIRT) || s.isOf(Blocks.PODZOL) || s.isOf(Blocks.SNOW_BLOCK)
                || s.isOf(Blocks.SAND)) {
            set(w, p, Blocks.DIRT_PATH.getDefaultState());
            if (w.getBlockState(p.up()).isReplaceable()) set(w, p.up(), Blocks.AIR.getDefaultState());
        }
    }

    private static void cerca(ServerWorld w, BlockPos c, Random r, List<BlockPos> ajustar) {
        double fase = r.nextDouble() * 6;
        int ax = 0, az = 0;
        for (int g = 0; g <= 360; g++) {
            double a = Math.toRadians(g), raio = 41 + 2 * Math.sin(3 * a + fase) + Math.sin(7 * a);
            int x = c.getX() + (int) Math.round(Math.cos(a) * raio), z = c.getZ() + (int) Math.round(Math.sin(a) * raio);
            if (g == 0) {
                ax = x;
                az = z;
            }
            while (ax != x || az != z) {
                if (ax != x) ax += Integer.signum(x - ax);
                else az += Integer.signum(z - az);
                if (g % 90 < 5) continue; // quatro entradas
                BlockPos p = new BlockPos(ax, chao(w, ax, az) + 1, az);
                if (!w.getBlockState(p).getFluidState().isEmpty()) continue;
                set(w, p, Blocks.OAK_FENCE.getDefaultState());
                ajustar.add(p);
                if (g % 30 == 15) set(w, p.up(), Blocks.LANTERN.getDefaultState());
            }
        }
    }

    private static void feira(Lote l, Tema t) {
        for (int x = 0; x < 7; x++) {
            for (int z = 1; z < 5; z++) {
                l.b(x, 0, z, Blocks.COBBLESTONE);
                l.b(x, 4, z, x % 2 == 0 ? Blocks.RED_WOOL : Blocks.WHITE_WOOL);
                if ((x == 0 || x == 6) && (z == 1 || z == 4)) for (int y = 1; y <= 3; y++) l.b(x, y, z, Blocks.OAK_FENCE);
            }
        }
        for (int x = 1; x < 6; x++) l.b(x, 1, 3, x % 2 == 0 ? Blocks.BARREL : t.canto);
        l.placa(5, 5, "Mercado", t.nome, "");
    }

    /** Praça com um marco diferente em cada tema. */
    private static void praca(ServerWorld w, BlockPos c, Tema t, List<BlockPos> ajustar) {
        Lote l = new Lote(w, c.withY(chao(w, c.getX(), c.getZ())).add(-3, 0, -3), Direction.EAST, Direction.SOUTH, ajustar);
        l.preparar(7, 7, Blocks.COBBLESTONE);
        for (int x = 0; x < 7; x++) {
            for (int z = 0; z < 7; z++) {
                l.b(x, 0, z, (x + z) % 3 == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE);
                boolean borda = x == 1 || x == 5 || z == 1 || z == 5;
                boolean dentro = x >= 1 && x <= 5 && z >= 1 && z <= 5;
                if (!dentro) continue;
                if (t == Tema.FAZENDEIRA || t == Tema.PESQUEIRA) {
                    // poço ou tanque
                    l.b(x, borda ? 1 : 0, z, borda ? Blocks.STONE_BRICK_SLAB : Blocks.WATER);
                }
            }
        }
        switch (t) {
            case FAZENDEIRA -> l.b(0, 1, 0, Blocks.HAY_BLOCK);
            case PESQUEIRA -> l.b(0, 1, 0, Blocks.BARREL);
            case MINERADORA -> {
                for (int x = 2; x <= 4; x++) for (int z = 2; z <= 4; z++) l.b(x, 1, z, (x + z) % 2 == 0 ? Blocks.COAL_ORE : Blocks.IRON_ORE);
                l.b(3, 2, 3, Blocks.RAW_IRON_BLOCK);
            }
            case LENHADORA -> {
                for (int x = 1; x <= 5; x++) for (int y = 1; y <= 2; y++) l.b(x, y, 2, Blocks.OAK_LOG);
                l.b(3, 1, 4, Blocks.STONECUTTER);
            }
            case BIBLIOTECA -> {
                for (int y = 1; y <= 8; y++) l.b(3, y, 3, y < 7 ? Blocks.STONE_BRICKS : Blocks.BOOKSHELF);
                l.b(3, 9, 3, Blocks.LANTERN);
            }
        }
        l.b(6, 1, 6, Blocks.BELL);
        for (int i = 2; i <= 4; i++) {
            l.b(i, 1, -1, Blocks.SPRUCE_STAIRS.getDefaultState().with(StairsBlock.FACING, Direction.NORTH));
            l.b(i, 1, 7, Blocks.SPRUCE_STAIRS.getDefaultState().with(StairsBlock.FACING, Direction.SOUTH));
        }
        for (int x : new int[]{-1, 7}) {
            for (int z : new int[]{-1, 7}) {
                l.b(x, 1, z, Blocks.COBBLESTONE_WALL);
                l.b(x, 2, z, Blocks.COBBLESTONE_WALL);
                l.b(x, 3, z, Blocks.LANTERN);
            }
            l.b(x, 1, 3, Blocks.FLOWERING_AZALEA);
        }
        switch (t) {
            case FAZENDEIRA -> {
                for (int x : new int[]{1, 5}) for (int z : new int[]{1, 5}) for (int y = 2; y <= 3; y++) l.b(x, y, z, Blocks.OAK_FENCE);
                for (int x = 1; x <= 5; x++) for (int z = 1; z <= 5; z++) l.b(x, 4, z, Blocks.BRICK_SLAB);
            }
            case LENHADORA -> {
                for (int y = 1; y <= 8; y++) l.b(3, y, 3, Blocks.OAK_LOG);
                BlockState folha = Blocks.OAK_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT, true);
                for (int x = -3; x <= 3; x++) {
                    for (int y = -2; y <= 3; y++) {
                        for (int z = -3; z <= 3; z++) {
                            if (x * x + y * y * 2 + z * z <= 11 && (x != 0 || z != 0 || y > 0)) l.b(3 + x, 8 + y, 3 + z, folha);
                        }
                    }
                }
            }
            case PESQUEIRA -> {
                for (int y = 1; y <= 9; y++) l.b(3, y, 3, y % 3 == 0 ? Blocks.RED_CONCRETE : Blocks.WHITE_CONCRETE);
                l.b(3, 10, 3, Blocks.SEA_LANTERN);
                l.b(3, 11, 3, Blocks.PRISMARINE_SLAB);
            }
            case BIBLIOTECA -> {
                l.b(3, 6, 2, Blocks.GOLD_BLOCK);
                l.b(3, 6, 4, Blocks.GOLD_BLOCK);
            }
            case MINERADORA -> {
                for (int y = 1; y <= 3; y++) {
                    l.b(1, y, 5, Blocks.SPRUCE_LOG);
                    l.b(5, y, 5, Blocks.SPRUCE_LOG);
                }
                for (int x = 1; x <= 5; x++) l.b(x, 4, 5, Blocks.SPRUCE_PLANKS);
                for (int x = 2; x <= 4; x++) l.b(x, 1, 6, Blocks.RAIL);
            }
        }
    }

    private static VillagerEntity morador(ServerWorld world, BlockPos p, String nome,
                                          RegistryKey<VillagerProfession> prof) {
        VillagerEntity v = EntityType.VILLAGER.create(world, SpawnReason.EVENT);
        if (v == null) return null;
        v.refreshPositionAndAngles(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0, 0);
        v.setVillagerData(v.getVillagerData().withProfession(Registries.VILLAGER_PROFESSION.getOrThrow(prof)));
        v.setExperience(1);
        v.setCustomName(Text.literal(nome));
        v.setCustomNameVisible(true);
        v.setPersistent();
        world.spawnEntity(v);
        return v;
    }

    private static void set(ServerWorld world, BlockPos p, BlockState s) {
        world.setBlockState(p, s, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
    }
}
