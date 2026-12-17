package br.economiaviva;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;


public class Cliente implements ClientModInitializer {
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
            ctx.client().setScreen(new TelaMercado(payload));
        });
        ClientPlayNetworking.registerGlobalReceiver(Rede.AbrirNome.ID,
                (payload, ctx) -> ctx.client().setScreen(new TelaNome(payload.pos())));

        ClientPlayNetworking.registerGlobalReceiver(Rede.Troca.ID, (payload, ctx) -> {
            TelaTroca nova = new TelaTroca(payload);
            if (ctx.client().currentScreen instanceof TelaTroca antiga) nova.manter(antiga);
            ctx.client().setScreen(nova);
        });
        ClientPlayNetworking.registerGlobalReceiver(Rede.Celular.ID,
                (payload, ctx) -> ctx.client().setScreen(new TelaCelular(payload.dados())));
        ClientPlayNetworking.registerGlobalReceiver(Rede.Tela.ID, (payload, ctx) -> {
            int pagina = ctx.client().currentScreen instanceof TelaLoja t && t.mesma(payload) ? t.pagina : 0;
            ctx.client().setScreen(new TelaLoja(payload, pagina));
        });
    }
}
