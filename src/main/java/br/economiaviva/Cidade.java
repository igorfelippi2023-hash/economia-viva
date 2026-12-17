package br.economiaviva;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.ai.brain.WalkTarget;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.*;

/** Loja do jogador, imobiliária, crescimento e /locate vila. */
public final class Cidade {
    static final int PRECO_CASA = 200, VENDA_CASA = 300;
    static Block balcao, terreno;
    private static final Set<String> atendidos = new HashSet<>();
    private static long diaAtendido = -1;

    static String texto(BlockPos p) {
        return p.getX() + "," + p.getY() + "," + p.getZ();
    }

    private static BlockPos ler(String s) {
        String[] a = s.split(",");
        return new BlockPos(Integer.parseInt(a[0]), Integer.parseInt(a[1]), Integer.parseInt(a[2]));
    }

    static void registrar() {
        balcao = bloco("balcao", true);
        terreno = bloco("terreno", false);
        ServerTickEvents.END_WORLD_TICK.register(Cidade::tick);
        CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> dispatcher.register(
                CommandManager.literal("locate").then(CommandManager.literal("vila")
                        .executes(c -> localizar(c.getSource(), ""))
                        .then(CommandManager.argument("tema", StringArgumentType.word())
                                .executes(c -> localizar(c.getSource(), StringArgumentType.getString(c, "tema")))))));
    }

    private static Block bloco(String nome, boolean loja) {
        Identifier id = EconomiaViva.id(nome);
        Block b = Registry.register(Registries.BLOCK, id, new Especial(AbstractBlock.Settings.create().strength(2.0f)
                .registryKey(RegistryKey.of(RegistryKeys.BLOCK, id)), loja));
        Item item = Registry.register(Registries.ITEM, id, new BlockItem(b, new Item.Settings()
                .registryKey(RegistryKey.of(RegistryKeys.ITEM, id)).useBlockPrefixedTranslationKey()));
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(g -> g.add(item));
        return b;
    }

    private static class Especial extends Block {
        private final boolean loja;

        Especial(Settings settings, boolean loja) {
            super(settings);
            this.loja = loja;
        }

        @Override
        protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
            if (!(world instanceof ServerWorld sw) || !(player instanceof ServerPlayerEntity p)) return ActionResult.SUCCESS;
            if (loja) abrirLoja(p, pos);
            else comprarTerreno(sw, p, pos);
            return ActionResult.SUCCESS;
        }
    }

    private static void aviso(ServerPlayerEntity p, String s) {
        p.sendMessage(Text.literal(s), false);
    }

    private static void comprarTerreno(ServerWorld w, ServerPlayerEntity p, BlockPos pos) {
        Mercado m = Mercado.get(w);
        String nome = m.nome(pos), conta = "p|" + p.getUuidAsString() + "|" + m.vila(pos);
        Vila.Tema tema = Arrays.stream(Vila.Tema.values()).filter(t -> nome.startsWith(t.nome)).findFirst().orElse(null);
        if (tema == null) aviso(p, "Este terreno só funciona dentro de uma vila.");
        else if (m.saldo(conta, 0) < PRECO_CASA) aviso(p, "A casa custa " + PRECO_CASA + " " + tema.moeda + ".");
        else {
            m.pagar(conta, 0, -PRECO_CASA);
            Vila.casaAVenda(w, pos, p.getHorizontalFacing().getOpposite(), tema, p.getUuidAsString());
            aviso(p, "Casa pronta! Você recebe " + VENDA_CASA + " quando um morador comprar.");
        }
    }

    /** Loja salva como "dono;item;quantidade;preço". */
    private static String[] loja(Mercado m, String chave) {
        return m.lojas.getOrDefault(chave, ";;0;4").split(";", -1);
    }

    private static void abrirLoja(ServerPlayerEntity p, BlockPos pos) {
        String[] l = loja(Mercado.get((ServerWorld) p.getWorld()), texto(pos));
        String acao = "loja|" + texto(pos) + "|";
        ServerPlayNetworking.send(p, new Rede.Tela("Minha loja", "Aldeões compram se o preço for justo", List.of(
                new Rede.Opcao(l[1], (l[1].isEmpty() ? "Loja vazia - " : l[2] + " un. - ") + "preço " + l[3],
                        "-1", acao + "menos", "+1", acao + "mais"),
                new Rede.Opcao("", "Itens da sua mão", "Colocar", acao + "por", "Retirar", acao + "tirar"))));
    }

    static void acaoLoja(ServerPlayerEntity p, String chave, String o) {
        BlockPos pos = ler(chave);
        ServerWorld w = (ServerWorld) p.getWorld();
        if (p.squaredDistanceTo(pos.toCenterPos()) > 64 || !w.getBlockState(pos).isOf(balcao)) return;
        Mercado m = Mercado.get(w);
        String[] l = loja(m, chave);
        if (!l[0].isEmpty() && !l[0].equals(p.getUuidAsString())) {
            aviso(p, "Esta loja é de outro jogador.");
            return;
        }
        int qtd = Integer.parseInt(l[2]), preco = Integer.parseInt(l[3]);
        ItemStack mao = p.getMainHandStack();
        if (o.equals("mais")) preco = Math.min(999, preco + 1);
        if (o.equals("menos")) preco = Math.max(1, preco - 1);
        if (o.equals("por")) {
            String id = Registries.ITEM.getId(mao.getItem()).toString();
            if (mao.isEmpty()) aviso(p, "Segure o item que quer vender.");
            else if (qtd > 0 && !id.equals(l[1])) aviso(p, "Retire o outro item primeiro.");
            else if (!mao.getComponentChanges().isEmpty()) aviso(p, "Itens encantados, usados ou renomeados não podem.");
            else {
                l[0] = p.getUuidAsString();
                Vila.escrever(w, pos.south(), "Loja de", p.getName().getString(), "");
                l[1] = id;
                qtd += mao.getCount();
                mao.setCount(0);
            }
        }
        if (o.equals("tirar") && qtd > 0) {
            Item item = Registries.ITEM.get(Identifier.of(l[1]));
            int n = Math.min(qtd, item.getMaxCount());
            p.getInventory().offerOrDrop(new ItemStack(item, n));
            qtd -= n;
        }
        if (qtd == 0) l[1] = "";
        m.lojas.put(chave, l[0] + ";" + l[1] + ";" + qtd + ";" + preco);
        m.markDirty();
        abrirLoja(p, pos);
    }

    private static void tick(ServerWorld w) {
        if (w.getTime() % 20 != 0) return;
        Mercado m = Mercado.get(w);
        m.lojas.keySet().forEach(chave -> vitrine(w, m, chave));
        long dia = w.getTimeOfDay() / 24000, hora = w.getTimeOfDay() % 24000;
        if (dia != diaAtendido) {
            diaAtendido = dia;
            atendidos.clear();
        }
        // Do fim da manhã até a tarde, até 3 aldeões visitam cada loja
        if (hora >= 2000 && hora < 11000) {
            for (String chave : new ArrayList<>(m.lojas.keySet())) visitar(w, m, chave);
        }
        // Uma vez por dia, casas à venda podem ganhar morador se houver comida
        if (w.getTime() % 1200 == 0) mudancas(w, m, dia);
    }

    /** Mostra o item à venda flutuando sobre o balcão. */
    private static void vitrine(ServerWorld w, Mercado m, String chave) {
        BlockPos pos = ler(chave);
        if (!w.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) return;
        String[] l = loja(m, chave);
        boolean mostrar = !l[1].isEmpty() && w.getBlockState(pos).isOf(balcao);
        var atuais = w.getEntitiesByType(EntityType.ITEM, e -> e.getCommandTags().contains("ev_vitrine")
                && e.squaredDistanceTo(pos.toCenterPos()) < 4);
        for (ItemEntity e : atuais) {
            if (mostrar && Registries.ITEM.getId(e.getStack().getItem()).toString().equals(l[1])) return;
            e.discard();
        }
        if (!mostrar) return;
        ItemEntity e = new ItemEntity(w, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5,
                new ItemStack(Registries.ITEM.get(Identifier.of(l[1]))), 0, 0, 0);
        e.setNoGravity(true);
        e.setPickupDelayInfinite();
        e.setNeverDespawn();
        e.addCommandTag("ev_vitrine");
        w.spawnEntity(e);
    }

    private static void visitar(ServerWorld w, Mercado m, String chave) {
        BlockPos pos = ler(chave);
        String[] l = loja(m, chave);
        int qtd = Integer.parseInt(l[2]), preco = Integer.parseInt(l[3]);
        if (qtd < 1 || !w.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4) || !w.getBlockState(pos).isOf(balcao)) return;
        if (preco > 1.5 * Loja.unitario(Loja.precoBase(l[1]), m.bruto(pos, l[1]))) return;
        long feitos = atendidos.stream().filter(s -> s.startsWith(chave + "|")).count();
        if (feitos >= 3) return;
        VillagerEntity v = Producao.villagers(w).stream()
                .filter(e -> e.squaredDistanceTo(pos.toCenterPos()) < 64 * 64 && !Loja.banqueiro(e))
                .filter(e -> !atendidos.contains(chave + "|" + e.getUuidAsString()))
                .min(Comparator.comparingDouble(e -> e.squaredDistanceTo(pos.toCenterPos()))).orElse(null);
        if (v == null) return;
        if (v.squaredDistanceTo(pos.toCenterPos()) > 9) {
            v.getBrain().remember(MemoryModuleType.WALK_TARGET, new WalkTarget(pos, 0.6f, 2));
            return;
        }
        atendidos.add(chave + "|" + v.getUuidAsString());
        String carteira = "v|" + v.getUuidAsString();
        int n = Math.min(Math.min(qtd, 4), m.saldo(carteira, 500) / preco);
        if (n < 1) {
            Falas.dizer(v, Text.literal("Estou sem dinheiro..."), Falas.Som.NAO);
            return;
        }
        Falas.dizer(v, Text.literal("Ótimo preço, vou levar!"), Falas.Som.SIM);
        m.pagar(carteira, 500, -n * preco);
        m.pagar("p|" + l[0] + "|" + m.vila(pos), 0, n * preco);
        m.mudarEstoque(pos, Registries.ITEM.get(Identifier.of(l[1])), n);
        m.lojas.put(chave, l[0] + ";" + (qtd == n ? "" : l[1]) + ";" + (qtd - n) + ";" + preco);
    }

    private static void mudancas(ServerWorld w, Mercado m, long dia) {
        for (String chave : new ArrayList<>(m.casas.keySet())) {
            BlockPos casa = ler(chave);
            if (!w.isChunkLoaded(casa.getX() >> 4, casa.getZ() >> 4)) continue;
            int comida = m.estoque(casa, "minecraft:bread") + m.estoque(casa, "minecraft:wheat");
            // no máximo um morador novo por vila por dia
            if (comida < 100 || !m.primeiroKit("cresceu:" + m.vila(casa) + ":" + dia)) continue;
            String[] c = m.casas.remove(chave).split(";");
            String nome = Vila.mudanca(w, casa, ler(c[1]), ler(c[2]));
            m.pagar("p|" + c[0] + "|" + m.vila(casa), 0, VENDA_CASA);
            m.markDirty();
            w.getPlayers().forEach(p -> aviso(p, nome + " mudou para a " + m.nome(casa) + "!"));
        }
    }

    private static int localizar(ServerCommandSource fonte, String tema) {
        BlockPos aqui = BlockPos.ofFloored(fonte.getPosition());
        ServerWorld mundo = fonte.getServer().getOverworld();
        Map<String, BlockPos> todas = new LinkedHashMap<>(Mercado.get(mundo).vilas());
        todas.putAll(Geracao.iniciaisPendentes(mundo));
        var achada = todas.entrySet().stream()
                .filter(e -> e.getKey().toLowerCase(Locale.ROOT).contains(tema.toLowerCase(Locale.ROOT)))
                .min(Comparator.comparingDouble(e -> e.getValue().getSquaredDistance(aqui.withY(64))));
        if (achada.isEmpty()) {
            fonte.sendFeedback(() -> Text.literal("Nenhuma vila descoberta ainda."), false);
            return 0;
        }
        BlockPos p = achada.get().getValue();
        int dist = (int) Math.sqrt(p.getSquaredDistance(aqui.withY(64)));
        fonte.sendFeedback(() -> Text.literal(achada.get().getKey() + " em X " + p.getX() + ", Z " + p.getZ()
                + " (" + dist + " blocos)"), false);
        return 1;
    }
}
