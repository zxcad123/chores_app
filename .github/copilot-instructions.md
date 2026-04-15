# HouseholdManager Android App - AI Coding Guidelines

## Architecture Overview
- **Single-activity app** with ViewPager2 containing HomeFragment and CalendarFragment
- **SQLite database** via HouseholdDbHelper with three tables: users, chore_templates, daily_chores
- **Data flow**: Fragments query HouseholdDbHelper directly; syncHouseholdState() called on app start/resume
- **Background tasks**: WorkManager handles nightly chore generation and settlements (NightlyChoreWorker)

## Key Components
- `MainActivity`: Manages ViewPager and user session (loggedInUserId/name from LoginActivity intent)
- `HouseholdDbHelper`: Singleton-like DB access; seeds default users (小明/小華/媽媽/爸爸) with 100 score each
- `Chore`/`User`: Data classes; Chore includes assignment, completion, penalty tracking
- Adapters: ChoreAdapter (pending/completed lists), RankingAdapter (score leaderboard), UserSpinnerAdapter

## Developer Workflows
- **Build/Run**: Use Android Studio or `./gradlew assembleDebug` / `./gradlew installDebug`
- **Database**: OnUpgrade drops/recreates tables; syncHouseholdState() ensures daily chores exist
- **Testing**: Unit tests in `test/`; instrumented in `androidTest/` (JUnit + Espresso)
- **Debugging**: Standard Android logging; database queries use rawQuery with placeholders

## Project Conventions
- **ViewBinding**: Enabled in build.gradle; use `binding` property in activities/fragments
- **Database schema**: Foreign keys enabled; UNIQUE constraints on (templateId, choreDate)
- **Date handling**: yyyy-MM-dd format via SimpleDateFormat; todayString() for current date
- **UI patterns**: RecyclerView with LinearLayoutManager; MaterialAlertDialogBuilder for confirmations
- **Error handling**: Toast messages for user feedback; return Boolean for operation success
- **Naming**: CamelCase for classes; snake_case for DB columns; Chinese strings for UI/family names

## Code Patterns
- **DB operations**: Always call syncHouseholdState() before writes; use ContentValues for inserts/updates
- **Fragment lifecycle**: Initialize adapters in onViewCreated; refresh data in onResume
- **Chore management**: claimChore() assigns to user; markChoreDone() sets completedByUserId and isDone=1
- **Penalty system**: Deduct from score; track penaltyUserId and penaltyApplied flag
- **Nightly settlement**: Resets monthly data on 1st; processes completions/penalties after 22:00

## Examples
- Add shared chore: `dbHelper.addSharedChoreTemplate("洗碗")` creates template + today's daily entry
- Complete chore: `dbHelper.markChoreDone(choreId, userId)` updates DB and triggers score changes
- Get rankings: `dbHelper.getUsersOrderedByScore()` returns List<User> sorted by score DESC</content>
<parameter name="filePath">d:\chores\.github\copilot-instructions.md