package dansplugins.democracy.adapters;

import dansplugins.democracy.ports.NameDirectory;
import org.bukkit.Bukkit;

import java.util.UUID;

/** {@link NameDirectory} over Bukkit's offline-player cache. */
public final class BukkitNameDirectory implements NameDirectory {

    @Override
    public String nameOf(UUID playerUUID) {
        return Bukkit.getOfflinePlayer(playerUUID).getName();
    }
}
