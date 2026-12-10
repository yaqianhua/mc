package com.panshi.mech;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** 客戶端傳給伺服器的操作指令。 */
public record MechActionPayload(int action) implements CustomPacketPayload {
	public static final int SWITCH_WEAPON = 0;
	public static final int ATTACK = 1;
	public static final int CANNON_START = 2;
	public static final int CANNON_STOP = 3;
	public static final int JET_START = 4;
	public static final int JET_STOP = 5;
	public static final int FIRE_MISSILES = 6;
	public static final int SWITCH_GUN = 7;

	public static final CustomPacketPayload.Type<MechActionPayload> TYPE = new CustomPacketPayload.Type<>(PanshiMech.id("action"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MechActionPayload> CODEC =
			StreamCodec.composite(ByteBufCodecs.INT, MechActionPayload::action, MechActionPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
