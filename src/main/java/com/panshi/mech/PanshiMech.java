package com.panshi.mech;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;

/** 模組主入口：註冊機甲、召喚物品、操作封包與駕駛員保護。 */
public class PanshiMech implements ModInitializer {
	public static final String MOD_ID = "panshi_mech";

	private static final ResourceKey<EntityType<?>> MECH_KEY = ResourceKey.create(Registries.ENTITY_TYPE, id("mech"));
	private static final ResourceKey<Item> MECH_CORE_KEY = ResourceKey.create(Registries.ITEM, id("mech_core"));

	public static final EntityType<MechEntity> MECH = Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			MECH_KEY,
			EntityType.Builder.<MechEntity>of(MechEntity::new, MobCategory.MISC)
					.sized(1.6F, 2.6F) // 碰撞箱：寬、高（格）
					.passengerAttachments(1.35F) // 讓駕駛員的眼睛落在機甲頭部高度
					.clientTrackingRange(10)
					.build(MECH_KEY)
	);

	private static final ResourceKey<EntityType<?>> MISSILE_KEY = ResourceKey.create(Registries.ENTITY_TYPE, id("missile"));
	public static final EntityType<MissileEntity> MISSILE = Registry.register(
			BuiltInRegistries.ENTITY_TYPE,
			MISSILE_KEY,
			EntityType.Builder.<MissileEntity>of(MissileEntity::new, MobCategory.MISC)
					.sized(0.3F, 0.3F)
					.clientTrackingRange(8)
					.updateInterval(1) // 會轉彎，所以每刻同步
					.build(MISSILE_KEY)
	);

	public static final Item MECH_CORE = Registry.register(
			BuiltInRegistries.ITEM,
			MECH_CORE_KEY,
			new MechCoreItem(new Item.Properties().setId(MECH_CORE_KEY).stacksTo(1))
	);

	@Override
	public void onInitialize() {
		FabricDefaultAttributeRegistry.register(MECH, MechEntity.createMechAttributes());

		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
				.register(tab -> tab.accept(MECH_CORE));

		PayloadTypeRegistry.serverboundPlay().register(MechActionPayload.TYPE, MechActionPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(MechActionPayload.TYPE, (payload, context) -> {
			// 只接受正在駕駛的玩家，避免別人遙控你的機甲
			if (context.player().getVehicle() instanceof MechEntity mech && mech.getControllingPassenger() == context.player()) {
				mech.handleAction(context.player(), payload.action());
			}
		});

		// 駕駛時右鍵是機砲，所以擋掉原本的使用物品、放方塊、互動
		UseItemCallback.EVENT.register((player, level, hand) -> blockWhilePiloting(player));
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> blockWhilePiloting(player));
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> blockWhilePiloting(player));

		// 艙門關上後，打向駕駛員的攻擊改由機甲承受
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			// 自己的飛彈不會炸傷自己的機甲
			if (entity instanceof MechEntity own && source.is(DamageTypeTags.IS_EXPLOSION)
					&& source.getEntity() != null && source.getEntity() == own.getControllingPassenger()) {
				return false;
			}

			if (!(entity instanceof Player) || !(entity.getVehicle() instanceof MechEntity mech) || !mech.isSealed()) {
				return true;
			}

			// 爆炸和火焰本來就會打到機甲，這裡只擋掉，不重複扣血
			if (source.is(DamageTypeTags.IS_EXPLOSION) || source.is(DamageTypeTags.IS_FIRE)) {
				return false;
			}

			if (source.getDirectEntity() != null) {
				if (mech.level() instanceof ServerLevel level) {
					mech.hurtServer(level, source, amount);
				}

				return false;
			}

			return true; // 溺水、飢餓、虛空等照常
		});
	}

	private static InteractionResult blockWhilePiloting(Player player) {
		return player.getVehicle() instanceof MechEntity ? InteractionResult.FAIL : InteractionResult.PASS;
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
