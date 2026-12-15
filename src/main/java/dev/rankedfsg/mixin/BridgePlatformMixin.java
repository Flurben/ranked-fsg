package dev.rankedfsg.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.rankedfsg.ranked.RankedWorld;
import net.minecraft.structure.NetherFortressGenerator;
import net.minecraft.structure.StructurePiece;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;

/** Records which way each blaze spawner's fortress piece faces (Ranked turns the standardized spawn spots to match). */
@Mixin(NetherFortressGenerator.BridgePlatform.class)
public abstract class BridgePlatformMixin {
	@Inject(method = "generate", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/MobSpawnerLogic;setEntityId(Lnet/minecraft/entity/EntityType;)V"))
	private void rankedfsg$facing(ServerWorldAccess world, StructureAccessor accessor, ChunkGenerator generator, Random random, BlockBox box,
			ChunkPos chunkPos, BlockPos pos, CallbackInfoReturnable<Boolean> cir, @Local(ordinal = 1) BlockPos spawner) {
		if (((StructurePiece) (Object) this).getFacing() != null) {
			RankedWorld.of((net.minecraft.server.world.ServerWorld) world.getWorld()).setSpawnerFacing(spawner, ((StructurePiece) (Object) this).getFacing());
		}
	}
}
