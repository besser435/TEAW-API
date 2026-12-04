//package me.besser.tapi.listeners;
//
//import me.besser.tapi.database.InsertMethods;
//import me.besser.tapi.TAPI;
//import net.minecraft.server.MinecraftServer;
//import net.neoforged.neoforge.event.tick.ServerTickEvent;
//import xaero.pac.common.server.api.OpenPACServerAPI;
//
//import java.util.HashSet;
//import java.util.Set;
//import java.util.UUID;
//
//public class OPACPartyCleanup {
//
//    private static final int CLEANUP_INTERVAL = 20 * 60 * 20; // 20 mins
//    private static int tickCounter = 0;
//
//    public static void onServerTick(ServerTickEvent.Post event) {
//        if (++tickCounter < CLEANUP_INTERVAL) {
//            return;
//        }
//
//        tickCounter = 0;
//        cleanup(event.getServer());
//    }
//
//    private static void cleanup(MinecraftServer server) {
//        var partyManager = OpenPACServerAPI.get(server).getPartyManager();
//
//        Set<UUID> activePartyIds = new HashSet<>();
//
//        partyManager.getAllStream().forEach(party ->
//                activePartyIds.add(party.getId())
//        );
//
//        // Avoid deleting records if OPAC unexpectedly returns no parties.
//        if (activePartyIds.isEmpty()) {
//            TAPI.LOGGER.warn("Skipping OPAC party cleanup: no parties were found.");
//            return;
//        }
//
//        InsertMethods.cleanupMissingOpacParties(activePartyIds);
//    }
//}