package br.economiaviva.mixin;

import br.economiaviva.Mercado;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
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
        Mercado m = Mercado.get(world);
        boolean jogadorVende = o.getSellItem().isOf(Items.EMERALD);
        Item item = jogadorVende ? o.getOriginalFirstBuyItem().getItem() : o.getSellItem().getItem();
        int quantidade = jogadorVende ? o.getDisplayedFirstBuyItem().getCount() : -o.getSellItem().getCount();
        m.mudarEstoque(v.getBlockPos(), item, quantidade);

        // Trava o caminho contrário com este villager por um dia de jogo
        m.travar(v.getUuidAsString() + "|" + Registries.ITEM.getId(item) + "|" + !jogadorVende,
                world.getTime() + 24000);
        for (TradeOffer outra : v.getOffers()) {
            boolean vende = outra.getSellItem().isOf(Items.EMERALD);
            Item alvo = vende ? outra.getOriginalFirstBuyItem().getItem() : outra.getSellItem().getItem();
            if (vende != jogadorVende && alvo == item) outra.disable();
        }
        PlayerEntity cliente = v.getCustomer();
        if (cliente != null) {
            cliente.sendTradeOffers(cliente.currentScreenHandler.syncId, v.getOffers(),
                    v.getVillagerData().level(), v.getExperience(), v.isLeveledMerchant(), v.canRefreshTrades());
        }
    }
}
