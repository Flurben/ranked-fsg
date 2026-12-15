package dev.rankedfsg.mixin;

import net.minecraft.entity.EntityType;
import net.minecraft.world.gen.feature.DungeonFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.Random;

@Mixin(DungeonFeature.class)
public interface DungeonFeatureInvoker {
	@Invoker("getMobSpawnerEntity")
	EntityType<?> rankedfsg$getMobSpawnerEntity(Random random);
}
