package me.besser.tapi.database;

import com.google.gson.JsonObject;
import me.besser.tapi.TAPI;
import me.besser.tapi.listeners.ChatTracker;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.sql.ResultSet;
import java.util.HashSet;
import java.util.Set;

public class InsertMethods {
    private static final ExecutorService DB_THREAD_POOL = Executors.newSingleThreadExecutor();

    @FunctionalInterface
    private interface DatabaseTask {
        void execute() throws SQLException;
    }

    private static void executeAsync(String operationName, DatabaseTask task) {
        DB_THREAD_POOL.execute(() -> {
            long startTime = Instant.now().toEpochMilli();

            try {
                task.execute();
            } catch (SQLException e) {
                TAPI.LOGGER.error("Database error on {}: {}", operationName, e);
            } finally {
                long duration = Instant.now().toEpochMilli() - startTime;
                if (duration > 1000) {
                    TAPI.LOGGER.warn("Database operation '{}' took unusually long: {}ms", operationName, duration);
                }
            }
        });
    }


    // Log chat message
    public static void logChat(UUID uuid, String sender, String msg, ChatTracker.Type type) {
        executeAsync("logChat", () -> {
            String sql = "INSERT INTO chat(sender_uuid, sender, message, timestamp, type) VALUES(?,?,?,?,?)";

            try (Connection conn = DatabaseManager.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(sql)) {

                stmt.setString(1, uuid != null ? uuid.toString() : null);
                stmt.setString(2, sender);
                stmt.setString(3, msg);
                stmt.setLong(4, Instant.now().getEpochSecond());
                stmt.setString(5, type.toString().toLowerCase());
                stmt.executeUpdate();
            }
        });
    }

    // Init/create player
    public static void initPlayer(UUID uuid, String name) {
        executeAsync("initPlayer", () -> {
            long now = Instant.now().getEpochSecond();
            String sql = "INSERT INTO players (uuid, name, last_online, first_joined_date) VALUES (?, ?, ?, ?) " +
                    "ON CONFLICT(uuid) DO UPDATE SET name = excluded.name, last_online = excluded.last_online;";

            try (Connection conn = DatabaseManager.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, uuid.toString());
                stmt.setString(2, name);
                stmt.setLong(3, now);
                stmt.setLong(4, now); // Only used if row is new
                stmt.executeUpdate();
            }
        });
    }

    // Update player
    public static void updatePlayerSession(UUID uuid, long onlineSec, long afkSec) {
        executeAsync("updatePlayerSession", () -> {
            String sql = "UPDATE players SET online_duration = ?, afk_duration = ?, last_online = ? WHERE uuid = ?;";

            try (Connection conn = DatabaseManager.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(sql)) {

                stmt.setLong(1, onlineSec);
                stmt.setLong(2, afkSec);
                stmt.setLong(3, Instant.now().getEpochSecond());
                stmt.setString(4, uuid.toString());
                stmt.executeUpdate();
            }
        });
    }

    // Reset online status for all players. Sometimes the playerLoggedOutEvent isn't reliable on restart or crashes.
    public static void resetOnlinePlayers() {
        executeAsync("resetOnlinePlayers", () -> {
            String sql = "UPDATE players SET online_duration = 0, afk_duration = 0;";

            try (Connection conn = DatabaseManager.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.executeUpdate();
            }
        });
    }

    // Log kill
    public static void logKill(UUID kUuid, String kName, UUID vUuid, String vName, String deathMsg, JsonObject weaponJson) {
        executeAsync("logKill", () -> {
            String sql = "INSERT INTO kills(killer_uuid, killer_name, victim_uuid, victim_name, death_message, weapon_json, timestamp) VALUES(?,?,?,?,?,?,?)";

            try (Connection conn = DatabaseManager.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(sql)) {

                stmt.setString(1, kUuid.toString());
                stmt.setString(2, kName);
                stmt.setString(3, vUuid.toString());
                stmt.setString(4, vName);
                stmt.setString(5, deathMsg);
                stmt.setString(6, weaponJson.toString());
                stmt.setLong(7, Instant.now().getEpochSecond());
                stmt.executeUpdate();
            }
        });
    }

    // Log player stats
    public static void batchUpdateStats(UUID uuid, Map<String, Map<String, Integer>> statsMap) {
        executeAsync("batchUpdateStats", () -> {
            String sql = "INSERT INTO player_statistics (player_uuid, category, stat_key, stat_value) VALUES (?, ?, ?, ?) " +
                    "ON CONFLICT(player_uuid, category, stat_key) DO UPDATE SET stat_value = excluded.stat_value;";

            try (Connection conn = DatabaseManager.getConnection()) {
                conn.setAutoCommit(false); // Start batch transaction
                try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                    String uuidStr = uuid.toString();

                    for (Map.Entry<String, Map<String, Integer>> categoryEntry : statsMap.entrySet()) {
                        String category = categoryEntry.getKey();
                        for (Map.Entry<String, Integer> statEntry : categoryEntry.getValue().entrySet()) {
                            stmt.setString(1, uuidStr);
                            stmt.setString(2, category);
                            stmt.setString(3, statEntry.getKey());
                            stmt.setInt(4, statEntry.getValue());
                            stmt.addBatch();
                        }
                    }
                    stmt.executeBatch();
                    conn.commit(); // End batch transaction
                } catch (SQLException e) {
                    conn.rollback();
                    throw e;    // Rethrow to be caught and logged by executeAsync
                }
            }
        });
    }

    // Store variable
    public static void upsertVariable(String variable, String value) {
        executeAsync("upsertVariable", () -> {
            String sql = "INSERT INTO variables (variable, value) VALUES (?, ?) " +
                    "ON CONFLICT(variable) DO UPDATE SET value = excluded.value;";

            try (Connection conn = DatabaseManager.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, variable);
                stmt.setString(2, value);
                stmt.executeUpdate();
            }
        });
    }

    // Create or update OPAC party records
    public static void syncOpacParties(List<OPACPartySnapshot> parties) {
        executeAsync("syncOPACParties", () -> {
            try (Connection conn = DatabaseManager.getConnection()) {
                conn.setAutoCommit(false);

                try {
                    String sql =
                            "INSERT INTO opac_parties (" +
                                    "uuid, name, owner_uuid, members_json, " +
                                    "member_count, first_observed, last_activity, " +
                                    "claim_count, allies_json, color, " +
                                    "anchor_claims_json" +
                                    ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) " +
                                    "ON CONFLICT(uuid) DO UPDATE SET " +
                                    "name = excluded.name, " +
                                    "owner_uuid = excluded.owner_uuid, " +
                                    "members_json = excluded.members_json, " +
                                    "member_count = excluded.member_count, " +
                                    "last_activity = COALESCE(excluded.last_activity, opac_parties.last_activity), " +
                                    "claim_count = excluded.claim_count, " +
                                    "allies_json = excluded.allies_json, " +
                                    "color = excluded.color, " +
                                    "anchor_claims_json = excluded.anchor_claims_json;";

                    try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                        for (OPACPartySnapshot party : parties) {
                            stmt.setString(1, party.uuid().toString());
                            stmt.setString(2, party.name());
                            stmt.setString(3, party.ownerUuid().toString());
                            stmt.setString(4, party.membersJson());
                            stmt.setInt(5, party.memberCount());
                            stmt.setLong(6, party.observedAt());

                            if (party.lastActivity() != null) {
                                stmt.setLong(7, party.lastActivity());
                            } else {
                                stmt.setNull(7, Types.BIGINT);
                            }

                            stmt.setInt(8, party.claimCount());
                            stmt.setString(9, party.alliesJson());
                            stmt.setString(10, party.color());
                            stmt.setString(11, party.anchorClaimsJson());

                            stmt.addBatch();
                        }

                        stmt.executeBatch();
                    }
                    conn.commit();

                } catch (SQLException e) {
                    conn.rollback();
                    throw e;
                } finally {
                    conn.setAutoCommit(true);
                }
            }
        });
    }

    // Remove deleted/expired parties
    public static void cleanupMissingOpacParties(Set<UUID> activePartyIds) {
        executeAsync("cleanupMissingOpacParties", () -> {
            Set<String> activeIds = activePartyIds.stream()
                    .map(UUID::toString)
                    .collect(java.util.stream.Collectors.toSet());

            try (Connection conn = DatabaseManager.getConnection()) {
                conn.setAutoCommit(false);

                try {
                    Set<String> storedIds = new HashSet<>();

                    // Read existing party UUIDS
                    try (PreparedStatement stmt = conn.prepareStatement(
                            "SELECT uuid FROM opac_parties"
                    );
                         ResultSet rs = stmt.executeQuery()) {

                        while (rs.next()) {
                            storedIds.add(rs.getString("uuid"));
                        }
                    }

                    storedIds.removeAll(activeIds); // This cuts the list down to parties who no longer exist

                    if (!storedIds.isEmpty()) {
                        try (PreparedStatement stmt = conn.prepareStatement(
                                "DELETE FROM opac_parties WHERE uuid = ?"
                        )) {
                            for (String uuid : storedIds) {
                                stmt.setString(1, uuid);
                                stmt.addBatch();

                                // Not actually true until committed
                                TAPI.LOGGER.info("Removing obsolete OPAC party: {}", uuid);
                            }

                            stmt.executeBatch();
                        }
                    }

                    conn.commit();

                } catch (SQLException e) {
                    conn.rollback();
                    throw e;
                } finally {
                    conn.setAutoCommit(true);
                }
            }
        });
    }

    // Custom Stats: Longest Session
    public static void updateLongestSession(UUID playerUuid, long durationSeconds) {
        if (durationSeconds <= 0) {
            return;
        }

        executeAsync("updateLongestSession", () -> {
            try (Connection conn = DatabaseManager.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(
                         "INSERT INTO player_statistics " +
                                 "(player_uuid, category, stat_key, stat_value) " +
                                 "VALUES (?, 'tapi:custom', 'tapi:longest_session', ?) " +
                                 "ON CONFLICT(player_uuid, category, stat_key) DO UPDATE SET " +
                                 "stat_value = excluded.stat_value " +
                                 "WHERE excluded.stat_value > COALESCE(player_statistics.stat_value, 0);"
                 )) {

                stmt.setString(1, playerUuid.toString());
                stmt.setLong(2, durationSeconds);

                stmt.executeUpdate();
            }
        });
    }

    public static void shutdown() {
        TAPI.LOGGER.info("Shutting down database thread pool...");
        DB_THREAD_POOL.shutdown();
        try {
            // Wait up to 5 seconds
            if (!DB_THREAD_POOL.awaitTermination(5, TimeUnit.SECONDS)) {
                DB_THREAD_POOL.shutdownNow(); // Force close if it takes too long
            }
        } catch (InterruptedException e) {
            DB_THREAD_POOL.shutdownNow();
            Thread.currentThread().interrupt();
        }
        TAPI.LOGGER.info("Database thread pool shut down.");
    }
}
