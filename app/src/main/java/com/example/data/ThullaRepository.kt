package com.example.data

import android.content.Context
import androidx.room.Room
import com.example.engine.BotDifficulty
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.TimeUnit

enum class TableTheme(val displayName: String, val costCoins: Int) {
    EMERALD("Classic Emerald", 0),
    ROYAL_BLUE("Lahore Sapphire", 300),
    CRIMSON("Karachi Velvet", 500),
    ONYX("Obsidian Gold", 800)
}

enum class CardBackTheme(val displayName: String, val costCoins: Int) {
    ROYAL_MUGHAL("Mughal Emerald", 0),
    BURGUNDY_GOLD("Shahi Crimson", 250),
    SAPPHIRE_STAR("Indus Sapphire", 450),
    NOIR_CREST("Midnight Crest", 700)
}

data class PlayerSettings(
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = false,
    val vibrationEnabled: Boolean = true,
    val tableTheme: TableTheme = TableTheme.EMERALD,
    val cardBackTheme: CardBackTheme = CardBackTheme.ROYAL_MUGHAL,
    val unlockedTables: Set<String> = setOf(TableTheme.EMERALD.name),
    val unlockedCardBacks: Set<String> = setOf(CardBackTheme.ROYAL_MUGHAL.name),
    val tutorialLanguageRomanUrdu: Boolean = false,
    val chatProfanityFilter: Boolean = true
)

data class PlayerProfile(
    val displayName: String = "You",
    val avatarIndex: Int = 0,
    val gamesPlayed: Int = 0,
    val wins: Int = 0,
    val timesBhabhi: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val thullasDealt: Int = 0,
    val xp: Int = 0,
    val coins: Int = 400,
    val lastDailyClaimMs: Long = 0L
) {
    val level: Int get() = (xp / 250) + 1
    val xpIntoLevel: Int get() = xp % 250
    val winRatePercent: Int get() = if (gamesPlayed == 0) 0 else ((wins * 100) / gamesPlayed)
    val canClaimDaily: Boolean
        get() = (System.currentTimeMillis() - lastDailyClaimMs) >= TimeUnit.HOURS.toMillis(20)
}

class ThullaRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("thulla_master_prefs", Context.MODE_PRIVATE)
    private val db = Room.databaseBuilder(
        context.applicationContext,
        ThullaDatabase::class.java,
        "thulla_master.db"
    ).build()

    private val _profile = MutableStateFlow(loadProfile())
    val profile: StateFlow<PlayerProfile> = _profile.asStateFlow()

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<PlayerSettings> = _settings.asStateFlow()

    val recentMatches: Flow<List<MatchRecordEntity>> = db.matchRecordDao().observeRecentMatches()

    private fun loadProfile(): PlayerProfile = PlayerProfile(
        displayName = prefs.getString("display_name", "You") ?: "You",
        avatarIndex = prefs.getInt("avatar_index", 0),
        gamesPlayed = prefs.getInt("games_played", 0),
        wins = prefs.getInt("wins", 0),
        timesBhabhi = prefs.getInt("times_bhabhi", 0),
        currentStreak = prefs.getInt("current_streak", 0),
        bestStreak = prefs.getInt("best_streak", 0),
        thullasDealt = prefs.getInt("thullas_dealt", 0),
        xp = prefs.getInt("xp", 0),
        coins = prefs.getInt("coins", 400),
        lastDailyClaimMs = prefs.getLong("last_daily_claim_ms", 0L)
    )

    private fun loadSettings(): PlayerSettings {
        val unlockedTables = prefs.getStringSet("unlocked_tables", null) ?: setOf(TableTheme.EMERALD.name)
        val unlockedBacks = prefs.getStringSet("unlocked_backs", null) ?: setOf(CardBackTheme.ROYAL_MUGHAL.name)
        val tableName = prefs.getString("table_theme", TableTheme.EMERALD.name) ?: TableTheme.EMERALD.name
        val backName = prefs.getString("card_back_theme", CardBackTheme.ROYAL_MUGHAL.name) ?: CardBackTheme.ROYAL_MUGHAL.name
        return PlayerSettings(
            soundEnabled = prefs.getBoolean("sound_enabled", true),
            musicEnabled = prefs.getBoolean("music_enabled", false),
            vibrationEnabled = prefs.getBoolean("vibration_enabled", true),
            tableTheme = TableTheme.entries.firstOrNull { it.name == tableName } ?: TableTheme.EMERALD,
            cardBackTheme = CardBackTheme.entries.firstOrNull { it.name == backName } ?: CardBackTheme.ROYAL_MUGHAL,
            unlockedTables = unlockedTables,
            unlockedCardBacks = unlockedBacks,
            tutorialLanguageRomanUrdu = prefs.getBoolean("tutorial_roman_urdu", false),
            chatProfanityFilter = prefs.getBoolean("profanity_filter", true)
        )
    }

    fun updateProfileName(name: String, avatarIndex: Int) {
        val cleaned = name.trim().take(18).ifEmpty { "You" }
        _profile.update { it.copy(displayName = cleaned, avatarIndex = avatarIndex) }
        prefs.edit().putString("display_name", cleaned).putInt("avatar_index", avatarIndex).apply()
    }

    fun claimDailyReward(): Int {
        val current = _profile.value
        if (!current.canClaimDaily) return 0
        val reward = 250
        val now = System.currentTimeMillis()
        _profile.update { it.copy(coins = it.coins + reward, lastDailyClaimMs = now) }
        prefs.edit()
            .putInt("coins", current.coins + reward)
            .putLong("last_daily_claim_ms", now)
            .apply()
        return reward
    }

    fun updateSettings(transform: (PlayerSettings) -> PlayerSettings) {
        _settings.update { old ->
            transform(old).also { updated ->
                prefs.edit()
                    .putBoolean("sound_enabled", updated.soundEnabled)
                    .putBoolean("music_enabled", updated.musicEnabled)
                    .putBoolean("vibration_enabled", updated.vibrationEnabled)
                    .putString("table_theme", updated.tableTheme.name)
                    .putString("card_back_theme", updated.cardBackTheme.name)
                    .putStringSet("unlocked_tables", updated.unlockedTables)
                    .putStringSet("unlocked_backs", updated.unlockedCardBacks)
                    .putBoolean("tutorial_roman_urdu", updated.tutorialLanguageRomanUrdu)
                    .putBoolean("profanity_filter", updated.chatProfanityFilter)
                    .apply()
            }
        }
    }

    fun selectOrBuyTableTheme(theme: TableTheme): Boolean {
        val s = _settings.value
        if (theme.name in s.unlockedTables) {
            updateSettings { it.copy(tableTheme = theme) }
            return true
        }
        val p = _profile.value
        if (p.coins < theme.costCoins) return false
        val newCoins = p.coins - theme.costCoins
        _profile.update { it.copy(coins = newCoins) }
        prefs.edit().putInt("coins", newCoins).apply()
        updateSettings {
            it.copy(
                tableTheme = theme,
                unlockedTables = it.unlockedTables + theme.name
            )
        }
        return true
    }

    fun selectOrBuyCardBack(theme: CardBackTheme): Boolean {
        val s = _settings.value
        if (theme.name in s.unlockedCardBacks) {
            updateSettings { it.copy(cardBackTheme = theme) }
            return true
        }
        val p = _profile.value
        if (p.coins < theme.costCoins) return false
        val newCoins = p.coins - theme.costCoins
        _profile.update { it.copy(coins = newCoins) }
        prefs.edit().putInt("coins", newCoins).apply()
        updateSettings {
            it.copy(
                cardBackTheme = theme,
                unlockedCardBacks = it.unlockedCardBacks + theme.name
            )
        }
        return true
    }

    suspend fun recordMatchResult(
        playerCount: Int,
        difficulty: BotDifficulty,
        wasSafe: Boolean,
        wasBhabhi: Boolean,
        finishRank: Int,
        thullasGiven: Int,
        cardsPickedUp: Int
    ): Pair<Int, Int> {
        val baseXp = if (wasBhabhi) 30 else when (finishRank) {
            1 -> 120
            2 -> 90
            else -> 65
        }
        val diffBonus = when (difficulty) {
            BotDifficulty.EASY -> 0
            BotDifficulty.MEDIUM -> 20
            BotDifficulty.HARD -> 45
        }
        val xpEarned = baseXp + diffBonus + (thullasGiven * 10)
        val coinsEarned = if (wasBhabhi) 20 else 60 + diffBonus + (thullasGiven * 15)

        val old = _profile.value
        val newStreak = if (wasSafe) old.currentStreak + 1 else 0
        val newBest = maxOf(old.bestStreak, newStreak)
        val updated = old.copy(
            gamesPlayed = old.gamesPlayed + 1,
            wins = old.wins + if (wasSafe) 1 else 0,
            timesBhabhi = old.timesBhabhi + if (wasBhabhi) 1 else 0,
            currentStreak = newStreak,
            bestStreak = newBest,
            thullasDealt = old.thullasDealt + thullasGiven,
            xp = old.xp + xpEarned,
            coins = old.coins + coinsEarned
        )
        _profile.value = updated
        prefs.edit()
            .putInt("games_played", updated.gamesPlayed)
            .putInt("wins", updated.wins)
            .putInt("times_bhabhi", updated.timesBhabhi)
            .putInt("current_streak", updated.currentStreak)
            .putInt("best_streak", updated.bestStreak)
            .putInt("thullas_dealt", updated.thullasDealt)
            .putInt("xp", updated.xp)
            .putInt("coins", updated.coins)
            .apply()

        db.matchRecordDao().insert(
            MatchRecordEntity(
                timestampMs = System.currentTimeMillis(),
                playerCount = playerCount,
                botDifficulty = difficulty.label,
                wasSafe = wasSafe,
                wasBhabhi = wasBhabhi,
                finishRank = finishRank,
                thullasGiven = thullasGiven,
                cardsPickedUp = cardsPickedUp,
                xpEarned = xpEarned,
                coinsEarned = coinsEarned
            )
        )
        return xpEarned to coinsEarned
    }

    suspend fun deleteLocalAccountData() {
        prefs.edit().clear().apply()
        db.matchRecordDao().clearAll()
        _profile.value = PlayerProfile()
        _settings.value = PlayerSettings()
    }
}
