package com.panshi.mech.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;

import com.panshi.mech.MechEntity;

/** 第一人稱駕駛時，隱藏玩家自己的手和手上物品。 */
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonHandsMixin {
	@Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
	private void panshi_mech$hideHands(CallbackInfo info) {
		Minecraft client = Minecraft.getInstance();

		if (client.player != null && client.player.getVehicle() instanceof MechEntity) {
			info.cancel();
		}
	}
}
