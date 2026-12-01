package io.github.gwsheridan.frontierunbound.client;

import io.github.gwsheridan.frontierunbound.FrontierGuardian;
import io.github.gwsheridan.frontierunbound.mixin.client.ReloadableServerResourcesAccessor;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;

final class RegistryBrowserCatalog {
    private static final Identifier COMMON_BOSSES = Identifier.fromNamespaceAndPath("c", "bosses");
    private static final Identifier VANILLA_BOSSES = Identifier.withDefaultNamespace("bosses");

    private final WorldCreationContext world;

    RegistryBrowserCatalog(WorldCreationContext world) {
        this.world = world;
    }

    List<Entry> entries(Category category) {
        var features = world.dataConfiguration().enabledFeatures();
        return switch (category) {
            case BLOCKS -> BuiltInRegistries.BLOCK.entrySet().stream().filter(entry -> entry.getValue().isEnabled(features))
                .map(entry -> new Entry(entry.getKey().identifier().toString(), entry.getValue().getName().getString(),
                    entry.getValue().asItem().getDefaultInstance())).toList();
            case ITEMS -> BuiltInRegistries.ITEM.entrySet().stream().filter(entry -> entry.getValue().isEnabled(features))
                .map(entry -> {
                    var stack = entry.getValue().getDefaultInstance();
                    return new Entry(entry.getKey().identifier().toString(), entry.getValue().getName(stack).getString(), stack);
                }).toList();
            case ENTITIES -> entities().toList();
            case BOSSES -> {
                var tagged = taggedBosses();
                yield entities().filter(entry -> tagged.contains(entry.id()) || entry.id().equals(FrontierGuardian.ID.toString())
                    || entry.id().equals("minecraft:ender_dragon") || entry.id().equals("minecraft:wither")).toList();
            }
            case BIOMES -> namedEntries(registryIds(Registries.BIOME), "biome");
            case STRUCTURES -> namedEntries(registryIds(Registries.STRUCTURE), "structure");
            case DIMENSIONS -> namedEntries(Stream.concat(world.datapackDimensions().keySet().stream(),
                world.selectedDimensions().dimensions().keySet().stream().map(ResourceKey::identifier)).distinct(), "dimension");
            case ADVANCEMENTS -> world.dataPackResources().getAdvancements().getAllAdvancements().stream().map(holder -> {
                var display = holder.value().display();
                return new Entry(holder.id().toString(), display.map(value -> value.title().getString()).orElseGet(() -> readable(holder.id())),
                    display.map(value -> value.icon().create()).orElse(ItemStack.EMPTY));
            }).toList();
            case RECIPES -> world.dataPackResources().getRecipeManager().getRecipes().stream().map(RegistryBrowserCatalog::recipe).toList();
            case TAGS -> registriesWithTags().flatMap(registry -> registry.listTagIds().map(tag ->
                new Entry("#" + tag.location(), readable(registry.key().identifier()) + " · " + readable(tag.location()),
                    ItemStack.EMPTY))).toList();
        };
    }

    private Stream<Entry> entities() {
        var features = world.dataConfiguration().enabledFeatures();
        return BuiltInRegistries.ENTITY_TYPE.entrySet().stream().filter(entry -> entry.getValue().isEnabled(features)).map(entry -> {
            EntityType<?> type = entry.getValue();
            var icon = SpawnEggItem.byId(type).map(holder -> holder.value().getDefaultInstance()).orElse(ItemStack.EMPTY);
            return new Entry(entry.getKey().identifier().toString(), type.getDescription().getString(), icon);
        });
    }

    private Set<String> taggedBosses() {
        return registriesWithTags().filter(registry -> registry.key().equals(Registries.ENTITY_TYPE))
            .flatMap(HolderLookup::listTags)
            .filter(tag -> tag.key().location().equals(COMMON_BOSSES) || tag.key().location().equals(VANILLA_BOSSES))
            .flatMap(tag -> tag.stream()).flatMap(holder -> holder.unwrapKey().stream())
            .map(key -> key.identifier().toString()).collect(Collectors.toSet());
    }

    private Stream<HolderLookup.RegistryLookup<?>> registriesWithTags() {
        var pending = ((ReloadableServerResourcesAccessor) world.dataPackResources()).frontier$pendingTags();
        var keys = pending.stream().map(Registry.PendingTags::key).collect(Collectors.toSet());
        return Stream.concat(pending.stream().map(Registry.PendingTags::lookup),
            world.dataPackResources().fullRegistries().lookup().listRegistries().filter(registry -> !keys.contains(registry.key())));
    }

    private <T> Stream<Identifier> registryIds(ResourceKey<? extends Registry<T>> registry) {
        return world.worldgenLoadContext().lookup(registry).stream().flatMap(HolderLookup::listElementIds)
            .map(ResourceKey::identifier);
    }

    private static List<Entry> namedEntries(Stream<Identifier> ids, String prefix) {
        return ids.map(id -> {
            String key = id.toLanguageKey(prefix);
            String name = Language.getInstance().has(key) ? Component.translatable(key).getString() : readable(id);
            return new Entry(id.toString(), name, ItemStack.EMPTY);
        }).toList();
    }

    private static Entry recipe(RecipeHolder<?> recipe) {
        var icon = recipe.value().display().stream().map(RecipeDisplay::result).map(result -> switch (result) {
            case SlotDisplay.ItemStackSlotDisplay stack -> stack.stack().create();
            case SlotDisplay.ItemSlotDisplay item -> item.item().value().getDefaultInstance();
            default -> ItemStack.EMPTY;
        }).filter(stack -> !stack.isEmpty()).findFirst().orElse(ItemStack.EMPTY);
        var id = recipe.id().identifier();
        return new Entry(id.toString(), icon.isEmpty() ? readable(id) : icon.getHoverName().getString(), icon);
    }

    private static String readable(Identifier id) {
        return Arrays.stream(id.getPath().split("[/_-]+")).filter(word -> !word.isEmpty())
            .map(word -> word.substring(0, 1).toUpperCase(Locale.ROOT) + word.substring(1))
            .collect(Collectors.joining(" "));
    }

    record Entry(String id, String name, ItemStack icon) {}

    enum Category {
        BLOCKS(Items.BRICKS), ITEMS(Items.BUNDLE), ENTITIES(Items.PIG_SPAWN_EGG), BOSSES(Items.DRAGON_HEAD),
        BIOMES(Items.GRASS_BLOCK), STRUCTURES(Items.STRUCTURE_BLOCK), DIMENSIONS(Items.OBSIDIAN),
        ADVANCEMENTS(Items.KNOWLEDGE_BOOK), RECIPES(Items.CRAFTING_TABLE), TAGS(Items.NAME_TAG);

        private final Item fallback;

        Category(Item fallback) {
            this.fallback = fallback;
        }

        ItemStack icon(Entry entry) {
            return entry.icon().isEmpty() ? fallback.getDefaultInstance() : entry.icon();
        }
    }
}
