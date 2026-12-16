package io.github.derthworks.lockchest;

import io.github.derthworks.lockchest.storage.Storage;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

// All locks live in memory, so checks never wait on the database. Every change is written through to storage.
public final class Locks {
    private final LockChest plugin;
    private final Storage storage;
    private final NamespacedKey mark;
    private final Map<BlockKey, Lock> bySign = new ConcurrentHashMap<>();
    private final Map<String, Map<Long, Set<BlockKey>>> byChunk = new ConcurrentHashMap<>();
    private final Map<UUID, Storage.Seen> players = new ConcurrentHashMap<>();
    private final Map<String, UUID> names = new ConcurrentHashMap<>();
    private volatile boolean ready;

    Locks(LockChest plugin, Storage storage) {
        this.plugin = plugin;
        this.storage = storage;
        this.mark = new NamespacedKey(plugin, "lock");
    }

    void load() throws java.sql.SQLException {
        for (Map.Entry<UUID, Storage.Seen> e : storage.loadPlayers().entrySet()) remember(e.getKey(), e.getValue());
        for (Lock lock : storage.loadLocks()) index(lock);
        ready = true;
    }

    // False when storage failed to start. Then marked signs still keep strangers out.
    public boolean ready() {
        return ready;
    }

    public int size() {
        return bySign.size();
    }

    public Collection<Lock> all() {
        return bySign.values();
    }

    // Lookups

    public Lock bySign(BlockKey key) {
        return bySign.get(key);
    }

    public Lock bySign(Block sign) {
        return bySign.isEmpty() ? null : bySign.get(BlockKey.of(sign));
    }

    public Lock at(Block block) {
        if (!near(block)) return null;
        for (Block part : Blocks.parts(block)) {
            for (Block sign : Blocks.signsOn(part)) {
                Lock lock = bySign.get(BlockKey.of(sign));
                if (lock != null) return lock;
            }
        }
        return null;
    }

    // Cheap first check: no lock in the chunks around this block means no world access at all.
    private boolean near(Block block) {
        Map<Long, Set<BlockKey>> chunks = byChunk.get(block.getWorld().getName());
        if (chunks == null || chunks.isEmpty()) return false;
        int x = block.getX(), z = block.getZ();
        for (int cx = (x - 2) >> 4; cx <= (x + 2) >> 4; cx++) {
            for (int cz = (z - 2) >> 4; cz <= (z + 2) >> 4; cz++) {
                if (chunks.containsKey(BlockKey.chunk(cx, cz))) return true;
            }
        }
        return false;
    }

    public List<Lock> inChunk(String world, int chunkX, int chunkZ) {
        Map<Long, Set<BlockKey>> chunks = byChunk.get(world);
        Set<BlockKey> keys = chunks == null ? null : chunks.get(BlockKey.chunk(chunkX, chunkZ));
        List<Lock> found = new ArrayList<>();
        if (keys == null) return found;
        for (BlockKey key : keys) {
            Lock lock = bySign.get(key);
            if (lock != null) found.add(lock);
        }
        return found;
    }

    public int owned(UUID owner) {
        int count = 0;
        for (Lock lock : bySign.values()) if (lock.isOwner(owner)) count++;
        return count;
    }

    // Access

    public boolean canUse(Player player, Lock lock, Block at) {
        if (player.hasPermission("lockchest.bypass")) return true;
        if (!lock.canUse(player.getUniqueId())) return false;
        return plugin.hooks().ownerValid(lock.owner(), at.getLocation());
    }

    public boolean canManage(Player player, Lock lock, Block at) {
        return lock.isOwner(player.getUniqueId()) || player.hasPermission("lockchest.admin") || plugin.hooks().townManager(player, at.getLocation());
    }

    // Changes

    public void add(Lock lock) {
        index(lock);
        storage.save(lock);
    }

    public void save(Lock lock) {
        storage.save(lock);
    }

    public void remove(Lock lock) {
        if (unindex(lock.sign())) storage.delete(List.of(lock.sign()));
    }

    public List<Lock> removeIf(Predicate<Lock> test) {
        List<Lock> removed = new ArrayList<>();
        for (Lock lock : bySign.values()) {
            if (test.test(lock) && unindex(lock.sign())) removed.add(lock);
        }
        List<BlockKey> keys = new ArrayList<>(removed.size());
        for (Lock lock : removed) keys.add(lock.sign());
        storage.delete(keys);
        return removed;
    }

    private void index(Lock lock) {
        bySign.put(lock.sign(), lock);
        byChunk.computeIfAbsent(lock.sign().world(), w -> new ConcurrentHashMap<>())
                .computeIfAbsent(lock.sign().chunk(), c -> ConcurrentHashMap.newKeySet()).add(lock.sign());
    }

    private boolean unindex(BlockKey key) {
        if (bySign.remove(key) == null) return false;
        Map<Long, Set<BlockKey>> chunks = byChunk.get(key.world());
        if (chunks != null) {
            chunks.computeIfPresent(key.chunk(), (c, keys) -> {
                keys.remove(key);
                return keys.isEmpty() ? null : keys;
            });
        }
        return true;
    }

    // Players

    public void seen(Player player) {
        UUID id = player.getUniqueId();
        String name = player.getName();
        Storage.Seen old = players.get(id);
        remember(id, new Storage.Seen(name, System.currentTimeMillis()));
        storage.seen(id, name, System.currentTimeMillis());
        if (old != null && !old.name().equals(name)) {
            plugin.tasks().async(() -> {
                for (Lock lock : bySign.values()) {
                    if (lock.isOwner(id)) {
                        lock.ownerName(name);
                        storage.save(lock);
                    }
                }
            });
        }
    }

    public void remember(UUID id, Storage.Seen seen) {
        Storage.Seen old = players.put(id, seen);
        if (old != null) names.remove(old.name().toLowerCase(Locale.ROOT), id);
        names.put(seen.name().toLowerCase(Locale.ROOT), id);
    }

    public UUID uuidOf(String name) {
        Player online = plugin.getServer().getPlayerExact(name);
        return online != null ? online.getUniqueId() : names.get(name.toLowerCase(Locale.ROOT));
    }

    public String nameOf(UUID id) {
        Storage.Seen seen = players.get(id);
        return seen != null ? seen.name() : id.toString().substring(0, 8);
    }

    public long lastSeen(UUID id, long fallback) {
        Storage.Seen seen = players.get(id);
        return seen != null ? seen.lastSeen() : fallback;
    }

    public Collection<String> knownNames() {
        List<String> list = new ArrayList<>();
        for (Storage.Seen seen : players.values()) list.add(seen.name());
        return list;
    }

    // Sign

    public void render(Block block, Lock lock) {
        BlockState state = block.getState();
        if (!(state instanceof Sign sign)) return;
        List<String> lines = plugin.getConfig().getStringList("sign.lines");
        List<UUID> members = lock.members();
        String first = members.isEmpty() ? "" : nameOf(members.get(0));
        String second = members.size() > 2 ? "+" + (members.size() - 1) : members.size() == 2 ? nameOf(members.get(1)) : "";
        SignSide front = sign.getSide(Side.FRONT);
        for (int i = 0; i < 4; i++) {
            String line = i < lines.size() ? lines.get(i) : "";
            line = line.replace("{owner}", lock.ownerName()).replace("{member1}", first).replace("{member2}", second);
            front.setLine(i, ChatColor.translateAlternateColorCodes('&', line));
        }
        SignSide back = sign.getSide(Side.BACK);
        for (int i = 0; i < 4; i++) back.setLine(i, "");
        sign.getPersistentDataContainer().set(mark, PersistentDataType.BYTE, (byte) 1);
        try {
            sign.setWaxed(true);
        } catch (NoSuchMethodError ignored) {
            // 1.20.0 has no wax; SignChangeEvent is blocked instead.
        }
        sign.update(true, false);
    }

    public boolean marked(Block block) {
        if (!Blocks.isSign(block.getType())) return false;
        return block.getState() instanceof Sign sign && sign.getPersistentDataContainer().has(mark, PersistentDataType.BYTE);
    }

    // Used only when storage is down: a marked sign keeps the block shut.
    public boolean markedOn(Block block) {
        for (Block part : Blocks.parts(block)) {
            for (Block sign : Blocks.signsOn(part)) if (marked(sign)) return true;
        }
        return false;
    }

    public void removeSign(Lock lock) {
        BlockKey key = lock.sign();
        org.bukkit.Location at = key.location();
        if (at == null || !at.getWorld().isChunkLoaded(key.x() >> 4, key.z() >> 4)) return;
        plugin.tasks().region(at, () -> {
            Block block = key.loadedBlock();
            if (block != null && Blocks.isSign(block.getType())) block.setType(Material.AIR, false);
        }, 1);
    }
}
