package com.kebunrpg.game;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;

public class GameMain extends Game {
    public static final int VIRTUAL_WIDTH = 384;
    public static final int VIRTUAL_HEIGHT = 224;

    public SpriteBatch batch;

    @Override
    public void create() {
        batch = new SpriteBatch();
        setScreen(new PlayScreen(this));
    }

    @Override
    public void dispose() {
        if (getScreen() != null) getScreen().dispose();
        super.dispose();
        if (batch != null) batch.dispose();
    }
}
