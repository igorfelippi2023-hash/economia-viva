package br.economiaviva.mixin;

import br.economiaviva.Mercado;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.village.TradeOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VillagerEntity.class)
public class VillagerMixin {
    @Inject(method = "prepareOffersFor", at = @At("TAIL"))
    private void economiaviva$precos(PlayerEntity player, CallbackInfo ci) {
        VillagerEntity v = (VillagerEntity) (Object) this;
        if (!(v.getWorld() instanceof ServerWorld world)) return;
        Mercado m = Mercado.get(world);
        for (TradeOffer o : v.getOffers()) {
            int base = o.getOriginalFirstBuyItem().getCount();
            boolean jogadorVende = o.getSellItem().isOf(Items.EMERALD);
            double f = m.fator(v.getBlockPos(),
                    jogadorVende ? o.getOriginalFirstBuyItem().getItem() : o.getSellItem().getItem());
            // Se o item está sobrando, o villager pede mais unidades dele
            int novo = (int) Math.round(jogadorVende ? base / f : base * f);
            o.increaseSpecialPrice(novo - base);
        }
    }
}
