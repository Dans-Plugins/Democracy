package dansplugins.democracy.ports;

import java.util.UUID;

/**
 * The names players are known by, for showing elections and for {@code /d vote <name>}.
 *
 * <p>Contract: answers from the server's player cache, online or not, without blocking for long.
 * Never throws.
 */
public interface NameDirectory {

    /** The player's last known name, or null when the server has never seen them. */
    String nameOf(UUID playerUUID);
}
