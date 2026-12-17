package com.rpg;
import net.minecraft.entity.*;
import net.minecraft.entity.effect.*;
import net.minecraft.item.*;
import net.minecraft.server.world.ServerWorld;

public class ElementWeapon extends SwordItem {
    private final Element element;
    public ElementWeapon(ToolMaterial material, Element element, Item.Settings settings) {
        super(material, settings);
        this.element = element;
    }
    @Override public boolean postHit(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        switch (element) {
            case FOGO -> target.setOnFireFor(4);
            case GELO -> target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 2), attacker);
            case VENENO -> target.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 80, 1), attacker);
            case TREVAS -> target.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, 60, 1), attacker);
            case RAIO -> {
                if (target.getWorld() instanceof ServerWorld world && attacker.getRandom().nextInt(4) == 0) {
                    LightningEntity bolt = EntityType.LIGHTNING_BOLT.create(world);
                    if (bolt != null) {
                        bolt.refreshPositionAfterTeleport(target.getPos());
                        world.spawnEntity(bolt);
                    }
                }
            }
        }
        return super.postHit(stack, target, attacker);
    }
}
