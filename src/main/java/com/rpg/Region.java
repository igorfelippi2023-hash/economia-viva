package com.rpg;
import net.minecraft.block.*;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.entity.*;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.*;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/** Primeira região: Vale de Alvorada (vila, muralha, cripta e arena). Norte = -Z. */
public final class Region {
    static void fill(ServerWorld w, BlockPos o, int x1, int y1, int z1, int x2, int y2, int z2, Block b) {
        for (BlockPos p : BlockPos.iterate(o.add(x1, y1, z1), o.add(x2, y2, z2)))
            w.setBlockState(p, b.getDefaultState(), Block.NOTIFY_LISTENERS);
    }
    static void house(ServerWorld w, BlockPos o, int x, int z) {
        fill(w, o, x, 0, z, x + 6, 4, z + 6, Blocks.SPRUCE_PLANKS);
        fill(w, o, x + 1, 0, z + 1, x + 5, 3, z + 5, Blocks.AIR);
        fill(w, o, x, 4, z, x + 6, 4, z + 6, Blocks.DARK_OAK_PLANKS);
        fill(w, o, x + 3, 0, z + 6, x + 3, 1, z + 6, Blocks.AIR);
        fill(w, o, x, 1, z + 3, x, 2, z + 3, Blocks.GLASS);
        fill(w, o, x + 3, 3, z + 3, x + 3, 3, z + 3, Blocks.GLOWSTONE);
    }
    static void chest(ServerWorld w, BlockPos pos, ItemStack... loot) {
        w.setBlockState(pos, Blocks.CHEST.getDefaultState());
        if (w.getBlockEntity(pos) instanceof ChestBlockEntity c)
            for (int i = 0; i < loot.length; i++) c.setStack(i, loot[i]);
    }

    static void build(ServerWorld w, BlockPos o) {
        // limpa e nivela (vila + arena)
        fill(w, o, -24, 0, -56, 24, 12, 24, Blocks.AIR);
        fill(w, o, -24, -1, -56, 24, -1, 24, Blocks.GRASS_BLOCK);
        fill(w, o, -2, -1, -40, 2, -1, 24, Blocks.DIRT_PATH);
        // muralha com portões
        for (int s : new int[]{-24, 24}) {
            fill(w, o, s, 0, -24, s, 4, 24, Blocks.STONE_BRICKS);
            fill(w, o, -24, 0, s, 24, 4, s, Blocks.STONE_BRICKS);
            fill(w, o, -2, 0, s, 2, 3, s, Blocks.AIR);
        }
        house(w, o, -18, -18); house(w, o, 12, -18); house(w, o, -18, 8); house(w, o, 12, 8);
        chest(w, o.add(-16, 0, -16), new ItemStack(ModItems.ADAGA), new ItemStack(ModItems.POCAO, 3));
        chest(w, o.add(14, 0, 10), new ItemStack(ModItems.CAJADO), new ItemStack(Items.BREAD, 16));
        // cripta subterrânea
        fill(w, o, 4, -10, -10, 18, -5, 6, Blocks.MOSSY_STONE_BRICKS);
        fill(w, o, 5, -9, -9, 17, -6, 5, Blocks.AIR);
        for (int i = 0; i < 9; i++) // escada de acesso
            fill(w, o, 5 + i, -1 - i, 0, 5 + i, 2 - i, 1, Blocks.AIR);
        for (int i = 0; i < 9; i++)
            fill(w, o, 5 + i, -2 - i, 0, 5 + i, -2 - i, 1, Blocks.COBBLESTONE);
        fill(w, o, 11, -10, -5, 11, -10, -5, Blocks.GLOWSTONE);
        chest(w, o.add(16, -9, -8), new ItemStack(ModItems.GELIDA), new ItemStack(ModItems.ELMO), new ItemStack(ModItems.BOTAS));
        for (int i = 0; i < 4; i++) {
            var g = RpgMod.GOBLIN.spawn(w, o.add(7 + i * 2, -9, -6), SpawnReason.COMMAND);
            if (g != null) g.setPersistent();
        }
        // arena do chefe
        fill(w, o, -12, -1, -54, 12, -1, -30, Blocks.BLACKSTONE);
        for (int x : new int[]{-12, 12})
            for (int z : new int[]{-54, -30}) {
                fill(w, o, x, 0, z, x, 5, z, Blocks.POLISHED_BLACKSTONE_BRICKS);
                fill(w, o, x, 6, z, x, 6, z, Blocks.GLOWSTONE);
            }
        RpgMod.BOSS.spawn(w, o.add(0, 0, -46), SpawnReason.COMMAND);
        // NPC de missões
        VillagerEntity npc = EntityType.VILLAGER.spawn(w, o.add(3, 0, 3), SpawnReason.COMMAND);
        if (npc != null) {
            npc.setCustomName(Text.literal("Mestre Aldric"));
            npc.setCustomNameVisible(true);
            npc.setAiDisabled(true);
            npc.setInvulnerable(true);
            npc.addCommandTag("rpg_mestre");
        }
    }
}
