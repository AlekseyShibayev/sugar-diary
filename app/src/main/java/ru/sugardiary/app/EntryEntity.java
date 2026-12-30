package ru.sugardiary.app;

import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Room representation of the {@code entries} table.
 */
@Entity(
        tableName = "entries",
        indices = @Index(
                name = "idx_entries_timestamp_desc_id",
                value = {"timestamp", "id"},
                orders = {Index.Order.DESC, Index.Order.ASC}
        )
)
public class EntryEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    public long timestamp;

    @ColumnInfo(name = "sugar_tenths")
    @Nullable
    public Integer sugarTenths;

    @ColumnInfo(name = "food_carbs_g")
    @Nullable
    public Integer foodCarbsG;

    @ColumnInfo(name = "insulin_short")
    @Nullable
    public Integer insulinShort;

    @ColumnInfo(name = "insulin_long")
    @Nullable
    public Integer insulinLong;

    @Nullable
    public String comment;

    static EntryEntity fromRecord(EntryRecord record) {
        EntryEntity entity = new EntryEntity();
        entity.id = record.id;
        entity.timestamp = record.timestamp;
        entity.sugarTenths = record.sugar == null
                ? null : (int) Math.round(record.sugar * 10.0);
        entity.foodCarbsG = record.foodCarbs == null
                ? null : (int) Math.round(record.foodCarbs);
        entity.insulinShort = record.insulinShort == null
                ? null : (int) Math.round(record.insulinShort);
        entity.insulinLong = record.insulinLong == null
                ? null : (int) Math.round(record.insulinLong);
        entity.comment = DiaryRepository.normalizeComment(record.comment);
        return entity;
    }

    EntryRecord toRecord() {
        EntryRecord record = new EntryRecord();
        record.id = id;
        record.timestamp = timestamp;
        record.sugar = sugarTenths == null ? null : sugarTenths / 10.0;
        record.foodCarbs = foodCarbsG == null ? null : foodCarbsG.doubleValue();
        record.insulinShort = insulinShort == null ? null : insulinShort.doubleValue();
        record.insulinLong = insulinLong == null ? null : insulinLong.doubleValue();
        record.comment = comment;
        return record;
    }
}
