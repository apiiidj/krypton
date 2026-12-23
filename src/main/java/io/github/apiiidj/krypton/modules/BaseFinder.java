package io.github.apiiidj.krypton.modules;

import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.ColorSetting;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.ChatUtils;
import meteordevelopment.meteorclient.utils.render.RenderUtils;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.Chunk;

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
 * armor stands, villagers, named animals…) and clusters nearby hits. A
 * cluster with enough blocks is treated as a base: it gets a highlight box,
 * optional per-block boxes and tracers, and a chat notification with the
 * coordinates the first time it is seen.
 */
public final class BaseFinder extends Module {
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

    private final Setting<Integer> minBlocks = sgGeneral.add(new IntSetting.Builder()
        .name("min-blocks")
        .description("Minimum detected blocks for a cluster to count as a base.")
        .defaultValue(6)
        .range(1, 100)
        .sliderRange(1, 50)
        .build());

    private final Setting<Integer> clusterRadius = sgGeneral.add(new IntSetting.Builder()
        .name("cluster-radius")
        .description("Detected blocks closer than this (blocks) belong to the same base.")
        .defaultValue(24)
        .range(8, 64)
        .sliderRange(8, 64)
        .build());

    private final Setting<Boolean> requireVariety = sgGeneral.add(new BoolSetting.Builder()
        .name("require-variety")
        .description("A base must contain at least two different block/entity types (fights false positives like a lone dungeon chest).")
        .defaultValue(true)
        .build());

    private final Setting<Integer> ignoreRadius = sgGeneral.add(new IntSetting.Builder()
        .name("ignore-radius")
        .description("Ignore bases closer than this to you, e.g. your own base. 0 disables.")
        .defaultValue(0)
        .range(0, 256)
        .sliderRange(0, 256)
        .build());

    private final Setting<Boolean> storageBlocks = sgGeneral.add(new BoolSetting.Builder()
        .name("storage")
        .description("Chests, barrels, shulker boxes, furnaces, hoppers…")
        .defaultValue(true)
        .build());

    private final Setting<Boolean> utilityBlocks = sgGeneral.add(new BoolSetting.Builder()
        .name("utility")
        .description("Enchanting tables, brewing stands, beacons, beds of crafting gear…")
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
        .description("Draw a highlight box around each detected base.")
        .defaultValue(true)
        .build());

    private final Setting<Boolean> blockBoxes = sgGeneral.add(new BoolSetting.Builder()
        .name("block-boxes")
        .description("Draw a small box around every detected block (can be heavy for large bases).")
        .defaultValue(false)
        .build());

    private final Setting<Boolean> tracers = sgGeneral.add(new BoolSetting.Builder()
        .name("tracers")
        .description("Draw lines from you to each detected base.")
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

    private static final class Cluster {
        final List<Hit> hits = new ArrayList<>();
        final Set<String> types = new HashSet<>();
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

        void add(Hit hit) {
            hits.add(hit);
            types.add(hit.type());
            BlockPos p = hit.pos();
            minX = Math.min(minX, p.getX());
            minY = Math.min(minY, p.getY());
            minZ = Math.min(minZ, p.getZ());
            maxX = Math.max(maxX, p.getX());
            maxY = Math.max(maxY, p.getY());
            maxZ = Math.max(maxZ, p.getZ());
        }

        BlockPos center() {
            return new BlockPos((minX + maxX) / 2, (minY + maxY) / 2, (minZ + maxZ) / 2);
        }
    }

    private static final Map<String, Cat> BLOCK_TYPES = new HashMap<>();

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
    }

    private static final Set<String> ENTITY_TYPES = Set.of(
        "minecraft:armor_stand", "minecraft:item_frame", "minecraft:glow_item_frame", "minecraft:painting",
        "minecraft:villager", "minecraft:wandering_trader", "minecraft:chest_boat", "minecraft:chest_minecart",
        "minecraft:hopper_minecart", "minecraft:furnace_minecart", "minecraft:horse", "minecraft:donkey",
        "minecraft:mule", "minecraft:camel", "minecraft:llama", "minecraft:trader_llama");

    private static final int CHUNKS_PER_TICK = 24;
    private static final int MAX_BLOCK_BOXES = 256;

    private final List<Hit> hits = new ArrayList<>();
    private final List<int[]> chunkQueue = new ArrayList<>();
    private final List<Cluster> bases = new ArrayList<>();
    private final Set<BlockPos> notified = new HashSet<>();
    private int chunkIndex;
    private int timer;
    private boolean scanning;
    private ClientWorld lastWorld;

    public BaseFinder(Category category) {
        super(category, "base-finder", "Finds player bases around you and highlights them. Scans block entities and entities of loaded chunks and clusters nearby hits.");
    }

    @Override
    public void onActivate() {
        timer = 0;
        scanning = false;
    }

    @Override
    public void onDeactivate() {
        scanning = false;
        bases.clear();
    }

    @Override
    public String getInfoString() {
        if (scanning) return "Scanning…";
        return bases.size() + (bases.size() == 1 ? " base" : " bases");
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.world == null || mc.player == null) {
            scanning = false;
            return;
        }

        if (mc.world != lastWorld) {
            lastWorld = mc.world;
            hits.clear();
            bases.clear();
            notified.clear();
            scanning = false;
            timer = 0;
        }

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
        if (bases.isEmpty()) return;

        SettingColor setting = color.get();
        Color side = new Color(setting.r, setting.g, setting.b, Math.min(setting.a, 90));
        Color line = new Color(setting.r, setting.g, setting.b, 255);

        for (Cluster cluster : bases) {
            if (boxes.get()) {
                event.renderer.box(cluster.minX - 1, cluster.minY - 1, cluster.minZ - 1,
                    cluster.maxX + 2, cluster.maxY + 2, cluster.maxZ + 2, side, line, ShapeMode.Both, 0);
            }

            if (blockBoxes.get()) {
                int drawn = 0;
                for (Hit hit : cluster.hits) {
                    if (++drawn > MAX_BLOCK_BOXES) break;
                    BlockPos p = hit.pos();
                    event.renderer.box(p.getX(), p.getY(), p.getZ(), p.getX() + 1, p.getY() + 1, p.getZ() + 1,
                        side, line, ShapeMode.Lines, 0);
                }
            }

            if (tracers.get()) {
                BlockPos c = cluster.center();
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
        Chunk chunk = mc.world.getChunk(cx, cz);
        if (chunk == null) return;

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
        bases.clear();

        for (Cluster cluster : clusterHits()) {
            if (cluster.hits.size() < minBlocks.get()) continue;
            if (requireVariety.get() && cluster.types.size() < 2) continue;

            BlockPos center = cluster.center();
            double distSq = center.getSquaredDistance(mc.player.getBlockPos());
            if (ignoreRadius.get() > 0 && distSq < (double) ignoreRadius.get() * ignoreRadius.get()) continue;

            bases.add(cluster);

            BlockPos key = new BlockPos(Math.floorDiv(center.getX(), 8), Math.floorDiv(center.getY(), 8), Math.floorDiv(center.getZ(), 8));
            if (notified.add(key)) {
                int dist = (int) Math.sqrt(distSq);
                ChatUtils.info("Base found at %d, %d, %d (%d detected, %d m away).",
                    center.getX(), center.getY(), center.getZ(), cluster.hits.size(), dist);
            }
        }
    }

    /** Groups hits whose positions chain within the cluster radius (spatial-hash union-find). */
    private List<Cluster> clusterHits() {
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

        Map<Integer, Cluster> byRoot = new HashMap<>();
        for (int i = 0; i < n; i++) {
            byRoot.computeIfAbsent(find(parent, i), k -> new Cluster()).add(hits.get(i));
        }
        return new ArrayList<>(byRoot.values());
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
}
