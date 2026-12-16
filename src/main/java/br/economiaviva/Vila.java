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
import net.minecraft.village.VillagerProfession;

import java.util.*;

/** Vila cercada: 13 casas variadas, banco, poço, horta e mercado. */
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

    private static final int LOTE = 13, LADO = LOTE * 4;

    static void construir(ServerWorld world, BlockPos inicio, Tema tema) {
        BlockPos base = inicio.add(5, -1, 5);
        Random r = new Random();
        for (int x = -3; x <= LADO + 2; x++) {
            for (int z = -3; z <= LADO + 2; z++) {
                set(world, base.add(x, -1, z), Blocks.DIRT.getDefaultState());
                boolean rua = Math.floorMod(x, LOTE) <= 1 || Math.floorMod(z, LOTE) <= 1;
                set(world, base.add(x, 0, z), (rua ? Blocks.DIRT_PATH : Blocks.GRASS_BLOCK).getDefaultState());
                for (int y = 1; y <= 14; y++) set(world, base.add(x, y, z), Blocks.AIR.getDefaultState());
            }
        }
        cerca(world, base);

        List<Integer> lotes = new ArrayList<>();
        for (int i = 0; i < 16; i++) lotes.add(i);
        Collections.shuffle(lotes, r);
        List<String> nomes = new ArrayList<>(List.of(NOMES));
        Collections.shuffle(nomes, r);

        for (int i = 0; i < 16; i++) {
            BlockPos lote = base.add(lotes.get(i) % 4 * LOTE + 2, 0, lotes.get(i) / 4 * LOTE + 2);
            if (i < MORADORES.size()) {
                Morador morador = MORADORES.get(i);
                int w = r.nextBoolean() ? 5 : 7, d = r.nextBoolean() ? 5 : 7;
                BlockPos casa = lote.add(1 + r.nextInt(9 - w), 0, 1 + r.nextInt(9 - d));
                casa(world, casa, w, d, tema, morador.bancada());
                VillagerEntity v = morador(world, casa.add(w / 2, 1, d / 2), nomes.get(i), morador.profissao());
                String prof = v == null ? "Aldeão" : Loja.emPortugues(Producao.profissao(v));
                placa(world, casa.add(w / 2 + 1, 1, d), "Casa de", nomes.get(i), prof);
                set(world, casa.add(w / 2 - 1, 1, d), Blocks.POPPY.getDefaultState());
            } else if (i == 13) {
                casa(world, lote.add(1, 0, 1), 7, 7, tema, Blocks.CHEST);
                morador(world, lote.add(4, 1, 4), "Banqueiro " + nomes.get(i), VillagerProfession.NITWIT);
                placa(world, lote.add(5, 1, 8), "BANCO", tema.nome, "Moeda: " + tema.moeda);
            } else if (i == 14) {
                horta(world, lote.add(1, 0, 1));
                placa(world, lote.add(4, 1, 9), "Horta", "da vila", "");
            } else {
                mercado(world, lote.add(2, 0, 2), tema);
                placa(world, lote.add(5, 1, 8), "Mercado e", "Praça", tema.nome);
            }
        }

        Mercado m = Mercado.get(world);
        m.criarArea(base.add(-3, 0, -3), base.add(LADO + 2, 0, LADO + 2));
        m.nomear(base, tema.nome + " " + base.getX() + "," + base.getZ());
    }

    private static void cerca(ServerWorld world, BlockPos base) {
        List<BlockPos> postes = new ArrayList<>();
        for (int i = -3; i <= LADO + 2; i++) {
            if (Math.abs(i - LADO / 2) <= 1) continue; // entradas
            postes.add(base.add(i, 1, -3));
            postes.add(base.add(i, 1, LADO + 2));
            postes.add(base.add(-3, 1, i));
            postes.add(base.add(LADO + 2, 1, i));
        }
        postes.forEach(p -> set(world, p, Blocks.OAK_FENCE.getDefaultState()));
        postes.forEach(p -> set(world, p, Block.postProcessState(world.getBlockState(p), world, p)));
        for (int i = -3; i <= LADO + 2; i += 11) {
            set(world, base.add(i, 2, -3), Blocks.LANTERN.getDefaultState());
            set(world, base.add(i, 2, LADO + 2), Blocks.LANTERN.getDefaultState());
        }
    }

    private static void casa(ServerWorld world, BlockPos p, int w, int d, Tema tema, Block bancada) {
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < d; z++) {
                set(world, p.add(x, 0, z), tema.cume.getDefaultState());
                boolean bx = x == 0 || x == w - 1, bz = z == 0 || z == d - 1;
                if (!bx && !bz) continue;
                for (int y = 1; y <= 3; y++) {
                    boolean janela = y == 2 && !(bx && bz) && (bx ? z % 2 == 0 : x % 2 == 1) && !(z == d - 1 && x == w / 2);
                    Block b = bx && bz ? tema.canto : janela ? Blocks.GLASS : tema.parede;
                    set(world, p.add(x, y, z), b.getDefaultState());
                }
            }
        }
        // Telhado de duas águas
        for (int i = 0; i <= d / 2; i++) {
            for (int x = -1; x <= w; x++) {
                set(world, p.add(x, 4 + i, i - 1), tema.telhado.getDefaultState().with(StairsBlock.FACING, Direction.SOUTH));
                set(world, p.add(x, 4 + i, d - i), tema.telhado.getDefaultState().with(StairsBlock.FACING, Direction.NORTH));
            }
            for (int z = i; z < d - i; z++) {
                set(world, p.add(0, 4 + i, z), tema.parede.getDefaultState());
                set(world, p.add(w - 1, 4 + i, z), tema.parede.getDefaultState());
            }
        }
        for (int x = -1; x <= w; x++) set(world, p.add(x, 4 + d / 2, d / 2), tema.cume.getDefaultState());

        BlockState porta = Blocks.OAK_DOOR.getDefaultState().with(DoorBlock.FACING, Direction.NORTH);
        set(world, p.add(w / 2, 1, d - 1), porta.with(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(world, p.add(w / 2, 2, d - 1), porta.with(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        BlockState cama = Blocks.RED_BED.getDefaultState().with(BedBlock.FACING, Direction.NORTH);
        set(world, p.add(1, 1, 2), cama.with(BedBlock.PART, BedPart.FOOT));
        set(world, p.add(1, 1, 1), cama.with(BedBlock.PART, BedPart.HEAD));
        set(world, p.add(w - 2, 1, 1), bancada.getDefaultState());
        set(world, p.add(w - 2, 1, 2), Blocks.BOOKSHELF.getDefaultState());
        set(world, p.add(1, 1, d - 2), Blocks.CRAFTING_TABLE.getDefaultState());
        set(world, p.add(w / 2, 3, d / 2), Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING, true));
        set(world, p.add(w / 2, 4, d / 2), tema.cume.getDefaultState());
    }

    private static void horta(ServerWorld world, BlockPos p) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 7; z++) {
                if (x == 3) {
                    set(world, p.add(x, 0, z), Blocks.WATER.getDefaultState());
                    continue;
                }
                set(world, p.add(x, 0, z), Blocks.FARMLAND.getDefaultState().with(FarmlandBlock.MOISTURE, 7));
                Block muda = x < 3 ? Blocks.WHEAT : x < 6 ? Blocks.CARROTS : Blocks.BEETROOTS;
                set(world, p.add(x, 1, z), muda.getDefaultState());
            }
        }
    }

    private static void mercado(ServerWorld world, BlockPos p, Tema tema) {
        for (int x = 0; x < 7; x++) {
            for (int z = 0; z < 4; z++) {
                set(world, p.add(x, 4, z), (x % 2 == 0 ? Blocks.RED_WOOL : Blocks.WHITE_WOOL).getDefaultState());
                if ((x == 0 || x == 6) && (z == 0 || z == 3)) {
                    for (int y = 1; y <= 3; y++) set(world, p.add(x, y, z), Blocks.OAK_FENCE.getDefaultState());
                }
            }
        }
        for (int x = 1; x < 6; x++) set(world, p.add(x, 1, 1), (x % 2 == 0 ? Blocks.HAY_BLOCK : tema.canto).getDefaultState());
        set(world, p.add(3, 1, 4), Blocks.BELL.getDefaultState());
    }

    private static void placa(ServerWorld world, BlockPos p, String a, String b, String c) {
        set(world, p, Blocks.OAK_SIGN.getDefaultState());
        if (world.getBlockEntity(p) instanceof SignBlockEntity s) {
            s.setText(new SignText().withMessage(0, Text.literal(a)).withMessage(1, Text.literal(b))
                    .withMessage(2, Text.literal(c)), true);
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
