package io.github.gwsheridan.frontierunbound.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

final class FrontierGuardianModel extends EntityModel<FrontierGuardianRenderer.State> {
    private final ModelPart head;
    private final ModelPart leftArm;
    private final ModelPart rightArm;
    private final ModelPart leftLeg;
    private final ModelPart rightLeg;

    FrontierGuardianModel() {
        super(layer().bakeRoot());
        head = root.getChild("head");
        leftArm = root.getChild("left_arm");
        rightArm = root.getChild("right_arm");
        leftLeg = root.getChild("left_leg");
        rightLeg = root.getChild("right_leg");
    }

    private static LayerDefinition layer() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("body", CubeListBuilder.create()
            .texOffs(64, 0).addBox(-11, 0, -6, 22, 19, 12)
            .texOffs(160, 0).addBox(-9, 19, -5, 18, 5, 10), PartPose.offset(0, -9, 0));
        root.addOrReplaceChild("head", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-8, 0, -6, 16, 14, 12)
            .texOffs(104, 66).addBox(-7, -3, -5, 14, 3, 10), PartPose.offset(0, -22, 0));
        arm(root, "left_arm", 15);
        arm(root, "right_arm", -15);
        leg(root, "left_leg", 5.5f);
        leg(root, "right_leg", -5.5f);
        return LayerDefinition.create(mesh, 256, 128);
    }

    private static void arm(PartDefinition root, String name, int x) {
        root.addOrReplaceChild(name, CubeListBuilder.create()
            .texOffs(0, 36).addBox(-5, -3, -5, 10, 10, 10)
            .texOffs(48, 36).addBox(-4, 4, -4, 8, 16, 8)
            .texOffs(88, 36).addBox(-5, 16, -5, 10, 10, 10), PartPose.offset(x, -7, 0));
    }

    private static void leg(PartDefinition root, String name, float x) {
        root.addOrReplaceChild(name, CubeListBuilder.create()
            .texOffs(0, 66).addBox(-4.5f, 0, -5, 9, 13, 10)
            .texOffs(48, 66).addBox(-5, 9, -8, 10, 5, 13), PartPose.offset(x, 10, 0));
    }

    @Override
    public void setupAnim(FrontierGuardianRenderer.State state) {
        super.setupAnim(state);
        head.yRot = state.yRot * Mth.DEG_TO_RAD;
        head.xRot = state.xRot * Mth.DEG_TO_RAD;
        float gait = Mth.cos(state.walkAnimationPos * .56f) * state.walkAnimationSpeed;
        leftLeg.xRot = .64f * gait;
        rightLeg.xRot = -.64f * gait;
        leftArm.zRot = -.09f;
        rightArm.zRot = .09f;
        if (state.charging) {
            float tension = Mth.sin(state.ageInTicks * .65f) * .04f;
            leftArm.xRot = -2.38f + tension;
            rightArm.xRot = -2.38f + tension;
        } else {
            leftArm.xRot = -.46f * gait;
            rightArm.xRot = .46f * gait;
        }
    }
}
