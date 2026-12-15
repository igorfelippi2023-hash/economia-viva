package br.economiaviva;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.server.network.ServerPlayerEntity;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Clique em dois cantos para criar uma área. Agachado remove a área. */
public class DemarcadorItem extends Item {
    private final Map<UUID, BlockPos> cantos = new HashMap<>();

    public DemarcadorItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult useOnBlock(ItemUsageContext ctx) {
        PlayerEntity player = ctx.getPlayer();
        if (player == null || !(ctx.getWorld() instanceof ServerWorld world)) return ActionResult.SUCCESS;
        if (!(player instanceof ServerPlayerEntity sp && Rede.podeDemarcar(sp))) {
            player.sendMessage(Text.literal("Só operadores podem demarcar áreas."), true);
            return ActionResult.FAIL;
        }
        BlockPos pos = ctx.getBlockPos();
        if (player.isSneaking()) {
            boolean ok = Mercado.get(world).removerArea(pos);
            cantos.remove(player.getUuid());
            player.sendMessage(Text.literal(ok ? "Área removida." : "Não há área aqui."), true);
        } else if (!cantos.containsKey(player.getUuid())) {
            cantos.put(player.getUuid(), pos);
            player.sendMessage(Text.literal("Canto 1 marcado. Clique no canto oposto."), true);
        } else {
            Mercado.get(world).criarArea(cantos.remove(player.getUuid()), pos);
            ServerPlayNetworking.send((ServerPlayerEntity) player, new Rede.AbrirNome(pos));
            player.sendMessage(Text.literal("Área criada!"), true);
        }
        return ActionResult.SUCCESS;
    }
}
