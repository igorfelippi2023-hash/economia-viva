package br.economiaviva.mixin;

import br.economiaviva.Mercado;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.village.TradeOffer;
import net.minecraft.village.TradeOfferList;
import net.minecraft.village.TradedItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;

@Mixin(VillagerEntity.class)
public class VillagerMixin {
    @Inject(method = "prepareOffersFor", at = @At("TAIL"))
    private void economiaviva$precos(PlayerEntity player, CallbackInfo ci) {
        VillagerEntity v = (VillagerEntity) (Object) this;
        if (!(v.getWorld() instanceof ServerWorld world)) return;
        Mercado m = Mercado.get(world);
        TradeOfferList ofertas = v.getOffers();

        // Para cada "item por esmeralda", cria a volta "esmeralda por item"
        for (TradeOffer o : new ArrayList<>(ofertas)) {
            if (!o.getSellItem().isOf(Items.EMERALD) || o.getSecondBuyItem().isPresent()) continue;
            Item item = o.getOriginalFirstBuyItem().getItem();
            if (ofertas.stream().anyMatch(x -> x.getSellItem().isOf(item))) continue;
            ofertas.add(new TradeOffer(new TradedItem(Items.EMERALD, o.getSellItem().getCount()),
                    new ItemStack(item, o.getOriginalFirstBuyItem().getCount()), o.getMaxUses(), 0, 0.0f));
        }

        for (TradeOffer o : ofertas) {
            boolean jogadorVende = o.getSellItem().isOf(Items.EMERALD);
            Item item = jogadorVende ? o.getOriginalFirstBuyItem().getItem() : o.getSellItem().getItem();
            int base = o.getOriginalFirstBuyItem().getCount();
            double f = m.fator(v.getBlockPos(), item);
            int novo = (int) Math.round(jogadorVende ? base / f : base * f);
            o.increaseSpecialPrice(novo - base);
            String chave = v.getUuidAsString() + "|" + Registries.ITEM.getId(item) + "|" + jogadorVende;
            if (m.travado(chave, world.getTime())) o.disable();
        }
    }
}
