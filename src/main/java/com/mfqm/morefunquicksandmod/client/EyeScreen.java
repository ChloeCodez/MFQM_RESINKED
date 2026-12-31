package com.mfqm.morefunquicksandmod.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

final class EyeScreen extends Screen {
    private final Identifier skin;
    private final long[] bits;
    private int layer, cell, left, top;
    private boolean combined = true, erase, painting, failed;

    private static Component label(String key) { return Component.translatable("mfqm.eyes." + key); }

    EyeScreen(Identifier skin) {
        super(label("title"));
        this.skin = skin;
        var saved = EyeMask.read(skin);
        bits = new long[]{saved.base(), saved.outer()};
    }

    @Override protected void init() {
        cell = Math.clamp((height - 94) / 8, 6, 24);
        left = width / 2 - 8 * cell - 10;
        top = (height - 8 * cell) / 2;
        int x = width / 2 - 134;
        addRenderableWidget(Button.builder(label(layer == 0 ? "base" : "outer"), b -> {
            layer ^= 1;
            b.setMessage(label(layer == 0 ? "base" : "outer"));
        }).bounds(x,top-26,130,20).build());
        addRenderableWidget(Button.builder(label(combined ? "both" : "solo"), b -> {
            combined = !combined;
            b.setMessage(label(combined ? "both" : "solo"));
        }).bounds(x+138,top-26,130,20).build());
        int y = top + 8 * cell + 20;
        addRenderableWidget(Button.builder(label("clear"), b -> bits[layer]=0).bounds(x,y,96,20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose()).bounds(x+100,y,82,20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> {
            if (new EyeMask(bits[0],bits[1]).save(skin)) onClose();
            else failed = true;
        }).bounds(x+186,y,82,20).build());
    }

    private int index(double x, double y) {
        if (x < left || y < top || x >= left+8*cell || y >= top+8*cell) return -1;
        return (int)(x-left)/cell + 8*((int)(y-top)/cell);
    }

    private void paint(int i) {
        if (erase) bits[layer] &= ~(1L << i);
        else bits[layer] |= 1L << i;
    }

    @Override public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        int i = index(e.x(),e.y());
        painting = i >= 0 && (e.button()==0 || e.button()==1);
        if (!painting) return super.mouseClicked(e,twice);
        erase = e.button()==1 || (bits[layer] & (1L << i))!=0;
        paint(i);
        return true;
    }

    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy) {
        if (!painting) return super.mouseDragged(e,dx,dy);
        int i = index(e.x(),e.y());
        if (i >= 0) paint(i);
        return true;
    }

    @Override public boolean mouseReleased(MouseButtonEvent e) {
        painting = false;
        return super.mouseReleased(e);
    }

    @Override public boolean isPauseScreen() { return false; }

    private void face(GuiGraphics g,int x,int side) {
        g.blit(RenderPipelines.GUI_TEXTURED,skin,x,top,8+32*side,8,8*cell,8*cell,8,8,64,64);
    }

    @Override public void render(GuiGraphics g,int mx,int my,float delta) {
        super.render(g,mx,my,delta);
        g.drawCenteredString(font,title,width/2,top-41,0xffffffff);
        int right = width/2+10;
        for (int start : new int[]{left,right}) {
            for (int i=0;i<64;i++) {
                int x=start+i%8*cell,y=top+i/8*cell;
                g.fill(x,y,x+cell,y+cell,((i+i/8)&1)==0?0xff39414a:0xff252c35);
            }
        }
        face(g,left,layer);
        boolean hat = minecraft.player != null && minecraft.player.isModelPartShown(net.minecraft.world.entity.player.PlayerModelPart.HAT);
        if (!combined) face(g,right,layer);
        else {
            face(g,right,0);
            if (hat)
                face(g,right,1);
        }
        for (int i=0;i<64;i++) {
            int x=left+i%8*cell,y=top+i/8*cell;
            int preview = layer;
            if (combined) {
                boolean outerPixel = hat && NativeSkinSurface.skinAlpha(skin,(40.5+i%8)/64.,(8.5+i/8)/64.)>=32;
                preview = outerPixel ? 1 : 0;
            }
            if ((bits[preview] & (1L<<i)) == 0) {
                int px = right + i%8*cell;
                g.fill(px,y,px+cell,y+cell,0x990e1318);
            }
            boolean marked=(bits[layer] & (1L<<i))!=0;
            g.renderOutline(x,y,cell,cell,i==index(mx,my)?0xffffffff:marked?0xff42ffdb:0x55000000);
            if (marked) g.fill(x+1,y+1,x+cell-1,y+cell-1,0x6642ffdb);
        }
        g.drawCenteredString(font,label(failed?"error":"hint"),width/2,top+8*cell+6,failed?0xffff8888:0xffffffff);
    }

    void checkSelection() {
        bits[0]=bits[1]=0;
        layer=0;
        paint(34);
        layer=1;
        paint(34);
        erase=true;
        paint(34);
        if (bits[1]!=0 || !EyeMask.clear(bits[0],10.5,12.5) || EyeMask.clear(bits[0],18.5,12.5))
            throw new AssertionError("Independent eye selections");
        layer=0;
        erase=false;
        paint(37);
        paint(33);
        paint(38);
    }
}
