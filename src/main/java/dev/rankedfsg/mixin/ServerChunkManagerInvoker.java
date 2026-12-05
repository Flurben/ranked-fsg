package dev.rankedfsg.mixin;

import com.mojang.datafixers.util.Either;
import net.minecraft.server.world.ChunkHolder;
import net.minecraft.server.world.ServerChunkManager;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.concurrent.CompletableFuture;

/** Non-blocking chunk requests, so the probe can generate many chunks in parallel (server thread only). */
@Mixin(ServerChunkManager.class)
public interface ServerChunkManagerInvoker {
	@Invoker("getChunkFuture")
	CompletableFuture<Either<Chunk, ChunkHolder.Unloaded>> rankedfsg$getChunkFuture(int chunkX, int chunkZ, ChunkStatus status, boolean create);
}
