package htl.steyr.uno.GameTableClasses.controller;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Plays the thunder of a lightning strike. All audio work runs on its own thread, so it never delays
 * an animation. Without an audio device the game simply stays silent.
 */
final class LightningSound {
    private static final String PATH = "/htl/steyr/uno/sound/lightning.wav";
    /** The last frames of the sound are faded out and therefore inaudible. */
    private static final int SILENT_FRAMES = 500;

    private final ExecutorService audioThread = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Lightning-Sound");
        thread.setDaemon(true);
        return thread;
    });
    /** Only used on the audio thread; null if the sound cannot be played. */
    private Clip clip;

    LightningSound() {
        audioThread.execute(this::load);
    }

    /**
     * Wakes up the audio device, which falls asleep when unused and would then start too late.
     * Should be called about 400 ms before {@link #play()}.
     */
    void prepare() {
        audioThread.execute(() -> {
            if (clip != null && !clip.isRunning()) {
                playFrom(clip.getFrameLength() - SILENT_FRAMES);
            }
        });
    }

    void play() {
        audioThread.execute(() -> {
            if (clip != null) {
                playFrom(0);
            }
        });
    }

    private void playFrom(int frame) {
        clip.stop();
        clip.setFramePosition(frame);
        clip.start();
    }

    private void load() {
        try (AudioInputStream stream = AudioSystem.getAudioInputStream(
                Objects.requireNonNull(getClass().getResource(PATH)))) {
            Clip loadedClip = AudioSystem.getClip();
            loadedClip.open(stream);
            clip = loadedClip;
        } catch (IOException | UnsupportedAudioFileException | LineUnavailableException
                 | IllegalArgumentException e) {
            System.err.println("Warnung: Blitz-Sound nicht verfügbar: " + e.getMessage());
        }
    }
}
