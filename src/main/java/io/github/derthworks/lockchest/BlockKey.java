package io.github.derthworks.lockchest;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;

// A block position by world name, so locks in worlds that are not loaded yet are kept.
public record BlockKey(String world, int x, int y, int z) {
    public static BlockKey of(Block block) {
        return new BlockKey(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
    }

    public static long chunk(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) | (chunkZ & 0xFFFFFFFFL);
    }

    public long chunk() {
        return chunk(x >> 4, z >> 4);
    }

    public World bukkitWorld() {
        return Bukkit.getWorld(world);
    }

    public Location location() {
        World w = bukkitWorld();
        return w == null ? null : new Location(w, x, y, z);
    }

    // Null when the world or chunk is not loaded. Never loads a chunk.
    public Block loadedBlock() {
        World w = bukkitWorld();
        if (w == null || !w.isChunkLoaded(x >> 4, z >> 4)) return null;
        return w.getBlockAt(x, y, z);
    }

    @Override
    public String toString() {
        return world + " " + x + "," + y + "," + z;
    }
}
