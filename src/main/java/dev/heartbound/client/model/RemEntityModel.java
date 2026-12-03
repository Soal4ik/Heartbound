package dev.heartbound.client.model;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;

public class RemEntityModel extends EntityModel<EntityRenderState> {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            Identifier.fromNamespaceAndPath("heartbound", "rem"), "main");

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

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        // Координаты в пикселях Blockbench (как в твоем файле rem2.java).
        // Minecraft сам поделит их на 16 при рендеринге.
        
        PartDefinition head = partdefinition.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-8.0F, -8.0F, -8.0F, 16.0F, 16.0F, 16.0F, new CubeDeformation(0.0F))
                .texOffs(64, 0).addBox(-8.0F, -8.0F, -8.0F, 16.0F, 16.0F, 16.0F, new CubeDeformation(0.0F)), 
                PartPose.offset(0.0F, -24.0F, 0.0F)); // Голова на 24 пикселя вверх от центра (уровень глаз)

        PartDefinition body = partdefinition.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(32, 32).addBox(-8.0F, -11.0F, -4.0F, 16.0F, 24.0F, 8.0F, new CubeDeformation(0.0F))
                .texOffs(32, 64).addBox(-8.0F, -11.0F, -4.0F, 16.0F, 24.0F, 8.0F, new CubeDeformation(0.0F)), 
                PartPose.offset(0.0F, 0.0F, 0.0F));

        // Тонкие руки (Алекс). Ширина 3 пикселя (от -1.5 до +1.5)
        PartDefinition right_arm = partdefinition.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(64, 96).addBox(-8.0F, -11.0F, -4.0F, 3.0F, 24.0F, 8.0F, new CubeDeformation(0.0F))
                .texOffs(96, 96).addBox(-8.0F, -11.0F, -4.0F, 3.0F, 24.0F, 8.0F, new CubeDeformation(0.0F)), 
                PartPose.offset(-10.0F, 0.0F, 0.0F));

        PartDefinition left_arm = partdefinition.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(80, 32).addBox(5.0F, -11.0F, -4.0F, 3.0F, 24.0F, 8.0F, new CubeDeformation(0.0F))
                .texOffs(80, 64).addBox(5.0F, -11.0F, -4.0F, 3.0F, 24.0F, 8.0F, new CubeDeformation(0.0F)), 
                PartPose.offset(10.0F, 0.0F, 0.0F));

        PartDefinition right_leg = partdefinition.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(0, 32).addBox(-4.0F, -11.0F, -4.0F, 8.0F, 24.0F, 8.0F, new CubeDeformation(0.0F))
                .texOffs(0, 64).addBox(-4.0F, -11.0F, -4.0F, 8.0F, 24.0F, 8.0F, new CubeDeformation(0.0F)), 
                PartPose.offset(-4.0F, 12.0F, 0.0F));

        PartDefinition left_leg = partdefinition.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(32, 96).addBox(-4.0F, -11.0F, -4.0F, 8.0F, 24.0F, 8.0F, new CubeDeformation(0.0F))
                .texOffs(0, 96).addBox(-4.0F, -11.0F, -4.0F, 8.0F, 24.0F, 8.0F, new CubeDeformation(0.0F)), 
                PartPose.offset(4.0F, 12.0F, 0.0F));

        return LayerDefinition.create(meshdefinition, 128, 128);
    }
}