package xyz.daikirai.render.weaponmodel;

import java.io.InputStream;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;
import org.lwjgl.BufferUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SoundCategory;
import paulscode.sound.SoundBuffer;
import paulscode.sound.codecs.CodecJOrbis;

/**
 * LWJGL 2 OpenAL + Minecraft JOrbis external {@code .ogg} sound player for Block Delta weapons.
 * Decodes weapon audio clips lazily from the external asset folder and cleans up OpenAL buffers
 * automatically when switching weapons.
 */
public final class WeaponSoundEngine {
    private static final int MAX_SOURCES = 8;
    private static final WeaponSoundEngine INSTANCE = new WeaponSoundEngine();

    private String loadedWeaponId = "";
    private final Map<String, Integer> sampleBuffers = new HashMap<>();
    private final int[] sources = new int[MAX_SOURCES];
    private final boolean[] sourceStopOnExit = new boolean[MAX_SOURCES];
    private int nextSourceIdx;
    private boolean sourcesInitialized;

    private WeaponSoundEngine() {
    }

    public static WeaponSoundEngine getInstance() {
        return INSTANCE;
    }

    public void playEvent(String weaponId, String eventId, WeaponAnimationSet.Metadata meta, float volume, boolean stopOnExit) {
        if (weaponId == null || eventId == null || meta == null || volume <= 0.001F) {
            return;
        }
        if (!isOpenAlReady()) {
            return;
        }
        List<String> samples = meta.soundEventSamples.get(eventId);
        if (samples == null || samples.isEmpty()) {
            return;
        }
        if (!weaponId.equals(this.loadedWeaponId)) {
            this.clearBuffers();
            this.loadedWeaponId = weaponId;
        }

        String sampleId = samples.size() == 1
                ? samples.get(0)
                : samples.get(ThreadLocalRandom.current().nextInt(samples.size()));

        int bufferId = this.getOrLoadBuffer(weaponId, sampleId);
        if (bufferId <= 0) {
            return;
        }

        this.ensureSources();
        int idx = this.pickSourceSlot();
        int src = this.sources[idx];
        if (src <= 0) {
            return;
        }

        AL10.alSourceStop(src);
        AL10.alSourcei(src, AL10.AL_BUFFER, bufferId);
        AL10.alSourcei(src, AL10.AL_SOURCE_RELATIVE, AL10.AL_TRUE);
        AL10.alSource3f(src, AL10.AL_POSITION, 0.0F, 0.0F, 0.0F);
        AL10.alSourcef(src, AL10.AL_GAIN, volume * Minecraft.getMinecraft().gameSettings.getSoundLevel(SoundCategory.PLAYERS));
        AL10.alSourcef(src, AL10.AL_PITCH, 1.0F);
        AL10.alSourcei(src, AL10.AL_LOOPING, AL10.AL_FALSE);
        AL10.alSourcePlay(src);
        this.sourceStopOnExit[idx] = stopOnExit;
    }

    public void stopSequenceSounds() {
        if (!this.sourcesInitialized || !isOpenAlReady()) {
            return;
        }
        for (int i = 0; i < MAX_SOURCES; i++) {
            if (this.sources[i] > 0 && this.sourceStopOnExit[i]) {
                AL10.alSourceStop(this.sources[i]);
                this.sourceStopOnExit[i] = false;
            }
        }
    }

    public void stopAll() {
        if (!this.sourcesInitialized || !isOpenAlReady()) {
            return;
        }
        for (int i = 0; i < MAX_SOURCES; i++) {
            if (this.sources[i] > 0) {
                AL10.alSourceStop(this.sources[i]);
                this.sourceStopOnExit[i] = false;
            }
        }
    }

    public void clearBuffers() {
        this.stopAll();
        if (isOpenAlReady()) {
            if (this.sourcesInitialized) {
                for (int i = 0; i < MAX_SOURCES; i++) {
                    if (this.sources[i] > 0) {
                        AL10.alDeleteSources(this.sources[i]);
                    }
                }
            }
            for (int buf : this.sampleBuffers.values()) {
                if (buf > 0) {
                    AL10.alDeleteBuffers(buf);
                }
            }
        }
        java.util.Arrays.fill(this.sources, 0);
        this.sourcesInitialized = false;
        this.sampleBuffers.clear();
        this.loadedWeaponId = "";
    }

    private int getOrLoadBuffer(String weaponId, String sampleId) {
        Integer existing = this.sampleBuffers.get(sampleId);
        if (existing != null) {
            return existing;
        }
        Path root = BlockDeltaPaths.root();
        if (root == null) {
            this.sampleBuffers.put(sampleId, -1);
            return -1;
        }
        try {
            Path oggPath = AssetInput.within(root.resolve("sounds/weapon").resolve(weaponId), sampleId + ".ogg");
            if (Files.isRegularFile(oggPath)) {
                int buffer = decode(oggPath);
                sampleBuffers.put(sampleId, buffer);
                return buffer;
            }
        } catch (Exception e) {
            org.apache.logging.log4j.LogManager.getLogger("WeaponModel").warn("Could not decode sample " + sampleId, e);
        }
        sampleBuffers.put(sampleId, -1);
        return -1;
    }

    private static int decode(Path path) throws java.io.IOException {
        CodecJOrbis codec = new CodecJOrbis();
        try (InputStream input = Files.newInputStream(path)) {
            // The Java 8 jar URL handler misreads spaces in paths from ZipFS.
            URL sample = new URL(null, "weaponmodel:/sample.ogg", new URLStreamHandler() {
                @Override protected URLConnection openConnection(URL url) {
                    return new URLConnection(url) {
                        @Override public void connect() {}
                        @Override public InputStream getInputStream() { return input; }
                    };
                }
            });
            if (!codec.initialize(sample)) return -1;
            SoundBuffer sound = codec.readAll();
            if (sound == null || sound.audioData == null) return -1;
            int channels = sound.audioFormat.getChannels();
            if (channels != 1 && channels != 2) return -1;
            ByteBuffer pcm = BufferUtils.createByteBuffer(sound.audioData.length);
            pcm.put(sound.audioData).flip();
            int buffer = AL10.alGenBuffers();
            AL10.alBufferData(buffer, channels == 1 ? AL10.AL_FORMAT_MONO16 : AL10.AL_FORMAT_STEREO16,
                    pcm, (int) sound.audioFormat.getSampleRate());
            return buffer;
        } finally {
            if (codec.initialized()) codec.cleanup();
        }
    }

    private void ensureSources() {
        if (this.sourcesInitialized) {
            return;
        }
        for (int i = 0; i < MAX_SOURCES; i++) {
            this.sources[i] = AL10.alGenSources();
        }
        this.sourcesInitialized = true;
    }

    private int pickSourceSlot() {
        for (int i = 0; i < MAX_SOURCES; i++) {
            int src = this.sources[i];
            if (src > 0 && AL10.alGetSourcei(src, AL10.AL_SOURCE_STATE) != AL10.AL_PLAYING) {
                return i;
            }
        }
        int idx = this.nextSourceIdx;
        this.nextSourceIdx = (this.nextSourceIdx + 1) % MAX_SOURCES;
        return idx;
    }

    private static boolean isOpenAlReady() {
        try {
            return AL.isCreated();
        } catch (Throwable ignored) {
            return false;
        }
    }
}
