package dev.rankedfsg.mixin;

import dev.rankedfsg.RankedFsg;
import dev.rankedfsg.RankedRng;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.boss.dragon.phase.AbstractPhase;
import net.minecraft.entity.boss.dragon.phase.StrafePlayerPhase;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Random;

/** Ranked dragon: standardized direction changes and target heights while strafing. */
@Mixin(StrafePlayerPhase.class)
public abstract class StrafePlayerPhaseMixin extends AbstractPhase {
	public StrafePlayerPhaseMixin(EnderDragonEntity dragon) {
		super(dragon);
	}

	@Redirect(method = "method_6860", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextInt(I)I"))
	private int rankedfsg$direction(Random random, int bound) {
		if (!RankedFsg.standardizeRng || !(this.dragon.world instanceof ServerWorld)) return random.nextInt(bound);
		return RankedRng.stream((ServerWorld) this.dragon.world, "dragon/direction/strafe").nextInt(bound);
	}

	@Redirect(method = "method_6861", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextFloat()F"))
	private float rankedfsg$height(Random random) {
		if (!RankedFsg.standardizeRng || !(this.dragon.world instanceof ServerWorld)) return random.nextFloat();
		return RankedRng.stream((ServerWorld) this.dragon.world, "dragon/height/strafe").nextFloat();
	}
}
