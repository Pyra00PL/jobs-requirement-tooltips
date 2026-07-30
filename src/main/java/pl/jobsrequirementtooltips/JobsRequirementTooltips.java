package pl.jobsrequirementtooltips;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

@Mod(value = JobsRequirementTooltips.MOD_ID, dist = Dist.CLIENT)
public final class JobsRequirementTooltips {
    public static final String MOD_ID = "jobsrequirementtooltips";
    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static final long RESCAN_INTERVAL_MS = 2_000L;

    private final Map<ResourceLocation, List<Requirement>> requirements = new ConcurrentHashMap<>();
    private volatile long lastScanTime;
    private volatile Path lastWorldRoot;

    public JobsRequirementTooltips(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(this::onItemTooltip);
    }

    private void onItemTooltip(ItemTooltipEvent event) {
        refreshIfNeeded();

        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem());
        List<Requirement> itemRequirements = requirements.get(itemId);
        if (itemRequirements == null || itemRequirements.isEmpty()) {
            return;
        }

        event.getToolTip().add(Component.empty());
        event.getToolTip().add(Component.translatable("tooltip.jobsrequirementtooltips.header")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));

        for (Requirement requirement : itemRequirements) {
            event.getToolTip().add(Component.literal(" • ").withStyle(ChatFormatting.DARK_GRAY)
                    .append(Component.literal(requirement.actionLabel()).withStyle(ChatFormatting.YELLOW))
                    .append(Component.literal(": ").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal(prettyJobName(requirement.job())).withStyle(ChatFormatting.AQUA))
                    .append(Component.literal(" " + requirement.level()).withStyle(ChatFormatting.WHITE)));
        }
    }

    private void refreshIfNeeded() {
        long now = System.currentTimeMillis();
        if (now - lastScanTime < RESCAN_INTERVAL_MS) {
            return;
        }
        lastScanTime = now;

        MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null) {
            if (lastWorldRoot != null) {
                lastWorldRoot = null;
                requirements.clear();
            }
            return;
        }

        Path worldRoot = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        lastWorldRoot = worldRoot;
        scanDatapacks(worldRoot.resolve("datapacks"));
    }

    private void scanDatapacks(Path datapacksDirectory) {
        Map<ResourceLocation, List<Requirement>> found = new LinkedHashMap<>();

        if (!Files.isDirectory(datapacksDirectory)) {
            requirements.clear();
            return;
        }

        try (var entries = Files.list(datapacksDirectory)) {
            entries.sorted(Comparator.comparing(path -> path.getFileName().toString().toLowerCase(Locale.ROOT)))
                    .forEach(path -> {
                        try {
                            if (Files.isDirectory(path)) {
                                scanFolderPack(path, found);
                            } else if (path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".zip")) {
                                scanZipPack(path, found);
                            }
                        } catch (Exception exception) {
                            LOGGER.warn("Nie udało się odczytać datapacka {}", path, exception);
                        }
                    });
        } catch (IOException exception) {
            LOGGER.warn("Nie udało się przeskanować folderu datapacków {}", datapacksDirectory, exception);
        }

        found.replaceAll((id, list) -> mergeRequirements(list));
        requirements.clear();
        requirements.putAll(found);
    }

    private void scanFolderPack(Path packRoot, Map<ResourceLocation, List<Requirement>> target) throws IOException {
        Path data = packRoot.resolve("data");
        if (!Files.isDirectory(data)) {
            return;
        }

        Files.walkFileTree(data, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                String normalized = file.toString().replace('\\', '/');
                if (normalized.contains("/itemrestrictions/restrictions/") && normalized.endsWith(".json")) {
                    try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                        parseRestriction(reader, target);
                    } catch (Exception exception) {
                        LOGGER.warn("Niepoprawna restrykcja {}", file, exception);
                    }
                }
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private void scanZipPack(Path zipPath, Map<ResourceLocation, List<Requirement>> target) throws IOException {
        try (ZipFile zip = new ZipFile(zipPath.toFile())) {
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                if (!entry.isDirectory()
                        && name.startsWith("data/")
                        && name.contains("/itemrestrictions/restrictions/")
                        && name.endsWith(".json")) {
                    try (InputStream stream = zip.getInputStream(entry);
                         Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                        parseRestriction(reader, target);
                    } catch (Exception exception) {
                        LOGGER.warn("Niepoprawna restrykcja {} w {}", name, zipPath, exception);
                    }
                }
            }
        }
    }

    private void parseRestriction(Reader reader, Map<ResourceLocation, List<Requirement>> target) {
        JsonElement rootElement = JsonParser.parseReader(reader);
        if (!rootElement.isJsonObject()) {
            return;
        }

        JsonObject root = rootElement.getAsJsonObject();
        Set<ResourceLocation> itemIds = findItems(root);
        if (itemIds.isEmpty()) {
            return;
        }

        JsonArray types = root.has("types") && root.get("types").isJsonArray()
                ? root.getAsJsonArray("types") : new JsonArray();

        if (!root.has("conditions") || !root.get("conditions").isJsonArray()) {
            return;
        }

        for (JsonElement conditionElement : root.getAsJsonArray("conditions")) {
            if (!conditionElement.isJsonObject()) {
                continue;
            }
            JsonObject condition = conditionElement.getAsJsonObject();
            if (!"jobsplus:job_level".equals(getString(condition, "type"))) {
                continue;
            }

            String job = getString(condition, "job");
            int level = condition.has("level") ? condition.get("level").getAsInt() : 0;
            boolean inverted = !condition.has("inverted") || condition.get("inverted").getAsBoolean();
            if (job == null || level <= 0 || !inverted) {
                continue;
            }

            Set<String> actionLabels = actionLabels(types);
            for (ResourceLocation itemId : itemIds) {
                for (String actionLabel : actionLabels) {
                    target.computeIfAbsent(itemId, ignored -> new ArrayList<>())
                            .add(new Requirement(actionLabel, job, level));
                }
            }
        }
    }

    private static Set<ResourceLocation> findItems(JsonObject root) {
        Set<ResourceLocation> ids = new LinkedHashSet<>();
        readItemObject(root.get("icon"), ids);

        if (root.has("items") && root.get("items").isJsonArray()) {
            for (JsonElement element : root.getAsJsonArray("items")) {
                if (element.isJsonPrimitive()) {
                    addId(element.getAsString(), ids);
                } else {
                    readItemObject(element, ids);
                }
            }
        }

        if (root.has("conditions") && root.get("conditions").isJsonArray()) {
            for (JsonElement conditionElement : root.getAsJsonArray("conditions")) {
                if (!conditionElement.isJsonObject()) {
                    continue;
                }
                JsonObject condition = conditionElement.getAsJsonObject();
                if ("arc:item".equals(getString(condition, "type"))) {
                    readItemObject(condition.get("item"), ids);
                }
            }
        }
        return ids;
    }

    private static void readItemObject(JsonElement element, Set<ResourceLocation> ids) {
        if (element == null) {
            return;
        }
        if (element.isJsonPrimitive()) {
            addId(element.getAsString(), ids);
        } else if (element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            addId(getString(object, "id"), ids);
        }
    }

    private static void addId(String text, Set<ResourceLocation> ids) {
        if (text == null) {
            return;
        }
        ResourceLocation id = ResourceLocation.tryParse(text);
        if (id != null) {
            ids.add(id);
        }
    }

    private static Set<String> actionLabels(JsonArray types) {
        Set<String> labels = new LinkedHashSet<>();
        for (JsonElement element : types) {
            if (!element.isJsonPrimitive()) {
                continue;
            }
            switch (element.getAsString()) {
                case "craft" -> labels.add("Craftowanie");
                case "enchant" -> labels.add("Enchantowanie");
                case "repair" -> labels.add("Naprawianie");
                case "equip", "armor" -> labels.add("Zakładanie");
                case "use_item", "item_break_block", "hurt_entity", "use" -> labels.add("Używanie");
                default -> { }
            }
        }
        if (labels.isEmpty()) {
            labels.add("Używanie");
        }
        return labels;
    }

    private static List<Requirement> mergeRequirements(List<Requirement> input) {
        return input.stream().distinct()
                .sorted(Comparator.comparing(Requirement::actionLabel)
                        .thenComparing(Requirement::job)
                        .thenComparingInt(Requirement::level))
                .toList();
    }

    private static String prettyJobName(String jobId) {
        String path = jobId.contains(":") ? jobId.substring(jobId.indexOf(':') + 1) : jobId;
        return switch (path) {
            case "smith" -> "Kowal";
            case "warrior" -> "Wojownik";
            case "miner" -> "Górnik";
            case "lumberjack" -> "Drwal";
            case "farmer" -> "Rolnik";
            case "enchanter" -> "Zaklinacz";
            case "hunter" -> "Łowca";
            case "fisherman" -> "Rybak";
            case "builder" -> "Budowniczy";
            default -> capitalize(path.replace('_', ' '));
        };
    }

    private static String capitalize(String text) {
        if (text.isBlank()) {
            return text;
        }
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    private static String getString(JsonObject object, String key) {
        return object.has(key) && object.get(key).isJsonPrimitive() ? object.get(key).getAsString() : null;
    }

    private record Requirement(String actionLabel, String job, int level) { }
}
