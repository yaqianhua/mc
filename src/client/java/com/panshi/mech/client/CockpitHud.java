package com.panshi.mech.client;

import java.util.List;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import com.panshi.mech.MechEntity;

/** 第一人稱畫座艙框和儀表；第三人稱只留一塊小面板。 */
public final class CockpitHud {
	private static final int FRAME = 0xF0101319;
	private static final int FRAME_EDGE = 0xFF3A4250;
	private static final int PANEL = 0xB0101319;
	private static final int AMBER = 0xFFFFB030;
	private static final int AMBER_DIM = 0xFF6A4A18;
	private static final int RED = 0xFFFF4A3A;

	private static Component lockName;

	private CockpitHud() {
	}

	/** 每 4 刻重新搜尋一次飛彈鎖定目標。 */
	public static void updateLock(Player pilot) {
		if (pilot.tickCount % 4 == 0) {
			List<LivingEntity> targets = MechEntity.findLockTargets(pilot);
			lockName = targets.isEmpty() ? null : targets.get(0).getName();
		}
	}

	public static void extract(GuiGraphicsExtractor graphics, DeltaTracker tickCounter) {
		Minecraft client = Minecraft.getInstance();

		if (client.player == null || !(client.player.getVehicle() instanceof MechEntity mech)) {
			return;
		}

		int width = graphics.guiWidth();
		int height = graphics.guiHeight();
		boolean cockpit = client.options.getCameraType().isFirstPerson();

		if (cockpit) {
			drawFrame(graphics, width, height);
		}

		int panelX = cockpit ? 22 : 6;
		int panelY = cockpit ? 22 : 6;
		drawStatus(graphics, client.font, mech, panelX, panelY);
		drawWeapons(graphics, client.font, mech, panelX, panelY + 55);
		drawReticle(graphics, width / 2, height / 2);
	}

	private static void drawFrame(GuiGraphicsExtractor graphics, int width, int height) {
		// 上下左右的框
		bar(graphics, 0, 0, width, 12);
		bar(graphics, 0, height - 4, width, height);
		bar(graphics, 0, 0, 12, height);
		bar(graphics, width - 12, 0, width, height);

		// 四個階梯狀切角
		for (int i = 0; i < 6; i++) {
			int length = 60 - i * 10;
			int y = 12 + i * 4;
			graphics.fill(width - 12 - length, y, width - 12, y + 4, FRAME);
			graphics.fill(12, height - 8 - i * 4, 12 + length, height - 4 - i * 4, FRAME);
			graphics.fill(width - 12 - length, height - 8 - i * 4, width - 12, height - 4 - i * 4, FRAME);
		}

		graphics.fill(12, 12, width - 12, 13, FRAME_EDGE);
		graphics.fill(width / 2 - 24, 4, width / 2 + 24, 7, AMBER);
	}

	private static void bar(GuiGraphicsExtractor graphics, int x1, int y1, int x2, int y2) {
		graphics.fill(x1, y1, x2, y2, FRAME);
	}

	/** 第三人稱原版不畫準星，所以自己畫；鎖定時變紅。 */
	private static void drawReticle(GuiGraphicsExtractor graphics, int x, int y) {
		int color = lockName != null ? RED : AMBER;

		for (int side = -1; side <= 1; side += 2) {
			int edge = x + side * 11;
			graphics.fill(edge, y - 5, edge + 1, y + 6, color);
			graphics.fill(Math.min(edge, edge - side * 3), y - 5, Math.max(edge, edge - side * 3) + 1, y - 4, color);
			graphics.fill(Math.min(edge, edge - side * 3), y + 5, Math.max(edge, edge - side * 3) + 1, y + 6, color);
		}

		graphics.fill(x, y, x + 1, y + 1, color);
	}

	private static void drawWeapons(GuiGraphicsExtractor graphics, Font font, MechEntity mech, int x, int y) {
		boolean hot = mech.isOverheated();
		graphics.fill(x, y, x + 124, y + 81, PANEL);
		graphics.fill(x, y, x + 2, y + 81, hot ? RED : AMBER);

		graphics.text(font, Component.translatable(mech.isGatlingMode() ? "hud.panshi_mech.gatling" : "hud.panshi_mech.cannon"), x + 8, y + 5, AMBER);
		y += 15;

		graphics.text(font, Component.translatable("hud.panshi_mech.fuel"), x + 8, y + 5, AMBER);
		gauge(graphics, x + 62, y + 7, mech.getFuel() / (float) MechEntity.MAX_FUEL, AMBER);

		graphics.text(font, Component.translatable(hot ? "hud.panshi_mech.overheat" : "hud.panshi_mech.heat"), x + 8, y + 20, hot ? RED : AMBER);
		gauge(graphics, x + 62, y + 22, mech.getHeat() / 100.0F, hot ? RED : AMBER);

		graphics.text(font, Component.translatable("hud.panshi_mech.missiles"), x + 8, y + 35, AMBER);

		for (int i = 0; i < MechEntity.MAX_MISSILES; i++) {
			graphics.fill(x + 62 + i * 9, y + 36, x + 68 + i * 9, y + 43, i < mech.getMissiles() ? AMBER : AMBER_DIM);
		}

		Component lock = lockName == null
				? Component.translatable("hud.panshi_mech.no_lock")
				: Component.translatable("hud.panshi_mech.lock").append(lockName);
		graphics.text(font, lock, x + 8, y + 51, lockName == null ? AMBER_DIM : RED);
	}

	private static void gauge(GuiGraphicsExtractor graphics, int x, int y, float value, int color) {
		graphics.fill(x, y, x + 54, y + 5, AMBER_DIM);
		graphics.fill(x, y, x + Math.round(54.0F * Mth.clamp(value, 0.0F, 1.0F)), y + 5, color);
	}

	private static void drawStatus(GuiGraphicsExtractor graphics, Font font, MechEntity mech, int x, int y) {
		float hull = Mth.clamp(mech.getHealth() / mech.getMaxHealth(), 0.0F, 1.0F);
		boolean critical = hull < 0.25F;

		graphics.fill(x, y, x + 124, y + 52, PANEL);
		graphics.fill(x, y, x + 2, y + 52, critical ? RED : AMBER);

		// 裝甲
		graphics.text(font, Component.translatable("hud.panshi_mech.hull").append(" " + Math.round(hull * 100.0F) + "%"), x + 8, y + 5, critical ? RED : AMBER);

		for (int i = 0; i < 12; i++) {
			int color = i < Math.ceil(hull * 12.0F) ? (critical ? RED : AMBER) : AMBER_DIM;
			graphics.fill(x + 8 + i * 9, y + 16, x + 15 + i * 9, y + 21, color);
		}

		// 左手武器
		graphics.text(font, Component.translatable(mech.isBladeMode() ? "hud.panshi_mech.blade" : "hud.panshi_mech.fist"), x + 8, y + 26, AMBER);

		// 最後一行：鎖艙、警告或速度
		if (!mech.isSealed()) {
			graphics.text(font, Component.translatable("hud.panshi_mech.sealing"), x + 8, y + 39, AMBER);
		} else if (critical) {
			graphics.text(font, Component.translatable("hud.panshi_mech.warning"), x + 8, y + 39, RED);
		} else {
			double dx = mech.getX() - mech.xo;
			double dz = mech.getZ() - mech.zo;
			int speed = (int) Math.round(Math.sqrt(dx * dx + dz * dz) * 20.0 * 3.6);
			graphics.text(font, Component.translatable("hud.panshi_mech.speed").append(" " + speed + " km/h"), x + 8, y + 39, AMBER);
		}
	}
}
