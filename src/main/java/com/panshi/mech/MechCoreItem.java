package com.panshi.mech;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** 對地面按右鍵，放出一台背對你的機甲，走上前就能進艙。 */
public class MechCoreItem extends Item {
	public MechCoreItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		Player player = context.getPlayer();

		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}

		float yaw = player == null ? 0.0F : player.getYRot();
		Vec3 spot = context.getClickLocation();

		MechEntity mech = new MechEntity(PanshiMech.MECH, level);
		mech.setPos(spot.x, spot.y, spot.z);
		mech.faceDirection(yaw);

		if (!level.noCollision(mech)) {
			return InteractionResult.FAIL; // 空間不夠就不放
		}

		level.addFreshEntity(mech);

		if (player != null) {
			context.getItemInHand().consume(1, player);
		}

		return InteractionResult.SUCCESS;
	}
}
