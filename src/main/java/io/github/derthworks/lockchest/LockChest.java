package io.github.derthworks.lockchest;

import io.github.derthworks.lockchest.integrations.Hooks;
import io.github.derthworks.lockchest.storage.Storage;
import java.util.List;
import java.util.logging.Level;
import org.bstats.bukkit.Metrics;
import org.bstats.charts.SimplePie;
import org.bukkit.plugin.java.JavaPlugin;

public final class LockChest extends JavaPlugin {
    // bstats.org plugin id: https://bstats.org/plugin/bukkit/LockChest/36089
    private static final int BSTATS_ID = 36089;

    private Tasks tasks;
    private Messages messages;
    private Blocks blocks;
    private Storage storage;
    private Locks locks;
    private Hooks hooks;
    private UpdateChecker updates;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getConfig().options().copyDefaults(true);
        saveConfig();
        tasks = Tasks.create(this);
        messages = new Messages(this);
        messages.load(getConfig().getString("language", "en"));
        blocks = new Blocks();
        blocks.load(getConfig().getStringList("lockable"), getLogger());

        storage = new Storage(getDataFolder(), getConfig().getConfigurationSection("storage"), getLogger());
        locks = new Locks(this, storage);
        try {
            storage.open();
            locks.load();
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Could not open " + storage.type() + " storage. Locked blocks stay shut, but no lock can be made or changed until this is fixed and the server restarts.", e);
        }
        hooks = new Hooks(this);
        List<String> active = hooks.start();

        LockCommand command = new LockCommand(this);
        getCommand("lockchest").setExecutor(command);
        getCommand("lockchest").setTabCompleter(command);
        WorldListener world = new WorldListener(this);
        getServer().getPluginManager().registerEvents(new LockListener(this), this);
        getServer().getPluginManager().registerEvents(world, this);
        tasks.global(world::verifyLoaded, 40);
        tasks.asyncTimer(world::expire, 10, 24 * 60);

        if (getConfig().getBoolean("update-checker", true)) {
            updates = new UpdateChecker(this);
            updates.start();
        }
        if (getConfig().getBoolean("metrics", true) && BSTATS_ID > 0) {
            Metrics metrics = new Metrics(this, BSTATS_ID);
            metrics.addCustomChart(new SimplePie("storage", storage::type));
            metrics.addCustomChart(new SimplePie("locks", () -> bucket(locks.size())));
            metrics.addCustomChart(new SimplePie("language", () -> getConfig().getString("language", "en")));
        }
        getLogger().info("Ready on " + (Tasks.folia() ? "Folia" : getServer().getName()) + " " + Versions.game(getServer().getBukkitVersion())
                + ", " + locks.size() + " locks in " + storage.type() + ", " + blocks.count() + " lockable blocks"
                + (active.isEmpty() ? "." : ", with " + String.join(", ", active) + "."));
    }

    @Override
    public void onDisable() {
        if (tasks != null) tasks.cancelAll();
        if (storage != null) storage.close();
    }

    void reload() {
        reloadConfig();
        messages.load(getConfig().getString("language", "en"));
        blocks.load(getConfig().getStringList("lockable"), getLogger());
    }

    static String bucket(int n) {
        if (n == 0) return "0";
        if (n < 100) return "1-99";
        if (n < 1000) return "100-999";
        if (n < 10000) return "1000-9999";
        return "10000+";
    }

    public Tasks tasks() { return tasks; }
    public Messages messages() { return messages; }
    public Blocks blocks() { return blocks; }
    public Locks locks() { return locks; }
    public Hooks hooks() { return hooks; }
    UpdateChecker updates() { return updates; }
}
