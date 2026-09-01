# Contract: Preset storage (Room DAO + DataStore)

## PresetDao (Room)

```kotlin
@Dao
interface PresetDao {
    @Query("SELECT * FROM presets ORDER BY name ASC")
    fun observeAll(): Flow<List<WorkoutPresetEntity>>

    // Throws (via SQLiteConstraintException, caught by the repository and
    // surfaced as a domain-level "name already in use" result) on UNIQUE violation.
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(preset: WorkoutPresetEntity): Long

    // Rename / edit values; same ABORT-on-conflict behavior for name uniqueness (FR-016).
    @Update
    suspend fun update(preset: WorkoutPresetEntity)

    @Delete
    suspend fun delete(preset: WorkoutPresetEntity)
}
```

`WorkoutPresetEntity.name` carries a `@ColumnInfo` `UNIQUE` index. The repository layer converts the resulting `SQLiteConstraintException` into a typed `PresetSaveResult.NameConflict` so the UI can show FR-016's required "name already in use" message rather than crashing.

## LastUsedConfigStore (DataStore Preferences)

```kotlin
interface LastUsedConfigStore {
    val config: Flow<WorkoutConfig?>   // null only before the very first workout is ever configured/run
    suspend fun save(config: WorkoutConfig)
}
```

Written every time the user changes the Configure screen's values (or at minimum, every time a workout is started — either is spec-compliant per FR-015's "retain the most recently used set of configuration values"; writing on every change gives the stronger guarantee and is the chosen behavior). Read once on Configure-screen launch to pre-populate fields.
