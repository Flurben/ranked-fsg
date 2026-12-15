package dev.rankedfsg.mixin;

import com.mojang.authlib.GameProfile;
import dev.rankedfsg.ranked.Herd;
import dev.rankedfsg.ranked.Portals;
import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.Rng;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;

/**
 * Ranked player rules: the spawn spot is picked from a seeded stream, and in the first 5 ticks the spawn area starts
 * at the exact world spawn and grows one block at a time until a spot fits; a starter herd if no farm animals are
 * near; the modified portal behaviours (see {@link Portals}).
 */
@Mixin(ServerPlayerEntity.class)
public abstract class ServerPlayerEntityMixin extends PlayerEntity {
	@Shadow @Final public MinecraftServer server;
	@Unique private int rankedfsg$radius;
	@Unique private boolean rankedfsg$checked, rankedfsg$found;

	protected ServerPlayerEntityMixin(World world, BlockPos pos, GameProfile profile) {
		super(world, pos, profile);
	}

	@Shadow protected abstract void moveToSpawn(ServerWorld world);

	@Shadow public abstract ServerWorld getServerWorld();

	@Redirect(method = "moveToSpawn", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;getSpawnRadius(Lnet/minecraft/server/world/ServerWorld;)I"))
	private int rankedfsg$spawnRadius(MinecraftServer server, ServerWorld world) {
		if (!Ranked.rngWorld(world)) return server.getSpawnRadius(world);
		rankedfsg$checked = true;
		return server.getTicks() < 5 ? rankedfsg$radius : server.getSpawnRadius(world);
	}

	@Redirect(method = "moveToSpawn", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextInt(I)I"))
	private int rankedfsg$spawnSpot(Random random, int bound) {
		return Ranked.rngWorld(this.world) ? Rng.of(server).get(Rng.Type.SPAWN).nextInt(bound) : random.nextInt(bound);
	}

	@Redirect(method = "moveToSpawn", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerWorld;doesNotCollide(Lnet/minecraft/entity/Entity;)Z"))
	private boolean rankedfsg$spotFits(ServerWorld world, Entity entity) {
		boolean fits = world.doesNotCollide(entity);
		if (fits) rankedfsg$found = true;
		return fits;
	}

	@Inject(method = "moveToSpawn", at = @At("TAIL"))
	private void rankedfsg$growSpawnArea(ServerWorld world, CallbackInfo ci) {
		if (!rankedfsg$found && rankedfsg$checked && server.getSpawnRadius(world) > rankedfsg$radius) {
			rankedfsg$radius++;
			moveToSpawn(world);
		}
	}

	@Inject(method = "moveToSpawn", at = @At("RETURN"))
	private void rankedfsg$herd(ServerWorld world, CallbackInfo ci) {
		if (Ranked.rngWorld(world)) Herd.firstSpawn((ServerPlayerEntity) (Object) this);
	}

	@Inject(method = "tick", at = @At("RETURN"))
	private void rankedfsg$spawnPoint(CallbackInfo ci) {
		if (Ranked.rngWorld(this.world)) Portals.tick((ServerPlayerEntity) (Object) this);
	}

	@Inject(method = "playerTick", at = @At("TAIL"))
	private void rankedfsg$blind(CallbackInfo ci) {
		if (Ranked.rngWorld(this.world)) Portals.checkBlind((ServerPlayerEntity) (Object) this);
	}

	@Inject(method = "changeDimension", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerWorld;removePlayer(Lnet/minecraft/server/network/ServerPlayerEntity;)V", ordinal = 1, shift = At.Shift.AFTER))
	private void rankedfsg$portalTarget(ServerWorld destination, CallbackInfoReturnable<Entity> cir) {
		if (Ranked.rngWorld(destination)) Portals.beforeTravel((ServerPlayerEntity) (Object) this, destination);
	}

	@Inject(method = "changeDimension", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerWorld;removePlayer(Lnet/minecraft/server/network/ServerPlayerEntity;)V", shift = At.Shift.AFTER))
	private void rankedfsg$center(ServerWorld destination, CallbackInfoReturnable<Entity> cir) {
		if (Ranked.rngWorld(destination)) Portals.center(this);
	}
}
