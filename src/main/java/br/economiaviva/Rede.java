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
    public record Linha(String item, int estoque, int pct) {
        static final PacketCodec<RegistryByteBuf, Linha> CODEC = PacketCodec.tuple(
                PacketCodecs.STRING, Linha::item,
                PacketCodecs.VAR_INT, Linha::estoque,
                PacketCodecs.VAR_INT, Linha::pct,
                Linha::new);
    }

    public record Status(String nome, List<Linha> linhas) implements CustomPayload {
        public static final Id<Status> ID = new Id<>(EconomiaViva.id("status"));
        static final PacketCodec<RegistryByteBuf, Status> CODEC = PacketCodec.tuple(
                PacketCodecs.STRING, Status::nome,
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

    static boolean podeDemarcar(ServerPlayerEntity p) {
        return p.hasPermissionLevel(2) || ((ServerWorld) p.getWorld()).getServer().isSingleplayer();
    }

    static void enviarStatus(ServerPlayerEntity p, BlockPos pos) {
        Mercado m = Mercado.get((ServerWorld) p.getWorld());
        Set<String> itens = new TreeSet<>(m.itens(pos));
        for (var item : List.of(Items.PAPER, Items.WHEAT, Items.CARROT, Items.POTATO,
                Items.COAL, Items.IRON_INGOT, Items.STICK)) {
            itens.add(Registries.ITEM.getId(item).toString());
        }
        List<Linha> linhas = new ArrayList<>();
        for (String item : itens) {
            linhas.add(new Linha(item, m.estoque(pos, item), (int) Math.round((m.fator(pos, item) - 1) * 100)));
        }
        ServerPlayNetworking.send(p, new Status(m.nome(pos), linhas));
    }

    static void registrar() {
        PayloadTypeRegistry.playS2C().register(Status.ID, Status.CODEC);
        PayloadTypeRegistry.playS2C().register(AbrirNome.ID, AbrirNome.CODEC);
        PayloadTypeRegistry.playC2S().register(Pedir.ID, Pedir.CODEC);
        PayloadTypeRegistry.playC2S().register(Nome.ID, Nome.CODEC);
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
