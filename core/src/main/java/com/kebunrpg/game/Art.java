package com.kebunrpg.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import java.util.ArrayList;
import java.util.HashMap;

/** Muat gambar dan gambar dengan koordinat y ke bawah (0 = atas). */
final class Art {
    private static final String FONT_ORDER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789.,:!?-+/()'%=";
    private final SpriteBatch batch;
    private final HashMap<String, Texture> textures = new HashMap<String, Texture>();
    private final HashMap<String, TextureRegion[][]> sheets = new HashMap<String, TextureRegion[][]>();
    private final TextureRegion[] glyphs = new TextureRegion[FONT_ORDER.length()];
    private final Texture white;
    /** Tinggi area yang sedang digambar, untuk membalik sumbu y. */
    float flip;

    Art(SpriteBatch batch) {
        this.batch = batch;
        Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pm.setColor(Color.WHITE);
        pm.fill();
        white = new Texture(pm);
        pm.dispose();
        Texture font = tex("font");
        for (int i = 0; i < glyphs.length; i++) glyphs[i] = new TextureRegion(font, i * 6, 0, 5, 7);
    }

    Texture tex(String name) {
        Texture t = textures.get(name);
        if (t == null) {
            t = new Texture(Gdx.files.internal("sprites/" + name + ".png"));
            t.setFilter(TextureFilter.Nearest, TextureFilter.Nearest);
            textures.put(name, t);
        }
        return t;
    }

    void img(String name, float x, float y, float w, float h) {
        batch.draw(tex(name), x, flip - y - h, w, h);
    }

    void frame(String name, int fw, int fh, int row, int col, float x, float y) {
        TextureRegion[][] s = sheets.get(name);
        if (s == null) {
            s = TextureRegion.split(tex(name), fw, fh);
            sheets.put(name, s);
        }
        batch.draw(s[row][col], x, flip - y - fh, fw, fh);
    }

    void rect(float x, float y, float w, float h, float r, float g, float b, float a) {
        batch.setColor(r, g, b, a);
        batch.draw(white, x, flip - y - h, w, h);
        batch.setColor(1f, 1f, 1f, 1f);
    }

    void panel(float x, float y, float w, float h) {
        rect(x, y, w, h, 0.19f, 0.13f, 0.11f, 0.96f);
        rect(x + 2, y + 2, w - 4, h - 4, 0.65f, 0.44f, 0.26f, 0.96f);
        rect(x + 4, y + 4, w - 8, h - 8, 0.27f, 0.18f, 0.14f, 0.96f);
    }

    static float textWidth(String s, float scale) {
        return s.length() * 6 * scale;
    }

    void text(String s, float x, float y, float scale, float r, float g, float b) {
        String up = s.toUpperCase();
        for (int pass = 0; pass < 2; pass++) {
            if (pass == 0) batch.setColor(0f, 0f, 0f, 0.8f);
            else batch.setColor(r, g, b, 1f);
            float off = pass == 0 ? scale : 0;
            for (int i = 0; i < up.length(); i++) {
                int k = FONT_ORDER.indexOf(up.charAt(i));
                if (k >= 0) {
                    batch.draw(glyphs[k], x + i * 6 * scale + off, flip - y - 7 * scale - off, 5 * scale, 7 * scale);
                }
            }
        }
        batch.setColor(1f, 1f, 1f, 1f);
    }

    void textCenter(String s, float cx, float y, float scale, float r, float g, float b) {
        text(s, (int) (cx - textWidth(s, scale) / 2), y, scale, r, g, b);
    }

    static ArrayList<String> wrap(String s, int maxChars) {
        ArrayList<String> lines = new ArrayList<String>();
        String line = "";
        for (String word : s.split(" ")) {
            if (line.length() > 0 && line.length() + 1 + word.length() > maxChars) {
                lines.add(line);
                line = word;
            } else {
                line = line.length() == 0 ? word : line + " " + word;
            }
        }
        if (line.length() > 0) lines.add(line);
        return lines;
    }

    void dispose() {
        for (Texture t : textures.values()) t.dispose();
        white.dispose();
    }
}
