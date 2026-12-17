package com.eldoria.rpg;

import com.eldoria.rpg.command.RpgCommands;
import com.eldoria.rpg.data.RpgData;
import com.eldoria.rpg.item.ModItems;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class EldoriaRpg implements ModInitializer {
    public static final String MOD_ID = "eldoria";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        ModItems.register();
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                RpgCommands.register(dispatcher));

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (!(damageSource.getAttacker() instanceof ServerPlayerEntity player)) return;

            boolean isRpgBoss = entity.getCommandTags().contains(RpgData.BOSS_TAG);
            if (entity.getType().getSpawnGroup() == SpawnGroup.MONSTER || isRpgBoss) {
                int reward = isRpgBoss ? 180 : 12;
                RpgData.addXp(player, reward);
                if (!isRpgBoss) RpgData.onHostileKilled(player);
                player.sendMessage(Text.literal("§6+" + reward + " XP"), true);
            }

            if (entity.getCommandTags().contains(RpgData.BOSS_TAG)) {
                entity.dropStack(new ItemStack(ModItems.ELDORIA_COIN, 12));
                entity.dropStack(new ItemStack(ModItems.ARCANE_STAFF));
                player.sendMessage(Text.literal("§dChefe derrotado! Recompensa lendária recebida."), false);
            }
        });

        ServerTickEvents.END_WORLD_TICK.register(world -> {
            if (world.getTime() % 40 != 0) return;
            for (ServerPlayerEntity player : world.getPlayers()) {
                RpgData.applyProgressionEffects(player);
                String playerClass = RpgData.get(player, "class", "aventureiro");
                int level = RpgData.get(player, "level", 1);
                int xp = RpgData.get(player, "xp", 0);
                int next = RpgData.xpForNextLevel(level);
                String bar = RpgData.xpBar(xp, next);
                player.sendMessage(Text.literal("§6Nv." + level + " §f" + RpgData.classDisplayName(playerClass)
                        + " §8| §bXP " + bar + " §f" + xp + "/" + next), true);
            }
        });

        LOGGER.info("Eldoria RPG carregado para Minecraft 1.21.1!");
    }
}
