package com.rpg;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.world.World;

public class GoblinEntity extends ZombieEntity {
    public GoblinEntity(EntityType<? extends ZombieEntity> type, World world) { super(type, world); }
    @Override protected boolean burnsInDaylight() { return false; }
    @Override protected boolean canConvertInWater() { return false; }
}
