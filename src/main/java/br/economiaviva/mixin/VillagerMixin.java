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

        boolean repor = m.repor(v.getUuidAsString());
        for (int i = 0; i < ofertas.size(); i++) {
            TradeOffer o = ofertas.get(i);
            if (repor) o.resetUses();
            boolean jogadorVende = o.getSellItem().isOf(Items.EMERALD);
            Item item = jogadorVende ? o.getOriginalFirstBuyItem().getItem() : o.getSellItem().getItem();
            double f = m.fator(v.getBlockPos(), item);
            boolean volta = !jogadorVende && o.getOriginalFirstBuyItem().isOf(Items.EMERALD)
                    && o.getMerchantExperience() == 0 && o.getPriceMultiplier() == 0.0f;
            TradeOffer ida = volta ? ofertas.stream()
                    .filter(x -> x.getSellItem().isOf(Items.EMERALD) && x.getOriginalFirstBuyItem().isOf(item))
                    .findFirst().orElse(null) : null;
            if (ida != null) {
                // A volta custa sempre as mesmas esmeraldas: o que muda é a quantidade recebida
                int qtd = (int) Math.max(1, Math.min(item.getMaxCount(),
                        Math.round(ida.getOriginalFirstBuyItem().getCount() / f)));
                TradeOffer nova = new TradeOffer(
                        new TradedItem(Items.EMERALD, o.getOriginalFirstBuyItem().getCount()),
                        new ItemStack(item, qtd), o.getMaxUses(), 0, 0.0f);
                for (int u = 0; u < o.getUses(); u++) nova.use();
                ofertas.set(i, nova);
                o = nova;
            } else {
                int base = o.getOriginalFirstBuyItem().getCount();
                int novo = (int) Math.max(1, Math.round(jogadorVende ? base / f : base * f));
                o.increaseSpecialPrice(novo - o.getDisplayedFirstBuyItem().getCount());
            }
            String chave = v.getUuidAsString() + "|" + Registries.ITEM.getId(item) + "|" + jogadorVende;
            if (m.travado(chave, world.getTime())) o.disable();
        }
    }
}
