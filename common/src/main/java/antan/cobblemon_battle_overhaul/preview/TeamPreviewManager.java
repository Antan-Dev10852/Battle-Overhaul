package antan.cobblemon_battle_overhaul.preview;

import antan.cobblemon_battle_overhaul.config.ConfigManager;
import antan.cobblemon_battle_overhaul.network.TeamPreviewPayload;
import antan.cobblemon_battle_overhaul.rules.BattleSettings;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import antan.cobblemon_battle_overhaul.platform.Services;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

public final class TeamPreviewManager {
    public record Result(List<UUID> first, List<UUID> second) {
    }

    private static final class Session {
        UUID first;
        UUID second;
        BattleSettings settings;
        List<PreviewEntry> firstEntries;
        List<PreviewEntry> secondEntries;
        int pick;
        long expiresAt;
        List<UUID> firstOrder;
        List<UUID> secondOrder;
        Consumer<Result> done;
    }

    private static final Map<UUID, Session> BY_PLAYER = new HashMap<>();

    private TeamPreviewManager() {
    }

    public static void begin(ServerPlayer first, ServerPlayer second, BattleSettings settings,
                             List<PreviewEntry> firstEntries, List<PreviewEntry> secondEntries,
                             Consumer<Result> done) {
        Session session = new Session();
        session.first = first.getUUID();
        session.second = second.getUUID();
        session.settings = settings;
        session.firstEntries = firstEntries;
        session.secondEntries = secondEntries;
        session.pick = settings.teamSize;
        int timeout = ConfigManager.get().previewTimeoutSeconds;
        session.expiresAt = System.currentTimeMillis() + timeout * 1000L;
        session.done = done;
        BY_PLAYER.put(session.first, session);
        BY_PLAYER.put(session.second, session);
        send(first, second, session, firstEntries, secondEntries, timeout);
        send(second, first, session, secondEntries, firstEntries, timeout);
    }

    private static void send(ServerPlayer player, ServerPlayer other, Session session,
                             List<PreviewEntry> own, List<PreviewEntry> opposing, int timeout) {
        PreviewData data = new PreviewData();
        data.opponentName = other.getName().getString();
        data.pick = session.pick;
        data.timeoutSeconds = timeout;
        data.own = own;
        data.opponent = visible(opposing, session.settings);
        Services.NETWORK_SERVER.send(player, new TeamPreviewPayload(data.toJson()));
    }

    private static List<PreviewEntry> visible(List<PreviewEntry> entries, BattleSettings settings) {
        List<PreviewEntry> out = new ArrayList<>();
        for (PreviewEntry entry : entries) {
            PreviewEntry copy = new PreviewEntry();
            copy.species = entry.species;
            copy.dex = entry.dex;
            copy.form = entry.form;
            copy.shiny = entry.shiny;
            if (!settings.hideOpponentInfo) {
                copy.types = new ArrayList<>(entry.types);
                if (settings.showItems) {
                    copy.item = entry.item;
                    copy.itemId = entry.itemId;
                }
                if (settings.showAbilities) {
                    copy.ability = entry.ability;
                }
            }
            out.add(copy);
        }
        return out;
    }

    public static List<UUID> defaultOrder(List<PreviewEntry> entries, int pick) {
        List<UUID> order = new ArrayList<>();
        for (PreviewEntry entry : entries) {
            if (order.size() < pick) {
                order.add(UUID.fromString(entry.id));
            }
        }
        return order;
    }

    public static void submit(ServerPlayer player, List<UUID> order) {
        Session session = BY_PLAYER.get(player.getUUID());
        if (session == null) {
            player.sendSystemMessage(Component.literal("Your battle team selection is no longer active. The battle may have been cancelled or timed out.")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        boolean isFirst = session.first.equals(player.getUUID());
        List<PreviewEntry> entries = isFirst ? session.firstEntries : session.secondEntries;
        Set<String> allowed = new HashSet<>();
        for (PreviewEntry entry : entries) {
            allowed.add(entry.id);
        }
        if (order == null || order.size() != session.pick) {
            player.sendSystemMessage(Component.literal("You must select exactly " + session.pick + " Pokémon for this battle.")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        Set<UUID> distinct = new HashSet<>(order);
        if (distinct.size() != order.size()) {
            player.sendSystemMessage(Component.literal("Each Pokémon can only be selected once. Remove duplicate selections.")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        for (UUID id : order) {
            if (!allowed.contains(id.toString())) {
                player.sendSystemMessage(Component.literal("One of your selected Pokémon is no longer available in your party. Reopen the preview and choose again.")
                        .withStyle(ChatFormatting.RED));
                return;
            }
        }
        if (isFirst) {
            session.firstOrder = new ArrayList<>(order);
        } else {
            session.secondOrder = new ArrayList<>(order);
        }
        player.sendSystemMessage(Component.literal("Team confirmed. Waiting for your opponent.").withStyle(ChatFormatting.YELLOW));
        if (session.firstOrder != null && session.secondOrder != null) {
            complete(session);
        }
    }

    private static void complete(Session session) {
        BY_PLAYER.remove(session.first);
        BY_PLAYER.remove(session.second);
        session.done.accept(new Result(session.firstOrder, session.secondOrder));
    }

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 20 != 0 || BY_PLAYER.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        for (Session session : new ArrayList<>(new HashSet<>(BY_PLAYER.values()))) {
            if (session.expiresAt < now) {
                if (session.firstOrder == null) {
                    session.firstOrder = defaultOrder(session.firstEntries, session.pick);
                }
                if (session.secondOrder == null) {
                    session.secondOrder = defaultOrder(session.secondEntries, session.pick);
                }
                complete(session);
            }
        }
    }

    public static void cancel(UUID id, MinecraftServer server) {
        Session session = BY_PLAYER.get(id);
        if (session == null) {
            return;
        }
        BY_PLAYER.remove(session.first);
        BY_PLAYER.remove(session.second);
        UUID otherId = session.first.equals(id) ? session.second : session.first;
        ServerPlayer other = server.getPlayerList().getPlayer(otherId);
        if (other != null) {
            other.sendSystemMessage(Component.literal("The battle was cancelled because your opponent left.").withStyle(ChatFormatting.YELLOW));
        }
    }
}
