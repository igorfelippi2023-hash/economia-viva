package br.economiaviva;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public class VilaBlock extends Block {
    private final Vila.Tema tema;

    public VilaBlock(Settings settings, Vila.Tema tema) {
        super(settings);
        this.tema = tema;
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (!(world instanceof ServerWorld sw) || !(player instanceof ServerPlayerEntity sp)) return ActionResult.SUCCESS;
        if (!Rede.podeDemarcar(sp)) {
            player.sendMessage(Text.literal("Só operadores podem criar vilas."), true);
            return ActionResult.FAIL;
        }
        sw.removeBlock(pos, false);
        Vila.construir(sw, pos.offset(player.getHorizontalFacing(), 48), tema);
        player.sendMessage(Text.literal(tema.nome + " criada!"), false);
        return ActionResult.SUCCESS;
    }
}
