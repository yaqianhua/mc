package com.panshi.mech.client;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;

import com.panshi.mech.MechEntity;
import com.panshi.mech.PanshiMech;

public class MechRenderer extends MobRenderer<MechEntity, MechRenderState, MechModel> {
	private static final Identifier TEXTURE = PanshiMech.id("textures/entity/mech.png");
	private static final Identifier GLOW_TEXTURE = PanshiMech.id("textures/entity/mech_glow.png");

	public MechRenderer(EntityRendererProvider.Context context) {
		super(context, new MechModel(context.bakeLayer(PanshiMechClient.MECH_LAYER)), 1.0F);
		this.addLayer(new GlowLayer(this));
	}

	@Override
	public MechRenderState createRenderState() {
		return new MechRenderState();
	}

	@Override
	public void extractRenderState(MechEntity mech, MechRenderState state, float partialTick) {
		super.extractRenderState(mech, state, partialTick);
		state.hatch = mech.getHatch(partialTick);
		state.blade = mech.getBlade(partialTick);
		state.swing = mech.getSwing(partialTick);
		state.barrelSpin = mech.getBarrelSpin(partialTick);
		state.recoil = mech.getRecoil(partialTick);
		state.jetting = mech.isJetting();
		state.missiles = mech.getMissiles();

		Minecraft client = Minecraft.getInstance();
		state.cockpitView = client.player != null
				&& client.player.getVehicle() == mech
				&& client.options.getCameraType().isFirstPerson();
	}

	@Override
	public Identifier getTextureLocation(MechRenderState state) {
		return TEXTURE;
	}

	/** 琥珀色燈光：同一個模型用最大亮度再畫一次，貼圖上只有燈。 */
	private static class GlowLayer extends RenderLayer<MechRenderState, MechModel> {
		GlowLayer(RenderLayerParent<MechRenderState, MechModel> parent) {
			super(parent);
		}

		@Override
		public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, MechRenderState state, float yRot, float xRot) {
			collector.submitModel(this.getParentModel(), state, poseStack, RenderTypes.armorCutoutNoCull(GLOW_TEXTURE), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
		}
	}
}
