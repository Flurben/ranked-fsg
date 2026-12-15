package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.DragonRolls;
import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.Rng;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.boss.dragon.phase.AbstractPhase;
import net.minecraft.entity.boss.dragon.phase.HoldingPatternPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;

import java.util.Random;

/**
 * Ranked dragon, circling: standardized perch and strafe rolls, path direction changes from a stream, and node
 * heights from a stream with offsets of 0-15 instead of 0-20.
 */
@Mixin(HoldingPatternPhase.class)
public abstract class HoldingPatternPhaseMixin extends AbstractPhase {
	protected HoldingPatternPhaseMixin(EnderDragonEntity dragon) {
		super(dragon);
	}

	@Redirect(method = "method_6841", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextInt(I)I", ordinal = 0))
	private int rankedfsg$perch(Random random, int bound) {
		if (!Ranked.rng()) return random.nextInt(bound);
		return ((DragonRolls) this.dragon).rankedfsg$perch(bound) ? 0 : 1;
	}

	@Redirect(method = "method_6841", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextInt(I)I"),
		slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/BlockPos;getSquaredDistance(Lnet/minecraft/util/math/Position;Z)D"),
			to = @At(value = "INVOKE", target = "Lnet/minecraft/entity/boss/dragon/phase/HoldingPatternPhase;method_6843(Lnet/minecraft/entity/player/PlayerEntity;)V")))
	private int rankedfsg$strafe(Random random, int bound) {
		if (!Ranked.rng()) return random.nextInt(bound);
		return ((DragonRolls) this.dragon).rankedfsg$strafe(bound) ? 0 : 1;
	}

	@Redirect(method = "method_6841", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextInt(I)I", ordinal = 3))
	private int rankedfsg$direction(Random random, int bound) {
		return Ranked.rng() && this.dragon.getServer() != null ? Rng.of(this.dragon.getServer()).get(Rng.Type.DRAGON_PATH).nextInt(bound) : random.nextInt(bound);
	}

	@Redirect(method = "method_6842", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextFloat()F"))
	private float rankedfsg$height(Random random) {
		if (!Ranked.rng() || this.dragon.getServer() == null) return random.nextFloat();
		Random heights = Rng.of(this.dragon.getServer()).get(Rng.Type.DRAGON_HEIGHT);
		heights.nextFloat(); // Ranked skips one value per node
		return heights.nextFloat();
	}

	@ModifyConstant(method = "method_6842", constant = @Constant(floatValue = 20.0F))
	private float rankedfsg$lowerNodes(float range) {
		return Ranked.rng() ? range - Ranked.LOWER_NODE : range;
	}
}
