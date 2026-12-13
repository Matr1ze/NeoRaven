package xyz.daikirai.render.weaponmodel;

import net.minecraft.client.Minecraft;
import org.apache.logging.log4j.LogManager;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.zip.ZipError;

public final class BlockDeltaPaths {
    private static final String PACK_NAME = "blockdelta-config-assets.zip";
    private static FileSystem zip;
    private static Path cachedRoot;

    private BlockDeltaPaths() {}

    public static Path modelDirectory() {
        return gameDirectory().resolve("config/model");
    }

    private static Path gameDirectory() {
        return Minecraft.getMinecraft().mcDataDir.toPath().toAbsolutePath().normalize();
    }

    public static boolean hasModels() {
        return root() != null;
    }

    static Path root() {
        if (cachedRoot != null) return cachedRoot;
        Path models = modelDirectory();
        try {
            Files.createDirectories(models);
        } catch (IOException | SecurityException error) {
            LogManager.getLogger("WeaponModel").warn("Could not create model directory {}", models, error);
            return null;
        }
        Path override = models.resolve("blockdelta_path.txt");
        try {
            if (Files.isRegularFile(override)) {
                String path = new String(Files.readAllBytes(override), StandardCharsets.UTF_8).trim();
                if (!path.isEmpty()) {
                    Path custom = gameDirectory().resolve(Paths.get(path)).normalize();
                    cachedRoot = open(custom);
                    if (cachedRoot != null) return cachedRoot;
                }
            }
        } catch (IOException | RuntimeException error) {
            LogManager.getLogger("WeaponModel").warn("Could not read model path from {}", override, error);
        }
        cachedRoot = open(models);
        if (cachedRoot == null) cachedRoot = open(models.resolve(PACK_NAME));
        return cachedRoot;
    }

    private static Path open(Path input) {
        try {
            if (Files.isDirectory(input)) return findRoot(input);
            if (!Files.isRegularFile(input)) return null;
            FileSystem candidate = FileSystems.newFileSystem(input, (ClassLoader) null);
            try {
                Path root = findRoot(candidate.getPath("/"));
                if (root != null) zip = candidate;
                return root;
            } finally {
                if (zip != candidate) candidate.close();
            }
        } catch (IOException | RuntimeException | ZipError error) {
            LogManager.getLogger("WeaponModel").warn("Could not open model assets at {}", input, error);
            return null;
        }
    }

    private static Path findRoot(Path input) {
        for (Path root : new Path[] { input, input.resolve("blockdelta"), input.resolve("assets/blockdelta"),
                input.resolve("augustus/blockdelta"), input.resolve("config/augustus/blockdelta"),
                input.resolve("config/model/blockdelta") }) {
            Path weapons = root.resolve("weapon");
            if (!Files.isDirectory(weapons)) continue;
            for (int i = 1; i <= 19; i++) {
                Path weapon = weapons.resolve((i < 10 ? "w0" : "w") + i);
                if (Files.isRegularFile(weapon.resolve("first_person.bin"))
                        || Files.isRegularFile(weapon.resolve("world.bin"))) return root;
            }
        }
        return null;
    }

    static void reset() {
        if (zip != null) {
            try {
                zip.close();
            } catch (IOException error) {
                LogManager.getLogger("WeaponModel").warn("Could not close asset archive", error);
            }
            zip = null;
        }
        cachedRoot = null;
    }
}
