package com.panshi.mech.test;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import com.panshi.mech.MechEntity;

/** 照玩家的操作順序把機甲跑一遍。 */
@SuppressWarnings("UnstableApiUsage")
public class MechClientTest implements FabricClientGameTest {
	private int failures;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			TestServerContext server = world.getServer();
			server.runCommand("time set noon");
			server.runCommand("difficulty normal");

			// 放出機甲
			server.runCommand("give @p panshi_mech:mech_core");
			context.waitTicks(10);
			context.getInput().lookAt(0.0F, 35.0F);
			context.waitTicks(5);
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(20);
			check("core places a mech", server.computeOnServer(s -> findMech(s) != null));
			context.takeScreenshot("1-placed");

			// 開艙
			context.getInput().lookAt(0.0F, 0.0F);
			context.waitTicks(5);
			context.getInput().pressKey(options -> options.keyUse);
			context.waitTicks(45);
			check("hatch opens", server.computeOnServer(s -> findMech(s).isHatchOpen()));
			context.takeScreenshot("2-open");

			// 從背後走進去
			context.getInput().holdKeyFor(options -> options.keyUp, 40);
			context.waitTicks(45);
			check("walking in boards", server.computeOnServer(s -> player(s).getVehicle() instanceof MechEntity));
			check("hatch seals", server.computeOnServer(s -> findMech(s).isSealed()));
			context.takeScreenshot("3-cockpit");

			// 走路
			Vec3 before = server.computeOnServer(s -> findMech(s).position());
			context.getInput().holdKeyFor(options -> options.keyUp, 40);
			context.waitTicks(10);
			double walked = server.computeOnServer(s -> findMech(s).position()).distanceTo(before);
			check("walks, distance " + walked, walked > 3.0);
			context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
			context.waitTicks(5);
			context.takeScreenshot("4-third-person");

			// 噴射
			double ground = server.computeOnServer(s -> findMech(s).getY());
			double top = ground;
			context.getInput().holdKey(options -> options.keyJump);

			for (int i = 0; i < 60; i++) {
				context.waitTick();
				top = Math.max(top, server.computeOnServer(s -> findMech(s).getY()));

				if (i == 20) {
					context.takeScreenshot("5-jet");
				}
			}

			context.getInput().releaseKey(options -> options.keyJump);
			check("jets, height " + (top - ground), top - ground > 6.0);
			context.waitTicks(80);
			check("still piloting after landing", server.computeOnServer(s -> player(s).getVehicle() instanceof MechEntity));
			context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));

			// 機砲打生物
			context.getInput().lookAt(0.0F, 4.0F);
			context.waitTicks(5);
			server.runCommand("execute at @p run summon husk ~ ~-0.7 ~10 {NoAI:1b}");
			context.waitTicks(5);
			float health = server.computeOnServer(MechClientTest::enemyHealth);
			context.getInput().holdKey(options -> options.keyUse);
			StringBuilder trace = new StringBuilder();

			for (int i = 0; i < 15; i++) {
				context.waitTick();
				String step = server.computeOnServer(s -> findMech(s).getHeat() + "/" + enemyHealth(s) + "/" + player(s).getXRot() + "@" + s.getTickCount());
				trace.append(step).append(' ');
			}

			context.getInput().releaseKey(options -> options.keyUse);
			System.out.println("MECHTEST heat/health/pitch@tick " + trace);
			context.waitTicks(2);
			context.takeScreenshot("6-cannon");
			float left = server.computeOnServer(MechClientTest::enemyHealth);
			check("cannon hurts, " + health + " -> " + left, left <= 0.0F);
			server.runCommand("kill @e[type=husk]");
			context.waitTicks(30);

			// 機砲打方塊
			BlockPos wall = server.computeOnServer(s -> findMech(s).blockPosition().offset(0, 0, 8));
			server.runCommand("fill " + at(wall.offset(-4, 0, 0)) + " " + at(wall.offset(4, 5, 0)) + " stone");
			context.waitTicks(5);
			context.getInput().holdKeyFor(options -> options.keyUse, 30);
			context.waitTicks(5);
			int broken = server.computeOnServer(s -> countAir(s, wall.offset(-4, 0, 0), wall.offset(4, 5, 0)));
			check("cannon breaks stone, " + broken, broken > 8);
			context.takeScreenshot("7-wall");
			server.runCommand("fill " + at(wall.offset(-4, 0, 0)) + " " + at(wall.offset(4, 5, 0)) + " air");

			// 單次齊射對大型目標的傷害
			context.waitTicks(40);
			server.runCommand("execute at @p run summon ravager ~ ~-0.7 ~10 {NoAI:1b}");
			context.waitTicks(5);
			health = server.computeOnServer(MechClientTest::enemyHealth);
			context.getInput().holdKeyFor(options -> options.keyUse, 5);
			context.waitTicks(5);
			left = server.computeOnServer(MechClientTest::enemyHealth);
			check("one volley hits hard, " + health + " -> " + left, health - left > 60.0F);
			server.runCommand("kill @e[type=ravager]");

			// 旋轉機槍
			context.waitTicks(60);
			context.getInput().pressKey(InputConstants.KEY_V);
			context.waitTicks(5);
			check("switches to rotary gun", server.computeOnServer(s -> findMech(s).isGatlingMode()));
			server.runCommand("execute at @p run summon ravager ~ ~-0.7 ~10 {NoAI:1b}");
			context.waitTicks(5);
			health = server.computeOnServer(MechClientTest::enemyHealth);
			context.getInput().holdKeyFor(options -> options.keyUse, 40);
			context.waitTicks(2);
			context.takeScreenshot("7b-rotary");
			left = server.computeOnServer(MechClientTest::enemyHealth);
			int gunHeat = server.computeOnServer(s -> findMech(s).getHeat());
			check("rotary gun shreds, " + health + " -> " + left + " heat " + gunHeat, health - left > 40.0F);
			server.runCommand("kill @e[type=ravager]");
			context.getInput().holdKeyFor(options -> options.keyUse, 130);
			check("rotary gun overheats", server.computeOnServer(s -> findMech(s).isOverheated()));
			context.waitTicks(25);

			// 動力拳，再換鏈鋸刃
			server.runCommand("execute at @p run summon husk ~ ~-0.7 ~2.6 {NoAI:1b}");
			context.waitTicks(5);
			health = server.computeOnServer(MechClientTest::enemyHealth);
			context.getInput().pressKey(options -> options.keyAttack);
			context.waitTicks(10);
			left = server.computeOnServer(MechClientTest::enemyHealth);
			check("fist hurts, " + health + " -> " + left, health > 0.0F && left < health);
			server.runCommand("kill @e[type=husk]");
			context.getInput().pressKey(InputConstants.KEY_R);
			context.waitTicks(30);
			check("switches to chainblade", server.computeOnServer(s -> findMech(s).isBladeMode()));
			context.takeScreenshot("8-chainblade");

			// 飛彈
			server.runCommand("execute at @p run summon husk ~ ~-0.7 ~22 {NoAI:1b}");
			context.waitTicks(10);
			BlockPos floor = server.computeOnServer(s -> findMech(s).blockPosition().offset(0, -1, 22));
			float mechHealth = server.computeOnServer(s -> findMech(s).getHealth());
			context.getInput().pressKey(InputConstants.KEY_G);
			context.waitTicks(12);
			context.takeScreenshot("9-missiles");
			context.waitTicks(80);
			int crater = server.computeOnServer(s -> countAir(s, floor.offset(-6, 0, -6), floor.offset(6, 0, 6)));
			check("missiles leave a crater, " + crater, crater > 10);
			check("missiles kill the target", server.computeOnServer(MechClientTest::enemyHealth) <= 0.0F);
			check("own missiles spare the mech", server.computeOnServer(s -> findMech(s).getHealth()) >= mechHealth);
			context.takeScreenshot("10-crater");

			// 下車
			context.getInput().holdKeyFor(options -> options.keyShift, 5);
			context.waitTicks(45);
			check("sneak dismounts", server.computeOnServer(s -> player(s).getVehicle() == null));
			check("hatch reopens", server.computeOnServer(s -> findMech(s).isHatchOpen()));
			context.takeScreenshot("11-dismounted");
		}

		if (this.failures > 0) {
			throw new AssertionError(this.failures + " mech checks failed");
		}

		System.out.println("MECHTEST ALL PASSED");
	}

	private void check(String name, boolean ok) {
		System.out.println("MECHTEST " + (ok ? "PASS " : "FAIL ") + name);

		if (!ok) {
			this.failures++;
		}
	}

	private static ServerPlayer player(MinecraftServer server) {
		return server.getPlayerList().getPlayers().get(0);
	}

	private static MechEntity findMech(MinecraftServer server) {
		ServerPlayer player = player(server);
		return player.level().getEntitiesOfClass(MechEntity.class, player.getBoundingBox().inflate(64.0)).stream().findFirst().orElse(null);
	}

	private static float enemyHealth(MinecraftServer server) {
		ServerPlayer player = player(server);
		float total = 0.0F;

		for (LivingEntity entity : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(48.0))) {
			if (entity instanceof Enemy) {
				total += entity.getHealth();
			}
		}

		return total;
	}

	private static int countAir(MinecraftServer server, BlockPos from, BlockPos to) {
		int count = 0;

		for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
			if (player(server).level().getBlockState(pos).isAir()) {
				count++;
			}
		}

		return count;
	}

	private static String at(BlockPos pos) {
		return pos.getX() + " " + pos.getY() + " " + pos.getZ();
	}
}
