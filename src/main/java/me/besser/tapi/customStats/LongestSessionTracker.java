package me.besser.tapi.customStats;

import me.besser.tapi.database.InsertMethods;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;


// TODO: this should be a real stat added with TEAW-Utils, not a fake one added to the database after the fact.
// Players could see it in game too then.

public class LongestSessionTracker {
    private static final Map<UUID, Long> SESSION_STARTS = new HashMap<>();

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SESSION_STARTS.putIfAbsent(player.getUUID(), System.nanoTime());
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            finishSession(player.getUUID());
        }
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            finishSession(player.getUUID());
        }
    }

    private static void finishSession(UUID playerUuid) {
        Long startTime = SESSION_STARTS.remove(playerUuid);

        if (startTime == null) {
            return;
        }

        long durationSeconds = TimeUnit.NANOSECONDS.toSeconds(
                System.nanoTime() - startTime
        );

        if (durationSeconds > 0) {
            InsertMethods.updateLongestSession(playerUuid, durationSeconds);
        }
    }
}
