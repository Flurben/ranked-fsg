package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.Rng;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.DeadBushBlock;
import net.minecraft.block.GravelBlock;
import net.minecraft.block.LeavesBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.context.LootContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** Ranked: every block's drops come from a seeded stream (gravel, dead bushes, leaves, glowstone, melons: their own). */
@Mixin(AbstractBlock.class)
public abstract class AbstractBlockMixin {
	@Shadow protected abstract Block asBlock();

	@Inject(method = "getDroppedStacks", at = @At("HEAD"))
	private void rankedfsg$dropStream(BlockState state, LootContext.Builder builder, CallbackInfoReturnable<List<ItemStack>> cir) {
		if (!Ranked.rng()) return;
		Rng rng = Rng.of(builder.getWorld().getServer());
		Block block = asBlock();
		if (block instanceof GravelBlock) builder.random(rng.get(Rng.Type.FLINT));
		else if (block instanceof DeadBushBlock) builder.random(rng.get(Rng.Type.DEAD_BUSH));
		else if (block instanceof LeavesBlock) builder.random(rng.get(Rng.Type.LEAVES));
		else if (block == Blocks.GLOWSTONE) builder.random(rng.get(Rng.Type.GLOWSTONES_DROP));
		else if (block == Blocks.MELON) builder.random(rng.get(Rng.Type.MELONS_DROP));
		else builder.random(rng.get(block.getLootTableId()));
	}
}
