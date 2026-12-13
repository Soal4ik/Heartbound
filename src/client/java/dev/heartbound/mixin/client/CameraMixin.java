package dev.heartbound.mixin.client;

import dev.heartbound.client.camera.SceneCamera;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    public abstract float yRot();

    @Shadow
    public abstract float xRot();

    @Invoker("setRotation")
    abstract void heartbound$setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At("TAIL"))
    private void heartbound$applySceneHead(DeltaTracker delta, CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (client.options == null || !client.options.getCameraType().isFirstPerson()) {
            return;
        }

        float[] offset = SceneCamera.getHeadOffsetDegrees();
        if (offset == null) {
            return;
        }

        heartbound$setRotation(
                yRot() + offset[1],
                Mth.clamp(xRot() + offset[0], -90.0F, 90.0F)
        );
    }
}
