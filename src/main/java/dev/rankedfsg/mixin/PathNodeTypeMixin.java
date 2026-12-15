package dev.rankedfsg.mixin;

import net.minecraft.entity.ai.pathing.PathNodeType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;

/** Adds Ranked's extra path node type (solid bastion blocks, for zombified piglins), default penalty 0. */
@Mixin(PathNodeType.class)
public abstract class PathNodeTypeMixin {
	@Shadow @Final @Mutable private static PathNodeType[] field_24; // the enum's values

	@Inject(method = "<clinit>", at = @At("TAIL"))
	private static void rankedfsg$addBastionType(CallbackInfo ci) {
		PathNodeType[] values = Arrays.copyOf(field_24, field_24.length + 1);
		values[values.length - 1] = PathNodeTypeAccessor.rankedfsg$create("RANKEDFSG_BASTION", values.length - 1, 0.0F);
		field_24 = values;
	}
}
