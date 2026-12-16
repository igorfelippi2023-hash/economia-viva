package br.economiaviva;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.*;

/** Produção (villager com bancada) e consumo (todo villager), por minuto. */
public final class Producao {
    static String profissao(VillagerEntity v) {
        return v.getVillagerData().profession().getKey().map(k -> k.getValue().getPath()).orElse("none");
    }

    static Map<Item, Double> fluxo(VillagerEntity v) {
        Map<Item, Double> f = new HashMap<>();
        for (Item comida : List.of(Items.WHEAT, Items.CARROT, Items.POTATO, Items.BEETROOT, Items.BREAD)) f.put(comida, -0.5);
        for (Item coisa : List.of(Items.PAPER, Items.COAL, Items.IRON_INGOT, Items.STICK)) f.put(coisa, -0.25);
        switch (profissao(v)) {
            case "farmer" -> {
                for (Item i : List.of(Items.WHEAT, Items.CARROT, Items.POTATO, Items.BEETROOT, Items.BREAD)) f.merge(i, 3.0, Double::sum);
            }
            case "librarian", "cartographer" -> f.merge(Items.PAPER, 2.0, Double::sum);
            case "fletcher" -> f.merge(Items.STICK, 3.0, Double::sum);
            case "toolsmith", "weaponsmith", "armorer" -> {
                f.merge(Items.IRON_INGOT, 1.0, Double::sum);
                f.merge(Items.COAL, 1.0, Double::sum);
            }
            default -> {}
        }
        return f;
    }

    static List<VillagerEntity> villagers(ServerWorld world) {
        return new ArrayList<>(world.getEntitiesByType(EntityType.VILLAGER, v -> v.isAlive()));
    }

    static void tick(ServerWorld world) {
        Mercado m = Mercado.get(world);
        boolean reset = m.novoPeriodo(world.getTimeOfDay() / 48000);
        if (world.getTime() % 1200 == 0) {
            for (VillagerEntity v : villagers(world)) {
                fluxo(v).forEach((item, q) -> m.mudarEstoque(v.getBlockPos(), item, q));
                Vila.Tema.bonus(m.nome(v.getBlockPos()))
                        .forEach(item -> m.mudarEstoque(v.getBlockPos(), item, 0.5));
            }
        }
        if (reset) evento(world, m);
    }

    /** A cada reinício, sorteia uma escassez ou uma boa safra. */
    private static void evento(ServerWorld world, Mercado m) {
        List<Item> itens = List.of(Items.PAPER, Items.WHEAT, Items.CARROT, Items.POTATO, Items.COAL, Items.IRON_INGOT);
        Item item = itens.get(world.getRandom().nextInt(itens.size()));
        boolean safra = world.getRandom().nextBoolean();
        Set<String> feitas = new HashSet<>();
        for (VillagerEntity v : villagers(world)) {
            BlockPos p = v.getBlockPos();
            if (feitas.add(m.nome(p))) m.mudarEstoque(p, item, safra ? 120 : -60);
        }
        Text aviso = Text.literal(safra ? "[Mercado] Fartura de " : "[Mercado] Escassez de ").append(item.getName());
        world.getPlayers().forEach(pl -> pl.sendMessage(aviso, false));
    }
}
