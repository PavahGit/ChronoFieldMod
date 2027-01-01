package com.chronofield.core;

import com.chronofield.ChronoFieldMod;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * World persistence for all ChronoFields in a ServerLevel using Minecraft 1.21.1 SavedData.Factory.
 */
public class ChronoFieldSavedData extends SavedData {
    private static final String DATA_NAME = "chronofields";

    public static final SavedData.Factory<ChronoFieldSavedData> FACTORY = new SavedData.Factory<>(
            ChronoFieldSavedData::new,
            ChronoFieldSavedData::load,
            DataFixTypes.LEVEL
    );

    private long nextOrder = 1L;
    private final Map<String, ChronoField> fields = new LinkedHashMap<>();

    public ChronoFieldSavedData() {}

    public static ChronoFieldSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        ChronoFieldSavedData data = new ChronoFieldSavedData();
        data.nextOrder = tag.contains("next_order") ? Math.max(1L, tag.getLong("next_order")) : 1L;
        ListTag fieldTags = tag.getList("fields", Tag.TAG_COMPOUND);
        for (int i = 0; i < fieldTags.size(); i++) {
            try {
                ChronoField field = ChronoField.loadFromTag(fieldTags.getCompound(i));
                data.fields.put(field.getId(), field);
            } catch (Exception e) {
                ChronoFieldMod.LOGGER.warn("Skipping malformed ChronoField entry during world load", e);
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("next_order", nextOrder);
        ListTag list = new ListTag();
        for (ChronoField field : fields.values()) {
            if (field.isTemporary()) continue;
            list.add(field.saveToTag());
        }
        tag.put("fields", list);
        return tag;
    }

    public long allocateOrder() {
        setDirty();
        return nextOrder++;
    }

    /** Allocates a monotonic order id for temporary fields without marking world data dirty. */
    public long allocateTransientOrder() {
        return nextOrder++;
    }

    public Map<String, ChronoField> getFieldsMap() {
        return fields;
    }

    public static ChronoFieldSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }
}
