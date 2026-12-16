package io.github.derthworks.lockchest;

import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

final class Messages {
    private static final String[] BUNDLED = {"en", "tr"};
    private final JavaPlugin plugin;
    private YamlConfiguration lang;

    Messages(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    void load(String language) {
        for (String code : BUNDLED) {
            if (!new File(plugin.getDataFolder(), "lang/" + code + ".yml").exists()) plugin.saveResource("lang/" + code + ".yml", false);
        }
        File file = new File(plugin.getDataFolder(), "lang/" + language + ".yml");
        if (!file.exists()) {
            plugin.getLogger().warning("lang/" + language + ".yml not found, using English.");
            file = new File(plugin.getDataFolder(), "lang/en.yml");
        }
        lang = YamlConfiguration.loadConfiguration(file);
        try (var in = plugin.getResource("lang/en.yml")) {
            if (in != null) lang.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));
        } catch (java.io.IOException ignored) {
        }
    }

    String get(String key, Object... args) {
        String text = lang.getString(key, key);
        for (int i = 0; i < args.length; i++) text = text.replace("{" + i + "}", String.valueOf(args[i]));
        return ChatColor.translateAlternateColorCodes('&', text);
    }

    void send(CommandSender to, String key, Object... args) {
        to.sendMessage(get("prefix") + get(key, args));
    }
}
