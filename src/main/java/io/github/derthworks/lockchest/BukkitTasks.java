package io.github.derthworks.lockchest;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

final class BukkitTasks implements Tasks {
    private static final long MINUTE = 20L * 60;
    private final Plugin plugin;

    BukkitTasks(Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void region(Location at, Runnable task, long delayTicks) {
        Bukkit.getScheduler().runTaskLater(plugin, task, delayTicks);
    }

    @Override
    public void entity(Entity entity, Runnable task, long delayTicks) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (entity.isValid()) task.run();
        }, delayTicks);
    }

    @Override
    public void global(Runnable task, long delayTicks) {
        Bukkit.getScheduler().runTaskLater(plugin, task, delayTicks);
    }

    @Override
    public void async(Runnable task) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, task);
    }

    @Override
    public void asyncTimer(Runnable task, long delayMinutes, long periodMinutes) {
        Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, task, delayMinutes * MINUTE, periodMinutes * MINUTE);
    }

    @Override
    public void cancelAll() {
        Bukkit.getScheduler().cancelTasks(plugin);
    }
}
