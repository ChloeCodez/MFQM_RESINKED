package com.mfqm.morefunquicksandmod.client;

import com.mfqm.morefunquicksandmod.MFQM;
import com.mfqm.morefunquicksandmod.gameplay.QuicksandPhysics;
import com.mfqm.morefunquicksandmod.registry.ModAttachmentTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.world.entity.player.PlayerModelPart;
import com.mfqm.morefunquicksandmod.ModConfig;

/** Observer logging and opt-in visual checks in isolated test instances. */
final class EyeSyncChecks {
    private static int frame;
    private static String last = "";

    // Driven by a local test harness only. Use actual screen events and vanilla hat updates.
    private static void visual(Minecraft game) {
        if (++frame % 4 != 0 || game.player == null) return;
        var file = game.gameDirectory.toPath().resolve("eye-check.txt");
        if (!java.nio.file.Files.isRegularFile(file)) return;
        String step;
        try { step = java.nio.file.Files.readString(file).trim(); }
        catch (java.io.IOException ignored) { return; }
        if (step.isEmpty() || step.equals(last)) return;
        last = step;
        var action = step.substring(step.indexOf('-')+1);
        switch (action) {
            case "base", "outer", "clear" -> {
                var editor = new EyeScreen(game.player.getSkin().body().texturePath());
                game.setScreen(editor);
                int cell = Math.clamp((editor.height-94)/8,6,24);
                int mid = editor.width/2, top = (editor.height-8*cell)/2;
                if (action.equals("outer")) click(editor,mid-70,top-16);
                if (action.equals("clear")) click(editor,mid-85,top+8*cell+30);
                else for (int x : action.equals("base") ? new int[]{1,2} : new int[]{5,6})
                    click(editor,mid-8*cell-10+x*cell+cell/2,top+4*cell+cell/2);
            }
            case "save" -> {
                if (game.screen instanceof EyeScreen editor) {
                    int cell = Math.clamp((editor.height-94)/8,6,24);
                    click(editor,editor.width/2+92,(editor.height-8*cell)/2+8*cell+30);
                }
            }
            case "on", "off" -> {
                game.options.setModelPart(PlayerModelPart.HAT,action.equals("on"));
                game.options.broadcastOptions();
            }
            case "flat", "detail" -> {
                game.options.hideGui = true;
                game.options.fov().set(35);
                ModConfig.CLIENT.glueCoating3d.set(action.equals("detail"));
            }
            case "shot" -> {
                if (!step.matches("[0-9]+-shot")) return;
                net.minecraft.client.Screenshot.grab(game.gameDirectory,step+".png",game.getMainRenderTarget(),1,
                        message -> MFQM.LOGGER.info("MFQM_EYE_SHOT {}",step));
            }
            default -> { return; }
        }
        MFQM.LOGGER.info("MFQM_EYE_STEP {}",step);
    }

    private static void click(EyeScreen editor, int x, int y) {
        var e = new MouseButtonEvent(x,y,new MouseButtonInfo(0,0));
        editor.mouseClicked(e,false);
        editor.mouseReleased(e);
    }

    private static String previous = "";
    static void tick(Minecraft game) {
        if (game.level == null) return;
        if (Boolean.getBoolean("mfqm.eyeVisualChecks")) visual(game);
        var result = new StringBuilder();
        for (var player : game.level.players()) {
            var synced = player.getData(ModAttachmentTypes.EYE_SELECTION.get());
            var state = QuicksandPhysics.state(player);
            var shown = EyeMask.visible(player);
            result.append(player.getScoreboardName()).append("=").append(synced.base()).append(",")
                    .append(synced.outer()).append(" immersed=").append(state.eyesCovered)
                    .append(" rescue=").append(state.rescueTicks > 0)
                    .append(" visible=").append(shown.base()).append(",").append(shown.outer())
                    .append(" hat=").append(player.isModelPartShown(PlayerModelPart.HAT))
                    .append(" coating=").append(state.coatingLevel).append(" ");
        }
        if (!previous.contentEquals(result)) {
            previous = result.toString();
            MFQM.LOGGER.info("MFQM_EYE_OBSERVER {}",previous);
        }
    }
}
