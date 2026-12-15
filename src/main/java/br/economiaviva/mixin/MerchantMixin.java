package br.economiaviva.mixin;

import br.economiaviva.Mercado;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.village.TradeOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MerchantEntity.class)
public class MerchantMixin {
    @Inject(method = "trade", at = @At("TAIL"))
    private void economiaviva$registrar(TradeOffer o, CallbackInfo ci) {
        Object self = this;
        if (!(self instanceof VillagerEntity v) || !(v.getWorld() instanceof ServerWorld world)) return;
        boolean jogadorVende = o.getSellItem().isOf(Items.EMERALD);
        Mercado.get(world).registrar(v.getBlockPos(),
                jogadorVende ? o.getOriginalFirstBuyItem().getItem() : o.getSellItem().getItem(),
                jogadorVende ? -1 : 1);
    }
}
