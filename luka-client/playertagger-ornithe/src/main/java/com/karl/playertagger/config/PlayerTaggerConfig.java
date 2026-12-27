package com.karl.playertagger.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.karl.playertagger.data.TagManager;
import com.karl.playertagger.gui.GuiAddPlayerStep1;
import com.karl.playertagger.gui.GuiPlayerTaggerConfig;
import com.karl.playertagger.gui.GuiTagList;
import com.karl.playertagger.gui.GuiUtils;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.Reader;
import net.minecraft.client.gui.GuiScreen;

public class PlayerTaggerConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static File settingsFile;
    private static File configFolder;
    private static final String DEFAULT_URL = "https://playertagger-db-default-rtdb.europe-west1.firebasedatabase.app/players.json";

    public static boolean enabled = true;
    public static boolean nametagTagging = true;
    public static boolean showSubBadge = true;
    public static boolean colorNametag = true;
    public static int nametagStyle = 0;
    public static boolean tabListTagging = true;
    public static boolean alertsEnabled = true;
    public static boolean alertSound = true;
    public static boolean firebaseEnabled = true;
    public static boolean firebaseAutoUpload = true;
    public static String firebaseUrl = DEFAULT_URL;
    public static String firebaseAuth = "";
    public static float syncIntervalMinutes = 10.0f;

    public transient Runnable openListButton = new Runnable() {
        @Override
        public void run() {
            GuiUtils.displayScreen(new GuiTagList(null));
        }
    };

    public transient Runnable addPlayerButton = new Runnable() {
        @Override
        public void run() {
            GuiUtils.displayScreen(new GuiAddPlayerStep1(null));
        }
    };

    public transient Runnable syncNowButton = new Runnable() {
        @Override
        public void run() {
            TagManager.getInstance().syncFromFirebase(true);
        }
    };

    public transient Runnable uploadButton = new Runnable() {
        @Override
        public void run() {
            TagManager.getInstance().uploadAllToFirebase(true);
        }
    };

    public transient Runnable openFolderButton = new Runnable() {
        @Override
        public void run() {
            openConfigFolder();
        }
    };

    public PlayerTaggerConfig() {
        if (firebaseUrl == null || firebaseUrl.trim().isEmpty()) {
            firebaseUrl = DEFAULT_URL;
        }
    }

    public static void openConfigScreen(GuiScreen parent) {
        GuiUtils.displayScreen(new GuiPlayerTaggerConfig(parent));
    }

    public static void openConfigFolder() {
        File folder = configFolder != null ? configFolder : new File("config/playertagger");
        if (!folder.exists()) {
            folder.mkdirs();
        }
        try {
            String os = System.getProperty("os.name", "").toLowerCase();
            if (os.contains("mac")) {
                Runtime.getRuntime().exec(new String[]{"open", folder.getAbsolutePath()});
            } else if (os.contains("win")) {
                Runtime.getRuntime().exec(new String[]{"explorer", folder.getAbsolutePath()});
            } else {
                Runtime.getRuntime().exec(new String[]{"xdg-open", folder.getAbsolutePath()});
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void initPersistence(File configDir) {
        configFolder = configDir;
        settingsFile = new File(configDir, "settings.json");
        PlayerTaggerConfig.loadCustomSettings();
        Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
            @Override
            public void run() {
                PlayerTaggerConfig.saveCustomSettings();
            }
        }));
    }

    public static void loadCustomSettings() {
        if (settingsFile == null) {
            return;
        }
        if (!settingsFile.exists()) {
            PlayerTaggerConfig.saveCustomSettings();
            return;
        }
        try (FileReader reader = new FileReader(settingsFile)) {
            JsonObject json = GSON.fromJson((Reader) reader, JsonObject.class);
            if (json == null) {
                return;
            }
            if (json.has("enabled")) {
                enabled = json.get("enabled").getAsBoolean();
            }
            if (json.has("nametagTagging")) {
                nametagTagging = json.get("nametagTagging").getAsBoolean();
            }
            if (json.has("showSubBadge")) {
                showSubBadge = json.get("showSubBadge").getAsBoolean();
            }
            if (json.has("colorNametag")) {
                colorNametag = json.get("colorNametag").getAsBoolean();
            }
            if (json.has("nametagStyle")) {
                nametagStyle = json.get("nametagStyle").getAsInt();
            }
            if (json.has("tabListTagging")) {
                tabListTagging = json.get("tabListTagging").getAsBoolean();
            }
            if (json.has("alertsEnabled")) {
                alertsEnabled = json.get("alertsEnabled").getAsBoolean();
            }
            if (json.has("alertSound")) {
                alertSound = json.get("alertSound").getAsBoolean();
            }
            if (json.has("firebaseEnabled")) {
                firebaseEnabled = json.get("firebaseEnabled").getAsBoolean();
            }
            if (json.has("firebaseAutoUpload")) {
                firebaseAutoUpload = json.get("firebaseAutoUpload").getAsBoolean();
            }
            if (json.has("firebaseUrl")) {
                String url = json.get("firebaseUrl").getAsString();
                firebaseUrl = (url != null && !url.trim().isEmpty()) ? url : DEFAULT_URL;
            } else {
                firebaseUrl = DEFAULT_URL;
            }
            if (json.has("firebaseAuth")) {
                firebaseAuth = json.get("firebaseAuth").getAsString();
            }
            if (json.has("syncIntervalMinutes")) {
                syncIntervalMinutes = json.get("syncIntervalMinutes").getAsFloat();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void saveCustomSettings() {
        if (settingsFile == null) {
            return;
        }
        try {
            if (!settingsFile.getParentFile().exists()) {
                settingsFile.getParentFile().mkdirs();
            }
            if (firebaseUrl == null || firebaseUrl.trim().isEmpty()) {
                firebaseUrl = DEFAULT_URL;
            }
            JsonObject json = new JsonObject();
            json.addProperty("enabled", enabled);
            json.addProperty("nametagTagging", nametagTagging);
            json.addProperty("showSubBadge", showSubBadge);
            json.addProperty("colorNametag", colorNametag);
            json.addProperty("nametagStyle", nametagStyle);
            json.addProperty("tabListTagging", tabListTagging);
            json.addProperty("alertsEnabled", alertsEnabled);
            json.addProperty("alertSound", alertSound);
            json.addProperty("firebaseEnabled", firebaseEnabled);
            json.addProperty("firebaseAutoUpload", firebaseAutoUpload);
            json.addProperty("firebaseUrl", firebaseUrl);
            json.addProperty("firebaseAuth", firebaseAuth);
            json.addProperty("syncIntervalMinutes", syncIntervalMinutes);
            try (FileWriter writer = new FileWriter(settingsFile)) {
                GSON.toJson((JsonElement) json, writer);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public void save() {
        PlayerTaggerConfig.saveCustomSettings();
    }
}
