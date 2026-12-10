package com.panshi.mech;

import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** 肩載飛彈：先向上彈射，再轉向目標。爆炸會像 TNT 一樣破壞方塊。 */
public class MissileEntity extends ThrowableItemProjectile {
	private static final float BLAST_POWER = 6.0F; // 苦力怕 3、TNT 4、終界水晶 6
	private static final float PIERCED_RESISTANCE = 1.5F; // 石頭、礦石、鐵方塊等抗爆最多算這麼多，越小彈坑越大

	/** 穿甲：削弱一般方塊的抗爆。黑曜石、基岩和水（抗爆 100 以上）維持原樣。 */
	private static final ExplosionDamageCalculator PIERCING = new ExplosionDamageCalculator() {
		@Override
		public Optional<Float> getBlockExplosionResistance(Explosion explosion, BlockGetter level, BlockPos pos, BlockState block, FluidState fluid) {
			return super.getBlockExplosionResistance(explosion, level, pos, block, fluid)
					.map(resistance -> resistance < 50.0F ? Math.min(resistance, PIERCED_RESISTANCE) : resistance);
		}
	};

	private static final double MAX_SPEED = 1.5;
	private static final double TURN_RATE = 0.4; // 0 到 1，越大轉彎越急
	private static final int BOOST_TICKS = 5;
	private static final int LIFETIME = 100;

	// 只有伺服器知道目標，客戶端照同步的速度移動
	private @Nullable LivingEntity target;
	private @Nullable Vec3 aimPoint;

	public MissileEntity(EntityType<? extends ThrowableItemProjectile> type, Level level) {
		super(type, level);
		this.setNoGravity(true);
	}

	public MissileEntity(Level level, LivingEntity owner, @Nullable LivingEntity target, Vec3 aimPoint) {
		super(PanshiMech.MISSILE, owner, level, new ItemStack(Items.FIREWORK_ROCKET));
		this.setNoGravity(true);
		this.target = target;
		this.aimPoint = aimPoint;
	}

	@Override
	protected Item getDefaultItem() {
		return Items.FIREWORK_ROCKET;
	}

	@Override
	public void tick() {
		if (this.level().isClientSide()) {
			this.level().addParticle(ParticleTypes.FLAME, this.getX(), this.getY(), this.getZ(), 0.0, 0.0, 0.0);
			this.level().addParticle(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY(), this.getZ(), 0.0, 0.02, 0.0);
		} else if (this.tickCount > LIFETIME) {
			this.detonate();
			return;
		} else if (this.tickCount > BOOST_TICKS) {
			this.steer();
		}

		super.tick();
	}

	private void steer() {
		if (this.target != null && this.target.isAlive()) {
			this.aimPoint = this.target.getBoundingBox().getCenter();
		}

		if (this.aimPoint == null) {
			return;
		}

		Vec3 toTarget = this.aimPoint.subtract(this.position());

		// 到了瞄準點就引爆，避免在原地繞圈
		if (toTarget.lengthSqr() < 1.0) {
			this.detonate();
			return;
		}

		Vec3 motion = this.getDeltaMovement();
		double speed = Math.min(MAX_SPEED, motion.length() + 0.12);
		Vec3 heading = motion.normalize().scale(1.0 - TURN_RATE).add(toTarget.normalize().scale(TURN_RATE)).normalize();
		this.setDeltaMovement(heading.x * speed, heading.y * speed, heading.z * speed);
	}

	/** 不會撞到發射它的駕駛員和機甲。 */
	@Override
	protected boolean canHitEntity(Entity entity) {
		Entity owner = this.getOwner();
		return super.canHitEntity(entity) && entity != owner && (owner == null || entity != owner.getVehicle());
	}

	@Override
	protected void onHit(HitResult hitResult) {
		super.onHit(hitResult);

		if (!this.level().isClientSide()) {
			this.detonate();
		}
	}

	private void detonate() {
		if (!this.isRemoved()) {
			this.discard();
			this.level().explode(this, null, PIERCING, this.position(), BLAST_POWER, false, Level.ExplosionInteraction.TNT);
		}
	}
}
