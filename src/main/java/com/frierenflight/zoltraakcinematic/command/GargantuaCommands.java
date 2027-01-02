// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.command;

import com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig;
import com.frierenflight.zoltraakcinematic.entity.GargantuaEntity;
import com.frierenflight.zoltraakcinematic.qa.ZoltraakServerSelfTest;
import com.frierenflight.zoltraakcinematic.registry.ModCinematicSpells;
import com.frierenflight.zoltraakcinematic.spell.GargantuaSpell;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DoubleArgument;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.PermissionProviderCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Registers operator &amp; QA commands on MC 26.4:
 * {@code /singularity}, {@code /gargantua}, and {@code /zoltraak {singularity, gargantua, selftest, stress}}.
 */
public final class GargantuaCommands {

    private static final PermissionProviderCheck<CommandSourceStack> REQUIRE_GAMEMASTER =
            Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER));
    private static final PermissionProviderCheck<CommandSourceStack> REQUIRE_OWNER =
            Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_OWNER));

    private GargantuaCommands() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(GargantuaCommands::onRegisterCommands);
    }

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        dispatcher.register(Commands.literal("singularity")
                .requires(REQUIRE_GAMEMASTER)
                .executes(context -> spawnGargantua(context.getSource())));

        dispatcher.register(Commands.literal("gargantua")
                .requires(REQUIRE_GAMEMASTER)
                .executes(context -> spawnGargantua(context.getSource())));

        dispatcher.register(Commands.literal("zoltraak")
                .requires(REQUIRE_GAMEMASTER)
                .then(Commands.literal("singularity")
                        .executes(context -> spawnGargantua(context.getSource())))
                .then(Commands.literal("gargantua")
                        .executes(context -> spawnGargantua(context.getSource())))
                .then(Commands.literal("selftest")
                        .requires(REQUIRE_OWNER)
                        .executes(context -> ZoltraakServerSelfTest.startSelfTest(context.getSource())))
                .then(Commands.literal("stress")
                        .requires(REQUIRE_OWNER)
                        .executes(context -> ZoltraakServerSelfTest.startStress(context.getSource(), "standard"))
                        .then(Commands.literal("standard")
                                .executes(context -> ZoltraakServerSelfTest.startStress(context.getSource(), "standard"))
                                .then(Commands.argument("maxP95Mspt", DoubleArgument.doubleArg(1.0d, 1000.0d))
                                        .executes(context -> ZoltraakServerSelfTest.startStress(
                                                context.getSource(), "standard",
                                                DoubleArgument.getDouble(context, "maxP95Mspt")))))
                        .then(Commands.literal("raid")
                                .executes(context -> ZoltraakServerSelfTest.startStress(context.getSource(), "raid"))
                                .then(Commands.argument("maxP95Mspt", DoubleArgument.doubleArg(1.0d, 1000.0d))
                                        .executes(context -> ZoltraakServerSelfTest.startStress(
                                                context.getSource(), "raid",
                                                DoubleArgument.getDouble(context, "maxP95Mspt")))))));
    }

    private static int spawnGargantua(CommandSourceStack source) {
        ServerLevel serverLevel = source.getLevel();
        if (serverLevel == null) {
            return 0;
        }

        Vec3 pos;
        LivingEntity caster = null;
        Vec3 spinAxis = new Vec3(0.22d, 0.96d, 0.15d).normalize();
        if (source.getEntity() instanceof ServerPlayer player) {
            caster = player;
            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getViewVector(1.0f);

            // Crosshair line-of-sight raycast (respects configured Gargantua castRange)
            double castRange = ZoltraakCinematicConfig.getGargantuaCastRange();
            HitResult hit = serverLevel.clip(new ClipContext(
                    eye, eye.add(look.scale(castRange)),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));

            if (hit.getType() != HitResult.Type.MISS) {
                Vec3 hitPos = hit.getLocation();
                double hitDist = eye.distanceTo(hitPos);
                Direction face = (hit instanceof BlockHitResult bhr) ? bhr.getDirection() : Direction.UP;
                if (face == Direction.UP) {
                    pos = hitPos.add(0.0d, Math.clamp(hitDist * 0.22d, 2.5d, 8.5d), 0.0d);
                } else if (face == Direction.DOWN) {
                    pos = hitPos.subtract(0.0d, 2.5d, 0.0d);
                } else {
                    pos = eye.add(look.scale(Math.max(2.0d, hitDist - 3.5d)));
                }
            } else {
                pos = eye.add(look.scale(castRange * (44.0d / 56.0d)));
            }

            // Line of sight safeguard
            HitResult los = serverLevel.clip(new ClipContext(
                    eye, pos,
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            if (los.getType() != HitResult.Type.MISS) {
                pos = eye.add(look.scale(Math.max(1.5d, eye.distanceTo(los.getLocation()) - 1.5d)));
            }

            spinAxis = GargantuaSpell.computeSpinAxis(eye, look, pos);
        } else {
            pos = source.getPosition().add(0.0d, 22.0d, 0.0d);
        }

        float spellPower = (caster != null)
                ? ModCinematicSpells.GARGANTUA.get().getSpellPower(1, caster)
                : 500.0f;

        int lifetimeTicks = ZoltraakCinematicConfig.getGargantuaLifetimeTicks();
        GargantuaEntity blackHole = new GargantuaEntity(serverLevel, caster, pos, spinAxis, spellPower, lifetimeTicks);
        serverLevel.addFreshEntity(blackHole);

        source.sendSuccess(() -> Component.literal("§d[Zoltraak Cinematic] §fManifested Astral Singularity!"), true);
        return 1;
    }
}
