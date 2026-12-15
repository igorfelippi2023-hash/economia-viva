package br.economiaviva;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Clique: mostra os preços. Agachado (operador): zera o mercado da região. */
public class MercadoBlock extends Block {
    public MercadoBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (!(world instanceof ServerWorld sw)) return ActionResult.SUCCESS;
        Mercado m = Mercado.get(sw);
        if (player.isSneaking() && player.hasPermissionLevel(2)) {
            m.zerar(pos);
            player.sendMessage(Text.literal("Mercado zerado."), false);
            return ActionResult.SUCCESS;
        }
        player.sendMessage(Text.literal("Mercado da " + m.regiao(pos)), false);
        if (m.precos(pos).isEmpty()) player.sendMessage(Text.literal("Preços normais."), false);
        m.precos(pos).forEach((item, v) -> {
            long pct = Math.round((Math.max(0.5, Math.min(2.0, 1 + v * 0.02)) - 1) * 100);
            player.sendMessage(Text.literal(item + ": " + (pct > 0 ? "+" : "") + pct + "%"), false);
        });
        return ActionResult.SUCCESS;
    }
}
