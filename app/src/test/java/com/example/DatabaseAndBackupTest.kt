package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupManager
import com.example.data.backup.BackupRestoreMode
import com.example.data.backup.BackupResult
import com.example.data.db.AppDatabase
import com.example.data.db.BundledWordEntity
import com.example.data.db.CustomWordEntity
import com.example.data.db.LearningProgressEntity
import com.example.data.model.JsonVocabEntryDto
import com.example.data.preferences.PreferencesRepository
import com.example.domain.LearningState
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DatabaseAndBackupTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var prefsRepo: PreferencesRepository
    private lateinit var backupManager: BackupManager

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefsRepo = PreferencesRepository(context)
        backupManager = BackupManager(context, db, prefsRepo)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun vocabAssets_contain500UniqueValidEntries() {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val adapter = moshi.adapter<List<JsonVocabEntryDto>>(
            Types.newParameterizedType(List::class.java, JsonVocabEntryDto::class.java)
        )
        val files = listOf(
            "vocab/a1.json",
            "vocab/a2.json",
            "vocab/b1.json",
            "vocab/b2_part1.json",
            "vocab/b2_part2.json"
        )
        val ids = mutableSetOf<String>()
        val words = mutableSetOf<String>()
        var total = 0
        for (path in files) {
            val raw = context.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val list = adapter.fromJson(raw).orEmpty()
            assertEquals(100, list.size)
            for (entry in list) {
                assertTrue(entry.id.isNotBlank())
                assertTrue(entry.word.isNotBlank())
                assertTrue(entry.meaningFa.isNotBlank())
                assertTrue(entry.examples.size >= 2)
                assertTrue("Duplicate id ${entry.id}", ids.add(entry.id))
                assertTrue("Duplicate word ${entry.word}", words.add(entry.word.trim().lowercase()))
                total++
            }
        }
        assertEquals(500, total)
    }

    @Test
    fun migration1To2_preservesCustomWordsAndLearningProgress() {
        val dbName = "migration_test.db"
        context.deleteDatabase(dbName)
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(s: SupportSQLiteDatabase) {
                    s.execSQL(
                        """
                        CREATE TABLE words (
                            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            word TEXT NOT NULL,
                            wordKey TEXT NOT NULL,
                            meaningFa TEXT NOT NULL,
                            phonetic TEXT NOT NULL,
                            posFa TEXT NOT NULL,
                            example1En TEXT NOT NULL,
                            example1Fa TEXT NOT NULL,
                            example2En TEXT NOT NULL,
                            example2Fa TEXT NOT NULL,
                            level TEXT NOT NULL,
                            isCustom INTEGER NOT NULL,
                            status TEXT NOT NULL,
                            learnedAtEpochMillis INTEGER,
                            srsStage INTEGER NOT NULL,
                            nextReviewEpochDay INTEGER,
                            lastReviewedEpochMillis INTEGER,
                            totalCorrect INTEGER NOT NULL,
                            totalWrong INTEGER NOT NULL,
                            createdAtEpochMillis INTEGER NOT NULL
                        )
                        """.trimIndent()
                    )
                    s.execSQL(
                        "INSERT INTO words VALUES (1, 'resilient', 'resilient', 'مقاوم', '/rɪˈzɪljənt/', 'صفت', 'She is resilient.', 'او مقاوم است.', 'Be resilient.', 'مقاوم باش.', 'B2', 1, 'LEARNED', 1000, 2, 20010, 2000, 3, 1, 500)"
                    )
                }

                override fun onUpgrade(s: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val sqlite = helper.writableDatabase
        AppDatabase.MIGRATION_1_2.migrate(sqlite)

        val customCursor = sqlite.query("SELECT id, word, meaningFa FROM custom_words")
        customCursor.use {
            assertTrue(it.moveToFirst())
            assertEquals("resilient", it.getString(1))
        }
        val progCursor = sqlite.query("SELECT state, srsStage, totalCorrect, totalWrong FROM learning_progress")
        progCursor.use {
            assertTrue(it.moveToFirst())
            assertEquals("LEARNED", it.getString(0))
            assertEquals(2, it.getInt(1))
            assertEquals(3, it.getInt(2))
            assertEquals(1, it.getInt(3))
        }
        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun backupExportAndRestore_replacePreservesBundledWordsAndValidatesInvalidJson() = runBlocking {
        val dao = db.wordDao()
        dao.upsertBundledWords(
            listOf(
                BundledWordEntity(
                    id = "a1_0001",
                    word = "hello",
                    wordKey = "hello",
                    meaningFa = "سلام",
                    meaningNormalized = "سلام",
                    phonetic = "/həˈloʊ/",
                    posFa = "حرف ندا",
                    category = "communication",
                    level = "A1",
                    datasetVersion = 2
                )
            )
        )
        dao.upsertCustomWord(
            CustomWordEntity(
                id = "custom_1",
                word = "customword",
                wordKey = "customword",
                meaningFa = "واژه آزمایشی",
                meaningNormalized = "واژه آزمایشی",
                phonetic = "",
                posFa = "",
                category = "daily",
                level = "A1",
                createdAtUtcMillis = 123L
            )
        )
        dao.upsertProgress(
            LearningProgressEntity(
                wordId = "a1_0001",
                isCustom = false,
                state = LearningState.LEARNED.dbValue,
                srsStage = 2,
                nextReviewEpochDay = 20_020L
            )
        )

        val exportedJson = backupManager.exportJsonString(includeSettings = false)
        assertTrue(exportedJson.contains("customword"))

        // Invalid backup must fail without corrupting DB
        val badResult = backupManager.importJsonString("{not valid json", BackupRestoreMode.REPLACE, false)
        assertTrue(badResult is BackupResult.Failure)
        assertEquals(1, dao.getAllCustomWords().size)

        // Clear progress and restore via REPLACE
        dao.clearAllProgress()
        dao.clearCustomWords()
        val restoreResult = backupManager.importJsonString(exportedJson, BackupRestoreMode.REPLACE, false)
        assertTrue(restoreResult is BackupResult.ImportSuccess)
        // Bundled word must still be intact!
        assertNotNull(dao.getBundledWordById("a1_0001"))
        assertEquals(1, dao.getAllCustomWords().size)
        assertEquals(LearningState.LEARNED.dbValue, dao.getProgress("a1_0001")?.state)
    }
}
