package me.besser.tapi.listeners;

import me.besser.tapi.database.InsertMethods;
import me.besser.tapi.TAPI;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import xaero.pac.common.server.api.OpenPACServerAPI;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class OPACPartyCleanup {

    private static final int CLEANUP_INTERVAL = 20 * 60 * 10; // 10 mins
    private static int tickCounter = 0;

    public static void onServerTick(ServerTickEvent.Post event) {
        if (++tickCounter < CLEANUP_INTERVAL) {
            return;
        }

        tickCounter = 0;
        cleanup(event.getServer());
    }

    private static void cleanup(MinecraftServer server) {
        var partyManager = OpenPACServerAPI.get(server).getPartyManager();

        Set<UUID> activePartyIds = new HashSet<>();

        partyManager.getAllStream().forEach(party ->
                activePartyIds.add(party.getId())
        );

        // Avoid deleting records if OPAC unexpectedly returns no parties
        if (activePartyIds.isEmpty()) {
            // If there was only one party, and it was deleted, then it will remain in the DB. Only an issue for dev server
            // This assumes there is at least a few parties.
            TAPI.LOGGER.warn("Skipping OPAC party DB cleanup: no parties were found");
            return;
        }

        InsertMethods.cleanupMissingOpacParties(activePartyIds);
    }
}