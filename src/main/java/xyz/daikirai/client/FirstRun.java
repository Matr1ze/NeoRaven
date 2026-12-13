package xyz.daikirai.client;


import java.io.File;

/**
 * First launch detection for the welcome screen.
 *
 * <p>The rule is the client's own config folder: if {@code <game dir>/keystrokes} does not exist yet,
 * this is a fresh install. That has to be sampled <b>before</b> {@link ClientConfig#load()} runs,
 * because loading the config creates the folder on a fresh install — once it exists the answer is
 * "no welcome". {@link #capture()} runs at the top of the client's {@code init} for exactly that
 * reason.</p>
 *
 * <p>ClickGuiMod routes the initial GuiOpenEvent to the welcome screen before the title screen
 * is initialized or rendered. Child screens remain reachable until setup is finished.</p>
 */
public final class FirstRun {

    /** Directory that only exists after the client has run once (see {@link ClientConfig#DIR}). */
    private static final File CONFIG_DIR = new File(ClientConfig.DIR);

    private static boolean firstLaunch;
    private static boolean pending;

    /** Must be called before anything touches {@link ClientConfig#load()}. */
    public static void capture() {
        firstLaunch = !CONFIG_DIR.isDirectory();
        pending = firstLaunch;
        System.out.println("[onyx] first launch: " + firstLaunch + " (" + CONFIG_DIR + ")");
    }

    public static boolean isFirstLaunch() {
        return firstLaunch;
    }

    /** True while the welcome screen still has to be shown this session. */
    public static boolean pending() {
        return pending;
    }

    /** "Get started" was pressed: never show it again this session. */
    public static void dismissed() {
        pending = false;
        System.out.println("[NeoRaven] First-run setup completed");
    }

}
