package com.eldoria.rpg.command;

import com.eldoria.rpg.data.RpgData;
import com.eldoria.rpg.world.EldoriaMapGenerator;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.RavagerEntity;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

public final class RpgCommands {
    private RpgCommands() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(literal("rpg")
                .then(literal("ajuda").executes(ctx -> help(ctx.getSource())))
                .then(literal("perfil").executes(ctx -> profile(ctx.getSource())))
                .then(literal("classe").then(argument("nome", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            builder.suggest("guerreiro"); builder.suggest("mago"); builder.suggest("arqueiro");
                            builder.suggest("assassino"); builder.suggest("paladino");
                            return builder.buildFuture();
                        }).executes(ctx -> chooseClass(ctx.getSource(), StringArgumentType.getString(ctx, "nome")))))
                .then(literal("atributos").executes(ctx -> stats(ctx.getSource()))
                        .then(literal("adicionar").then(argument("atributo", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("forca"); builder.suggest("defesa"); builder.suggest("vitalidade");
                                    builder.suggest("agilidade"); builder.suggest("inteligencia"); builder.suggest("sorte");
                                    return builder.buildFuture();
                                }).executes(ctx -> addStat(ctx.getSource(), StringArgumentType.getString(ctx, "atributo")))))
                )
                .then(literal("habilidade").executes(ctx -> skill(ctx.getSource())))
                .then(literal("missao").executes(ctx -> quest(ctx.getSource())))
                .then(literal("mapa").executes(ctx -> createMap(ctx.getSource())))
                .then(literal("chefe").executes(ctx -> spawnBoss(ctx.getSource())))
        );
    }

    private static int help(ServerCommandSource source) {
        source.sendFeedback(() -> Text.literal("§6§lELDORIA RPG — COMANDOS"), false);
        source.sendFeedback(() -> Text.literal("§e/rpg perfil §7— nível, classe e XP"), false);
        source.sendFeedback(() -> Text.literal("§e/rpg classe <nome> §7— escolher classe"), false);
        source.sendFeedback(() -> Text.literal("§e/rpg atributos §7— ver atributos e pontos"), false);
        source.sendFeedback(() -> Text.literal("§e/rpg atributos adicionar <atributo> §7— gastar 1 ponto"), false);
        source.sendFeedback(() -> Text.literal("§e/rpg habilidade §7— usar habilidade da classe"), false);
        source.sendFeedback(() -> Text.literal("§e/rpg missao §7— iniciar/ver Caçada Inicial"), false);
        source.sendFeedback(() -> Text.literal("§e/rpg mapa §7— construir a região de Eldoria perto de você"), false);
        source.sendFeedback(() -> Text.literal("§e/rpg chefe §7— invocar Grommash, o Quebrador"), false);
        return 1;
    }

    private static int profile(ServerCommandSource source) throws CommandSyntaxException {
        ServerPlayerEntity player = source.getPlayerOrThrow();
        source.sendFeedback(() -> Text.literal("§6§lPERFIL DE AVENTUREIRO"), false);
        source.sendFeedback(() -> Text.literal("§fNível: §e" + RpgData.get(player, "level", 1)
                + " §7| XP: §b" + RpgData.get(player, "xp", 0) + "/" + RpgData.xpForNextLevel(RpgData.get(player, "level", 1))), false);
        source.sendFeedback(() -> Text.literal("§fClasse: §d" + RpgData.classDisplayName(RpgData.get(player, "class", "aventureiro"))), false);
        source.sendFeedback(() -> Text.literal("§fPontos de atributo disponíveis: §a" + RpgData.get(player, "points", 0)), false);
        return 1;
    }

    private static int chooseClass(ServerCommandSource source, String rawName) throws CommandSyntaxException {
        ServerPlayerEntity player = source.getPlayerOrThrow();
        String clazz = switch (rawName.toLowerCase()) {
            case "guerreiro", "warrior" -> "warrior";
            case "mago", "mage" -> "mage";
            case "arqueiro", "archer" -> "archer";
            case "assassino", "assassin" -> "assassin";
            case "paladino", "paladin" -> "paladin";
            default -> null;
        };
        if (clazz == null) {
            source.sendError(Text.literal("Classe inválida. Use guerreiro, mago, arqueiro, assassino ou paladino."));
            return 0;
        }
        RpgData.set(player, "class", clazz);
        source.sendFeedback(() -> Text.literal("§aClasse escolhida: §e" + RpgData.classDisplayName(clazz) + "§a! Sua passiva será aplicada automaticamente."), false);
        return 1;
    }

    private static int stats(ServerCommandSource source) throws CommandSyntaxException {
        ServerPlayerEntity player = source.getPlayerOrThrow();
        source.sendFeedback(() -> Text.literal("§6§lATRIBUTOS — pontos disponíveis: " + RpgData.get(player, "points", 0)), false);
        for (String line : RpgData.statLines(player)) source.sendFeedback(() -> Text.literal("§f" + line), false);
        source.sendFeedback(() -> Text.literal("§7Use /rpg atributos adicionar <forca|defesa|vitalidade|agilidade|inteligencia|sorte>"), false);
        return 1;
    }

    private static int addStat(ServerCommandSource source, String rawStat) throws CommandSyntaxException {
        ServerPlayerEntity player = source.getPlayerOrThrow();
        String stat = switch (rawStat.toLowerCase()) {
            case "forca", "força", "strength" -> "strength";
            case "defesa", "defense" -> "defense";
            case "vitalidade", "vitality" -> "vitality";
            case "agilidade", "agility" -> "agility";
            case "inteligencia", "inteligência", "intelligence" -> "intelligence";
            case "sorte", "luck" -> "luck";
            default -> null;
        };
        if (stat == null) {
            source.sendError(Text.literal("Atributo inválido."));
            return 0;
        }
        if (!RpgData.addStat(player, stat)) {
            source.sendError(Text.literal("Você não tem pontos disponíveis ou o atributo é inválido."));
            return 0;
        }
        source.sendFeedback(() -> Text.literal("§aAtributo melhorado! Pontos restantes: §e" + RpgData.get(player, "points", 0)), false);
        return 1;
    }

    private static int skill(ServerCommandSource source) throws CommandSyntaxException {
        ServerPlayerEntity player = source.getPlayerOrThrow();
        long now = player.getWorld().getTime();
        long readyAt = RpgData.getLong(player, "skill_ready", 0);
        if (now < readyAt) {
            source.sendError(Text.literal("Habilidade em recarga por mais " + ((readyAt - now + 19) / 20) + "s."));
            return 0;
        }
        String clazz = RpgData.get(player, "class", "aventureiro");
        switch (clazz) {
            case "warrior" -> {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 200, 1));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 160, 0));
                player.sendMessage(Text.literal("§cGolpe de Guerra ativado! Força e resistência aumentadas."), false);
            }
            case "mage" -> {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 200, 1));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 200, 0));
                player.sendMessage(Text.literal("§dEnergia Arcana ativada! Regeneração e proteção contra fogo."), false);
            }
            case "archer" -> {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 240, 1));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, 180, 1));
                player.sendMessage(Text.literal("§aPasso do Caçador ativado!"), false);
            }
            case "assassin" -> {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, 100, 0));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 160, 2));
                player.sendMessage(Text.literal("§8Manto das Sombras ativado!"), false);
            }
            case "paladin" -> {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 240, 1));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 160, 0));
                player.sendMessage(Text.literal("§eBênção Sagrada ativada!"), false);
            }
            default -> {
                source.sendError(Text.literal("Escolha uma classe primeiro: /rpg classe guerreiro"));
                return 0;
            }
        }
        RpgData.setLong(player, "skill_ready", now + 300);
        return 1;
    }

    private static int quest(ServerCommandSource source) throws CommandSyntaxException {
        ServerPlayerEntity player = source.getPlayerOrThrow();
        String state = RpgData.get(player, "quest", "none");
        if ("none".equals(state)) {
            RpgData.set(player, "quest", "active");
            RpgData.set(player, "quest_kills", 0);
            source.sendFeedback(() -> Text.literal("§6Missão iniciada: §eCaçada Inicial"), false);
            source.sendFeedback(() -> Text.literal("§7Derrote 5 criaturas hostis. Recompensa: 100 XP."), false);
        } else if ("active".equals(state)) {
            source.sendFeedback(() -> Text.literal("§eCaçada Inicial: " + RpgData.get(player, "quest_kills", 0) + "/5 criaturas hostis."), false);
        } else {
            source.sendFeedback(() -> Text.literal("§aCaçada Inicial concluída! Uma nova missão chegará em uma versão futura."), false);
        }
        return 1;
    }

    private static int createMap(ServerCommandSource source) throws CommandSyntaxException {
        ServerPlayerEntity player = source.getPlayerOrThrow();
        EldoriaMapGenerator.generate(player.getServerWorld(), player.getBlockPos());
        source.sendFeedback(() -> Text.literal("§aA região de Eldoria foi construída ao seu redor. Explore a vila, o castelo, a arena e as ruínas!"), false);
        source.sendFeedback(() -> Text.literal("§7Dica: use /rpg chefe para invocar o guardião da arena."), false);
        return 1;
    }

    private static int spawnBoss(ServerCommandSource source) throws CommandSyntaxException {
        ServerPlayerEntity player = source.getPlayerOrThrow();
        RavagerEntity boss = EntityType.RAVAGER.create(player.getServerWorld());
        if (boss == null) {
            source.sendError(Text.literal("Não foi possível criar o chefe."));
            return 0;
        }
        boss.refreshPositionAndAngles(player.getX() + 5, player.getY(), player.getZ() + 5, 0, 0);
        boss.setCustomName(Text.literal("§4Grommash, o Quebrador"));
        boss.setCustomNameVisible(true);
        boss.setPersistent();
        boss.addCommandTag(RpgData.BOSS_TAG);
        boss.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 20 * 60 * 10, 1));
        boss.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 20 * 60 * 10, 1));
        player.getServerWorld().spawnEntity(boss);
        source.sendFeedback(() -> Text.literal("§4Grommash, o Quebrador §cfoi invocado! Prepare-se para a batalha."), false);
        return 1;
    }
}
