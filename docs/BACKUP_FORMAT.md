# RoozVazhe Backup Format (schemaVersion = 1)

Exported files are UTF-8 JSON created via Android Storage Access Framework (`CreateDocument("application/json")`).

## Top-Level Structure
- `appId`: Always `"roozvazhe"`
- `schemaVersion`: Integer (`1`)
- `datasetVersion`: Integer matching `VocabDatasetConfig.CURRENT_DATASET_VERSION` (`2`)
- `exportedAtUtcMillis`: UTC epoch milliseconds
- `customWords`: Array of user-created words (with optional `examples`)
- `progress`: Array of `LearningProgressEntity` snapshots (state, stage, review day, counts, suspend state)
- `dailyAssignments`: Array of Tehran epoch-day word assignments
- `reviewHistory`: Array of timestamped review attempts
- `favorites`: Array of favorited word IDs
- `notes`: Array of personal notes per word ID
- `settings`: Optional snapshot of user preferences (excluded when user unchecks settings)

## Restore Modes
- **Merge**: Keeps existing data and adds/updates records from backup. Existing custom words with matching normalized English keys are mapped cleanly without duplication.
- **Replace**: Clears user-owned tables inside an atomic `withTransaction` block and restores backup records. **Never deletes `bundled_words`.**

## Safety & Privacy
- Validation runs completely before any database write.
- Invalid JSON, wrong `appId`, unsupported `schemaVersion`, invalid states, or duplicate custom words abort immediately with Persian error messages and leave existing data untouched.
- Personal notes and backup payloads are never written to logs.
