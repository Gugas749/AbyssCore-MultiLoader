package com.gugas749.abysscore.features.dimen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.gugas749.abysscore.api.permission.AbyssPermissionLevel;
import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public class ACDimensionData {
    public enum State {
        PENDING_CREATE,
        LOADED,
        UNLOADED,
        PENDING_REMOVE
    }

    public enum Style {
        NORMAL,
        SUPERFLAT,
        VOID;

        public static Style fromString(String s) {
            return switch (s.toLowerCase()) {
                case "superflat" -> SUPERFLAT;
                case "void"      -> VOID;
                default          -> NORMAL;
            };
        }
    }



    // Fields

    /** Region tags a whole dimension can have, in panel order */
    public static final List<String> TAGS =
            List.of("no_build", "no_interact", "no_friendlyfire", "no_fly", "no_hunger", "no_tp");

    /** Difficulty value for "same as the world" */
    public static final String WORLD_DIFFICULTY = "world";

    public String name;
    public String displayName;
    public Style style;
    public long seed;
    public State state;

    // Options (editable after creation)
    public boolean generateStructures = true;
    public String  difficulty         = WORLD_DIFFICULTY;  // peaceful, easy, normal, hard or world
    public boolean spawnMobs          = true;
    public boolean spawnAnimals       = true;
    /** Who may enter on their own. Staff can still send anyone in */
    public AbyssPermissionLevel access = AbyssPermissionLevel.PLAYER;
    /** Region tags (no_build, no_tp...) that apply to the whole dimension */
    public final Set<String> tags = new LinkedHashSet<>();
    /** Gamerule id -> value, only the ones that differ from the world */
    public final Map<String, String> rules = new TreeMap<>();
    /** null = the world spawn */
    @Nullable public BlockPos spawn;



    // Constructors

    public ACDimensionData() {
    }

    public ACDimensionData(String name, String displayName, Style style, long seed) {
        this.name        = name;
        this.displayName = displayName;
        this.style       = style;
        this.seed        = seed;
        this.state       = State.PENDING_CREATE;
    }



    // Serialization

    public JsonObject toJson() {
        JsonObject obj = new JsonObject();
        obj.addProperty("name", name);
        obj.addProperty("displayName", displayName);
        obj.addProperty("style", style.name());
        obj.addProperty("seed", seed);
        obj.addProperty("state", state.name());
        obj.addProperty("generateStructures", generateStructures);
        obj.addProperty("difficulty", difficulty);
        obj.addProperty("spawnMobs", spawnMobs);
        obj.addProperty("spawnAnimals", spawnAnimals);
        obj.addProperty("access", access.name());
        JsonArray tagArray = new JsonArray();
        tags.forEach(tagArray::add);
        obj.add("tags", tagArray);
        JsonObject ruleObj = new JsonObject();
        rules.forEach(ruleObj::addProperty);
        obj.add("gamerules", ruleObj);
        if (spawn != null) {
            JsonArray pos = new JsonArray();
            pos.add(spawn.getX());
            pos.add(spawn.getY());
            pos.add(spawn.getZ());
            obj.add("spawn", pos);
        }
        return obj;
    }

    public static ACDimensionData fromJson(JsonObject obj) {
        ACDimensionData d = new ACDimensionData();
        d.name = obj.get("name").getAsString();
        d.displayName = obj.get("displayName").getAsString();
        d.style = Style.fromString(obj.get("style").getAsString());
        d.seed = obj.get("seed").getAsLong();
        d.state = State.valueOf(obj.get("state").getAsString());
        d.generateStructures = obj.has("generateStructures") && obj.get("generateStructures").getAsBoolean();
        d.difficulty = obj.has("difficulty") ? obj.get("difficulty").getAsString() : WORLD_DIFFICULTY;
        if (!obj.has("access") && d.difficulty.equals("normal")) {
            // Old files always said "normal" and it was never applied: keep following the world
            d.difficulty = WORLD_DIFFICULTY;
        }
        d.spawnMobs = !obj.has("spawnMobs") || obj.get("spawnMobs").getAsBoolean();
        d.spawnAnimals = !obj.has("spawnAnimals") || obj.get("spawnAnimals").getAsBoolean();
        if (obj.has("access")) {
            d.access = AbyssPermissionLevel.valueOf(obj.get("access").getAsString());
        }
        if (obj.has("tags")) {
            for (JsonElement tag : obj.getAsJsonArray("tags")) {
                d.tags.add(tag.getAsString());
            }
        }
        if (obj.has("gamerules")) {
            obj.getAsJsonObject("gamerules").entrySet().forEach(e -> d.rules.put(e.getKey(), e.getValue().getAsString()));
        }
        if (obj.has("spawn")) {
            JsonArray pos = obj.getAsJsonArray("spawn");
            d.spawn = new BlockPos(pos.get(0).getAsInt(), pos.get(1).getAsInt(), pos.get(2).getAsInt());
        }
        return d;
    }
}
