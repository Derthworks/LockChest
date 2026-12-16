package io.github.derthworks.lockchest;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.HashMap;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.ChunkLoadEvent;

// Cleanup that costs nothing extra: locks are checked only when a chunk loads anyway.
final class WorldListener implements Listener {
    private static final long DAY = 24L * 60 * 60 * 1000;
    private final LockChest plugin;
    private final Locks locks;

    WorldListener(LockChest plugin) {
        this.plugin = plugin;
        this.locks = plugin.locks();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunk(ChunkLoadEvent event) {
        if (!locks.ready() || !plugin.getConfig().getBoolean("cleanup-on-chunk-load", true)) return;
        Chunk chunk = event.getChunk();
        List<Lock> found = locks.inChunk(chunk.getWorld().getName(), chunk.getX(), chunk.getZ());
        if (found.isEmpty()) return;
        Location at = new Location(chunk.getWorld(), chunk.getX() << 4, 64, chunk.getZ() << 4);
        plugin.tasks().region(at, () -> found.forEach(this::verify), 2);
    }

    // On start, for chunks that were loaded before the plugin. Folia has none worth scanning.
    void verifyLoaded() {
        if (Tasks.folia() || !plugin.getConfig().getBoolean("cleanup-on-chunk-load", true)) return;
        for (Lock lock : List.copyOf(locks.all())) verify(lock);
    }

    private void verify(Lock lock) {
        Block sign = lock.sign().loadedBlock();
        if (sign == null || locks.bySign(lock.sign()) != lock) return;
        if (!Blocks.isSign(sign.getType())) {
            locks.remove(lock);
            return;
        }
        Block target = Blocks.protectedBy(sign);
        if (target == null || target.getType().isAir()) {
            sign.setType(Material.AIR, false);
            locks.remove(lock);
            return;
        }
        if (!locks.marked(sign)) locks.render(sign, lock);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (locks.ready()) locks.seen(event.getPlayer());
        if (plugin.updates() != null) plugin.updates().tell(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (locks.ready()) locks.seen(event.getPlayer());
    }

    // Runs once a day off the main thread. Only memory and the database are touched.
    void expire() {
        int days = plugin.getConfig().getInt("expire-after-days", 0);
        if (days <= 0 || !locks.ready()) return;
        long cutoff = System.currentTimeMillis() - days * DAY;
        Map<UUID, Boolean> online = new HashMap<>();
        for (var player : Bukkit.getOnlinePlayers()) online.put(player.getUniqueId(), true);
        List<Lock> removed = locks.removeIf(lock -> !online.containsKey(lock.owner()) && locks.lastSeen(lock.owner(), lock.created()) < cutoff);
        if (removed.isEmpty()) return;
        removed.forEach(locks::removeSign);
        plugin.getLogger().info("Removed " + removed.size() + " locks of players who have not joined for " + days + " days.");
    }

    static boolean worldMissing(Lock lock) {
        World world = Bukkit.getWorld(lock.sign().world());
        return world == null;
    }
}
