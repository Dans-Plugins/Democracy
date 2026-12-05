package dansplugins.democracy.services;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import dansplugins.democracy.Democracy;
import dansplugins.democracy.data.PersistentData;
import dansplugins.democracy.data.RecordReconciler;
import dansplugins.democracy.objects.Candidate;
import dansplugins.democracy.objects.Election;
import dansplugins.democracy.objects.Voter;
import preponderous.ponder.misc.abs.Savable;

/**
 * Reads and writes the election state held in {@link PersistentData} as JSON files in the
 * plugin's data folder, one file per record type. Each file is a JSON array of the maps the
 * records' {@link Savable#save()} methods produce.
 * @author Daniel McCoy Stephenson
 */
public class StorageService {
    static final String ELECTIONS_FILE = "elections.json";
    static final String CANDIDATES_FILE = "candidates.json";
    static final String VOTERS_FILE = "voters.json";

    private static final Type RECORD_LIST_TYPE = new TypeToken<List<Map<String, String>>>() {}.getType();

    private final Democracy democracy;
    private final PersistentData persistentData;
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    // Cleared only by a successful load(). Until then save() refuses to run, because writing
    // the (empty) in-memory state over the files would destroy the very data that was never
    // read -- whether because load() failed or because onEnable() never got as far as calling
    // it. Bukkit still runs onDisable() for a plugin whose onEnable() threw.
    private boolean loadFailed = true;

    public StorageService(Democracy democracy, PersistentData persistentData) {
        this.democracy = democracy;
        this.persistentData = persistentData;
    }

    /**
     * Loads every stored election, candidate and voter into {@link PersistentData}. A file that
     * does not exist yet is treated as empty. Nothing is added to {@link PersistentData} until
     * all three files have been read and parsed, so a failure leaves it exactly as it was. Records
     * that disagree with each other after a crash are reconciled by {@link RecordReconciler}, which
     * restores missing records and links and logs each repair; the repairs reach the files on the next save.
     * @return Whether the data was loaded. On failure the cause has been logged and subsequent
     *         calls to {@link #save()} are refused.
     */
    public boolean load() {
        File dataFolder = democracy.getDataFolder();
        try {
            List<Map<String, String>> electionRecords = readRecords(new File(dataFolder, ELECTIONS_FILE));
            List<Map<String, String>> candidateRecords = readRecords(new File(dataFolder, CANDIDATES_FILE));
            List<Map<String, String>> voterRecords = readRecords(new File(dataFolder, VOTERS_FILE));

            List<Election> elections = new ArrayList<>();
            for (Map<String, String> record : electionRecords) {
                elections.add(new Election(record));
            }
            List<Candidate> candidates = new ArrayList<>();
            for (Map<String, String> record : candidateRecords) {
                candidates.add(new Candidate(record));
            }
            List<Voter> voters = new ArrayList<>();
            for (Map<String, String> record : voterRecords) {
                voters.add(new Voter(record));
            }

            List<String> repairs = RecordReconciler.reconcile(elections, candidates, voters);

            for (Election election : elections) {
                persistentData.addElection(election);
            }
            for (Candidate candidate : candidates) {
                persistentData.addCandidate(candidate);
            }
            for (Voter voter : voters) {
                persistentData.addVoter(voter);
            }
            loadFailed = false;
            democracy.getLogger().info("Loaded " + elections.size() + " election(s), " + candidates.size()
                    + " candidate(s) and " + voters.size() + " voter(s).");
            for (String repair : repairs) {
                democracy.getLogger().warning("Election data disagreed with itself (#97): " + repair);
            }
            return true;
        } catch (IOException | RuntimeException e) {
            // RuntimeException covers Gson's syntax errors and the rejection of a record that
            // is missing a field or holds a malformed UUID or timestamp.
            loadFailed = true;
            democracy.getLogger().log(Level.SEVERE, "Election data could not be loaded from " + dataFolder
                    + ". The files have been left untouched and will not be overwritten on shutdown; "
                    + "fix or remove them and restart the server.", e);
            return false;
        }
    }

    /**
     * Writes every election, candidate and voter in {@link PersistentData} to the data folder.
     * @return Whether the data was written. On failure the cause has been logged.
     */
    public boolean save() {
        if (loadFailed) {
            democracy.getLogger().severe("Election data was not saved because it was not loaded when "
                    + "the plugin was enabled. The files on disk have been left as they were.");
            return false;
        }
        File dataFolder = democracy.getDataFolder();
        if (!dataFolder.exists() && !dataFolder.mkdirs()) {
            democracy.getLogger().severe("Election data was not saved because " + dataFolder + " could not be created.");
            return false;
        }
        File[] targets = {
                new File(dataFolder, ELECTIONS_FILE),
                new File(dataFolder, CANDIDATES_FILE),
                new File(dataFolder, VOTERS_FILE)};
        List<List<Map<String, String>>> contents = new ArrayList<>();
        contents.add(toRecords(persistentData.getElections()));
        contents.add(toRecords(persistentData.getCandidates()));
        contents.add(toRecords(persistentData.getVoters()));
        // All three files are written in full before any of them replaces its predecessor (#97). A
        // failure or crash while writing leaves the previous, consistent set on disk. Only a crash
        // between the three moves, which take microseconds, can still leave them disagreeing, and
        // load() reconciles that.
        List<Path> temps = new ArrayList<>();
        try {
            for (int i = 0; i < targets.length; i++) {
                temps.add(writeTemp(targets[i], contents.get(i)));
            }
            for (int i = 0; i < targets.length; i++) {
                moveIntoPlace(temps.get(i), targets[i].toPath());
            }
            return true;
        } catch (IOException e) {
            for (Path temp : temps) {
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException ignored) {
                    // the next save overwrites it
                }
            }
            democracy.getLogger().log(Level.SEVERE, "Election data could not be saved to " + dataFolder + ".", e);
            return false;
        }
    }

    private List<Map<String, String>> readRecords(File file) throws IOException {
        if (!file.exists()) {
            return new ArrayList<>();
        }
        try (Reader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            List<Map<String, String>> records = gson.fromJson(reader, RECORD_LIST_TYPE);
            return records == null ? new ArrayList<>() : records;
        }
    }

    // Each file goes to a sibling temp file that is then moved into place, so a JVM killed or a disk
    // filled mid-write leaves the previous file intact instead of a truncated one that the next
    // load() would refuse -- which would lock every save() out until the file was repaired.
    private Path writeTemp(File file, List<Map<String, String>> records) throws IOException {
        Path temp = file.toPath().resolveSibling(file.getName() + ".tmp");
        try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
            gson.toJson(records, writer);
        }
        return temp;
    }

    private static void moveIntoPlace(Path temp, Path target) throws IOException {
        try {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static List<Map<String, String>> toRecords(List<? extends Savable> savables) {
        List<Map<String, String>> records = new ArrayList<>();
        for (Savable savable : savables) {
            records.add(savable.save());
        }
        return records;
    }
}
