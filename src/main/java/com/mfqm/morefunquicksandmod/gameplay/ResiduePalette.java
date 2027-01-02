package com.mfqm.morefunquicksandmod.gameplay;

/** Unlit residue colours shared by coatings, footprints and strands. */
public final class ResiduePalette {
    private ResiduePalette() {}

    public static int rgb(String material) {
        return switch (material) {
            case "dry_quicksand" -> 0xd8d098;
            case "soft_quicksand" -> 0x74654e;
            case "quicksand" -> 0xc6be88;
            case "jungle_quicksand" -> 0x453311;
            case "wet_peat" -> 0x372a20;
            case "brown_clay" -> 0xa37e58;
            case "mineral_clay" -> 0x7a8081;
            case "sinking_clay" -> 0x8e8b84;
            case "wax" -> 0xceba5c;
            case "liquid_mire", "stable_liquid_mire" -> 0x423424;
            case "sinking_slime" -> 0x699964;
            case "mucus" -> 0xd8d590;
            case "mire" -> 0x3e2f21;
            case "tangleroot_moss" -> 0x767c53;
            case "tar" -> 0x2a2421;
            case "larvae" -> 0x918870;
            case "swallowing_flesh", "meat" -> 0xeb716c;
            case "slurry" -> 0x72432f;
            case "soft_gravel" -> 0x7e613c;
            case "honey" -> 0xd7831c;
            case "liquid_chocolate", "chocolate" -> 0x481c0c;
            default -> 0x5b493c;
        };
    }

    /** Match the average of the neutral glue mask multiplied by the dye. */
    public static int glueRgb(int dye) {
        return ((dye >> 16 & 255)*237+127)/255 << 16
                | ((dye >> 8 & 255)*237+127)/255 << 8
                | ((dye & 255)*239+127)/255;
    }
}
