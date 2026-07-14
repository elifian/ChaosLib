package dev.elifian.chaoslib.platform.fabric;

import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.api.model.GeoModel;
import dev.elifian.chaoslib.platform.services.ModelDiscoveryHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.CustomValue;
import net.fabricmc.loader.api.metadata.ModDependency;
import org.objectweb.asm.ClassReader;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * Stands in for NeoForge's scan data, which Fabric has no equivalent of: the class files of every
 * mod that depends on ChaosLib (and of ChaosLib itself) are read for a direct GeoModel supertype.
 * Only those mods are walked, so this stays cheap however many are installed.
 *
 * <p>A mod may instead list its models under {@code "chaoslib:geo_models"} in its
 * {@code fabric.mod.json}, which skips the scan for that mod.</p>
 */
public final class FabricModelDiscoveryHelper implements ModelDiscoveryHelper {
    private static final String CUSTOM_KEY = "chaoslib:geo_models";
    private static final String GEO_MODEL_INTERNAL_NAME = GeoModel.class.getName().replace('.', '/');

    @Override
    public List<String> findGeoModelClassNames() {
        Set<String> classNames = new TreeSet<>();
        for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            if (!dependsOnChaosLib(mod)) {
                continue;
            }

            List<String> declared = declaredModels(mod);
            if (!declared.isEmpty()) {
                classNames.addAll(declared);
                continue;
            }

            classNames.addAll(scan(mod));
        }

        return List.copyOf(classNames);
    }

    private static boolean dependsOnChaosLib(ModContainer mod) {
        if (ChaosLib.MOD_ID.equals(mod.getMetadata().getId())) {
            return true;
        }

        for (ModDependency dependency : mod.getMetadata().getDependencies()) {
            if (ChaosLib.MOD_ID.equals(dependency.getModId())) {
                return true;
            }
        }

        return false;
    }

    private static List<String> declaredModels(ModContainer mod) {
        CustomValue declared = mod.getMetadata().getCustomValue(CUSTOM_KEY);
        if (declared == null || declared.getType() != CustomValue.CvType.ARRAY) {
            return List.of();
        }

        List<String> classNames = new ArrayList<>();
        for (CustomValue entry : declared.getAsArray()) {
            if (entry.getType() == CustomValue.CvType.STRING) {
                classNames.add(entry.getAsString());
            }
        }

        return classNames;
    }

    private static List<String> scan(ModContainer mod) {
        List<String> classNames = new ArrayList<>();
        for (Path root : scanRoots(mod)) {
            try (Stream<Path> files = Files.walk(root)) {
                files.filter(Files::isRegularFile)
                        .filter(path -> path.getFileName().toString().endsWith(".class"))
                        .forEach(path -> {
                            String className = geoModelClassName(path);
                            if (className != null) {
                                classNames.add(className);
                            }
                        });
            } catch (Exception exception) {
                ChaosLib.LOGGER.warn("Failed to scan {} for ChaosLib geo models", mod.getMetadata().getId(), exception);
            }
        }

        return classNames;
    }

    /**
     * The mod's own roots hold its classes in production. In a dev run they hold only the resources
     * -- the classes sit in a sibling output directory on the classpath -- so those are added too.
     */
    private static List<Path> scanRoots(ModContainer mod) {
        List<Path> roots = new ArrayList<>(mod.getRootPaths());
        if (!FabricLoader.getInstance().isDevelopmentEnvironment()) {
            return roots;
        }

        for (String entry : System.getProperty("java.class.path", "").split(File.pathSeparator)) {
            Path path = Path.of(entry);
            if (Files.isDirectory(path)) {
                roots.add(path);
            }
        }

        return roots;
    }

    private static String geoModelClassName(Path classFile) {
        try (InputStream input = Files.newInputStream(classFile)) {
            ClassReader reader = new ClassReader(input);
            if (!GEO_MODEL_INTERNAL_NAME.equals(reader.getSuperName())) {
                return null;
            }

            return reader.getClassName().replace('/', '.');
        } catch (Exception exception) {
            return null;
        }
    }
}
