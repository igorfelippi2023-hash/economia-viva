package br.economiaviva;

import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.*;

/** Áreas demarcadas e pressão de demanda de cada item, salvas no mundo. */
public class Mercado extends PersistentState {
    public record Area(int minX, int minZ, int maxX, int maxZ) {
        boolean contem(BlockPos p) {
            return p.getX() >= minX && p.getX() <= maxX && p.getZ() >= minZ && p.getZ() <= maxZ;
        }
    }

    private final List<Area> areas = new ArrayList<>();
    private final Map<String, Map<String, Double>> pressao = new HashMap<>();

    private static final Codec<Area> AREA = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("minX").forGetter(Area::minX),
            Codec.INT.fieldOf("minZ").forGetter(Area::minZ),
            Codec.INT.fieldOf("maxX").forGetter(Area::maxX),
            Codec.INT.fieldOf("maxZ").forGetter(Area::maxZ)
    ).apply(i, Area::new));

    private static final Codec<Mercado> CODEC = RecordCodecBuilder.create(i -> i.group(
            AREA.listOf().fieldOf("areas").forGetter(m -> m.areas),
            Codec.unboundedMap(Codec.STRING, Codec.unboundedMap(Codec.STRING, Codec.DOUBLE))
                    .fieldOf("pressao").forGetter(m -> m.pressao)
    ).apply(i, Mercado::new));

    private static final PersistentStateType<Mercado> TIPO =
            new PersistentStateType<>("economiaviva", Mercado::new, CODEC, null);

    public Mercado() {}

    private Mercado(List<Area> a, Map<String, Map<String, Double>> p) {
        areas.addAll(a);
        p.forEach((k, v) -> pressao.put(k, new HashMap<>(v)));
    }

    public static Mercado get(ServerWorld world) {
        return world.getPersistentStateManager().getOrCreate(TIPO);
    }

    /** Área demarcada; se não houver, uma grade de 8x8 chunks. */
    public String regiao(BlockPos p) {
        for (Area a : areas) {
            if (a.contem(p)) return "area " + a.minX + "," + a.minZ;
        }
        return "regiao " + Math.floorDiv(p.getX(), 128) + "," + Math.floorDiv(p.getZ(), 128);
    }

    public void criarArea(BlockPos a, BlockPos b) {
        areas.add(0, new Area(Math.min(a.getX(), b.getX()), Math.min(a.getZ(), b.getZ()),
                Math.max(a.getX(), b.getX()), Math.max(a.getZ(), b.getZ())));
        markDirty();
    }

    public boolean removerArea(BlockPos p) {
        boolean removeu = areas.removeIf(a -> a.contem(p));
        if (removeu) markDirty();
        return removeu;
    }

    public double fator(BlockPos p, Item item) {
        double v = pressao.getOrDefault(regiao(p), Map.of())
                .getOrDefault(Registries.ITEM.getId(item).toString(), 0.0);
        return Math.max(0.5, Math.min(2.0, 1 + v * 0.02));
    }

    public void registrar(BlockPos p, Item item, int delta) {
        pressao.computeIfAbsent(regiao(p), k -> new HashMap<>())
                .merge(Registries.ITEM.getId(item).toString(), (double) delta,
                        (x, y) -> Math.max(-25, Math.min(50, x + y)));
        markDirty();
    }

    public Map<String, Double> precos(BlockPos p) {
        return pressao.getOrDefault(regiao(p), Map.of());
    }

    public void zerar(BlockPos p) {
        pressao.remove(regiao(p));
        markDirty();
    }

    public void esfriar() {
        pressao.values().forEach(m -> m.replaceAll((k, v) -> v * 0.9));
        markDirty();
    }
}
