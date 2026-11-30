package io.github.gwsheridan.frontierunbound;

import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.block.Block;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class DatapackBlockRewards {
    private static final Logger LOG = LoggerFactory.getLogger(FrontierServer.MOD_ID);
    private static final FileToIdConverter FILES = FileToIdConverter.json("frontierunbound/block_rewards");

    private ResourceManager checkedResources;
    private Map<Block, Long> active = Map.of();
    private String lastError;

    void refresh(ResourceManager resources) {
        if (resources == checkedResources) {
            return;
        }
        checkedResources = resources;
        try {
            var loaded = load(resources);
            if (!active.isEmpty() || !loaded.isEmpty() || lastError != null) {
                LOG.info("Loaded {} Frontier datapack block reward rules", loaded.size());
            }
            active = loaded;
            lastError = null;
        } catch (IOException exception) {
            lastError = exception.getMessage();
            LOG.warn("Rejected Frontier datapack block rewards. Keeping {} active rules. {}", active.size(), lastError);
        }
    }

    Long reward(Block block) {
        return active.get(block);
    }

    String status() {
        return lastError == null ? "Frontier datapack block rewards: " + active.size() + " active."
            : "Frontier rejected the block rewards. Keeping " + active.size() + " active.\n" + lastError;
    }

    private static Map<Block, Long> load(ResourceManager resources) throws IOException {
        var files = FILES.listMatchingResources(resources);
        var rewards = new HashMap<Block, Long>();
        for (var file : files.keySet().stream().sorted().toList()) {
            var resource = files.get(file);
            try {
                var rule = read(resource);
                if (rewards.putIfAbsent(rule.block(), rule.xp()) != null) {
                    throw new IllegalArgumentException("More than one rule targets " + BuiltInRegistries.BLOCK.getKey(rule.block()));
                }
            } catch (IOException | IllegalArgumentException | IllegalStateException exception) {
                throw new IOException(FILES.fileToId(file) + " (" + resource.sourcePackId() + "): "
                    + exception.getMessage(), exception);
            }
        }
        return Map.copyOf(rewards);
    }

    private static Rule read(Resource resource) throws IOException {
        try (var json = new JsonReader(resource.openAsReader())) {
            json.setStrictness(Strictness.STRICT);
            json.beginObject();
            Block block = null;
            Long xp = null;
            while (json.hasNext()) {
                switch (json.nextName()) {
                    case "block" -> {
                        if (block != null || json.peek() != JsonToken.STRING) {
                            throw new IllegalArgumentException("Expected one namespaced block ID");
                        }
                        String name = json.nextString();
                        var id = name.indexOf(':') > 0 ? Identifier.tryParse(name) : null;
                        if (id == null) {
                            throw new IllegalArgumentException("Invalid namespaced block ID " + name);
                        }
                        block = BuiltInRegistries.BLOCK.getOptional(id)
                            .orElseThrow(() -> new IllegalArgumentException("Unknown block " + id));
                    }
                    case "fxp" -> {
                        if (xp != null || json.peek() != JsonToken.NUMBER) {
                            throw new IllegalArgumentException("Expected one non-negative integer fxp value");
                        }
                        try {
                            xp = Long.parseLong(json.nextString());
                        } catch (NumberFormatException exception) {
                            throw new IllegalArgumentException("Expected fxp to be a non-negative 64-bit integer", exception);
                        }
                        if (xp < 0) {
                            throw new IllegalArgumentException("Expected fxp to be non-negative");
                        }
                    }
                    default -> throw new IllegalArgumentException("Expected only block and fxp fields");
                }
            }
            json.endObject();
            if (block == null || xp == null || json.peek() != JsonToken.END_DOCUMENT) {
                throw new IllegalArgumentException("Expected one object containing block and fxp");
            }
            return new Rule(block, xp);
        }
    }

    private record Rule(Block block, long xp) {
    }
}
