package com.trmtgtnh.erosion;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One question put to another mod's public static method by name, without linking anything of it (1.0.2).
 *
 * <p>
 * <strong>Why this exists.</strong> With Serene Seasons loaded, {@code Weather} asks the sky whether it is raining at a
 * square, the vanilla question that mod hooks, and took "not raining" for snow: a tropical biome's dry season, where
 * that mod stops the rain and nothing falls, read as snow. Telling the two apart needs the season's temperature, which
 * only the mod's own {@code SeasonHooks} gives, and whose signature differs between editions (read from each pinned
 * jar). That mod's licence reserves every right, so nothing of it is compiled against or imported
 * ({@code the_season_is_asked_by_name}): each edition names the class, the method and the arguments it hands over, and
 * this finds the one public static method of that name whose parameters take them, once, and asks it.
 *
 * <p>
 * Found in the class loader of an argument the edition hands in - the world's, which is the one the mods are loaded
 * in - and remembered by class and method name, a method not found as well, so a game without the mod pays one map
 * read. Anything the call throws, and a method that is not there, answer null: the caller keeps the answer it gave
 * before this existed.
 *
 * <p>
 * Portable code, the same in every edition: it names nothing from the game.
 */
public final class SeasonAsk {

    private static final Object NONE = new Object();

    private static final ConcurrentHashMap<String, Object> FOUND = new ConcurrentHashMap<String, Object>();

    private SeasonAsk() {}

    /**
     * The method's answer, or null where the class, a method that takes these arguments, or its answer is not there.
     *
     * @param loader the class loader the other mod's classes are in
     * @param owner  the class, by its full name
     * @param name   the public static method, by name
     * @param args   what it is handed, in order; an {@code Integer} is handed to an {@code int}
     */
    public static Object ask(ClassLoader loader, String owner, String name, Object... args) {
        if (loader == null || owner == null || name == null) return null;
        String key = owner + '#' + name + '#' + args.length;
        Object found = FOUND.get(key);
        if (found == null) {
            found = find(loader, owner, name, args);
            FOUND.putIfAbsent(key, found == null ? NONE : found);
        }
        if (found == NONE || found == null) return null;
        try {
            return ((Method) found).invoke(null, args);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unanswered) {
            return null;
        }
    }

    /** Forgets every method found, so a test can ask again. */
    static void forget() {
        FOUND.clear();
    }

    private static Method find(ClassLoader loader, String owner, String name, Object[] args) {
        try {
            Class<?> type = Class.forName(owner, false, loader);
            for (Method each : type.getMethods()) {
                if (!name.equals(each.getName()) || !Modifier.isStatic(each.getModifiers())) continue;
                if (takes(each.getParameterTypes(), args)) return each;
            }
            return null;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException absent) {
            return null;
        }
    }

    /** Whether a method's parameters take these arguments, in order. */
    static boolean takes(Class<?>[] parameters, Object[] args) {
        if (parameters.length != args.length) return false;
        for (int i = 0; i < parameters.length; i++) {
            Class<?> wanted = parameters[i];
            Object given = args[i];
            if (wanted == int.class) {
                if (!(given instanceof Integer)) return false;
            } else if (wanted.isPrimitive()) {
                return false;
            } else if (given != null && !wanted.isInstance(given)) {
                return false;
            }
        }
        return true;
    }
}
