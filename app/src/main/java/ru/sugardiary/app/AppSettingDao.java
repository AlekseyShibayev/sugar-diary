package ru.sugardiary.app;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

@Dao
public interface AppSettingDao {

    @Query("SELECT value FROM app_settings WHERE key = :key")
    String getValue(String key);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsert(AppSettingEntity setting);

    @Query("DELETE FROM app_settings WHERE key = :key")
    void deleteByKey(String key);
}
