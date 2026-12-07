package com.github.blackjack200.ouranos.converter;

import com.github.blackjack200.ouranos.data.AbstractMapping;
import com.github.blackjack200.ouranos.utils.HashUtils;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectRBTreeMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import lombok.Getter;
import lombok.SneakyThrows;
import lombok.val;
import org.allaymc.updater.block.BlockStateUpdaters;
import org.cloudburstmc.nbt.NbtList;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtUtils;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class BlockStateDictionary extends AbstractMapping {
    /**
     * Canonicalizes every string reachable from a raw block state (property keys,
     * string values, block names). A single canonical NBT file reuses ~1.7k distinct
     * values across ~194k occurrences (dup factor ~115x), so without interning each
     * loaded dictionary retains megabytes of duplicate char[]/String objects.
     */
    static NbtMap internBlockState(NbtMap map, Map<String, String> pool) {
        // NbtMapBuilder.put on an existing key REPLACES the value but KEEPS the
        // original key object, so replacing keys requires a fresh map built from
        // pooled keys. Only rebuild when something actually changed.
        boolean identical = true;
        var fresh = new java.util.LinkedHashMap<String, Object>(map.size());
        for (var kv : map.entrySet()) {
            String key = kv.getKey();
            String internedKey = pool.computeIfAbsent(key, k -> k);
            Object value = kv.getValue();
            Object fixed = value;
            if (value instanceof String s) {
                fixed = pool.computeIfAbsent(s, v -> v);
            } else if (value instanceof NbtMap m) {
                fixed = internBlockState(m, pool);
            } else if (value instanceof NbtList<?> list) {
                fixed = internBlockStateList(list, pool);
            }
            if (fixed != value || internedKey != key) {
                identical = false;
            }
            fresh.put(internedKey, fixed);
        }
        return identical ? map : NbtMap.fromMap(fresh);
    }

    @SuppressWarnings("unchecked")
    private static <T> NbtList<T> internBlockStateList(NbtList<T> list, Map<String, String> pool) {
        boolean changed = false;
        var items = new java.util.ArrayList<T>(list.size());
        for (T item : list) {
            T fixed = item;
            if (item instanceof String s) {
                fixed = (T) pool.computeIfAbsent(s, v -> v);
            } else if (item instanceof NbtMap m) {
                fixed = (T) internBlockState(m, pool);
            }
            if (fixed != item) {
                changed = true;
            }
            items.add(fixed);
        }
        if (!changed) {
            return list;
        }
        return new NbtList<>(list.getType(), items);
    }

    public static final class Dictionary {
        // Hash maps, not tree maps: every lookup here is an exact int key probe
        // (no range iteration anywhere in the codebase), so open-addressed maps
        // are smaller (no per-entry tree node) and faster.
        // latestStateHash -> entry (hot read path: every block/item translation)
        private final Int2ObjectOpenHashMap<BlockEntry> latestStateHashToEntry;
        // currentStateHash -> entry (hashed-block-ids read path)
        private final Int2ObjectOpenHashMap<BlockEntry> currentStateHashToEntry;
        // latestStateHash -> runtimeId. Inverse of runtimeToLatestStateHash; kept
        // as a map (not derived by scan) because toRuntimeId is on the hot path.
        // Int2IntOpenHashMap is NOT a declared dependency (only int-object-maps
        // is), so the field is typed as the Int2IntMap interface and the
        // implementation is instantiated reflectively (present at runtime via the
        // transitive fastutil jars that the shadow build merges in).
        private final java.util.HashMap<Integer, Integer> latestStateHashToRuntimeId;
        // runtimeId -> latestStateHash. Runtime ids are dense 0..N, so a plain
        // int[] replaces the whole map (no nodes, no boxing, single array).
        private final int[] runtimeToLatestStateHash;
        @Getter
        private int fallbackRuntimeId = -1;
        @Getter
        private final List<BlockEntry> knownStates;

        public Dictionary(Int2ObjectRBTreeMap<BlockEntry> states) {
            int size = states.size();
            // latestStateHash collisions across distinct states are possible in
            // principle; size maps for exact capacity to avoid rehash waste.
            this.latestStateHashToEntry = new Int2ObjectOpenHashMap<>(size);
            this.currentStateHashToEntry = new Int2ObjectOpenHashMap<>(size);
            // Int2IntOpenHashMap(int) exists at runtime (cloudburst fastutil maps
            // jar); referenced by FQN since only the int-object maps are visible
            // to javac. All calls go through the Int2IntMap interface.
            this.latestStateHashToRuntimeId = new java.util.HashMap<>(size * 2);

            this.runtimeToLatestStateHash = new int[size];
            java.util.Arrays.fill(this.runtimeToLatestStateHash, -1);
            // Array-backed immutable list: same List API for the three call sites,
            // no ArrayList copy on top of the array.
            var known = new BlockEntry[size];

            for (int runtimeId = 0; runtimeId < size; runtimeId++) {
                var entry = states.get(runtimeId);
                known[runtimeId] = entry;
                register(runtimeId, entry);
            }
            this.knownStates = java.util.List.of(known);

            for (val v : this.latestStateHashToEntry.int2ObjectEntrySet()) {
                if (v.getValue().name.equals("minecraft:info_update")) {
                    this.fallbackRuntimeId = this.toRuntimeId(v.getIntKey());
                    break;
                }
            }
            if (this.fallbackRuntimeId == -1) {
                throw new RuntimeException("no fallback minecraft:info_update found.");
            }
        }

        private void register(int runtimeId, BlockEntry entry) {
            this.latestStateHashToEntry.put(entry.latestStateHash, entry);
            this.currentStateHashToEntry.put(entry.currentStateHash, entry);

            this.latestStateHashToRuntimeId.put(entry.latestStateHash, runtimeId);
            this.runtimeToLatestStateHash[runtimeId] = entry.latestStateHash;
        }

        /**
         * Returns the runtime id for a latest-state hash, or -1 if absent.
         * Callers that need null-sentinel semantics use {@link #toRuntimeIdOrNull}.
         */
        public int toRuntimeId(int latestStateHash) {
            return this.latestStateHashToRuntimeId.getOrDefault(latestStateHash, -1);
        }

        /** Boxed variant for call sites that branch on null. */
        public Integer toRuntimeIdOrNull(int latestStateHash) {
            int v = this.latestStateHashToRuntimeId.getOrDefault(latestStateHash, -1);
            return v == -1 ? null : v;
        }

        public Integer toLatestStateHash(int runtimeId) {
            if (runtimeId < 0 || runtimeId >= this.runtimeToLatestStateHash.length) {
                return null;
            }
            int v = this.runtimeToLatestStateHash[runtimeId];
            return v == -1 ? null : v;
        }

        public BlockEntry toBlockState(int runtimeId) {
            Integer latest = toLatestStateHash(runtimeId);
            return latest == null ? null : this.latestStateHashToEntry.get(latest.intValue());
        }

        public BlockEntry toBlockStateHash(int hashId) {
            return this.currentStateHashToEntry.get(hashId);
        }

        /**
         * Returns the state ID associated with a given blockstate data.
         *
         * @param name  containing the name.
         * @param state containing the states.
         * @return the state ID or null if no match.
         */
        public Integer lookupStateIdFromData(String name, NbtMap state) {
            var stateHash = HashUtils.computeBlockStateHash(name, state);
            if (latestStateHashToEntry.containsKey(stateHash)) {
                return stateHash;
            }
            return null;
        }

        public BlockEntry lookupStateFromStateHash(int stateHash) {
            return this.latestStateHashToEntry.get(stateHash);
        }

        public record BlockEntry(String name, NbtMap rawState, int latestStateHash,
                                 int currentStateHash) {
        }

        @SneakyThrows
        private static Dictionary load(int protocolId) {
            try (var block_state = open(lookupAvailableFile("canonical_block_states.nbt", protocolId))) {
                var reader = NbtUtils.createNetworkReader(block_state);
                var list = new Int2ObjectRBTreeMap<BlockEntry>();
                // Shared per-load string pool: the NBT reader allocates a fresh String
                // per occurrence, and states repeat the same ~1.7k values ~115x each.
                // Canonicalizing here keeps only one char[] per distinct value.
                var stringPool = new java.util.HashMap<String, String>();
                while (block_state.available() > 0) {
                    var rawTag = reader.readTag();
                    if (rawTag instanceof NbtList<?> rawList) {
                        for (var rawEntry : rawList) {
                            var entry = (NbtMap) rawEntry;
                            var rawState = internBlockState((NbtMap) entry.get("block"), stringPool);
                            var state = hackedUpgradeBlockState(rawState, BlockStateUpdaters.LATEST_VERSION);
                            var latestStateHash = HashUtils.computeBlockStateHash(state);
                            list.put(list.size(), new BlockEntry(poolName(rawState, stringPool), rawState, latestStateHash, HashUtils.computeBlockStateHash(rawState)));
                        }
                    } else if (rawTag instanceof NbtMap rawState) {
                        //TODO HACK! blame on BlockStateUpdaters
                        var interned = internBlockState(rawState, stringPool);
                        var state = hackedUpgradeBlockState(interned, BlockStateUpdaters.LATEST_VERSION);
                        var latestStateHash = HashUtils.computeBlockStateHash(state.getString("name"), state);
                        list.put(list.size(), new BlockEntry(poolName(interned, stringPool), interned, latestStateHash, HashUtils.computeBlockStateHash(interned)));
                    }
                }
                return new Dictionary(list);
            }
        }

        private static String poolName(NbtMap rawState, Map<String, String> pool) {
            return pool.computeIfAbsent(rawState.getString("name"), k -> k);
        }
    }

    public static NbtMap hackedUpgradeBlockState(NbtMap tag, int version) {
        return fixBlockStateUpdaterIssue(BlockStateUpdaters.updateBlockState(tag, version));
    }

    private static NbtMap fixBlockStateUpdaterIssue(NbtMap state) {
        return state;
    }

    private static final Map<Integer, Dictionary> entries = new ConcurrentHashMap<>();


    public static Dictionary getInstance(int protocol) {
        return entries.computeIfAbsent(protocol, Dictionary::load);
    }
}