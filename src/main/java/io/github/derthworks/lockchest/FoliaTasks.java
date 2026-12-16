package io.github.derthworks.lockchest;

import java.util.concurrent.TimeUnit;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

// Loaded only on Folia, so Spigot never touches these Paper classes.
final class FoliaTasks implements Tasks {
    private final Plugin plugin;

    FoliaTasks(Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void region(Location at, Runnable task, long delayTicks) {
        Bukkit.getRegionScheduler().runDelayed(plugin, at, t -> task.run(), Math.max(1, delayTicks));
    }

    @Override
    public void entity(Entity entity, Runnable task, long delayTicks) {
        entity.getScheduler().runDelayed(plugin, t -> task.run(), null, Math.max(1, delayTicks));
    }

    @Override
    public void global(Runnable task, long delayTicks) {
        Bukkit.getGlobalRegionScheduler().runDelayed(plugin, t -> task.run(), Math.max(1, delayTicks));
    }

    @Override
    public void async(Runnable task) {
        Bukkit.getAsyncScheduler().runNow(plugin, t -> task.run());
    }

    @Override
    public void asyncTimer(Runnable task, long delayMinutes, long periodMinutes) {
        Bukkit.getAsyncScheduler().runAtFixedRate(plugin, t -> task.run(), delayMinutes, periodMinutes, TimeUnit.MINUTES);
    }

    @Override
    public void cancelAll() {
        Bukkit.getAsyncScheduler().cancelTasks(plugin);
        Bukkit.getGlobalRegionScheduler().cancelTasks(plugin);
    }
}
