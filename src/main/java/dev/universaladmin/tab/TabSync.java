package dev.universaladmin.tab;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Brings TAB in line with UniversalAdmin, player by player, on every
 * {@link #refresh}: a nicked player gets the nick group (so their rank's
 * prefix and sorting do not give them away); everyone is listed, and sorted,
 * under the name their profile has now - TAB only knows the one they joined
 * with, which is the nick for a player who joined nicked; vanished players and
 * players in staff mode get a marker after their name. Only what changed
 * is sent to TAB, and only values this class set are ever given back -
 * TAB's own configuration and other plugins' API values stay untouched.
 * Everything but {@link #forgetAll} belongs to the main thread.
 */
final class TabSync {

    /**
     * @param nickGroup         the TAB group of nicked players, empty to keep their own
     * @param vanishMarker      appended for vanished players, empty for none
     * @param staffModeMarker   appended for players in staff mode, empty for none
     * @param markersOnNameTags the markers also go after the name tag, not only in the tab list
     */
    record Settings(String nickGroup, String vanishMarker, String staffModeMarker, boolean markersOnNameTags) {
    }

    /** What UniversalAdmin says about a player right now. */
    interface Status {

        /** The name everyone sees: the nick, or the player's own name. */
        String shownName(UUID playerId);

        Optional<String> nick(UUID playerId);

        boolean vanished(UUID playerId);

        boolean staffMode(UUID playerId);
    }

    /** What this class has set for a player; {@code null} is TAB's own value. */
    private static final class Applied {

        private String placeholder;
        private String group;
        private String name;
        private String suffix;
        private String tagSuffix;
    }

    private static final String PLAYER_PLACEHOLDER = "%player%";

    /** So many rounds in a row must fail before it is worth a line in the log - TAB reloading takes one or two. */
    static final int PATIENCE = 10;

    private final TabDisplay display;
    private final Logger logger;
    private final Map<UUID, Applied> applied = new HashMap<>();
    private volatile boolean tabReloaded;
    private int failedRounds;
    private boolean stopped;

    TabSync(TabDisplay display, Logger logger) {
        this.display = display;
        this.logger = logger;
    }

    void refresh(Collection<UUID> online, Status status, Settings settings) {
        if (stopped) {
            return;
        }
        if (tabReloaded) {
            tabReloaded = false;
            applied.clear();
        }
        RuntimeException problem = null;
        for (UUID playerId : online) {
            try {
                if (display.loaded(playerId)) {
                    refresh(playerId, status, settings);
                }
            } catch (RuntimeException e) {
                // TAB is reloading, or the player is just leaving: the others go on, this one is tried again.
                problem = e;
            }
        }
        failedRounds = problem == null ? 0 : failedRounds + 1;
        if (failedRounds == PATIENCE) {
            logger.log(Level.WARNING, "TAB does not take the changes of UniversalAdminTAB - nicks, vanish and staff mode may not "
                    + "show there until it does. (Said once.)", problem);
        }
    }

    private void refresh(UUID playerId, Status status, Settings settings) {
        // Noted value by value: if TAB fails in between, what was set before can still be given back.
        Applied set = applied.computeIfAbsent(playerId, id -> new Applied());
        Optional<String> nick = status.nick(playerId);
        String shown = status.shownName(playerId);
        String known = display.knownName(playerId);

        // First of all: whatever else changes makes TAB name the player's team again.
        String placeholder = shown.equals(known) ? null : shown;
        if (!Objects.equals(placeholder, set.placeholder)) {
            display.playerPlaceholder(playerId, placeholder);
            set.placeholder = placeholder;
        }
        String group = nick.isPresent() && !settings.nickGroup().isBlank() ? settings.nickGroup() : null;
        if (!Objects.equals(group, set.group)) {
            display.group(playerId, group);
            set.group = group;
        }
        display.profileName(playerId, shown);
        String name = shown.equals(known) ? null : nameFor(playerId, known, shown);
        if (!Objects.equals(name, set.name)) {
            display.name(playerId, name);
            set.name = name;
        }

        String marker = (status.vanished(playerId) ? settings.vanishMarker() : "")
                + (status.staffMode(playerId) ? settings.staffModeMarker() : "");
        String suffix = withMarker(display.configuredSuffix(playerId), marker);
        if (!Objects.equals(suffix, set.suffix)) {
            display.suffix(playerId, suffix);
            set.suffix = suffix;
        }
        String tagSuffix = settings.markersOnNameTags() ? withMarker(display.configuredTagSuffix(playerId), marker) : null;
        if (!Objects.equals(tagSuffix, set.tagSuffix)) {
            display.tagSuffix(playerId, tagSuffix);
            set.tagSuffix = tagSuffix;
        }
    }

    /**
     * The configured tab-list name with {@code shown} for {@code %player%}.
     * Where none is configured, TAB takes the name it knows. A configured
     * name without the placeholder (one of another plugin, say) follows the
     * profile already and is left alone.
     */
    private String nameFor(UUID playerId, String known, String shown) {
        String configured = display.configuredName(playerId);
        if (configured == null || configured.isBlank() || configured.equals(known)) {
            return shown;
        }
        return configured.contains(PLAYER_PLACEHOLDER) ? configured.replace(PLAYER_PLACEHOLDER, shown) : null;
    }

    private static String withMarker(String configured, String marker) {
        if (marker.isEmpty() || configured == null) {
            return null;
        }
        return configured + marker;
    }

    /** The player left - TAB forgets its API values with them. */
    void forget(UUID playerId) {
        applied.remove(playerId);
    }

    /**
     * TAB reloaded and dropped every value set through its API - the next
     * refresh sets them again. TAB says so from its own thread, possibly in
     * the middle of a refresh, so this only leaves a note.
     */
    void forgetAll() {
        tabReloaded = true;
    }

    /** Gives every value this class set back to TAB's configuration - when the extension stops. Nothing is set after that. */
    void giveBack() {
        stopped = true;
        if (!tabReloaded) {
            applied.forEach((playerId, set) -> {
                try {
                    giveBack(playerId, set);
                } catch (RuntimeException e) {
                    // TAB stops as well, and its values with it.
                }
            });
        }
        applied.clear();
    }

    private void giveBack(UUID playerId, Applied set) {
        if (!display.loaded(playerId)) {
            return;
        }
        if (set.placeholder != null) {
            display.playerPlaceholder(playerId, null);
        }
        if (set.group != null) {
            display.group(playerId, null);
        }
        if (set.name != null) {
            display.name(playerId, null);
        }
        if (set.suffix != null) {
            display.suffix(playerId, null);
        }
        if (set.tagSuffix != null) {
            display.tagSuffix(playerId, null);
        }
    }
}
