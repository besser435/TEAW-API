package me.besser.tapi.database;

import java.util.UUID;

public record OPACPartySnapshot(
        UUID uuid,
        String name,
        UUID ownerUuid,
        String membersJson,
        int memberCount,
        long observedAt,
        Long lastActivity,
        int claimCount,
        String alliesJson,
        String color,
        String anchorClaimsJson
) {
}