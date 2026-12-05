package dev.rankedfsg.mixin;

import dev.rankedfsg.RankedFsg;
import dev.rankedfsg.RankedRng;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.SheepEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Random;

/** Ranked: wool from shearing standardized. */
@Mixin(SheepEntity.class)
public abstract class SheepEntityMixin {
	@Redirect(method = "sheared", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/passive/SheepEntity;random:Ljava/util/Random;"))
	private Random rankedfsg$wool(SheepEntity self) {
		Entity e = self;
		return RankedFsg.standardizeRng && e.world instanceof ServerWorld ? RankedRng.stream((ServerWorld) e.world, "wool") : ((EntityAccessor) e).rankedfsg$getRandom();
	}
}
