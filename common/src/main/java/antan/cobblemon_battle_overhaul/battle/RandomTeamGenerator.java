package antan.cobblemon_battle_overhaul.battle;

import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.api.storage.party.PlayerPartyStore;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.pokemon.Species;
import antan.cobblemon_battle_overhaul.config.BattleConfig;
import antan.cobblemon_battle_overhaul.config.ConfigManager;
import antan.cobblemon_battle_overhaul.preview.PreviewEntry;
import antan.cobblemon_battle_overhaul.rules.BattleSettings;
import antan.cobblemon_battle_overhaul.rules.Names;
import antan.cobblemon_battle_overhaul.rules.TeamMember;
import antan.cobblemon_battle_overhaul.rules.TeamValidator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;

public final class RandomTeamGenerator {
    public record GeneratedTeam(PlayerPartyStore party, List<java.util.UUID> order, List<PreviewEntry> preview) {
    }

    private RandomTeamGenerator() {
    }

    public static GeneratedTeam generate(ServerPlayer player, BattleSettings settings) {
        BattleConfig config = ConfigManager.get();
        List<Species> candidates = new ArrayList<>(PokemonSpecies.getImplemented());
        if (candidates.isEmpty()) {
            throw new IllegalStateException("Cobblemon has no implemented Pokémon species available.");
        }
        Set<String> bannedSpecies = Names.keySet(settings.bannedSpecies);
        bannedSpecies.addAll(Names.keySet(config.bannedSpecies));
        Set<String> allowedSpecies = Names.keySet(config.allowedSpecies);
        int level = settings.normalizeLevel > 0 ? settings.normalizeLevel
                : settings.levelCap > 0 ? settings.levelCap : config.randomTeamLevel;
        if (settings.littleCup && settings.normalizeLevel == 0) {
            level = Math.min(level, 5);
        }
        if (settings.maxTotalLevel > 0 && settings.normalizeLevel == 0) {
            level = Math.min(level, Math.max(1, settings.maxTotalLevel / settings.teamSize));
        }
        int teamSize = settings.teamSize;

        for (int attempt = 0; attempt < 24; attempt++) {
            Collections.shuffle(candidates);
            PlayerPartyStore party = new PlayerPartyStore(player.getUUID());
            List<java.util.UUID> order = new ArrayList<>();
            List<TeamMember> members = new ArrayList<>();
            List<PreviewEntry> preview = new ArrayList<>();
            Set<String> usedSpecies = new HashSet<>();
            int slot = 0;

            for (Species species : candidates) {
                if (slot >= teamSize) {
                    break;
                }
                String speciesKey = Names.key(species.getName());
                if (speciesKey.isEmpty() || bannedSpecies.contains(speciesKey)) {
                    continue;
                }
                if (!allowedSpecies.isEmpty() && !allowedSpecies.contains(speciesKey)) {
                    continue;
                }
                if ((!settings.allowDuplicateSpecies || settings.speciesClause) && usedSpecies.contains(speciesKey)) {
                    continue;
                }
                Set<String> labels = Names.keySet(species.getLabels());
                if ((!settings.allowLegendary && labels.contains("legendary"))
                        || (!settings.allowMythical && labels.contains("mythical"))
                        || (!settings.allowParadox && labels.contains("paradox"))) {
                    continue;
                }

                try {
                    String properties = "species=" + species.getResourceIdentifier() + " level=" + level;
                    Pokemon pokemon = PokemonProperties.Companion.parse(properties).create();
                    pokemon.teachLearnableMoves(false);
                    List<String> movePool = new ArrayList<>();
                    Set<String> bannedMoves = Names.keySet(settings.bannedMoves);
                    bannedMoves.addAll(Names.keySet(config.bannedMoves));
                    for (var move : pokemon.getAllAccessibleMoves()) {
                        String moveName = move.getName();
                        String moveKey = Names.key(moveName);
                        if (!moveKey.isEmpty() && !bannedMoves.contains(moveKey)) {
                            movePool.add(moveName);
                        }
                    }
                    if (movePool.size() < 4) {
                        continue;
                    }
                    Collections.shuffle(movePool);
                    List<String> moves = new ArrayList<>(movePool.subList(0, 4));
                    PokemonProperties.Companion.parse("moves=" + String.join(",", moves)).apply(pokemon);
                    if (settings.allowHeldItems) {
                        applyRandomHeldItem(pokemon, config, members, settings);
                    }
                    pokemon.heal();
                    TeamMember member = CobblemonBackend.member(pokemon);
                    members.add(member);
                    if (!TeamValidator.validate(members, settings, config).stream()
                            .filter(error -> !error.startsWith("Team needs at least "))
                            .toList().isEmpty()) {
                        members.remove(members.size() - 1);
                        continue;
                    }
                    party.set(slot++, pokemon);
                    order.add(pokemon.getUuid());
                    usedSpecies.add(speciesKey);
                    preview.add(preview(pokemon));
                } catch (RuntimeException ignored) {
                }
            }

            if (slot == teamSize && TeamValidator.validate(members, settings, config).isEmpty()) {
                return new GeneratedTeam(party, List.copyOf(order), List.copyOf(preview));
            }
        }
        throw new IllegalStateException("Could not generate a legal random team for the selected battle rules. Check the species, move and ability restrictions.");
    }

    private static void applyRandomHeldItem(Pokemon pokemon, BattleConfig config, List<TeamMember> members,
                                            BattleSettings settings) {
        Set<String> banned = Names.keySet(config.bannedItems);
        banned.addAll(Names.keySet(settings.bannedItems));
        Set<String> allowed = Names.keySet(config.randomBattleItems);
        Map<String, Integer> used = new HashMap<>();
        for (TeamMember member : members) {
            String key = Names.key(member.heldItem());
            if (!key.isEmpty()) {
                used.merge(key, 1, Integer::sum);
            }
        }
        List<Item> available = new ArrayList<>();
        for (ResourceLocation id : BuiltInRegistries.ITEM.keySet()) {
            String key = Names.key(id.getPath());
            int count = used.getOrDefault(key, 0);
            if (!allowed.contains(key) || banned.contains(key)
                    || ((!settings.allowDuplicateItems || settings.itemClause) && count > 0)
                    || (settings.doubleItemClause && count >= 2)) {
                continue;
            }
            Item item = BuiltInRegistries.ITEM.get(id);
            if (item != Items.AIR) {
                available.add(item);
            }
        }
        if (!available.isEmpty()) {
            Collections.shuffle(available);
            pokemon.swapHeldItem(new ItemStack(available.get(0)), true, false);
        }
    }

    private static PreviewEntry preview(Pokemon pokemon) {
        PreviewEntry entry = new PreviewEntry();
        entry.id = pokemon.getUuid().toString();
        entry.species = pokemon.getSpecies().getName();
        entry.level = pokemon.getLevel();
        pokemon.getTypes().forEach(type -> entry.types.add(type.getName()));
        entry.ability = pokemon.getAbility().getName();
        entry.item = pokemon.heldItem().isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(pokemon.heldItem().getItem()).getPath();
        entry.itemId = pokemon.heldItem().isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(pokemon.heldItem().getItem()).toString();
        entry.dex = pokemon.getSpecies().getNationalPokedexNumber();
        entry.form = pokemon.getForm().getName();
        entry.shiny = pokemon.getShiny();
        return entry;
    }
}
