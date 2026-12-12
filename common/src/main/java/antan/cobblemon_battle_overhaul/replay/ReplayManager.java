package antan.cobblemon_battle_overhaul.replay;

import com.cobblemon.mod.common.api.battles.model.PokemonBattle;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import antan.cobblemon_battle_overhaul.preview.PreviewEntry;
import antan.cobblemon_battle_overhaul.battle.EloManager;
import antan.cobblemon_battle_overhaul.rules.Names;
import antan.cobblemon_battle_overhaul.io.AtomicFiles;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ReplayManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("cobblemon_battle_overhaul/replays");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type LIST_TYPE = new TypeToken<List<BattleReplay>>() { }.getType();
    private static final int MAX_REPLAYS = 100;
    private static final int MAX_LOG_LINES = 2000;
    private static final int MAX_LINE_LENGTH = 300;
    private static final java.util.regex.Pattern UUID_PATTERN = java.util.regex.Pattern.compile(
            "(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    private static Path loadedPath;
    private static List<BattleReplay> replays = new ArrayList<>();

    private ReplayManager() {
    }

    private static Path path(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("battle_replays.json");
    }

    private static synchronized void ensureLoaded(MinecraftServer server) {
        Path target = path(server);
        if (target.equals(loadedPath)) {
            return;
        }
        loadedPath = target;
        replays = new ArrayList<>();
        if (!Files.exists(target)) {
            return;
        }
        try {
            List<BattleReplay> loaded = GSON.fromJson(Files.readString(target), LIST_TYPE);
            boolean migrated = false;
            if (loaded != null) {
                for (BattleReplay replay : loaded) {
                    if (replay == null || replay.id == null || replay.id.isBlank()) continue;
                    migrated |= resolveLegacyIdentity(server, replay);
                    migrated |= migratePokemonNames(replay);
                    replays.add(replay);
                }
            }
            sortAndTrim();
            if (migrated) save(server);
        } catch (IOException | RuntimeException exception) {
            LOGGER.error("Could not load battle replays from {}", target, exception);
        }
    }

    public static synchronized void record(MinecraftServer server, PokemonBattle battle,
                                            UUID firstPlayerId, UUID secondPlayerId, UUID winnerId,
                                            String firstPlayer, String secondPlayer,
                                            String format, String winner,
                                            List<PreviewEntry> firstTeam, List<PreviewEntry> secondTeam,
                                            long startedAt) {
        if (server == null || battle == null) {
            return;
        }
        ensureLoaded(server);
        BattleReplay replay = new BattleReplay();
        replay.id = battle.getBattleId().toString();
        replay.firstPlayerId = firstPlayerId == null ? "" : firstPlayerId.toString();
        replay.secondPlayerId = secondPlayerId == null ? "" : secondPlayerId.toString();
        replay.winnerId = winnerId == null ? "" : winnerId.toString();
        replay.firstPlayer = resolveName(server, firstPlayerId, firstPlayer);
        replay.secondPlayer = resolveName(server, secondPlayerId, secondPlayer);
        replay.format = clean(format, "Normal", 64);
        replay.winner = winnerId == null ? "Draw" : resolveName(server, winnerId, winner);
        long endedAt = System.currentTimeMillis();
        replay.playedAt = Math.max(0L, endedAt);
        replay.durationSeconds = (int) Math.max(0L,
                Math.min(Integer.MAX_VALUE, (endedAt - startedAt) / 1000L));
        replay.turns = Math.max(0, battle.getTurn());

        copyLog(battle.getShowdownMessages(), replay.log);
        if (replay.log.isEmpty()) {
            copyLog(battle.getBattleLog(), replay.log);
        }

        Set<String> firstRevealed = revealedSpecies(replay.log, "p1");
        Set<String> secondRevealed = revealedSpecies(replay.log, "p2");
        Set<String> publicPokemonIds = pokemonIdsInLog(replay.log);
        replay.pokemonNames.putAll(publicPokemonNames(firstTeam, firstRevealed, publicPokemonIds));
        replay.pokemonNames.putAll(publicPokemonNames(secondTeam, secondRevealed, publicPokemonIds));
        replay.pokemonOwners.putAll(publicPokemonOwners(firstTeam, firstRevealed, publicPokemonIds, replay.firstPlayer));
        replay.pokemonOwners.putAll(publicPokemonOwners(secondTeam, secondRevealed, publicPokemonIds, replay.secondPlayer));
        replay.pokemonNames.putAll(pokemonNamesFromLog(replay.log));
        replay.pokemonOwners.putAll(pokemonOwnersFromLog(replay.log, replay.firstPlayer, replay.secondPlayer));
        replay.firstTeam.addAll(safeTeam(firstTeam, firstRevealed));
        replay.secondTeam.addAll(safeTeam(secondTeam, secondRevealed));
        if (replay.log.isEmpty()) {
            replay.log.add("Battle completed, but Cobblemon did not expose a battle log for this match.");
        }
        replays.removeIf(existing -> replay.id.equals(existing.id));
        replays.add(replay);
        sortAndTrim();
        save(server);
    }

    public static synchronized int size(MinecraftServer server) {
        ensureLoaded(server);
        return replays.size();
    }

    public static synchronized List<BattleReplay> latest(MinecraftServer server, int offset, int limit) {
        ensureLoaded(server);
        int start = Math.max(0, Math.min(offset, replays.size()));
        int end = Math.max(start, Math.min(replays.size(), start + Math.max(0, limit)));
        return new ArrayList<>(replays.subList(start, end));
    }

    public static synchronized BattleReplay find(MinecraftServer server, String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        ensureLoaded(server);
        for (BattleReplay replay : replays) {
            if (id.equals(replay.id)) {
                return replay;
            }
        }
        return null;
    }

    private static String resolveName(MinecraftServer server, UUID playerId, String fallback) {
        if (playerId != null && server != null) {
            ServerPlayer online = server.getPlayerList().getPlayer(playerId);
            if (online != null) {
                String name = online.getName().getString();
                EloManager.rememberName(playerId, name);
                return clean(name, "Player", 64);
            }
            String known = EloManager.knownName(playerId);
            if (known != null && !known.isBlank()) return clean(known, "Player", 64);
        }
        String value = fallback == null ? "" : fallback.trim();
        UUID parsed = parseUuid(value);
        if (parsed != null) {
            String known = EloManager.knownName(parsed);
            if (known != null && !known.isBlank()) return clean(known, "Player", 64);
            return "Player " + parsed.toString().substring(0, 8);
        }
        return clean(value, "Player", 64);
    }

    private static boolean resolveLegacyIdentity(MinecraftServer server, BattleReplay replay) {
        String firstBefore = replay.firstPlayer;
        String secondBefore = replay.secondPlayer;
        String winnerBefore = replay.winner;
        UUID firstId = parseUuid(replay.firstPlayerId);
        UUID secondId = parseUuid(replay.secondPlayerId);
        UUID winnerId = parseUuid(replay.winnerId);
        if (firstId == null) firstId = parseUuid(replay.firstPlayer);
        if (secondId == null) secondId = parseUuid(replay.secondPlayer);
        if (winnerId == null) winnerId = parseUuid(replay.winner);
        if (firstId != null) replay.firstPlayerId = firstId.toString();
        if (secondId != null) replay.secondPlayerId = secondId.toString();
        if (winnerId != null) replay.winnerId = winnerId.toString();
        if (firstId != null) replay.firstPlayer = resolveName(server, firstId, replay.firstPlayer);
        if (secondId != null) replay.secondPlayer = resolveName(server, secondId, replay.secondPlayer);
        if (winnerId != null) replay.winner = resolveName(server, winnerId, replay.winner);
        return !java.util.Objects.equals(firstBefore, replay.firstPlayer)
                || !java.util.Objects.equals(secondBefore, replay.secondPlayer)
                || !java.util.Objects.equals(winnerBefore, replay.winner);
    }

    private static UUID parseUuid(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return UUID.fromString(value.trim());
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static void copyLog(List<String> source, List<String> target) {
        if (source == null) return;
        for (String raw : source) {
            if (target.size() >= MAX_LOG_LINES) break;
            if (raw == null || raw.isBlank()) continue;
            String[] lines = raw.split("\\R", -1);
            if (lines.length == 0 || "sideupdate".equalsIgnoreCase(lines[0].trim())) {
                continue;
            }
            int index = "update".equalsIgnoreCase(lines[0].trim()) ? 1 : 0;
            while (index < lines.length && target.size() < MAX_LOG_LINES) {
                String line = lines[index++];
                if (line == null || line.isBlank() || isInternalLogLine(line)) continue;

                if (line.startsWith(">") || line.startsWith("|request|") || line.startsWith("|inactive|")) continue;
                if (line.startsWith("|split|")) {
                    if (index + 1 < lines.length) {
                        line = lines[index++];
                        index++;
                    } else {
                        break;
                    }
                    if (line == null || line.isBlank() || isInternalLogLine(line)
                            || line.startsWith("|request|") || line.startsWith("|inactive|")) continue;
                }
                String trimmed = line.length() > MAX_LINE_LENGTH
                        ? line.substring(0, MAX_LINE_LENGTH) : line;
                target.add(trimmed);
            }
        }
    }

    private static boolean isInternalLogLine(String line) {
        String value = line.trim().toLowerCase(Locale.ROOT);
        return value.startsWith("pp_update") || value.startsWith("|pp_update|")
                || value.startsWith("t: ") || value.matches("t:\\s*\\d+")
                || "upkeep".equals(value) || "sideupdate".equals(value)
                || value.startsWith("|request|") || value.startsWith("|inactive|");
    }

    private static Set<String> revealedSpecies(List<String> publicLog, String side) {
        Set<String> revealed = new HashSet<>();
        if (publicLog == null) return revealed;
        for (String line : publicLog) {
            if (line == null || !line.startsWith("|")) continue;
            String[] parts = line.split("\\|", -1);
            if (parts.length < 4) continue;
            String event = parts[1];
            if ("poke".equals(event) && side.equalsIgnoreCase(parts[2])) {
                addSpeciesKey(revealed, parts[3]);
            } else if ("switch".equals(event) || "drag".equals(event) || "replace".equals(event)
                    || "detailschange".equals(event) || "-formechange".equals(event)) {
                String actor = parts[2];
                int colon = actor.indexOf(':');
                if (colon <= 0 || !actor.substring(0, colon).trim().toLowerCase(Locale.ROOT).startsWith(side)) continue;
                addSpeciesKey(revealed, parts[3]);
            }
        }
        return revealed;
    }

    private static Map<String, String> publicPokemonNames(List<PreviewEntry> source, Set<String> revealed,
                                                            Set<String> publicIds) {
        Map<String, String> names = new LinkedHashMap<>();
        if (source == null) return names;
        for (PreviewEntry entry : source) {
            if (entry == null || entry.id == null || entry.id.isBlank()
                    || entry.species == null || entry.species.isBlank()) continue;
            String speciesKey = Names.key(entry.species);
            String formKey = Names.key(entry.form);
            boolean baseRevealed = revealed != null && (revealed.contains(speciesKey)
                    || (!formKey.isEmpty() && revealed.stream().anyMatch(key -> key.startsWith(speciesKey))));
            boolean exactFormRevealed = !formKey.isEmpty() && revealed != null
                    && (revealed.contains(speciesKey + formKey)
                    || revealed.contains(Names.key(entry.species + "-" + entry.form)));
            String id = normalizePokemonId(entry.id);
            if (!baseRevealed && !exactFormRevealed && (publicIds == null || !publicIds.contains(id))) continue;
            String name = clean(entry.species, "Pokémon", 64);
            if (exactFormRevealed && entry.form != null && !entry.form.isBlank()) {
                name += " (" + clean(entry.form, "", 40) + ")";
            }
            names.put(id, name);
        }
        return names;
    }

    private static Map<String, String> publicPokemonOwners(List<PreviewEntry> source, Set<String> revealed,
                                                             Set<String> publicIds, String owner) {
        Map<String, String> owners = new LinkedHashMap<>();
        if (owner == null || owner.isBlank()) return owners;
        for (String id : publicPokemonNames(source, revealed, publicIds).keySet()) {
            owners.put(id, clean(owner, "Player", 64));
        }
        return owners;
    }

    private static Set<String> pokemonIdsInLog(List<String> log) {
        Set<String> ids = new HashSet<>();
        if (log == null) return ids;
        for (String line : log) {
            if (line == null) continue;
            java.util.regex.Matcher matcher = UUID_PATTERN.matcher(line);
            while (matcher.find()) ids.add(normalizePokemonId(matcher.group()));
        }
        return ids;
    }

    private static Map<String, String> pokemonNamesFromLog(List<String> log) {
        Map<String, String> names = new LinkedHashMap<>();
        if (log == null) return names;
        for (String line : log) {
            if (line == null || !line.startsWith("|")) continue;
            String[] parts = line.split("\\|", -1);
            if (parts.length < 4) continue;
            String event = parts[1];
            if (!("switch".equals(event) || "drag".equals(event) || "replace".equals(event)
                    || "detailschange".equals(event) || "-formechange".equals(event))) continue;
            String actor = parts[2];
            int colon = actor.indexOf(':');
            String id = colon >= 0 ? actor.substring(colon + 1).trim() : actor.trim();
            String species = speciesFromDetails(parts[3]);
            if (id.isBlank() || species.isBlank()) continue;
            names.put(normalizePokemonId(id), clean(species, "Pokémon", 64));
        }
        return names;
    }

    private static Map<String, String> pokemonOwnersFromLog(List<String> log, String firstPlayer, String secondPlayer) {
        Map<String, String> owners = new LinkedHashMap<>();
        if (log == null) return owners;
        for (String line : log) {
            if (line == null || !line.startsWith("|")) continue;
            String[] parts = line.split("\\|", -1);
            if (parts.length < 4) continue;
            String event = parts[1];
            if (!("switch".equals(event) || "drag".equals(event) || "replace".equals(event)
                    || "detailschange".equals(event) || "-formechange".equals(event))) continue;
            String actor = parts[2];
            int colon = actor.indexOf(':');
            if (colon <= 0) continue;
            String side = actor.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            String owner = side.startsWith("p1") ? firstPlayer : side.startsWith("p2") ? secondPlayer : "";
            if (owner == null || owner.isBlank()) continue;
            String id = normalizePokemonId(actor.substring(colon + 1));
            if (!id.isBlank()) owners.put(id, clean(owner, "Player", 64));
        }
        return owners;
    }

    private static boolean migratePokemonNames(BattleReplay replay) {
        boolean changed = replay.pokemonNames == null || replay.pokemonOwners == null;
        if (replay.pokemonNames == null) replay.pokemonNames = new LinkedHashMap<>();
        if (replay.pokemonOwners == null) replay.pokemonOwners = new LinkedHashMap<>();
        Map<String, String> fromLog = pokemonNamesFromLog(replay.log);
        for (Map.Entry<String, String> entry : fromLog.entrySet()) {
            if (!replay.pokemonNames.containsKey(entry.getKey())) {
                replay.pokemonNames.put(entry.getKey(), entry.getValue());
                changed = true;
            }
        }
        Map<String, String> ownersFromLog = pokemonOwnersFromLog(replay.log, replay.firstPlayer, replay.secondPlayer);
        for (Map.Entry<String, String> entry : ownersFromLog.entrySet()) {
            if (!replay.pokemonOwners.containsKey(entry.getKey())) {
                replay.pokemonOwners.put(entry.getKey(), entry.getValue());
                changed = true;
            }
        }
        return changed;
    }

    private static String speciesFromDetails(String raw) {
        if (raw == null || raw.isBlank()) return "";
        String value = raw.trim();
        int comma = value.indexOf(',');
        if (comma >= 0) value = value.substring(0, comma).trim();
        return value;
    }

    private static String normalizePokemonId(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static void addSpeciesKey(Set<String> revealed, String raw) {
        if (raw == null) return;
        String species = raw.trim();
        int comma = species.indexOf(',');
        if (comma >= 0) species = species.substring(0, comma);
        String key = Names.key(species);
        if (!key.isEmpty()) revealed.add(key);
    }

    private static List<PreviewEntry> safeTeam(List<PreviewEntry> source, Set<String> revealed) {
        List<PreviewEntry> copy = new ArrayList<>();
        if (source != null && revealed != null && !revealed.isEmpty()) {
            for (PreviewEntry entry : source) {
                if (entry == null || entry.species == null || entry.species.isBlank() || copy.size() >= 6) continue;
                String speciesKey = Names.key(entry.species);
                String formKey = Names.key(entry.form);
                Set<String> formKeys = new HashSet<>();
                if (!formKey.isEmpty()) {
                    formKeys.add(speciesKey + formKey);
                    formKeys.add(Names.key(entry.species + "-" + entry.form));

                    switch (formKey) {
                        case "alolan" -> formKeys.add(speciesKey + "alola");
                        case "galarian" -> formKeys.add(speciesKey + "galar");
                        case "hisuian" -> formKeys.add(speciesKey + "hisui");
                        case "paldean" -> formKeys.add(speciesKey + "paldea");
                        case "alola" -> formKeys.add(speciesKey + "alolan");
                        case "galar" -> formKeys.add(speciesKey + "galarian");
                        case "hisui" -> formKeys.add(speciesKey + "hisuian");
                        case "paldea" -> formKeys.add(speciesKey + "paldean");
                    }
                }
                boolean baseSpeciesRevealed = revealed.contains(speciesKey)
                        || (!formKey.isEmpty() && revealed.stream().anyMatch(key -> key.startsWith(speciesKey)));
                boolean exactFormRevealed = !formKey.isEmpty() && formKeys.stream().anyMatch(revealed::contains);
                if (!baseSpeciesRevealed && !exactFormRevealed) continue;
                PreviewEntry clean = new PreviewEntry();

                clean.id = "";
                clean.species = clean(entry.species, "Pokémon", 64);
                clean.dex = Math.max(0, entry.dex);
                clean.form = exactFormRevealed ? clean(entry.form, "", 64) : "";
                clean.shiny = false;
                clean.level = Math.max(1, Math.min(100, entry.level));
                clean.types = new ArrayList<>();
                clean.item = "";
                clean.itemId = "";
                clean.ability = "";
                copy.add(clean);
            }
        }
        return copy;
    }

    private static String clean(String value, String fallback, int max) {
        if (value == null || value.isBlank()) return fallback;
        String result = value.replaceAll("[\\p{Cntrl}]", "").trim();
        return result.isEmpty() ? fallback : result.substring(0, Math.min(max, result.length()));
    }

    private static void sortAndTrim() {
        replays.sort(Comparator.comparingLong((BattleReplay replay) -> replay.playedAt).reversed());
        if (replays.size() > MAX_REPLAYS) {
            replays = new ArrayList<>(replays.subList(0, MAX_REPLAYS));
        }
    }

    private static void save(MinecraftServer server) {
        Path target = path(server);
        try {
            AtomicFiles.writeString(target, GSON.toJson(replays));
        } catch (IOException exception) {
            LOGGER.error("Could not save battle replays to {}", target, exception);
        }
    }
}
