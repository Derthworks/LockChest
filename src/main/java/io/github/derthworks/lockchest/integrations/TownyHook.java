package io.github.derthworks.lockchest.integrations;

import com.palmergames.bukkit.towny.TownyAPI;
import com.palmergames.bukkit.towny.event.town.TownRuinedEvent;
import com.palmergames.bukkit.towny.object.Resident;
import com.palmergames.bukkit.towny.object.Town;
import com.palmergames.bukkit.towny.object.TownBlock;
import com.palmergames.bukkit.towny.object.WorldCoord;
import com.palmergames.bukkit.towny.permissions.TownyPerms;
import io.github.derthworks.lockchest.BlockKey;
import io.github.derthworks.lockchest.Lock;
import io.github.derthworks.lockchest.LockChest;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

// Build rights are already checked through the normal block place event. This adds town rules.
final class TownyHook implements Listener {
    private final LockChest plugin;

    private TownyHook(LockChest plugin) {
        this.plugin = plugin;
    }

    // Kept inside this class so nothing outside it touches Towny types when Towny is missing.
    static TownyHook start(LockChest plugin) {
        TownyAPI.getInstance();
        TownyHook hook = new TownyHook(plugin);
        plugin.getServer().getPluginManager().registerEvents(hook, plugin);
        return hook;
    }

    // In a town, a lock works while its owner owns the plot, lives in the town or is trusted there.
    boolean ownerValid(UUID owner, Location at) {
        try {
            TownBlock block = TownyAPI.getInstance().getTownBlock(at);
            if (block == null || !block.hasTown()) return true;
            Town town = block.getTownOrNull();
            if (town == null) return true;
            Resident plotOwner = block.getResidentOrNull();
            if (plotOwner != null && owner.equals(plotOwner.getUUID())) return true;
            Resident resident = TownyAPI.getInstance().getResident(owner);
            if (resident == null) return false;
            if (town.equals(resident.getTownOrNull())) return true;
            return town.hasTrustedResident(resident) || block.hasTrustedResident(resident);
        } catch (Exception e) {
            return true;
        }
    }

    boolean manager(Player player, Location at) {
        try {
            TownBlock block = TownyAPI.getInstance().getTownBlock(at);
            if (block == null || !block.hasTown()) return false;
            Town town = block.getTownOrNull();
            Resident resident = TownyAPI.getInstance().getResident(player.getUniqueId());
            if (town == null || resident == null || !town.equals(resident.getTownOrNull())) return false;
            return town.isMayor(resident) || TownyPerms.hasAssistantTownRank(resident);
        } catch (Exception e) {
            return false;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRuin(TownRuinedEvent event) {
        if (!plugin.getConfig().getBoolean("integrations.towny.remove-locks-on-ruin", true)) return;
        Set<String> chunks = new HashSet<>();
        for (TownBlock block : event.getTown().getTownBlocks()) {
            WorldCoord coord = block.getWorldCoord();
            chunks.add(coord.getWorldName() + ":" + coord.getX() + ":" + coord.getZ());
        }
        if (chunks.isEmpty()) return;
        // Towny plots are 16 blocks by default, the same as chunks.
        List<Lock> removed = plugin.locks().removeIf(lock -> {
            BlockKey k = lock.sign();
            return chunks.contains(k.world() + ":" + (k.x() >> 4) + ":" + (k.z() >> 4));
        });
        removed.forEach(plugin.locks()::removeSign);
        if (!removed.isEmpty()) plugin.getLogger().info("Town " + event.getTown().getName() + " fell to ruin, " + removed.size() + " locks removed.");
    }
}
