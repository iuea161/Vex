package com.karl.playertagger;

import com.karl.playertagger.command.TagCommand;
import com.karl.playertagger.config.PlayerTaggerConfig;
import com.karl.playertagger.data.TagManager;
import com.karl.playertagger.render.AlertManager;
import com.karl.playertagger.render.NametagRenderer;
import com.karl.playertagger.render.TabListHandler;
import java.io.File;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public class PlayerTaggerMod implements ClientModInitializer {
    public static final String MODID = "playertagger";
    public static final String NAME = "Player Tagger";
    public static final String VERSION = "1.0.0";
    public static PlayerTaggerMod instance;
    public static PlayerTaggerConfig config;
    public static NametagRenderer nametagRenderer;
    public static TabListHandler tabListHandler;
    public static AlertManager alertManager;
    public static TagCommand tagCommand;

    @Override
    public void onInitializeClient() {
        instance = this;
        File configDir = new File(FabricLoader.getInstance().getConfigDir().toFile(), MODID);
        PlayerTaggerConfig.initPersistence(configDir);
        TagManager.getInstance().init(configDir);
        config = new PlayerTaggerConfig();
        nametagRenderer = new NametagRenderer();
        tabListHandler = new TabListHandler();
        alertManager = new AlertManager();
        tagCommand = new TagCommand();
    }
}
