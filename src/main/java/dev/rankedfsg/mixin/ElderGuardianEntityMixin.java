package dev.rankedfsg.mixin;

import dev.rankedfsg.RankedFsg;
import net.minecraft.entity.mob.ElderGuardianEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

/** Ranked: elder guardians never give mining fatigue (the effect only goes to the players this list returns). */
@Mixin(ElderGuardianEntity.class)
public abstract class ElderGuardianEntityMixin {
	@Redirect(method = "mobTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerWorld;getPlayers(Ljava/util/function/Predicate;)Ljava/util/List;"))
	private List<ServerPlayerEntity> rankedfsg$noFatigue(ServerWorld world, Predicate<? super ServerPlayerEntity> predicate) {
		return RankedFsg.standardizeRng ? Collections.emptyList() : world.getPlayers(predicate);
	}
}
