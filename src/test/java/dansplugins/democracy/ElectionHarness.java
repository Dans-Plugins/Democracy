package dansplugins.democracy;

import dansplugins.democracy.commands.CancelCommand;
import dansplugins.democracy.commands.DropOutCommand;
import dansplugins.democracy.commands.InfoCommand;
import dansplugins.democracy.commands.RunCommand;
import dansplugins.democracy.commands.StartCommand;
import dansplugins.democracy.commands.VoteCommand;
import dansplugins.democracy.data.PersistentData;
import dansplugins.democracy.factories.CandidateFactory;
import dansplugins.democracy.factories.ElectionFactory;
import dansplugins.democracy.factories.VoterFactory;
import dansplugins.democracy.integrators.FactionLookup;
import dansplugins.democracy.services.StorageService;
import org.bukkit.command.CommandSender;
import preponderous.ponder.minecraft.bukkit.abs.AbstractPluginCommand;

import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Logger;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Wires the election commands the way {@link Democracy#onEnable()} does, over a data folder, for
 * {@link ElectionCharacterizationTest}. This wiring is the part of the characterization test that
 * a refactor is allowed to change.
 */
final class ElectionHarness {
    private final Map<String, AbstractPluginCommand> commands = new HashMap<>();
    private final StorageService storageService;

    ElectionHarness(File dataFolder, FactionLookup lookup) {
        Democracy democracy = mock(Democracy.class);
        when(democracy.getDataFolder()).thenReturn(dataFolder);
        when(democracy.getLogger()).thenReturn(Logger.getLogger("ElectionHarness"));
        when(democracy.getFactionLookup()).thenReturn(lookup);

        PersistentData persistentData = new PersistentData();
        storageService = new StorageService(democracy, persistentData);
        if (!storageService.load()) {
            throw new IllegalStateException("load failed");
        }
        commands.put("start", new StartCommand(democracy, new ElectionFactory(persistentData), persistentData, storageService));
        commands.put("cancel", new CancelCommand(democracy, persistentData, storageService));
        commands.put("dropout", new DropOutCommand(democracy, persistentData, storageService));
        commands.put("info", new InfoCommand(democracy, persistentData));
        commands.put("run", new RunCommand(democracy, persistentData, new CandidateFactory(persistentData), storageService));
        commands.put("vote", new VoteCommand(democracy, persistentData, new VoterFactory(persistentData), storageService));
    }

    /** Runs {@code /d <args>} as Ponder's command service would: the rest of the arguments, or none. */
    boolean dispatch(CommandSender sender, String... args) {
        AbstractPluginCommand command = commands.get(args[0]);
        String[] rest = Arrays.copyOfRange(args, 1, args.length);
        return rest.length == 0 ? command.execute(sender) : command.execute(sender, rest);
    }

    /** What {@link Democracy#onDisable()} does with election data. */
    void shutdown() {
        storageService.save();
    }
}
