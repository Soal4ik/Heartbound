package dev.heartbound.client.model;

import dev.heartbound.client.renderer.CharacterRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;

public class RemEntityModel extends EntityModel<CharacterRenderState> {

    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(
                    Identifier.fromNamespaceAndPath("heartbound", "rem"),
                    "main"
            );

    private final ModelPart head;
    private final ModelPart body;
    private final ModelPart right_arm;
    private final ModelPart left_arm;
    private final ModelPart right_leg;
    private final ModelPart left_leg;

    public RemEntityModel(ModelPart root) {
        super(root);

        this.head = root.getChild("head");
        this.body = root.getChild("body");
        this.right_arm = root.getChild("right_arm");
        this.left_arm = root.getChild("left_arm");
        this.right_leg = root.getChild("right_leg");
        this.left_leg = root.getChild("left_leg");
    }

    public void setupAnim(CharacterRenderState state) {
        float phase = state.walkPhase * 0.6662F;
        float amount = state.walkAmount;

        // Руки и ноги движутся в противофазе.
        this.right_arm.xRot =
                (float) Math.cos(phase + Math.PI) * 1.4F * amount;
        this.left_arm.xRot =
                (float) Math.cos(phase) * 1.4F * amount;

        this.right_leg.xRot =
                (float) Math.cos(phase) * 1.4F * amount;
        this.left_leg.xRot =
                (float) Math.cos(phase + Math.PI) * 1.4F * amount;

        // Голова и корпус пока остаются неподвижными.
        this.head.xRot = 0.0F;
        this.body.xRot = 0.0F;
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        partdefinition.addOrReplaceChild(
                "head",
                CubeListBuilder.create()
                        .texOffs(0, 0)
                        .addBox(
                                -8.0F, -3.0F, -8.0F,
                                16.0F, 16.0F, 16.0F,
                                new CubeDeformation(0.0F)
                        )
                        .texOffs(64, 0)
                        .addBox(
                                -8.0F, -3.0F, -8.0F,
                                16.0F, 16.0F, 16.0F,
                                new CubeDeformation(0.0F)
                        ),
                PartPose.offset(0.0F, -37.0F, 0.0F)
        );

        partdefinition.addOrReplaceChild(
                "body",
                CubeListBuilder.create()
                        .texOffs(32, 32)
                        .addBox(
                                -8.0F, -11.0F, -8.0F,
                                16.0F, 24.0F, 8.0F,
                                new CubeDeformation(0.0F)
                        )
                        .texOffs(32, 64)
                        .addBox(
                                -8.0F, -11.0F, -8.0F,
                                16.0F, 24.0F, 8.0F,
                                new CubeDeformation(0.0F)
                        ),
                PartPose.offset(0.0F, -13.0F, 4.0F)
        );

        partdefinition.addOrReplaceChild(
                "right_arm",
                CubeListBuilder.create()
                        .texOffs(64, 96)
                        .addBox(
                                -14.0F, -11.0F, -8.0F,
                                6.0F, 24.0F, 8.0F,
                                new CubeDeformation(0.0F)
                        )
                        .texOffs(96, 96)
                        .addBox(
                                -14.0F, -11.0F, -8.0F,
                                6.0F, 24.0F, 8.0F,
                                new CubeDeformation(0.0F)
                        ),
                PartPose.offset(0.0F, -13.0F, 4.0F)
        );

        partdefinition.addOrReplaceChild(
                "left_arm",
                CubeListBuilder.create()
                        .texOffs(80, 32)
                        .addBox(
                                2.0F, -11.0F, -8.0F,
                                6.0F, 24.0F, 8.0F,
                                new CubeDeformation(0.0F)
                        )
                        .texOffs(80, 64)
                        .addBox(
                                2.0F, -11.0F, -8.0F,
                                6.0F, 24.0F, 8.0F,
                                new CubeDeformation(0.0F)
                        ),
                PartPose.offset(6.0F, -13.0F, 4.0F)
        );

        partdefinition.addOrReplaceChild(
                "right_leg",
                CubeListBuilder.create()
                        .texOffs(0, 32)
                        .addBox(
                                0.0F, -11.0F, -8.0F,
                                8.0F, 24.0F, 8.0F,
                                new CubeDeformation(0.0F)
                        )
                        .texOffs(0, 64)
                        .addBox(
                                0.0F, -11.0F, -8.0F,
                                8.0F, 24.0F, 8.0F,
                                new CubeDeformation(0.0F)
                        ),
                PartPose.offset(-8.0F, 11.0F, 4.0F)
        );

        partdefinition.addOrReplaceChild(
                "left_leg",
                CubeListBuilder.create()
                        .texOffs(32, 96)
                        .addBox(
                                0.0F, -11.0F, -8.0F,
                                8.0F, 24.0F, 8.0F,
                                new CubeDeformation(0.0F)
                        )
                        .texOffs(0, 96)
                        .addBox(
                                0.0F, -11.0F, -8.0F,
                                8.0F, 24.0F, 8.0F,
                                new CubeDeformation(0.0F)
                        ),
                PartPose.offset(0.0F, 11.0F, 4.0F)
        );

        return LayerDefinition.create(meshdefinition, 128, 128);
    }
}