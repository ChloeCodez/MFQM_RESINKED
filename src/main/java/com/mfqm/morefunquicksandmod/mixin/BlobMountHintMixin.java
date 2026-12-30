package com.mfqm.morefunquicksandmod.mixin;

import com.mfqm.morefunquicksandmod.entity.BlobEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientPacketListener.class)
abstract class BlobMountHintMixin {
    // This check gates the one-time mount hint and narration. Passenger updates still run.
    @WrapOperation(method = "handleSetEntityPassengersPacket", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;hasIndirectPassenger(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean mfqm$skipCaptureHint(Entity vehicle, Entity passenger, Operation<Boolean> original) {
        return vehicle instanceof BlobEntity || original.call(vehicle, passenger);
    }
}
