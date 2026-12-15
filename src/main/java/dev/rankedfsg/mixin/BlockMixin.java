package dev.rankedfsg.mixin;

import dev.rankedfsg.ranked.Ranked;
import dev.rankedfsg.ranked.Rng;
import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Random;

/** Ranked: where a broken block's item pops out inside the block is seeded by the block's position. */
@Mixin(Block.class)
public abstract class BlockMixin {
	@Redirect(method = "dropStack", at = @At(value = "FIELD", target = "Lnet/minecraft/world/World;random:Ljava/util/Random;", opcode = Opcodes.GETFIELD))
	private static Random rankedfsg$dropOffset(World world, World w, BlockPos pos, ItemStack stack) {
		return Ranked.rng() && world instanceof ServerWorld ? Rng.of((ServerWorld) world).get(Rng.Type.ITEM_DROP_OFFSET, pos, world) : world.random;
	}
}
