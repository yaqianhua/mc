package com.panshi.mech.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

import com.panshi.mech.MechEntity;

/** 機甲模型與動畫。長度單位是像素（16 = 1 格），Y 軸向下，正面朝 -Z。 */
public class MechModel extends EntityModel<MechRenderState> {
	/** 駕駛員眼睛在模型裡的高度。 */
	private static final float EYE_Y = -13.9F;

	private final ModelPart upper;
	private final ModelPart hips;
	private final ModelPart torso;
	private final ModelPart neck;
	private final ModelPart head;
	private final ModelPart leftDoor;
	private final ModelPart rightDoor;
	private final ModelPart leftArm;
	private final ModelPart leftUpper;
	private final ModelPart leftForearm;
	private final ModelPart chainblade;
	private final ModelPart rightArm;
	private final ModelPart rightUpper;
	private final ModelPart rightForearm;
	private final ModelPart cannonBarrels;
	private final ModelPart gatling;
	private final ModelPart gatlingBarrels;
	private final ModelPart leftFlame;
	private final ModelPart rightFlame;
	private final ModelPart[] missiles = new ModelPart[MechEntity.MAX_MISSILES];
	private final ModelPart leftLeg;
	private final ModelPart leftShin;
	private final ModelPart leftCalfHatch;
	private final ModelPart rightLeg;
	private final ModelPart rightShin;
	private final ModelPart rightCalfHatch;

	public MechModel(ModelPart root) {
		super(root);
		this.upper = root.getChild("upper");
		this.hips = this.upper.getChild("hips");
		this.torso = this.upper.getChild("torso");
		this.neck = this.upper.getChild("neck");
		this.head = this.neck.getChild("head");
		this.leftDoor = this.upper.getChild("left_door");
		this.rightDoor = this.upper.getChild("right_door");
		this.leftArm = this.upper.getChild("left_arm");
		this.leftUpper = this.leftArm.getChild("left_upper");
		this.leftForearm = this.leftArm.getChild("left_forearm");
		this.chainblade = this.leftForearm.getChild("chainblade");
		this.rightArm = this.upper.getChild("right_arm");
		this.rightUpper = this.rightArm.getChild("right_upper");
		this.rightForearm = this.rightArm.getChild("right_forearm");
		this.cannonBarrels = this.rightForearm.getChild("cannon_barrels");
		this.gatling = this.upper.getChild("gatling");
		this.gatlingBarrels = this.gatling.getChild("gatling_barrels");
		this.leftFlame = this.leftDoor.getChild("left_flame");
		this.rightFlame = this.rightDoor.getChild("right_flame");

		for (int i = 0; i < this.missiles.length; i++) {
			this.missiles[i] = this.torso.getChild("missile_" + (i + 1));
		}

		this.leftLeg = root.getChild("left_leg");
		this.leftShin = this.leftLeg.getChild("left_shin");
		this.leftCalfHatch = this.leftShin.getChild("left_calf_hatch");
		this.rightLeg = root.getChild("right_leg");
		this.rightShin = this.rightLeg.getChild("right_shin");
		this.rightCalfHatch = this.rightShin.getChild("right_calf_hatch");
	}

	@Override
	public void setupAnim(MechRenderState state) {
		super.setupAnim(state); // 先回到預設姿勢

		float pitch = state.xRot * Mth.DEG_TO_RAD;
		this.setCockpitView(state.cockpitView);
		this.animateHatch(state.hatch);
		this.animateWalk(state.walkAnimationPos, Math.min(state.walkAnimationSpeed, 1.0F));

		// 機砲後座、機槍旋轉、噴射火焰、剩餘飛彈
		this.cannonBarrels.z += state.recoil * 3.5F;
		this.gatlingBarrels.zRot = state.barrelSpin;
		this.leftFlame.visible = state.jetting;
		this.rightFlame.visible = state.jetting;
		this.leftFlame.yScale = 1.0F + 0.35F * Mth.sin(state.ageInTicks * 2.7F);
		this.rightFlame.yScale = 1.0F + 0.35F * Mth.sin(state.ageInTicks * 2.7F + 2.0F);

		for (int i = 0; i < this.missiles.length; i++) {
			this.missiles[i].visible = i < state.missiles;
		}

		// 鏈鋸刃：收起時向後折，展開時沿著前臂
		this.chainblade.xRot = (1.0F - state.blade) * 1.75F;

		float swing = Mth.sin(state.swing * Mth.PI);

		if (state.cockpitView) {
			// 第一人稱：雙臂固定在視線前方，跟著抬頭低頭
			float drop = 10.9F;
			this.upper.xRot = pitch;
			this.upper.y = EYE_Y + drop * Mth.cos(pitch);
			this.upper.z = drop * Mth.sin(pitch);
			this.leftArm.xRot = 0.0F;
			this.rightArm.xRot = 0.0F;
			this.leftForearm.xRot = -1.35F;
			this.leftForearm.zRot = -1.2F * state.blade; // 翻轉前臂，讓鏈鋸刃進入視野
			this.gatling.y += 5.0F; // 把肩上的機槍放低一點，才看得到槍管
			this.leftArm.z -= swing * 9.0F;
			this.leftArm.yRot = state.blade * swing * 0.7F;
			return;
		}

		// 第三人稱：頭和機砲跟著視線
		this.neck.yRot = state.yRot * Mth.DEG_TO_RAD * (1.0F - state.hatch);
		this.neck.xRot = Mth.clamp(pitch, -0.35F, 0.35F) * (1.0F - state.hatch);
		this.rightForearm.xRot = Mth.clamp(pitch, -0.7F, 0.5F) * (1.0F - state.hatch);

		this.gatling.xRot = Mth.clamp(pitch, -0.7F, 0.35F) * (1.0F - state.hatch);

		// 鏈鋸刃模式會舉起前臂
		this.leftForearm.xRot = Mth.lerp(state.blade, -0.15F, -0.9F) - swing * 0.35F;
		this.leftArm.xRot -= swing * Mth.lerp(state.blade, 1.1F, 0.6F);
		this.leftArm.yRot = state.blade * swing * 0.8F;
	}

	/** 開艙順序：頭盔前掀 → 背艙門外開 → 小腿後蓋放下；關艙時倒過來。 */
	private void animateHatch(float hatch) {
		float headOpen = stage(hatch, 0.0F, 0.4F);
		float doorOpen = stage(hatch, 0.2F, 0.8F);
		float calfOpen = stage(hatch, 0.6F, 1.0F);

		this.head.xRot = headOpen * 38.0F * Mth.DEG_TO_RAD;
		this.leftDoor.yRot = doorOpen * 98.0F * Mth.DEG_TO_RAD;
		this.rightDoor.yRot = -doorOpen * 98.0F * Mth.DEG_TO_RAD;
		this.leftCalfHatch.xRot = -calfOpen * 75.0F * Mth.DEG_TO_RAD;
		this.rightCalfHatch.xRot = -calfOpen * 75.0F * Mth.DEG_TO_RAD;
	}

	private static float stage(float value, float from, float to) {
		float t = Mth.clamp((value - from) / (to - from), 0.0F, 1.0F);
		return t * t * (3.0F - 2.0F * t);
	}

	private void animateWalk(float position, float speed) {
		float phase = position * 0.45F;
		this.leftLeg.xRot = Mth.cos(phase) * 0.55F * speed;
		this.rightLeg.xRot = -Mth.cos(phase) * 0.55F * speed;
		this.leftShin.xRot = Math.max(0.0F, -Mth.sin(phase)) * 0.7F * speed;
		this.rightShin.xRot = Math.max(0.0F, Mth.sin(phase)) * 0.7F * speed;
		this.upper.y += Mth.abs(Mth.cos(phase)) * 0.9F * speed; // 沉重的上下起伏
		this.upper.zRot = Mth.sin(phase) * 0.03F * speed;
		this.leftArm.xRot = -Mth.cos(phase) * 0.25F * speed;
	}

	/** 第一人稱只留雙臂武器，其餘隱藏才不會擋住視線。 */
	private void setCockpitView(boolean cockpit) {
		this.hips.visible = !cockpit;
		this.torso.visible = !cockpit;
		this.neck.visible = !cockpit;
		this.leftDoor.visible = !cockpit;
		this.rightDoor.visible = !cockpit;
		this.leftUpper.visible = !cockpit;
		this.rightUpper.visible = !cockpit;
		this.leftLeg.visible = !cockpit;
		this.rightLeg.visible = !cockpit;
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		PartDefinition upper = root.addOrReplaceChild("upper", CubeListBuilder.create(),
				PartPose.offset(0F, 3F, 0F));

		PartDefinition hips = upper.addOrReplaceChild("hips", CubeListBuilder.create()
				.texOffs(185, 38).addBox(-6.3F, -1.4F, -3.3F, 12.6F, 3.2F, 7F)
				.texOffs(29, 84).addBox(-1.9F, -1.4F, -5.5F, 3.8F, 4.4F, 1.8F)
				.texOffs(160, 51).addBox(-5.5F, -3.2F, -3.725F, 11F, 2.4F, 7.45F)
				.texOffs(101, 98).addBox(-3.8F, -1.65F, -4.45F, 7.6F, 0.7F, 0.9F)
				.texOffs(80, 98).addBox(-4.4F, -2.75F, -4.45F, 8.8F, 0.7F, 0.9F),
				PartPose.offset(0F, 0F, 0F));
		hips.addOrReplaceChild("plate_1", CubeListBuilder.create().texOffs(162, 84).addBox(-2.3F, -2.4F, -0.6F, 4.6F, 4.8F, 1.2F),
				PartPose.offsetAndRotation(4.5F, 0.6F, -4.9F, -0.14F, 0F, 0F));
		hips.addOrReplaceChild("plate_2", CubeListBuilder.create().texOffs(33, 23).addBox(-0.75F, -3F, -3.8F, 1.5F, 6F, 7.6F),
				PartPose.offsetAndRotation(9.3F, 1F, 0F, 0F, 0F, -0.157F));
		hips.addOrReplaceChild("plate_3", CubeListBuilder.create().texOffs(15, 84).addBox(-0.4F, -0.8F, -2.7F, 0.8F, 1.6F, 5.4F),
				PartPose.offsetAndRotation(10F, 2.6F, 0F, 0F, 0F, -0.157F));
		hips.addOrReplaceChild("plate_4", CubeListBuilder.create().texOffs(162, 84).addBox(-2.3F, -2.4F, -0.6F, 4.6F, 4.8F, 1.2F),
				PartPose.offsetAndRotation(-4.5F, 0.6F, -4.9F, -0.14F, 0F, 0F));
		hips.addOrReplaceChild("plate_5", CubeListBuilder.create().texOffs(33, 23).addBox(-0.75F, -3F, -3.8F, 1.5F, 6F, 7.6F),
				PartPose.offsetAndRotation(-9.3F, 1F, 0F, 0F, 0F, 0.157F));
		hips.addOrReplaceChild("plate_6", CubeListBuilder.create().texOffs(15, 84).addBox(-0.4F, -0.8F, -2.7F, 0.8F, 1.6F, 5.4F),
				PartPose.offsetAndRotation(-10F, 2.6F, 0F, 0F, 0F, 0.157F));

		PartDefinition torso = upper.addOrReplaceChild("torso", CubeListBuilder.create()
				.texOffs(0, 0).addBox(7.5F, -13.8F, -5.5F, 1.8F, 10.8F, 10.6F)
				.texOffs(65, 0).addBox(7.05F, -13F, -4.7F, 0.5F, 9.6F, 9F)
				.texOffs(153, 74).addBox(6.85F, -11.9F, 3.35F, 0.3F, 7F, 0.5F)
				.texOffs(131, 23).addBox(3.7F, -14.7F, -5.2F, 5.6F, 1.4F, 10.8F)
				.texOffs(119, 98).addBox(1.7F, -5.1F, -8.1F, 4.6F, 0.6F, 0.7F)
				.texOffs(119, 98).addBox(1.7F, -6.3F, -8.1F, 4.6F, 0.6F, 0.7F)
				.texOffs(119, 98).addBox(1.7F, -7.5F, -8.1F, 4.6F, 0.6F, 0.7F)
				.texOffs(122, 38).addBox(4.75F, -16.9F, -4.9F, 1.5F, 3F, 8.6F)
				.texOffs(0, 0).addBox(-9.3F, -13.8F, -5.5F, 1.8F, 10.8F, 10.6F)
				.texOffs(65, 0).addBox(-7.55F, -13F, -4.7F, 0.5F, 9.6F, 9F)
				.texOffs(153, 74).addBox(-7.15F, -11.9F, 3.35F, 0.3F, 7F, 0.5F)
				.texOffs(131, 23).addBox(-9.3F, -14.7F, -5.2F, 5.6F, 1.4F, 10.8F)
				.texOffs(119, 98).addBox(-6.3F, -5.1F, -8.1F, 4.6F, 0.6F, 0.7F)
				.texOffs(119, 98).addBox(-6.3F, -6.3F, -8.1F, 4.6F, 0.6F, 0.7F)
				.texOffs(119, 98).addBox(-6.3F, -7.5F, -8.1F, 4.6F, 0.6F, 0.7F)
				.texOffs(122, 38).addBox(-6.25F, -16.9F, -4.9F, 1.5F, 3F, 8.6F)
				.texOffs(53, 38).addBox(-7.7F, -13.7F, -5.8F, 15.4F, 10.6F, 1.2F)
				.texOffs(0, 38).addBox(-8F, -4F, -5F, 16F, 1.2F, 10F)
				.texOffs(156, 74).addBox(-6.8F, -8.3F, -7.6F, 13.6F, 4.6F, 2.2F)
				.texOffs(0, 74).addBox(-0.8F, -12.7F, -9.1F, 1.6F, 6.6F, 1.8F)
				.texOffs(73, 92).addBox(-4.9F, -15.7F, -6.3F, 9.8F, 2.2F, 1.8F)
				.texOffs(76, 74).addBox(-4.5F, -12.1F, -4.65F, 9F, 7F, 0.7F)
				.texOffs(132, 84).addBox(7.7F, -16.4F, 1.4F, 3F, 2F, 4F)
				.texOffs(0, 23).addBox(6.3F, -21.5F, -1.7F, 7.2F, 5.4F, 8.6F)
				.texOffs(61, 84).addBox(7.4F, -22F, 0.9F, 5F, 0.6F, 5.4F)
				.texOffs(147, 84).addBox(6.7F, -21.1F, -1.95F, 6.4F, 4.6F, 0.5F)
				.texOffs(54, 98).addBox(6.95F, -18.55F, -2.25F, 1.7F, 1.7F, 0.5F)
				.texOffs(54, 98).addBox(6.95F, -20.75F, -2.25F, 1.7F, 1.7F, 0.5F)
				.texOffs(54, 98).addBox(9.05F, -18.55F, -2.25F, 1.7F, 1.7F, 0.5F)
				.texOffs(54, 98).addBox(9.05F, -20.75F, -2.25F, 1.7F, 1.7F, 0.5F)
				.texOffs(54, 98).addBox(11.15F, -18.55F, -2.25F, 1.7F, 1.7F, 0.5F)
				.texOffs(54, 98).addBox(11.15F, -20.75F, -2.25F, 1.7F, 1.7F, 0.5F)
				.texOffs(0, 51).addBox(-11.8F, -18.6F, -0.3F, 5.6F, 4F, 7F)
				.texOffs(189, 74).addBox(-11.3F, -19.15F, 0.2F, 4.6F, 0.7F, 6F)
				.texOffs(159, 98).addBox(-10.5F, -17.35F, -0.6F, 3F, 0.7F, 0.4F)
				.texOffs(190, 92).addBox(-12.3F, -17.15F, -2.95F, 2.2F, 1.9F, 1.5F)
				.texOffs(199, 92).addBox(-12.1F, -16.35F, -4.55F, 2.2F, 1.9F, 1.5F)
				.texOffs(190, 92).addBox(-11.9F, -14.95F, -6.15F, 2.2F, 1.9F, 1.5F)
				.texOffs(199, 92).addBox(-11.7F, -13.15F, -6.95F, 2.2F, 1.9F, 1.5F)
				.texOffs(190, 92).addBox(-11.6F, -11.35F, -7.15F, 2.2F, 1.9F, 1.5F)
				.texOffs(208, 92).addBox(-11.625F, -9.55F, -7.175F, 2.25F, 1.9F, 1.55F)
				.texOffs(190, 92).addBox(-11.7F, -7.75F, -7.15F, 2.2F, 1.9F, 1.5F)
				.texOffs(208, 92).addBox(-12F, -6.15F, -7.175F, 2.2F, 1.9F, 1.55F),
				PartPose.offset(0F, 0F, 0F));
		torso.addOrReplaceChild("plate_1", CubeListBuilder.create().texOffs(207, 63).addBox(-3.8F, -2.9F, -1.3F, 7.6F, 5.8F, 2.6F),
				PartPose.offsetAndRotation(4.3F, -10.8F, -7F, -0.244F, 0F, 0F));
		torso.addOrReplaceChild("plate_2", CubeListBuilder.create().texOffs(46, 98).addBox(-1.2F, -0.8F, -0.5F, 2.4F, 1.6F, 1F),
				PartPose.offsetAndRotation(6.2F, -12F, -8.5F, -0.244F, 0F, 0F));
		torso.addOrReplaceChild("plate_3", CubeListBuilder.create().texOffs(167, 98).addBox(-0.85F, -0.45F, -0.25F, 1.7F, 0.9F, 0.5F),
				PartPose.offsetAndRotation(6.2F, -11.9F, -9F, -0.244F, 0F, 0F));
		torso.addOrReplaceChild("plate_4", CubeListBuilder.create().texOffs(207, 63).addBox(-3.8F, -2.9F, -1.3F, 7.6F, 5.8F, 2.6F),
				PartPose.offsetAndRotation(-4.3F, -10.8F, -7F, -0.244F, 0F, 0F));
		torso.addOrReplaceChild("plate_5", CubeListBuilder.create().texOffs(46, 98).addBox(-1.2F, -0.8F, -0.5F, 2.4F, 1.6F, 1F),
				PartPose.offsetAndRotation(-6.2F, -12F, -8.5F, -0.244F, 0F, 0F));
		torso.addOrReplaceChild("plate_6", CubeListBuilder.create().texOffs(167, 98).addBox(-0.85F, -0.45F, -0.25F, 1.7F, 0.9F, 0.5F),
				PartPose.offsetAndRotation(-6.2F, -11.9F, -9F, -0.244F, 0F, 0F));

		PartDefinition neck = upper.addOrReplaceChild("neck", CubeListBuilder.create(),
				PartPose.offset(0F, -15F, 0F));

		neck.addOrReplaceChild("head", CubeListBuilder.create()
				.texOffs(194, 0).addBox(-3.8F, -4.5F, -0.1F, 7.6F, 4.6F, 8.6F)
				.texOffs(85, 63).addBox(-2.7F, -5.25F, -0.6F, 5.4F, 0.9F, 8F)
				.texOffs(115, 92).addBox(-3.4F, -3.6F, -0.7F, 6.8F, 2.8F, 0.8F)
				.texOffs(0, 98).addBox(-3.9F, -4.7F, -1.6F, 7.8F, 1.2F, 1.8F)
				.texOffs(141, 98).addBox(-0.2F, -2.9F, -1.05F, 3.4F, 0.8F, 0.5F)
				.texOffs(181, 92).addBox(-3.35F, -3.55F, -1.65F, 2.5F, 2.5F, 1.3F)
				.texOffs(173, 98).addBox(-2.8F, -3F, -1.85F, 1.4F, 1.4F, 0.5F)
				.texOffs(21, 98).addBox(-2.3F, -1.15F, -1.45F, 4.6F, 1.5F, 1.5F)
				.texOffs(42, 84).addBox(3.55F, -3.8F, 2.7F, 1.1F, 3.2F, 3.8F)
				.texOffs(42, 84).addBox(-4.65F, -3.8F, 2.7F, 1.1F, 3.2F, 3.8F)
				.texOffs(58, 84).addBox(-4.15F, -9.4F, 7.15F, 0.5F, 6F, 0.5F)
				.texOffs(225, 84).addBox(-3.7F, -1.3F, 7.5F, 7.4F, 2.6F, 1.6F),
				PartPose.offset(0F, 0.4F, -4F));

		PartDefinition leftDoor = upper.addOrReplaceChild("left_door", CubeListBuilder.create()
				.texOffs(165, 23).addBox(-8.9F, -5.4F, -0.2F, 8.7F, 10.8F, 1.4F)
				.texOffs(39, 63).addBox(-7.9F, -4.3F, -0.7F, 6.6F, 9F, 0.6F)
				.texOffs(186, 98).addBox(-6.4F, -4.05F, -0.85F, 3.6F, 0.5F, 0.3F)
				.texOffs(144, 38).addBox(-7.1F, -5.3F, 1F, 6F, 7.4F, 4.4F)
				.texOffs(175, 84).addBox(-5.8F, -4.7F, 4.8F, 3.4F, 5F, 1F)
				.texOffs(132, 92).addBox(-6.2F, -5.7F, 1.7F, 4.2F, 0.6F, 3F)
				.texOffs(55, 74).addBox(-6.5F, 1.9F, 0.975F, 4.8F, 2.6F, 4.85F)
				.texOffs(83, 84).addBox(-6F, 4.1F, 1.5F, 3.8F, 1.4F, 3.8F)
				.texOffs(148, 92).addBox(-5.5F, 5.25F, 2F, 2.8F, 0.5F, 2.8F)
				.texOffs(53, 84).addBox(-8.7F, -3F, 1F, 1.2F, 6F, 0.8F),
				PartPose.offset(9F, -8.4F, 5.4F));

		PartDefinition rightDoor = upper.addOrReplaceChild("right_door", CubeListBuilder.create()
				.texOffs(165, 23).addBox(0.2F, -5.4F, -0.2F, 8.7F, 10.8F, 1.4F)
				.texOffs(39, 63).addBox(1.3F, -4.3F, -0.7F, 6.6F, 9F, 0.6F)
				.texOffs(186, 98).addBox(2.8F, -4.05F, -0.85F, 3.6F, 0.5F, 0.3F)
				.texOffs(144, 38).addBox(1.1F, -5.3F, 1F, 6F, 7.4F, 4.4F)
				.texOffs(175, 84).addBox(2.4F, -4.7F, 4.8F, 3.4F, 5F, 1F)
				.texOffs(132, 92).addBox(2F, -5.7F, 1.7F, 4.2F, 0.6F, 3F)
				.texOffs(55, 74).addBox(1.7F, 1.9F, 0.975F, 4.8F, 2.6F, 4.85F)
				.texOffs(83, 84).addBox(2.2F, 4.1F, 1.5F, 3.8F, 1.4F, 3.8F)
				.texOffs(148, 92).addBox(2.7F, 5.25F, 2F, 2.8F, 0.5F, 2.8F)
				.texOffs(53, 84).addBox(7.5F, -3F, 1F, 1.2F, 6F, 0.8F),
				PartPose.offset(-9F, -8.4F, 5.4F));

		PartDefinition leftArm = upper.addOrReplaceChild("left_arm", CubeListBuilder.create(),
				PartPose.offset(11F, -10.5F, 0F));

		PartDefinition leftUpper = leftArm.addOrReplaceChild("left_upper", CubeListBuilder.create()
				.texOffs(21, 63).addBox(-2.3F, -2.4F, -2.5F, 3.4F, 5F, 5F)
				.texOffs(166, 38).addBox(-0.2F, -0.4F, -2.3F, 4.4F, 6.6F, 4.6F)
				.texOffs(161, 63).addBox(-0.6F, 5.8F, -2.5F, 5.2F, 3.4F, 5.4F)
				.texOffs(195, 84).addBox(4.3F, 6.3F, -1.4F, 0.8F, 2.4F, 3.2F)
				.texOffs(213, 84).addBox(6.858F, -1.7F, -3.25F, 0.4F, 4.4F, 0.7F)
				.texOffs(213, 84).addBox(6.858F, -1.7F, -1.25F, 0.4F, 4.4F, 0.7F)
				.texOffs(65, 98).addBox(6.664F, -1.7F, -2.6F, 0.4F, 0.7F, 1.4F)
				.texOffs(65, 98).addBox(7.052F, 2F, -2.6F, 0.4F, 0.7F, 1.4F)
				.texOffs(217, 92).addBox(6.664F, -1.7F, 0.05F, 0.4F, 0.7F, 2.7F)
				.texOffs(69, 92).addBox(6.879F, -1.3F, 2.05F, 0.4F, 4F, 0.7F),
				PartPose.offset(0F, 0F, 0F));
		leftUpper.addOrReplaceChild("plate_1", CubeListBuilder.create().texOffs(92, 23).addBox(-4.1F, -1.3F, -5.2F, 8.2F, 2.6F, 10.4F),
				PartPose.offsetAndRotation(2.6F, -2.9F, 0F, 0F, 0F, 0.209F));
		leftUpper.addOrReplaceChild("plate_2", CubeListBuilder.create().texOffs(98, 92).addBox(-3.4F, -1.2F, -0.45F, 6.8F, 2.4F, 0.9F),
				PartPose.offsetAndRotation(2.6F, -1.7F, -5.1F, 0F, 0F, 0.209F));
		leftUpper.addOrReplaceChild("plate_3", CubeListBuilder.create().texOffs(85, 0).addBox(-0.9F, -3.3F, -4.9F, 1.8F, 6.6F, 9.8F),
				PartPose.offsetAndRotation(6.1F, 0.9F, 0F, 0F, 0F, -0.105F));

		PartDefinition leftForearm = leftArm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
				.texOffs(135, 0).addBox(-3.4F, 1.5F, -5F, 7.2F, 6.6F, 8F)
				.texOffs(198, 51).addBox(-3.6F, 1.8F, -5.2F, 7.6F, 1.2F, 8.4F)
				.texOffs(150, 98).addBox(-1.6F, 4.6F, -5.3F, 3.6F, 0.8F, 0.4F)
				.texOffs(8, 74).addBox(-2.8F, 7.8F, -4.2F, 6F, 1.6F, 6.4F)
				.texOffs(137, 63).addBox(-2.6F, 9.1F, -3.8F, 5.6F, 3.4F, 5.6F)
				.texOffs(0, 92).addBox(-3.1F, 8.6F, -5F, 6.6F, 2.8F, 1.4F)
				.texOffs(185, 84).addBox(-2.9F, 11F, -4.8F, 1.8F, 3.6F, 2.4F)
				.texOffs(50, 92).addBox(-2.8F, 13.5F, -3.4F, 1.6F, 1.4F, 2.8F)
				.texOffs(185, 84).addBox(-0.7F, 11F, -4.8F, 1.8F, 3.6F, 2.4F)
				.texOffs(50, 92).addBox(-0.6F, 13.5F, -3.4F, 1.6F, 1.4F, 2.8F)
				.texOffs(185, 84).addBox(1.5F, 11F, -4.8F, 1.8F, 3.6F, 2.4F)
				.texOffs(50, 92).addBox(1.6F, 13.5F, -3.4F, 1.6F, 1.4F, 2.8F)
				.texOffs(204, 84).addBox(-3.8F, 10.6F, 0F, 1.6F, 3.2F, 2F),
				PartPose.offset(2F, 7.5F, 0.2F));

		leftForearm.addOrReplaceChild("chainblade", CubeListBuilder.create()
				.texOffs(136, 51).addBox(-1.3F, -2.7F, -2.8F, 2.4F, 5.4F, 5.6F)
				.texOffs(184, 0).addBox(-0.45F, 2.2F, -1.7F, 1.1F, 11.6F, 3.4F)
				.texOffs(60, 92).addBox(1F, -1.4F, -1.8F, 0.3F, 0.8F, 3.6F)
				.texOffs(70, 98).addBox(-0.25F, 3.3F, -2.65F, 0.7F, 1F, 1.1F)
				.texOffs(70, 98).addBox(-0.25F, 3.3F, 1.55F, 0.7F, 1F, 1.1F)
				.texOffs(70, 98).addBox(-0.25F, 5.2F, -2.65F, 0.7F, 1F, 1.1F)
				.texOffs(70, 98).addBox(-0.25F, 5.2F, 1.55F, 0.7F, 1F, 1.1F)
				.texOffs(70, 98).addBox(-0.25F, 7.1F, -2.65F, 0.7F, 1F, 1.1F)
				.texOffs(70, 98).addBox(-0.25F, 7.1F, 1.55F, 0.7F, 1F, 1.1F)
				.texOffs(70, 98).addBox(-0.25F, 9F, -2.65F, 0.7F, 1F, 1.1F)
				.texOffs(70, 98).addBox(-0.25F, 9F, 1.55F, 0.7F, 1F, 1.1F)
				.texOffs(70, 98).addBox(-0.25F, 10.9F, -2.65F, 0.7F, 1F, 1.1F)
				.texOffs(70, 98).addBox(-0.25F, 10.9F, 1.55F, 0.7F, 1F, 1.1F)
				.texOffs(75, 98).addBox(-0.25F, 12.775F, -2.65F, 0.7F, 1.05F, 1.1F)
				.texOffs(75, 98).addBox(-0.25F, 12.775F, 1.55F, 0.7F, 1.05F, 1.1F)
				.texOffs(225, 92).addBox(-0.25F, 13.6F, -1F, 0.7F, 1.2F, 2F),
				PartPose.offset(4.8F, 4.6F, -1F));

		PartDefinition rightArm = upper.addOrReplaceChild("right_arm", CubeListBuilder.create(),
				PartPose.offset(-11F, -10.5F, 0F));

		PartDefinition rightUpper = rightArm.addOrReplaceChild("right_upper", CubeListBuilder.create()
				.texOffs(21, 63).addBox(-1.1F, -2.4F, -2.5F, 3.4F, 5F, 5F)
				.texOffs(166, 38).addBox(-4.2F, -0.4F, -2.3F, 4.4F, 6.6F, 4.6F)
				.texOffs(161, 63).addBox(-4.6F, 5.8F, -2.5F, 5.2F, 3.4F, 5.4F)
				.texOffs(195, 84).addBox(-5.1F, 6.3F, -1.4F, 0.8F, 2.4F, 3.2F),
				PartPose.offset(0F, 0F, 0F));
		rightUpper.addOrReplaceChild("plate_1", CubeListBuilder.create().texOffs(92, 23).addBox(-4.1F, -1.3F, -5.2F, 8.2F, 2.6F, 10.4F),
				PartPose.offsetAndRotation(-2.6F, -2.9F, 0F, 0F, 0F, -0.209F));
		rightUpper.addOrReplaceChild("plate_2", CubeListBuilder.create().texOffs(98, 92).addBox(-3.4F, -1.2F, -0.45F, 6.8F, 2.4F, 0.9F),
				PartPose.offsetAndRotation(-2.6F, -1.7F, -5.1F, 0F, 0F, -0.209F));
		rightUpper.addOrReplaceChild("plate_3", CubeListBuilder.create().texOffs(85, 0).addBox(-0.9F, -3.3F, -4.9F, 1.8F, 6.6F, 9.8F),
				PartPose.offsetAndRotation(-6.1F, 0.9F, 0F, 0F, 0F, 0.105F));
		rightUpper.addOrReplaceChild("plate_4", CubeListBuilder.create().texOffs(217, 84).addBox(-0.2F, -2.2F, -0.45F, 0.4F, 4.4F, 0.9F),
				PartPose.offsetAndRotation(-7.05F, 0.9F, -2F, 0F, 0F, 0.105F));
		rightUpper.addOrReplaceChild("plate_5", CubeListBuilder.create().texOffs(217, 84).addBox(-0.2F, -2.2F, -0.45F, 0.4F, 4.4F, 0.9F),
				PartPose.offsetAndRotation(-7.05F, 0.9F, 0F, 0F, 0F, 0.105F));
		rightUpper.addOrReplaceChild("plate_6", CubeListBuilder.create().texOffs(217, 84).addBox(-0.2F, -2.2F, -0.45F, 0.4F, 4.4F, 0.9F),
				PartPose.offsetAndRotation(-7.05F, 0.9F, 2F, 0F, 0F, 0.105F));

		PartDefinition rightForearm = rightArm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
				.texOffs(26, 0).addBox(-3.2F, -1.225F, -10.9F, 6.4F, 6.05F, 12.2F)
				.texOffs(110, 0).addBox(-4.2F, -1.1F, -10.3F, 1.2F, 5.4F, 10.6F)
				.texOffs(226, 38).addBox(-2.7F, -2.15F, -9.7F, 5.4F, 1.1F, 9F)
				.texOffs(231, 51).addBox(-3.95F, -1.8F, -12F, 7.9F, 7.2F, 2.4F)
				.texOffs(184, 63).addBox(-2.5F, 4.4F, -7F, 5F, 2.8F, 5.6F)
				.texOffs(221, 84).addBox(-4.45F, -0.6F, -8.9F, 0.3F, 4.4F, 1F),
				PartPose.offset(-2F, 7.5F, 0.2F));

		rightForearm.addOrReplaceChild("cannon_barrels", CubeListBuilder.create()
				.texOffs(73, 51).addBox(-3.25F, 1.375F, -5.8F, 1.25F, 1.25F, 9.2F)
				.texOffs(182, 98).addBox(-3F, 1.625F, -5.9F, 0.75F, 0.75F, 0.3F)
				.texOffs(73, 51).addBox(-3.25F, -0.625F, -5.8F, 1.25F, 1.25F, 9.2F)
				.texOffs(182, 98).addBox(-3F, -0.375F, -5.9F, 0.75F, 0.75F, 0.3F)
				.texOffs(73, 51).addBox(-3.25F, -2.625F, -5.8F, 1.25F, 1.25F, 9.2F)
				.texOffs(182, 98).addBox(-3F, -2.375F, -5.9F, 0.75F, 0.75F, 0.3F)
				.texOffs(73, 51).addBox(-1.5F, 1.375F, -5.8F, 1.25F, 1.25F, 9.2F)
				.texOffs(182, 98).addBox(-1.25F, 1.625F, -5.9F, 0.75F, 0.75F, 0.3F)
				.texOffs(73, 51).addBox(-1.5F, -0.625F, -5.8F, 1.25F, 1.25F, 9.2F)
				.texOffs(182, 98).addBox(-1.25F, -0.375F, -5.9F, 0.75F, 0.75F, 0.3F)
				.texOffs(73, 51).addBox(-1.5F, -2.625F, -5.8F, 1.25F, 1.25F, 9.2F)
				.texOffs(182, 98).addBox(-1.25F, -2.375F, -5.9F, 0.75F, 0.75F, 0.3F)
				.texOffs(73, 51).addBox(0.25F, 1.375F, -5.8F, 1.25F, 1.25F, 9.2F)
				.texOffs(182, 98).addBox(0.5F, 1.625F, -5.9F, 0.75F, 0.75F, 0.3F)
				.texOffs(73, 51).addBox(0.25F, -0.625F, -5.8F, 1.25F, 1.25F, 9.2F)
				.texOffs(182, 98).addBox(0.5F, -0.375F, -5.9F, 0.75F, 0.75F, 0.3F)
				.texOffs(73, 51).addBox(0.25F, -2.625F, -5.8F, 1.25F, 1.25F, 9.2F)
				.texOffs(182, 98).addBox(0.5F, -2.375F, -5.9F, 0.75F, 0.75F, 0.3F)
				.texOffs(73, 51).addBox(2F, 1.375F, -5.8F, 1.25F, 1.25F, 9.2F)
				.texOffs(182, 98).addBox(2.25F, 1.625F, -5.9F, 0.75F, 0.75F, 0.3F)
				.texOffs(73, 51).addBox(2F, -0.625F, -5.8F, 1.25F, 1.25F, 9.2F)
				.texOffs(182, 98).addBox(2.25F, -0.375F, -5.9F, 0.75F, 0.75F, 0.3F)
				.texOffs(73, 51).addBox(2F, -2.625F, -5.8F, 1.25F, 1.25F, 9.2F)
				.texOffs(182, 98).addBox(2.25F, -2.375F, -5.9F, 0.75F, 0.75F, 0.3F)
				.texOffs(116, 74).addBox(-3.65F, -3.2F, 0.2F, 7.3F, 6.4F, 1F)
				.texOffs(97, 74).addBox(-3.75F, -3.3F, -4.25F, 7.5F, 6.6F, 1.3F),
				PartPose.offset(0F, 1.8F, -15.2F));

		PartDefinition gatling = upper.addOrReplaceChild("gatling", CubeListBuilder.create()
				.texOffs(17, 92).addBox(-1.2F, 1.3F, -1.5F, 2.4F, 1.6F, 3F)
				.texOffs(27, 51).addBox(-2F, -1.8F, -3.9F, 4F, 3.6F, 7F)
				.texOffs(70, 63).addBox(-2.75F, -1.6F, -3.4F, 0.9F, 3.2F, 6F)
				.texOffs(70, 63).addBox(1.85F, -1.6F, -3.4F, 0.9F, 3.2F, 6F)
				.texOffs(100, 84).addBox(-1.5F, -2.45F, -2.7F, 3F, 0.7F, 5F)
				.texOffs(232, 92).addBox(-2.975F, -1.2F, -2.5F, 0.25F, 2.4F, 1F),
				PartPose.offset(-10F, -21.7F, 3F));

		gatling.addOrReplaceChild("gatling_barrels", CubeListBuilder.create()
				.texOffs(50, 51).addBox(0.8F, -0.4F, -5.6F, 0.8F, 0.8F, 10F)
				.texOffs(50, 51).addBox(0.2F, -1.439F, -5.6F, 0.8F, 0.8F, 10F)
				.texOffs(50, 51).addBox(-1F, -1.439F, -5.6F, 0.8F, 0.8F, 10F)
				.texOffs(50, 51).addBox(-1.6F, -0.4F, -5.6F, 0.8F, 0.8F, 10F)
				.texOffs(50, 51).addBox(-1F, 0.639F, -5.6F, 0.8F, 0.8F, 10F)
				.texOffs(50, 51).addBox(0.2F, 0.639F, -5.6F, 0.8F, 0.8F, 10F)
				.texOffs(29, 92).addBox(-1.7F, -1.7F, 3F, 3.4F, 3.4F, 1.2F)
				.texOffs(40, 92).addBox(-1.75F, -1.75F, -0.6F, 3.5F, 3.5F, 0.8F)
				.texOffs(40, 92).addBox(-1.75F, -1.75F, -4.8F, 3.5F, 3.5F, 0.8F)
				.texOffs(0, 63).addBox(-0.4F, -0.4F, -5.1F, 0.8F, 0.8F, 9F),
				PartPose.offset(0F, 0F, -8F));

		leftDoor.addOrReplaceChild("left_flame", CubeListBuilder.create()
				.texOffs(134, 74).addBox(-1.2F, 0.1F, -1.2F, 2.4F, 5.6F, 2.4F)
				.texOffs(153, 51).addBox(-0.7F, -2.5F, -0.7F, 1.4F, 9F, 1.4F),
				PartPose.offset(-4.1F, 5.6F, 3.4F));

		rightDoor.addOrReplaceChild("right_flame", CubeListBuilder.create()
				.texOffs(134, 74).addBox(-1.2F, 0.1F, -1.2F, 2.4F, 5.6F, 2.4F)
				.texOffs(153, 51).addBox(-0.7F, -2.5F, -0.7F, 1.4F, 9F, 1.4F),
				PartPose.offset(4.1F, 5.6F, 3.4F));

		torso.addOrReplaceChild("missile_1", CubeListBuilder.create()
				.texOffs(178, 98).addBox(-0.45F, -0.45F, -0.3F, 0.9F, 0.9F, 0.6F),
				PartPose.offset(7.8F, -17.7F, -2.3F));

		torso.addOrReplaceChild("missile_2", CubeListBuilder.create()
				.texOffs(178, 98).addBox(-0.45F, -0.45F, -0.3F, 0.9F, 0.9F, 0.6F),
				PartPose.offset(7.8F, -19.9F, -2.3F));

		torso.addOrReplaceChild("missile_3", CubeListBuilder.create()
				.texOffs(178, 98).addBox(-0.45F, -0.45F, -0.3F, 0.9F, 0.9F, 0.6F),
				PartPose.offset(9.9F, -17.7F, -2.3F));

		torso.addOrReplaceChild("missile_4", CubeListBuilder.create()
				.texOffs(178, 98).addBox(-0.45F, -0.45F, -0.3F, 0.9F, 0.9F, 0.6F),
				PartPose.offset(9.9F, -19.9F, -2.3F));

		torso.addOrReplaceChild("missile_5", CubeListBuilder.create()
				.texOffs(178, 98).addBox(-0.45F, -0.45F, -0.3F, 0.9F, 0.9F, 0.6F),
				PartPose.offset(12F, -17.7F, -2.3F));

		torso.addOrReplaceChild("missile_6", CubeListBuilder.create()
				.texOffs(178, 98).addBox(-0.45F, -0.45F, -0.3F, 0.9F, 0.9F, 0.6F),
				PartPose.offset(12F, -19.9F, -2.3F));

		PartDefinition leftLeg = root.addOrReplaceChild("left_leg", CubeListBuilder.create()
				.texOffs(95, 51).addBox(-2.4F, -1.1F, -2.5F, 4.8F, 6F, 5F)
				.texOffs(230, 74).addBox(-2.9F, -0.8F, -3.75F, 5.8F, 4.6F, 1.5F)
				.texOffs(187, 23).addBox(2F, -0.9F, -3.1F, 1.8F, 6F, 6.2F),
				PartPose.offset(4.8F, 4.5F, 0F));

		PartDefinition leftShin = leftLeg.addOrReplaceChild("left_shin", CubeListBuilder.create()
				.texOffs(53, 23).addBox(-3.7F, 12.6F, -6.6F, 7.4F, 1.4F, 11.6F)
				.texOffs(88, 38).addBox(-3.6F, 9.9F, -4.9F, 7.2F, 2.8F, 9F)
				.texOffs(0, 84).addBox(-3.55F, 10.6F, -7.5F, 3.3F, 2.6F, 3.6F)
				.texOffs(35, 98).addBox(-3.15F, 10.2F, -7.3F, 2.5F, 0.6F, 2.2F)
				.texOffs(0, 84).addBox(0.25F, 10.6F, -7.5F, 3.3F, 2.6F, 3.6F)
				.texOffs(35, 98).addBox(0.65F, 10.2F, -7.3F, 2.5F, 0.6F, 2.2F)
				.texOffs(117, 84).addBox(-2F, 10.7F, 3.7F, 4F, 2.6F, 2.6F)
				.texOffs(34, 74).addBox(-2.5F, 7.9F, -2.3F, 5F, 2.6F, 5F)
				.texOffs(167, 0).addBox(-3.75F, 0.8F, -2.9F, 1.3F, 8.2F, 6.6F)
				.texOffs(167, 0).addBox(2.45F, 0.8F, -2.9F, 1.3F, 8.2F, 6.6F)
				.texOffs(242, 63).addBox(3.55F, 2F, -1.2F, 0.7F, 5.2F, 3.2F)
				.texOffs(60, 98).addBox(4F, 2.7F, -0.4F, 0.4F, 0.6F, 1.6F)
				.texOffs(229, 63).addBox(-2.5F, 0.975F, -2.5F, 5F, 8.05F, 0.6F)
				.texOffs(113, 63).addBox(-3F, -1.4F, -2.7F, 6F, 2.8F, 5.4F)
				.texOffs(212, 74).addBox(-2.8F, -2.4F, -5.6F, 5.6F, 4.2F, 2.8F)
				.texOffs(172, 92).addBox(-1.6F, -1.7F, -6F, 3.2F, 2.4F, 0.8F),
				PartPose.offset(0F, 5.5F, 0F));
		leftShin.addOrReplaceChild("plate_1", CubeListBuilder.create().texOffs(116, 51).addBox(-3.5F, -4.4F, -1.1F, 7F, 8.8F, 2.2F),
				PartPose.offsetAndRotation(0F, 4.8F, -3.5F, 0.087F, 0F, 0F));
		leftShin.addOrReplaceChild("plate_2", CubeListBuilder.create().texOffs(145, 74).addBox(-1.3F, -3.2F, -0.45F, 2.6F, 6.4F, 0.9F),
				PartPose.offsetAndRotation(0F, 5.4F, -4.8F, 0.087F, 0F, 0F));

		leftShin.addOrReplaceChild("left_calf_hatch", CubeListBuilder.create()
				.texOffs(55, 63).addBox(-2.7F, -7.7F, -0.85F, 5.4F, 7.8F, 1.5F)
				.texOffs(161, 92).addBox(-2F, -6.9F, 0.3F, 4F, 3F, 1F)
				.texOffs(131, 98).addBox(-1.8F, -1.25F, 0.45F, 3.6F, 0.5F, 0.7F)
				.texOffs(131, 98).addBox(-1.8F, -2.35F, 0.45F, 3.6F, 0.5F, 0.7F)
				.texOffs(131, 98).addBox(-1.8F, -3.45F, 0.45F, 3.6F, 0.5F, 0.7F),
				PartPose.offset(0F, 8.6F, 4.4F));

		PartDefinition rightLeg = root.addOrReplaceChild("right_leg", CubeListBuilder.create()
				.texOffs(95, 51).addBox(-2.4F, -1.1F, -2.5F, 4.8F, 6F, 5F)
				.texOffs(230, 74).addBox(-2.9F, -0.8F, -3.75F, 5.8F, 4.6F, 1.5F)
				.texOffs(187, 23).addBox(-3.8F, -0.9F, -3.1F, 1.8F, 6F, 6.2F),
				PartPose.offset(-4.8F, 4.5F, 0F));

		PartDefinition rightShin = rightLeg.addOrReplaceChild("right_shin", CubeListBuilder.create()
				.texOffs(53, 23).addBox(-3.7F, 12.6F, -6.6F, 7.4F, 1.4F, 11.6F)
				.texOffs(88, 38).addBox(-3.6F, 9.9F, -4.9F, 7.2F, 2.8F, 9F)
				.texOffs(0, 84).addBox(0.25F, 10.6F, -7.5F, 3.3F, 2.6F, 3.6F)
				.texOffs(35, 98).addBox(0.65F, 10.2F, -7.3F, 2.5F, 0.6F, 2.2F)
				.texOffs(0, 84).addBox(-3.55F, 10.6F, -7.5F, 3.3F, 2.6F, 3.6F)
				.texOffs(35, 98).addBox(-3.15F, 10.2F, -7.3F, 2.5F, 0.6F, 2.2F)
				.texOffs(117, 84).addBox(-2F, 10.7F, 3.7F, 4F, 2.6F, 2.6F)
				.texOffs(34, 74).addBox(-2.5F, 7.9F, -2.3F, 5F, 2.6F, 5F)
				.texOffs(167, 0).addBox(2.45F, 0.8F, -2.9F, 1.3F, 8.2F, 6.6F)
				.texOffs(167, 0).addBox(-3.75F, 0.8F, -2.9F, 1.3F, 8.2F, 6.6F)
				.texOffs(242, 63).addBox(-4.25F, 2F, -1.2F, 0.7F, 5.2F, 3.2F)
				.texOffs(60, 98).addBox(-4.4F, 2.7F, -0.4F, 0.4F, 0.6F, 1.6F)
				.texOffs(229, 63).addBox(-2.5F, 0.975F, -2.5F, 5F, 8.05F, 0.6F)
				.texOffs(113, 63).addBox(-3F, -1.4F, -2.7F, 6F, 2.8F, 5.4F)
				.texOffs(212, 74).addBox(-2.8F, -2.4F, -5.6F, 5.6F, 4.2F, 2.8F)
				.texOffs(172, 92).addBox(-1.6F, -1.7F, -6F, 3.2F, 2.4F, 0.8F),
				PartPose.offset(0F, 5.5F, 0F));
		rightShin.addOrReplaceChild("plate_1", CubeListBuilder.create().texOffs(116, 51).addBox(-3.5F, -4.4F, -1.1F, 7F, 8.8F, 2.2F),
				PartPose.offsetAndRotation(0F, 4.8F, -3.5F, 0.087F, 0F, 0F));
		rightShin.addOrReplaceChild("plate_2", CubeListBuilder.create().texOffs(145, 74).addBox(-1.3F, -3.2F, -0.45F, 2.6F, 6.4F, 0.9F),
				PartPose.offsetAndRotation(0F, 5.4F, -4.8F, 0.087F, 0F, 0F));

		rightShin.addOrReplaceChild("right_calf_hatch", CubeListBuilder.create()
				.texOffs(55, 63).addBox(-2.7F, -7.7F, -0.85F, 5.4F, 7.8F, 1.5F)
				.texOffs(161, 92).addBox(-2F, -6.9F, 0.3F, 4F, 3F, 1F)
				.texOffs(131, 98).addBox(-1.8F, -1.25F, 0.45F, 3.6F, 0.5F, 0.7F)
				.texOffs(131, 98).addBox(-1.8F, -2.35F, 0.45F, 3.6F, 0.5F, 0.7F)
				.texOffs(131, 98).addBox(-1.8F, -3.45F, 0.45F, 3.6F, 0.5F, 0.7F),
				PartPose.offset(0F, 8.6F, 4.4F));

		return LayerDefinition.create(mesh, 256, 128);
	}
}
