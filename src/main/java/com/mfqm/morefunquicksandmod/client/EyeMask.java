package com.mfqm.morefunquicksandmod.client;

import com.mfqm.morefunquicksandmod.MFQM;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Properties;
import net.minecraft.resources.Identifier;
import net.neoforged.fml.loading.FMLPaths;

/** One bit per face texel, row-major from the top left as viewed from outside. */
record EyeMask(long base, long outer) {
    static final EyeMask NONE = new EyeMask(0, 0);
    private static final Properties profiles = new Properties();
    private static final java.nio.file.Path file = FMLPaths.CONFIGDIR.get().resolve("mfqm-eyes.properties");
    static {
        if (Files.exists(file)) {
            try (var input = Files.newInputStream(file)) { profiles.load(input); }
            catch (IOException | IllegalArgumentException e) { MFQM.LOGGER.warn("Cannot read eye selections", e); }
        }
    }

    static boolean clear(long bits, double u, double v) {
        if (bits == 0 || u < 8 || u >= 16 || v < 8 || v >= 16) return false;
        return (bits & (1L << (((int)v - 8) * 8 + (int)u - 8))) != 0;
    }

    static EyeMask read(Identifier skin) {
        String value = profiles.getProperty(skin.toString());
        if (value == null) return NONE;
        String[] parts = value.split(",");
        if (parts.length != 2) return NONE;
        try { return new EyeMask(Long.parseLong(parts[0]), Long.parseLong(parts[1])); }
        catch (NumberFormatException ignored) { return NONE; }
    }

    boolean save(Identifier skin) {
        Properties next = new Properties();
        next.putAll(profiles);
        if (equals(NONE)) next.remove(skin.toString());
        else next.setProperty(skin.toString(), base + "," + outer);
        try {
            var tmp = Files.createTempFile(file.getParent(), "mfqm-eyes", ".tmp");
            try {
                try (var output = Files.newOutputStream(tmp)) { next.store(output, "MFQM face pixels"); }
                Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } finally { Files.deleteIfExists(tmp); }
            profiles.clear();
            profiles.putAll(next);
            return true;
        } catch (IOException e) {
            MFQM.LOGGER.warn("Cannot save eye selections", e);
            return false;
        }
    }
}
