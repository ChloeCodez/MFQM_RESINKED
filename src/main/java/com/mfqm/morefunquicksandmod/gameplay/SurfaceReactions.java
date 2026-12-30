package com.mfqm.morefunquicksandmod.gameplay;

import com.mfqm.morefunquicksandmod.block.LegacyStateBlock;
import com.mfqm.morefunquicksandmod.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;

/** Server-side surface changes only. Motion, suction and capture use their own state and RNG. */
final class SurfaceReactions {
    private SurfaceReactions() {}

    static void contact(ServerLevel level, LivingEntity body, QuicksandPhysics.Contact contact, SinkingState state) {
        var material = contact.material();
        switch (material) {
            case SINKING_CLAY, MIRE, MORASS, WAX, BROWN_CLAY, WET_PEAT -> {}
            default -> { return; }
        }
        // The physics probe can point at the bottom of a column. Disturb the highest touched cell.
        int y = Math.min((int)contact.surface() - 1, (int)Math.floor(Math.nextDown(body.getBoundingBox().maxY)));
        var pos = contact.pos().atY(y);
        boolean tracked = Double.isFinite(state.previousX);
        double dx = body.getX() - (tracked ? state.previousX : body.xo);
        double dz = body.getZ() - (tracked ? state.previousZ : body.zo);
        double dy = body.getY() - (tracked ? state.previousY : body.yo);
        boolean player = body instanceof Player;
        boolean turned = !player && tracked && body.getYRot() != state.previousYaw;
        boolean jumping = dy > .2 || body.isJumping() ||
                (state.inputTick != Long.MIN_VALUE && level.getGameTime() - state.inputTick < 10 && state.jumpInput);
        react(level, pos, material, pos.getY() + 1 - body.getY(), player,
                Math.max(Math.abs(dx), Math.abs(dz)), Math.hypot(dx,dz), turned, jumping,
                Math.min(dy, body.getDeltaMovement().y), level.getGameTime(), level.random);
    }

    static void react(ServerLevel level, BlockPos pos, SinkingMaterial material, double depth, boolean player,
                      double axisSpeed, double speed, boolean turned, boolean jumping, double vertical,
                      long tick, RandomSource random) {
        var block = level.getBlockState(pos);
        if (!block.is(ModBlocks.byId(material.id))) return;
        int v = MediumReactions.variant(block);
        double clearance = (player ? 1.62 : 1.5) - depth;
        if (material == SinkingMaterial.WAX) {
            int period = waxPeriod(level, pos, Math.max(0, clearance + (player ? 1.5 : 0)));
            if (tick % period != 0) return;
            v = Math.min(15, v + 1);
            set(level, pos, block, v);
            var below = level.getBlockState(pos.below());
            if (below.is(block.getBlock()) && MediumReactions.variant(below) < v * 2 / 3)
                set(level, pos.below(), below, MediumReactions.variant(below) + 1);
            spread(level, pos, material, v, random);
            return;
        }

        boolean clay = material == SinkingMaterial.SINKING_CLAY;
        boolean intact = clay && v <= 4;
        boolean moving = !intact && (turned || axisSpeed > (material == SinkingMaterial.MIRE ? .01 : .0015));
        jumping &= !intact;
        int interval = (int)Math.max(16, 32 / (1 + speed * 10));
        if (material == SinkingMaterial.MORASS) interval /= 2;
        int factor = switch (material) {
            case SINKING_CLAY -> 1 + (Math.min(v, 12) - 4) / 2;
            case MIRE -> 1 + Math.min(v * 2, 12);
            case MORASS -> 1 + v / 3;
            case WET_PEAT -> 4;
            default -> 2;
        };
        boolean splash = vertical < (intact ? -.5 : -.1 / Math.max(1, factor / 2.0));
        boolean submerged = clearance > 0 && clearance < (clay ? 1.35 : 1.2);
        boolean eligible = tick % 128 == 0 || moving && tick % interval == 0 ||
                jumping && tick % 8 == 0 || splash || intact && submerged;
        boolean still = !moving && !jumping && !splash;
        if (eligible) {
            switch (material) {
                case BROWN_CLAY, WET_PEAT -> {
                    if (random.nextInt(5) == 0) {
                        int base = material == SinkingMaterial.WET_PEAT ? 1 : v > 3 ? 4 : 0;
                        set(level, pos, block, base + random.nextInt(4));
                    }
                }
                case MORASS -> {
                    if (v > 0 && (depth > .6 || v > 6 || v > 4 && random.nextInt(20 - v) == 0)) {
                        breakMorass(level, pos, block);
                        if (v < 9) spread(level, pos, material, 9, random);
                    }
                }
                case MIRE -> {
                    if (tick % 32 == 0 || submerged) {
                        if (v == 15) v = 13;
                        else if (random.nextInt(1 + v / 2) == 0 || v < 2 || still) v++;
                        set(level, pos, block, v);
                    }
                    spread(level, pos, material, v, random);
                }
                case SINKING_CLAY -> {
                    if (v == 15) v = 13;
                    else if (intact && submerged && random.nextInt(10) == 0 || splash ||
                            !intact && (random.nextInt(1 + factor / 2) == 0 || v < 7 || still))
                        v = Math.max(5, v + 1);
                    set(level, pos, block, v);
                    spread(level, pos, material, v, random);
                }
                default -> {}
            }
        }
        // The original has a separate chance for a shallow, intact crust to give way.
        if (intact && v < 5 && clearance >= (player ? 1.475 : 1.35)
                && random.nextInt(100 + (int)Math.min(speed, 1000) * 1000) == 0)
            set(level, pos, block, Math.max(5, MediumReactions.variant(level.getBlockState(pos)) + 1));
    }

    private static int waxPeriod(ServerLevel level, BlockPos pos, double clearance) {
        // Approximate the old altitude lapse rate using the local biome and block light.
        float temp = level.getBiome(pos).value().getBaseTemperature() - Math.max(0, pos.getY() - 64) * .05f / 30;
        if (level.getBrightness(LightLayer.BLOCK, pos) > 11) temp = Math.min(temp + 1, 2);
        return waxInterval(clearance, temp);
    }

    static int waxInterval(double clearance, float temp) {
        int heat = temp < .1f ? 1 : temp < .3f ? 2 : temp < .85f ? 3 : temp < 1.5f ? 4 : temp < 3 ? 5 : 3;
        return Math.max(1, (int)((clearance * 100 + 300) / heat));
    }

    private static void breakMorass(ServerLevel level, BlockPos pos, BlockState block) {
        if (MediumReactions.variant(block) < 9) set(level, pos, block, 9);
        else level.setBlock(pos, MediumReactions.block("mire", 10), 3);
    }

    private static void set(ServerLevel level, BlockPos pos, BlockState block, int value) {
        if (MediumReactions.variant(block) != value)
            level.setBlock(pos, block.setValue(LegacyStateBlock.VARIANT, value), block.is(ModBlocks.byId("wax")) ? 2 : 3);
    }

    private static void spread(ServerLevel level, BlockPos pos, SinkingMaterial material, int v, RandomSource random) {
        // The legacy 3x3 loop also rolls the center, including a possible second Morass break.
        for (int z = -1; z <= 1; z++) for (int x = -1; x <= 1; x++) {
            boolean diagonal = x != 0 && z != 0;
            int odds = switch (material) {
                case MIRE -> diagonal ? 4 : 2;
                case WAX -> diagonal ? 3 : 2;
                default -> diagonal ? 6 : 4;
            };
            if (random.nextInt(odds) != 0) continue;
            var at = pos.offset(x, 0, z);
            if (!level.hasChunkAt(at)) continue;
            var other = level.getBlockState(at);
            if ((material == SinkingMaterial.MIRE || material == SinkingMaterial.MORASS)
                    && other.is(ModBlocks.byId("morass"))) {
                breakMorass(level, at, other);
            } else if (other.is(ModBlocks.byId(material.id))) {
                int target = material == SinkingMaterial.WAX ? v : v / 2;
                if (diagonal) target /= 2;
                if (material == SinkingMaterial.SINKING_CLAY) target = Math.max(5, target);
                if (target > MediumReactions.variant(other)) set(level, at, other, target);
            }
        }
    }
}
