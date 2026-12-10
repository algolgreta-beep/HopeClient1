package dev.wtfpolar.utils.other;

public class WelcomeSound {

    private static boolean played;

    public static synchronized void playOnce() {
        if (played) return;
        played = true;
        SoundUtil.playSound_wav("welcome", 0.9F);
    }
}
