package com.rpg;
import net.minecraft.item.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

/** 0: nao aceita, 1: goblins, 2: entregar, 3: chefe, 4: entregar, 5: fim */
public final class Quests {
    static void say(ServerPlayerEntity p, String msg) { p.sendMessage(Text.literal("[Mestre Aldric] " + msg)); }

    static void talk(ServerPlayerEntity p) {
        PlayerData d = RpgMod.data(p);
        switch (d.quest) {
            case 0 -> { d.quest = 1; d.progress = 0; say(p, "Goblins cercam a vila. Derrote 5 deles."); }
            case 1 -> say(p, "Goblins derrotados: " + d.progress + "/5");
            case 2 -> {
                d.quest = 3; d.addXp(150);
                p.giveItemStack(new ItemStack(ModItems.FLAMEJANTE));
                p.giveItemStack(new ItemStack(ModItems.POCAO, 4));
                say(p, "Excelente! Agora derrote o Rei Goblin na arena ao norte.");
            }
            case 3 -> say(p, "O Rei Goblin ainda vive.");
            case 4 -> {
                d.quest = 5; d.addXp(600);
                p.giveItemStack(new ItemStack(ModItems.SOMBRIA));
                say(p, "A vila está salva. Esta lâmina é sua.");
            }
            default -> say(p, "Que a luz guie seu caminho.");
        }
    }
    static void kill(ServerPlayerEntity p, boolean boss) {
        PlayerData d = RpgMod.data(p);
        if (d.quest == 1 && !boss && ++d.progress >= 5) { d.quest = 2; say(p, "Volte para falar comigo."); }
        if (d.quest == 3 && boss) d.quest = 4;
    }
}
