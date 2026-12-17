package com.rpg;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.SmallFireballEntity;
import net.minecraft.item.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.*;
import net.minecraft.world.World;

public class MagicItem extends Item {
    private final boolean staff;
    public MagicItem(boolean staff, Item.Settings settings) { super(settings); this.staff = staff; }

    @Override public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (!(user instanceof ServerPlayerEntity p)) return TypedActionResult.success(stack);
        PlayerData d = RpgMod.data(p);
        if (staff) {
            if (d.mana < 15) return TypedActionResult.fail(stack);
            d.mana -= 15;
            var ball = new SmallFireballEntity(world, p, p.getRotationVector());
            ball.setPosition(p.getX(), p.getEyeY() - 0.1, p.getZ());
            world.spawnEntity(ball);
            p.getItemCooldownManager().set(this, 20);
        } else {
            d.mana = Math.min(d.maxMana(), d.mana + 60);
            stack.decrementUnlessCreative(1, p);
        }
        return TypedActionResult.success(stack);
    }
}
