# Frontier Unbound

**Every achievement opens a new frontier. Every action shapes your world.**

Frontier Unbound is a survival progression mod by **GWSHERIDAN** for Minecraft Java Edition 26.3. Earn Frontier XP through survival play to expand the Overworld from a single starting column through ten territory stages.

The development alpha uses a cooperative progression ledger. Classic grows Minecraft's square border automatically. Directional lets the world owner or a server administrator choose which Overworld edge grows at each unlocked expansion. Chunk Unlocks lets them spend Frontier XP on the starting chunk and neighbouring chunks using an interactive map. The mod includes seven difficulty presets, a configurable multiplier for Custom, per-world difficulty locks, a native progression advancement tab, and server-side JSON configuration.

## Playing the alpha

Use Java 25 and install the JAR for your loader in the `mods` directory. Fabric also needs [Fabric API](https://github.com/FabricMC/fabric). Use a disposable save for alpha testing.

When you create a singleplayer world, Frontier Unbound offers a guided Casual Player setup or a Modpack Developer preset screen. Review the difficulty, starting territory, expansion mode, starter kit, and difficulty lock before creating the world.

Open **Progression Preview** in Modpack Developer setup to check which stage, milestone, and Overworld territory your preset unlocks at a given FXP total. [Progression Preview guide](https://github.com/GWSheridan/Frontier-Unbound/wiki/World-setup#preview-progression)

Use **Progression Editor** to change milestone thresholds, territory widths, and stage names before creating a world. [Progression Editor guide](https://github.com/GWSheridan/Frontier-Unbound/wiki/World-setup#edit-progression-milestones)

Use **Difficulty Editor** to create named FXP multipliers, select a difficulty for the world, and export it with the preset. [Difficulty Editor guide](https://github.com/GWSheridan/Frontier-Unbound/wiki/World-setup#edit-difficulty-presets)

Open **Registry Browser** in Modpack Developer setup to find and copy Minecraft, mod, and datapack IDs for your preset. [Registry Browser guide](https://github.com/GWSheridan/Frontier-Unbound/wiki/World-setup#browse-registries)

Use **Challenge Editor** in Modpack Developer setup to tune bundled challenges or add shared Overworld mining and combat goals. [Challenge Editor guide](https://github.com/GWSheridan/Frontier-Unbound/wiki/World-setup#edit-world-challenges)

The mod looks for dry ground near the vanilla spawn and starts at Origins. With the default 1 × 1 territory, stand in the starting column and gather the block beneath you to earn the first expansion. The default starter kit supplies basic tools, food, logs and torches. Use `/frontier stats` to see the current stage, territory and next threshold.

Installation, configuration and gameplay guides are available in the [Frontier Unbound Wiki](https://github.com/GWSheridan/Frontier-Unbound/wiki).

Companion mod authors can register equipment bindings, Nexus upgrades, abilities, and block surface behaviours with the [Developer API](https://github.com/GWSheridan/Frontier-Unbound/wiki/Developer-API).

Territory updates appear briefly in the top-left corner. Open **Options → Frontier Notifications** to change their position, scale, or visibility. The preview updates as you adjust the controls.

Press **M** or open **Options → Frontier Dashboard** to view the current stage, territory, Frontier XP, and your contribution. Use **Progress HUD Settings** in the dashboard to enable and position the optional HUD. The dashboard key can be changed in Minecraft's key binds.

In a Directional world, choose **Plan Expansion** in the Dashboard to preview North, East, South or West before confirming. Directional worlds require a compatible Frontier Unbound client.

In a Chunk Unlocks world, open **Chunk Map** from the Dashboard. Buy the full starting chunk first, then select and confirm neighbouring chunks as your balance grows. The map shows territory and coordinates. Chunk Unlocks worlds require matching client and server mods.

Enable **Dimension progression** during world setup to apply separate territory and travel rules outside the Overworld. Open **Dimensions** in the Dashboard to check entry requirements and the next expansion. Bundled rules give the Nether and the End independent Frontier XP. If a return portal cannot find a safe landing, Frontier searches near the Overworld starting territory.

Use **Dimension Editor** in Modpack Developer setup to configure entry gates, FXP modes, and territory steps before creating a world. [Dimension Editor guide](https://github.com/GWSheridan/Frontier-Unbound/wiki/World-setup#edit-dimension-rules)

Existing worlds require opt-in. `/frontier admin activate` explains the territory change. An administrator can then run `/frontier admin activate confirm` once the starting location and width are suitable. Activation can put existing builds outside the accessible territory.

## Configuration

Copy the [bundled settings](common/src/main/resources/data/frontierunbound/default-settings.json) to `config/frontierunbound.json` before creating or activating a world. `/frontier admin validate` checks the file. On activation, the server saves a snapshot of those settings with world progression under `data/frontierunbound/progression.json` in the world directory.

Use `/frontier admin debug` to check the settings saved with the current world and the effective settings available for activation. [Frontier diagnostics guide](https://github.com/GWSheridan/Frontier-Unbound/wiki/Commands-and-backups#frontier-diagnostics)

Set `difficulty` to `PEACEFUL`, `CASUAL`, `NORMAL`, `HARD`, `EXTREME`, `NIGHTMARE`, `LEGENDARY` or `CUSTOM`. Custom uses `customMultiplier`. The difficulty lock accepts `UNLOCKED`, `SOFT`, or `PERMANENT`. Review the preset before activating a permanent lock. A soft lock requires `/frontier admin difficulty <preset> confirm`. Difficulty changes preserve the highest unlocked milestone.

Set `expansionMode` to `CLASSIC`, `DIRECTIONAL`, or `CHUNK` before activation. Classic is the default for older presets. Use `chunkRules` to configure the first and subsequent purchase prices, chunk cap, and adjacency.

Use **Border Editor** to edit these Overworld territory rules in Modpack Developer setup. [Border Editor guide](https://github.com/GWSheridan/Frontier-Unbound/wiki/World-setup#edit-border-rules)

Use `dimensions.enabled` to opt in before activation. Set `dimensions.rules` by dimension ID to choose independent, shared or linked FXP, entry thresholds, expansion widths, and optional reward overrides. The Wiki documents the fields and gives a preset example.

Reward rules match in file order. A selector can be an exact registry ID, `#namespace:tag`, `namespace:*` or `*`. Set an optional `dimension` to scope the rule. The first matching rule supplies the FXP, so a specific zero-value rule can exclude an entry before a broader rule.

Use **FXP Rule Editor** in Modpack Developer setup to edit these rules and their priority in a world preset. [FXP Rule Editor guide](https://github.com/GWSheridan/Frontier-Unbound/wiki/World-setup#edit-fxp-rules)

Datapacks can set base mining FXP for exact block IDs. Install the [example block reward pack](examples/datapacks/frontier-block-rewards), use `/reload`, then check `/frontier admin rewards`. [Block reward datapacks guide](https://github.com/GWSheridan/Frontier-Unbound/wiki/Block-reward-datapacks)

Datapacks can define the stages and expansion milestones saved when a world activates Frontier. Enable the [example campaign](examples/datapacks/frontier-campaign) during world creation or before activating an existing world. [Campaign datapacks guide](https://github.com/GWSheridan/Frontier-Unbound/wiki/Campaign-datapacks)

Datapacks can add Nexus upgrades that use Frontier's existing effects and purchase rules. Enable the [example Nexus upgrade](examples/datapacks/frontier-upgrades) before activating a world. [Nexus upgrade datapacks guide](https://github.com/GWSheridan/Frontier-Unbound/wiki/Nexus-upgrade-datapacks)

Datapacks can add shared world challenges for natural Overworld mining and player-credited mob kills. Enable the [example challenges pack](examples/datapacks/frontier-challenges) before activating a world. [World challenge datapacks guide](https://github.com/GWSheridan/Frontier-Unbound/wiki/World-challenge-datapacks)

Datapacks can supply entry gates, FXP modes, and territory steps for registered dimensions. Enable the [example dimension rules](examples/datapacks/frontier-dimensions) and turn on Dimension progression before activating a world. [Dimension rule datapacks guide](https://github.com/GWSheridan/Frontier-Unbound/wiki/Dimension-rule-datapacks)

Datapacks can set one-time Frontier XP rewards for native Minecraft advancements. The [example advancement pack](examples/datapacks/frontier-advancements) adds Trail Kit and its shared reward. [Advancement reward datapacks guide](https://github.com/GWSheridan/Frontier-Unbound/wiki/Advancement-reward-datapacks)

Datapacks can add named difficulty presets to world setup. The [example difficulty pack](examples/datapacks/frontier-difficulty) adds Trailblazer with 1.5× FXP thresholds. [Difficulty preset datapacks guide](https://github.com/GWSheridan/Frontier-Unbound/wiki/Difficulty-preset-datapacks)

On Fabric and NeoForge, optional Just Enough Items integration adds a guide for every Frontier Nexus tier in JEI's Information tab. [JEI integration guide](https://github.com/GWSheridan/Frontier-Unbound/wiki/JEI-integration)

On Fabric and NeoForge, optional Jade integration shows each placed Nexus's upgrade tier, world stage, and spendable world FXP. [Jade integration guide](https://github.com/GWSheridan/Frontier-Unbound/wiki/Jade-integration)

On Fabric and NeoForge, optional Roughly Enough Items integration adds a guide for each Nexus tier alongside the built-in crafting recipe. [REI integration guide](https://github.com/GWSheridan/Frontier-Unbound/wiki/REI-integration)

On Fabric, Forge, and NeoForge, optional EMI Port Forward integration adds an Information page for each Nexus tier alongside its crafting recipe. [EMI Port Forward integration guide](https://github.com/GWSheridan/Frontier-Unbound/wiki/EMI-Port-Forward-integration)

`/frontier admin export` writes the current settings snapshot. `/frontier admin backup` creates a timestamped copy of the current progression in the world directory.

## Building

Run `./gradlew buildAllLoaders` with Java 25. On Windows use `gradlew.bat buildAllLoaders`. Each loader writes its playable JAR to its own `build/libs` directory. The shared progression tests run with `./gradlew :common:check`.

| Component | Version |
| --- | --- |
| Minecraft Java Edition | 26.3 |
| NeoForge / ModDevGradle | 26.3.0.118 / 2.0.149 |
| Forge / ForgeGradle | 66.1.9 / 7.0.41 |
| Fabric Loader / Fabric API / Loom | 0.20.1 / 0.167.0+26.3 / 1.19.4 |
| Gradle | 9.9.2 |

Licensed under the [MIT License](LICENSE).
