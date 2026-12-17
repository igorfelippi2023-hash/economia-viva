package com.rpg;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.attribute.*;
import net.minecraft.entity.effect.*;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.item.*;
import net.minecraft.registry.*;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import java.util.List;
import net.fabricmc.fabric.api.biome.v1.*;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.*;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.*;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.Heightmap;
import static net.minecraft.server.command.CommandManager.literal;

public class RpgMod implements ModInitializer {
    static Identifier id(String path) { return Identifier.of("rpg", path); }
    static final AttachmentType<PlayerData> DATA = AttachmentRegistry.<PlayerData>builder()
        .persistent(PlayerData.CODEC).copyOnDeath().initializer(PlayerData::new)
        .buildAndRegister(id("data"));
    static final EntityType<GoblinEntity> GOBLIN = Registry.register(Registries.ENTITY_TYPE, id("goblin"),
        EntityType.Builder.<GoblinEntity>create(GoblinEntity::new, SpawnGroup.MONSTER).dimensions(0.6f, 1.95f).build("goblin"));
    static final EntityType<BossEntity> BOSS = Registry.register(Registries.ENTITY_TYPE, id("rei_goblin"),
        EntityType.Builder.<BossEntity>create(BossEntity::new, SpawnGroup.MONSTER).dimensions(0.6f, 1.95f).build("rei_goblin"));
    static PlayerData data(ServerPlayerEntity p) { return p.getAttachedOrCreate(DATA); }

    @Override public void onInitialize() {
        ModItems.init();
        FabricDefaultAttributeRegistry.register(GOBLIN, mob(18, 3, 0.28, 0.7));
        FabricDefaultAttributeRegistry.register(BOSS, mob(250, 8, 0.25, 1.8));
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), SpawnGroup.MONSTER, GOBLIN, 40, 1, 3);
        SpawnRestriction.register(GOBLIN, SpawnLocationTypes.ON_GROUND,
            Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, HostileEntity::canSpawnInDark);

        PayloadTypeRegistry.playS2C().register(Net.Hud.ID, Net.Hud.CODEC);
        PayloadTypeRegistry.playC2S().register(Net.Ability.ID, Net.Ability.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Net.Ability.ID, (payload, context) -> ability(context.player()));

        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (!entity.getCommandTags().contains("rpg_mestre")) return ActionResult.PASS;
            if (hand == Hand.MAIN_HAND && player instanceof ServerPlayerEntity p) Quests.talk(p);
            return ActionResult.SUCCESS;
        });

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof HostileEntity && source.getAttacker() instanceof ServerPlayerEntity p)
{
                data(p).addXp((int) entity.getMaxHealth());
                if (entity instanceof GoblinEntity) Quests.kill(p, entity instanceof BossEntity);
                if (entity instanceof BossEntity) {
                    entity.dropStack(new ItemStack(ModItems.MARTELO));
                    entity.dropStack(new ItemStack(ModItems.PEITORAL));
                    entity.dropStack(new ItemStack(ModItems.CALCAS));
                } else if (p.getRandom().nextInt(100) < 5 + data(p).stat("sorte") * 2) {
                    entity.dropStack(new ItemStack(ModItems.POCAO));
                }
            }
        });
        ServerPlayConnectionEvents.JOIN.register((h, s, server) -> apply(h.player));
        ServerPlayerEvents.AFTER_RESPAWN.register((old, p, alive) -> apply(p));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTicks() % 20 != 0) return;
            for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                PlayerData d = data(p);
                d.mana = Math.min(d.maxMana(), d.mana + 5);
                if (d.cooldown > 0) d.cooldown--;
                ServerPlayNetworking.send(p, new Net.Hud(d.level, d.xp, d.mana, d.maxMana(), d.role));
            }
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, access, env) -> {
            var root = literal("rpg");
            var roles = literal("classe");
            for (String r : List.of("guerreiro", "mago", "arqueiro", "assassino", "paladino"))
                roles.then(literal(r).executes(c -> {
                    var p = c.getSource().getPlayerOrThrow();
                    data(p).role = r; apply(p); return 1;
                }));
            var stats = literal("atributo");
            for (String s : List.of("forca", "defesa", "vitalidade", "agilidade", "inteligencia", "sorte"))
                stats.then(literal(s).executes(c -> {
                    var p = c.getSource().getPlayerOrThrow();
                    PlayerData d = data(p);
                    if (d.points <= 0) { p.sendMessage(Text.literal("Sem pontos.")); return 0; }
                    d.points--; d.stats.merge(s, 1, Integer::sum); apply(p); return 1;
                }));
            root.then(roles).then(stats);
            root.then(literal("regiao").requires(src -> src.hasPermissionLevel(2)).executes(c -> {
                var p = c.getSource().getPlayerOrThrow();
                Region.build(p.getServerWorld(), p.getBlockPos().south(2));
                return 1;
            }));
            root.then(literal("status").executes(c -> {
                var p = c.getSource().getPlayerOrThrow();
                PlayerData d = data(p);
                p.sendMessage(Text.literal("Classe: " + d.role + " | Pontos: " + d.points + " | " + d.stats));
                return 1;
            }));
            root.then(literal("habilidade").executes(c -> ability(c.getSource().getPlayerOrThrow())));
            dispatcher.register(root);
        });
    }

    static int ability(ServerPlayerEntity p) {
        PlayerData d = data(p);
        if (d.role.equals("nenhuma") || d.mana < 50 || d.cooldown > 0) {
            p.sendMessage(Text.literal("Precisa de classe, 50 de mana e recarga pronta (" + d.cooldown + "s)."), true);
            return 0;
        }
        d.mana -= 50;
        d.cooldown = 10;
        var world = p.getServerWorld();
        var near = world.getEntitiesByClass(HostileEntity.class, p.getBoundingBox().expand(6), e -> e.isAlive());
        switch (d.role) {
            case "guerreiro" -> near.forEach(e -> {
                e.damage(p.getDamageSources().playerAttack(p), 8 + d.stat("forca"));
                e.takeKnockback(1.2, p.getX() - e.getX(), p.getZ() - e.getZ());
            });
            case "mago" -> near.forEach(e -> {
                e.damage(p.getDamageSources().indirectMagic(p, p), 10 + d.stat("inteligencia"));
                e.setOnFireFor(4);
            });
            case "arqueiro" -> near.forEach(e -> {
                e.damage(p.getDamageSources().playerAttack(p), 6 + d.stat("agilidade"));
                e.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 100, 3));
            });
            case "assassino" -> {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, 120));
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 120, 2));
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 120, 1));
            }
            case "paladino" -> {
                p.heal(10 + d.stat("inteligencia"));
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 160, 1));
            }
            default -> { }
        }
        world.spawnParticles(ParticleTypes.ENCHANT, p.getX(), p.getY() + 1, p.getZ(), 80, 2, 1, 2, 0.1);
        return 1;
    }

    static DefaultAttributeContainer.Builder mob(double hp, double damage, double speed, double scale) {
        return ZombieEntity.createZombieAttributes()
            .add(EntityAttributes.GENERIC_MAX_HEALTH, hp)
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, damage)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, speed)
            .add(EntityAttributes.GENERIC_SCALE, scale);
    }

    static void apply(ServerPlayerEntity p) {
        PlayerData d = data(p);
        set(p, EntityAttributes.GENERIC_ATTACK_DAMAGE, d.stat("forca") * 0.5 + (d.role.equals("guerreiro") ? 2 : 0));
        set(p, EntityAttributes.GENERIC_ARMOR, d.stat("defesa") * 0.5 + (d.role.equals("paladino") ? 4 : 0));
        set(p, EntityAttributes.GENERIC_MAX_HEALTH, d.stat("vitalidade") * 2);
        set(p, EntityAttributes.GENERIC_MOVEMENT_SPEED, d.stat("agilidade") * 0.002 + (d.role.equals("assassino") ? 0.015 : 0));
        set(p, EntityAttributes.GENERIC_LUCK, d.stat("sorte"));
    }
    static void set(ServerPlayerEntity p, RegistryEntry<EntityAttribute> attr, double value) {
        var inst = p.getAttributeInstance(attr);
        if (inst == null) return;
        Identifier key = id("bonus");
        inst.removeModifier(key);
        inst.addPersistentModifier(new EntityAttributeModifier(key, value, EntityAttributeModifier.Operation.ADD_VALUE));
    }
}
