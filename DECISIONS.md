# Technical Decisions (DECISIONS.md)

## 1. Environment SDK & Toolchain Versions
- **Decision**: Retain the container template's `compileSdk = 37`, `targetSdk = 37`, `minSdk = 24`, `agp = 9.1.1`, `kotlin = 2.4.21`, `ksp = 2.3.14`, and `signingConfigs`.
- **Rationale**: Modifying signing configs or downgrading AGP/Kotlin/SDK versions breaks the AI Studio cloud build environment and installed APK updates. Note that this deviates from the specification's suggested `compileSdk 36 / minSdk 26 / JDK 17` target, and the GitHub Actions workflow uses Temurin JDK 17.

## 2. Dependency Injection
- **Decision**: Use manual `AppContainer` constructor injection instead of Hilt/Dagger compiler plugin.
- **Rationale**: Avoids KSP/AGP 9.1.1/Kotlin 2.4.21 metadata compatibility risk while keeping all repositories, managers, and ViewModels cleanly decoupled and testable.

## 3. Relational Room Schema (v2) + Non-Destructive Migration
- **Decision**: Upgrade from flat v1 `words` table to 9 normalized tables (`bundled_words`, `custom_words`, `word_examples`, `learning_progress`, `daily_assignments`, `reminder_records`, `review_history`, `personal_notes`, `favorites`) with `MIGRATION_1_2` and automatic `legacy_<wordKey>` progress remapping during dataset seeding.
- **Rationale**: Bundled vocabulary updates can safely upsert metadata without ever deleting user progress, custom words, notes, favorites, or history.

## 4. Timezone & Calendar Anchor
- **Decision**: Store timestamps as UTC epoch milliseconds and anchor all learning days, daily rollover, streaks, and reminder windows to `Asia/Tehran` using a self-contained Jalali converter (`TehranJalaliCalendar`).
- **Rationale**: Changing device timezone never corrupts learning days or spaced-repetition schedules.

## 5. Clarified Product Rules
- Daily new words: `min(dailyTarget, max(0, 15 - pendingCount))`, excluding `SUSPENDED` and `MASTERED`.
- "Later" snooze: exempt from 45-minute spacing and daily cap; restricted to once per chain (`laterUsed = true`).
- Custom words: only English word and Persian meaning are required; all other fields optional.
- "Reviews due" notification: separate from learning reminders, max 1 per Tehran day, own toggle.
- Resume suspended word: restores exact prior state, `srsStage`, and `nextReviewEpochDay`.
- Overdue review: next interval computed from actual answer date (`todayTehranEpochDay + intervalDays`).

## 6. Offline TTS & No-Internet Guarantee
- **Decision**: Zero `INTERNET` permission in `AndroidManifest.xml`; removed `google-services` plugin and cloud/Firebase/Retrofit dependencies. TTS checks actual installed voices and `isNetworkConnectionRequired` without silently substituting `en-US`/`en-GB`.

## 7. Battery Optimization Guidance
- **Decision**: Use `Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS` instead of requesting `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, accompanied by Persian OEM step-by-step instructions (Samsung, Xiaomi, Redmi, POCO, Other).
