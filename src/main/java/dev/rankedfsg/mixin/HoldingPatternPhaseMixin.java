package dev.rankedfsg.mixin;

import dev.rankedfsg.RankedFsg;
import dev.rankedfsg.RankedRng;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.boss.dragon.phase.AbstractPhase;
import net.minecraft.entity.boss.dragon.phase.HoldingPatternPhase;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Random;

/** Ranked dragon: standardized perch, strafe, direction changes and target heights (0-15 instead of 0-20). */
@Mixin(HoldingPatternPhase.class)
public abstract class HoldingPatternPhaseMixin extends AbstractPhase {
	public HoldingPatternPhaseMixin(EnderDragonEntity dragon) {
		super(dragon);
	}

	private ServerWorld rankedfsg$world() {
		return RankedFsg.standardizeRng && this.dragon.world instanceof ServerWorld ? (ServerWorld) this.dragon.world : null;
	}

	/** vanilla: nextInt(crystals + 3) == 0 starts the landing approach (perch) */
	@Redirect(method = "method_6841", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextInt(I)I", ordinal = 0))
	private int rankedfsg$perch(Random random, int bound) {
		ServerWorld w = rankedfsg$world();
		if (w == null) return random.nextInt(bound);
		return RankedRng.dragonPerch(w, bound) ? 0 : 1;
	}

	/** vanilla: nextInt(distance + 2) == 0 || nextInt(crystals + 2) == 0 strafes the player; both odds merged here */
	@Redirect(method = "method_6841", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextInt(I)I", ordinal = 1))
	private int rankedfsg$strafe(Random random, int bound) {
		ServerWorld w = rankedfsg$world();
		if (w == null) return random.nextInt(bound);
		int crystals = this.dragon.getFight() == null ? 0 : this.dragon.getFight().getAliveEndCrystals();
		double chance = 1.0 - (1.0 - 1.0 / bound) * (1.0 - 1.0 / (crystals + 2));
		return RankedRng.dragonStrafe(w, chance) ? 0 : 1;
	}

	@Redirect(method = "method_6841", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextInt(I)I", ordinal = 2))
	private int rankedfsg$strafeSecondRoll(Random random, int bound) {
		return rankedfsg$world() == null ? random.nextInt(bound) : 1; // already decided by the merged roll above
	}

	@Redirect(method = "method_6841", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextInt(I)I", ordinal = 3))
	private int rankedfsg$direction(Random random, int bound) {
		ServerWorld w = rankedfsg$world();
		return w == null ? random.nextInt(bound) : RankedRng.stream(w, "dragon/direction/holding").nextInt(bound);
	}

	@Redirect(method = "method_6842", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextFloat()F"))
	private float rankedfsg$height(Random random) {
		ServerWorld w = rankedfsg$world();
		// vanilla offset is nextFloat() * 20; Ranked's zero-cycle offset is 0-15 blocks
		return w == null ? random.nextFloat() : RankedRng.stream(w, "dragon/height/holding").nextFloat() * 0.75F;
	}
}
