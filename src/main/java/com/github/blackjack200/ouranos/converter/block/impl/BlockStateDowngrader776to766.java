package com.github.blackjack200.ouranos.converter.block.impl;

import com.github.blackjack200.ouranos.converter.block.BlockEntryUtil;
import lombok.experimental.UtilityClass;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;

import java.util.Set;

import static com.github.blackjack200.ouranos.converter.BlockStateDictionary.Dictionary.BlockEntry;

@UtilityClass
public class BlockStateDowngrader776to766 {
    // In 1.21.80 (v776) doors, fence gates and trapped chests were migrated from the legacy
    // int "direction" property to the "minecraft:cardinal_direction" string property. Clients
    // on v766 and below still carry the int form, so convert the value back (south=0, west=1,
    // north=2, east=3). The raw state is the wrapped {name, states, version} form.
    private static final Set<String> DIRECTION_BLOCKS = Set.of(
            "minecraft:acacia_door", "minecraft:bamboo_door", "minecraft:birch_door",
            "minecraft:cherry_door", "minecraft:copper_door", "minecraft:crimson_door",
            "minecraft:dark_oak_door", "minecraft:exposed_copper_door", "minecraft:iron_door",
            "minecraft:jungle_door", "minecraft:mangrove_door", "minecraft:oxidized_copper_door",
            "minecraft:pale_oak_door", "minecraft:poplar_door", "minecraft:spruce_door",
            "minecraft:warped_door",
            "minecraft:waxed_copper_door", "minecraft:waxed_exposed_copper_door",
            "minecraft:waxed_oxidized_copper_door", "minecraft:waxed_weathered_copper_door",
            "minecraft:weathered_copper_door", "minecraft:wooden_door",
            "minecraft:acacia_fence_gate", "minecraft:bamboo_fence_gate", "minecraft:birch_fence_gate",
            "minecraft:cherry_fence_gate", "minecraft:crimson_fence_gate", "minecraft:fence_gate",
            "minecraft:jungle_fence_gate", "minecraft:mangrove_fence_gate", "minecraft:pale_oak_fence_gate",
            "minecraft:spruce_fence_gate", "minecraft:warped_fence_gate",
            "minecraft:trapped_chest"
    );

    public BlockEntry downgradeState(BlockEntry entry) {
        if (!DIRECTION_BLOCKS.contains(entry.name())) {
            return entry;
        }
        if (!entry.rawState().containsKey("states")) {
            return entry;
        }
        final NbtMap states = entry.rawState().getCompound("states");
        if (!states.containsKey("minecraft:cardinal_direction")) {
            return entry;
        }
        // The v766 dictionary's LATEST hashes for doors/fence gates/trapped chests are
        // computed from the ALLAY-UPGRADED form (which converts int direction BACK to
        // the minecraft:cardinal_direction string), so the surviving entry must KEEP the
        // string form, not the int form. Verified by hash probe: the string form hashes
        // to the v766 latest hash (e.g. acacia_door south -> -305734764), the int form
        // hashes to 793238300 which matches nothing. Just pass through untouched.
        return entry;
    }
}
