// Copyright (c) 2026 Aling7788565. All Rights Reserved.
package com.frierenflight.zoltraakcinematic.command;

import com.frierenflight.zoltraakcinematic.entity.GargantuaEntity;
import com.frierenflight.zoltraakcinematic.qa.ZoltraakServerSelfTest;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public class GargantuaCommands {

    public static void register() {
        NeoForge.EVENT_BUS.addListener(GargantuaCommands::onRegisterCommands);
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        dispatcher.register(Commands.literal("singularity")
                .requires(source -> source.hasPermission(2))
                .executes(context -> spawnGargantua(context.getSource())));

        dispatcher.register(Commands.literal("gargantua")
                .requires(source -> source.hasPermission(2))
                .executes(context -> spawnGargantua(context.getSource())));

        dispatcher.register(Commands.literal("zoltraak")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("singularity")
                        .executes(context -> spawnGargantua(context.getSource())))
                .then(Commands.literal("gargantua")
                        .executes(context -> spawnGargantua(context.getSource())))
                .then(Commands.literal("selftest")
                        .requires(source -> source.hasPermission(4))
                        .executes(context -> ZoltraakServerSelfTest.startSelfTest(context.getSource())))
                .then(Commands.literal("stress")
                        .requires(source -> source.hasPermission(4))
                        .executes(context -> ZoltraakServerSelfTest.startStress(context.getSource(), "standard"))
                        .then(Commands.literal("standard")
                                .executes(context -> ZoltraakServerSelfTest.startStress(context.getSource(), "standard"))
                                .then(Commands.argument("maxP95Mspt", DoubleArgumentType.doubleArg(1.0d, 1000.0d))
                                        .executes(context -> ZoltraakServerSelfTest.startStress(
                                                context.getSource(), "standard",
                                                DoubleArgumentType.getDouble(context, "maxP95Mspt")))))
                        .then(Commands.literal("raid")
                                .executes(context -> ZoltraakServerSelfTest.startStress(context.getSource(), "raid"))
                                .then(Commands.argument("maxP95Mspt", DoubleArgumentType.doubleArg(1.0d, 1000.0d))
                                        .executes(context -> ZoltraakServerSelfTest.startStress(
                                                context.getSource(), "raid",
                                                DoubleArgumentType.getDouble(context, "maxP95Mspt")))))));
    }

    private static int spawnGargantua(CommandSourceStack source) {
        if (!(source.getLevel() instanceof ServerLevel serverLevel)) return 0;

        Vec3 pos;
        LivingEntity caster = null;
        Vec3 spinAxis = new Vec3(0.22d, 0.96d, 0.15d).normalize();
        if (source.getEntity() instanceof ServerPlayer player) {
            caster = player;
            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getViewVector(1.0f);

            // Crosshair line-of-sight raycast (respects configured Gargantua castRange)
            double castRange = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getGargantuaCastRange();
            net.minecraft.world.phys.HitResult hit = serverLevel.clip(new net.minecraft.world.level.ClipContext(
                    eye, eye.add(look.scale(castRange)),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, player));

            if (hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                Vec3 hitPos = hit.getLocation();
                double hitDist = eye.distanceTo(hitPos);
                net.minecraft.core.Direction face = (hit instanceof net.minecraft.world.phys.BlockHitResult bhr) ? bhr.getDirection() : net.minecraft.core.Direction.UP;
                if (face == net.minecraft.core.Direction.UP) {
                    pos = hitPos.add(0, net.minecraft.util.Mth.clamp(hitDist * 0.22d, 2.5d, 8.5d), 0);
                } else if (face == net.minecraft.core.Direction.DOWN) {
                    pos = hitPos.subtract(0, 2.5d, 0);
                } else {
                    pos = eye.add(look.scale(Math.max(2.0d, hitDist - 3.5d)));
                }
            } else {
                pos = eye.add(look.scale(castRange * (44.0d / 56.0d)));
            }

            // Line of sight safeguard
            net.minecraft.world.phys.HitResult los = serverLevel.clip(new net.minecraft.world.level.ClipContext(
                    eye, pos,
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, player));
            if (los.getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
                pos = eye.add(look.scale(Math.max(1.5d, eye.distanceTo(los.getLocation()) - 1.5d)));
            }

            spinAxis = com.frierenflight.zoltraakcinematic.spell.GargantuaSpell.computeSpinAxis(eye, look, pos);
        } else {
            pos = source.getPosition().add(0, 22.0d, 0);
        }

        float spellPower = 500.0f;
        if (caster != null) {
            var schoolHolder = com.frierenflight.zoltraakcinematic.registry.ModCinematicSchools.BLACK_HOLE;
            if (schoolHolder != null && schoolHolder.isBound()) {
                spellPower = (float) (500.0 * schoolHolder.get().getPowerFor(caster));
            }
        }

        int lifetimeTicks = com.frierenflight.zoltraakcinematic.config.ZoltraakCinematicConfig.getGargantuaLifetimeTicks();
        GargantuaEntity blackHole = new GargantuaEntity(serverLevel, caster, pos, spinAxis, spellPower, lifetimeTicks);
        serverLevel.addFreshEntity(blackHole);

        source.sendSuccess(() -> Component.literal("§d[Zoltraak Cinematic] §fManifested Astral Singularity!"), true);
        return 1;
    }
}
