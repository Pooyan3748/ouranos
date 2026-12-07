package com.github.blackjack200.ouranos.converter.block.impl;

import com.github.blackjack200.ouranos.converter.block.BlockEntryUtil;
import lombok.experimental.UtilityClass;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;

import static com.github.blackjack200.ouranos.converter.BlockStateDictionary.Dictionary.BlockEntry;

import java.util.List;

@UtilityClass
public class BlockStateDowngrader2192to2168 {
    public BlockEntry downgradeState(BlockEntry entry) {
        final String name = entry.name();

        // 1.26.50 added concrete and wool slab/stairs/double_slab variants that don't exist in
        // any intermediate 1.26.x version, so collapse them onto their base colored block.
        final String color = concreteOrWoolColor(name);
        if (color != null) {
            final String base = name.startsWith("minecraft:" + color + "_concrete") ? "concrete" : "wool";
            return BlockEntryUtil.build("minecraft:" + color + "_" + base, NbtMap.EMPTY);
        }

        if (name.equals("minecraft:red_shrub")) {
            return BlockEntryUtil.build("minecraft:deadbush", NbtMap.EMPTY);
        }
        if (name.equals("minecraft:shelf_mushroom")) {
            // Shelf mushroom is a decorative fungus block; its growth/cardinal_direction states
            // don't exist on any pre-1.26.50 block, so fall back to a plain small mushroom.
            return BlockEntryUtil.build("minecraft:brown_mushroom", NbtMap.EMPTY);
        }

        // 1.26.50 renamed connection/corner properties to "minecraft:connection_*"/"minecraft:corner"
        // on fences, bars, panes and tripwire (and on every stair); pre-1.26.50 versions have neither.
        // Strip these so the preserved rawState resolves in the target dictionary. (The raw state
        // is the wrapped {name, states, version} form, so the property lives inside "states".)
        if (entry.rawState().containsKey("states")) {
            final NbtMap states = entry.rawState().getCompound("states");
            final NbtMapBuilder fixed = states.toBuilder();
            boolean changed = false;
            for (String k : List.of("minecraft:corner",
                    "minecraft:connection_east", "minecraft:connection_north",
                    "minecraft:connection_south", "minecraft:connection_west")) {
                if (states.containsKey(k)) {
                    fixed.remove(k);
                    changed = true;
                }
            }
            if (changed) {
                return BlockEntryUtil.build(entry.name(), entry.rawState().toBuilder().putCompound("states", fixed.build()).build());
            }
        }

        return entry;
    }

    private static String concreteOrWoolColor(String name) {
        if (!name.startsWith("minecraft:")) {
            return null;
        }
        String block = name.substring("minecraft:".length());
        for (String color : COLORS) {
            if (block.startsWith(color + "_concrete_") || block.startsWith(color + "_wool")) {
                return color;
            }
        }
        return null;
    }

    private static final String[] COLORS = {
            "black", "blue", "brown", "cyan", "gray", "green", "light_blue", "light_gray",
            "lime", "magenta", "orange", "pink", "purple", "red", "white", "yellow"
    };
}
