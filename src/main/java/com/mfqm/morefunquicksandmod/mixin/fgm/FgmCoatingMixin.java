package com.mfqm.morefunquicksandmod.mixin.fgm;

import com.mfqm.morefunquicksandmod.client.FgmCoating;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** FGM has already applied its physics and outer-layer transform at this point.
 * No FGM class appears in the handler signature or in the dedicated-server mixins. */
@Pseudo
@Mixin(targets={"com.wildfire.client.render.GenderLayer","com.wildfire.client.render.GenderArmorLayer"},remap=false)
abstract class FgmCoatingMixin {
    @Inject(method={"renderBreast","renderArmor"},at=@At("TAIL"),require=0)
    private void mfqm$coatSide(HumanoidRenderState state, @Coerce Object config, PoseStack pose,
            SubmitNodeCollector nodes, int light, int overlay, @Coerce Object side, CallbackInfo callback) {
        if(side instanceof Enum<?> part) FgmCoating.submit(state,part.name(),pose,nodes,light);
    }
}
