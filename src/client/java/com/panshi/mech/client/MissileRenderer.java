package com.panshi.mech.client;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

import com.panshi.mech.MissileEntity;
import com.panshi.mech.PanshiMech;

/** 飛彈彈體，彈頭朝飛行方向。 */
public class MissileRenderer extends EntityRenderer<MissileEntity, MissileRenderer.MissileState> {
	private static final Identifier TEXTURE = PanshiMech.id("textures/entity/missile.png");

	private final MissileModel model;

	public MissileRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.model = new MissileModel(context.bakeLayer(PanshiMechClient.MISSILE_LAYER));
	}

	@Override
	public MissileState createRenderState() {
		return new MissileState();
	}

	@Override
	public void extractRenderState(MissileEntity missile, MissileState state, float partialTick) {
		super.extractRenderState(missile, state, partialTick);
		Vec3 motion = missile.getDeltaMovement();

		if (motion.lengthSqr() > 1.0E-4) {
			state.pitch = (float) Math.atan2(motion.y, Math.sqrt(motion.x * motion.x + motion.z * motion.z));
			state.yaw = (float) Math.atan2(-motion.x, -motion.z);
		}
	}

	@Override
	public void submit(MissileState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		collector.submitModel(this.model, state, poseStack, RenderTypes.armorCutoutNoCull(TEXTURE), state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		super.submit(state, poseStack, collector, camera);
	}

	public static class MissileState extends EntityRenderState {
		public float pitch;
		public float yaw;
	}

	public static class MissileModel extends EntityModel<MissileState> {
		private final ModelPart body;

		public MissileModel(ModelPart root) {
			super(root);
			this.body = root.getChild("body");
		}

		@Override
		public void setupAnim(MissileState state) {
			super.setupAnim(state);
			this.body.xRot = state.pitch;
			this.body.yRot = state.yaw;
		}

		public static LayerDefinition createLayer() {
			MeshDefinition mesh = new MeshDefinition();
			mesh.getRoot().addOrReplaceChild("body", CubeListBuilder.create()
					.texOffs(0, 0).addBox(-1.0F, -1.0F, -3.0F, 2.0F, 2.0F, 7.0F)
					.texOffs(0, 16).addBox(-0.7F, -0.7F, -4.5F, 1.4F, 1.4F, 1.5F)
					.texOffs(16, 16).addBox(-2.2F, -0.2F, 2.0F, 4.4F, 0.4F, 2.0F)
					.texOffs(16, 24).addBox(-0.2F, -2.2F, 2.0F, 0.4F, 4.4F, 2.0F),
					PartPose.offset(0.0F, 2.4F, 0.0F));
			return LayerDefinition.create(mesh, 32, 32);
		}
	}
}
