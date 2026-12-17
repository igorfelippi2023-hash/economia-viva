package br.economiaviva;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.*;

/** Balões de fala: um texto flutuante temporário com o som do aldeão. */
public final class Falas {
    private record Balao(ArmorStandEntity texto, VillagerEntity dono, long fim) {}

    private static final Map<UUID, Balao> ativos = new HashMap<>();
    private static final String MARCA = "economiaviva_fala";

    enum Som { SIM, NAO, CONVERSA, TROCA }

    static void dizer(VillagerEntity v, MutableText fala, Som som) {
        if (!(v.getWorld() instanceof ServerWorld w) || ativos.containsKey(v.getUuid())) return;
        ArmorStandEntity a = EntityType.ARMOR_STAND.create(w, SpawnReason.EVENT);
        if (a == null) return;
        a.refreshPositionAndAngles(v.getX(), v.getY() + 0.7, v.getZ(), 0, 0);
        a.setInvisible(true);
        a.setNoGravity(true);
        a.setInvulnerable(true);
        a.setCustomName(Text.literal("« ").append(fala).append(" »").formatted(Formatting.YELLOW));
        a.setCustomNameVisible(true);
        a.addCommandTag(MARCA);
        w.spawnEntity(a);
        ativos.put(v.getUuid(), new Balao(a, v, w.getTime() + 70));
        SoundEvent s = switch (som) {
            case SIM -> SoundEvents.ENTITY_VILLAGER_YES;
            case NAO -> SoundEvents.ENTITY_VILLAGER_NO;
            case CONVERSA -> SoundEvents.ENTITY_VILLAGER_AMBIENT;
            case TROCA -> SoundEvents.ENTITY_VILLAGER_TRADE;
        };
        w.playSound(null, v.getBlockPos(), s, SoundCategory.NEUTRAL, 0.8f, 0.85f + w.getRandom().nextFloat() * 0.3f);
    }

    static void tick(ServerWorld w) {
        ativos.values().removeIf(b -> {
            if (b.texto().getWorld() != w) return false;
            if (w.getTime() < b.fim() && b.dono().isAlive()) {
                b.texto().refreshPositionAndAngles(b.dono().getX(), b.dono().getY() + 0.7, b.dono().getZ(), 0, 0);
                return false;
            }
            b.texto().discard();
            return true;
        });
        // apaga balões que sobraram de quando o mundo foi fechado
        if (w.getTime() % 200 == 0) {
            w.getEntitiesByType(EntityType.ARMOR_STAND, a -> a.getCommandTags().contains(MARCA)
                    && ativos.values().stream().noneMatch(b -> b.texto() == a)).forEach(a -> a.discard());
        }
    }
}
