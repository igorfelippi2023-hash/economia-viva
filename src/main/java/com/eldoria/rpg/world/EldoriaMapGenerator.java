package com.eldoria.rpg.world;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

/** Constrói uma pequena região de aventura diretamente no mundo em que o comando é usado. */
public final class EldoriaMapGenerator {
    private EldoriaMapGenerator() {}

    public static void generate(ServerWorld world, BlockPos origin) {
        int ox = origin.getX();
        int oy = origin.getY() - 1;
        int oz = origin.getZ();

        // Base da região: clareira gramada de 65 x 65, com subsolo de terra.
        for (int x = -32; x <= 32; x++) {
            for (int z = -32; z <= 32; z++) {
                set(world, ox + x, oy - 1, oz + z, Blocks.DIRT.getDefaultState());
                set(world, ox + x, oy, oz + z, Blocks.GRASS_BLOCK.getDefaultState());
            }
        }

        // Estrada principal e praça central.
        for (int z = -32; z <= 32; z++) for (int x = -2; x <= 2; x++)
            set(world, ox + x, oy, oz + z, Blocks.COARSE_DIRT.getDefaultState());
        for (int x = -32; x <= 32; x++) for (int z = -2; z <= 2; z++)
            set(world, ox + x, oy, oz + z, Blocks.GRAVEL.getDefaultState());
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++)
            set(world, ox + x, oy, oz + z, Blocks.STONE_BRICKS.getDefaultState());
        set(world, ox, oy + 1, oz, Blocks.LANTERN.getDefaultState());

        buildInn(world, ox - 15, oy, oz - 14);
        buildKeep(world, ox + 15, oy, oz - 14);
        buildArena(world, ox, oy, oz + 17);
        buildDungeonGate(world, ox + 20, oy, oz + 19);
        buildForest(world, ox, oy, oz);
        buildRuins(world, ox - 20, oy, oz + 18);
    }

    private static void buildInn(ServerWorld world, int x, int y, int z) {
        // Fundação e piso.
        fill(world, x - 5, y, z - 4, x + 5, y, z + 4, Blocks.COBBLESTONE.getDefaultState());
        fill(world, x - 4, y + 1, z - 3, x + 4, y + 1, z + 3, Blocks.SPRUCE_PLANKS.getDefaultState());
        // Paredes e cantos de madeira.
        fill(world, x - 4, y + 2, z - 3, x + 4, y + 4, z - 3, Blocks.OAK_PLANKS.getDefaultState());
        fill(world, x - 4, y + 2, z + 3, x + 4, y + 4, z + 3, Blocks.OAK_PLANKS.getDefaultState());
        fill(world, x - 4, y + 2, z - 2, x - 4, y + 4, z + 2, Blocks.OAK_PLANKS.getDefaultState());
        fill(world, x + 4, y + 2, z - 2, x + 4, y + 4, z + 2, Blocks.OAK_PLANKS.getDefaultState());
        for (int dx : new int[]{-4, 4}) for (int dz : new int[]{-3, 3})
            fill(world, x + dx, y + 2, z + dz, x + dx, y + 5, z + dz, Blocks.SPRUCE_LOG.getDefaultState());
        // Porta, janelas e telhado em dois níveis.
        set(world, x, y + 2, z - 3, Blocks.AIR.getDefaultState());
        set(world, x, y + 3, z - 3, Blocks.AIR.getDefaultState());
        set(world, x - 2, y + 3, z - 3, Blocks.GLASS_PANE.getDefaultState());
        set(world, x + 2, y + 3, z - 3, Blocks.GLASS_PANE.getDefaultState());
        fill(world, x - 5, y + 5, z - 4, x + 5, y + 5, z + 4, Blocks.SPRUCE_PLANKS.getDefaultState());
        fill(world, x - 4, y + 6, z - 3, x + 4, y + 6, z + 3, Blocks.SPRUCE_PLANKS.getDefaultState());
        set(world, x, y + 2, z, Blocks.CRAFTING_TABLE.getDefaultState());
        set(world, x + 2, y + 2, z + 1, Blocks.BARREL.getDefaultState());
        set(world, x - 2, y + 2, z + 1, Blocks.LANTERN.getDefaultState());
    }

    private static void buildKeep(ServerWorld world, int x, int y, int z) {
        fill(world, x - 6, y, z - 6, x + 6, y, z + 6, Blocks.POLISHED_ANDESITE.getDefaultState());
        fill(world, x - 5, y + 1, z - 5, x + 5, y + 1, z + 5, Blocks.STONE_BRICKS.getDefaultState());
        // Paredes externas com interior aberto.
        fill(world, x - 5, y + 2, z - 5, x + 5, y + 6, z - 5, Blocks.STONE_BRICKS.getDefaultState());
        fill(world, x - 5, y + 2, z + 5, x + 5, y + 6, z + 5, Blocks.STONE_BRICKS.getDefaultState());
        fill(world, x - 5, y + 2, z - 4, x - 5, y + 6, z + 4, Blocks.STONE_BRICKS.getDefaultState());
        fill(world, x + 5, y + 2, z - 4, x + 5, y + 6, z + 4, Blocks.STONE_BRICKS.getDefaultState());
        set(world, x, y + 2, z - 5, Blocks.AIR.getDefaultState());
        set(world, x, y + 3, z - 5, Blocks.AIR.getDefaultState());
        for (int dx : new int[]{-5, 5}) for (int dz : new int[]{-5, 5}) {
            fill(world, x + dx, y + 7, z + dz, x + dx, y + 10, z + dz, Blocks.STONE_BRICKS.getDefaultState());
            set(world, x + dx, y + 11, z + dz, Blocks.COBBLESTONE_WALL.getDefaultState());
        }
        fill(world, x - 6, y + 7, z - 6, x + 6, y + 7, z + 6, Blocks.STONE_BRICK_SLAB.getDefaultState());
        set(world, x, y + 2, z, Blocks.CHEST.getDefaultState());
        set(world, x, y + 3, z, Blocks.SOUL_LANTERN.getDefaultState());
    }

    private static void buildArena(ServerWorld world, int x, int y, int z) {
        for (int dx = -9; dx <= 9; dx++) for (int dz = -9; dz <= 9; dz++) {
            if (dx * dx + dz * dz <= 81) set(world, x + dx, y, z + dz, Blocks.POLISHED_DIORITE.getDefaultState());
            int distance = dx * dx + dz * dz;
            if (distance >= 65 && distance <= 81 && !(Math.abs(dx) <= 1 && dz < -7)) {
                fill(world, x + dx, y + 1, z + dz, x + dx, y + 3, z + dz, Blocks.STONE_BRICK_WALL.getDefaultState());
                if ((dx + dz) % 5 == 0) set(world, x + dx, y + 4, z + dz, Blocks.SOUL_LANTERN.getDefaultState());
            }
        }
        set(world, x, y + 1, z, Blocks.CHISELED_STONE_BRICKS.getDefaultState());
        set(world, x, y + 2, z, Blocks.SOUL_LANTERN.getDefaultState());
    }

    private static void buildDungeonGate(ServerWorld world, int x, int y, int z) {
        fill(world, x - 5, y, z - 4, x + 5, y, z + 4, Blocks.DEEPSLATE_BRICKS.getDefaultState());
        fill(world, x - 3, y + 1, z, x - 3, y + 6, z, Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState());
        fill(world, x + 3, y + 1, z, x + 3, y + 6, z, Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState());
        fill(world, x - 3, y + 6, z, x + 3, y + 6, z, Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState());
        fill(world, x - 2, y + 1, z, x + 2, y + 5, z, Blocks.AIR.getDefaultState());
        set(world, x - 4, y + 2, z, Blocks.SOUL_TORCH.getDefaultState());
        set(world, x + 4, y + 2, z, Blocks.SOUL_TORCH.getDefaultState());
        set(world, x, y + 1, z - 2, Blocks.CRYING_OBSIDIAN.getDefaultState());
        set(world, x, y + 1, z + 2, Blocks.CRYING_OBSIDIAN.getDefaultState());
    }

    private static void buildRuins(ServerWorld world, int x, int y, int z) {
        fill(world, x - 5, y, z - 5, x + 5, y, z + 5, Blocks.MOSSY_STONE_BRICKS.getDefaultState());
        fill(world, x - 5, y + 1, z - 5, x - 5, y + 5, z + 5, Blocks.MOSSY_STONE_BRICKS.getDefaultState());
        fill(world, x - 5, y + 1, z - 5, x + 5, y + 4, z - 5, Blocks.MOSSY_STONE_BRICKS.getDefaultState());
        fill(world, x + 5, y + 1, z - 5, x + 5, y + 3, z + 5, Blocks.MOSSY_STONE_BRICKS.getDefaultState());
        // Brechas para dar aparência de ruína antiga.
        fill(world, x - 5, y + 3, z - 1, x - 5, y + 5, z + 2, Blocks.AIR.getDefaultState());
        set(world, x, y + 1, z, Blocks.CHEST.getDefaultState());
        set(world, x + 2, y + 1, z + 1, Blocks.MOSS_BLOCK.getDefaultState());
    }

    private static void buildForest(ServerWorld world, int x, int y, int z) {
        int[][] trees = {{-26,-23},{-22,-26},{-27,-15},{-25,8},{-27,14},{-23,25},{-18,27},{25,-25},{28,-18},{26,7},{28,14},{24,25},{18,28}};
        for (int[] tree : trees) buildTree(world, x + tree[0], y, z + tree[1]);
    }

    private static void buildTree(ServerWorld world, int x, int y, int z) {
        fill(world, x, y + 1, z, x, y + 5, z, Blocks.OAK_LOG.getDefaultState());
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            if (Math.abs(dx) + Math.abs(dz) <= 3) {
                set(world, x + dx, y + 4, z + dz, Blocks.OAK_LEAVES.getDefaultState());
                if (Math.abs(dx) + Math.abs(dz) <= 2) set(world, x + dx, y + 5, z + dz, Blocks.OAK_LEAVES.getDefaultState());
            }
        }
    }

    private static void fill(ServerWorld world, int x1, int y1, int z1, int x2, int y2, int z2, BlockState state) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++)
                    set(world, x, y, z, state);
    }

    private static void set(ServerWorld world, int x, int y, int z, BlockState state) {
        if (world.isInBuildLimit(new BlockPos(x, y, z))) world.setBlockState(new BlockPos(x, y, z), state, 3);
    }
}
