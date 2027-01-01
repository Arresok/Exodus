package com.exodus.sigame;

import de.maxhenkel.voicechat.api.Group;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatServerApi;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class VoiceChatBridge {
    private static final String STUDIO_GROUP_NAME = "Exodus SIGame";
    private static volatile Object serverApiRef = null;
    private static volatile UUID studioGroupId = null;
    private static final Set<UUID> LAST_GROUP_MEMBERS = ConcurrentHashMap.newKeySet();

    private VoiceChatBridge() {}

    public static void setServerApi(Object api) {
        serverApiRef = api;
        studioGroupId = null;
        LAST_GROUP_MEMBERS.clear();
    }

    public static boolean isAvailable() {
        return serverApiRef != null;
    }

    public static void syncStudioGroup(boolean enabled, Collection<UUID> memberUuids) {
        Object raw = serverApiRef;
        if (raw == null) return;
        try {
            VoiceChatImpl.sync(raw, enabled, memberUuids);
        } catch (Throwable ignored) {
        }
    }

    /**
     * Isolated inner class so VoiceChatBridge itself never references optional
     * Simple Voice Chat API classes unless serverApiRef has been populated.
     */
    private static final class VoiceChatImpl {
        private static void sync(Object raw, boolean enabled, Collection<UUID> memberUuids) {
            if (!(raw instanceof VoicechatServerApi api)) return;

            Set<UUID> desired = memberUuids == null ? Set.of() : new HashSet<>(memberUuids);
            if (!enabled) {
                UUID gid = studioGroupId;
                if (gid != null) {
                    Set<UUID> toRemove = new HashSet<>(LAST_GROUP_MEMBERS);
                    toRemove.addAll(desired);
                    for (UUID u : toRemove) {
                        VoicechatConnection conn = api.getConnectionOf(u);
                        if (conn != null && conn.getGroup() != null && gid.equals(conn.getGroup().getId())) {
                            conn.setGroup(null);
                        }
                    }
                    api.removeGroup(gid);
                    studioGroupId = null;
                }
                LAST_GROUP_MEMBERS.clear();
                return;
            }

            Group group = studioGroupId != null ? api.getGroup(studioGroupId) : null;
            if (group == null) {
                // OPEN group so spectators standing near the studio hear the host & contestants!
                group = api.groupBuilder()
                        .setPersistent(true)
                        .setHidden(false)
                        .setName(STUDIO_GROUP_NAME)
                        .setType(Group.Type.OPEN)
                        .build();
                studioGroupId = group.getId();
            }

            UUID gid = group.getId();
            for (UUID oldMember : LAST_GROUP_MEMBERS) {
                if (!desired.contains(oldMember)) {
                    VoicechatConnection conn = api.getConnectionOf(oldMember);
                    if (conn != null && conn.getGroup() != null && gid.equals(conn.getGroup().getId())) {
                        conn.setGroup(null);
                    }
                }
            }

            for (UUID u : desired) {
                VoicechatConnection conn = api.getConnectionOf(u);
                if (conn != null && conn.isConnected()) {
                    conn.setGroup(group);
                }
            }
            LAST_GROUP_MEMBERS.clear();
            LAST_GROUP_MEMBERS.addAll(desired);
        }
    }
}
