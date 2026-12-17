package com.rpg;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.entity.*;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class RpgClient implements ClientModInitializer {
    private Net.Hud hud;

    static class GoblinRenderer extends ZombieEntityRenderer {
        GoblinRenderer(EntityRendererFactory.Context ctx) { super(ctx); }
        @Override public Identifier getTexture(ZombieEntity e) { return RpgMod.id("textures/entity/goblin.png"); }
    }

    @Override public void onInitializeClient() {
        EntityRendererRegistry.register(RpgMod.GOBLIN, GoblinRenderer::new);
        EntityRendererRegistry.register(RpgMod.BOSS, GoblinRenderer::new);
        ClientPlayNetworking.registerGlobalReceiver(Net.Hud.ID, (payload, context) -> hud = payload);

        KeyBinding key = KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.rpg.habilidade", GLFW.GLFW_KEY_R, "category.rpg"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (key.wasPressed()) ClientPlayNetworking.send(new Net.Ability());
        });

        HudRenderCallback.EVENT.register((ctx, tick) -> {
            var mc = MinecraftClient.getInstance();
            if (hud == null || mc.options.hudHidden) return;
            var font = mc.textRenderer;
            ctx.fill(4, 4, 134, 44, 0xC0201408);
            ctx.drawBorder(4, 4, 130, 40, 0xFFC9A44C);
            ctx.drawTextWithShadow(font, "Nv " + hud.level() + "  " + hud.role(), 9, 9, 0xFFF1D58A);
            bar(ctx, 9, 21, hud.mana(), hud.maxMana(), 0xFF3A7BD5);
            bar(ctx, 9, 32, hud.xp(), hud.level() * 50, 0xFF5CB85C);
        });
    }
    private static void bar(net.minecraft.client.gui.DrawContext ctx, int x, int y, int value, int max, int color) {
        ctx.fill(x, y, x + 120, y + 7, 0xFF000000);
        ctx.fill(x, y, x + Math.min(120, 120 * value / Math.max(1, max)), y + 7, color);
    }
}
