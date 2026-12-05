package dev.rankedfsg.mixin;

import dev.rankedfsg.RankedFsg;
import dev.rankedfsg.RankedRng;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.context.LootContext;
import net.minecraft.util.registry.Registry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Mixin(AbstractBlock.class)
public abstract class AbstractBlockMixin {
	/** Ranked standardizes these block drops: flint, apples, sticks, gilded blackstone, glowstone dust. */
	private static final Set<Block> RANKED_DROPS = new HashSet<>(Arrays.asList(Blocks.GRAVEL, Blocks.OAK_LEAVES,
		Blocks.DARK_OAK_LEAVES, Blocks.DEAD_BUSH, Blocks.GILDED_BLACKSTONE, Blocks.GLOWSTONE));

	@Inject(method = "getDroppedStacks", at = @At("HEAD"))
	private void rankedfsg$standardDrops(BlockState state, LootContext.Builder builder, CallbackInfoReturnable<List<ItemStack>> cir) {
		if (RankedFsg.standardizeRng && RANKED_DROPS.contains(state.getBlock())) {
			builder.random(RankedRng.stream(builder.getWorld(), "block/" + Registry.BLOCK.getId(state.getBlock())));
		}
	}
}
