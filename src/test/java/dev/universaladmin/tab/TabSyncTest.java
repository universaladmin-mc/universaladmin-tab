package dev.universaladmin.tab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;

class TabSyncTest {

    private static final TabSync.Settings SETTINGS = new TabSync.Settings("default", " &7[V]", " &c[Staff]", true);

    private final UUID admin = UUID.randomUUID();
    private final FakeDisplay display = new FakeDisplay();
    private final FakeStatus status = new FakeStatus();
    private final List<String> log = new ArrayList<>();
    private final TabSync sync = new TabSync(display, logger());

    @Test
    void aNickGetsTheNickGroupAndTheNickAsName() {
        display.configuredName = "&b%player%";
        status.nicks.put(admin, "Notch");

        sync.refresh(List.of(admin), status, SETTINGS);

        assertEquals("default", display.group.get(admin));
        assertEquals("&bNotch", display.name.get(admin));
        assertEquals("Notch", display.profileName.get(admin));

        status.nicks.remove(admin);
        sync.refresh(List.of(admin), status, SETTINGS);

        assertNull(display.group.get(admin));
        assertNull(display.name.get(admin));
        assertEquals("Admin", display.profileName.get(admin));
    }

    /** TAB makes the name of the scoreboard team, and with it the place in the list, of its placeholder. */
    @Test
    void theTeamNameFollowsTheNickAndIsTabsOwnAgainAfterwards() {
        assertEquals("6AdminA", display.teamName(admin));
        status.nicks.put(admin, "Notch");

        sync.refresh(List.of(admin), status, SETTINGS);
        assertEquals("6NotchA", display.teamName(admin));

        status.nicks.put(admin, "Jeb");
        sync.refresh(List.of(admin), status, SETTINGS);
        assertEquals("6JebA", display.teamName(admin));

        display.calls.clear();
        sync.refresh(List.of(admin), status, SETTINGS);
        assertEquals(List.of(), display.calls, "nothing changed, nothing sent");

        status.nicks.remove(admin);
        sync.refresh(List.of(admin), status, SETTINGS);
        assertEquals("6AdminA", display.teamName(admin));
        assertNull(display.placeholder.get(admin), "TAB's own value, not a copy of it");
    }

    /** Otherwise the real name would go into one more team name, the one of the nick group. */
    @Test
    void theNameChangesBeforeTheGroup() {
        status.nicks.put(admin, "Notch");

        sync.refresh(List.of(admin), status, SETTINGS);

        assertEquals(List.of("placeholder", "group", "name"), display.calls);
    }

    @Test
    void someoneWhoJoinedNickedIsListedUnderTheirOwnNameAfterwards() {
        display.knownName = "Notch";
        display.configuredName = "&b%player%";

        sync.refresh(List.of(admin), status, SETTINGS);

        assertEquals("&bAdmin", display.name.get(admin));
        assertEquals("6AdminA", display.teamName(admin));
        assertNull(display.group.get(admin));
    }

    /** Without a customtabname in groups.yml, TAB takes the name it knows, not its placeholder. */
    @Test
    void aGroupWithoutAConfiguredNameShowsTheNickAsWell() {
        display.configuredName = display.knownName;
        status.nicks.put(admin, "Notch");

        sync.refresh(List.of(admin), status, SETTINGS);
        assertEquals("Notch", display.name.get(admin));

        status.nicks.remove(admin);
        sync.refresh(List.of(admin), status, SETTINGS);
        assertNull(display.name.get(admin));
    }

    @Test
    void aNameWithoutThePlayerPlaceholderIsLeftAlone() {
        display.configuredName = "%essentials_nickname%";
        status.nicks.put(admin, "Notch");

        sync.refresh(List.of(admin), status, SETTINGS);

        assertEquals(List.of("placeholder", "group"), display.calls);
        assertEquals("default", display.group.get(admin));
    }

    @Test
    void markersFollowVanishAndStaffModeAndOnlyChangesAreSent() {
        status.vanished.add(admin);

        sync.refresh(List.of(admin), status, SETTINGS);
        assertEquals("&f [Owner] &7[V]", display.suffix.get(admin));
        assertEquals(" &7[V]", display.tagSuffix.get(admin));

        status.staffMode.add(admin);
        sync.refresh(List.of(admin), status, SETTINGS);
        assertEquals("&f [Owner] &7[V] &c[Staff]", display.suffix.get(admin));

        display.calls.clear();
        sync.refresh(List.of(admin), status, SETTINGS);
        assertEquals(List.of(), display.calls, "nothing changed, nothing sent");

        status.vanished.clear();
        status.staffMode.clear();
        sync.refresh(List.of(admin), status, SETTINGS);
        assertNull(display.suffix.get(admin));
        assertNull(display.tagSuffix.get(admin));
    }

    @Test
    void aPlayerTabHasNotLoadedYetIsLeftForTheNextRound() {
        display.loaded = false;
        status.nicks.put(admin, "Notch");

        sync.refresh(List.of(admin), status, SETTINGS);

        assertEquals(List.of(), display.calls);
    }

    @Test
    void stoppingGivesBackOnlyWhatWasSet() {
        status.nicks.put(admin, "Notch");
        sync.refresh(List.of(admin), status, SETTINGS);
        display.calls.clear();

        sync.giveBack();

        assertEquals(List.of("placeholder", "group", "name"), display.calls);
        assertNull(display.group.get(admin));
        assertEquals("6AdminA", display.teamName(admin));
    }

    /** A refresh for a player who has just loaded may already wait for the next tick. */
    @Test
    void afterStoppingNothingIsSetAgain() {
        status.nicks.put(admin, "Notch");
        sync.giveBack();

        sync.refresh(List.of(admin), status, SETTINGS);

        assertEquals(List.of(), display.calls);
    }

    @Test
    void afterATabReloadEverythingIsSetAgain() {
        status.nicks.put(admin, "Notch");
        sync.refresh(List.of(admin), status, SETTINGS);
        display.calls.clear();

        sync.forgetAll();
        sync.refresh(List.of(admin), status, SETTINGS);

        assertEquals(List.of("placeholder", "group", "name"), display.calls);
    }

    /** TAB reports a reload from its own thread, possibly while the values of a player are being set. */
    @Test
    void aReloadInTheMiddleOfARefreshIsNotMissed() {
        status.nicks.put(admin, "Notch");
        display.onGroup = sync::forgetAll;
        sync.refresh(List.of(admin), status, SETTINGS);
        display.onGroup = () -> { };
        display.calls.clear();

        sync.refresh(List.of(admin), status, SETTINGS);

        assertEquals(List.of("placeholder", "group", "name"), display.calls);
    }

    @Test
    void oneProblemDoesNotKeepTheOthersWaiting() {
        UUID other = UUID.randomUUID();
        display.broken.add(admin);
        status.vanished.add(admin);
        status.vanished.add(other);

        sync.refresh(List.of(admin, other), status, SETTINGS);

        assertEquals("&f [Owner] &7[V]", display.suffix.get(other));
        assertEquals(List.of(), log, "TAB may just be reloading");

        for (int i = 0; i < 50; i++) {
            sync.refresh(List.of(admin, other), status, SETTINGS);
        }
        assertEquals(1, log.size(), "said once");

        display.broken.clear();
        sync.refresh(List.of(admin, other), status, SETTINGS);
        assertEquals("&f [Owner] &7[V]", display.suffix.get(admin));
    }

    @Test
    void whatWasSetBeforeAProblemIsStillGivenBack() {
        status.nicks.put(admin, "Notch");
        status.vanished.add(admin);
        display.broken.add(admin); // fails at the suffix, after the group and the name
        sync.refresh(List.of(admin), status, SETTINGS);
        display.calls.clear();

        sync.giveBack();

        assertEquals(List.of("placeholder", "group", "name"), display.calls);
        assertNull(display.group.get(admin));
    }

    private Logger logger() {
        Logger logger = Logger.getAnonymousLogger();
        logger.setUseParentHandlers(false);
        logger.addHandler(new Handler() {
            @Override
            public void publish(LogRecord entry) {
                log.add(entry.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        });
        return logger;
    }

    private static final class FakeDisplay implements TabDisplay {

        final Set<UUID> broken = new HashSet<>();
        Runnable onGroup = () -> { };
        boolean loaded = true;
        String knownName = "Admin";
        String configuredName = "%player%";
        final Map<UUID, String> placeholder = new HashMap<>();
        final Map<UUID, String> profileName = new HashMap<>();
        final Map<UUID, String> group = new HashMap<>();
        final Map<UUID, String> name = new HashMap<>();
        final Map<UUID, String> suffix = new HashMap<>();
        final Map<UUID, String> tagSuffix = new HashMap<>();
        final List<String> calls = new ArrayList<>();

        @Override
        public boolean loaded(UUID playerId) {
            return loaded;
        }

        @Override
        public String knownName(UUID playerId) {
            return knownName;
        }

        /** What TAB makes of the sorting types GROUPS and PLACEHOLDER_A_TO_Z:%player% of its default configuration. */
        String teamName(UUID playerId) {
            return "6" + Optional.ofNullable(placeholder.get(playerId)).orElse(knownName) + "A";
        }

        @Override
        public void playerPlaceholder(UUID playerId, String value) {
            calls.add("placeholder");
            placeholder.put(playerId, value);
        }

        @Override
        public void profileName(UUID playerId, String value) {
            profileName.put(playerId, value);
        }

        @Override
        public void group(UUID playerId, String value) {
            calls.add("group");
            group.put(playerId, value);
            onGroup.run();
        }

        @Override
        public String configuredName(UUID playerId) {
            return configuredName;
        }

        @Override
        public void name(UUID playerId, String value) {
            calls.add("name");
            name.put(playerId, value);
        }

        @Override
        public String configuredSuffix(UUID playerId) {
            return "&f [Owner]";
        }

        @Override
        public void suffix(UUID playerId, String value) {
            if (broken.contains(playerId)) {
                throw new IllegalStateException("not loaded");
            }
            calls.add("suffix");
            suffix.put(playerId, value);
        }

        @Override
        public String configuredTagSuffix(UUID playerId) {
            return "";
        }

        @Override
        public void tagSuffix(UUID playerId, String value) {
            calls.add("tagSuffix");
            tagSuffix.put(playerId, value);
        }
    }

    private static final class FakeStatus implements TabSync.Status {

        final Map<UUID, String> nicks = new HashMap<>();
        final Set<UUID> vanished = new HashSet<>();
        final Set<UUID> staffMode = new HashSet<>();

        @Override
        public String shownName(UUID playerId) {
            return nicks.getOrDefault(playerId, "Admin");
        }

        @Override
        public Optional<String> nick(UUID playerId) {
            return Optional.ofNullable(nicks.get(playerId));
        }

        @Override
        public boolean vanished(UUID playerId) {
            return vanished.contains(playerId);
        }

        @Override
        public boolean staffMode(UUID playerId) {
            return staffMode.contains(playerId);
        }
    }
}
