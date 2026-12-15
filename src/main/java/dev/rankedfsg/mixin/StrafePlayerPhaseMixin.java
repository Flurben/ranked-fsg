package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.Rng;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.boss.dragon.phase.AbstractPhase;
import net.minecraft.entity.boss.dragon.phase.StrafePlayerPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Random;

/** Ranked dragon, strafing: path direction changes and node heights come from streams. */
@Mixin(StrafePlayerPhase.class)
public abstract class StrafePlayerPhaseMixin extends AbstractPhase {
	protected StrafePlayerPhaseMixin(EnderDragonEntity dragon) {
		super(dragon);
	}

	@Redirect(method = "method_6861", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextFloat()F"))
	private float rankedfsg$height(Random random) {
		return Ranked.rng() && this.dragon.getServer() != null ? Rng.of(this.dragon.getServer()).get(Rng.Type.DRAGON_STRAFE_HEIGHT).nextFloat() : random.nextFloat();
	}

	@Redirect(method = "method_6860", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextInt(I)I"))
	private int rankedfsg$direction(Random random, int bound) {
		return Ranked.rng() && this.dragon.getServer() != null ? Rng.of(this.dragon.getServer()).get(Rng.Type.DRAGON_STRAFE_PATH).nextInt(bound) : random.nextInt(bound);
	}
}
