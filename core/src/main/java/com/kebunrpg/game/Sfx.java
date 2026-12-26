package com.kebunrpg.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.files.FileHandle;
import java.util.HashMap;

/** Suara bersifat opsional: taruh file di assets/sounds/, otomatis terpakai. */
final class Sfx {
    private static final String[] NAMES = {"slash", "hit", "hurt", "enemy_die", "hoe", "plant", "water",
            "harvest", "coin", "eat", "error", "ui", "door", "sleep", "quest", "death", "boss_roar", "step"};
    private final HashMap<String, Sound> sounds = new HashMap<String, Sound>();
    private Music music;
    private String musicName = "";

    Sfx() {
        for (String n : NAMES) {
            FileHandle f = find(n);
            if (f != null) sounds.put(n, Gdx.audio.newSound(f));
        }
    }

    private FileHandle find(String name) {
        for (String ext : new String[] {".ogg", ".wav", ".mp3"}) {
            FileHandle f = Gdx.files.internal("sounds/" + name + ext);
            if (f.exists()) return f;
        }
        return null;
    }

    void play(String name) {
        Sound s = sounds.get(name);
        if (s != null) s.play(0.7f);
    }

    void music(String name) {
        if (name.equals(musicName)) return;
        musicName = name;
        if (music != null) { music.stop(); music.dispose(); music = null; }
        FileHandle f = find(name);
        if (f != null) {
            music = Gdx.audio.newMusic(f);
            music.setLooping(true);
            music.setVolume(0.4f);
            music.play();
        }
    }

    void dispose() {
        for (Sound s : sounds.values()) s.dispose();
        if (music != null) music.dispose();
    }
}
