package me.besser.tapi.listeners;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import me.besser.tapi.database.InsertMethods;
import me.besser.tapi.database.OPACPartySnapshot;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import xaero.pac.common.server.api.OpenPACServerAPI;
import xaero.pac.common.server.claims.player.api.IServerPlayerClaimInfoAPI;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class OPACTracker {

    private static final int SYNC_INTERVAL = 20 * 60 * 5;
    private static int tickCounter = 0;

    public static void onServerTick(ServerTickEvent.Post event) {
        if (++tickCounter < SYNC_INTERVAL) {
        // testing    return;
        }

        tickCounter = 0;
        sync(event.getServer());
    }

    private static void sync(MinecraftServer server) {
        OpenPACServerAPI api = OpenPACServerAPI.get(server);

        var partyManager = api.getPartyManager();
        var claimsManager = api.getServerClaimsManager();

        long now = Instant.now().getEpochSecond();

        List<OPACPartySnapshot> snapshots = new ArrayList<>();

        partyManager.getAllStream().forEach(party -> {
            UUID partyUuid = party.getId();
            UUID ownerUuid = party.getOwner().getUUID();

            // Members
            JsonArray members = new JsonArray();

            party.getMemberInfoStream().forEach(member ->
                    members.add(member.getUUID().toString())
            );

            // Allies
            JsonArray allies = new JsonArray();

            party.getAllyPartiesStream().forEach(ally ->
                    allies.add(ally.getPartyId().toString())
            );

            // Default values if the owner has no claim info yet.
            int claimCount = 0;
            String color = null;

            JsonArray anchors = new JsonArray();

            // Only retrieve claim info if it already exists.
            // This avoids creating empty claim-info entries unnecessarily.
            if (claimsManager.hasPlayerInfo(ownerUuid)) {
                IServerPlayerClaimInfoAPI ownerClaims =
                        claimsManager.getPlayerInfo(ownerUuid);

                claimCount = ownerClaims.getClaimCount();

                color = String.format(
                        Locale.ROOT,
                        "%06X",
                        ownerClaims.getClaimsColor() & 0xFFFFFF
                );

                // Collect all anchor positions.
                ownerClaims.getStream().forEach(dimensionEntry -> {
                    for (ChunkPos pos : dimensionEntry.getValue().getAnchors()) {
                        JsonObject anchor = new JsonObject();

                        anchor.addProperty("x", pos.getMiddleBlockX());
                        anchor.addProperty("z", pos.getMiddleBlockZ());

                        anchors.add(anchor);
                    }
                });
            }

            snapshots.add(new OPACPartySnapshot(
                    partyUuid,
                    party.getEffectiveName(),
                    ownerUuid,
                    members.toString(),
                    party.getMemberCount(),
                    now,
                    null, // OPAC last activity timestamp not yet accessible through its public API.
                    claimCount,
                    allies.toString(),
                    color,
                    anchors.toString()
            ));
        });

        InsertMethods.syncOpacParties(snapshots);
    }
}