package antan.cobblemon_battle_overhaul.battle;

import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.cobblemon.mod.common.api.moves.Move;
import com.cobblemon.mod.common.api.types.ElementalType;
import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.util.PlayerExtensionsKt;
import antan.cobblemon_battle_overhaul.preview.PreviewEntry;
import antan.cobblemon_battle_overhaul.preview.TeamPreviewManager;
import antan.cobblemon_battle_overhaul.rules.BattleFormat;
import antan.cobblemon_battle_overhaul.rules.BattleSettings;
import antan.cobblemon_battle_overhaul.rules.Capabilities;
import antan.cobblemon_battle_overhaul.rules.TeamMember;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import kotlin.Unit;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;

public class CobblemonBackend implements BattleBackend {
    private static final Capabilities CAPABILITIES = new Capabilities(
            Set.of(BattleFormat.NORMAL, BattleFormat.SINGLE, BattleFormat.DOUBLE),
            true, false, false, true, true, true, true, true, false, true);

    public static void registerEvents() {
        CobblemonEvents.BATTLE_STARTED_PRE.subscribe(Priority.NORMAL, event -> {
            BattleLauncher.onBattleStarting(event.getBattle());
            return Unit.INSTANCE;
        });
        CobblemonEvents.BATTLE_STARTED_POST.subscribe(Priority.NORMAL, event -> {
            BattleLauncher.onBattleStarted(event.getBattle());
            return Unit.INSTANCE;
        });
        CobblemonEvents.BATTLE_ENDED.subscribe(Priority.NORMAL, event -> {
            BattleLauncher.onEnded(event.getBattle());
            return Unit.INSTANCE;
        });
    }

    @Override
    public Capabilities capabilities() {
        return CAPABILITIES;
    }

    @Override
    public boolean isInBattle(ServerPlayer player) {
        return PlayerExtensionsKt.isInBattle(player);
    }

    @Override
    public Optional<List<TeamMember>> teamOf(ServerPlayer player) {
        List<TeamMember> members = new ArrayList<>();
        for (Pokemon pokemon : PlayerExtensionsKt.party(player).toGappyList()) {
            if (pokemon != null && !pokemon.isFainted()) {
                members.add(member(pokemon));
            }
        }
        return Optional.of(members);
    }

    @Override
    public void start(ServerPlayer first, ServerPlayer second, BattleSettings settings) {
        if (settings.randomTeams) {
            settings.teamPreview = false;
            BattleLauncher.schedule(first, second, settings, List.of(), List.of());
            return;
        }
        List<PreviewEntry> firstEntries = entries(first);
        List<PreviewEntry> secondEntries = entries(second);
        if (settings.teamPreview) {
            TeamPreviewManager.begin(first, second, settings, firstEntries, secondEntries, result ->
                    BattleLauncher.schedule(first, second, settings, result.first(), result.second()));
            return;
        }
        BattleLauncher.schedule(first, second, settings,
                TeamPreviewManager.defaultOrder(firstEntries, settings.teamSize),
                TeamPreviewManager.defaultOrder(secondEntries, settings.teamSize));
    }

    @Override
    public List<PreviewEntry> partyOverview(ServerPlayer player) {
        List<PreviewEntry> overview = new ArrayList<>();
        for (Pokemon pokemon : PlayerExtensionsKt.party(player).toGappyList()) {
            if (pokemon != null) {
                overview.add(entry(pokemon));
            }
        }
        return overview;
    }

    private static List<PreviewEntry> entries(ServerPlayer player) {
        List<PreviewEntry> entries = new ArrayList<>();
        for (Pokemon pokemon : PlayerExtensionsKt.party(player).toGappyList()) {
            if (pokemon != null && !pokemon.isFainted()) {
                entries.add(entry(pokemon));
            }
        }
        return entries;
    }

    private static PreviewEntry entry(Pokemon pokemon) {
        PreviewEntry entry = new PreviewEntry();
        entry.id = pokemon.getUuid().toString();
        entry.species = pokemon.getSpecies().getName();
        entry.level = pokemon.getLevel();
        for (ElementalType type : pokemon.getTypes()) {
            entry.types.add(type.getName());
        }
        entry.item = itemName(pokemon);
        entry.ability = pokemon.getAbility().getName();
        entry.fainted = pokemon.isFainted();
        entry.dex = pokemon.getSpecies().getNationalPokedexNumber();
        entry.form = pokemon.getForm().getName();
        entry.shiny = pokemon.getShiny();
        entry.itemId = itemId(pokemon);
        return entry;
    }

    static TeamMember member(Pokemon pokemon) {
        List<String> types = new ArrayList<>();
        for (ElementalType type : pokemon.getTypes()) {
            types.add(type.getName());
        }
        Set<String> labels = new HashSet<>(pokemon.getSpecies().getLabels());
        labels.addAll(pokemon.getForm().getLabels());
        List<String> moves = new ArrayList<>();
        for (Move move : pokemon.getMoveSet().getMoves()) {
            moves.add(move.getName());
        }
        return new TeamMember(pokemon.getSpecies().getName(), types, pokemon.getAbility().getName(),
                itemName(pokemon), pokemon.getLevel(), moves, labels,
                !pokemon.getForm().getEvolutions().isEmpty(), pokemon.getForm().getPreEvolution() != null);
    }

    private static String itemId(Pokemon pokemon) {
        ItemStack stack = pokemon.heldItem();
        return stack.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    private static String itemName(Pokemon pokemon) {
        ItemStack stack = pokemon.heldItem();
        return stack.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
    }

    static UUID idOf(Pokemon pokemon) {
        return pokemon.getUuid();
    }
}
