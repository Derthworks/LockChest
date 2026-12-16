package io.github.derthworks.lockchest.integrations;

import io.github.derthworks.lockchest.BlockKey;
import io.github.derthworks.lockchest.Lock;
import io.github.derthworks.lockchest.LockChest;
import java.lang.reflect.Method;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

// Reflection only, so no PlotSquared version is tied to the build.
final class PlotSquaredHook implements Listener {
    private final LockChest plugin;

    private PlotSquaredHook(LockChest plugin) {
        this.plugin = plugin;
    }

    @SuppressWarnings("unchecked")
    static boolean register(LockChest plugin) {
        PlotSquaredHook hook = new PlotSquaredHook(plugin);
        try {
            for (String name : List.of("com.plotsquared.core.events.PlotClearEvent", "com.plotsquared.core.events.PlotDeleteEvent")) {
                Class<? extends Event> type = (Class<? extends Event>) Class.forName(name);
                Bukkit.getPluginManager().registerEvent(type, hook, EventPriority.MONITOR, (l, e) -> hook.handle(e), plugin, true);
            }
            return true;
        } catch (Throwable t) {
            plugin.getLogger().warning("PlotSquared support could not start: " + t);
            return false;
        }
    }

    private void handle(Event event) {
        if (!plugin.getConfig().getBoolean("integrations.plotsquared.remove-locks-on-clear", true)) return;
        try {
            Object plot = call(event, "getPlot");
            if (plot == null) return;
            Object corners = call(plot, "getCorners");
            if (!(corners instanceof Object[] c) || c.length < 2) return;
            int x0 = (int) call(c[0], "getX"), z0 = (int) call(c[0], "getZ");
            int x1 = (int) call(c[1], "getX"), z1 = (int) call(c[1], "getZ");
            Object world = call(plot, "getWorldName");
            if (!(world instanceof String name)) return;
            int minX = Math.min(x0, x1), maxX = Math.max(x0, x1), minZ = Math.min(z0, z1), maxZ = Math.max(z0, z1);
            List<Lock> removed = plugin.locks().removeIf(lock -> {
                BlockKey k = lock.sign();
                return k.world().equals(name) && k.x() >= minX && k.x() <= maxX && k.z() >= minZ && k.z() <= maxZ;
            });
            if (!removed.isEmpty()) plugin.getLogger().info("A plot was cleared, " + removed.size() + " locks removed.");
        } catch (Throwable t) {
            plugin.getLogger().warning("Could not read a PlotSquared event: " + t);
        }
    }

    private static Object call(Object target, String method) throws ReflectiveOperationException {
        Method m = target.getClass().getMethod(method);
        return m.invoke(target);
    }
}
