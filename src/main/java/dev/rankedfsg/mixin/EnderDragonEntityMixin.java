package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.DragonRolls;
import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.Rng;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.boss.dragon.phase.PhaseManager;
import net.minecraft.entity.boss.dragon.phase.PhaseType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ranked: the dragon's own random is seeded from the world seed; perch and strafe rolls are standardized. */
@Mixin(EnderDragonEntity.class)
public abstract class EnderDragonEntityMixin extends MobEntity implements DragonRolls {
	@Shadow @Final private PhaseManager phaseManager;
	@Unique private float rankedfsg$noPerch = 1, rankedfsg$noStrafe = 1, rankedfsg$perchLuck, rankedfsg$strafeLuck;

	protected EnderDragonEntityMixin(EntityType<? extends MobEntity> type, World world) {
		super(type, world);
	}

	@Inject(method = "<init>", at = @At("TAIL"))
	private void rankedfsg$seed(EntityType<? extends EnderDragonEntity> type, World world, CallbackInfo ci) {
		if (world.isClient || !Ranked.rng()) return;
		this.random.setSeed(world.getServer().getOverworld().getSeed() ^ -48916541654143215L);
		rankedfsg$resetPerch();
		rankedfsg$resetStrafe();
	}

	@Inject(method = "tickMovement", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/boss/dragon/phase/Phase;serverTick()V", ordinal = 1))
	private void rankedfsg$landing(CallbackInfo ci) {
		if (Ranked.rng() && phaseManager.getCurrent().getType() == PhaseType.LANDING_APPROACH) rankedfsg$resetPerch();
	}

	@Unique
	private void rankedfsg$resetPerch() {
		rankedfsg$noPerch = 1;
		rankedfsg$perchLuck = Math.max(0.1F, Rng.of(this.getServer()).get(Rng.Type.DRAGON_PERCH).nextFloat());
	}

	@Unique
	private void rankedfsg$resetStrafe() {
		rankedfsg$noStrafe = 1;
		rankedfsg$strafeLuck = Rng.of(this.getServer()).get(Rng.Type.DRAGON_STRAFE).nextFloat();
	}

	@Override
	public boolean rankedfsg$perch(int bound) {
		rankedfsg$noPerch *= (float) (bound - 1) / bound;
		return rankedfsg$noPerch <= rankedfsg$perchLuck;
	}

	@Override
	public boolean rankedfsg$strafe(int bound) {
		rankedfsg$noStrafe *= (float) (bound - 1) / bound;
		boolean strafe = rankedfsg$noStrafe <= rankedfsg$strafeLuck;
		if (strafe) rankedfsg$resetStrafe();
		return strafe;
	}
}
