package com.mfqm.morefunquicksandmod.client;

import com.mfqm.morefunquicksandmod.MFQM;
import com.mfqm.morefunquicksandmod.gameplay.MediumReactions;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;

/** Installed-client regression checks for the original metadata and side lookup tables. */
final class LegacyTextureChecks {
    private static final String[] IDS = {"soft_quicksand", "brown_clay", "moor", "tangleroot_moss",
            "blossom", "blossom_slab", "meat_wall", "wax_wood", "moor_grass"};
    // Original side order is down, up, north, south, west, east. Meat slot 10 names Meat11.
    private static final String[] MEAT = {"000000","096666","110804","330480","558040","774008",
            "669048","220984","448490","884809","B00000","999999"};

    private static String expected(String id, int v, Direction face) {
        int side = face.get3DDataValue();
        boolean end = side < 2;
        String root = "mfqm:blocks/";
        return switch (id) {
            case "soft_quicksand" -> root + "softquicksand" + (v == 0 ? 1 : v == 1 ? 0 : 2);
            case "brown_clay" -> root + (v < 4 ? "brown_clay" + v : "mineral_clay" + Math.min(3, v - 4));
            case "moor" -> root + "moor0";
            case "tangleroot_moss" -> root + (!end && (v == 0 || v == 2 || v == 3) ? "moss_front" : "moss_up");
            case "moor_grass" -> switch (v) {
                case 3,4 -> root + "bog_grass";
                case 5 -> root + "bog_grass_cberry";
                default -> "minecraft:block/short_grass";
            };
            case "blossom" -> root + "blossom" + switch (v) {
                case 0,11 -> end ? 3 : 2;
                case 1 -> end ? 5 : 4;
                case 2,6 -> end ? 5 : face == Direction.NORTH ? 2 : 4;
                case 3,7 -> end ? 5 : face == Direction.EAST ? 2 : 4;
                case 4,8 -> end ? 5 : face == Direction.SOUTH ? 2 : 4;
                case 5,9 -> end ? 5 : face == Direction.WEST ? 2 : 4;
                default -> 0;
            };
            case "blossom_slab" -> root + "blossom" + switch (v) {
                case 0 -> end ? 3 : 2;
                case 1,2,3,4,5 -> end ? (side == 0 ? 3 : 0) : (v == 5 ? 7 : 1);
                default -> 3;
            };
            case "meat_wall" -> root + "meat" + Character.digit(MEAT[Math.min(v,11)].charAt(side),16);
            case "wax_wood" -> {
                if (end) yield "minecraft:block/jungle_log_top";
                boolean wax = switch (face) {
                    case SOUTH -> v == 0 || v == 4;
                    case WEST -> v == 1 || v == 5;
                    case NORTH -> v == 2 || v == 6;
                    case EAST -> v == 3 || v == 7;
                    default -> false;
                };
                yield wax ? root + "waxtree" + (v < 4 ? 0 : 1) : "minecraft:block/jungle_log";
            }
            default -> throw new IllegalArgumentException(id);
        };
    }

    static void verify(Minecraft game) {
        int count = 0;
        var random = RandomSource.create(35);
        for (String id : IDS) for (int v = 0; v < 16; v++) {
            var state = MediumReactions.block(id,v);
            var parts = game.getBlockRenderer().getBlockModel(state).collectParts(random);
            var quads = new java.util.ArrayList<net.minecraft.client.renderer.block.model.BakedQuad>();
            for (var part : parts) {
                quads.addAll(part.getQuads(null));
                for (var face : Direction.values()) quads.addAll(part.getQuads(face));
            }
            boolean grass = id.equals("moor_grass");
            if (quads.size() != (grass ? 4 : 6)) throw new IllegalStateException("Unexpected geometry " + state);
            for (var quad : quads) {
                var texture = quad.sprite().contents().name().toString();
                if (!expected(id,v,quad.direction()).equals(texture)
                        || grass && quad.isTinted() != (v < 3 || v > 5))
                    throw new IllegalStateException("Texture mismatch " + state + " " + quad.direction() + " " + texture);
                count++;
            }
        }
        MFQM.LOGGER.info("MFQM_TEXTURE_TABLES_COMPLETE quads={}",count);
    }

    static void preview(ServerPlayer player, int view) {
        var level = player.level();
        var origin = new BlockPos(148 + view * 22,253,0);
        for (int x=-8;x<=8;x++) for (int z=-3;z<=10;z++)
            level.setBlock(origin.offset(x,-1,z),Blocks.STONE.defaultBlockState(),2);
        int[][] variants = {{0,1,2},{0,1,2,3,4,5,6,7},{0,1,5,8},{1,4,0,3},
                {0,1,2,3,4,5,10},{0,1,5},{0,1,2,3,4,5,6,7,8,9,10},{0,1,2,3,4,5,6,7},{0,1,2,3,4,5}};
        int[][] rows = {{1,0,2},{6,4,5},{7,3,8}};
        for (int r=0;r<3;r++) {
            int index = rows[view][r];
            int[] values = variants[index];
            for (int i=0;i<values.length;i++) {
                int v = values[i];
                var at = origin.offset(i-values.length/2,index==3 && (v==0 || v==3) ? 1 : 0,2*r);
                level.setBlock(at,MediumReactions.block(IDS[index],v),2);
            }
        }
        level.setBlock(origin.offset(0,3,9),Blocks.BARRIER.defaultBlockState(),3);
        player.teleportTo(level,origin.getX()+.5,257,9.5,java.util.Set.of(),180,35,false);
    }
}
