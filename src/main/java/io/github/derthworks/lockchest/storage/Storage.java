package io.github.derthworks.lockchest.storage;

import io.github.derthworks.lockchest.BlockKey;
import io.github.derthworks.lockchest.Lock;
import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;

// SQLite or MySQL through plain JDBC. The server ships both drivers. All writes run in order on one thread.
public final class Storage {
    public record Seen(String name, long lastSeen) {}

    private final Logger log;
    private final String type;
    private final String url;
    private final String user;
    private final String password;
    private final ExecutorService writer = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "LockChest-Storage");
        thread.setDaemon(true);
        return thread;
    });
    private Connection connection;

    public Storage(File folder, ConfigurationSection config, Logger log) {
        this.log = log;
        this.type = "mysql".equalsIgnoreCase(config.getString("type", "sqlite")) ? "mysql" : "sqlite";
        if (type.equals("mysql")) {
            String options = config.getString("mysql.options", "");
            url = "jdbc:mysql://" + config.getString("mysql.host", "localhost") + ":" + config.getInt("mysql.port", 3306)
                    + "/" + config.getString("mysql.database", "lockchest") + (options.isEmpty() ? "" : "?" + options);
            user = config.getString("mysql.username", "root");
            password = config.getString("mysql.password", "");
        } else {
            url = "jdbc:sqlite:" + new File(folder, "locks.db").getAbsolutePath();
            user = null;
            password = null;
        }
    }

    public String type() {
        return type;
    }

    public void open() throws SQLException {
        loadDriver();
        try (Statement st = connection().createStatement()) {
            if (type.equals("sqlite")) {
                st.execute("PRAGMA journal_mode=WAL");
                st.execute("PRAGMA synchronous=NORMAL");
            }
            st.executeUpdate("CREATE TABLE IF NOT EXISTS lockchest_locks ("
                    + "world VARCHAR(64) NOT NULL, x INT NOT NULL, y INT NOT NULL, z INT NOT NULL, "
                    + "owner CHAR(36) NOT NULL, owner_name VARCHAR(16) NOT NULL, members TEXT, "
                    + "paid INT NOT NULL, created BIGINT NOT NULL, PRIMARY KEY (world, x, y, z))");
            st.executeUpdate("CREATE TABLE IF NOT EXISTS lockchest_players ("
                    + "uuid CHAR(36) NOT NULL PRIMARY KEY, name VARCHAR(16) NOT NULL, last_seen BIGINT NOT NULL)");
        }
    }

    private void loadDriver() {
        String[] drivers = type.equals("mysql") ? new String[] {"com.mysql.cj.jdbc.Driver", "com.mysql.jdbc.Driver"} : new String[] {"org.sqlite.JDBC"};
        for (String driver : drivers) {
            try {
                Class.forName(driver);
                return;
            } catch (ClassNotFoundException ignored) {
            }
        }
    }

    private Connection connection() throws SQLException {
        if (connection == null || !connection.isValid(3)) {
            if (connection != null) {
                try {
                    connection.close();
                } catch (SQLException ignored) {
                }
            }
            connection = user == null ? DriverManager.getConnection(url) : DriverManager.getConnection(url, user, password);
        }
        return connection;
    }

    // Startup only, before any write is queued.
    public List<Lock> loadLocks() throws SQLException {
        List<Lock> locks = new ArrayList<>();
        try (Statement st = connection().createStatement();
             ResultSet rs = st.executeQuery("SELECT world, x, y, z, owner, owner_name, members, paid, created FROM lockchest_locks")) {
            while (rs.next()) {
                try {
                    Lock lock = new Lock(new BlockKey(rs.getString(1), rs.getInt(2), rs.getInt(3), rs.getInt(4)),
                            UUID.fromString(rs.getString(5)), rs.getString(6), rs.getInt(8) == 1, rs.getLong(9));
                    for (UUID member : Lock.decode(rs.getString(7))) lock.addMember(member);
                    locks.add(lock);
                } catch (IllegalArgumentException e) {
                    log.warning("Skipped a broken lock row at " + rs.getString(1) + " " + rs.getInt(2) + "," + rs.getInt(3) + "," + rs.getInt(4));
                }
            }
        }
        return locks;
    }

    public Map<UUID, Seen> loadPlayers() throws SQLException {
        Map<UUID, Seen> players = new HashMap<>();
        try (Statement st = connection().createStatement();
             ResultSet rs = st.executeQuery("SELECT uuid, name, last_seen FROM lockchest_players")) {
            while (rs.next()) {
                try {
                    players.put(UUID.fromString(rs.getString(1)), new Seen(rs.getString(2), rs.getLong(3)));
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        return players;
    }

    public void save(Lock lock) {
        BlockKey k = lock.sign();
        String owner = lock.owner().toString(), name = lock.ownerName(), members = lock.encodeMembers();
        int paid = lock.paid() ? 1 : 0;
        long created = lock.created();
        write("save lock at " + k, c -> {
            try (PreparedStatement ps = c.prepareStatement("REPLACE INTO lockchest_locks (world, x, y, z, owner, owner_name, members, paid, created) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                ps.setString(1, k.world());
                ps.setInt(2, k.x());
                ps.setInt(3, k.y());
                ps.setInt(4, k.z());
                ps.setString(5, owner);
                ps.setString(6, name);
                ps.setString(7, members);
                ps.setInt(8, paid);
                ps.setLong(9, created);
                ps.executeUpdate();
            }
        });
    }

    public void delete(Collection<BlockKey> keys) {
        if (keys.isEmpty()) return;
        List<BlockKey> copy = new ArrayList<>(keys);
        write("delete " + copy.size() + " locks", c -> {
            boolean auto = c.getAutoCommit();
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM lockchest_locks WHERE world = ? AND x = ? AND y = ? AND z = ?")) {
                for (BlockKey k : copy) {
                    ps.setString(1, k.world());
                    ps.setInt(2, k.x());
                    ps.setInt(3, k.y());
                    ps.setInt(4, k.z());
                    ps.addBatch();
                }
                ps.executeBatch();
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(auto);
            }
        });
    }

    public void seen(UUID id, String name, long time) {
        write("save player " + name, c -> {
            try (PreparedStatement ps = c.prepareStatement("REPLACE INTO lockchest_players (uuid, name, last_seen) VALUES (?, ?, ?)")) {
                ps.setString(1, id.toString());
                ps.setString(2, name);
                ps.setLong(3, time);
                ps.executeUpdate();
            }
        });
    }

    // Waits for queued writes so nothing is lost on shutdown.
    public void close() {
        writer.shutdown();
        try {
            if (!writer.awaitTermination(20, TimeUnit.SECONDS)) log.severe("Storage did not finish writing in 20 seconds, some changes may be lost.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        try {
            if (connection != null) connection.close();
        } catch (SQLException ignored) {
        }
    }

    private interface Work {
        void run(Connection c) throws SQLException;
    }

    private void write(String what, Work work) {
        writer.execute(() -> {
            try {
                work.run(connection());
            } catch (SQLException first) {
                try {
                    connection = null;
                    work.run(connection());
                } catch (SQLException e) {
                    log.log(Level.SEVERE, "Could not " + what + ": " + e.getMessage(), e);
                }
            }
        });
    }
}
