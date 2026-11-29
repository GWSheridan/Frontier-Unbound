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
    private final ModelPart leftForearm;
    private final ModelPart rightForearm;
    private final ModelPart leftLeg;
    private final ModelPart rightLeg;

    FrontierGuardianModel() {
        super(layer().bakeRoot());
        head = root.getChild("head");
        leftArm = root.getChild("left_arm");
        rightArm = root.getChild("right_arm");
        leftForearm = leftArm.getChild("forearm");
        rightForearm = rightArm.getChild("forearm");
        leftLeg = root.getChild("left_leg");
        rightLeg = root.getChild("right_leg");
    }

    private static LayerDefinition layer() {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("body", CubeListBuilder.create()
            .texOffs(0, 27).addBox(-10, 0, -6, 20, 18, 12)
            .texOffs(68, 27).addBox(-9, 1, -7, 18, 16, 2)
            .texOffs(112, 27).addBox(-9, 2, 5, 18, 13, 2)
            .texOffs(160, 27).addBox(-7, 17, -4, 14, 5, 8)
            .texOffs(0, 63).addBox(-10, 21, -5.5f, 20, 3, 11)
            .texOffs(160, 0).addBox(-5.5f, -3.5f, -4.5f, 11, 4, 9)
            // The stationary sockets keep the shoulders seated through the windup.
            .texOffs(204, 0).addBox(9, .5f, -2.5f, 6, 5, 5)
            .texOffs(204, 0).addBox(-15, .5f, -2.5f, 6, 5, 5), PartPose.offset(0, -9, 0));
        root.addOrReplaceChild("head", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-7, -10, -5, 14, 11, 10)
            .texOffs(52, 0).addBox(-6, -9, -6, 12, 9, 2)
            .texOffs(84, 0).addBox(-8, -11, -4, 16, 2, 8)
            .texOffs(136, 0).addBox(-2, -12, -3, 4, 2, 4), PartPose.offset(0, -13, 0));
        arm(root, "left_arm", 14, 168);
        arm(root, "right_arm", -14, 210);
        leg(root, "left_leg", 5);
        leg(root, "right_leg", -5);
        return LayerDefinition.create(mesh, 256, 128);
    }

    private static void arm(PartDefinition root, String name, int x, int gauntletTexture) {
        var shoulder = root.addOrReplaceChild(name, CubeListBuilder.create()
            .texOffs(64, 63).addBox(-4, -3, -5, 8, 8, 10)
            .texOffs(104, 63).addBox(-3, 3, -3, 6, 12, 6), PartPose.offset(x, -7, 0));
        shoulder.addOrReplaceChild("forearm", CubeListBuilder.create()
            .texOffs(132, 63).addBox(-4, 0, -4, 8, 5, 8)
            .texOffs(gauntletTexture, 63).addBox(-4.5f, 3, -5, 9, 8, 10), PartPose.offset(0, 12, 0));
    }

    private static void leg(PartDefinition root, String name, int x) {
        root.addOrReplaceChild(name, CubeListBuilder.create()
            .texOffs(0, 89).addBox(-3.5f, 0, -4, 7, 5, 8)
            .texOffs(36, 89).addBox(-4, 2, -4.5f, 8, 8, 9)
            .texOffs(76, 89).addBox(-4.5f, 7, -7, 9, 4, 12), PartPose.offset(x, 13, 0));
    }

    @Override
    public void setupAnim(FrontierGuardianRenderer.State state) {
        super.setupAnim(state);
        head.yRot = Mth.clamp(state.yRot, -40, 40) * Mth.DEG_TO_RAD;
        head.xRot = Mth.clamp(state.xRot, -25, 28) * Mth.DEG_TO_RAD;
        float gait = Mth.cos(state.walkAnimationPos * .56f) * Math.min(state.walkAnimationSpeed, 1);
        leftLeg.xRot = .58f * gait;
        rightLeg.xRot = -.58f * gait;
        leftArm.zRot = -.06f;
        rightArm.zRot = .06f;
        if (state.charging) {
            float tension = Mth.sin(state.ageInTicks * .65f) * .035f;
            leftArm.xRot = -2.13f + tension;
            rightArm.xRot = -2.13f + tension;
            leftForearm.xRot = -.34f;
            rightForearm.xRot = -.34f;
        } else {
            leftArm.xRot = -.38f * gait;
            rightArm.xRot = .38f * gait;
            leftForearm.xRot = -.13f - .08f * gait;
            rightForearm.xRot = -.13f + .08f * gait;
        }
    }
}
