package dev.heartbound.client.camera;

import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranimcore.bones.PlayerAnimBone;
import dev.heartbound.HeartboundClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * Reads the current PAL head transform for the local first-person camera.
 * The camera itself is adjusted by CameraMixin.
 */
public final class SceneCamera {

    private static boolean active = false;

    private SceneCamera() {
    }

    public static void setActive(boolean value) {
        active = value;
    }

    public static boolean isActive() {
        return active;
    }

    /**
     * @return [pitch degrees, yaw degrees] or null when there is no active scene.
     */
    @Nullable
    public static float[] getHeadOffsetDegrees() {
        if (!active) {
            return null;
        }

        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return null;
        }

        var layer = PlayerAnimationAccess.getPlayerAnimationLayer(player, HeartboundClient.SCENE_LAYER);
        if (!(layer instanceof PlayerAnimationController controller) || !controller.isActive()) {
            return null;
        }

        PlayerAnimBone head = new PlayerAnimBone("head");
        controller.get3DTransform(head);
        PlayerAnimBone body = new PlayerAnimBone("torso");
        controller.get3DTransform(body);

        // PAL stores radians; the camera uses degrees.
        float pitch = (float) Math.toDegrees(head.rotation.x + body.rotation.x);
        float yaw = (float) Math.toDegrees(head.rotation.y + body.rotation.y);
        return new float[]{pitch, yaw};
    }
}
