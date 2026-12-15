package dev.rankedfsg.mixin;

import net.minecraft.entity.ai.pathing.PathNodeType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(PathNodeType.class)
public interface PathNodeTypeAccessor {
	@Invoker("<init>")
	static PathNodeType rankedfsg$create(String name, int ordinal, float defaultPenalty) {
		throw new AssertionError();
	}
}
