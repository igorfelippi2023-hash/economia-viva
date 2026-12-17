package com.rpg;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;

public class PlayerData {
    public int level, xp, points, mana;
    public String role;
    public int quest, progress, cooldown;
    public final Map<String, Integer> stats;
    public PlayerData(int level, int xp, int points, int mana, String role, Map<String, Integer> stats) {
        this.level = level; this.xp = xp; this.points = points; this.mana = mana;
        this.role = role; this.stats = new HashMap<>(stats);
    }
    public PlayerData() { this(1, 0, 0, 100, "nenhuma", Map.of()); }
    public int stat(String s) { return stats.getOrDefault(s, 0); }
    public int maxMana() { return 100 + stat("inteligencia") * 10; }
    public void addXp(int amount) {
        xp += amount;
        while (level < 50 && xp >= level * 50) { xp -= level * 50; level++; points += 3; }
    }
    public static final Codec<PlayerData> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.INT.fieldOf("level").forGetter(d -> d.level),
        Codec.INT.fieldOf("xp").forGetter(d -> d.xp),
        Codec.INT.fieldOf("points").forGetter(d -> d.points),
        Codec.INT.fieldOf("mana").forGetter(d -> d.mana),
        Codec.STRING.fieldOf("role").forGetter(d -> d.role),
        Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("stats").forGetter(d -> d.stats),
        Codec.INT.optionalFieldOf("quest", 0).forGetter(d -> d.quest),
        Codec.INT.optionalFieldOf("progress", 0).forGetter(d -> d.progress)
    ).apply(i, (l, x, pt, m, r, st, q, pr) -> {
        PlayerData d = new PlayerData(l, x, pt, m, r, st);
        d.quest = q; d.progress = pr;
        return d;
    }));
}
