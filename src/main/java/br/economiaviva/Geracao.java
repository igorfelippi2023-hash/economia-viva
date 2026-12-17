package br.economiaviva;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/** Faz vilas surgirem sozinhas em terreno pouco visitado. */
public final class Geracao {
    private static final int REGIAO = 512;

    static void tick(ServerWorld world) {
        if (world.getRegistryKey() != World.OVERWORLD || world.getTime() % 100 != 0) return;
        for (ServerPlayerEntity p : world.getPlayers()) {
            if (inicial(world, p)) return;
            int ri = Math.floorDiv(p.getBlockX(), REGIAO), rj = Math.floorDiv(p.getBlockZ(), REGIAO);
            for (int i = ri - 1; i <= ri + 1; i++) {
                for (int j = rj - 1; j <= rj + 1; j++) {
                    if (tentar(world, p, i, j)) return;
                }
            }
        }
    }

    /** Duas vilas de temas diferentes perto do ponto inicial do mundo. */
    private static BlockPos ponto(ServerWorld w, int k) {
        BlockPos s = w.getSpawnPos();
        return k == 0 ? s.add(200, 0, 40) : s.add(-340, 0, -360);
    }

    private static Vila.Tema tema(ServerWorld w, int k) {
        return Vila.Tema.values()[Math.floorMod((int) w.getSeed() + k * 2, 5)];
    }

    static Map<String, BlockPos> iniciaisPendentes(ServerWorld w) {
        Map<String, BlockPos> m = new LinkedHashMap<>();
        for (int k = 0; k < 2; k++) {
            if (!Mercado.get(w).temKit("inicial:" + k)) m.put(tema(w, k).nome + " (ainda não visitada)", ponto(w, k));
        }
        return m;
    }

    private static boolean inicial(ServerWorld world, ServerPlayerEntity p) {
        Mercado m = Mercado.get(world);
        for (int k = 0; k < 2; k++) {
            BlockPos c = ponto(world, k);
            double dx = p.getX() - c.getX(), dz = p.getZ() - c.getZ();
            if (m.temKit("inicial:" + k) || dx * dx + dz * dz > 110 * 110 || !carregado(world, c)) continue;
            m.primeiroKit("inicial:" + k);
            Vila.construir(world, c.withY(Vila.chao(world, c.getX(), c.getZ())), tema(world, k));
            p.sendMessage(Text.literal("Você chegou à " + tema(world, k).nome + "!"), false);
            return true;
        }
        return false;
    }

    private static boolean carregado(ServerWorld w, BlockPos c) {
        for (int x = (c.getX() - Vila.RAIO) >> 4; x <= (c.getX() + Vila.RAIO) >> 4; x++) {
            for (int z = (c.getZ() - Vila.RAIO) >> 4; z <= (c.getZ() + Vila.RAIO) >> 4; z++) {
                if (!w.isChunkLoaded(x, z)) return false;
            }
        }
        return true;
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
