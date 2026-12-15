package dev.rankedfsg.ranked;

import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.MobSpawnerBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldAccess;

/** Ranked's fix for MC-198957: lakes, ruined portals and structures don't overwrite end portal frames or silverfish spawners. */
public final class Spawners {
	private Spawners() {}

	public static boolean protectedBlock(WorldAccess world, BlockPos pos) {
		if (world.getBlockState(pos).isOf(Blocks.END_PORTAL_FRAME)) return true;
		if (!world.getBlockState(pos).isOf(Blocks.SPAWNER)) return false;
		BlockEntity be = world.getBlockEntity(pos);
		if (!(be instanceof MobSpawnerBlockEntity)) return false;
		CompoundTag data = ((MobSpawnerBlockEntity) be).getLogic().toTag(new CompoundTag()).getCompound("SpawnData");
		return "minecraft:silverfish".equals(data.getString("id"));
	}
}
