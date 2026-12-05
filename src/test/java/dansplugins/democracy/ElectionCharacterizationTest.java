package dansplugins.democracy;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import dansplugins.democracy.integrators.FactionLookup;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/**
 * Characterization test for the election commands, written before the ports-and-adapters refactor.
 * It plays one scripted session through every command, success and refusal, records every message
 * sent and the three data files (normalized: election ids and timestamps are random), and compares
 * the transcript with {@code characterization/election-transcript.txt}, recorded on the code before
 * the refactor. The refactor may change {@link ElectionHarness}'s wiring; it must not change the
 * golden transcript.
 *
 * <p>Re-record (only for an approved behaviour change) with {@code -Dcharacterization.record=true}.
 */
class ElectionCharacterizationTest {
    private static final String GOLDEN = "src/test/resources/characterization/election-transcript.txt";

    @TempDir
    Path tempDir;

    private final Map<String, Player> players = new LinkedHashMap<>();
    private final Map<UUID, String> namesByUUID = new HashMap<>();
    private final Map<String, String> factionOf = new HashMap<>();
    private final List<String> leaders = new ArrayList<>();
    private final StringBuilder transcript = new StringBuilder();
    private MockedStatic<Bukkit> bukkit;
    private File dataFolder;

    @BeforeEach
    void setUp() {
        dataFolder = tempDir.resolve("Democracy").toFile();
        bukkit = mockStatic(Bukkit.class);
        player("Lead", "Red", true);
        player("Ann", "Red", false);
        player("Bob", "Red", false);
        player("Cy", "Red", false);
        player("Dee", "blue", true);
        player("Eve", "Blue", false);
        player("Nob", null, false);
    }

    @AfterEach
    void tearDown() {
        bukkit.close();
    }

    @Test
    void theScriptedSessionMatchesTheRecordedTranscript() throws IOException {
        FactionLookup lookup = new FactionLookup() {
            @Override
            public String getFactionName(Player player) {
                return factionOf.get(player.getName());
            }

            @Override
            public boolean leadsFaction(Player player) {
                return leaders.contains(player.getName());
            }
        };

        ElectionHarness harness = new ElectionHarness(dataFolder, lookup);
        section("first server run");
        run(harness, "Nob", "start");
        run(harness, "Ann", "start");
        run(harness, "Lead", "info");
        run(harness, "Lead", "cancel");
        run(harness, "Ann", "run");
        run(harness, "Ann", "vote");
        run(harness, "Ann", "vote", "Lead");
        run(harness, "Ann", "dropout");
        run(harness, "Lead", "start");
        run(harness, "Lead", "start");
        run(harness, "Ann", "run");
        run(harness, "Ann", "run");
        run(harness, "Bob", "run");
        run(harness, "Cy", "dropout");
        run(harness, "Cy", "vote");
        run(harness, "Cy", "vote", "Zed");
        run(harness, "Cy", "vote", "Lead");
        run(harness, "Cy", "vote", "aNN");
        run(harness, "Cy", "vote", "Bob");
        run(harness, "Lead", "vote", "Bob");
        run(harness, "Bob", "vote", "Bob");
        run(harness, "Lead", "info");
        run(harness, "Bob", "dropout");
        run(harness, "Bob", "dropout");
        run(harness, "Lead", "vote", "Ann");
        run(harness, "Ann", "info");
        run(harness, "Bob", "run");
        run(harness, "Ann", "vote", "Bob");
        run(harness, "Cy", "info");
        run(harness, "Dee", "start");
        run(harness, "Eve", "run");
        run(harness, "Dee", "vote", "Eve");
        run(harness, "Eve", "info");
        run(harness, "Nob", "run");
        run(harness, "Nob", "vote", "Ann");
        run(harness, "Nob", "info");
        run(harness, "Nob", "dropout");
        run(harness, "Nob", "cancel");
        run(harness, "Ann", "cancel");
        console(harness, "start");
        console(harness, "info");
        files();

        section("after a restart");
        ElectionHarness restarted = new ElectionHarness(dataFolder, lookup);
        run(restarted, "Lead", "info");
        run(restarted, "Dee", "info");
        run(restarted, "Lead", "cancel");
        run(restarted, "Lead", "cancel");
        run(restarted, "Lead", "info");
        run(restarted, "Ann", "run");
        run(restarted, "Lead", "start");
        run(restarted, "Ann", "run");
        run(restarted, "Cy", "vote", "Ann");
        run(restarted, "Lead", "info");
        restarted.shutdown();
        files();

        String actual = transcript.toString();
        Path golden = Paths.get(GOLDEN);
        if (Boolean.getBoolean("characterization.record")) {
            Files.createDirectories(golden.getParent());
            Files.write(golden, actual.getBytes(StandardCharsets.UTF_8));
        }
        assertEquals(new String(Files.readAllBytes(golden), StandardCharsets.UTF_8), actual);
    }

    private void player(String name, String faction, boolean leader) {
        UUID uuid = UUID.nameUUIDFromBytes(("player:" + name).getBytes(StandardCharsets.UTF_8));
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(uuid);
        when(player.getName()).thenReturn(name);
        doAnswer(invocation -> {
            transcript.append("  < ").append(invocation.<String>getArgument(0)).append('\n');
            return null;
        }).when(player).sendMessage(anyString());
        OfflinePlayer offline = mock(OfflinePlayer.class);
        when(offline.getName()).thenReturn(name);
        bukkit.when(() -> Bukkit.getOfflinePlayer(uuid)).thenReturn(offline);
        bukkit.when(() -> Bukkit.getPlayer(name)).thenReturn(player);
        bukkit.when(() -> Bukkit.getPlayer(uuid)).thenReturn(player);
        players.put(name, player);
        namesByUUID.put(uuid, name);
        if (faction != null) {
            factionOf.put(name, faction);
        }
        if (leader) {
            leaders.add(name);
        }
    }

    private void section(String title) {
        transcript.append("== ").append(title).append('\n');
    }

    private void run(ElectionHarness harness, String actor, String... args) {
        transcript.append("> ").append(actor).append(": /d ").append(String.join(" ", args)).append('\n');
        boolean result = harness.dispatch(players.get(actor), args);
        transcript.append("  = ").append(result).append('\n');
    }

    private void console(ElectionHarness harness, String... args) {
        ConsoleCommandSender console = mock(ConsoleCommandSender.class);
        doAnswer(invocation -> {
            transcript.append("  < ").append(invocation.<String>getArgument(0)).append('\n');
            return null;
        }).when(console).sendMessage(anyString());
        transcript.append("> console: /d ").append(String.join(" ", args)).append('\n');
        boolean result = harness.dispatch((CommandSender) console, args);
        transcript.append("  = ").append(result).append('\n');
    }

    /** Appends the three data files, normalized and with their records sorted. */
    private void files() throws IOException {
        Map<String, String> replacements = new LinkedHashMap<>();
        for (Map.Entry<UUID, String> entry : namesByUUID.entrySet()) {
            replacements.put(entry.getKey().toString(), "<" + entry.getValue() + ">");
        }
        List<Map<String, String>> elections = read("elections.json");
        for (Map<String, String> election : elections) {
            replacements.put(election.get("electionUUID"), "<election:" + election.get("factionName") + ">");
            replacements.put(election.get("creationTimestamp"), "<time>");
        }
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        for (String name : Arrays.asList("elections.json", "candidates.json", "voters.json")) {
            List<String> records = new ArrayList<>();
            for (Map<String, String> record : read(name)) {
                String json = gson.toJson(new java.util.TreeMap<>(record));
                for (Map.Entry<String, String> replacement : replacements.entrySet()) {
                    json = json.replace(replacement.getKey(), replacement.getValue());
                }
                records.add(json);
            }
            records.sort(null);
            transcript.append("-- ").append(name).append(' ').append(records.size()).append(" record(s)\n");
            for (String record : records) {
                transcript.append(record).append('\n');
            }
        }
    }

    private List<Map<String, String>> read(String name) throws IOException {
        File file = new File(dataFolder, name);
        if (!file.exists()) {
            return new ArrayList<>();
        }
        List<Map<String, String>> records = new Gson().fromJson(
                new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8),
                new TypeToken<List<Map<String, String>>>() {}.getType());
        return records == null ? new ArrayList<>() : records;
    }
}
