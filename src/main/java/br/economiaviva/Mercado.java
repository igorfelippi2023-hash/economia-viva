package br.economiaviva;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateType;

import java.util.*;

/** Áreas, estoque de cada região, travas de troca e jogadores que já ganharam o demarcador. */
public class Mercado extends PersistentState {
    public static final int NORMAL = 100;

    public record Area(int minX, int minZ, int maxX, int maxZ, String nome) {
        boolean contem(BlockPos p) {
            return p.getX() >= minX && p.getX() <= maxX && p.getZ() >= minZ && p.getZ() <= maxZ;
        }
    }

    private static final Codec<Area> AREA = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("minX").forGetter(Area::minX),
            Codec.INT.fieldOf("minZ").forGetter(Area::minZ),
            Codec.INT.fieldOf("maxX").forGetter(Area::maxX),
            Codec.INT.fieldOf("maxZ").forGetter(Area::maxZ),
            Codec.STRING.optionalFieldOf("nome", "").forGetter(Area::nome)
    ).apply(i, Area::new));

    private static final Codec<Mercado> CODEC = RecordCodecBuilder.create(i -> i.group(
            AREA.listOf().optionalFieldOf("areas", List.of()).forGetter(m -> m.areas),
            Codec.unboundedMap(Codec.STRING, Codec.unboundedMap(Codec.STRING, Codec.DOUBLE))
                    .optionalFieldOf("desvio", Map.of()).forGetter(m -> m.desvio),
            Codec.unboundedMap(Codec.STRING, Codec.LONG)
                    .optionalFieldOf("travas", Map.of()).forGetter(m -> m.travas),
            Codec.STRING.listOf().optionalFieldOf("kits", List.of()).forGetter(m -> m.kits)
    ).apply(i, Mercado::new));

    private static final PersistentStateType<Mercado> TIPO =
            new PersistentStateType<>("economiaviva", Mercado::new, CODEC, null);

    private final List<Area> areas = new ArrayList<>();
    private final Map<String, Map<String, Double>> desvio = new HashMap<>();
    private final Map<String, Long> travas = new HashMap<>();
    private final List<String> kits = new ArrayList<>();

    public Mercado() {}

    private Mercado(List<Area> a, Map<String, Map<String, Double>> d, Map<String, Long> t, List<String> k) {
        areas.addAll(a);
        d.forEach((r, v) -> desvio.put(r, new HashMap<>(v)));
        travas.putAll(t);
        kits.addAll(k);
    }

    public static Mercado get(ServerWorld world) {
        return world.getPersistentStateManager().getOrCreate(TIPO);
    }

    private Area area(BlockPos p) {
        for (Area a : areas) if (a.contem(p)) return a;
        return null;
    }

    private String chave(BlockPos p) {
        Area a = area(p);
        if (a != null) return "area " + a.minX + "," + a.minZ;
        return "regiao " + Math.floorDiv(p.getX(), 128) + "," + Math.floorDiv(p.getZ(), 128);
    }

    public String nome(BlockPos p) {
        Area a = area(p);
        return a != null && !a.nome.isEmpty() ? a.nome : chave(p);
    }

    public void criarArea(BlockPos a, BlockPos b) {
        areas.add(0, new Area(Math.min(a.getX(), b.getX()), Math.min(a.getZ(), b.getZ()),
                Math.max(a.getX(), b.getX()), Math.max(a.getZ(), b.getZ()), ""));
        markDirty();
    }

    public void nomear(BlockPos p, String nome) {
        Area a = area(p);
        if (a == null) return;
        areas.set(areas.indexOf(a), new Area(a.minX, a.minZ, a.maxX, a.maxZ, nome));
        markDirty();
    }

    public boolean removerArea(BlockPos p) {
        boolean removeu = areas.removeIf(a -> a.contem(p));
        if (removeu) markDirty();
        return removeu;
    }

    public Set<String> itens(BlockPos p) {
        return desvio.getOrDefault(chave(p), Map.of()).keySet();
    }

    public int estoque(BlockPos p, String item) {
        return (int) Math.round(NORMAL + desvio.getOrDefault(chave(p), Map.of()).getOrDefault(item, 0.0));
    }

    /** Muito estoque barateia, pouco estoque encarece. */
    public double fator(BlockPos p, String item) {
        return Math.max(0.5, Math.min(2.0, 1 + (NORMAL - estoque(p, item)) * 0.0025));
    }

    public double fator(BlockPos p, Item item) {
        return fator(p, Registries.ITEM.getId(item).toString());
    }

    public void mudarEstoque(BlockPos p, Item item, int quantidade) {
        desvio.computeIfAbsent(chave(p), k -> new HashMap<>())
                .merge(Registries.ITEM.getId(item).toString(), (double) quantidade, Double::sum);
        desvio.get(chave(p)).computeIfPresent(Registries.ITEM.getId(item).toString(),
                (k, v) -> Math.max(-NORMAL, Math.min(900, v)));
        markDirty();
    }

    public void travar(String chave, long ate) {
        travas.put(chave, ate);
        markDirty();
    }

    public boolean travado(String chave, long agora) {
        return travas.getOrDefault(chave, 0L) > agora;
    }

    public boolean primeiroKit(UUID id) {
        if (kits.contains(id.toString())) return false;
        kits.add(id.toString());
        markDirty();
        return true;
    }

    public void zerar(BlockPos p) {
        desvio.remove(chave(p));
        markDirty();
    }

    /** Chamado a cada minuto: o estoque volta 5% em direção ao normal. */
    public void esfriar(long agora) {
        desvio.values().forEach(m -> {
            m.replaceAll((k, v) -> v * 0.95);
            m.values().removeIf(v -> Math.abs(v) < 0.5);
        });
        travas.values().removeIf(t -> t <= agora);
        markDirty();
    }
}
