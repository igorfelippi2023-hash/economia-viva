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
            Codec.STRING.listOf().optionalFieldOf("kits", List.of()).forGetter(m -> m.kits),
            Codec.LONG.optionalFieldOf("periodo", -1L).forGetter(m -> m.periodo),
            Codec.unboundedMap(Codec.STRING, Codec.LONG)
                    .optionalFieldOf("vistos", Map.of()).forGetter(m -> m.vistos),
            Codec.unboundedMap(Codec.STRING, Codec.INT)
                    .optionalFieldOf("carteiras", Map.of()).forGetter(m -> m.carteiras),
            Codec.unboundedMap(Codec.STRING, Codec.STRING)
                    .optionalFieldOf("casas", Map.of()).forGetter(m -> m.casas),
            Codec.unboundedMap(Codec.STRING, Codec.STRING)
                    .optionalFieldOf("lojas", Map.of()).forGetter(m -> m.lojas),
            Codec.unboundedMap(Codec.STRING, Codec.STRING)
                    .optionalFieldOf("historico", Map.of()).forGetter(m -> m.historico)
    ).apply(i, Mercado::new));

    private static final PersistentStateType<Mercado> TIPO =
            new PersistentStateType<>("economiaviva", Mercado::new, CODEC, null);

    private final List<Area> areas = new ArrayList<>();
    private final Map<String, Map<String, Double>> desvio = new HashMap<>();
    private final Map<String, Long> travas = new HashMap<>();
    private final List<String> kits = new ArrayList<>();

    private long periodo = -1;
    private final Map<String, Long> vistos = new HashMap<>();

    private final Map<String, Integer> carteiras = new HashMap<>();

    /** casas à venda e lojas de jogadores, indexadas pela posição. */
    final Map<String, String> casas = new HashMap<>();
    final Map<String, String> lojas = new HashMap<>();

    private final Map<String, String> historico = new HashMap<>();

    public Mercado() {}

    /** Guarda os últimos 20 preços de um item na vila. */
    public void anotar(BlockPos p, String item, int preco) {
        List<String> h = new ArrayList<>(List.of(historico(p, item).split(",")));
        h.removeIf(String::isEmpty);
        h.add(String.valueOf(preco));
        while (h.size() > 20) h.remove(0);
        historico.put(chave(p) + "|" + item, String.join(",", h));
        markDirty();
    }

    public String historico(BlockPos p, String item) {
        return historico.getOrDefault(chave(p) + "|" + item, "");
    }

    /** Vilas já criadas: nome e centro. */
    public Map<String, BlockPos> vilas() {
        Map<String, BlockPos> v = new LinkedHashMap<>();
        for (Area a : areas) {
            if (a.nome.startsWith("Vila")) v.put(a.nome, new BlockPos((a.minX + a.maxX) / 2, 64, (a.minZ + a.maxZ) / 2));
        }
        return v;
    }

    public int saldo(String dono, int inicial) {
        return carteiras.getOrDefault(dono, inicial);
    }

    public void pagar(String dono, int inicial, int valor) {
        carteiras.put(dono, saldo(dono, inicial) + valor);
        markDirty();
    }

    /** Identifica a vila (moeda própria) em que a posição está. */
    public String vila(BlockPos p) {
        return chave(p);
    }

    private Mercado(List<Area> a, Map<String, Map<String, Double>> d, Map<String, Long> t, List<String> k, long per, Map<String, Long> vis, Map<String, Integer> cart, Map<String, String> cas, Map<String, String> loj, Map<String, String> his) {
        historico.putAll(his);
        casas.putAll(cas);
        lojas.putAll(loj);
        carteiras.putAll(cart);
        periodo = per;
        vistos.putAll(vis);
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
        return Math.max(5, Math.min(400, bruto(p, item)));
    }

    public int bruto(BlockPos p, String item) {
        double v = NORMAL + desvio.getOrDefault(chave(p), Map.of()).getOrDefault(item, 0.0)
                + Vila.Tema.ajuste(nome(p), item);
        return (int) Math.round(v);
    }

    /** Muito estoque barateia, pouco estoque encarece. */
    public double fator(BlockPos p, String item) {
        return Math.max(0.25, Math.min(4.0, (double) NORMAL / Math.max(1, estoque(p, item))));
    }

    public double fator(BlockPos p, Item item) {
        return fator(p, Registries.ITEM.getId(item).toString());
    }

    public void mudarEstoque(BlockPos p, Item item, double quantidade) {
        desvio.computeIfAbsent(chave(p), k -> new HashMap<>())
                .merge(Registries.ITEM.getId(item).toString(), quantidade, Double::sum);
        desvio.get(chave(p)).computeIfPresent(Registries.ITEM.getId(item).toString(),
                (k, v) -> Math.max(-400, Math.min(900, v)));
        markDirty();
    }

    /** Verdadeiro uma vez a cada 2 dias de jogo: estoques e travas voltam ao normal. */
    public boolean novoPeriodo(long atual) {
        if (periodo == atual) return false;
        boolean primeiro = periodo < 0;
        periodo = atual;
        if (!primeiro) {
            desvio.clear();
            travas.clear();
        }
        markDirty();
        return !primeiro;
    }

    /** Verdadeiro se este villager ainda não repôs as ofertas neste período. */
    public boolean repor(String villager) {
        Long antes = vistos.put(villager, periodo);
        markDirty();
        return antes != null && antes != periodo;
    }

    public void travar(String chave, long ate) {
        travas.put(chave, ate);
        markDirty();
    }

    public boolean travado(String chave, long agora) {
        return travas.getOrDefault(chave, 0L) > agora;
    }

    public boolean temKit(String id) {
        return kits.contains(id);
    }

    public boolean primeiroKit(String id) {
        if (kits.contains(id)) return false;
        kits.add(id);
        markDirty();
        return true;
    }

    public void zerar(BlockPos p) {
        desvio.remove(chave(p));
        markDirty();
    }
}
