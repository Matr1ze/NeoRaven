package xyz.daikirai.client;

import xyz.daikirai.gui.onyx.render.Typeface;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * The UI face the client draws its own screens with, chosen on first launch and stored next to the
 * other client preferences.
 *
 * <p>The rule the welcome screen presents is fixed, not configurable: Chinese always comes from
 * <b>MiSans</b> (the bundled CJK face) and Latin always comes from <b>Google Sans Flex</b>. What the
 * user picks is which of the two leads a run of text:</p>
 *
 * <ul>
 *   <li>{@link Face#AUTO} — Google Sans first, MiSans fills in everything it cannot draw. This is
 *       the shipped look: Latin/digits stay tight and geometric, Chinese keeps MiSans' metrics.</li>
 *   <li>{@link Face#MISANS} — MiSans leads every run, so Latin and Chinese share one skeleton. The
 *       cost is that Latin loses Google Sans' optical sizing.</li>
 * </ul>
 *
 * <p>Persistence is a single line in {@code keystrokes/ui-font.txt}, read by {@link #load()} during
 * client init before any screen is drawn, so the very first frame already uses the right face.
 * Unknown or missing values fall back to {@link Face#AUTO}, which keeps a fresh install on the
 * shipped default and makes a hand-edited file harmless.</p>
 */
public final class FontPreference {

    /** Which bundled face leads a run of text. */
    public enum Face {
        AUTO("auto", "Google Sans · MiSans", "自动（英文 Google Sans，中文 MiSans）"),
        MISANS("misans", "MiSans", "全部 MiSans（中英文统一）");

        private final String id;
        private final String latinTitle;
        private final String summary;

        Face(String id, String latinTitle, String summary) {
            this.id = id;
            this.latinTitle = latinTitle;
            this.summary = summary;
        }

        public String id() {
            return id;
        }

        /** Name as it reads in the Latin face (Google Sans). */
        public String latinTitle() {
            return latinTitle;
        }

        /** One-line explanation shown under the title. */
        public String summary() {
            return summary;
        }

        static Face of(String raw) {
            if (raw == null) {
                return AUTO;
            }
            String value = raw.trim().toLowerCase(Locale.ROOT);
            for (Face face : values()) {
                if (face.id.equals(value)) {
                    return face;
                }
            }
            return AUTO;
        }
    }

    private static final String FILE_NAME = "ui-font.txt";
    private static Face current = Face.AUTO;

    private FontPreference() {
    }

    public static Face current() {
        return current;
    }

    /**
     * Applies a face to the whole UI: the stored value changes, the type scale drops its cached
     * faces so the next draw rasterises the new one, and the choice is written to disk.
     *
     * <p>Called from the first-launch picker's "Done" button and from {@code .font}. Cheap enough
     * to run on the render thread: only the cached {@link Typeface} handles are released, the TTFs
     * are re-parsed lazily on the next glyph.</p>
     */
    public static synchronized void select(Face face) {
        Face next = face == null ? Face.AUTO : face;
        if (next == current) {
            return;
        }
        current = next;
        Typeface.invalidate();
        save();
    }

    /** Reads the stored face; must run before the first screen is drawn. */
    public static synchronized void load() {
        File file = file();
        if (!file.isFile()) {
            return;
        }
        try (BufferedReader reader = new BufferedReader(
                new java.io.InputStreamReader(new java.io.FileInputStream(file), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                current = Face.of(line);
                break;
            }
        } catch (IOException e) {
            System.err.println("[onyx] could not read " + FILE_NAME + ": " + e);
        }
    }

    private static void save() {
        File file = file();
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
                throw new IOException("could not create " + parent);
            }
            try (FileWriter writer = new FileWriter(file, false)) {
                writer.write("# UI font chosen on first launch (.font).\n");
                writer.write("# auto   = Latin Google Sans, Chinese MiSans\n");
                writer.write("# misans = everything MiSans\n");
                writer.write(current.id());
                writer.write('\n');
            }
        } catch (IOException e) {
            System.err.println("[onyx] could not write " + FILE_NAME + ": " + e);
        }
    }

    private static File file() {
        return new File(ClientConfig.DIR, FILE_NAME);
    }
}
