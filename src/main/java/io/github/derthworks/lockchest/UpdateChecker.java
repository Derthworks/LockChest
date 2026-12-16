package io.github.derthworks.lockchest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

// Reads Modrinth only. Nothing is downloaded or installed, the server owner updates by hand.
final class UpdateChecker {
    static final String PROJECT = "lockchest";
    private static final long HOURS = 6;
    private final LockChest plugin;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private volatile String latest;

    UpdateChecker(LockChest plugin) {
        this.plugin = plugin;
    }

    void start() {
        plugin.tasks().async(this::check);
        plugin.tasks().asyncTimer(this::check, HOURS * 60, HOURS * 60);
    }

    void check() {
        String current = plugin.getDescription().getVersion();
        String game = Versions.game(Bukkit.getBukkitVersion());
        try {
            String filter = URLEncoder.encode("[\"" + game + "\"]", StandardCharsets.UTF_8);
            HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.modrinth.com/v2/project/" + PROJECT + "/version?game_versions=" + filter))
                    .header("User-Agent", "Derthworks/LockChest/" + current + " (derthworks.com)")
                    .timeout(Duration.ofSeconds(15)).GET().build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) return;
            String best = null;
            for (JsonElement element : JsonParser.parseString(response.body()).getAsJsonArray()) {
                JsonObject version = element.getAsJsonObject();
                if (!"release".equals(version.get("version_type").getAsString())) continue;
                String number = version.get("version_number").getAsString();
                if (best == null || Versions.newer(number, best)) best = number;
            }
            if (best != null && Versions.newer(best, current) && !best.equals(latest)) {
                latest = best;
                plugin.getLogger().info("LockChest " + best + " is out (you have " + current + "): " + link());
            }
        } catch (Exception e) {
            plugin.getLogger().fine("Update check failed: " + e.getMessage());
        }
    }

    void tell(Player player) {
        String found = latest;
        if (found == null || !player.hasPermission("lockchest.update")) return;
        plugin.tasks().entity(player, () -> {
            player.sendMessage(plugin.messages().get("prefix") + plugin.messages().get("update-available", found, plugin.getDescription().getVersion()));
            player.sendMessage(plugin.messages().get("update-link", link()));
        }, 60);
    }

    private String link() {
        return "https://modrinth.com/plugin/" + PROJECT + "/version/" + latest;
    }
}
