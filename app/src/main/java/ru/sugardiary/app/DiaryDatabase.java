package ru.sugardiary.app;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.sqlite.db.SupportSQLiteOpenHelper;
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory;

/**
 * Local Room database for diary entries and app settings.
 * The initial schema is executed from assets/db/schema_v1.sql.
 */
@Database(
        entities = {EntryEntity.class, AppSettingEntity.class},
        version = DiaryDatabase.VERSION,
        exportSchema = false
)
public abstract class DiaryDatabase extends RoomDatabase {

    static final String DATABASE_NAME = "sugar_diary.db";
    static final int VERSION = 1;
    static final String SCHEMA_ASSET = "db/schema_v1.sql";

    public abstract EntryDao entryDao();

    public abstract AppSettingDao appSettingDao();

    public static DiaryDatabase create(Context context) {
        Context appContext = context.getApplicationContext();
        return Room.databaseBuilder(
                        appContext,
                        DiaryDatabase.class,
                        DATABASE_NAME)
                .openHelperFactory(schemaFactory(appContext))
                .allowMainThreadQueries()
                .build();
    }

    private static SupportSQLiteOpenHelper.Factory schemaFactory(Context context) {
        return configuration -> {
            SupportSQLiteOpenHelper.Callback roomCallback = configuration.callback;
            SupportSQLiteOpenHelper.Callback callback =
                    new SupportSQLiteOpenHelper.Callback(roomCallback.version) {
                        @Override
                        public void onConfigure(@NonNull SupportSQLiteDatabase db) {
                            roomCallback.onConfigure(db);
                        }

                        @Override
                        public void onCreate(@NonNull SupportSQLiteDatabase db) {
                            for (String statement
                                    : SchemaScript.load(context, SCHEMA_ASSET)) {
                                db.execSQL(statement);
                            }
                            roomCallback.onCreate(db);
                        }

                        @Override
                        public void onUpgrade(@NonNull SupportSQLiteDatabase db,
                                              int oldVersion, int newVersion) {
                            roomCallback.onUpgrade(db, oldVersion, newVersion);
                        }

                        @Override
                        public void onDowngrade(@NonNull SupportSQLiteDatabase db,
                                                int oldVersion, int newVersion) {
                            roomCallback.onDowngrade(db, oldVersion, newVersion);
                        }

                        @Override
                        public void onOpen(@NonNull SupportSQLiteDatabase db) {
                            roomCallback.onOpen(db);
                        }

                        @Override
                        public void onCorruption(@NonNull SupportSQLiteDatabase db) {
                            roomCallback.onCorruption(db);
                        }
                    };
            SupportSQLiteOpenHelper.Configuration helperConfiguration =
                    new SupportSQLiteOpenHelper.Configuration.Builder(configuration.context)
                            .name(configuration.name)
                            .callback(callback)
                            .noBackupDirectory(configuration.useNoBackupDirectory)
                            .allowDataLossOnRecovery(configuration.allowDataLossOnRecovery)
                            .build();
            return new FrameworkSQLiteOpenHelperFactory().create(helperConfiguration);
        };
    }
}
