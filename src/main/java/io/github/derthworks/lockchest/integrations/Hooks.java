package io.github.derthworks.lockchest.integrations;

import io.github.derthworks.lockchest.LockChest;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.entity.Player;

// Optional plugins. Each one is only loaded when its plugin is on the server.
public final class Hooks {
    private final LockChest plugin;
    private TownyHook towny;
    private SimpleShopHook simpleShop;

    public Hooks(LockChest plugin) {
        this.plugin = plugin;
    }

    public List<String> start() {
        List<String> active = new ArrayList<>();
        var pm = plugin.getServer().getPluginManager();
        if (pm.isPluginEnabled("Towny")) {
            try {
                towny = TownyHook.start(plugin);
                active.add("Towny");
            } catch (Throwable t) {
                plugin.getLogger().warning("Towny support could not start: " + t);
            }
        }
        if (pm.isPluginEnabled("PlotSquared") && PlotSquaredHook.register(plugin)) active.add("PlotSquared");
        if (pm.isPluginEnabled("SimpleShop")) {
            simpleShop = new SimpleShopHook();
            active.add("SimpleShop");
        }
        return active;
    }

    public boolean ownerValid(UUID owner, Location at) {
        return towny == null || !plugin.getConfig().getBoolean("integrations.towny.owner-must-be-resident", true) || towny.ownerValid(owner, at);
    }

    public boolean townManager(Player player, Location at) {
        return towny != null && plugin.getConfig().getBoolean("integrations.towny.managers-can-remove", true) && towny.manager(player, at);
    }

    public boolean isShop(Location at) {
        return simpleShop != null && plugin.getConfig().getBoolean("integrations.simpleshop.ignore-shops", true) && simpleShop.isShop(at);
    }
}
