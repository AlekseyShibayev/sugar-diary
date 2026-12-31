package ru.sugardiary.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import android.content.Context;

import androidx.room.Room;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@RunWith(AndroidJUnit4.class)
public class EntryDaoTest {

    private DiaryDatabase database;
    private EntryDao dao;

    @Before
    public void setUp() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        database = Room.inMemoryDatabaseBuilder(context, DiaryDatabase.class)
                .allowMainThreadQueries()
                .build();
        dao = database.entryDao();
    }

    @After
    public void tearDown() {
        database.close();
    }

    private void insert(long id, long timestamp) {
        EntryEntity entity = new EntryEntity();
        entity.id = id;
        entity.timestamp = timestamp;
        entity.comment = "entry-" + id;
        dao.insert(entity);
    }

    /**
     * Entries with tied timestamps (2000: id 1, 2, 5; 3000: id 3, 6) to verify
     * ordering and keyset tie-breaks.
     */
    private void seedTiedEntries() {
        insert(1, 2000);
        insert(2, 2000);
        insert(3, 3000);
        insert(4, 1000);
        insert(5, 2000);
        insert(6, 3000);
    }

    private static void assertIds(List<EntryEntity> actual, long... expectedIds) {
        assertNotNull(actual);
        assertEquals("Unexpected number of entries", expectedIds.length, actual.size());
        List<Long> actualIds = new ArrayList<>();
        for (EntryEntity entity : actual) {
            actualIds.add(entity.id);
        }
        List<Long> expected = new ArrayList<>();
        for (long id : expectedIds) {
            expected.add(id);
        }
        assertEquals(expected, actualIds);
    }

    @Test
    public void emptyTableReturnsEmptyResultsForAllQueries() {
        assertEquals(0, dao.countEntries());
        assertIds(dao.getAll());
        assertIds(dao.getAllNewestLast());
        assertIds(dao.getFirstPage(10));
        assertIds(dao.getPage(3000, 6, 10));
        assertIds(dao.getFirstPageNewestLast(10));
        assertIds(dao.getPageNewestLast(1000, 4, 10));
    }

    @Test
    public void getAllAndGetAllNewestLastOrderWithIdTieBreak() {
        seedTiedEntries();

        assertIds(dao.getAll(), 3, 6, 1, 2, 5, 4);
        assertIds(dao.getAllNewestLast(), 4, 5, 2, 1, 6, 3);
    }

    @Test
    public void firstPageLimitsInBothOrders() {
        seedTiedEntries();

        assertIds(dao.getFirstPage(1), 3);
        assertIds(dao.getFirstPage(2), 3, 6);
        assertIds(dao.getFirstPage(3), 3, 6, 1);

        assertIds(dao.getFirstPageNewestLast(1), 4);
        assertIds(dao.getFirstPageNewestLast(2), 4, 5);
        assertIds(dao.getFirstPageNewestLast(3), 4, 5, 2);

        assertIds(dao.getFirstPage(99), 3, 6, 1, 2, 5, 4);
        assertIds(dao.getFirstPageNewestLast(99), 4, 5, 2, 1, 6, 3);
    }

    @Test
    public void keysetPaginationNewestFirstCoversAllEntriesAndPageBoundaries() {
        seedTiedEntries();

        List<Long> seen = new ArrayList<>();
        List<EntryEntity> page = dao.getFirstPage(2);
        assertIds(page, 3, 6);
        appendIds(seen, page);

        page = dao.getPage(page.get(page.size() - 1).timestamp,
                page.get(page.size() - 1).id, 2);
        assertIds(page, 1, 2);
        appendIds(seen, page);

        page = dao.getPage(page.get(page.size() - 1).timestamp,
                page.get(page.size() - 1).id, 2);
        assertIds(page, 5, 4);
        appendIds(seen, page);

        page = dao.getPage(page.get(page.size() - 1).timestamp,
                page.get(page.size() - 1).id, 2);
        assertIds(page);

        assertEquals(6, seen.size());
        assertEquals(Arrays.asList(3L, 6L, 1L, 2L, 5L, 4L), seen);
    }

    @Test
    public void keysetPaginationNewestLastCoversAllEntriesAndPageBoundaries() {
        seedTiedEntries();

        List<Long> seen = new ArrayList<>();
        List<EntryEntity> page = dao.getFirstPageNewestLast(2);
        assertIds(page, 4, 5);
        appendIds(seen, page);

        page = dao.getPageNewestLast(page.get(page.size() - 1).timestamp,
                page.get(page.size() - 1).id, 2);
        assertIds(page, 2, 1);
        appendIds(seen, page);

        page = dao.getPageNewestLast(page.get(page.size() - 1).timestamp,
                page.get(page.size() - 1).id, 2);
        assertIds(page, 6, 3);
        appendIds(seen, page);

        page = dao.getPageNewestLast(page.get(page.size() - 1).timestamp,
                page.get(page.size() - 1).id, 2);
        assertIds(page);

        assertEquals(6, seen.size());
        assertEquals(Arrays.asList(4L, 5L, 2L, 1L, 6L, 3L), seen);
    }

    @Test
    public void keysetCursorInsideTiedTimestampExcludesCursorAndOrdersById() {
        seedTiedEntries();

        assertIds(dao.getPage(2000, 2, 5), 5, 4);
        assertIds(dao.getPageNewestLast(2000, 2, 5), 1, 6, 3);

        assertIds(dao.getPage(3000, 6, 5), 1, 2, 5, 4);
        assertIds(dao.getPageNewestLast(1000, 4, 5), 5, 2, 1, 6, 3);
    }

    private static void appendIds(List<Long> target, List<EntryEntity> page) {
        for (EntryEntity entity : page) {
            target.add(entity.id);
        }
    }
}
