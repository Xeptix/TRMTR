package com.trmtgtnh.apiload;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.security.CodeSource;
import java.util.Arrays;
import java.util.Locale;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.zip.ZipFile;

import com.trmtgtnh.Trmt;
import com.trmtgtnh.api.Trmtr;
import com.trmtgtnh.api.TrmtrApi;
import com.trmtgtnh.apihost.PluginHost;
import com.trmtgtnh.data.DataTable;
import com.trmtgtnh.dataload.DataFiles;
import com.trmtgtnh.dataload.DataLoad;

import cpw.mods.fml.common.Loader;

/**
 * Starting trmtr-api on 1.7.10 ("Plugin loading"; task): TRMTR installed as what
 * {@code TrmtrApi.get()} gives, the check that nobody shaded the API, and every plugin loaded.
 *
 * <p>
 * <strong>When.</strong> Once, at pre-init, straight after the first data read (which is what lists the plugins, from
 * the {@code plugin.json} files in mod jars and nowhere else) and before the first {@code SurfaceRegistry.resolve} in
 * init. The data plugins give from code ({@code Registrar.data}) are then handed to the data read, which merges them
 * as their own mod's jar and publishes the table again; a {@code /trmt reload} keeps them. Plugins are not loaded again
 * on a reload: what a plugin registers lasts the session.
 *
 * <p>
 * <strong>By whose class loader.</strong> TRMTR's own, the launch class loader, which sees every mod.
 *
 * <p>
 * <strong>Where its lines go.</strong> At WARN on the mod's logger, naming the mod to tell, never through
 * {@code Trmt.error}: a plugin's fault is its mod's to mend ({@code ApiFailuresBlameTheirModTest}).
 */
public final class ApiLoad {

    private ApiLoad() {}

    /** The mod's logger, as the host says its lines. */
    static final PluginHost.Log LOG = new PluginHost.Log() {

        @Override
        public void warn(String line, Throwable thrown) {
            if (thrown == null) Trmt.LOG.warn(line);
            else Trmt.LOG.warn(line, thrown);
        }

        @Override
        public void info(String line) {
            Trmt.LOG.info(line);
        }
    };

    private static final PluginHost HOST = new PluginHost(LOG);

    /** The class every copy of the API carries, as a jar holds it. */
    static final String API_CLASS = "com/trmtgtnh/api/TrmtrApi.class";

    /**
     * TRMTR's own entry class, as a jar or a class folder holds it: a file carrying it is TRMTR's own, whatever mod id
     * its loader gives it (see isTrmtr).
     */
    static final String OWN_CLASS = "com/trmtgtnh/Trmt.class";

    /** What every jar of trmtr-api's own says it is, in its manifest's Implementation-Title (1.0.1). */
    static final String API_TITLE = "trmtr-api";

    /** Where a jar or a class folder keeps its manifest. */
    static final String MANIFEST = "META-INF/MANIFEST.MF";

    private static boolean started;

    private static boolean checked;

    private static Stop stop;

    /**
     * What the player is shown when an older trmtr-api jar beside TRMTR stops the game ("Both stop the game"):
     * why, in one sentence, what to do, in another, and a short form naming the file, for a loader screen that shows
     * only a line or two of an error (1.16.5 Forge). Plain text: no format codes, nothing a message format reads.
     */
    public static final class Stop {

        /** Which jar, and why the game cannot start with it. */
        public final String why;

        /** What to do: delete the file. */
        public final String fix;

        /** The file to delete, in a few words. */
        public final String brief;

        Stop(String why, String fix, String brief) {
            this.why = why;
            this.fix = fix;
            this.brief = brief;
        }

        /** Both sentences, as one message. */
        public String whole() {
            return why + " " + fix;
        }
    }

    /**
     * Whether an installed trmtr-api jar or the loaded API classes are older than the copy TRMTR carries, read once
     * a session ("Both stop the game"). The refusal is logged on the API's logger, as
     * it always was, and what the player is to be shown is given back for the loader to stop the game with: each
     * loader's entry point asks this first, before anything is set up, and raises its own refusal - on Forge and
     * NeoForge the loader's error screen, on 1.7.10 and 1.12.2 a screen of TRMTR's own, on a server the crash it
     * stops on - as Fabric Loader already does from the {@code breaks} in {@code fabric.mod.json}. Nothing is started
     * after it ({@link #start}). Never throws.
     */
    public static synchronized Stop olderApi() {
        if (checked) return stop;
        checked = true;
        try {
            File game = Loader.instance()
                .getConfigDir()
                .getAbsoluteFile()
                .getParentFile();
            stop = installedOlderApi(new File(game, "mods"), Loader.MC_VERSION, TrmtrApi.VERSION);
            if (stop != null) {
                LOG.warn(PluginHost.PREFIX + stop.whole(), null);
                return stop;
            }
            String loaded = versionOf(TrmtrApi.class);
            File from = locate(TrmtrApi.class);
            String refused = refusal(loaded, TrmtrApi.VERSION, from);
            if (refused != null) {
                LOG.warn(refused, null);
                stop = stopping(loaded, TrmtrApi.VERSION, from);
            }
        } catch (RuntimeException | LinkageError unread) {
            stop = null;
        }
        return stop;
    }

    /** FML scans {@code mods/} and {@code mods/<Minecraft version>/}, including libraries absent from its mod list. */
    static Stop installedOlderApi(File mods, String gameVersion, String carried) {
        Stop inMods = olderApiIn(mods, carried);
        return inMods != null ? inMods : olderApiIn(new File(mods, gameVersion), carried);
    }

    private static Stop olderApiIn(File folder, String carried) {
        File[] jars = folder.listFiles(
            (dir, name) -> name.toLowerCase(Locale.ROOT)
                .endsWith(".jar"));
        if (jars == null) return null;
        Arrays.sort(jars);
        for (File jar : jars) {
            if (!jar.isFile()) continue;
            Manifest manifest = apiManifest(jar);
            if (!titled(manifest)) continue;
            String version = manifest.getMainAttributes()
                .getValue(Attributes.Name.IMPLEMENTATION_VERSION);
            Stop older = stopping(version, carried, jar);
            if (older != null) return older;
        }
        return null;
    }

    /**
     * What the player is shown for an older trmtr-api jar ({@link #olderApi}), null where the jar is not older.
     *
     * @param loaded  the version declared by the jar or the loaded {@code TrmtrApi} class
     * @param carried the version TRMTR was built with
     * @param from    the installed jar or the loaded classes' location, or null if unknown
     */
    static Stop stopping(String loaded, String carried, File from) {
        if (loaded == null || carried == null || loaded.equals(carried) || !older(loaded, carried)) return null;
        String file = from == null ? null : from.getName();
        return new Stop(
            "trmtr-api " + loaded
                + (file == null ? "" : " (" + file + " in the mods folder)")
                + " is older than the trmtr-api "
                + carried
                + " that "
                + Trmt.NAME
                + " includes, so the game cannot start with it.",
            (file == null ? "Delete the older trmtr-api jar" : "Delete " + file) + " from the mods folder. "
                + Trmt.NAME
                + " already includes the API, so nothing else is needed.",
            file == null ? "Delete the older trmtr-api jar (see below)" : "Delete " + file + " (see below)");
    }

    /** The session's host: its plugins and their hooks. */
    public static PluginHost host() {
        return HOST;
    }

    /** At pre-init, after the first data read: install, check, load. Once a session. Never throws. */
    public static synchronized void start() {
        if (started) return;
        started = true;
        try {
            // An older trmtr-api jar: the loader has been told to stop the game, and nothing is started.
            if (olderApi() != null) return;
            install(ApiBridge.INSTANCE);
            checkShading();
            DataTable table = DataLoad.table();
            for (DataTable.Plugin plugin : table.plugins()) {
                HOST.load(
                    plugin.className,
                    plugin.source.modId,
                    plugin.namespace,
                    plugin.source.where()
                        .replaceFirst("^in ", ""),
                    ApiLoad.class.getClassLoader());
            }
            if (!HOST.data()
                .isEmpty()) DataLoad.pluginData(HOST.data());
            String summary = HOST.summary();
            if (summary != null) LOG.info(summary);
        } catch (RuntimeException | LinkageError unexpected) {
            Trmt.LOG.warn(
                PluginHost.PREFIX + "trmtr-api could not be started, so no plugin is loaded this session - report this"
                    + " to TRMTR",
                unexpected);
        }
    }

    /**
     * The version a loaded copy of the API declares, read from the class itself rather than from the constant this jar
     * was compiled with, which the compiler writes into TRMTR's own code: only the field says which copy was loaded.
     * Null where it cannot be read.
     */
    static String versionOf(Class<?> api) {
        try {
            Object said = api.getField("VERSION")
                .get(null);
            return said instanceof String ? (String) said : null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unread) {
            return null;
        }
    }

    /**
     * What TRMTR warns, on its own logger, when the API's classes were loaded from an older trmtr-api jar than the one
     * it carries, and null when they were not (trmtr-api 1.1; handover #8 of 1.0.1). Where a loader puts every mod on
     * one class path - Fabric, 1.16.5 Forge, and a plain jar in a 1.7.10 or 1.12.2 mods folder - a trmtr-api jar beside
     * TRMTR may be the copy whose classes load first, and an older one lacks what was added since: a plugin built
     * against the newer API would fail on a call TRMTR itself answers, and {@code version()} would name the newer
     * version over the older classes. So TRMTR refuses it: nothing is installed and no plugin is loaded this session,
     * and the line names the file to remove. A warning, as every line of the API's is, never an error: the fault is a
     * stray file's, not TRMTR's. A newer jar is let be: a minor only adds, so it holds all of TRMTR's own.
     *
     * @param loaded  the version the loaded {@code TrmtrApi} declares ({@link #versionOf})
     * @param carried the version TRMTR was built with, {@code TrmtrApi.VERSION}
     * @param from    the file the API's classes were loaded from, or null where the loader does not say
     */
    static String refusal(String loaded, String carried, File from) {
        if (loaded == null || carried == null || loaded.equals(carried) || !older(loaded, carried)) return null;
        return PluginHost.PREFIX + "trmtr-api "
            + loaded
            + " was loaded from "
            + (from == null ? "another jar" : from.getName())
            + " in place of the trmtr-api "
            + carried
            + " TRMTR includes, so TRMTR has refused it and stops the game: no plugin can run against it. Remove "
            + (from == null ? "that jar" : from.getName())
            + " from the mods folder: it is trmtr-api's own jar, for mod developers, and an older one than this TRMTR"
            + " needs. TRMTR already includes the API, so nothing else is needed";
    }

    /** Whether one major.minor.patch version is older than another; false where either cannot be read. */
    static boolean older(String version, String than) {
        int[] a = parts(version);
        int[] b = parts(than);
        if (a == null || b == null) return false;
        for (int i = 0; i < 3; i++) {
            if (a[i] != b[i]) return a[i] < b[i];
        }
        return false;
    }

    private static int[] parts(String version) {
        if (version == null) return null;
        String[] split = version.trim()
            .split("\\.");
        if (split.length != 3) return null;
        int[] out = new int[3];
        try {
            for (int i = 0; i < 3; i++) out[i] = Integer.parseInt(split[i]);
        } catch (NumberFormatException unread) {
            return null;
        }
        return out;
    }

    /**
     * Sets what {@code TrmtrApi.get()} gives. {@code install} is package-private in the API, so nothing a mod compiles
     * against can reach it; TRMTR reaches it here, by reflection, from its own jar.
     */
    static void install(Trmtr itself) {
        try {
            Method install = TrmtrApi.class.getDeclaredMethod("install", Trmtr.class);
            install.setAccessible(true);
            install.invoke(null, itself);
        } catch (InvocationTargetException refused) {
            Throwable why = refused.getCause() == null ? refused : refused.getCause();
            Trmt.LOG.warn(PluginHost.PREFIX + "TRMTR could not be installed into trmtr-api: " + why, why);
        } catch (ReflectiveOperationException | SecurityException unreachable) {
            Trmt.LOG.warn(
                PluginHost.PREFIX + "TRMTR could not be installed into trmtr-api, whose TrmtrApi has no install(Trmtr):"
                    + " another jar's copy of the API was loaded in place of TRMTR's own",
                unreachable);
        }
    }

    /**
     * The shading check (API.md, "Never shade the API into your jar"): the API must come from TRMTR's own jar, and no
     * other mod's file may carry a copy. Each jar that does is named once; nothing is refused, since TRMTR's own copy
     * is the one used whenever it was loaded first.
     */
    static void checkShading() {
        File own = locate(Trmt.class);
        File api = locate(TrmtrApi.class);
        if (own != null && api != null && !own.equals(api)) HOST.sayOnce("shaded|loaded", loadedLine(api, own));
        for (DataFiles.ModFile mod : DataLoad.modFiles()) {
            File file = mod.file.getAbsoluteFile();
            if (isTrmtr(mod, own)) continue;
            if (!carriesApi(file)) continue;
            HOST.sayOnce("shaded|" + file.getPath(), carrierLine(mod));
        }
    }

    /**
     * Whether a mod file is TRMTR's own, which carries the API by design and is never named by the check: by its mod
     * id, as every later tree asks, or by the file TRMTR's classes were found in. Under LaunchWrapper that location
     * was once unread (see fileOf), and TRMTR's jar was named as a mod that shaded the API in every run (1.0.1). And
     * by carrying TRMTR's own entry class (1.0.2): a Fabric development run hands TRMTR's common classes over as a
     * generated mod of their own ("7411815460465747136.jar (mod generated_04cff19)"), which the check named as a mod
     * that shaded the API in every such run; no mod that shades the API carries TRMTR itself. The same in every
     * edition.
     */
    static boolean isTrmtr(DataFiles.ModFile mod, File own) {
        File file = mod.file.getAbsoluteFile();
        return mod.modIds.contains(Trmt.MODID) || file.equals(own) || holds(file, OWN_CLASS);
    }

    /**
     * What is said when the API's classes came from another file than TRMTR's own: trmtr-api's own jar is named as
     * itself (1.0.1), any other file as a mod that shaded the API.
     */
    static String loadedLine(File api, File own) {
        if (isApiJar(api)) {
            return PluginHost.PREFIX + "trmtr-api was loaded from "
                + api.getName()
                + ", trmtr-api's own jar for mod developers, rather than from TRMTR's own "
                + own.getName()
                + ": TRMTR already includes the API, so that file is not needed and can be removed";
        }
        return PluginHost.PREFIX + "trmtr-api was loaded from "
            + api.getName()
            + ", not from TRMTR's own "
            + own.getName()
            + ": that file carries a shaded copy of the API, which must not be - report this to that mod";
    }

    /**
     * What is said of a mod file other than TRMTR's that carries the API: trmtr-api's own jar, which a player may have
     * put beside TRMTR from its Modrinth page, is named as itself, for mod developers and safe to remove, and never as
     * a
     * mod to report (1.0.1); any other file as a mod that shaded the API.
     */
    static String carrierLine(DataFiles.ModFile mod) {
        File file = mod.file.getAbsoluteFile();
        if (isApiJar(file)) {
            return PluginHost.PREFIX + file.getName()
                + " is trmtr-api's own jar, for mod developers to compile against: TRMTR already includes the API, so"
                + " the file is not needed and can be removed";
        }
        return PluginHost.PREFIX + file.getName()
            + " (mod "
            + mod.modIds.get(0)
            + ") carries its own copy of trmtr-api; TRMTR provides the API and a mod must not shade it - report"
            + " this to that mod";
    }

    /**
     * Whether a file is trmtr-api's own jar: every jar trmtr-api builds, the plain one and each loader's, says
     * {@code Implementation-Title: trmtr-api} in its manifest ({@code tools/api/build_api.py}). FML here never lists
     * the Forge jar, whose manifest's {@code ModType: Library} has it skipped, so what this meets is the plain jar
     * loaded in place of TRMTR's own copy.
     */
    static boolean isApiJar(File file) {
        return titled(apiManifest(file));
    }

    private static Manifest apiManifest(File file) {
        if (file == null) return null;
        try {
            if (file.isDirectory()) {
                File manifest = new File(file, MANIFEST);
                if (!manifest.isFile()) return null;
                InputStream in = new FileInputStream(manifest);
                try {
                    return new Manifest(in);
                } finally {
                    in.close();
                }
            }
            if (!file.isFile()) return null;
            JarFile jar = new JarFile(file);
            try {
                return jar.getManifest();
            } finally {
                jar.close();
            }
        } catch (IOException | RuntimeException unreadable) {
            return null;
        }
    }

    private static boolean titled(Manifest manifest) {
        return manifest != null && API_TITLE.equals(
            manifest.getMainAttributes()
                .getValue(Attributes.Name.IMPLEMENTATION_TITLE));
    }

    /** Whether a mod's file (a jar, or a dev run's class folder) holds the API's entry class. */
    static boolean carriesApi(File file) {
        return holds(file, API_CLASS);
    }

    /** Whether a mod's file (a jar, or a dev run's class folder) holds an entry. */
    static boolean holds(File file, String entry) {
        if (file.isDirectory()) return new File(file, entry).isFile();
        if (!file.isFile()) return false;
        ZipFile zip = null;
        try {
            zip = new ZipFile(file);
            return zip.getEntry(entry) != null;
        } catch (IOException | RuntimeException unreadable) {
            return false;
        } finally {
            if (zip != null) {
                try {
                    zip.close();
                } catch (IOException ignored) {
                    // Read only; nothing to lose.
                }
            }
        }
    }

    /** The jar or class folder a class was loaded from, or null where the loader does not say. */
    static File locate(Class<?> type) {
        try {
            CodeSource source = type.getProtectionDomain()
                .getCodeSource();
            if (source == null || source.getLocation() == null) return null;
            File found = fileOf(source.getLocation());
            if (found == null) return null;
            // From a class folder the launch class loader gives the class file itself; its root is the folder its
            // package starts in, which is what a jar's location already is.
            if (found.getName()
                .endsWith(".class")) {
                for (int up = type.getName()
                    .split("\\.").length; up > 0 && found != null; up--) found = found.getParentFile();
            }
            return found;
        } catch (Exception unread) {
            return null;
        }
    }

    /**
     * The file a code source's location names, or null where it names none. LaunchWrapper's class loader gives a class
     * from a jar the location of its own entry, {@code jar:file:/.../mods/x.jar!/com/trmtgtnh/Trmt.class}, and a class
     * from a folder its class file; the jar is the part before {@code !/}.
     */
    static File fileOf(URL at) throws Exception {
        if ("jar".equals(at.getProtocol())) {
            String inner = at.getFile();
            int bang = inner.indexOf("!/");
            at = new URL(bang < 0 ? inner : inner.substring(0, bang));
        }
        if (!"file".equals(at.getProtocol())) return null;
        return new File(at.toURI()).getAbsoluteFile();
    }
}
