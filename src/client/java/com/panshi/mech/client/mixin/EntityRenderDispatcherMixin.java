package com.panshi.mech.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;

import com.panshi.mech.MechEntity;

/** 玩家進了機甲就不畫出來，免得手腳穿出裝甲。 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
	@ModifyReturnValue(method = "shouldRender", at = @At("RETURN"))
	private boolean panshi_mech$hidePilot(boolean original, @Local(argsOnly = true) Entity entity) {
		return original && !(entity.getVehicle() instanceof MechEntity);
	}
}
