package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Portals;
import dev.rankedfsg.ranked.Ranked;
import net.minecraft.entity.Entity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.PortalForcer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ranked's portal building (see {@link Portals#create}). */
@Mixin(PortalForcer.class)
public abstract class PortalForcerMixin {
	@Shadow @Final private ServerWorld world;

	@Inject(method = "createPortal", at = @At("HEAD"), cancellable = true)
	private void rankedfsg$createPortal(Entity entity, CallbackInfoReturnable<Boolean> cir) {
		if (Ranked.rngWorld(this.world)) cir.setReturnValue(Portals.create(this.world, entity));
	}
}
