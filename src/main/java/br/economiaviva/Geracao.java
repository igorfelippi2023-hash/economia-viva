package br.economiaviva;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Random;

/** Faz vilas surgirem sozinhas em terreno pouco visitado. */
public final class Geracao {
    private static final int REGIAO = 512;

    static void tick(ServerWorld world) {
        if (world.getRegistryKey() != World.OVERWORLD || world.getTime() % 100 != 0) return;
        for (ServerPlayerEntity p : world.getPlayers()) {
            int ri = Math.floorDiv(p.getBlockX(), REGIAO), rj = Math.floorDiv(p.getBlockZ(), REGIAO);
            for (int i = ri - 1; i <= ri + 1; i++) {
                for (int j = rj - 1; j <= rj + 1; j++) {
                    if (tentar(world, p, i, j)) return;
                }
            }
        }
    }

    private static boolean tentar(ServerWorld world, ServerPlayerEntity p, int i, int j) {
        Random r = new Random(world.getSeed() ^ (i * 341873128712L + j * 132897987541L));
        for (int n = 0; n < 4; n++) {
            int x = i * REGIAO + 96 + r.nextInt(REGIAO - 192), z = j * REGIAO + 96 + r.nextInt(REGIAO - 192);
            Vila.Tema tema = Vila.Tema.values()[r.nextInt(5)];
            double dx = p.getX() - x, dz = p.getZ() - z;
            if (dx * dx + dz * dz > 110 * 110 || !pronto(world, x, z)) continue;
            Mercado m = Mercado.get(world);
            // cada ponto é avaliado uma vez, e só uma vila nasce por região
            if (!m.primeiroKit("ponto:" + x + "," + z) || !plano(world, x, z)) continue;
            if (!m.primeiroKit("regiao:" + i + "," + j)) continue;
            Vila.construir(world, new BlockPos(x, Vila.chao(world, x, z), z), tema);
            p.sendMessage(Text.literal("Uma " + tema.nome + " foi descoberta em X " + x + ", Z " + z + "!"), false);
            return true;
        }
        return false;
    }

    /** Chunks carregados e quase nunca habitados, para não apagar construções suas. */
    private static boolean pronto(ServerWorld world, int x, int z) {
        for (int cx = (x - Vila.RAIO) >> 4; cx <= (x + Vila.RAIO) >> 4; cx++) {
            for (int cz = (z - Vila.RAIO) >> 4; cz <= (z + Vila.RAIO) >> 4; cz++) {
                if (!world.isChunkLoaded(cx, cz) || world.getChunk(cx, cz).getInhabitedTime() > 6000) return false;
            }
        }
        return true;
    }

    /** Aceita morros suaves; recusa água e montanhas. */
    private static boolean plano(ServerWorld world, int x, int z) {
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE, agua = 0;
        for (int a = -40; a <= 40; a += 8) {
            for (int b = -40; b <= 40; b += 8) {
                int y = Vila.chao(world, x + a, z + b);
                min = Math.min(min, y);
                max = Math.max(max, y);
                if (!world.getFluidState(new BlockPos(x + a, y, z + b)).isEmpty()) agua++;
            }
        }
        return max - min <= 14 && agua <= 12;
    }
}
