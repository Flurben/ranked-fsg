package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.RankedWorld;
import dev.rankedfsg.ranked.Rng;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.level.ServerWorldProperties;
import net.minecraft.world.World;
import net.minecraft.world.gen.chunk.SurfaceChunkGenerator;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.BooleanSupplier;

/**
 * Structure starts, features and carvers read the world seed from ServerWorld.getSeed(); in the Nether, use the
 * Nether generator's own seed so its structures follow the independent Nether seed. Also Ranked's weather.
 */
@Mixin(ServerWorld.class)
public abstract class ServerWorldMixin {
	@Shadow @Final private ServerWorldProperties worldProperties;

	/** Create the Ranked world data on the server thread, before worldgen threads need it. */
	@Inject(method = "<init>", at = @At("TAIL"))
	private void rankedfsg$createState(CallbackInfo ci) {
		ServerWorld self = (ServerWorld) (Object) this;
		if (Ranked.filtered(self.getServer())) RankedWorld.of(self);
	}

	/**
	 * Ranked: whenever the rain timer runs out, the next one comes from a seeded stream (clear 12000-179999 ticks, rain
	 * 3600-15599), and the thunder timer is set to the same value, so every rain is a thunderstorm.
	 */
	@Inject(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/ServerWorldProperties;getClearWeatherTime()I"))
	private void rankedfsg$weather(BooleanSupplier shouldKeepTicking, CallbackInfo ci) {
		if (!Ranked.rng() || worldProperties.getRainTime() != 0) return;
		boolean raining = worldProperties.isRaining();
		ServerWorld self = (ServerWorld) (Object) this;
		worldProperties.setRainTime(Rng.of(self.getServer()).get(Rng.Type.RAIN_WITH_THUNDER).nextInt(raining ? 12000 : 168000) + (raining ? 3600 : 12000));
		worldProperties.setThunderTime(worldProperties.getRainTime());
	}

	@Inject(method = "getSeed", at = @At("HEAD"), cancellable = true)
	private void rankedfsg$netherSeed(CallbackInfoReturnable<Long> cir) {
		ServerWorld self = (ServerWorld) (Object) this;
		if (self.getRegistryKey() == World.NETHER && self.getChunkManager() != null
			&& self.getChunkManager().getChunkGenerator() instanceof SurfaceChunkGenerator) {
			cir.setReturnValue(((SurfaceChunkGeneratorAccessor) self.getChunkManager().getChunkGenerator()).rankedfsg$getSeed());
		}
	}
}
