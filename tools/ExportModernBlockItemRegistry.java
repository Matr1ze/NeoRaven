import java.nio.file.*;
import com.google.gson.*;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.BlockItem;

/** Canonical BlockItem identities from the exact source game's initialized registry. */
public final class ExportModernBlockItemRegistry {
    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();
        JsonArray result = new JsonArray();
        for (Item item : BuiltInRegistries.ITEM) if (item instanceof BlockItem blockItem) {
            JsonObject record = new JsonObject();
            record.addProperty("name", BuiltInRegistries.ITEM.getKey(item).getPath());
            record.addProperty("sourceId", BuiltInRegistries.ITEM.getId(item));
            record.addProperty("block", BuiltInRegistries.BLOCK.getKey(blockItem.getBlock()).getPath());
            result.add(record);
        }
        Files.writeString(Path.of(args[0]), new Gson().toJson(result));
        System.out.println("Exported " + result.size() + " official BlockItem identities.");
    }
}
