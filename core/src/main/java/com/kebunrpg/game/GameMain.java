package com.kebunrpg.game;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.ExtendViewport;
import java.util.HashMap;
import java.util.Map;

/** Lapisan LibGDX: menggambar, sentuhan, suara, dan file simpanan. */
public class GameMain extends ApplicationAdapter implements Gfx {
    private SpriteBatch batch;
    private BitmapFont font;
    private OrthographicCamera camera;
    private ExtendViewport viewport;
    private Texture white, missing;
    private final Map<String, Texture> textures = new HashMap<>();
    private final Map<String, Sound> sounds = new HashMap<>();
    private final GlyphLayout layout = new GlyphLayout();
    private final Vector3 v = new Vector3();
    private final boolean[] down = new boolean[5];
    private final float[] tx = new float[5], ty = new float[5];
    private Music music;
    private String musicName = "";
    private Game game;

    @Override
    public void create() {
        batch = new SpriteBatch();
        font = new BitmapFont();
        font.setUseIntegerPositions(false);
        camera = new OrthographicCamera();
        viewport = new ExtendViewport(400, 240, camera);
        viewport.update(Gdx.graphics.getWidth(), Gdx.graphics.getHeight(), true);
        white = solid(1f, 1f, 1f);
        missing = solid(1f, 0f, 1f);
        game = new Game(this);
    }

    private Texture solid(float r, float g, float b) {
        Pixmap pm = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pm.setColor(r, g, b, 1f);
        pm.fill();
        Texture t = new Texture(pm);
        pm.dispose();
        return t;
    }

    private Texture tex(String name) {
        Texture t = textures.get(name);
        if (t == null) {
            FileHandle f = Gdx.files.internal("sprites/" + name + ".png");
            t = f.exists() ? new Texture(f) : missing;
            t.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
            textures.put(name, t);
        }
        return t;
    }

    @Override
    public void render() {
        for (int i = 0; i < 5; i++) {
            down[i] = Gdx.input.isTouched(i);
            v.set(Gdx.input.getX(i), Gdx.input.getY(i), 0);
            viewport.unproject(v);
            tx[i] = v.x;
            ty[i] = viewport.getWorldHeight() - v.y;
        }
        game.update(Gdx.graphics.getDeltaTime(), down, tx, ty, viewport.getWorldWidth(), viewport.getWorldHeight());

        ScreenUtils.clear(0f, 0f, 0f, 1f);
        viewport.apply(true);
        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        game.render();
        batch.end();
    }

    // --- Gfx
    @Override
    public void img(String name, int sx, int sy, int sw, int sh, float x, float y, float w, float h) {
        batch.draw(tex(name), x, viewport.getWorldHeight() - y - h, w, h, sx, sy, sw, sh, false, false);
    }

    @Override
    public int[] size(String name) {
        Texture t = tex(name);
        return new int[] {t.getWidth(), t.getHeight()};
    }

    @Override
    public void rect(float x, float y, float w, float h, int rgb, float alpha) {
        batch.setColor((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, alpha);
        batch.draw(white, x, viewport.getWorldHeight() - y - h, w, h);
        batch.setColor(1f, 1f, 1f, 1f);
    }

    @Override
    public void text(String s, float x, float y, float scale, int rgb) {
        font.getData().setScale(scale);
        font.setColor((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, 1f);
        font.draw(batch, s, x, viewport.getWorldHeight() - y);
    }

    @Override
    public float textWidth(String s, float scale) {
        font.getData().setScale(scale);
        layout.setText(font, s);
        return layout.width;
    }

    private FileHandle audio(String name) {
        for (String ext : new String[] {".ogg", ".wav", ".mp3"}) {
            FileHandle f = Gdx.files.internal("audio/" + name + ext);
            if (f.exists()) return f;
        }
        return null;
    }

    @Override
    public void sound(String name) {
        if (!sounds.containsKey(name)) {
            FileHandle f = audio(name);
            sounds.put(name, f == null ? null : Gdx.audio.newSound(f));
        }
        Sound s = sounds.get(name);
        if (s != null) s.play(0.8f);
    }

    @Override
    public void music(String name) {
        if (name.equals(musicName)) return;
        musicName = name;
        if (music != null) { music.dispose(); music = null; }
        FileHandle f = audio(name);
        if (f != null) {
            music = Gdx.audio.newMusic(f);
            music.setLooping(true);
            music.setVolume(0.5f);
            music.play();
        }
    }

    @Override
    public String load() {
        FileHandle f = Gdx.files.local("save.txt");
        return f.exists() ? f.readString("UTF-8") : null;
    }

    @Override
    public void save(String data) {
        FileHandle tmp = Gdx.files.local("save.tmp");
        tmp.writeString(data, false, "UTF-8");
        tmp.moveTo(Gdx.files.local("save.txt"));
    }

    @Override
    public void resize(int width, int height) { viewport.update(width, height, true); }

    @Override
    public void pause() { game.save(); }

    @Override
    public void dispose() {
        batch.dispose();
        font.dispose();
        white.dispose();
        missing.dispose();
        for (Texture t : textures.values()) if (t != missing) t.dispose();
        for (Sound s : sounds.values()) if (s != null) s.dispose();
        if (music != null) music.dispose();
    }
}
