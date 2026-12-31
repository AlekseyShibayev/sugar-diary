package ru.sugardiary.app;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface EntryDao {

    @Query("SELECT * FROM entries ORDER BY timestamp DESC, id ASC")
    List<EntryEntity> getAll();

    @Query("SELECT * FROM entries ORDER BY timestamp ASC, id DESC")
    List<EntryEntity> getAllNewestLast();

    @Query("SELECT * FROM entries ORDER BY timestamp ASC, id ASC")
    List<EntryEntity> getAllForExport();

    @Query("SELECT COUNT(*) FROM entries")
    int countEntries();

    @Query("DELETE FROM entries")
    void deleteAll();

    @Query("SELECT * FROM entries ORDER BY timestamp DESC, id ASC LIMIT :limit")
    List<EntryEntity> getFirstPage(int limit);

    @Query("SELECT * FROM entries WHERE timestamp < :afterTimestamp "
            + "OR (timestamp = :afterTimestamp AND id > :afterId) "
            + "ORDER BY timestamp DESC, id ASC LIMIT :limit")
    List<EntryEntity> getPage(long afterTimestamp, long afterId, int limit);

    @Query("SELECT * FROM entries ORDER BY timestamp ASC, id DESC LIMIT :limit")
    List<EntryEntity> getFirstPageNewestLast(int limit);

    @Query("SELECT * FROM entries WHERE timestamp > :afterTimestamp "
            + "OR (timestamp = :afterTimestamp AND id < :afterId) "
            + "ORDER BY timestamp ASC, id DESC LIMIT :limit")
    List<EntryEntity> getPageNewestLast(long afterTimestamp, long afterId, int limit);

    @Query("SELECT * FROM entries WHERE id = :id")
    EntryEntity getById(long id);

    @Insert(onConflict = OnConflictStrategy.ABORT)
    long insert(EntryEntity entry);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    long restore(EntryEntity entry);

    @Update
    int update(EntryEntity entry);

    @Query("DELETE FROM entries WHERE id = :id")
    int deleteById(long id);
}
