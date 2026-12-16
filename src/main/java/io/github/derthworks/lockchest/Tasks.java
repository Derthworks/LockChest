package io.github.derthworks.lockchest;

import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

// Folia runs each region on its own thread, so block and entity work must go through the right scheduler.
public interface Tasks {
    void region(Location at, Runnable task, long delayTicks);

    void entity(Entity entity, Runnable task, long delayTicks);

    void global(Runnable task, long delayTicks);

    void async(Runnable task);

    void asyncTimer(Runnable task, long delayMinutes, long periodMinutes);

    void cancelAll();

    static boolean folia() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    static Tasks create(Plugin plugin) {
        return folia() ? new FoliaTasks(plugin) : new BukkitTasks(plugin);
    }
}
