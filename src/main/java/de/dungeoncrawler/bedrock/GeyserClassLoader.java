package de.dungeoncrawler.bedrock;

import de.dungeoncrawler.gear.Catalog;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.logging.Logger;

/**
 * Lädt {@link GeyserHook} so, dass er immer die Klassen aus dem Geyser-Plugin bekommt.
 *
 * Floodgate bringt eigene Kopien von org.geysermc.event und org.geysermc.cumulus mit. Über den gemeinsamen Klassenpfad
 * der Plugins erwischt man sie statt der von Geyser, und dann scheitert jedes Geyser-Ereignis mit einer ClassCastException.
 */
final class GeyserClassLoader extends ClassLoader {
    private static final String HOOK = "de.dungeoncrawler.bedrock.GeyserHook";

    static {
        registerAsParallelCapable();
    }

    private final ClassLoader geyser;

    private GeyserClassLoader(ClassLoader plugin, ClassLoader geyser) {
        super(plugin);
        this.geyser = geyser;
    }

    static GeyserBridge connect(ClassLoader geyser, Logger log, Catalog catalog, Set<String> models, Path pack,
                                Function<UUID, BlockState> states) throws ReflectiveOperationException {
        ClassLoader loader = new GeyserClassLoader(GeyserClassLoader.class.getClassLoader(), geyser);
        return (GeyserBridge) Class.forName(HOOK, true, loader)
                .getConstructor(Logger.class, Catalog.class, Set.class, Path.class, Function.class)
                .newInstance(log, catalog, models, pack, states);
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        if (name.startsWith("org.geysermc.")) return geyser.loadClass(name);
        if (!name.equals(HOOK) && !name.startsWith(HOOK + "$")) return super.loadClass(name, resolve);
        synchronized (getClassLoadingLock(name)) {
            Class<?> c = findLoadedClass(name);
            if (c == null) c = define(name);
            if (resolve) resolveClass(c);
            return c;
        }
    }

    private Class<?> define(String name) throws ClassNotFoundException {
        try (InputStream in = getParent().getResourceAsStream(name.replace('.', '/') + ".class")) {
            if (in == null) throw new ClassNotFoundException(name);
            byte[] code = in.readAllBytes();
            return defineClass(name, code, 0, code.length);
        } catch (IOException e) {
            throw new ClassNotFoundException(name, e);
        }
    }
}
