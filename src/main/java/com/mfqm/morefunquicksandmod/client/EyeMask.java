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

    private static java.lang.ref.WeakReference<net.minecraft.client.player.LocalPlayer> owner = new java.lang.ref.WeakReference<>(null);
    private static Identifier activeSkin;
    private static EyeMask active = NONE;

    static void tick(net.minecraft.client.player.LocalPlayer player) {
        var skin = player.getSkin().body().texturePath();
        if (owner.get() == player && skin.equals(activeSkin)) return;
        owner = new java.lang.ref.WeakReference<>(player);
        activeSkin = skin;
        active = read(skin);
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
                new com.mfqm.morefunquicksandmod.network.ModNetworking.EyeSelection(active.base, active.outer));
    }

    static EyeMask visible(net.minecraft.world.entity.Entity entity) {
        var state = com.mfqm.morefunquicksandmod.gameplay.QuicksandPhysics.state(entity);
        if (state.eyesCovered || state.coatingLevel <= 0) return NONE;
        if (entity == owner.get()) return active;
        var remote = entity.getData(com.mfqm.morefunquicksandmod.registry.ModAttachmentTypes.EYE_SELECTION.get());
        return new EyeMask(remote.base(), remote.outer());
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
            activeSkin = null;
            return true;
        } catch (IOException e) {
            MFQM.LOGGER.warn("Cannot save eye selections", e);
            return false;
        }
    }
}
