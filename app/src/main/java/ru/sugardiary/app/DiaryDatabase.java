package ru.sugardiary.app;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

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
    static final int VERSION = 3;

    public abstract EntryDao entryDao();

    public abstract AppSettingDao appSettingDao();

    /**
     * Schema v2 introduced the keyset pagination index used by the app.
     */
    static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("DROP INDEX IF EXISTS idx_entries_timestamp_id");
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_entries_timestamp_desc_id "
                    + "ON entries(timestamp DESC, id ASC)");
        }
    };

    /**
     * Adopts the existing SQLiteOpenHelper database into Room. The entries
     * table is rebuilt with Room's NOT NULL primary key; all rows are kept.
     */
    static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("CREATE TABLE entries_new ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "timestamp INTEGER NOT NULL, "
                    + "sugar_tenths INTEGER, "
                    + "food_carbs_g INTEGER, "
                    + "insulin_short INTEGER, "
                    + "insulin_long INTEGER, "
                    + "comment TEXT)");
            db.execSQL("INSERT INTO entries_new "
                    + "(id, timestamp, sugar_tenths, food_carbs_g, insulin_short, "
                    + "insulin_long, comment) "
                    + "SELECT id, timestamp, sugar_tenths, food_carbs_g, insulin_short, "
                    + "insulin_long, comment FROM entries");
            db.execSQL("DROP TABLE entries");
            db.execSQL("ALTER TABLE entries_new RENAME TO entries");
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_entries_timestamp_desc_id "
                    + "ON entries(timestamp DESC, id ASC)");
        }
    };

    public static DiaryDatabase create(Context context) {
        return Room.databaseBuilder(
                        context.getApplicationContext(),
                        DiaryDatabase.class,
                        DATABASE_NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .allowMainThreadQueries()
                .build();
    }
}
