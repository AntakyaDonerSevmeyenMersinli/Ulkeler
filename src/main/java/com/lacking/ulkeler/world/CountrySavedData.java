package com.lacking.ulkeler.world;

import com.lacking.ulkeler.model.WorldModel;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;

/** Dunya modelini dunya kaydina yazar (satir listesi olarak; tek string 64KB sinirina takilmasin diye). */
public class CountrySavedData extends SavedData {
    public static final String NAME = "ulkeler_dunya";
    public WorldModel model;

    public CountrySavedData() {
        this.model = null;
    }

    public static SavedData.Factory<CountrySavedData> factory() {
        return new SavedData.Factory<>(CountrySavedData::new, CountrySavedData::load, null);
    }

    public static CountrySavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        CountrySavedData d = new CountrySavedData();
        ListTag list = tag.getList("satirlar", Tag.TAG_STRING);
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) lines.add(list.getString(i));
        if (!lines.isEmpty()) d.model = WorldModel.deserialize(lines);
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        if (model != null) {
            for (String s : model.serialize()) list.add(StringTag.valueOf(s));
        }
        tag.put("satirlar", list);
        return tag;
    }
}
