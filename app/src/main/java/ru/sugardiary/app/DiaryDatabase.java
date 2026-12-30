package ru.sugardiary.app;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

/**
 * Local Room database for diary entries and app settings.
 */
@Database(
        entities = {EntryEntity.class, AppSettingEntity.class},
        version = DiaryDatabase.VERSION,
        exportSchema = true
)
public abstract class DiaryDatabase extends RoomDatabase {

    static final String DATABASE_NAME = "sugar_diary.db";
    static final int VERSION = 1;

    public abstract EntryDao entryDao();

    public abstract AppSettingDao appSettingDao();

    public static DiaryDatabase create(Context context) {
        return Room.databaseBuilder(
                        context.getApplicationContext(),
                        DiaryDatabase.class,
                        DATABASE_NAME)
                .allowMainThreadQueries()
                .build();
    }
}
