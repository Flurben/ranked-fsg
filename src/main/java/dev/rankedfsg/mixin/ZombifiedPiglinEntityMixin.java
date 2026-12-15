package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Bastions;
import dev.rankedfsg.ranked.Ranked;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.pathing.EntityNavigation;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.mob.ZombifiedPiglinEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;
import java.util.UUID;

/** Ranked: no natural zombified piglin spawns in bastions; without a target they don't path onto bastion blocks. */
@Mixin(ZombifiedPiglinEntity.class)
public abstract class ZombifiedPiglinEntityMixin extends ZombieEntity {
	@Shadow private UUID targetUuid;

	protected ZombifiedPiglinEntityMixin(EntityType<? extends ZombieEntity> type, World world) {
		super(type, world);
	}

	@Inject(method = "canSpawn(Lnet/minecraft/entity/EntityType;Lnet/minecraft/world/WorldAccess;Lnet/minecraft/entity/SpawnReason;Lnet/minecraft/util/math/BlockPos;Ljava/util/Random;)Z", at = @At("HEAD"), cancellable = true)
	private static void rankedfsg$bastion(EntityType<ZombifiedPiglinEntity> type, WorldAccess world, SpawnReason reason, BlockPos pos, Random random,
			CallbackInfoReturnable<Boolean> cir) {
		if (Bastions.noSpawn(world, pos, reason)) cir.setReturnValue(false);
	}

	@Inject(method = "mobTick", at = @At("HEAD"))
	private void rankedfsg$avoidBastion(CallbackInfo ci) {
		if (Ranked.filtered(this.world)) this.setPathfindingPenalty(Bastions.node(), this.targetUuid != null ? 0.0F : -1.0F);
	}

	@Override
	protected EntityNavigation createNavigation(World world) {
		return new Bastions.Navigation(this, world);
	}
}
