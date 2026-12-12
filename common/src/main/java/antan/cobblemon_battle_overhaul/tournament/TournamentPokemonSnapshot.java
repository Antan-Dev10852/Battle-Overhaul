package antan.cobblemon_battle_overhaul.tournament;

import com.cobblemon.mod.common.pokemon.Pokemon;
import com.cobblemon.mod.common.util.PlayerExtensionsKt;
import antan.cobblemon_battle_overhaul.CobblemonBattleOverhaul;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerPlayer;

public final class TournamentPokemonSnapshot {
    private static final int PARTY_SIZE = 6;

    private TournamentPokemonSnapshot() { }

    public static List<String> capture(ServerPlayer player) {
        List<String> snapshot = new ArrayList<>(PARTY_SIZE);
        var party = PlayerExtensionsKt.party(player);
        Object registryAccess = player.level().registryAccess();
        for (int slot = 0; slot < PARTY_SIZE; slot++) {
            Pokemon pokemon = party.get(slot);
            snapshot.add(pokemon == null ? "" : save(pokemon, registryAccess));
        }
        return snapshot;
    }

    public static boolean restore(ServerPlayer player, List<String> snapshot) {
        if (snapshot == null || snapshot.size() != PARTY_SIZE) return false;
        var party = PlayerExtensionsKt.party(player);
        Object registryAccess = player.level().registryAccess();
        try {
            for (int slot = 0; slot < PARTY_SIZE; slot++) {
                String encoded = snapshot.get(slot);
                Pokemon pokemon = encoded == null || encoded.isBlank() ? null : load(encoded, registryAccess);
                party.set(slot, pokemon);
            }
            return true;
        } catch (Exception exception) {
            CobblemonBattleOverhaul.LOGGER.error("Could not restore tournament team for {}", player.getUUID(), exception);
            return false;
        }
    }

    private static String save(Pokemon pokemon, Object registryAccess) {
        try {
            CompoundTag nbt = new CompoundTag();
            Method method = findSaveMethod(pokemon.getClass(), registryAccess);
            Object result = switch (method.getParameterCount()) {
                case 0 -> method.invoke(pokemon);
                case 1 -> method.invoke(pokemon, nbt);
                case 2 -> method.invoke(pokemon, registryAccess, nbt);
                default -> throw new NoSuchMethodException(method.toString());
            };
            if (result instanceof CompoundTag compound) nbt = compound;
            else if (result instanceof String value) return value;
            return nbt.toString();
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not serialize Cobblemon Pokémon using registry-aware NBT", exception);
        }
    }

    private static Pokemon load(String encoded, Object registryAccess) throws Exception {
        CompoundTag nbt = TagParser.parseTag(encoded);
        Constructor<Pokemon> constructor = Pokemon.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        Pokemon pokemon = constructor.newInstance();
        List<Method> candidates = allMethods(Pokemon.class).stream()
                .filter(method -> !Modifier.isStatic(method.getModifiers())
                        && method.getName().toLowerCase().contains("load")
                        && acceptsNbt(method, registryAccess))
                .sorted((first, second) -> Integer.compare(loadRank(second), loadRank(first)))
                .toList();
        if (!candidates.isEmpty()) {
            Method method = candidates.get(0);
            method.setAccessible(true);
            if (method.getParameterCount() == 2) method.invoke(pokemon, registryAccess, nbt);
            else method.invoke(pokemon, nbt);
            return pokemon;
        }
        List<Method> staticLoaders = allMethods(Pokemon.class).stream()
                .filter(method -> Modifier.isStatic(method.getModifiers())
                        && Pokemon.class.isAssignableFrom(method.getReturnType())
                        && method.getName().toLowerCase().contains("load")
                        && acceptsNbt(method, registryAccess))
                .sorted((first, second) -> Integer.compare(loadRank(second), loadRank(first)))
                .toList();
        if (!staticLoaders.isEmpty()) {
            Method method = staticLoaders.get(0);
            method.setAccessible(true);
            return (Pokemon) (method.getParameterCount() == 2
                    ? method.invoke(null, registryAccess, nbt) : method.invoke(null, nbt));
        }
        throw new NoSuchMethodException("No compatible Cobblemon Pokémon NBT loader was found");
    }

    private static Method findSaveMethod(Class<?> type, Object registryAccess) throws NoSuchMethodException {
        List<Method> candidates = allMethods(type).stream()
                .filter(method -> !Modifier.isStatic(method.getModifiers())
                        && method.getName().toLowerCase().contains("save")
                        && acceptsNbt(method, registryAccess))
                .sorted((first, second) -> Integer.compare(saveRank(second), saveRank(first)))
                .toList();
        if (candidates.isEmpty()) throw new NoSuchMethodException("No compatible Cobblemon Pokémon NBT saver was found");
        Method method = candidates.get(0);
        method.setAccessible(true);
        return method;
    }

    private static boolean acceptsNbt(Method method, Object registryAccess) {
        Class<?>[] parameters = method.getParameterTypes();
        if (parameters.length == 2) {
            return registryAccess != null && parameters[0].isInstance(registryAccess)
                    && parameters[1].isAssignableFrom(CompoundTag.class);
        }
        return parameters.length == 1 && parameters[0].isAssignableFrom(CompoundTag.class)
                || parameters.length == 0;
    }

    private static int saveRank(Method method) {
        String name = method.getName().toLowerCase();
        int rank = name.contains("nbt") ? 5 : 0;
        if (method.getParameterCount() == 2) rank += 8;
        if (method.getParameterCount() == 1) rank += 3;
        if (method.getReturnType() == CompoundTag.class) rank += 2;
        return rank;
    }

    private static int loadRank(Method method) {
        String name = method.getName().toLowerCase();
        int rank = name.contains("nbt") ? 5 : 0;
        if (method.getParameterCount() == 2) rank += 8;
        if (method.getParameterCount() == 1) rank += 3;
        return rank;
    }

    private static List<Method> allMethods(Class<?> type) {
        List<Method> methods = new ArrayList<>();
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            methods.addAll(List.of(current.getDeclaredMethods()));
        }
        methods.addAll(List.of(type.getMethods()));
        return methods;
    }
}
