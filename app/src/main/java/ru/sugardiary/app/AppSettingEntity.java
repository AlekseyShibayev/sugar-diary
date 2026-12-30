package ru.sugardiary.app;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * Room representation of the {@code app_settings} key-value table.
 */
@Entity(tableName = "app_settings")
public class AppSettingEntity {

    @PrimaryKey
    @NonNull
    public String key;

    @NonNull
    public String value;

    public AppSettingEntity(@NonNull String key, @NonNull String value) {
        this.key = key;
        this.value = value;
    }
}
