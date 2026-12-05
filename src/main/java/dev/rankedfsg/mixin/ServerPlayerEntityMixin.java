package dev.rankedfsg.mixin;

import dev.rankedfsg.RankedFsg;
import dev.rankedfsg.WorldPlans;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Ranked: players spawn exactly at the world spawn of a filtered world (no random spread). */
@Mixin(ServerPlayerEntity.class)
public abstract class ServerPlayerEntityMixin {
	@Redirect(method = "moveToSpawn", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;getSpawnRadius(Lnet/minecraft/server/world/ServerWorld;)I"))
	private int rankedfsg$exactSpawn(MinecraftServer server, ServerWorld world) {
		boolean filtered = WorldPlans.get(server.getSaveProperties().getGeneratorOptions().getSeed()) != null;
		return RankedFsg.standardizeRng && filtered ? 0 : server.getSpawnRadius(world);
	}
}
