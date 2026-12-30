package com.mfqm.morefunquicksandmod.client;

import com.mfqm.morefunquicksandmod.ModConfig;
import com.mfqm.morefunquicksandmod.client.CoatingVoxels.Face;
import com.mfqm.morefunquicksandmod.client.CoatingVoxels.Quad;
import com.mfqm.morefunquicksandmod.client.CoatingVoxels.Vec;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** FGM 5.0 Beta 4 uses two open-backed 4x5x3 model boxes. Their transforms,
 * including size, pose, jacket, armor and breathing, come from the live FGM layer.
 * The coating samples MFQM's torso mask independently of custom skin artwork. */
public final class FgmCoating {
    private record Key(Identifier texture,boolean left,float thickness) {}
    private static final LinkedHashMap<Key,List<Quad>> CACHE=new LinkedHashMap<>(32,.75F,true);
    static long leftCount,rightCount,flatCount;
    static void clear(){ CACHE.clear(); }
    private FgmCoating(){}

    public static void submit(HumanoidRenderState state,String side,PoseStack pose,SubmitNodeCollector nodes,int light){
        if(!(state instanceof AvatarRenderState avatar) || avatar.isInvisible || avatar.isSpectator)return;
        var coat=avatar.getRenderData(MuddyPlayerLayer.COATING);
        if(coat==null || coat.level()<=0 || coat.ticks()<=50 || !ModConfig.CLIENT.coverPlayerWithMud.get())return;
        boolean left="LEFT".equals(side);
        if(!left && !"RIGHT".equals(side))return;
        var settings=ModConfig.CLIENT.visuals(CoatingAppearance.family(coat.material()));
        double opacity=CoatingAppearance.materialOpacity(coat.material())*ModConfig.CLIENT.coatingOpacity.get()*settings.opacity().get();
        if(opacity<=0)return;
        float thickness=ModConfig.CLIENT.glueCoating3d.get() && state.distanceToCameraSq<256
                ? (float)(Math.round(ModConfig.CLIENT.coatingThickness.get()*settings.thickness().get()*16)/16.) : 0;
        var key=new Key(coat.texture(),left,thickness);
        var quads=CACHE.computeIfAbsent(key,FgmCoating::build);
        if(CACHE.size()>96)CACHE.remove(CACHE.keySet().iterator().next());
        if(quads.isEmpty())return;
        if(left)leftCount++;else rightCount++;
        if(thickness==0)flatCount++;
        int tint=coat.color();
        nodes.order(3).submitCustomGeometry(pose,RenderTypes.entityTranslucent(TranslucentGeometry.TEXTURE),(matrix,vertices)->{
            for(var q:quads)TranslucentGeometry.quad(vertices,matrix,q,tint,light,opacity);
        });
    }

    private static List<Quad> build(Key key) {
        var mask=GlueCoatingRenderer.bodyMask(key.texture);
        if(mask==null)return List.of();
        int x=key.left?-4:0,u=24+x;
        double pad=.02;
        // Sample the matching half of the torso. The cap and bottom continue the
        // front's first and last rows, avoiding dry shoulders on leg-only coats.
        var faces=List.of(
            new Face(new Vec(x,0,-pad),new Vec(4,0,0),new Vec(0,5,0),new Vec(0,0,-1),u,21,4,5),
            new Face(new Vec(x-pad,0,3),new Vec(0,0,-3),new Vec(0,5,0),new Vec(-1,0,0),u-3,21,3,5),
            new Face(new Vec(x+4+pad,0,0),new Vec(0,0,3),new Vec(0,5,0),new Vec(1,0,0),u+4,21,3,5),
            new Face(new Vec(x,-pad,3),new Vec(4,0,0),new Vec(0,0,-3),new Vec(0,-1,0),u,21,4,1),
            new Face(new Vec(x,5+pad,0),new Vec(4,0,0),new Vec(0,0,3),new Vec(0,1,0),u,25,4,1));
        // A tiny constant lift produces flat tiles without extrusion walls.
        return CoatingVoxels.build(faces,mask,Math.max(.001F,key.thickness)).quads().stream()
                .map(TranslucentGeometry::modelPixels).toList();
    }
}
