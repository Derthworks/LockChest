package io.github.derthworks.lockchest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

// One lock, keyed by its sign. "paid" means a real sign was used up, so only then can one come back.
public final class Lock {
    private final BlockKey sign;
    private final boolean paid;
    private final long created;
    private volatile UUID owner;
    private volatile String ownerName;
    private final Set<UUID> members = Collections.synchronizedSet(new LinkedHashSet<>());

    public Lock(BlockKey sign, UUID owner, String ownerName, boolean paid, long created) {
        this.sign = sign;
        this.owner = owner;
        this.ownerName = ownerName;
        this.paid = paid;
        this.created = created;
    }

    public BlockKey sign() { return sign; }
    public UUID owner() { return owner; }
    public String ownerName() { return ownerName; }
    public boolean paid() { return paid; }
    public long created() { return created; }

    public void owner(UUID id, String name) {
        members.remove(id);
        owner = id;
        ownerName = name;
    }

    public void ownerName(String name) {
        ownerName = name;
    }

    public boolean isOwner(UUID id) {
        return owner.equals(id);
    }

    public boolean canUse(UUID id) {
        return owner.equals(id) || members.contains(id);
    }

    public boolean addMember(UUID id) {
        return !owner.equals(id) && members.add(id);
    }

    public boolean removeMember(UUID id) {
        return members.remove(id);
    }

    public List<UUID> members() {
        synchronized (members) {
            return new ArrayList<>(members);
        }
    }

    public String encodeMembers() {
        return encode(members());
    }

    public static String encode(List<UUID> ids) {
        StringBuilder out = new StringBuilder();
        for (UUID id : ids) {
            if (out.length() > 0) out.append(',');
            out.append(id);
        }
        return out.toString();
    }

    public static List<UUID> decode(String text) {
        List<UUID> ids = new ArrayList<>();
        if (text == null || text.isBlank()) return ids;
        for (String part : text.split(",")) {
            try {
                ids.add(UUID.fromString(part.trim()));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return ids;
    }
}
