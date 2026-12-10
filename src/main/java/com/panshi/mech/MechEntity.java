package com.panshi.mech;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * 可駕駛的重裝機甲。
 *
 * <p>流程：右鍵開艙 → 從背後走進去（或再按一次右鍵）→ 艙門鎖上 → 開始操作 → 潛行鍵下車。
 */
public class MechEntity extends PathfinderMob {
	// ---- 想調手感，改這些數字 ----
	private static final double MAX_HEALTH = 120.0;
	private static final double WALK_SPEED = 0.13;
	private static final double JUMP_POWER = 0.55;
	private static final int HATCH_TICKS = 30; // 開關艙時間，20 = 1 秒
	private static final float FIST_DAMAGE = 18.0F;
	private static final int FIST_COOLDOWN = 22;
	private static final float BLADE_DAMAGE = 7.0F;
	private static final int BLADE_COOLDOWN = 11;
	private static final float REPAIR_PER_INGOT = 15.0F;

	public static final int MAX_FUEL = 35; // 噴射燃料，每刻用 1，落地後每刻補 1
	private static final double JET_THRUST = 0.12;
	private static final double JET_MAX_RISE = 0.36;
	private static final double JET_FORWARD = 0.045;

	// 12 連裝機砲：一次齊射 12 發
	private static final int CANNON_BARRELS = 12;
	private static final int CANNON_INTERVAL = 30; // 兩次齊射的間隔，20 = 1 秒
	private static final ResourceKey<DamageType> CANNON_DAMAGE_TYPE = ResourceKey.create(Registries.DAMAGE_TYPE, PanshiMech.id("cannon"));
	private static final float CANNON_DAMAGE = 8.0F; // 每發；12 發全中是 96
	private static final double CANNON_SPREAD = 0.028;
	private static final double CANNON_RANGE = 48.0;
	private static final float CANNON_MAX_HARDNESS = 5.0F; // 打得碎的最硬方塊：石頭 1.5、礦石 3、鐵方塊 5、黑曜石 50
	private static final int CANNON_HEAT = 25; // 每次齊射增加的溫度，滿 100 過熱

	// 旋轉機槍：要先轉起來，之後每刻一發
	private static final ResourceKey<DamageType> GATLING_DAMAGE_TYPE = ResourceKey.create(Registries.DAMAGE_TYPE, PanshiMech.id("gatling"));
	private static final float GATLING_DAMAGE = 2.5F;
	private static final double GATLING_SPREAD = 0.014;
	private static final double GATLING_RANGE = 64.0;
	private static final float GATLING_MAX_HARDNESS = 0.8F; // 只打得碎泥土、玻璃、樹葉這類軟方塊
	private static final int GATLING_HEAT = 1;
	private static final float GATLING_SPIN = 1.0F; // 轉到這個速度才開火，約半秒

	private static final int HEAT_RESUME = 30; // 過熱後降到這裡才能再開火

	public static final int MAX_MISSILES = 6;
	private static final int MISSILE_INTERVAL = 4;
	private static final int MISSILE_RELOAD = 60; // 每枚裝填時間
	private static final double LOCK_RANGE = 48.0;
	private static final double LOCK_CONE = 0.94; // 越接近 1，鎖定範圍越窄

	public static final int SWING_TICKS = 8;
	private static final int RECOIL_TICKS = 8;

	private static final EntityDataAccessor<Boolean> HATCH_OPEN = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> BLADE_MODE = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> SWING_COUNT = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);

	private static final EntityDataAccessor<Boolean> JETTING = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> FIRING = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> OVERHEATED = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> GATLING_MODE = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> GUN_OVERHEATED = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> GUN_HEAT = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> VOLLEY_COUNT = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> HEAT = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> MISSILES = SynchedEntityData.defineId(MechEntity.class, EntityDataSerializers.INT);

	// 動畫進度（0 到 1）。後綴 O 是上一刻的值，用來讓畫面平滑
	private float hatch;
	private float hatchO;
	private float blade;
	private float bladeO;
	private int swingTicks;
	private float barrelSpin;
	private float barrelSpinO;
	private float barrelSpeed;
	private int recoilTicks;

	// 噴射：移動由駕駛員的客戶端計算，所以客戶端要先有自己的判斷
	private int fuel = MAX_FUEL;
	private int airTicks;
	private boolean localPilot;
	private boolean localJump;
	private boolean localJet;

	private int cannonTimer;
	private int salvo;
	private int salvoTimer;
	private int reloadTimer;

	private int attackCooldown;
	private int boardingCooldown;

	public MechEntity(EntityType<? extends MechEntity> type, Level level) {
		super(type, level);
		this.setPersistenceRequired(); // 不會自然消失
	}

	public static AttributeSupplier.Builder createMechAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, MAX_HEALTH)
				.add(Attributes.MOVEMENT_SPEED, WALK_SPEED)
				.add(Attributes.ARMOR, 16.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.STEP_HEIGHT, 1.1) // 直接踏上一格高
				.add(Attributes.CAMERA_DISTANCE, 6.5); // 第三人稱鏡頭拉遠
	}

	@Override
	protected void registerGoals() {
		// 沒有 AI：沒人駕駛時就站著
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(HATCH_OPEN, false);
		builder.define(BLADE_MODE, false);
		builder.define(SWING_COUNT, 0);
		builder.define(JETTING, false);
		builder.define(FIRING, false);
		builder.define(OVERHEATED, false);
		builder.define(HEAT, 0);
		builder.define(GATLING_MODE, false);
		builder.define(GUN_OVERHEATED, false);
		builder.define(GUN_HEAT, 0);
		builder.define(VOLLEY_COUNT, 0);
		builder.define(MISSILES, MAX_MISSILES);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
		super.onSyncedDataUpdated(data);

		if (data == SWING_COUNT && this.tickCount > 1) {
			this.swingTicks = SWING_TICKS;
		} else if (data == VOLLEY_COUNT && this.tickCount > 1) {
			this.recoilTicks = RECOIL_TICKS;
		}
	}

	public void faceDirection(float yaw) {
		this.setYRot(yaw);
		this.yRotO = yaw;
		this.yBodyRot = yaw;
		this.yBodyRotO = yaw;
		this.yHeadRot = yaw;
		this.yHeadRotO = yaw;
	}

	// ---------------------------------------------------------------- 每刻更新

	@Override
	public void tick() {
		super.tick();

		this.hatchO = this.hatch;
		this.hatch = approach(this.hatch, this.isHatchOpen() ? 1.0F : 0.0F, 1.0F / HATCH_TICKS);
		this.bladeO = this.blade;
		this.blade = approach(this.blade, this.isBladeMode() ? 1.0F : 0.0F, 0.125F);

		if (this.swingTicks > 0) {
			this.swingTicks--;
		}

		if (this.recoilTicks > 0) {
			this.recoilTicks--;
		}

		this.airTicks = this.onGround() ? 0 : this.airTicks + 1;

		if (this.isJetting()) {
			this.fuel = Math.max(0, this.fuel - 1);
		} else if (this.onGround()) {
			this.fuel = Math.min(MAX_FUEL, this.fuel + 1);
		}

		this.barrelSpinO = this.barrelSpin;
		this.barrelSpeed = approach(this.barrelSpeed, this.isGatlingFiring() ? 1.1F : 0.0F, 0.1F);
		this.barrelSpin += this.barrelSpeed;

		if (this.level().isClientSide()) {
			if (this.isJetting()) {
				this.spawnJetParticles();
			}

			return;
		}

		this.tickWeapons();

		if (this.attackCooldown > 0) {
			this.attackCooldown--;
		}

		if (this.isVehicle()) {
			this.boardingCooldown = 40; // 下車後 2 秒內不會又被吸進去
		} else if (this.boardingCooldown > 0) {
			this.boardingCooldown--;
		} else if (this.hatch >= 1.0F) {
			this.boardWhoeverStepsIn();
		}

		// 上鎖完成的那一刻
		if (this.hatchO > 0.0F && this.hatch == 0.0F) {
			this.playSound(SoundEvents.IRON_GOLEM_REPAIR, 0.8F, 0.6F);
		}
	}

	private static float approach(float value, float target, float step) {
		return value < target ? Math.min(value + step, target) : Math.max(value - step, target);
	}

	// ---------------------------------------------------------------- 上下車

	@Override
	protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);

		// 鐵錠修理
		if (stack.is(Items.IRON_INGOT) && this.getHealth() < this.getMaxHealth()) {
			if (!this.level().isClientSide()) {
				this.heal(REPAIR_PER_INGOT);
				stack.consume(1, player);
				this.playSound(SoundEvents.IRON_GOLEM_REPAIR, 1.0F, 1.0F);
			}

			return InteractionResult.SUCCESS;
		}

		if (hand != InteractionHand.MAIN_HAND || this.isVehicle()) {
			return InteractionResult.PASS;
		}

		if (!this.level().isClientSide()) {
			if (!this.isHatchOpen()) {
				this.setHatchOpen(true);
			} else if (player.isSecondaryUseActive()) {
				this.setHatchOpen(false); // 潛行＋右鍵：關上空艙
			} else if (this.hatch >= 1.0F) {
				this.board(player);
			}
		}

		return InteractionResult.SUCCESS;
	}

	/** 艙門全開時，從背後走進來的玩家會直接進艙。 */
	private void boardWhoeverStepsIn() {
		Vec3 forward = this.bodyForward();

		for (Player player : this.level().getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(0.1))) {
			Vec3 offset = player.position().subtract(this.position());
			boolean behind = offset.dot(forward) < -0.3;

			if (behind && !player.isSpectator() && !player.isSecondaryUseActive() && !player.isPassenger()) {
				this.board(player);
				return;
			}
		}
	}

	/** 機甲正面的水平方向。 */
	private Vec3 bodyForward() {
		double yaw = Math.toRadians(this.yBodyRot);
		return new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
	}

	private void board(Player player) {
		if (player.startRiding(this)) {
			this.setHatchOpen(false);
		}
	}

	@Override
	protected void removePassenger(Entity passenger) {
		super.removePassenger(passenger);
		this.localPilot = false;
		this.localJump = false;
		this.localJet = false;

		if (!this.level().isClientSide()) {
			this.entityData.set(FIRING, false);
			this.entityData.set(JETTING, false);
			this.salvo = 0;

			if (this.isAlive()) {
				this.setHatchOpen(true);
			}
		}
	}

	/** 下車位置：機甲背後。空間不夠時用原版的位置。 */
	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		Vec3 behind = this.position().subtract(this.bodyForward().scale(1.5));
		AABB space = passenger.getBoundingBox().move(behind.subtract(passenger.position()));
		return this.level().noCollision(passenger, space) ? behind : super.getDismountLocationForPassenger(passenger);
	}

	// ---------------------------------------------------------------- 駕駛

	@Override
	public @Nullable LivingEntity getControllingPassenger() {
		return this.getFirstPassenger() instanceof Player player ? player : null;
	}

	@Override
	protected void tickRidden(Player controller, Vec3 riddenInput) {
		super.tickRidden(controller, riddenInput);

		if (!this.isSealed()) {
			return; // 艙門鎖上前不能動
		}

		this.setRot(controller.getYRot(), controller.getXRot());
		this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();

		if (this.localPilot) {
			this.tickJumpAndJet(controller);
		}
	}

	/** 由駕駛員的客戶端每刻呼叫，告訴機甲空白鍵有沒有按住。 */
	public void setLocalPilotInput(boolean jump) {
		this.localPilot = true;
		this.localJump = jump;
	}

	/** 地面按空白鍵是跳，離地後繼續按住就噴射。只在駕駛員的客戶端執行。 */
	private void tickJumpAndJet(Player controller) {
		Vec3 motion = this.getDeltaMovement();

		if (this.localJump && this.onGround()) {
			this.localJet = false;
			this.setDeltaMovement(motion.x, JUMP_POWER, motion.z);
			return;
		}

		this.localJet = this.localJump && this.airTicks > 4 && this.fuel > 0;

		if (this.localJet) {
			Vec3 push = this.bodyForward().scale(Math.max(0.0F, controller.zza) * JET_FORWARD);
			double rise = Math.max(motion.y, Math.min(motion.y + JET_THRUST, JET_MAX_RISE));
			this.setDeltaMovement(motion.x + push.x, rise, motion.z + push.z);
		}
	}

	private void spawnJetParticles() {
		for (int side = -1; side <= 1; side += 2) {
			Vec3 nozzle = this.bodyPoint(side * 0.31, 1.3, -0.55);
			this.level().addParticle(ParticleTypes.FLAME, nozzle.x, nozzle.y, nozzle.z, 0.0, -0.25, 0.0);
			this.level().addParticle(ParticleTypes.LARGE_SMOKE, nozzle.x, nozzle.y - 0.2, nozzle.z, 0.0, -0.12, 0.0);
		}
	}

	/** 把「左、上、前」的相對位置換成世界座標。 */
	private Vec3 bodyPoint(double left, double up, double forward) {
		Vec3 front = this.bodyForward();
		return this.position().add(front.z * left + front.x * forward, up, -front.x * left + front.z * forward);
	}

	/** 原版用這個判斷會飛的坐騎，避免伺服器把噴射當成飛行外掛。 */
	public boolean isFlyingVehicle() {
		return true;
	}

	@Override
	protected Vec3 getRiddenInput(Player controller, Vec3 selfInput) {
		if (!this.isSealed()) {
			return Vec3.ZERO;
		}

		float forward = controller.zza;
		return new Vec3(controller.xxa * 0.6F, 0.0, forward < 0.0F ? forward * 0.5F : forward);
	}

	@Override
	protected float getRiddenSpeed(Player controller) {
		return (float) this.getAttributeValue(Attributes.MOVEMENT_SPEED);
	}

	// ---------------------------------------------------------------- 左手武器

	/** 只在伺服器端呼叫。 */
	public void handleAction(Player pilot, int action) {
		// 停止類指令不管什麼狀態都要收
		if (action == MechActionPayload.CANNON_STOP) {
			this.entityData.set(FIRING, false);
			return;
		} else if (action == MechActionPayload.JET_STOP) {
			this.entityData.set(JETTING, false);
			return;
		}

		if (!this.isSealed()) {
			return;
		}

		switch (action) {
			case MechActionPayload.CANNON_START -> this.entityData.set(FIRING, true);
			case MechActionPayload.SWITCH_GUN -> {
				this.entityData.set(GATLING_MODE, !this.isGatlingMode());
				this.playSound(SoundEvents.PISTON_EXTEND, 0.8F, 1.6F);
			}
			case MechActionPayload.JET_START -> this.entityData.set(JETTING, true);
			case MechActionPayload.FIRE_MISSILES -> {
				if (this.salvo == 0) {
					this.salvo = this.getMissiles(); // 一次打完彈艙裡的飛彈
				}
			}
			default -> {
			}
		}

		if (action == MechActionPayload.SWITCH_WEAPON) {
			this.entityData.set(BLADE_MODE, !this.isBladeMode());
			this.attackCooldown = Math.max(this.attackCooldown, 10);
			this.playSound(SoundEvents.PISTON_EXTEND, 0.8F, 1.3F);
		} else if (action == MechActionPayload.ATTACK && this.attackCooldown <= 0) {
			this.strikeWithLeftHand(pilot);
		}
	}

	private void strikeWithLeftHand(Player pilot) {
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}

		boolean bladeMode = this.isBladeMode();
		this.attackCooldown = bladeMode ? BLADE_COOLDOWN : FIST_COOLDOWN;
		this.entityData.set(SWING_COUNT, this.entityData.get(SWING_COUNT) + 1);
		this.playSound(SoundEvents.IRON_GOLEM_ATTACK, 1.0F, bladeMode ? 1.5F : 0.7F);

		// 鏈鋸刃範圍大、傷害低；動力拳範圍小、傷害高，還會把敵人打飛
		Vec3 look = pilot.getLookAngle();
		double reach = bladeMode ? 2.4 : 2.0;
		double radius = bladeMode ? 1.8 : 1.1;
		Vec3 center = pilot.getEyePosition().add(0.0, -0.8, 0.0).add(look.scale(reach));
		AABB area = new AABB(center.x - radius, center.y - radius, center.z - radius, center.x + radius, center.y + radius, center.z + radius);

		for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area)) {
			if (target == this || target == pilot || !target.isAlive()) {
				continue;
			}

			boolean hit = target.hurtServer(level, this.damageSources().playerAttack(pilot), bladeMode ? BLADE_DAMAGE : FIST_DAMAGE);

			if (hit && !bladeMode) {
				target.push(look.x * 1.4, 0.45, look.z * 1.4);
			}
		}
	}

	// ---------------------------------------------------------------- 機砲與飛彈

	/** 只在伺服器端執行。 */
	private void tickWeapons() {
		if (!(this.level() instanceof ServerLevel level)) {
			return;
		}

		if (this.entityData.get(JETTING)) {
			if (this.fuel <= 0) {
				this.entityData.set(JETTING, false);
			} else if (this.tickCount % 4 == 0) {
				this.playSound(SoundEvents.FIRE_EXTINGUISH, 0.5F, 0.5F);
			}
		}

		Player pilot = this.getControllingPassenger() instanceof Player player && this.isSealed() ? player : null;

		// 右鍵武器：機砲或旋轉機槍。沒在用的那一把會持續降溫
		if (this.cannonTimer > 0) {
			this.cannonTimer--;
		}

		if (pilot != null && this.isCannonFiring()) {
			if (this.cannonTimer <= 0) {
				this.cannonTimer = CANNON_INTERVAL;
				this.fireCannon(level, pilot);
			}
		} else if (this.entityData.get(HEAT) > 0) {
			this.coolDown(HEAT, OVERHEATED);
		}

		if (pilot != null && this.isGatlingFiring()) {
			if (this.barrelSpeed >= GATLING_SPIN) {
				this.fireGatling(level, pilot);
			}
		} else if (this.entityData.get(GUN_HEAT) > 0) {
			this.coolDown(GUN_HEAT, GUN_OVERHEATED);
		}

		// 飛彈
		if (this.salvoTimer > 0) {
			this.salvoTimer--;
		} else if (this.salvo > 0) {
			if (pilot == null || this.getMissiles() <= 0) {
				this.salvo = 0;
			} else {
				this.salvoTimer = MISSILE_INTERVAL;
				this.launchMissile(level, pilot);
				this.salvo--;
			}
		} else if (this.getMissiles() < MAX_MISSILES && ++this.reloadTimer >= MISSILE_RELOAD) {
			this.reloadTimer = 0;
			this.entityData.set(MISSILES, this.getMissiles() + 1);
		}
	}

	/** 12 管齊射。每發打碎命中點周圍 3x3x3 的方塊。 */
	private void fireCannon(ServerLevel level, Player pilot) {
		this.addHeat(HEAT, OVERHEATED, CANNON_HEAT);
		this.entityData.set(VOLLEY_COUNT, this.entityData.get(VOLLEY_COUNT) + 1);
		DamageSource source = damageSource(level, pilot, CANNON_DAMAGE_TYPE);
		Vec3 look = pilot.getLookAngle();
		Set<BlockPos> hits = new HashSet<>();

		for (int i = 0; i < CANNON_BARRELS; i++) {
			// 4 x 3 排列的砲口
			Vec3 muzzle = this.bodyPoint(-0.81 + (i % 4 - 1.5) * 0.11, 1.42 + (i / 4 - 1) * 0.125, 0.0).add(look.scale(1.35));
			BlockPos hit = this.shoot(level, pilot, muzzle, CANNON_SPREAD, CANNON_RANGE, source, CANNON_DAMAGE, 0.16);

			if (hit != null) {
				hits.add(hit);
			}
		}

		// 12 發都算完才破壞，否則後面的砲彈會從前一發打出的洞飛過去
		for (BlockPos hit : hits) {
			for (BlockPos pos : BlockPos.betweenClosed(hit.offset(-1, -1, -1), hit.offset(1, 1, 1))) {
				this.breakBlock(level, pilot, pos.immutable(), CANNON_MAX_HARDNESS);
			}
		}

		this.playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.2F, 1.3F);
	}

	private void fireGatling(ServerLevel level, Player pilot) {
		this.addHeat(GUN_HEAT, GUN_OVERHEATED, GATLING_HEAT);
		Vec3 muzzle = this.bodyPoint(-0.62, 2.67, 0.0).add(pilot.getLookAngle().scale(0.75));
		BlockPos hit = this.shoot(level, pilot, muzzle, GATLING_SPREAD, GATLING_RANGE, damageSource(level, pilot, GATLING_DAMAGE_TYPE), GATLING_DAMAGE, 0.3);

		if (hit != null) {
			this.breakBlock(level, pilot, hit, GATLING_MAX_HARDNESS);
		}

		if (this.tickCount % 2 == 0) {
			this.playSound(SoundEvents.FIREWORK_ROCKET_BLAST, 0.8F, 1.4F + this.random.nextFloat() * 0.2F);
		}
	}

	private void addHeat(EntityDataAccessor<Integer> heat, EntityDataAccessor<Boolean> overheated, int amount) {
		int value = Math.min(100, this.entityData.get(heat) + amount);
		this.entityData.set(heat, value);

		if (value >= 100) {
			this.entityData.set(overheated, true);
			this.playSound(SoundEvents.FIRE_EXTINGUISH, 1.0F, 0.8F);
		}
	}

	private void coolDown(EntityDataAccessor<Integer> heat, EntityDataAccessor<Boolean> overheated) {
		int value = Math.max(0, this.entityData.get(heat) - 1);
		this.entityData.set(heat, value);

		if (value <= HEAT_RESUME) {
			this.entityData.set(overheated, false);
		}
	}

	/** 從駕駛員的視線射出一發，準星指哪打哪。打中方塊時回傳位置，否則回傳 null。 */
	private @Nullable BlockPos shoot(ServerLevel level, Player pilot, Vec3 muzzle, double spread, double range, DamageSource source, float damage, double tracerStep) {
		Vec3 from = pilot.getEyePosition();
		Vec3 scatter = new Vec3(this.random.nextGaussian(), this.random.nextGaussian(), this.random.nextGaussian()).scale(spread);
		Vec3 to = from.add(pilot.getLookAngle().add(scatter).normalize().scale(range));
		BlockHitResult blockResult = clipBlocks(level, from, to, this);
		boolean hitBlock = blockResult.getType() != HitResult.Type.MISS;
		Vec3 end = hitBlock ? blockResult.getLocation() : to;

		LivingEntity victim = null;
		double nearest = from.distanceToSqr(end);

		for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(1.0))) {
			if (target == this || target == pilot || !target.isAlive() || target.isSpectator()) {
				continue;
			}

			Optional<Vec3> hit = target.getBoundingBox().inflate(0.15).clip(from, end);

			if (hit.isPresent() && from.distanceToSqr(hit.get()) < nearest) {
				nearest = from.distanceToSqr(hit.get());
				victim = target;
				end = hit.get();
			}
		}

		if (victim != null) {
			victim.hurtServer(level, source, damage);
		}

		// 砲口火光、曳光與彈著點
		Vec3 path = end.subtract(muzzle);
		level.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 1, 0.03, 0.03, 0.03, 0.02);

		for (double step = 0.1; step < 1.0; step += tracerStep) {
			Vec3 point = muzzle.add(path.scale(step));
			level.sendParticles(ParticleTypes.CRIT, point.x, point.y, point.z, 1, 0.0, 0.0, 0.0, 0.0);
		}

		level.sendParticles(ParticleTypes.LARGE_SMOKE, end.x, end.y, end.z, 1, 0.05, 0.05, 0.05, 0.0);
		return victim == null && hitBlock ? blockResult.getBlockPos() : null;
	}

	/** 自訂傷害類型：標籤設定了不受受傷無敵時間影響，也不擊退，連射和齊射才會每發都算。 */
	private static DamageSource damageSource(ServerLevel level, Player pilot, ResourceKey<DamageType> type) {
		return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(type), pilot);
	}

	/** 打碎方塊並掉落物品。太硬的、基岩、液體和受保護的區域打不動。 */
	private void breakBlock(ServerLevel level, Player pilot, BlockPos pos, float maxHardness) {
		BlockState state = level.getBlockState(pos);
		float hardness = state.getDestroySpeed(level, pos);

		if (!state.isAir() && hardness >= 0.0F && hardness <= maxHardness && level.mayInteract(pilot, pos)) {
			level.destroyBlock(pos, true, this);
		}
	}

	private void launchMissile(ServerLevel level, Player pilot) {
		int remaining = this.getMissiles() - 1;
		this.entityData.set(MISSILES, remaining);
		this.reloadTimer = 0;

		// 多個目標時輪流分配
		List<LivingEntity> targets = findLockTargets(pilot);
		LivingEntity target = targets.isEmpty() ? null : targets.get(remaining % targets.size());
		Vec3 look = pilot.getLookAngle();
		Vec3 eye = pilot.getEyePosition();
		Vec3 aim = blockHit(level, eye, eye.add(look.scale(LOCK_RANGE)), this);

		Vec3 tube = this.bodyPoint(0.49 + (remaining / 2) * 0.13, 2.42 + (remaining % 2) * 0.14, 0.3);
		MissileEntity missile = new MissileEntity(level, pilot, target, aim);
		missile.setPos(tube.x, tube.y, tube.z);
		missile.setDeltaMovement(look.x * 0.7, look.y * 0.4 + 0.45, look.z * 0.7);
		level.addFreshEntity(missile);
		this.playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.5F, 0.6F);
	}

	/** 視線前方可鎖定的敵人，最靠近準星的排最前面。伺服器與 HUD 共用。 */
	public static List<LivingEntity> findLockTargets(Player pilot) {
		Vec3 eye = pilot.getEyePosition();
		Vec3 look = pilot.getLookAngle();
		List<LivingEntity> found = new ArrayList<>();

		for (LivingEntity entity : pilot.level().getEntitiesOfClass(LivingEntity.class, pilot.getBoundingBox().inflate(LOCK_RANGE))) {
			boolean hostile = entity instanceof Enemy || entity instanceof Player; // 不會鎖定村民和動物

			if (!hostile || entity == pilot || !entity.isAlive() || entity.isSpectator()) {
				continue;
			}

			Vec3 center = entity.getBoundingBox().getCenter();

			if (aimScore(eye, look, entity) > LOCK_CONE && blockHit(pilot.level(), eye, center, pilot).distanceToSqr(center) < 0.01) {
				found.add(entity);
			}
		}

		found.sort(Comparator.comparingDouble(entity -> -aimScore(eye, look, entity)));
		return found;
	}

	private static double aimScore(Vec3 eye, Vec3 look, LivingEntity entity) {
		return entity.getBoundingBox().getCenter().subtract(eye).normalize().dot(look);
	}

	private static BlockHitResult clipBlocks(Level level, Vec3 from, Vec3 to, Entity viewer) {
		return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer));
	}

	/** 射線碰到的第一個方塊位置；沒碰到就回傳終點。 */
	private static Vec3 blockHit(Level level, Vec3 from, Vec3 to, Entity viewer) {
		HitResult hit = clipBlocks(level, from, to, viewer);
		return hit.getType() == HitResult.Type.MISS ? to : hit.getLocation();
	}

	// ---------------------------------------------------------------- 狀態

	public boolean isJetting() {
		return this.localPilot ? this.localJet : this.entityData.get(JETTING);
	}

	public int getFuel() {
		return this.fuel;
	}

	public boolean isCannonFiring() {
		return this.entityData.get(FIRING) && !this.isGatlingMode() && !this.entityData.get(OVERHEATED);
	}

	public boolean isGatlingFiring() {
		return this.entityData.get(FIRING) && this.isGatlingMode() && !this.entityData.get(GUN_OVERHEATED);
	}

	public boolean isGatlingMode() {
		return this.entityData.get(GATLING_MODE);
	}

	/** 機砲後座：剛開火是 1，慢慢回到 0。 */
	public float getRecoil(float partialTick) {
		return Mth.clamp((this.recoilTicks - partialTick) / RECOIL_TICKS, 0.0F, 1.0F);
	}

	/** 目前選用的右鍵武器是否過熱。 */
	public boolean isOverheated() {
		return this.entityData.get(this.isGatlingMode() ? GUN_OVERHEATED : OVERHEATED);
	}

	public int getHeat() {
		return this.entityData.get(this.isGatlingMode() ? GUN_HEAT : HEAT);
	}

	public int getMissiles() {
		return this.entityData.get(MISSILES);
	}

	public float getBarrelSpin(float partialTick) {
		return Mth.lerp(partialTick, this.barrelSpinO, this.barrelSpin);
	}

	public boolean isHatchOpen() {
		return this.entityData.get(HATCH_OPEN);
	}

	private void setHatchOpen(boolean open) {
		if (open != this.isHatchOpen()) {
			this.entityData.set(HATCH_OPEN, open);
			this.playSound(SoundEvents.PISTON_EXTEND, 1.0F, open ? 0.7F : 0.5F);
		}
	}

	/** 艙門已完全關上。 */
	public boolean isSealed() {
		return !this.isHatchOpen() && this.hatch <= 0.0F;
	}

	public boolean isBladeMode() {
		return this.entityData.get(BLADE_MODE);
	}

	public float getHatch(float partialTick) {
		return Mth.lerp(partialTick, this.hatchO, this.hatch);
	}

	public float getBlade(float partialTick) {
		return Mth.lerp(partialTick, this.bladeO, this.blade);
	}

	/** 揮擊動畫進度：0 是沒有揮擊，接近 1 是快結束。 */
	public float getSwing(float partialTick) {
		return this.swingTicks <= 0 ? 0.0F : Mth.clamp((SWING_TICKS - this.swingTicks + partialTick) / SWING_TICKS, 0.0F, 1.0F);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putInt("hatch_open", this.isHatchOpen() ? 1 : 0);
		output.putInt("blade_mode", this.isBladeMode() ? 1 : 0);
		output.putInt("gatling_mode", this.isGatlingMode() ? 1 : 0);
		output.putInt("missiles", this.getMissiles());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		this.entityData.set(HATCH_OPEN, input.getInt("hatch_open").orElse(0) == 1);
		this.entityData.set(BLADE_MODE, input.getInt("blade_mode").orElse(0) == 1);
		this.entityData.set(GATLING_MODE, input.getInt("gatling_mode").orElse(0) == 1);
		this.entityData.set(MISSILES, Mth.clamp(input.getInt("missiles").orElse(MAX_MISSILES), 0, MAX_MISSILES));
		this.hatch = this.hatchO = this.isHatchOpen() ? 1.0F : 0.0F;
		this.blade = this.bladeO = this.isBladeMode() ? 1.0F : 0.0F;
	}

	// ---------------------------------------------------------------- 雜項

	/** 太重了，推不動。 */
	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.IRON_GOLEM_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.IRON_GOLEM_DEATH;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		this.playSound(SoundEvents.IRON_GOLEM_STEP, 1.0F, 0.6F);
	}
}
