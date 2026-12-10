package com.panshi.mech.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** 每一幀從機甲抄下來給模型用的資料。 */
public class MechRenderState extends LivingEntityRenderState {
	public float hatch;
	public float blade;
	public float swing;
	public float barrelSpin;
	public float recoil;
	public boolean jetting;
	public int missiles;
	/** 自己正以第一人稱駕駛這台機甲：只畫雙臂。 */
	public boolean cockpitView;
}
