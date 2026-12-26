package io.github.apiiidj.krypton.modules;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import meteordevelopment.meteorclient.MeteorClient;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.ColorSetting;
import meteordevelopment.meteorclient.settings.EnumSetting;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.systems.waypoints.Waypoint;
import meteordevelopment.meteorclient.systems.waypoints.Waypoints;
import meteordevelopment.meteorclient.utils.player.ChatUtils;
import meteordevelopment.meteorclient.utils.player.PlayerUtils;
import meteordevelopment.meteorclient.utils.render.RenderUtils;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.WorldChunk;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static meteordevelopment.meteorclient.MeteorClient.mc;

/**
 * Finds player bases around you on SMPs: scans the block entities and
 * entities of every loaded chunk in range (chests, beds, enchanting tables,
 * armor stands, villagers, named animals…) and clusters nearby hits.
 * Every detected block scores points (a beacon is worth more than a sign);
 * clusters tier up from Camp to Base to Large base. Sites are remembered
 * per world and dimension between sessions, merged with fresh scans, drawn
 * with highlight boxes (plus optional per-block boxes and tracers), and
 * announced in chat the first time they cross your notify tier.
 */
public final class BaseFinder extends Module {
    public enum Tier { Camp, Base, Large }

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Integer> radius = sgGeneral.add(new IntSetting.Builder()
        .name("radius")
        .description("Scan radius in blocks. Only loaded chunks are scanned.")
        .defaultValue(192)
        .range(32, 512)
        .sliderRange(32, 512)
        .build());

    private final Setting<Integer> scanInterval = sgGeneral.add(new IntSetting.Builder()
        .name("scan-interval")
        .description("Ticks between scans.")
        .defaultValue(200)
        .range(20, 1200)
        .sliderRange(20, 600)
        .build());

    private final Setting<Integer> clusterRadius = sgGeneral.add(new IntSetting.Builder()
        .name("cluster-radius")
        .description("Detected blocks closer than this (blocks) belong to the same site.")
        .defaultValue(24)
        .range(8, 64)
        .sliderRange(8, 64)
        .build());

    private final Setting<Boolean> requireVariety = sgGeneral.add(new BoolSetting.Builder()
        .name("require-variety")
        .description("A site must contain at least two different block/entity types (fights false positives like a lone dungeon chest).")
        .defaultValue(true)
        .build());

    private final Setting<Integer> ignoreRadius = sgGeneral.add(new IntSetting.Builder()
        .name("ignore-radius")
        .description("Ignore sites closer than this to you, e.g. your own base. 0 disables.")
        .defaultValue(0)
        .range(0, 256)
        .sliderRange(0, 256)
        .build());

    private final Setting<Integer> campScore = sgGeneral.add(new IntSetting.Builder()
        .name("camp-score")
        .description("Score at which a cluster counts as a camp.")
        .defaultValue(8)
        .range(1, 100)
        .sliderRange(1, 100)
        .build());

    private final Setting<Integer> baseScore = sgGeneral.add(new IntSetting.Builder()
        .name("base-score")
        .description("Score at which a cluster counts as a base.")
        .defaultValue(20)
        .range(1, 200)
        .sliderRange(1, 200)
        .build());

    private final Setting<Integer> largeScore = sgGeneral.add(new IntSetting.Builder()
        .name("large-score")
        .description("Score at which a cluster counts as a large base.")
        .defaultValue(45)
        .range(1, 500)
        .sliderRange(1, 500)
        .build());

    private final Setting<Tier> minTier = sgGeneral.add(new EnumSetting.Builder<Tier>()
        .name("min-tier")
        .description("Only render sites at or above this tier.")
        .defaultValue(Tier.Camp)
        .build());

    private final Setting<Tier> notifyTier = sgGeneral.add(new EnumSetting.Builder<Tier>()
        .name("notify-tier")
        .description("Announce new sites at or above this tier in chat.")
        .defaultValue(Tier.Camp)
        .build());

    private final Setting<Boolean> remember = sgGeneral.add(new BoolSetting.Builder()
        .name("remember")
        .description("Remember sites between sessions, per world and dimension (krypton-basefinder.json).")
        .defaultValue(true)
        .build());

    private final Setting<Boolean> waypoints = sgGeneral.add(new BoolSetting.Builder()
        .name("waypoint")
        .description("Create a Meteor waypoint at newly announced sites.")
        .defaultValue(false)
        .build());

    private final Setting<Boolean> storageBlocks = sgGeneral.add(new BoolSetting.Builder()
        .name("storage")
        .description("Chests, barrels, shulker boxes, furnaces, hoppers…")
        .defaultValue(true)
        .build());

    private final Setting<Boolean> utilityBlocks = sgGeneral.add(new BoolSetting.Builder()
        .name("utility")
        .description("Enchanting tables, brewing stands, beacons, crafting gear…")
        .defaultValue(true)
        .build());

    private final Setting<Boolean> livingBlocks = sgGeneral.add(new BoolSetting.Builder()
        .name("living")
        .description("Beds, signs, banners…")
        .defaultValue(true)
        .build());

    private final Setting<Boolean> entities = sgGeneral.add(new BoolSetting.Builder()
        .name("entities")
        .description("Armor stands, item frames, paintings, villagers, chest boats/minecarts, horses, named animals…")
        .defaultValue(true)
        .build());

    private final Setting<Boolean> boxes = sgGeneral.add(new BoolSetting.Builder()
        .name("base-boxes")
        .description("Draw a highlight box around each detected site.")
        .defaultValue(true)
        .build());

    private final Setting<Boolean> blockBoxes = sgGeneral.add(new BoolSetting.Builder()
        .name("block-boxes")
        .description("Draw a small box around every detected block (can be heavy for large bases).")
        .defaultValue(false)
        .build());

    private final Setting<Boolean> tracers = sgGeneral.add(new BoolSetting.Builder()
        .name("tracers")
        .description("Draw lines from you to each detected site.")
        .defaultValue(false)
        .build());

    private final Setting<SettingColor> color = sgGeneral.add(new ColorSetting.Builder()
        .name("color")
        .description("Highlight color.")
        .defaultValue(new SettingColor(76, 217, 160, 110))
        .build());

    private enum Cat { STORAGE, UTILITY, LIVING, ENTITY }

    private record Hit(BlockPos pos, String type, Cat cat) {
    }

    private record CellKey(int x, int y, int z) {
    }

    /** One detected hit kept for rendering/persistence. */
    public record SiteHit(int x, int y, int z, String type) {
    }

    /** A remembered or freshly detected site. */
    public static final class Site {
        public int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        public int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        public int score;
        public int blocks;
        public Tier tier = Tier.Camp;
        public final List<SiteHit> hits = new ArrayList<>();

        public BlockPos center() {
            return new BlockPos((minX + maxX) / 2, (minY + maxY) / 2, (minZ + maxZ) / 2);
        }
    }

    private static final Map<String, Cat> BLOCK_TYPES = new HashMap<>();
    private static final Map<String, Integer> WEIGHTS = new HashMap<>();

    static {
        for (String id : new String[]{"chest", "trapped_chest", "barrel", "shulker_box", "ender_chest",
            "hopper", "furnace", "blast_furnace", "smoker", "dispenser", "dropper", "crafter"}) {
            BLOCK_TYPES.put("minecraft:" + id, Cat.STORAGE);
        }
        for (String id : new String[]{"enchanting_table", "brewing_stand", "beacon", "conduit", "lectern",
            "jukebox", "campfire", "soul_campfire", "decorated_pot", "chiseled_bookshelf", "vault",
            "spawner", "trial_spawner"}) {
            BLOCK_TYPES.put("minecraft:" + id, Cat.UTILITY);
        }
        for (String id : new String[]{"bed", "banner", "sign", "hanging_sign"}) {
            BLOCK_TYPES.put("minecraft:" + id, Cat.LIVING);
        }

        WEIGHTS.put("minecraft:chest", 3);
        WEIGHTS.put("minecraft:trapped_chest", 3);
        WEIGHTS.put("minecraft:barrel", 2);
        WEIGHTS.put("minecraft:shulker_box", 5);
        WEIGHTS.put("minecraft:ender_chest", 4);
        WEIGHTS.put("minecraft:hopper", 2);
        WEIGHTS.put("minecraft:furnace", 2);
        WEIGHTS.put("minecraft:blast_furnace", 2);
        WEIGHTS.put("minecraft:smoker", 2);
        WEIGHTS.put("minecraft:dispenser", 2);
        WEIGHTS.put("minecraft:dropper", 2);
        WEIGHTS.put("minecraft:crafter", 3);
        WEIGHTS.put("minecraft:enchanting_table", 5);
        WEIGHTS.put("minecraft:brewing_stand", 3);
        WEIGHTS.put("minecraft:beacon", 6);
        WEIGHTS.put("minecraft:conduit", 6);
        WEIGHTS.put("minecraft:lectern", 2);
        WEIGHTS.put("minecraft:jukebox", 2);
        WEIGHTS.put("minecraft:campfire", 1);
        WEIGHTS.put("minecraft:soul_campfire", 1);
        WEIGHTS.put("minecraft:decorated_pot", 2);
        WEIGHTS.put("minecraft:chiseled_bookshelf", 3);
        WEIGHTS.put("minecraft:vault", 5);
        WEIGHTS.put("minecraft:spawner", 3);
        WEIGHTS.put("minecraft:trial_spawner", 4);
        WEIGHTS.put("minecraft:bed", 3);
        WEIGHTS.put("minecraft:banner", 1);
        WEIGHTS.put("minecraft:sign", 1);
        WEIGHTS.put("minecraft:hanging_sign", 1);
        WEIGHTS.put("minecraft:armor_stand", 3);
        WEIGHTS.put("minecraft:item_frame", 2);
        WEIGHTS.put("minecraft:glow_item_frame", 2);
        WEIGHTS.put("minecraft:painting", 2);
        WEIGHTS.put("minecraft:villager", 4);
        WEIGHTS.put("minecraft:wandering_trader", 2);
        WEIGHTS.put("minecraft:chest_boat", 3);
        WEIGHTS.put("minecraft:chest_minecart", 3);
        WEIGHTS.put("minecraft:hopper_minecart", 2);
        WEIGHTS.put("minecraft:furnace_minecart", 1);
        WEIGHTS.put("minecraft:horse", 1);
        WEIGHTS.put("minecraft:donkey", 1);
        WEIGHTS.put("minecraft:mule", 1);
        WEIGHTS.put("minecraft:camel", 1);
        WEIGHTS.put("minecraft:llama", 1);
        WEIGHTS.put("minecraft:trader_llama", 1);
        WEIGHTS.put("minecraft:named", 4);
    }

    private static final Set<String> ENTITY_TYPES = Set.of(
        "minecraft:armor_stand", "minecraft:item_frame", "minecraft:glow_item_frame", "minecraft:painting",
        "minecraft:villager", "minecraft:wandering_trader", "minecraft:chest_boat", "minecraft:chest_minecart",
        "minecraft:hopper_minecart", "minecraft:furnace_minecart", "minecraft:horse", "minecraft:donkey",
        "minecraft:mule", "minecraft:camel", "minecraft:llama", "minecraft:trader_llama");

    private static final int CHUNKS_PER_TICK = 24;
    private static final int MAX_BLOCK_BOXES = 256;
    private static final int MAX_STORED_HITS = 128;

    private final List<Hit> hits = new ArrayList<>();
    private final List<int[]> chunkQueue = new ArrayList<>();
    private final Map<String, List<Site>> worldsData = new HashMap<>();
    private final Set<String> notified = new HashSet<>();
    private List<Site> sites = new ArrayList<>();
    private String currentKey;
    private boolean dataLoaded;
    private int chunkIndex;
    private int timer;
    private boolean scanning;
    private ClientWorld lastWorld;

    public BaseFinder(Category category) {
        super(category, "base-finder", "Finds player bases around you and highlights them. Scans block entities and entities of loaded chunks, scores and clusters the hits (camp/base/large base), and remembers sites per world.");
    }

    /** Sites of the current world (remembered + freshly scanned). Live list, read-only for callers. */
    public List<Site> getSites() {
        return sites;
    }

    @Override
    public void onActivate() {
        timer = 0;
        scanning = false;
        currentKey = null;
        lastWorld = null;
    }

    @Override
    public void onDeactivate() {
        scanning = false;
        saveData();
    }

    @Override
    public String getInfoString() {
        if (scanning) return "Scanning…";
        int n = sites.size();
        return n + (n == 1 ? " base" : " bases");
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.world == null || mc.player == null) {
            scanning = false;
            return;
        }

        handleWorldChange();

        if (scanning) {
            int budget = CHUNKS_PER_TICK;
            while (chunkIndex < chunkQueue.size() && budget-- > 0) {
                int[] c = chunkQueue.get(chunkIndex++);
                scanChunk(c[0], c[1]);
            }
            if (chunkIndex >= chunkQueue.size()) finishScan();
        } else if (++timer >= scanInterval.get()) {
            timer = 0;
            startScan();
        }
    }

    @EventHandler
    private void onRender(Render3DEvent event) {
        if (sites.isEmpty()) return;

        SettingColor setting = color.get();
        Color side = new Color(setting.r, setting.g, setting.b, Math.min(setting.a, 90));
        Color line = new Color(setting.r, setting.g, setting.b, 255);
        BlockPos playerPos = mc.player.getBlockPos();
        double renderRangeSq = Math.pow(radius.get() + 64.0, 2);

        for (Site site : sites) {
            if (site.tier.ordinal() < minTier.get().ordinal()) continue;
            if (site.center().getSquaredDistance(playerPos) > renderRangeSq) continue;

            if (boxes.get()) {
                event.renderer.box(site.minX - 1, site.minY - 1, site.minZ - 1,
                    site.maxX + 2, site.maxY + 2, site.maxZ + 2, side, line, ShapeMode.Both, 0);
            }

            if (blockBoxes.get()) {
                int drawn = 0;
                for (SiteHit hit : site.hits) {
                    if (++drawn > MAX_BLOCK_BOXES) break;
                    event.renderer.box(hit.x(), hit.y(), hit.z(), hit.x() + 1, hit.y() + 1, hit.z() + 1,
                        side, line, ShapeMode.Lines, 0);
                }
            }

            if (tracers.get()) {
                BlockPos c = site.center();
                event.renderer.line(RenderUtils.center.x, RenderUtils.center.y, RenderUtils.center.z,
                    c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 0.5, line);
            }
        }
    }

    private boolean catEnabled(Cat cat) {
        return switch (cat) {
            case STORAGE -> storageBlocks.get();
            case UTILITY -> utilityBlocks.get();
            case LIVING -> livingBlocks.get();
            case ENTITY -> entities.get();
        };
    }

    private Tier tierOf(int score) {
        if (score >= largeScore.get()) return Tier.Large;
        if (score >= baseScore.get()) return Tier.Base;
        if (score >= campScore.get()) return Tier.Camp;
        return null;
    }

    private void handleWorldChange() {
        String key = worldKey();
        if (key == null) return;

        if (mc.world != lastWorld || !key.equals(currentKey)) {
            lastWorld = mc.world;
            if (remember.get()) saveData();

            currentKey = key;
            hits.clear();
            scanning = false;
            timer = 0;
            notified.clear();

            if (remember.get()) {
                ensureDataLoaded();
                sites = worldsData.computeIfAbsent(key, k -> new ArrayList<>());
                for (Site site : sites) notified.add(notifyKey(site));
            } else {
                sites = new ArrayList<>();
            }
        }
    }

    private String worldKey() {
        if (mc.world == null) return null;

        String dim = mc.world.getRegistryKey().getValue().toString();
        String where = null;

        try {
            if (mc.getNetworkHandler() != null) {
                ServerInfo info = mc.getNetworkHandler().getServerInfo();
                if (info != null && info.address != null) where = info.address;
            }
        } catch (Throwable ignored) {
        }

        if (where == null) {
            // Singleplayer fallback: the level seed when reachable client-side.
            try {
                Object props = mc.world.getClass().getMethod("getLevelProperties").invoke(mc.world);
                where = "seed:" + props.getClass().getMethod("getSeed").invoke(props);
            } catch (Throwable ignored) {
            }
        }
        if (where == null) where = "local";

        return dim + "@" + where;
    }

    private void startScan() {
        hits.clear();
        chunkQueue.clear();

        int pcx = mc.player.getChunkPos().x;
        int pcz = mc.player.getChunkPos().z;
        int r = Math.max(1, radius.get() / 16);
        for (int x = pcx - r; x <= pcx + r; x++) {
            for (int z = pcz - r; z <= pcz + r; z++) {
                chunkQueue.add(new int[]{x, z});
            }
        }
        chunkIndex = 0;
        scanning = true;

        scanEntities();
    }

    private void scanChunk(int cx, int cz) {
        if (!(mc.world.getChunk(cx, cz) instanceof WorldChunk chunk)) return;

        for (BlockEntity be : chunk.getBlockEntities().values()) {
            Identifier id = Registries.BLOCK_ENTITY_TYPE.getId(be.getType());
            if (id == null) continue;
            Cat cat = BLOCK_TYPES.get(id.toString());
            if (cat == null || !catEnabled(cat)) continue;
            hits.add(new Hit(be.getPos(), id.toString(), cat));
        }
    }

    private void scanEntities() {
        if (!entities.get()) return;

        for (Entity e : mc.world.getEntities()) {
            if (e == mc.player || !e.isAlive()) continue;

            Identifier id = Registries.ENTITY_TYPE.getId(e.getType());
            String typeId = id != null ? id.toString() : "";
            if ("minecraft:player".equals(typeId)) continue;

            String type = null;
            if (ENTITY_TYPES.contains(typeId)) type = typeId;
            else if (e.hasCustomName()) type = "minecraft:named";
            if (type == null) continue;

            hits.add(new Hit(e.getBlockPos(), type, Cat.ENTITY));
        }
    }

    private void finishScan() {
        scanning = false;
        boolean changed = false;

        for (Site candidate : clusterHits()) {
            Tier tier = tierOf(candidate.score);
            if (tier == null) continue;
            candidate.tier = tier;

            BlockPos center = candidate.center();
            if (ignoreRadius.get() > 0 && center.getSquaredDistance(mc.player.getBlockPos()) < (double) ignoreRadius.get() * ignoreRadius.get()) {
                continue;
            }

            Site existing = findNearby(center);
            boolean isNew = existing == null;
            if (isNew) {
                sites.add(candidate);
                existing = candidate;
            } else {
                existing.minX = candidate.minX;
                existing.minY = candidate.minY;
                existing.minZ = candidate.minZ;
                existing.maxX = candidate.maxX;
                existing.maxY = candidate.maxY;
                existing.maxZ = candidate.maxZ;
                existing.score = candidate.score;
                existing.blocks = candidate.blocks;
                existing.tier = candidate.tier;
                existing.hits.clear();
                existing.hits.addAll(candidate.hits);
            }
            changed = true;

            if (existing.tier.ordinal() >= notifyTier.get().ordinal() && notified.add(notifyKey(existing))) {
                int dist = (int) Math.sqrt(center.getSquaredDistance(mc.player.getBlockPos()));
                ChatUtils.info("Base found (%s) at %d, %d, %d (%d detected, score %d, %d m away).",
                    existing.tier.name(), center.getX(), center.getY(), center.getZ(), existing.blocks, existing.score, dist);
                if (waypoints.get()) addWaypoint(existing, center);
            }
        }

        if (changed && remember.get()) saveData();
    }

    private Site findNearby(BlockPos center) {
        int r = clusterRadius.get() + 16;
        for (Site site : sites) {
            BlockPos c = site.center();
            if (Math.abs(c.getX() - center.getX()) <= r
                && Math.abs(c.getZ() - center.getZ()) <= r
                && Math.abs(c.getY() - center.getY()) <= 64) {
                return site;
            }
        }
        return null;
    }

    private String notifyKey(Site site) {
        BlockPos c = site.center();
        return Math.floorDiv(c.getX(), 16) + "," + Math.floorDiv(c.getZ(), 16) + ":" + site.tier.name();
    }

    private void addWaypoint(Site site, BlockPos center) {
        try {
            Waypoint waypoint = new Waypoint.Builder()
                .name("Base (" + site.tier.name() + ")")
                .pos(center)
                .dimension(PlayerUtils.getDimension())
                .build();
            Waypoints.get().add(waypoint);
        } catch (Throwable ignored) {
        }
    }

    /** Groups hits whose positions chain within the cluster radius (spatial-hash union-find), scored. */
    private List<Site> clusterHits() {
        int n = hits.size();
        int[] parent = new int[n];
        for (int i = 0; i < n; i++) parent[i] = i;

        int r = Math.max(1, clusterRadius.get());
        double rSq = (double) r * r;
        Map<CellKey, List<Integer>> grid = new HashMap<>();

        for (int i = 0; i < n; i++) {
            BlockPos p = hits.get(i).pos();
            int gx = Math.floorDiv(p.getX(), r);
            int gy = Math.floorDiv(p.getY(), r);
            int gz = Math.floorDiv(p.getZ(), r);

            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        List<Integer> cell = grid.get(new CellKey(gx + dx, gy + dy, gz + dz));
                        if (cell == null) continue;
                        for (int j : cell) {
                            if (p.getSquaredDistance(hits.get(j).pos()) <= rSq) union(parent, i, j);
                        }
                    }
                }
            }
            grid.computeIfAbsent(new CellKey(gx, gy, gz), k -> new ArrayList<>()).add(i);
        }

        Map<Integer, Site> byRoot = new HashMap<>();
        Map<Integer, Set<String>> typesByRoot = new HashMap<>();
        for (int i = 0; i < n; i++) {
            int root = find(parent, i);
            Hit hit = hits.get(i);
            Site site = byRoot.computeIfAbsent(root, k -> new Site());
            BlockPos p = hit.pos();
            site.minX = Math.min(site.minX, p.getX());
            site.minY = Math.min(site.minY, p.getY());
            site.minZ = Math.min(site.minZ, p.getZ());
            site.maxX = Math.max(site.maxX, p.getX());
            site.maxY = Math.max(site.maxY, p.getY());
            site.maxZ = Math.max(site.maxZ, p.getZ());
            site.blocks++;
            site.score += WEIGHTS.getOrDefault(hit.type(), 1);
            if (site.hits.size() < MAX_STORED_HITS) site.hits.add(new SiteHit(p.getX(), p.getY(), p.getZ(), hit.type()));
            typesByRoot.computeIfAbsent(root, k -> new HashSet<>()).add(hit.type());
        }

        List<Site> out = new ArrayList<>();
        for (Map.Entry<Integer, Site> e : byRoot.entrySet()) {
            if (requireVariety.get() && typesByRoot.get(e.getKey()).size() < 2) continue;
            out.add(e.getValue());
        }
        return out;
    }

    private static int find(int[] parent, int i) {
        int root = i;
        while (parent[root] != root) root = parent[root];
        while (parent[i] != root) {
            int next = parent[i];
            parent[i] = root;
            i = next;
        }
        return root;
    }

    private static void union(int[] parent, int a, int b) {
        int ra = find(parent, a);
        int rb = find(parent, b);
        if (ra != rb) parent[rb] = ra;
    }

    // Persistence (krypton-basefinder.json in Meteor's folder)

    private File storageFile() {
        return new File(MeteorClient.FOLDER, "krypton-basefinder.json");
    }

    private void ensureDataLoaded() {
        if (dataLoaded) return;
        dataLoaded = true;

        try {
            File file = storageFile();
            if (!file.isFile()) return;

            JsonObject root = JsonParser.parseString(Files.readString(file.toPath(), StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject worlds = root.has("worlds") ? root.getAsJsonObject("worlds") : new JsonObject();
            for (Map.Entry<String, JsonElement> entry : worlds.entrySet()) {
                List<Site> list = new ArrayList<>();
                for (JsonElement el : entry.getValue().getAsJsonArray()) {
                    JsonObject o = el.getAsJsonObject();
                    Site site = new Site();
                    JsonArray min = o.getAsJsonArray("min");
                    JsonArray max = o.getAsJsonArray("max");
                    site.minX = min.get(0).getAsInt();
                    site.minY = min.get(1).getAsInt();
                    site.minZ = min.get(2).getAsInt();
                    site.maxX = max.get(0).getAsInt();
                    site.maxY = max.get(1).getAsInt();
                    site.maxZ = max.get(2).getAsInt();
                    site.score = o.has("score") ? o.get("score").getAsInt() : 0;
                    site.blocks = o.has("blocks") ? o.get("blocks").getAsInt() : 0;
                    try {
                        site.tier = Tier.valueOf(o.get("tier").getAsString());
                    } catch (Throwable ignored) {
                        site.tier = Tier.Camp;
                    }
                    if (o.has("hits")) {
                        for (JsonElement h : o.getAsJsonArray("hits")) {
                            JsonArray a = h.getAsJsonArray();
                            site.hits.add(new SiteHit(a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt(),
                                a.size() > 3 ? a.get(3).getAsString() : ""));
                        }
                    }
                    list.add(site);
                }
                worldsData.put(entry.getKey(), list);
            }
        } catch (Throwable ignored) {
            worldsData.clear();
        }
    }

    private void saveData() {
        if (!remember.get() || !dataLoaded) return;

        try {
            JsonObject worlds = new JsonObject();
            for (Map.Entry<String, List<Site>> entry : worldsData.entrySet()) {
                JsonArray arr = new JsonArray();
                for (Site site : entry.getValue()) {
                    JsonObject o = new JsonObject();
                    JsonArray min = new JsonArray();
                    min.add(site.minX);
                    min.add(site.minY);
                    min.add(site.minZ);
                    o.add("min", min);
                    JsonArray max = new JsonArray();
                    max.add(site.maxX);
                    max.add(site.maxY);
                    max.add(site.maxZ);
                    o.add("max", max);
                    o.addProperty("tier", site.tier.name());
                    o.addProperty("score", site.score);
                    o.addProperty("blocks", site.blocks);
                    JsonArray hitsArr = new JsonArray();
                    for (SiteHit hit : site.hits) {
                        JsonArray a = new JsonArray();
                        a.add(hit.x());
                        a.add(hit.y());
                        a.add(hit.z());
                        a.add(hit.type());
                        hitsArr.add(a);
                    }
                    o.add("hits", hitsArr);
                    arr.add(o);
                }
                worlds.add(entry.getKey(), arr);
            }

            JsonObject root = new JsonObject();
            root.add("worlds", worlds);

            File file = storageFile();
            if (file.getParentFile() != null) file.getParentFile().mkdirs();
            Files.writeString(file.toPath(), root.toString(), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }
}
