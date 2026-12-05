# Contributing

## Thank You

Thank you for your interest in contributing to Democracy! This guide will help you get started.

## Links

- [Website](https://dansplugins.com)
- [Discord](https://discord.gg/xXtuAQ2)

## Requirements

- A GitHub account
- Git installed on your local machine
- A Java IDE or text editor
- A basic understanding of Java
- [Medieval Factions](https://github.com/Dans-Plugins/Medieval-Factions) (required dependency)

## Getting Started

1. [Sign up for GitHub](https://github.com/signup) if you don't have an account.
2. Fork the repository by clicking **Fork** at the top right of the repo page.
3. Clone your fork: `git clone https://github.com/<your-username>/Democracy.git`
4. Open the project in your IDE.
5. Build the plugin: `mvn clean package`
   If you encounter errors, please open an issue.

## Identifying What to Work On

### Issues

Work items are tracked as [GitHub issues](https://github.com/Dans-Plugins/Democracy/issues).

### Milestones

Issues are grouped into [milestones](https://github.com/Dans-Plugins/Democracy/milestones) representing upcoming releases.

## Making Changes

1. Make sure an issue exists for the work. If not, create one.
2. Switch to `main`: `git checkout main`
3. Create a branch: `git checkout -b <branch-name>`
4. Make your changes.
5. Test your changes.
6. Commit: `git commit -m "Description of changes"`
7. Push: `git push origin <branch-name>`
8. Open a pull request against `main`, link the related issue with `#<number>`.
9. Address review feedback.

## Testing

Run the build with:

    mvn clean package

This also runs the unit tests in `src/test/java` (JUnit 5 and Mockito). To run only the tests:

    mvn test

The tests mock Bukkit and the Medieval Factions lookup (`FactionLookup`), so no running server or installed Medieval Factions plugin is needed to run them. New behaviour should come with a test alongside its class's existing one.

For manual testing, place the JAR and the Medieval Factions JAR into a local Spigot server's `plugins/` folder and restart.

## Questions

Ask in the [Discord server](https://discord.gg/xXtuAQ2).

## Architecture

The election rules are a pure core behind ports, so they can leave the plugin as a standalone voting library:

```
commands (Bukkit) → VotingService → voting.core.Elections → voting.ports ← adapters
```

| Port (`dansplugins.democracy.voting.ports`) | Question it answers | Adapters |
|---|---|---|
| `ElectionStore` | Which election runs in this scope? Keep this change. | `LegacyJsonElectionStore` (plugin: the three JSON files), `InMemoryElectionStore` |
| `Eligibility` | May this person vote, stand or administer here? | `FactionEligibility` (plugin: delegates to `FactionLookup`), `OpenEligibility` |
| `IdSource` | What id does a new election get? | `RandomUuidIds` |
| `java.time.Clock` (JDK) | What time is it? | `Clock.systemDefaultZone()` |
| `NameDirectory` (plugin only, `dansplugins.democracy.ports`) | What is this player called? | `BukkitNameDirectory` |

Rules:
- `voting.model`, `voting.ports` and `voting.core` import nothing outside themselves except the JDK; nothing under `voting` imports Bukkit, Gson, Ponder or the rest of the plugin. `VotingArchitectureTest` enforces this.
- One port or adapter per file.
- Refusals are outcome values (`CastOutcome.ALREADY_VOTED`, ...), not exceptions; the commands turn them into chat messages.
- To add a store: one class implementing `ElectionStore`, plus a test that extends `ElectionStoreContract`.
- `ElectionCharacterizationTest` replays a scripted session and compares every message and data file with `src/test/resources/characterization/election-transcript.txt`. Re-record it (`-Dcharacterization.record=true`) only for an intended behaviour change.
