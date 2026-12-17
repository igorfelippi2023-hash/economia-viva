package com.eldoria.rpg.data;

import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Guarda os dados RPG em command tags da própria entidade do jogador.
 * As tags são serializadas pelo Minecraft e sobrevivem a logout e reinício do mundo.
 */
public final class RpgData {
    public static final String BOSS_TAG = "eldoria_boss";
    private static final String PREFIX = "eldoria_";
    private static final List<String> STATS = List.of(
            "strength", "defense", "vitality", "agility", "intelligence", "luck"
    );

    private RpgData() {}

    public static int get(PlayerEntity player, String key, int fallback) {
        String prefix = PREFIX + key + "=";
        for (String tag : player.getCommandTags()) {
            if (tag.startsWith(prefix)) {
                try { return Integer.parseInt(tag.substring(prefix.length())); }
                catch (NumberFormatException ignored) { return fallback; }
            }
        }
        return fallback;
    }

    public static long getLong(PlayerEntity player, String key, long fallback) {
        String prefix = PREFIX + key + "=";
        for (String tag : player.getCommandTags()) {
            if (tag.startsWith(prefix)) {
                try { return Long.parseLong(tag.substring(prefix.length())); }
                catch (NumberFormatException ignored) { return fallback; }
            }
        }
        return fallback;
    }

    public static String get(PlayerEntity player, String key, String fallback) {
        String prefix = PREFIX + key + "=";
        for (String tag : player.getCommandTags()) {
            if (tag.startsWith(prefix)) return tag.substring(prefix.length());
        }
        return fallback;
    }

    public static void set(PlayerEntity player, String key, int value) {
        replace(player, key, Integer.toString(value));
    }

    public static void setLong(PlayerEntity player, String key, long value) {
        replace(player, key, Long.toString(value));
    }

    public static void set(PlayerEntity player, String key, String value) {
        replace(player, key, value);
    }

    private static void replace(PlayerEntity player, String key, String value) {
        String prefix = PREFIX + key + "=";
        Set<String> tags = player.getCommandTags();
        List<String> oldTags = new ArrayList<>();
        for (String tag : tags) if (tag.startsWith(prefix)) oldTags.add(tag);
        for (String tag : oldTags) player.removeCommandTag(tag);
        player.addCommandTag(prefix + value);
    }

    public static int xpForNextLevel(int level) {
        return 100 + Math.max(0, level - 1) * 50;
    }

    public static void addXp(ServerPlayerEntity player, int amount) {
        int xp = get(player, "xp", 0) + Math.max(0, amount);
        int level = get(player, "level", 1);
        int points = get(player, "points", 0);
        while (xp >= xpForNextLevel(level)) {
            xp -= xpForNextLevel(level);
            level++;
            points += 3;
            player.sendMessage(Text.literal("§eVocê subiu para o nível " + level + "! §a+3 pontos de atributo."), false);
        }
        set(player, "xp", xp);
        set(player, "level", level);
        set(player, "points", points);
    }

    public static boolean addStat(PlayerEntity player, String stat) {
        if (!STATS.contains(stat)) return false;
        int points = get(player, "points", 0);
        if (points <= 0) return false;
        set(player, stat, get(player, stat, 0) + 1);
        set(player, "points", points - 1);
        return true;
    }

    public static List<String> statLines(PlayerEntity player) {
        List<String> lines = new ArrayList<>();
        lines.add("Força: " + get(player, "strength", 0));
        lines.add("Defesa: " + get(player, "defense", 0));
        lines.add("Vitalidade: " + get(player, "vitality", 0));
        lines.add("Agilidade: " + get(player, "agility", 0));
        lines.add("Inteligência: " + get(player, "intelligence", 0));
        lines.add("Sorte: " + get(player, "luck", 0));
        return lines;
    }

    public static String classDisplayName(String id) {
        return switch (id) {
            case "warrior" -> "Guerreiro";
            case "mage" -> "Mago";
            case "archer" -> "Arqueiro";
            case "assassin" -> "Assassino";
            case "paladin" -> "Paladino";
            default -> "Aventureiro";
        };
    }

    public static String xpBar(int xp, int needed) {
        int filled = Math.max(0, Math.min(10, (int) Math.floor((xp / (double) Math.max(1, needed)) * 10)));
        return "§b[" + "▰".repeat(filled) + "§7" + "▱".repeat(10 - filled) + "§b]";
    }

    public static void applyProgressionEffects(ServerPlayerEntity player) {
        String clazz = get(player, "class", "aventureiro");
        switch (clazz) {
            case "warrior" -> player.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 100, 0, true, false, true));
            case "mage" -> player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 100, 0, true, false, true));
            case "archer" -> player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 100, 0, true, false, true));
            case "assassin" -> player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 100, 1, true, false, true));
            case "paladin" -> player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 100, 0, true, false, true));
        }

        int strength = get(player, "strength", 0);
        int defense = get(player, "defense", 0);
        int vitality = get(player, "vitality", 0);
        int agility = get(player, "agility", 0);
        int intelligence = get(player, "intelligence", 0);
        int luck = get(player, "luck", 0);
        if (strength >= 5) player.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 100, Math.min(2, strength / 5 - 1), true, false, true));
        if (defense >= 5) player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 100, Math.min(1, defense / 5 - 1), true, false, true));
        if (vitality >= 5) player.addStatusEffect(new StatusEffectInstance(StatusEffects.HEALTH_BOOST, 100, Math.min(3, vitality / 5 - 1), true, false, true));
        if (agility >= 5) player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 100, Math.min(2, agility / 5 - 1), true, false, true));
        if (intelligence >= 5) player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 100, Math.min(1, intelligence / 5 - 1), true, false, true));
        if (luck >= 5) player.addStatusEffect(new StatusEffectInstance(StatusEffects.LUCK, 100, Math.min(2, luck / 5 - 1), true, false, true));
    }

    public static void onHostileKilled(ServerPlayerEntity player) {
        if (!"active".equals(get(player, "quest", "none"))) return;
        int kills = get(player, "quest_kills", 0) + 1;
        set(player, "quest_kills", kills);
        if (kills >= 5) {
            set(player, "quest", "completed");
            set(player, "quest_kills", 5);
            addXp(player, 100);
            player.sendMessage(Text.literal("§aMissão concluída: Caçada inicial! §e+100 XP."), false);
        } else {
            player.sendMessage(Text.literal("§eCaçada inicial: " + kills + "/5 criaturas hostis."), true);
        }
    }
}
