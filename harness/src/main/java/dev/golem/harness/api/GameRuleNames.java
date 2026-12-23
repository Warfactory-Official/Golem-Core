package dev.golem.harness.api;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Vanilla's game rule names on both sides of the 1.21.11 rename, so a scenario may use either on every node. */
final class GameRuleNames {

    private static final Map<String, String> TO_NEW = new HashMap<>();
    private static final Map<String, String> TO_OLD = new HashMap<>();
    private static final Pattern COMMAND = Pattern.compile("(.*\\bgamerule )(?:minecraft:)?(\\w+)(.*)");

    static {
        String[] names = {
                "allowEnteringNetherUsingPortals allow_entering_nether_using_portals",
                "announceAdvancements show_advancement_messages",
                "blockExplosionDropDecay block_explosion_drop_decay",
                "commandBlockOutput command_block_output",
                "commandModificationBlockLimit max_block_modifications",
                "doDaylightCycle advance_time",
                "doEntityDrops entity_drops",
                "doImmediateRespawn immediate_respawn",
                "doInsomnia spawn_phantoms",
                "doLimitedCrafting limited_crafting",
                "doMobLoot mob_drops",
                "doMobSpawning spawn_mobs",
                "doPatrolSpawning spawn_patrols",
                "doTileDrops block_drops",
                "doTraderSpawning spawn_wandering_traders",
                "doVinesSpread spread_vines",
                "doWardenSpawning spawn_wardens",
                "doWeatherCycle advance_weather",
                "drowningDamage drowning_damage",
                "enderPearlsVanishOnDeath ender_pearls_vanish_on_death",
                "fallDamage fall_damage",
                "fireDamage fire_damage",
                "forgiveDeadPlayers forgive_dead_players",
                "freezeDamage freeze_damage",
                "globalSoundEvents global_sound_events",
                "keepInventory keep_inventory",
                "lavaSourceConversion lava_source_conversion",
                "logAdminCommands log_admin_commands",
                "maxCommandChainLength max_command_sequence_length",
                "maxEntityCramming max_entity_cramming",
                "mobExplosionDropDecay mob_explosion_drop_decay",
                "mobGriefing mob_griefing",
                "naturalRegeneration natural_health_regeneration",
                "playersSleepingPercentage players_sleeping_percentage",
                "projectilesCanBreakBlocks projectiles_can_break_blocks",
                "randomTickSpeed random_tick_speed",
                "reducedDebugInfo reduced_debug_info",
                "sendCommandFeedback send_command_feedback",
                "showDeathMessages show_death_messages",
                "snowAccumulationHeight max_snow_accumulation_height",
                "spawnRadius respawn_radius",
                "spectatorsGenerateChunks spectators_generate_chunks",
                "tntExplosionDropDecay tnt_explosion_drop_decay",
                "universalAnger universal_anger",
                "waterSourceConversion water_source_conversion"};
        for (String pair : names) {
            String[] name = pair.split(" ");
            TO_NEW.put(name[0], name[1]);
            TO_OLD.put(name[1], name[0]);
        }
    }

    private GameRuleNames() {}

    /** The command with a vanilla game rule spelled as {@code node} knows it; anything else unchanged. */
    static String forNode(String node, String command) {
        Matcher m = COMMAND.matcher(command);
        if (!m.matches()) return command;
        boolean old = node.startsWith("1.20") || node.startsWith("1.21.1-");
        String name = (old ? TO_OLD : TO_NEW).getOrDefault(m.group(2), m.group(2));
        return m.group(1) + name + m.group(3);
    }
}
