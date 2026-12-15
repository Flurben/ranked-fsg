package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.ChunkLootSeeds;
import net.minecraft.world.ChunkRegion;
import net.minecraft.world.gen.ChunkRandom;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import java.util.HashMap;
import java.util.Map;

@Mixin(ChunkRegion.class)
public abstract class ChunkRegionMixin implements ChunkLootSeeds {
	@Unique private final Map<Long, ChunkRandom> rankedfsg$loot = new HashMap<>();

	@Shadow public abstract long getSeed();

	@Override
	public ChunkRandom rankedfsg$lootRandom(int chunkStartX, int chunkStartZ) {
		return rankedfsg$loot.computeIfAbsent(((long) chunkStartX << 32) ^ (chunkStartZ & 0xFFFFFFFFL), k -> {
			ChunkRandom random = new ChunkRandom();
			random.setDecoratorSeed(random.setPopulationSeed(getSeed(), chunkStartX, chunkStartZ), 11, 4);
			return random;
		});
	}
}
