# Changelog

## 0.1.0-alpha.87

- Added the Challenge Editor in Modpack Developer setup. Set bundled targets and rewards, or create custom Overworld mining and combat goals using the registry picker. Datapack challenges and locked presets support read-only inspection.

## 0.1.0-alpha.86

- Added the Dimension Editor in Modpack Developer setup. Configure entry gates, FXP modes, multipliers, and territory steps for registered dimensions. Inspect enabled datapack rules and locked presets in read-only mode.

## 0.1.0-alpha.85

- Added a Border Editor in Modpack Developer setup. Configure Classic widths and animation, Directional allocation, or starting and neighbouring chunk prices, claim limits, and adjacency.

## 0.1.0-alpha.84

- Added a Difficulty Editor in Modpack Developer setup to create, edit, and select named FXP multipliers in a world preset. Enabled difficulty datapacks supply read-only definitions.

## 0.1.0-alpha.83

- Added the Progression Editor to Modpack Developer setup. Create and edit named stages and unnamed territory milestones, review difficulty-adjusted FXP thresholds, and save the validated campaign in a world preset.

## 0.1.0-alpha.82

- Added the FXP Rule Editor to Modpack Developer setup. Add, edit, remove, and reorder preset reward rules, and open the Registry Browser to find IDs.

## 0.1.0-alpha.81

- Added a searchable Registry Browser to Modpack Developer setup. Browse blocks, items, entities, bosses, biomes, structures, dimensions, advancements, recipes, and tags. Select a result to copy its ID.

## 0.1.0-alpha.80

- Added `/frontier admin debug` to inspect world progression, saved settings, and the effective settings that activation would use. The command identifies invalid server presets, world setup presets, and datapack settings.

## 0.1.0-alpha.79

- Added a read-only Progression Preview in Modpack Developer setup. Enter a simulated FXP total or step through the milestone thresholds to check the resulting stage, the next requirement, and the preset's Overworld territory rules.

## 0.1.0-alpha.78

- Added optional EMI Port Forward integration for Minecraft 26.3 on Fabric, Forge, and NeoForge. Each Frontier Nexus tier has an Information page alongside its existing crafting recipe.

## 0.1.0-alpha.77

- Added optional Roughly Enough Items integration on Fabric and NeoForge. Each Frontier Nexus has an Information page with the same upgrade guidance as JEI.

## 0.1.0-alpha.76

- Added optional Jade support on Fabric and NeoForge. Looking at a placed Frontier Nexus shows its upgrade tier, the active world stage, and spendable world FXP.

## 0.1.0-alpha.75

- Added optional Just Enough Items integration for Minecraft 26.3 on Fabric and NeoForge. Each Frontier Nexus tier has a guide in JEI's Information tab alongside its normal crafting recipe.

## 0.1.0-alpha.74

- Added named difficulty presets from datapacks. The setup screen shows each preset's multiplier and estimate, and the Dashboard shows the active preset's name.
- Worlds save their available presets at activation. Existing difficulty locks and mastery rules apply to changes using the saved catalogue.

## 0.1.0-alpha.73

- Added activation-time FXP rewards for displayed advancements from vanilla or datapacks. The reward editor identifies pack-controlled entries, and validation checks the advancement IDs before activation.
- Added the Trail Kit example, which uses Minecraft's native inventory criteria and awards shared FXP once per world.
- Frontier notifications with plain-text labels now use the configurable overlay.

## 0.1.0-alpha.72

- Added activation-time datapack rules for registered non-Overworld dimensions. Each definition can set the FXP mode, entry gate, territory steps, and reward overrides.
- The example pack adds a linked Nether rule. World setup and server validation check dimension IDs and portal landing widths. Active worlds keep their saved dimension rules.

## 0.1.0-alpha.71

- Added datapack-defined world challenges for natural Overworld mining and player-credited Overworld kills. Custom entries appear after the bundled challenges and grant shared rewards once.
- Definitions and counters are saved with the world. The example pack adds Calcite Collection and Night Watch.

## 0.1.0-alpha.70

- Added datapack-defined Nexus upgrades that use Frontier's existing effects, prices, tier requirements, and prerequisites. The example pack adds Quarry Charter to the Mining branch.
- World setup and `/frontier admin validate` check the combined catalogue before activation. Active worlds keep their saved definitions and purchases through pack edits and removal.

## 0.1.0-alpha.69

- Added datapack campaigns for named stages and territory milestones. World setup previews the datapack goal, and activation saves the campaign alongside the world's settings.
- Invalid campaign definitions block new activation with a validation message. Active worlds continue using their saved milestones through pack changes and reloads.

## 0.1.0-alpha.68

- Added datapack-defined base mining FXP for exact vanilla and modded block IDs, with an example pack and `/frontier admin rewards` for checking the active rules.
- Frontier applies the complete set of block reward rules after a successful reload. An invalid definition leaves the previous rules active.

## 0.1.0-alpha.67

- Completed the seven-rank Prestige ladder with Eternal Pioneer and its native advancement. The final rank defaults to 100,000 cumulative personal post-Unbound FXP and can be configured.
- The Nexus and Prestige status command confirm when all ranks are earned. Existing ranks and FXP carry forward.

## 0.1.0-alpha.66

- Added Ascendant, the sixth Prestige rank, with a native advancement and a configurable requirement of 75,000 cumulative personal post-Unbound FXP by default.
- Existing Prestige ranks and their FXP carry forward.

## 0.1.0-alpha.65

- Added World Architect, the fifth Prestige rank, with a native advancement and a configurable requirement of 50,000 cumulative personal post-Unbound FXP by default.
- Existing Prestige ranks and their FXP carry forward.

## 0.1.0-alpha.64

- Added Realm Conqueror, the fourth Prestige rank, with a native advancement and a configurable requirement of 30,000 cumulative personal post-Unbound FXP by default.
- Existing Prestige ranks and their FXP carry forward.

## 0.1.0-alpha.63

- Added Frontier Champion, the third Prestige rank, with a native advancement and a configurable requirement of 15,000 cumulative personal post-Unbound FXP by default.
- Saved World Explorer and Territory Master ranks and their Prestige FXP carry forward.

## 0.1.0-alpha.62

- Added Territory Master, the second Prestige rank, with a native advancement and a configurable requirement of 7,500 cumulative personal post-Unbound FXP by default.
- The Frontier Nexus shows the next rank and the one already earned. Existing World Explorer ranks and saved Prestige FXP carry forward.

## 0.1.0-alpha.61

- Added the first Prestige rank, World Explorer, with a Frontier Nexus panel and a native advancement.
- World Explorer uses configurable personal FXP earned after the final world stage, and saves the rank alongside existing world and player progress.

## 0.1.0-alpha.60

- Added opt-in Hybrid Progression with one shared world territory, personal Hybrid FXP, and contribution statistics.
- Added three claimable Overworld perks and a Hybrid Dashboard. Reward claims and Hybrid FXP persist across restarts and mode changes.

## 0.1.0-alpha.59

- Added opt-in Competitive Progression with player and team races, separate saved FXP, and shared ranks for equal unlocked territory.
- Added a live Race Dashboard that scores unlocked Overworld area within each competitor's reach.

## 0.1.0-alpha.58

- Added opt-in Individual Progression with personal Frontier XP and server-enforced Overworld reach.
- Added a Personal Dashboard and expansion notifications. Switching multiplayer modes preserves player and team progression.

## 0.1.0-alpha.57

- Added opt-in Frontier Teams with invitations, persistent team FXP, milestones, and team standings.
- Team milestones grant each roster its own Overworld reach around the shared origin. The world still has its configured territory, challenges, upgrades, and shared rewards.

## 0.1.0-alpha.56

- Refit the Frontier Guardian's armor and texture maps to remove overlapping surfaces at the waist and boots. Added articulated forearms and distinct armor plates for the head, chest, and back.

## 0.1.0-alpha.55

- Added the Frontier Guardian, an opt-in Overworld boss with an original model, two combat phases, and a telegraphed ground pulse.
- Guardian health scales with the group and world progress. Frontier difficulty also scales melee damage. The first victory grants 750 shared FXP.

## 0.1.0-alpha.54

- Added The Frontier Siege, a manual opt-in Overworld event with waves that scale to the group, Frontier difficulty and world progress.
- Siege mobs are temporary and base damage is disabled by default. Victory grants one shared FXP reward and starts the world's Siege cooldown.

## 0.1.0-alpha.53

- Added Gourd Baskets, Signal Fires, Countershot Crew, Bastion Breakers and Void Survey, bringing the total to 50 shared world challenges.
- Existing challenge settings, counts and qualifying chunks carry over.

## 0.1.0-alpha.52

- Added Clay Stockpile, Dry Docks, Antidote Run, Lava Crossings and Shell Guard, bringing the total to 45 shared world challenges.
- Existing challenge settings, counts and qualifying chunks carry over.

## 0.1.0-alpha.51

- Added Cocoa Stores, Copper Seal, Rail Excursions, Glowstone Reserve, and Chorus Crossing, bringing the total to 40 shared world challenges.
- Existing challenge rules and progress carry over.

## 0.1.0-alpha.50

- Added Dairy Rounds, Nursery Crew, Critical Line, Nether Canopies, and End Trail Lights, bringing the total to 35 shared world challenges.
- Added Developer API v1 for equipment bindings, Nexus upgrades, active and passive abilities, and surface behaviours.

## 0.1.0-alpha.49

- Added Berry Baskets, Bridge Crew, Last Chance, Ghast Rebound, and End Cargo.
- The Dashboard now lists 30 shared world challenges. Existing challenge rules and progress carry over.

## 0.1.0-alpha.48

- Added Compost Crew, Lamp Network, Pack Patrol, Anchor Stations, and Breath Reserve.
- The Dashboard now lists 25 shared world challenges. Existing challenge rules and progress carry over.

## 0.1.0-alpha.47

- Added Apiary Rounds, Track Layers, Pearl Relay, Nether Wart Harvest, and Wither Watch.
- The Dashboard now lists 20 shared world challenges. Previous rules, counts, and completions carry over.

## 0.1.0-alpha.46

- Added Ironworks, Shield Line, Waystone Network, Gilded Exchange, and End City Sweep.
- The Dashboard now lists 15 shared world challenges, and existing worlds keep their previous challenge progress and settings.

## 0.1.0-alpha.45

- Added five shared world challenges for fishing, workstation placement, sheep shearing, archaeology, and Nether mining.
- Added pagination to the World Challenges screen and preserved progress from the first batch.

## 0.1.0-alpha.44

- Added five shared Overworld challenges for mining, farming, animal breeding, combat, and biome exploration.
- Added the World Challenges screen to the Frontier Dashboard, with live progress and one-time world FXP rewards.
- Added world preset settings for challenge targets, rewards, and disabling individual challenges.

## 0.1.0-alpha.43

- Reached 200 original gameplay advancements with 20 new goals across Mining, Farming, Combat, Building, Exploration, and Difficulty Mastery.
- Expanded the personal branches with goals for material gathering, animal care, combat techniques, workshop automation, and Overworld exploration.
- Added the shared A World of Your Own goal for completing a permanently locked Custom world. The 19 new personal goals support optional one-time FXP rewards.

## 0.1.0-alpha.42

- Added Live Wire for mining both kinds of glowing redstone ore and Clay Split for collecting clay with and without Silk Touch.
- Added Orchard Pair for growing oak and birch with bone meal and Under Glass for harvesting a mature crop beneath clear glass.
- Added Blast Survivor for surviving a damaging creeper explosion and Web Breaker for defeating an eligible spider with a Bane of Arthropods melee weapon.
- All six personal goals support optional one-time FXP rewards.

## 0.1.0-alpha.41

- Added Nexus Bearing for binding a compass at a lodestone beside a Nexus, Outpost Investment for buying an upgrade at a distant Nexus, and Wayfinder's Breakthrough for earning Nether FXP that triggers an expansion before its full-price threshold.
- Added Light From Below for harvesting glowstone with Silk Touch, Nether Canopy for growing both huge Nether fungi, and End Cache for crafting a shulker box in the managed End.
- All six personal goals support optional one-time FXP rewards.

## 0.1.0-alpha.40

- Added Dry Dock for absorbing water with a placed sponge, Library Signal for putting a book into a comparator-linked shelf, and Hatchway for fitting an open trapdoor to a ladder.
- Added Frostline Circuit for visiting two snowy mountain biomes, Echoes Below for standing on sculk in the Deep Dark below Y 0, and Overland Freight for riding a loaded donkey or mule at least 64 blocks from the starting column.
- All six personal goals support optional one-time FXP rewards.

## 0.1.0-alpha.39

- Added Across the Strata for mining eligible stone and deepslate and Silent Recovery for harvesting a Warden-capable sculk shrieker with Silk Touch.
- Added Milk Run for milking a cow and a goat and Specialty Harvest for harvesting ripe cocoa and mature nether wart.
- Added Pack Defender for a qualifying defeat by your tamed wolf and Piercing Shot for a qualifying defeat with a Piercing crossbow arrow.
- All six personal goals support optional one-time FXP rewards.

## 0.1.0-alpha.38

- Added Survey Dividend for earning an upgraded biome discovery reward and Surveyed Claim for buying a discounted neighbouring chunk.
- Added the shared Foundry Shift goal for filling the world's regular-furnace FXP allowance in a single period.
- Added Basalt Circuit for visiting Basalt Deltas and Nether Wastes, Fireproof Dive for submerging in Nether lava with Fire Resistance, and End Lift for becoming airborne with Levitation in the managed End.
- The five new personal goals support optional one-time FXP rewards.

## 0.1.0-alpha.37

- Added Hanging Light for hanging a lantern from an iron chain, Stockroom Chute for connecting a hopper to a barrel, and Windowsill Garden for potting a fern and a small flower.
- Added Marsh Circuit for visiting both swamp biomes, Ride the Current for entering both types of bubble column, and Powered Passage for riding a moving minecart across a powered rail.
- All six personal goals support optional one-time FXP rewards.

## 0.1.0-alpha.36

- Added Dark Seam for mining eligible ore under cover at zero block light and Obsidian Pair for harvesting ordinary and crying obsidian.
- Added Shepherd's Tally for shearing white and coloured sheep and Compost Cycle for collecting bone meal from a ready composter.
- Added Totem's Promise for surviving lethal damage with a Totem of Undying and Arrow Guard for blocking a skeleton's arrow with a shield.
- All six personal goals support optional one-time FXP rewards.

## 0.1.0-alpha.35

- Added Three Trades for earning upgraded Mining, Agriculture, and Combat FXP, Ward at Work for surviving a qualifying reduced hit, and Hastened Access for opening an Ancient Nexus with Haste II or stronger.
- Added Golden Offering for handing an adult piglin gold in a managed Nether, Borrowed Fire for a returned ghast fireball defeat there, and Dragon's Draught for bottling dragon breath in a managed End.
- All six personal goals support optional one-time FXP rewards.

## 0.1.0-alpha.34

- Added Railhead for building a straight powered-rail section, Cast in Colour for setting concrete powder in water, and Listening Room for playing a disc beside a note block.
- Added Village Visitor for finding a generated village, Layers of History for brushing suspicious sand and gravel, and Pearl Traverse for travelling at least 24 blocks horizontally by ender pearl.
- All six personal goals support optional one-time FXP rewards.

## 0.1.0-alpha.33

- Added The Last Chip for breaking a pickaxe while mining eligible ore, and Crystal Keeper for harvesting a mature cluster from budding amethyst.
- Added Barnyard Generations for breeding cows and pigs, and Fungal Grower for growing huge brown and red mushrooms with bone meal.
- Added Saddle Lance for a spear defeat from a tamed horse and Rocket Finale for a defeat with a crossbow-fired firework. All six personal goals support optional one-time FXP rewards.

## 0.1.0-alpha.32

- Added Fortune in Action for triggering the Nexus mining bonus, Foundry Output for the first shared furnace payout, and Wayfinder's Charter for owning a Nether milestone discount and expanding the managed Nether.
- Added A Fixed Point for binding lodestone compasses in both managed dimensions, Void Glide for elytra flight above the End void, and Boundless Horizons for reaching the final managed Nether and End expansion.
- The three personal goals support optional one-time FXP rewards. The shared goals recognize saved world progress.

## 0.1.0-alpha.31

- Added Bridgewright for a straight slab span over water, Waterline Works for placing waterlogged wooden stairs and fences, and Light on Demand for lighting a redstone lamp with a lever mounted on it.
- Added Ice Lane for riding a boat on packed or blue ice, Powder Trek for standing on powder snow in leather boots, and Petals and Pale Oaks for visiting a Cherry Grove and a Pale Garden.
- All six personal goals support optional one-time FXP rewards.

## 0.1.0-alpha.30

- Added Submerged Seam for mining eligible natural ore underwater and Rail Miner for mining eligible iron and gold ore from a minecart.
- Added Gourd Harvest for harvesting melons and pumpkins attached to their stems, and Cut and Come Again for cutting sugar cane and bamboo while leaving stems to regrow.
- Added Blast Control for defeating an eligible hostile mob with a player-credited TNT blast, and Breathless Duel for a melee defeat while submerged. All six personal goals support optional one-time FXP rewards.

## 0.1.0-alpha.29

- Added Nexus Workshop for building a crafting and smithing station around an Advanced or higher Nexus, and Nexus Salvager for mining an Enchanted or Ancient Nexus with the correct tool.
- Added Anchor Point for charging a Nether respawn anchor, Soul Runner for sprinting on Soul Speed terrain, Chorus Gardener for planting a chorus flower on end stone, and Outer Islands for visiting End Highlands and End Barrens.
- All six personal goals support optional one-time FXP rewards.

## 0.1.0-alpha.28

- Added Copper Care for scraping and waxing copper, Hall of Books for furnishing a library, and Beacon Base for completing a 3 × 3 foundation beneath a beacon.
- Added Canopy Walk for walking on jungle leaves, Reef Diver for swimming underwater in a warm ocean, and Cave Survey for visiting lush and dripstone caves.
- All six personal goals support optional one-time FXP rewards.

## 0.1.0-alpha.27

- Added A Coal Seam for mining eight eligible coal ores and Under Pressure for mining deepslate diamond ore at Y −48 or lower.
- Added Calm Harvest for collecting honeycomb and bottled honey with campfire smoke, and A Little Encouragement for ripening a field crop with bone meal.
- Added Hammerfall for a killing mace smash and Thin Margin for defeating a hostile mob with at most two hearts of health including absorption.

## 0.1.0-alpha.26

- Added Outpost Nexus for placing a Nexus at least 64 horizontal blocks from the starting column.
- Added The Whole Branch for owning every upgrade in a branch with multiple upgrades and Upgrade Ladder for owning an upgrade from each Nexus tier. Both shared goals recognize saved world purchases.
- Added Embers in the Rock for mining Nether quartz ore and ancient debris, Lava Ferryman for riding a strider in lava, and Shellbreaker for defeating a shulker in the managed End.

## 0.1.0-alpha.25

- Added Working Entrance for pairing an iron door with a stone pressure plate, Smoke Signal for building a lit campfire on hay, and Town Square for placing a bell, decorated pot, and banner.
- Added Drylands Route for visiting desert, savanna, and badlands biomes, Trail Rider for reaching the 64-block mark on horseback, and High Flight for gliding at Y 128 or higher.
- All six personal goals use the Frontier notification overlay and support optional one-time FXP rewards.

## 0.1.0-alpha.24

- Added Lucky Strike for using Fortune III on diamond or emerald ore and Highland Vein for mining emerald ore at Y 96 or higher.
- Added Berry Forager for picking sweet and glow berries and Soil to Seedbed for hoeing coarse dirt and dirt.
- Added Long Shot for a 32-block arrow kill and Spearhead for a thrown-trident kill. All six goals support optional one-time FXP rewards.

## 0.1.0-alpha.23

- Added Nexus Network for using all five tiers, Branch Builder for purchasing an upgrade with a prerequisite, and Ancient Investment for buying an Ancient-tier upgrade.
- Added Nether Field Notes for visiting three managed Nether biomes, End Cartographer for travelling 64 blocks from the managed End arrival point, and The End Unfolds for the first shared End expansion.
- Nexus Network and the two personal travel goals support optional one-time FXP rewards. The upgrade and expansion goals recognize the world's saved progress.

## 0.1.0-alpha.22

- Added three personal Building advancements for specialist workstations, redstone components, and a six-block scaffolding column.
- Added three personal Exploration advancements for woodland biomes, underground depth, and boating in a deep ocean biome.
- The six goals appear in the native Frontier advancement tab and support optional one-time FXP rewards.

## 0.1.0-alpha.21

- Added six personal survival advancements covering deepslate ores, Silk Touch, irrigated harvests, sniffer seeds, and two new combat conditions.
- Mining criteria use the tool held before the block breaks. The new goals support optional one-time FXP through the advancement editor.

## 0.1.0-alpha.20

- Added four personal advancements for crafting the Reinforced, Advanced, Enchanted, and Ancient Frontier Nexus.
- Added Ember Crossing and The Far Shore for personal visits to the managed Nether and End, and Safe Passage for using Frontier Return from both.
- All seven goals support optional one-time FXP rewards and use the Frontier notification overlay.

## 0.1.0-alpha.19

- Added three personal Building advancements for workshop equipment, architectural details, and lighting.
- Added three personal Exploration advancements for distance from the starting column, visiting river and ocean biomes, and reaching high ground in a mountain biome.
- The six goals use Frontier notifications and can be given optional one-time FXP rewards in the advancement editor.

## 0.1.0-alpha.18

- Added nine personal survival advancements for rewarded ore mining, mature crop harvests, and hostile mob combat in unlocked Overworld territory.
- Added Frontier overlay notices for the new goals. Their optional FXP rules are available in the advancement reward editor.
- Individual advancement criteria save with each player, including the 16-harvest count for A Full Basket.

## 0.1.0-alpha.17

- Added an in-game advancement reward editor to Modpack Developer world setup.
- Search the loaded advancement catalogue by name or exact ID, edit player or world FXP rules, and validate and export the preset.
- Imported rules for advancements from absent packs remain editable and are flagged during validation.

## 0.1.0-alpha.16

- Added exact advancement FXP rules with one-time player and world scopes.
- Crafting a Basic Frontier Nexus now awards 20 FXP once per player through Compass in Stone. The existing Frontier overlay displays the payout.
- Advancement payouts save their claim and shared balance together. Frontier territory, upgrade, stage, and mastery goals remain separate from FXP rewards.

## 0.1.0-alpha.15

- Added seven preset-specific difficulty mastery advancements, from A Gentle Beginning on Peaceful to Living Legend on Legendary.
- Saved the difficulty presets used from world activation to first completion. Changing presets before completion disqualifies preset-specific mastery, and changes after completion preserve the earned goal.
- Existing permanently locked worlds can earn mastery through their saved lock. Existing unlocked and soft-locked worlds keep their progression and previously earned advancements.

## 0.1.0-alpha.14

- Expanded the native Frontier Unbound advancement tab with nine goals for claiming territory, crafting a Nexus, buying shared upgrades, and expanding the managed Nether.
- Added No Turning Back and Uncompromising for completing a permanently locked world, including a dedicated Legendary goal.
- Existing worlds gain shared advancements for milestones already recorded in their save.

## 0.1.0-alpha.13

- Added the craftable Ancient Frontier Nexus with an animated amber face.
- Added Prospector's Luck, which can grant bonus Frontier XP when naturally generated diamond or emerald ore earns Overworld mining FXP.
- Added Foundry Charter, which credits shared Frontier XP for approved regular furnace recipes, including hopper-fed furnaces. The shared allowance persists across restarts.
- Previous bundled upgrade catalogues gain Fortune and Automation while preserving world purchases and custom catalogues.

## 0.1.0-alpha.12

- Added the Enchanted Frontier Nexus with an animated amethyst core and an upgrade recipe that uses an Advanced Nexus.
- Added Frontier Ward, which reduces damage from hostile mobs to players inside unlocked Overworld territory.
- Added Nether Wayfinding, which lowers earned FXP requirements for Nether territory milestones and applies immediately to an already visited Nether.
- Extended the previous bundled upgrade catalogue while preserving purchases and custom catalogues.

## 0.1.0-alpha.11

- Added the Advanced Frontier Nexus with a recessed slate face, animated survey lens, and an upgrade recipe that uses a Reinforced Nexus.
- Added Vanguard Discipline for eligible Overworld combat rewards and Cartographer's Log for first rewarded Overworld biome discoveries.
- Existing worlds using the previous bundled upgrade catalogue gain both branches and keep their purchased upgrades.

## 0.1.0-alpha.10

- Added the Reinforced Frontier Nexus with its own recipe, model, and animated textures.
- Added a configurable World Upgrade Tree with Nexus tier requirements, prerequisite upgrades, and Expansion, Mining, and Agriculture branches.
- Added five upgrades alongside Survey Lines. Stronger bonuses replace earlier bonuses for the same activity, and upgrades share the world's FXP balance.
- The Nexus menus and upgrade tree adapt when a large GUI scale leaves less room on screen.

## 0.1.0-alpha.9

- Added the craftable Basic Frontier Nexus, with an animated emerald face and shortcuts to the World Dashboard, territory map, and World Upgrades.
- Added Survey Lines, a shared Expansion upgrade that costs spendable world FXP and reduces neighbouring chunk unlock prices. The purchase and discount persist across restarts and apply to every Nexus in the world.

## 0.1.0-alpha.8

- Added opt-in dimension progression with independent, shared, or linked Frontier XP and configurable travel gates, territory milestones, and rewards.
- Added a Dimensions view for the Nether, the End, and registered modded dimensions.
- Added safe landing checks for dimension travel, a return route to the Overworld, and an End border that includes the vanilla arrival platform and dragon arena.

## 0.1.0-alpha.7

- Added Chunk Unlocks, an optional Overworld mode with a one-column start, spendable FXP purchases, configurable adjacency, and a chunk limit.
- Added an interactive Dashboard chunk map with coordinate selection, panning, unlock quotes, and a separate confirmation.
- Added server-side territory checks for locked chunks and on-screen notifications for available and completed purchases.

## 0.1.0-alpha.6

- Added optional Directional expansion for the Overworld, with a North, East, South or West preview and a separate confirmation in the Frontier Dashboard.
- Directional worlds save rectangular boundary coordinates and use them for client rendering, collision, player teleports and block interactions.
- Added expansion mode selection to world setup and presets. Existing Classic saves continue to load.

## 0.1.0-alpha.5

- Added a Frontier Dashboard with territory size, world stage, FXP totals, personal contribution, and the next expansion and stage.
- Added a configurable Dashboard key and an optional progress HUD with independent placement, size, and visibility controls.

## 0.1.0-alpha.4

- Added a Frontier setup screen for new singleplayer worlds with Casual Player and Modpack Developer paths.
- Added guided difficulty, starting territory, starter kit, and difficulty lock controls, with a final review before creation.
- Added validated preset import and export. Installed difficulty locks are enforced during setup and server activation.

## 0.1.0-alpha.3

- Fixed first joins in active Frontier worlds so the global spawn search uses the safe starting column. This prevents new players from appearing outside the 1 × 1 border.

## 0.1.0-alpha.2

- Show territory expansions and stage milestones in a configurable on-screen notification.
- Added a live notification preview with visibility, scale, and position controls under Options.

## 0.1.0-alpha.1

- Added cooperative Frontier XP, ten progression stages and incremental Overworld border expansion.
- Added bounded spawn selection, a starting-column survey and a per-player starter kit.
- Added configurable rewards, seven preset multipliers, Custom difficulty and server-enforced difficulty locks.
- Added a native progression advancement tab with original stage icons and a cartography background.
- Added a contribution leaderboard and progression administration commands.
- Added versioned world saves, explicit activation for existing worlds, preset export and progression backups.
- Added coordinated Minecraft 26.3 builds for NeoForge, Forge and Fabric.
