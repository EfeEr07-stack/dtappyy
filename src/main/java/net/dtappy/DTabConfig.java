package net.dtappy;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class DTabConfig {
    /** Wartezeit zwischen den Schritten in Ticks (1 Tick = 50 ms). 0 = alles so schnell wie moeglich. */
    public int delayTicks = 1;
    public boolean useInventory = true;
    public boolean switchBack = true;

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("dtappy.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public static final DTabConfig I = load();

    private static DTabConfig load() {
        try {
            if (Files.exists(FILE)) {
                DTabConfig c = GSON.fromJson(Files.readString(FILE), DTabConfig.class);
                if (c != null) return c;
            }
        } catch (Exception ignored) {}
        return new DTabConfig();
    }

    public static void save() {
        try {
            Files.writeString(FILE, GSON.toJson(I));
        } catch (IOException ignored) {}
    }
}
