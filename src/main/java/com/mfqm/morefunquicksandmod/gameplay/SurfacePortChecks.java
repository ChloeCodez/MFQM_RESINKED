package com.mfqm.morefunquicksandmod.gameplay;

import java.util.LinkedHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import static com.mfqm.morefunquicksandmod.gameplay.SinkingMaterial.*;
import static com.mfqm.morefunquicksandmod.gameplay.MediumReactions.*;

/** Developer-only checks using real level writes and an isolated RNG, without advancing the world clock. */
public final class SurfacePortChecks {
    private SurfacePortChecks() {}

    private static void check(boolean ok, String detail) {
        if (!ok) throw new IllegalStateException("Surface check failed: " + detail);
    }

    private static void impact(ServerLevel level, BlockPos p, SinkingMaterial m, RandomSource rng) {
        SurfaceReactions.react(level, p, m, .8, true, 0, 0, false, false, -.7, 0, rng);
    }

    static void verify(ServerLevel level, BlockPos p) {
        var old = new LinkedHashMap<BlockPos, BlockState>();
        var rng = RandomSource.create(137);
        for (var at : BlockPos.betweenClosed(p.offset(-1,-1,-1), p.offset(1,2,1))) {
            check(level.hasChunkAt(at), "loaded fixture");
            old.put(at.immutable(), level.getBlockState(at));
        }
        var pig = EntityType.PIG.create(level, EntitySpawnReason.TRIGGERED);
        try {
            for (var at : old.keySet()) level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
            // Run the normal entity tick, with feet in the lower block and body crossing the surface.
            level.setBlock(p.below(), block("sinking_clay", 0), 2);
            level.setBlock(p, block("sinking_clay", 2), 2);
            pig.setPos(p.getX()+.5, p.getY()-.1, p.getZ()+.5);
            QuicksandPhysics.state(pig).previousX = pig.getX();
            QuicksandPhysics.state(pig).previousZ = pig.getZ();
            QuicksandPhysics.state(pig).previousY = pig.getY()+.8;
            QuicksandPhysics.tick(pig,level);
            check(variant(level.getBlockState(p)) == 5 && variant(level.getBlockState(p.below())) == 0, "mob splash breaks exposed clay");
            level.setBlock(p.east(), block("sinking_clay", 0), 2);
            level.setBlock(p.north().west(), block("sinking_clay", 0), 2);
            for (int i=0; i<96; i++) {
                int before = variant(level.getBlockState(p));
                impact(level,p,SINKING_CLAY,rng);
                check(variant(level.getBlockState(p)) == (before == 15 ? 13 : before+1), "clay progression and reset");
            }
            check(variant(level.getBlockState(p.east())) >= 5 && variant(level.getBlockState(p.north().west())) == 5, "clay spread");
            level.setBlock(p,block("mire",0),2);
            level.setBlock(p.north(),block("morass",1),2);
            level.setBlock(p.south().east(),block("mire",0),2);
            SurfaceReactions.react(level,p,MIRE,.8,true,.1,.1,false,false,0,16,rng);
            check(variant(level.getBlockState(p)) == 1, "moving mire");
            SurfaceReactions.react(level,p,MIRE,.8,true,0,0,false,true,0,24,rng);
            check(variant(level.getBlockState(p)) == 2, "jumping mire");
            for (int i=2; i<98; i++) {
                int before = variant(level.getBlockState(p));
                SurfaceReactions.react(level,p,MIRE,.1,true,0,0,false,false,0,128,rng);
                check(variant(level.getBlockState(p)) == (before == 15 ? 13 : before+1), "mire progression and reset");
            }
            check(level.getBlockState(p.north()).equals(block("mire",10)) && variant(level.getBlockState(p.south().east())) == 3, "mire spread and conversion");
            level.setBlock(p,block("morass",0),2);
            impact(level,p,MORASS,rng);
            check(variant(level.getBlockState(p)) == 0, "stable morass");
            level.setBlock(p.west(),block("morass",1),2);
            boolean disturbed = false;
            for (int i=0; i<64; i++) {
                level.setBlock(p,block("morass",2),2);
                impact(level,p,MORASS,rng);
                if (level.getBlockState(p).equals(block("morass",9))) {
                    disturbed = true;
                    impact(level,p,MORASS,rng);
                }
                check(level.getBlockState(p).equals(block("mire",10)), "morass conversion");
            }
            check(disturbed && level.getBlockState(p.west()).equals(block("mire",10)), "morass intermediate and spread");
            check(SurfaceReactions.waxInterval(1,0) == 400 && SurfaceReactions.waxInterval(1,.1f) == 200 &&
                    SurfaceReactions.waxInterval(1,.3f) == 133 && SurfaceReactions.waxInterval(1,.85f) == 100 &&
                    SurfaceReactions.waxInterval(1,1.5f) == 80, "wax temperature thresholds");
            for (var at : new BlockPos[]{p,p.below(),p.east(),p.east().north()}) level.setBlock(at,block("wax",0),2);
            SurfaceReactions.react(level,p,WAX,.8,true,0,0,false,false,0,1,rng);
            check(variant(level.getBlockState(p)) == 0, "wax interval");
            for (int i=0; i<96; i++) impact(level,p,WAX,rng);
            check(variant(level.getBlockState(p)) == 15 && variant(level.getBlockState(p.below())) == 10 &&
                    variant(level.getBlockState(p.east())) == 15 && variant(level.getBlockState(p.east().north())) == 7, "wax spread");
            level.setBlock(p.below(),Blocks.STONE.defaultBlockState(),2);
            impact(level,p,WAX,rng);
            check(level.getBlockState(p.below()).is(Blocks.STONE), "wax respects substrate");
            for (int base : new int[]{0,4,1}) {
                var m = base == 1 ? WET_PEAT : BROWN_CLAY;
                level.setBlock(p,block(m.id,base),2);
                int seen = 0;
                for (int i=0; i<256; i++) {
                    int before = variant(level.getBlockState(p));
                    SurfaceReactions.react(level,p,m,.4,true,0,0,false,false,0,1,rng);
                    check(variant(level.getBlockState(p)) == before, "quiet tick");
                    impact(level,p,m,rng);
                    int offset = variant(level.getBlockState(p))-base;
                    check(offset >= 0 && offset < 4, "texture family");
                    seen |= 1 << offset;
                }
                check(seen == 15, "all four textures");
            }
        } finally {
            pig.discard();
            old.forEach((at,state) -> level.setBlock(at,state,2));
        }
    }

    /** Two screenshots of the same cells, before and after deterministic contact pulses. */
    public static void scene(ServerLevel level, BlockPos origin, boolean disturb) {
        var media = new SinkingMaterial[]{SINKING_CLAY,MIRE,MORASS,WAX,BROWN_CLAY,BROWN_CLAY,WET_PEAT};
        int[] initial = {0,0,2,0,0,4,0};
        var rng = RandomSource.create(73);
        for (int i=0; i<media.length; i++) {
            var at = origin.west(i);
            var m = media[i];
            if (!disturb) {
                level.setBlock(at,block(m.id,initial[i]),3);
                continue;
            }
            for (int n=0; n<256; n++) {
                impact(level,at,m,rng);
                int v = variant(level.getBlockState(at));
                if (v >= switch (i) { case 0 -> 7; case 1 -> 3; case 2 -> 9; case 3 -> 12; default -> initial[i]+1; }
                        && !(m == WET_PEAT && v == 4)) break;
            }
        }
    }
}
