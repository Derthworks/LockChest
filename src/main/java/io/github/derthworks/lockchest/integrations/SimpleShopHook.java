package io.github.derthworks.lockchest.integrations;

import java.lang.reflect.Method;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.plugin.Plugin;

// SimpleShop shops are never locked, so the two plugins' signs do not clash.
final class SimpleShopHook {
    private volatile Method isShop;
    private volatile Plugin shop;

    boolean isShop(Location at) {
        try {
            if (isShop == null) {
                Plugin found = Bukkit.getPluginManager().getPlugin("SimpleShop");
                if (found == null) return false;
                isShop = found.getClass().getMethod("isShopBlock", Location.class);
                shop = found;
            }
            return (boolean) isShop.invoke(shop, at);
        } catch (Throwable t) {
            return false;
        }
    }
}
