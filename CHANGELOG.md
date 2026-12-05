# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/).

## [Unreleased]

### Changed

- The election rules now live in a self-contained `voting` package (a pure core behind ports for storage, eligibility and ids), ready to become a standalone voting library. Commands, messages and the data files are unchanged; a scripted session through every command gives the same messages and files as before. One difference: records that disagree with each other in memory are now handled like the load-time repair of #97 does (the election's own lists win), so `/d run`, `/d vote` and `/d dropout` no longer refuse with "could not be recorded" or "could not be found" messages. Since #97 such records cannot come from disk or from a command.

### Fixed

- A crash during a save can no longer leave the election files disagreeing with each other in most cases, and the plugin repairs the disagreements it finds when it loads them. A save used to replace `elections.json`, `candidates.json` and `voters.json` one after another, so a crash between them could leave, for example, a candidate the election lists but who has no record (`/d dropout` then said the record could not be found and `/d info` showed 0 votes), or a record of a candidate who had dropped out (`/d run` then refused them). A save now writes all three files in full before replacing any of them, and a failed save leaves the previous files as they were. On load, a missing record or link is recreated from the one that exists, and every repair is logged as a warning. Nothing is deleted: a candidate whose dropout was interrupted is listed again (they can drop out again), and records of an election cancelled mid-save are kept and logged. The one repair that removes anything: a player whose vote was lost in a crash before it was stored or confirmed to them is taken off the election's list of voters, so they can vote again (#97).

## [0.4.7] – 2026-11-20

### Fixed

- Usage reporting stayed on when the opt-out was written in a way the plugin did not recognise: under another spelling of the block (`usage_reporting:`, `usageReporting:`), as `usage-reporting: false`, or with another spelling of the switch (`enable: false`, `disabled: true`). When the plugin wrote `config.yml` (on a version change, for example), it also added the bundled `usage-reporting` block, `enabled: true`, next to the operator's setting. Each of these now counts as off, and every save writes `usage-reporting.enabled: false` into the real block, so the file shows that reporting is off (#110).
- Usage reporting can no longer be turned back on by the plugin once it has been turned off. A `config.yml` with a YAML error in it is loaded by Bukkit as empty, so the plugin saw no `usage-reporting` block and wrote the bundled one (with `enabled: true`) over the whole file on startup, opt-out included. Such a file is now never overwritten: the console says so and reporting stays off until the error is fixed. Every save of `config.yml` also checks the file on disk first and keeps an opt-out written there while the server was running. A quoted value such as `enabled: "false"` was read as on; now only `true`, `on` or `yes` turns reporting on, and any other value turns it off (#109).
- An empty `usage-reporting.enabled:` (no value) now turns usage reporting off. Bukkit drops a key with no value, so the bundled `true` used to win (#109).
- The vendored trace client is now 0.8.0, in which every opt-out fails closed: in `plugins/trace/config.yml` a quoted `enabled: "false"`, an empty `enabled:`, a typo, or a later `enabled: false` under an earlier `enabled: true` now turn reporting off, as does a file that is there but cannot be read; `TRACE_USAGE_REPORTING` set to anything but blank or `true`/`on`/`yes`/`1`, `DO_NOT_TRACK` set to anything but blank or `0`/`false`/`off`/`no`, and an environment that cannot be read now turn it off too (#109). Details: https://github.com/Stephenson-Software/trace-client-java/pull/51

## [0.4.6] – 2026-11-16

No change to the plugin's behaviour. `README.md` now opens with a banner image, placed so that the SpigotMC listing generator puts it at the top of the listing's description (#102). The rest of the release adds tests and the missing 0.4.5 section of this file (#101, #103).

## [0.4.5] – 2026-11-07

### Fixed

- `/d run` now reports a failure when the candidacy could not be recorded. It used to confirm the candidacy regardless, so a player with a leftover candidate record, which a crash during `/d dropout` can leave behind, was told they were a candidate but was not in the election. The new message says the candidacy could not be recorded, and nothing is saved (#95).

## [0.4.4] – 2026-11-05

### Fixed

- The bare `/d` command now links to the user guide. It used to link to a wiki that has no pages (#89).

## [0.4.3] – 2026-10-31

No change to the plugin's behaviour. The usage-reporting comment in the bundled `config.yml`, and the matching text in `README.md` and `CONFIG.md`, now say that only commands run by a player are reported (#84). A server that already has a `config.yml` keeps its own file, so it does not see the new comment.

## [0.4.2] – 2026-10-30

### Changed

- Repeated usage events are coalesced. The vendored trace client is now 0.7.0 (#76): the first report of an event is sent at once, and identical reports in the following 60 seconds are counted and sent as one event, tagged `coalesced` with the count, when the window closes or the plugin is disabled. The `startup` event is never held back. A command used many times a minute therefore costs one report a minute instead of one per use. What an event carries is unchanged. Details: https://github.com/Stephenson-Software/trace-client-java/releases/tag/0.7.0.
- Usage reporting now counts a `command` event only when a player runs the command; console, command-block and plugin-dispatched commands are no longer reported.

## [0.4.1] – 2026-10-28

No change to the plugin's behaviour. Documentation fixes (the bare `/d` command is listed, votes lost when a candidate drops out are described, what `debugMode` logs is described, and the README has an image of real in-game output) and unit tests for existing behaviour.

## [0.4.0] – 2026-10-09

### Added

- `/d cancel` lets a faction leader cancel their faction's election without naming a winner (#29). The election and its candidate and vote records are removed and saved straight away, so a new election can be started with `/d start`. Before, an election that had been started stayed in progress indefinitely, and the only way out was to stop the server and edit `elections.json` by hand. Cancelling needs the same faction role as starting (Medieval Factions' `DISBAND` permission, the Owner role by default) and the new `d.cancel` permission, granted by default.
- The `d.default` permission, which the bare `/d` command declares, is now registered in `plugin.yml` with `default: true`, so permission plugins can discover it (#14). The bare `/d` command does not check it yet, so nothing changes in behaviour.
- Support for Minecraft 26.3, which is now listed in `minecraft-versions.json` and so booted and API-checked like the other supported versions (#50).

### Changed

- Election state is now saved as soon as `/d start`, `/d run`, `/d dropout`, `/d vote` or `/d cancel` changes it, and again when the server stops, instead of only when the server stops. A server that crashes or is killed therefore keeps every change a player was told had succeeded, unless that save itself failed, which is reported in the console. A rejected command does not trigger a save (#46).
- Usage events now carry a random server ID, so distinct servers can be counted rather than events. It is kept on a `server-id:` line in `plugins/trace/config.yml`, shared by every plugin on the server that reports to trace, and identifies no person, account or IP address; deleting the line gets a new one. The vendored trace client is now 0.5.0 (#48). The startup notice and the `config.yml` comments mention the ID (#49).
- The usage-reporting "Details" link (startup notice, `config.yml` and the docs) now points at https://danielstephenson.dev/usage-reporting, a public page; the previous link led to a private repository and returned 404 for everyone. The vendored trace client is now 0.6.1, which carries the same link in the `plugins/trace/config.yml` header it writes (#51). Details: https://github.com/Stephenson-Software/trace-client-java/releases/tag/0.6.1.

## [0.3.0] – 2026-10-01

### Changed

- `command` usage events now carry the plugin version, as `startup` events already did. The vendored trace client is now 0.4.0, which adds the version to every event (#41).

### Fixed

- `/d vote <candidate>` now works when the candidate is offline. The name was looked up among online players only, so a vote for a candidate who had logged off was refused with "That player is not a candidate in this election." The name is now matched, ignoring case, against the election's own candidates, and that message is only sent when the named player really is not standing (#42)

## [0.2.0] – 2026-09-27

### Changed

- **Works with Medieval Factions 5.x and 6.x.** Democracy was built against Medieval Factions 4.6.2 and bundled a copy of it in its own jar, so on any current server it called that copy instead of the running plugin and failed to enable (#37). It now uses the installed Medieval Factions and bundles none. Starting an election needs the permission to disband the faction, which the Owner role has by default; elections are still kept per faction name, so existing election data is unchanged.
- Usage reporting is now disclosed on every start: the console says whether it is on, what is sent and where, and how to turn it off, or why it is off. A server-wide switch is added — `enabled: false` in `plugins/trace/config.yml` (written by the first reporting plugin to start) turns reporting off for every plugin that reports to trace — as are the environment variables `TRACE_USAGE_REPORTING=off` and `DO_NOT_TRACK=1`. The `usage-reporting` block is now written into `plugins/Democracy/config.yml` the first time the plugin starts without it, so the opt-out is visible on upgraded servers too. What is sent is unchanged. Details: https://danielstephenson.dev/usage-reporting
- The vendored trace client is now 0.3.0. `plugins/trace/config.yml` can now carry a `tags:` block whose entries are added to every usage event the plugin sends, so a test server can mark its own events (the release gates write `ci: "true"`) and be left out of the figures for real installations. Nothing changes for a server whose `plugins/trace/config.yml` has no `tags:` block.

### Added

- The plugin now reports usage events — `startup` on enable, `command` on each of its commands — to the author's trace server so it is known which plugins are in use. Events carry the plugin name, the event name, and the plugin version or command name; nothing about players or the server. Reporting runs off the main thread, never delays a tick, drops silently when the server is unreachable, and is turned off with `usage-reporting.enabled: false` in `config.yml`. The default config carries the plugin's key, so reporting is active out of the box unless turned off — including on servers upgraded from a version before the `usage-reporting` block existed, whose `config.yml` is never rewritten: the plugin reads the bundled defaults for any key the file lacks
- A `Dev Release` workflow, which republishes a rolling `dev` prerelease of `main` on every non-documentation push. This is what Dan's Plugin Manager's experimental channel installs from: `/dpm get democracy --experimental` reads `releases/tags/dev`, so without it there is nothing for that command to download. The prerelease is unreleased, unreviewed code and is marked as such.

### Removed
- The `A` and `C` placeholder config options carried over from the Ponder example plugin have been dropped from `ConfigService`. Neither was ever written to `config.yml`, and the `A` branch would have coerced its value to an integer
- The placeholder message sent to every player on join ("This message was sent by ExamplePonderPlugin.") has been removed, along with the empty listener that sent it

### Fixed
- `/d help` now lists `/d vote <candidate>` instead of `/d vote`, matching the command's usage message and `COMMANDS.md`. A player who typed the command as the help menu showed it was sent a usage error
- The plugin now loads. The Medieval Factions API was looked up when the jar was loaded, before Medieval Factions had been enabled, so the lookup failed with a `NullPointerException` and Democracy was never enabled. It is now looked up in `onEnable()`, after Medieval Factions has started; if Medieval Factions is still not available there, the console says so and Democracy disables itself
- An election in progress now survives a server restart. Elections, candidates and votes are written to `elections.json`, `candidates.json` and `voters.json` in `plugins/Democracy/` when the plugin is disabled and read back when it is enabled; previously every `save()` returned nothing and every `load()` was empty, so a restart silently discarded the election and all its votes. If a file cannot be read, the failure is reported in the console and the plugin disables itself rather than run on state it could not keep; the files are left untouched so they can be repaired, and nothing is written over them. Each file is written to a temporary sibling and moved into place, so a crash mid-write leaves the previous file intact. State is written on shutdown only; a server that crashes rather than stopping still loses whatever changed since it last started. Because there is not yet a command to end an election (#6), an election that is started now stays in progress across restarts until its entry is removed from `elections.json` while the server is stopped — a restart no longer clears it
- `/d vote` and `/d dropout` now report a failure instead of miscounting or crashing when an election's participant list and the stored candidate/voter records disagree. `/d vote` checks that the candidate record exists and that the voter record was actually created before it confirms the vote, and `/d dropout` checks that the candidate record exists before removing it
- The `Dev Release` workflow now retries publishing the `dev` prerelease before giving up. The release and its tag have to be deleted and recreated for the tag to move to the new commit, and a transient API failure inside that window previously left the repository with no `dev` release at all until the workflow was re-run by hand. Each attempt now starts from a clean slate, and an exhausted retry fails loudly.
- `/d start` now confirms a successfully started election in green. The confirmation was previously sent in the red every failure message uses, so a faction owner could not tell success from failure by colour
- Debug output is now prefixed with `[Democracy]` instead of `[ExamplePonderPlugin]`, and the `debugMode` config option finally has a consumer — enabling it logs the plugin being enabled and disabled
- A player who took part in an earlier election is now recorded correctly in a later one. Candidate and voter records are matched by election as well as by player, so a player who has already voted somewhere else can still run and vote in their current faction's election — and is once again limited to a single vote in it

## [0.2.0-SNAPSHOT-8-8-2026] – 2026-08-08

### Changed
- Democracy is now developed AI-first. Day-to-day feature work, grooming, review and maintenance run through AI agents working directly against this repository, with the maintainers setting direction and approving what lands. The version bump marks that change in how the project is built — it is not a break in behaviour, configuration or stored data, and existing installations can upgrade in place. Released as `0.2.0-SNAPSHOT-8-8-2026`: the AI-first line has not yet been verified in live operation, and the dated snapshot designation stays until it has.

### Added
- `/d run`, `/d dropout`, `/d vote <candidate>`, and `/d info` are now implemented against the faction's active election, instead of replying "not implemented yet"
- `/d start` now rejects starting a second election in a faction that already has one in progress

### Fixed
- Config existence check on startup now looks at the plugin's own data folder instead of a leftover template path, so version-mismatch repair and config reload actually run on restart

## [Initial Release]

### Added
- Faction election system integrated with Medieval Factions
- `/d run`, `/d dropout`, `/d vote`, `/d start`, `/d info` commands
