package com.rpg;
import net.minecraft.entity.*;
import net.minecraft.entity.boss.*;
import net.minecraft.entity.effect.*;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.world.World;

public class BossEntity extends GoblinEntity {
    private final ServerBossBar bar = new ServerBossBar(Text.literal("Rei Goblin"), BossBar.Color.RED, BossBar.Style.NOTCHED_10);
    private boolean enraged;

    public BossEntity(EntityType<? extends ZombieEntity> type, World world) { super(type, world); }

    @Override protected void mobTick() {
        super.mobTick();
        bar.setPercent(getHealth() / getMaxHealth());
        if (!enraged && getHealth() < getMaxHealth() / 2) {
            enraged = true;
            addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, -1, 1));
            addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, -1, 0));
            for (int i = 0; i < 3; i++)
                RpgMod.GOBLIN.spawn((ServerWorld) getWorld(), getBlockPos(), SpawnReason.MOB_SUMMONED);
        }
        if (age % 100 == 0) {
            for (PlayerEntity p : getWorld().getPlayers()) {
                if (squaredDistanceTo(p) < 36 && p.damage(getDamageSources().mobAttack(this), 6))
                    p.addVelocity(0, 0.7, 0);
                p.velocityModified = true;
            }
        }
    }
    @Override public boolean cannotDespawn() { return true; }
    @Override public void onStartedTrackingBy(ServerPlayerEntity p) { super.onStartedTrackingBy(p); bar.addPlayer(p); }
    @Override public void onStoppedTrackingBy(ServerPlayerEntity p) { super.onStoppedTrackingBy(p); bar.removePlayer(p); }
}
