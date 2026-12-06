package dev.heartbound.client.renderer;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.renderer.base.GeoRenderer;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.GeoRenderLayer;
import dev.heartbound.entity.HeartboundCharacterEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.util.Mth;

/**
 * Поворачивает кость "head" GeckoLib-модели по синхронизированным углам наклона головы.
 *
 * Выполняется после анимаций (BoneUpdater), поэтому добавляет смещение к позе,
 * заданной idle/walk/run, а не заменяет её.
 */
public class HeadTrackingLayer
        extends GeoRenderLayer<HeartboundCharacterEntity, Void, EntityRenderState> {

    public static final DataTicket<Float> HEAD_YAW =
            DataTicket.create("heartbound_head_yaw", Float.class);

    public static final DataTicket<Float> HEAD_PITCH =
            DataTicket.create("heartbound_head_pitch", Float.class);

    public HeadTrackingLayer(GeoRenderer<HeartboundCharacterEntity, Void, EntityRenderState> renderer) {
        super(renderer);
    }

    @Override
    public void addRenderData(
            HeartboundCharacterEntity animatable,
            Void relatedObject,
            EntityRenderState renderState,
            float partialTick
    ) {
        renderState.addGeckolibData(HEAD_YAW, animatable.getHeadYaw());
        renderState.addGeckolibData(HEAD_PITCH, animatable.getHeadPitch());
    }

    @Override
    public void preRender(RenderPassInfo<EntityRenderState> renderPassInfo, SubmitNodeCollector renderTasks) {
        Float yaw = renderPassInfo.renderState().getGeckolibData(HEAD_YAW);
        Float pitch = renderPassInfo.renderState().getGeckolibData(HEAD_PITCH);

        if (yaw == null || pitch == null || (yaw == 0.0F && pitch == 0.0F)) {
            return;
        }

        float yawRad = yaw * Mth.DEG_TO_RAD;
        float pitchRad = pitch * Mth.DEG_TO_RAD;

        renderPassInfo.addBoneUpdater((info, snapshots) ->
                snapshots.ifPresent("head", bone -> bone.setRotation(
                        bone.getRotX() - pitchRad,
                        // Модель после глобального разворота на 180° инвертирует знак Y,
                        // поэтому угол Minecraft (положительный = влево) вычитается.
                        bone.getRotY() - yawRad,
                        bone.getRotZ()
                ))
        );
    }
}
