package br.economiaviva;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.item.Items;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;

import java.util.*;

public final class Rede {
    public record Linha(String item, int estoque, int pct, String fluxo) {
        static final PacketCodec<RegistryByteBuf, Linha> CODEC = PacketCodec.tuple(
                PacketCodecs.STRING, Linha::item,
                PacketCodecs.VAR_INT, Linha::estoque,
                PacketCodecs.VAR_INT, Linha::pct,
                PacketCodecs.STRING, Linha::fluxo,
                Linha::new);
    }

    public record Status(String nome, String resumo, List<Linha> linhas) implements CustomPayload {
        public static final Id<Status> ID = new Id<>(EconomiaViva.id("status"));
        static final PacketCodec<RegistryByteBuf, Status> CODEC = PacketCodec.tuple(
                PacketCodecs.STRING, Status::nome,
                PacketCodecs.STRING, Status::resumo,
                Linha.CODEC.collect(PacketCodecs.toList()), Status::linhas,
                Status::new);
        public Id<Status> getId() { return ID; }
    }

    public record Pedir() implements CustomPayload {
        public static final Id<Pedir> ID = new Id<>(EconomiaViva.id("pedir"));
        static final PacketCodec<RegistryByteBuf, Pedir> CODEC = PacketCodec.unit(new Pedir());
        public Id<Pedir> getId() { return ID; }
    }

    public record AbrirNome(BlockPos pos) implements CustomPayload {
        public static final Id<AbrirNome> ID = new Id<>(EconomiaViva.id("abrir_nome"));
        static final PacketCodec<RegistryByteBuf, AbrirNome> CODEC = PacketCodec.tuple(
                BlockPos.PACKET_CODEC, AbrirNome::pos, AbrirNome::new);
        public Id<AbrirNome> getId() { return ID; }
    }

    public record Nome(BlockPos pos, String nome) implements CustomPayload {
        public static final Id<Nome> ID = new Id<>(EconomiaViva.id("nome"));
        static final PacketCodec<RegistryByteBuf, Nome> CODEC = PacketCodec.tuple(
                BlockPos.PACKET_CODEC, Nome::pos,
                PacketCodecs.STRING, Nome::nome,
                Nome::new);
        public Id<Nome> getId() { return ID; }
    }

    public record Opcao(String item, String texto, String botaoA, String acaoA, String botaoB, String acaoB) {
        static final PacketCodec<RegistryByteBuf, Opcao> CODEC = PacketCodec.tuple(
                PacketCodecs.STRING, Opcao::item, PacketCodecs.STRING, Opcao::texto,
                PacketCodecs.STRING, Opcao::botaoA, PacketCodecs.STRING, Opcao::acaoA,
                PacketCodecs.STRING, Opcao::botaoB, PacketCodecs.STRING, Opcao::acaoB, Opcao::new);
    }

    public record Tela(String titulo, String sub, List<Opcao> linhas) implements CustomPayload {
        public static final Id<Tela> ID = new Id<>(EconomiaViva.id("tela"));
        static final PacketCodec<RegistryByteBuf, Tela> CODEC = PacketCodec.tuple(
                PacketCodecs.STRING, Tela::titulo, PacketCodecs.STRING, Tela::sub,
                Opcao.CODEC.collect(PacketCodecs.toList()), Tela::linhas, Tela::new);
        public Id<Tela> getId() { return ID; }
    }

    public record Acao(String acao) implements CustomPayload {
        public static final Id<Acao> ID = new Id<>(EconomiaViva.id("acao"));
        static final PacketCodec<RegistryByteBuf, Acao> CODEC = PacketCodec.tuple(
                PacketCodecs.STRING, Acao::acao, Acao::new);
        public Id<Acao> getId() { return ID; }
    }

    public record Prod(String item, int estoque, int precoC, int precoV, int totalC, int totalV) {
        static final PacketCodec<RegistryByteBuf, Prod> CODEC = PacketCodec.tuple(
                PacketCodecs.STRING, Prod::item, PacketCodecs.VAR_INT, Prod::estoque,
                PacketCodecs.VAR_INT, Prod::precoC, PacketCodecs.VAR_INT, Prod::precoV,
                PacketCodecs.VAR_INT, Prod::totalC, PacketCodecs.VAR_INT, Prod::totalV, Prod::new);
    }

    /** villager vazio = só consulta (celular). */
    public record Troca(String titulo, String rodape, int qtd, String villager, List<Prod> produtos)
            implements CustomPayload {
        public static final Id<Troca> ID = new Id<>(EconomiaViva.id("troca"));
        static final PacketCodec<RegistryByteBuf, Troca> CODEC = PacketCodec.tuple(
                PacketCodecs.STRING, Troca::titulo, PacketCodecs.STRING, Troca::rodape,
                PacketCodecs.VAR_INT, Troca::qtd, PacketCodecs.STRING, Troca::villager,
                Prod.CODEC.collect(PacketCodecs.toList()), Troca::produtos, Troca::new);
        public Id<Troca> getId() { return ID; }
    }

    /** Linhas: T|vila, J|x|z, P|item|preço|estoque|histórico, V|nome|x|z, A|uuid|nome. */
    public record Celular(List<String> dados) implements CustomPayload {
        public static final Id<Celular> ID = new Id<>(EconomiaViva.id("celular"));
        static final PacketCodec<RegistryByteBuf, Celular> CODEC = PacketCodec.tuple(
                PacketCodecs.STRING.collect(PacketCodecs.toList()), Celular::dados, Celular::new);
        public Id<Celular> getId() { return ID; }
    }

    static final List<net.minecraft.item.Item> COTADOS = List.of(Items.BREAD, Items.WHEAT, Items.CARROT,
            Items.POTATO, Items.PAPER, Items.COAL, Items.IRON_INGOT, Items.OAK_LOG, Items.COD);

    static void enviarCelular(ServerPlayerEntity p) {
        ServerWorld w = (ServerWorld) p.getWorld();
        Mercado m = Mercado.get(w);
        BlockPos pos = p.getBlockPos();
        List<String> d = new ArrayList<>();
        d.add("T|" + m.nome(pos));
        d.add("J|" + pos.getX() + "|" + pos.getZ());
        for (var item : COTADOS) {
            String id = Registries.ITEM.getId(item).toString();
            d.add("P|" + id + "|" + Loja.unitario(Loja.precoBase(id), m.bruto(pos, id)) + "|" + m.estoque(pos, id)
                    + "|" + m.historico(pos, id));
        }
        m.vilas().forEach((nome, c) -> d.add("V|" + nome + "|" + c.getX() + "|" + c.getZ()));
        for (var v : Producao.villagers(w)) {
            if (v.squaredDistanceTo(p) > 128 * 128 || Loja.bens(Producao.profissao(v)).isEmpty()) continue;
            String nome = v.getCustomName() != null ? v.getCustomName().getString() : "Aldeão";
            d.add("A|" + v.getUuidAsString() + "|" + nome + " - " + Loja.emPortugues(Producao.profissao(v)));
        }
        ServerPlayNetworking.send(p, new Celular(d));
    }

    static boolean podeDemarcar(ServerPlayerEntity p) {
        return p.hasPermissionLevel(2) || ((ServerWorld) p.getWorld()).getServer().isSingleplayer();
    }

    static void enviarStatus(ServerPlayerEntity p, BlockPos pos) {
        Mercado m = Mercado.get((ServerWorld) p.getWorld());
        Set<String> itens = new TreeSet<>(m.itens(pos));
        for (var item : List.of(Items.PAPER, Items.WHEAT, Items.CARROT, Items.POTATO,
                Items.COAL, Items.IRON_INGOT, Items.STICK, Items.BEETROOT, Items.BREAD)) {
            itens.add(Registries.ITEM.getId(item).toString());
        }
        ServerWorld world = (ServerWorld) p.getWorld();
        int total = 0, trabalhando = 0;
        Map<String, Double> fluxos = new HashMap<>();
        for (var v : Producao.villagers(world)) {
            if (!m.nome(v.getBlockPos()).equals(m.nome(pos))) continue;
            total++;
            String prof = Producao.profissao(v);
            if (!prof.equals("none") && !prof.equals("nitwit")) trabalhando++;
            Producao.fluxo(v).forEach((i, q) -> fluxos.merge(Registries.ITEM.getId(i).toString(), q, Double::sum));
        }
        List<Linha> linhas = new ArrayList<>();
        for (String item : itens) {
            linhas.add(new Linha(item, m.estoque(pos, item), Loja.unitario(Loja.precoBase(item), m.bruto(pos, item)),
                    String.format("%+.1f", fluxos.getOrDefault(item, 0.0))));
        }
        ServerPlayNetworking.send(p, new Status(m.nome(pos), "Nível " + Oficios.nivel(m, m.vila(pos)) + "  Villagers: " + total + "  Com bancada: " + trabalhando, linhas));
    }

    static void registrar() {
        PayloadTypeRegistry.playS2C().register(Status.ID, Status.CODEC);
        PayloadTypeRegistry.playS2C().register(AbrirNome.ID, AbrirNome.CODEC);
        PayloadTypeRegistry.playC2S().register(Pedir.ID, Pedir.CODEC);
        PayloadTypeRegistry.playC2S().register(Nome.ID, Nome.CODEC);
        PayloadTypeRegistry.playS2C().register(Tela.ID, Tela.CODEC);
        PayloadTypeRegistry.playS2C().register(Troca.ID, Troca.CODEC);
        PayloadTypeRegistry.playS2C().register(Celular.ID, Celular.CODEC);
        PayloadTypeRegistry.playC2S().register(Acao.ID, Acao.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Acao.ID, (payload, ctx) -> Loja.acao(ctx.player(), payload.acao()));
        ServerPlayNetworking.registerGlobalReceiver(Pedir.ID,
                (payload, ctx) -> enviarStatus(ctx.player(), ctx.player().getBlockPos()));
        ServerPlayNetworking.registerGlobalReceiver(Nome.ID, (payload, ctx) -> {
            if (!podeDemarcar(ctx.player())) return;
            String nome = payload.nome().strip();
            if (nome.length() > 32) nome = nome.substring(0, 32);
            Mercado.get((ServerWorld) ctx.player().getWorld()).nomear(payload.pos(), nome);
        });
    }
}
