package br.economiaviva;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screen.ingame.MerchantScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.village.TradeOffer;
import org.lwjgl.glfw.GLFW;

import java.util.LinkedHashSet;
import java.util.Set;

public class Cliente implements ClientModInitializer {
    private static Rede.Status status;

    @Override
    public void onInitializeClient() {
        KeyBinding tecla = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.economiaviva.mercado", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_M, "category.economiaviva"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (tecla.wasPressed()) {
                if (client.player != null) ClientPlayNetworking.send(new Rede.Pedir());
            }
        });

        ClientPlayNetworking.registerGlobalReceiver(Rede.Status.ID, (payload, ctx) -> {
            status = payload;
            if (!(ctx.client().currentScreen instanceof MerchantScreen)) {
                ctx.client().setScreen(new TelaMercado(payload));
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(Rede.AbrirNome.ID,
                (payload, ctx) -> ctx.client().setScreen(new TelaNome(payload.pos())));

        // Painel de estoque ao lado da troca com o villager
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof MerchantScreen tela)) return;
            status = null;
            ClientPlayNetworking.send(new Rede.Pedir());
            int[] ticks = {0};
            ScreenEvents.afterTick(screen).register(s -> {
                if (++ticks[0] % 20 == 0) ClientPlayNetworking.send(new Rede.Pedir());
            });
            ScreenEvents.afterRender(screen).register((s, ctx, mx, my, delta) -> {
                if (status == null) return;
                Set<String> itens = new LinkedHashSet<>();
                for (TradeOffer o : tela.getScreenHandler().getRecipes()) {
                    var item = o.getSellItem().isOf(Items.EMERALD)
                            ? o.getOriginalFirstBuyItem().getItem() : o.getSellItem().getItem();
                    itens.add(Registries.ITEM.getId(item).toString());
                }
                ctx.fill(2, 2, 66, 18 + itens.size() * 18, 0xD0101010);
                ctx.drawTextWithShadow(client.textRenderer, "Estoque", 6, 6, 0xFFFFD860);
                int y = 16;
                for (String id : itens) {
                    int estoque = status.linhas().stream().filter(l -> l.item().equals(id))
                            .mapToInt(Rede.Linha::estoque).findFirst().orElse(Mercado.NORMAL);
                    ctx.drawItem(new ItemStack(Registries.ITEM.get(Identifier.of(id))), 6, y);
                    ctx.drawTextWithShadow(client.textRenderer, String.valueOf(estoque), 28, y + 4, 0xFFFFFFFF);
                    y += 18;
                }
            });
        });
    }
}
