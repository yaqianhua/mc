package com.panshi.mech.client;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;

import com.panshi.mech.MechActionPayload;
import com.panshi.mech.MechEntity;
import com.panshi.mech.PanshiMech;

/** 客戶端入口：模型、按鍵、左鍵攻擊、座艙 HUD。 */
public class PanshiMechClient implements ClientModInitializer {
	public static final ModelLayerLocation MECH_LAYER = new ModelLayerLocation(PanshiMech.id("mech"), "main");
	public static final ModelLayerLocation MISSILE_LAYER = new ModelLayerLocation(PanshiMech.id("missile"), "main");

	private int sendDelay;
	private boolean cannonHeld;
	private boolean cannonArmed;
	private boolean jetSent;

	@Override
	public void onInitializeClient() {
		ModelLayerRegistry.registerModelLayer(MECH_LAYER, MechModel::createLayer);
		EntityRenderers.register(PanshiMech.MECH, MechRenderer::new);

		ModelLayerRegistry.registerModelLayer(MISSILE_LAYER, MissileRenderer.MissileModel::createLayer);
		EntityRenderers.register(PanshiMech.MISSILE, MissileRenderer::new);

		// 畫在最底層，才不會蓋住準星、快捷欄和血量
		HudElementRegistry.attachElementBefore(VanillaHudElements.CROSSHAIR, PanshiMech.id("cockpit"), CockpitHud::extract);

		KeyMapping.Category category = KeyMapping.Category.register(PanshiMech.id("controls"));
		KeyMapping switchWeapon = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.panshi_mech.switch_weapon",
				InputConstants.Type.KEYBOARD,
				InputConstants.KEY_R,
				category
		));

		KeyMapping fireMissiles = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.panshi_mech.fire_missiles",
				InputConstants.Type.KEYBOARD,
				InputConstants.KEY_G,
				category
		));

		KeyMapping switchGun = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.panshi_mech.switch_gun",
				InputConstants.Type.KEYBOARD,
				InputConstants.KEY_V,
				category
		));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (this.sendDelay > 0) {
				this.sendDelay--;
			}

			while (switchWeapon.consumeClick()) {
				if (client.player != null && client.player.getVehicle() instanceof MechEntity) {
					send(MechActionPayload.SWITCH_WEAPON);
				}
			}

			while (switchGun.consumeClick()) {
				if (client.player != null && client.player.getVehicle() instanceof MechEntity) {
					send(MechActionPayload.SWITCH_GUN);
				}
			}

			while (fireMissiles.consumeClick()) {
				if (client.player != null && client.player.getVehicle() instanceof MechEntity) {
					send(MechActionPayload.FIRE_MISSILES);
				}
			}

			this.tickHeldControls(client);
		});

		// 駕駛時，左鍵改成機甲左手攻擊；按住會連續攻擊
		ClientPreAttackCallback.EVENT.register((client, player, clickCount) -> {
			if (!(player.getVehicle() instanceof MechEntity)) {
				return false;
			}

			if (this.sendDelay <= 0) {
				send(MechActionPayload.ATTACK);
				this.sendDelay = 3;
			}

			return true;
		});
	}

	/** 需要按住的操作：空白鍵噴射、右鍵機砲。只有狀態改變時才送封包。 */
	private void tickHeldControls(Minecraft client) {
		if (client.player == null || !(client.player.getVehicle() instanceof MechEntity mech)) {
			this.cannonHeld = false;
			this.cannonArmed = false;
			this.jetSent = false;
			return;
		}

		mech.setLocalPilotInput(client.options.keyJump.isDown());

		if (mech.isJetting() != this.jetSent) {
			this.jetSent = mech.isJetting();
			send(this.jetSent ? MechActionPayload.JET_START : MechActionPayload.JET_STOP);
		}

		// 用右鍵進艙時手還按著，要先放開一次才會開火
		boolean useDown = client.options.keyUse.isDown();

		if (!useDown && mech.isSealed()) {
			this.cannonArmed = true;
		}

		boolean wantsFire = useDown && this.cannonArmed;

		if (wantsFire != this.cannonHeld) {
			this.cannonHeld = wantsFire;
			send(wantsFire ? MechActionPayload.CANNON_START : MechActionPayload.CANNON_STOP);
		}

		CockpitHud.updateLock(client.player);
	}

	private static void send(int action) {
		ClientPlayNetworking.send(new MechActionPayload(action));
	}
}
