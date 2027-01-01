package net.fabricmc.loader.api;
import java.nio.file.Path;
public interface FabricLoader {
    static FabricLoader getInstance(){return ()->Path.of("config");}
    Path getConfigDir();
}
