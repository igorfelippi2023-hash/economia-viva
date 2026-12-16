package br.economiaviva;

import net.minecraft.block.*;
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

/** Constrói uma vila com as 13 profissões, cada aldeão com nome, casa e bancada. */
public final class Vila {
    public enum Tema {
        FAZENDEIRA("Vila Fazendeira", Blocks.OAK_PLANKS, Blocks.OAK_LOG, List.of(Items.WHEAT, Items.BREAD), List.of(Items.IRON_INGOT)),
        MINERADORA("Vila Mineradora", Blocks.COBBLESTONE, Blocks.STONE_BRICKS, List.of(Items.IRON_INGOT, Items.COAL), List.of(Items.WHEAT, Items.BREAD)),
        LENHADORA("Vila Lenhadora", Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_LOG, List.of(Items.STICK), List.of(Items.PAPER)),
        PESQUEIRA("Vila Pesqueira", Blocks.BIRCH_PLANKS, Blocks.BIRCH_LOG, List.of(Items.COD), List.of(Items.STICK)),
        BIBLIOTECA("Vila da Biblioteca", Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_LOG, List.of(Items.PAPER), List.of(Items.COAL));

        final String nome;
        final Block parede, canto;
        final List<Item> sobra, falta;

        Tema(String nome, Block parede, Block canto, List<Item> sobra, List<Item> falta) {
            this.nome = nome;
            this.parede = parede;
            this.canto = canto;
            this.sobra = sobra;
            this.falta = falta;
        }

        static List<Item> bonus(String area) {
            for (Tema t : values()) if (area.startsWith(t.nome)) return t.sobra;
            return List.of();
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

    static void construir(ServerWorld world, BlockPos inicio, Tema tema) {
        BlockPos base = inicio.add(3, -1, 3);
        // Terreno plano de 41 x 25 blocos
        for (int x = -2; x <= 38; x++) {
            for (int z = -2; z <= 22; z++) {
                set(world, base.add(x, 0, z), Blocks.GRASS_BLOCK.getDefaultState());
                for (int y = 1; y <= 6; y++) set(world, base.add(x, y, z), Blocks.AIR.getDefaultState());
            }
        }
        List<String> nomes = new ArrayList<>(List.of(NOMES));
        Collections.shuffle(nomes);
        for (int i = 0; i < MORADORES.size(); i++) {
            BlockPos casa = base.add((i % 5) * 8, 0, (i / 5) * 8);
            casa(world, casa, tema, MORADORES.get(i).bancada());
            morador(world, casa.add(2, 1, 2), MORADORES.get(i).profissao(), nomes.get(i));
        }
        set(world, base.add(26, 1, 18), Blocks.BELL.getDefaultState());

        Mercado m = Mercado.get(world);
        BlockPos centro = base.add(18, 1, 10);
        m.criarArea(base.add(-2, 0, -2), base.add(38, 0, 22));
        m.nomear(centro, tema.nome + " " + base.getX() + "," + base.getZ());
        tema.sobra.forEach(item -> m.mudarEstoque(centro, item, 150));
        tema.falta.forEach(item -> m.mudarEstoque(centro, item, -60));
    }

    private static void casa(ServerWorld world, BlockPos p, Tema tema, Block bancada) {
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                set(world, p.add(x, 0, z), tema.parede.getDefaultState());
                set(world, p.add(x, 4, z), tema.parede.getDefaultState());
                boolean bordaX = x == 0 || x == 4, bordaZ = z == 0 || z == 4;
                if (!bordaX && !bordaZ) continue;
                for (int y = 1; y <= 3; y++) {
                    set(world, p.add(x, y, z), (bordaX && bordaZ ? tema.canto : tema.parede).getDefaultState());
                }
            }
        }
        set(world, p.add(0, 2, 2), Blocks.GLASS.getDefaultState());
        set(world, p.add(4, 2, 2), Blocks.GLASS.getDefaultState());
        BlockState porta = Blocks.OAK_DOOR.getDefaultState().with(DoorBlock.FACING, Direction.NORTH);
        set(world, p.add(2, 1, 4), porta.with(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(world, p.add(2, 2, 4), porta.with(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        BlockState cama = Blocks.RED_BED.getDefaultState().with(BedBlock.FACING, Direction.NORTH);
        set(world, p.add(1, 1, 2), cama.with(BedBlock.PART, BedPart.FOOT));
        set(world, p.add(1, 1, 1), cama.with(BedBlock.PART, BedPart.HEAD));
        set(world, p.add(3, 1, 1), bancada.getDefaultState());
        set(world, p.add(2, 3, 2), Blocks.LANTERN.getDefaultState().with(LanternBlock.HANGING, true));
    }

    private static void morador(ServerWorld world, BlockPos p, RegistryKey<VillagerProfession> prof, String nome) {
        VillagerEntity v = EntityType.VILLAGER.create(world, SpawnReason.EVENT);
        if (v == null) return;
        v.refreshPositionAndAngles(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0, 0);
        v.setVillagerData(v.getVillagerData().withProfession(Registries.VILLAGER_PROFESSION.getOrThrow(prof)));
        v.setExperience(1); // impede que perca o emprego
        v.setCustomName(Text.literal(nome));
        v.setCustomNameVisible(true);
        v.setPersistent();
        world.spawnEntity(v);
    }

    private static void set(ServerWorld world, BlockPos p, BlockState s) {
        world.setBlockState(p, s, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
    }
}
