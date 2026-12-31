package enchbot;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class Config {
    public String item = "diamond_sword";
    public String wanted = "sharpness:4";
    public List<int[]> blocks = new ArrayList<>();
    public List<int[]> route = new ArrayList<>();
    public int[] table, grindstone, chest;

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("enchbot.json"); }

    static Config load() {
        try { return new Gson().fromJson(Files.readString(file()), Config.class); }
        catch (Exception e) { return new Config(); }
    }

    void save() {
        try { Files.writeString(file(), new Gson().toJson(this)); }
        catch (Exception e) { e.printStackTrace(); }
    }
}
