package com.example.data

import android.content.Context
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DailyQuote(
    val id: Int,
    val text: String,
    val author: String,
    val theme: String,
    val actionPrompt: String,
)

object DailyQuoteCatalog {
    val quotes: List<DailyQuote> = listOf(
        DailyQuote(1, "We are what we repeatedly do. Excellence, then, is not an act, but a habit.", "Will Durant", "Discipline", "Pick one small habit to protect today."),
        DailyQuote(2, "You have power over your mind—not outside events. Realize this, and you will find strength.", "Marcus Aurelius", "Clarity", "Notice one thing outside your control and let it go."),
        DailyQuote(3, "Focus is a matter of deciding what things you are not going to do.", "John Carmack", "Focus", "Choose the single priority that matters most this morning."),
        DailyQuote(4, "The secret of getting ahead is getting started.", "Mark Twain", "Action", "Start a 15-minute focus block on the task you keep delaying."),
        DailyQuote(5, "Simplicity is about subtracting the obvious and adding the meaningful.", "John Maeda", "Clarity", "Clear one distraction before checking messages."),
        DailyQuote(6, "Do not wait; the time will never be just right.", "Napoleon Hill", "Action", "Take the smallest concrete step right now."),
        DailyQuote(7, "It is not that we have a short time to live, but that we waste a lot of it.", "Seneca", "Focus", "Guard one uninterrupted hour for deep work."),
        DailyQuote(8, "Small daily improvements over time lead to stunning results.", "Robin Sharma", "Growth", "Log one win today, however quiet."),
        DailyQuote(9, "What gets measured gets managed.", "Peter Drucker", "Discipline", "Review your streak and weekly insights after lunch."),
        DailyQuote(10, "Well begun is half done.", "Aristotle", "Action", "Give your first hour to creation, not reaction."),
        DailyQuote(11, "He who has a why to live can bear almost any how.", "Friedrich Nietzsche", "Purpose", "Write one line on why today's work matters."),
        DailyQuote(12, "In the middle of difficulty lies opportunity.", "Albert Einstein", "Resilience", "Reframe one obstacle into an experiment."),
        DailyQuote(13, "Energy and persistence conquer all things.", "Benjamin Franklin", "Discipline", "Pace yourself with a real break between blocks."),
        DailyQuote(14, "The best time to plant a tree was 20 years ago. The second best time is now.", "Chinese Proverb", "Growth", "Begin one habit you'll thank yourself for next month."),
        DailyQuote(15, "Calm mind brings inner strength and self-confidence.", "Dalai Lama", "Calm", "Take three slow breaths before opening your inbox."),
        DailyQuote(16, "Action is the foundational key to all success.", "Pablo Picasso", "Action", "Close the loop on one overdue item."),
        DailyQuote(17, "Your calm mind is the ultimate weapon against your challenges.", "Bryant McGill", "Calm", "Set quiet hours so your evenings truly restore you."),
        DailyQuote(18, "Success is the sum of small efforts, repeated day in and day out.", "Robert Collier", "Discipline", "Complete today's core check-ins."),
        DailyQuote(19, "Happiness depends upon ourselves.", "Aristotle", "Perspective", "Capture one thing you appreciate in Ritual Notes."),
        DailyQuote(20, "To improve is to change; to be perfect is to change often.", "Winston Churchill", "Growth", "Refine one rule or routine that feels clunky."),
        DailyQuote(21, "Never mistake motion for action.", "Ernest Hemingway", "Focus", "Finish one meaningful output instead of ten tiny checks."),
        DailyQuote(22, "Be faithful in small things because it is in them that your strength lies.", "Mother Teresa", "Kindness", "Send a brief thoughtful note to someone who matters."),
        DailyQuote(23, "You miss 100% of the shots you don't take.", "Wayne Gretzky", "Courage", "Send the reply or proposal you've been hesitating on."),
        DailyQuote(24, "The obstacle is the way.", "Ryan Holiday", "Resilience", "Tackle the hardest item on your list first."),
        DailyQuote(25, "An investment in knowledge pays the best interest.", "Benjamin Franklin", "Growth", "Spend 10 minutes reading something lasting today."),
        DailyQuote(26, "Everything you can imagine is real.", "Pablo Picasso", "Creativity", "Sketch one fresh idea without judging it yet."),
        DailyQuote(27, "Lost time is never found again.", "Benjamin Franklin", "Focus", "Batch your email checks twice instead of all day."),
        DailyQuote(28, "Believe you can and you're halfway there.", "Theodore Roosevelt", "Courage", "Speak to yourself like a steady coach today."),
        DailyQuote(29, "Stay hungry, stay foolish.", "Steve Jobs", "Curiosity", "Ask one better question before deciding."),
        DailyQuote(30, "Quality is not an act, it is a habit.", "Aristotle", "Discipline", "Slow down by 10% and finish one thing cleanly."),
        DailyQuote(31, "Fall seven times and stand up eight.", "Japanese Proverb", "Resilience", "Reset gently if yesterday didn't go to plan."),
        DailyQuote(32, "The only true wisdom is in knowing you know nothing.", "Socrates", "Wisdom", "Stay open to changing your mind with new facts."),
        DailyQuote(33, "Where your attention goes, your time goes.", "Idowu Koyenikan", "Focus", "Silence one noisy notification today."),
        DailyQuote(34, "Turn your wounds into wisdom.", "Oprah Winfrey", "Resilience", "Write down one lesson from a recent setback."),
        DailyQuote(35, "Do what you can, with what you have, where you are.", "Theodore Roosevelt", "Action", "Use today's energy honestly without waiting for ideal conditions."),
        DailyQuote(36, "Knowing is not enough; we must apply. Willing is not enough; we must do.", "Johann Wolfgang von Goethe", "Action", "Turn one note into a scheduled reminder."),
        DailyQuote(37, "Great things are done by a series of small things brought together.", "Vincent van Gogh", "Discipline", "Respect the quiet work of showing up."),
        DailyQuote(38, "Strive not to be a success, but rather to be of value.", "Albert Einstein", "Purpose", "Make one person's day lighter today."),
        DailyQuote(39, "Nothing is impossible, the word itself says I'm possible.", "Audrey Hepburn", "Hope", "Take one optimistic step forward."),
        DailyQuote(40, "Either you run the day or the day runs you.", "Jim Rohn", "Focus", "Plan your next 90 minutes intentionally."),
        DailyQuote(41, "Beware the barrenness of a busy life.", "Socrates", "Calm", "Cross off one commitment that adds noise, not value."),
        DailyQuote(42, "If you want to go fast, go alone. If you want to go far, go together.", "African Proverb", "Kindness", "Check in on a trusted friend or family member."),
        DailyQuote(43, "Character is doing the right thing when nobody's looking.", "J.C. Watts", "Integrity", "Keep the promise you made to yourself this morning."),
        DailyQuote(44, "Patience is bitter, but its fruit is sweet.", "Jean-Jacques Rousseau", "Patience", "Trust steady progress over rushed shortcuts."),
        DailyQuote(45, "The journey of a thousand miles begins with one step.", "Lao Tzu", "Action", "Take step one before noon."),
        DailyQuote(46, "A smooth sea never made a skilled sailor.", "Franklin D. Roosevelt", "Resilience", "Notice what today's challenge is teaching you."),
        DailyQuote(47, "Gratitude turns what we have into enough.", "Aesop", "Gratitude", "Name two ordinary things going right today."),
        DailyQuote(48, "Keep your face always toward the sunshine—and shadows will fall behind you.", "Walt Whitman", "Hope", "Step outside for ten minutes of daylight."),
        DailyQuote(49, "What we fear doing most is usually what we most need to do.", "Tim Ferriss", "Courage", "Send that one uncomfortable message early."),
        DailyQuote(50, "Silence is a source of great strength.", "Lao Tzu", "Calm", "Enjoy five quiet minutes with no screen."),
        DailyQuote(51, "Success is walking from failure to failure with no loss of enthusiasm.", "Winston Churchill", "Resilience", "Treat a missed check-in as data, not defeat."),
        DailyQuote(52, "Do not let making a living prevent you from making a life.", "John Wooden", "Balance", "Stop working at your planned time tonight."),
        DailyQuote(53, "You cannot pour from an empty cup. Take care of yourself first.", "Norm Kelly", "Health", "Drink water and take a stretch break right now."),
        DailyQuote(54, "The measure of intelligence is the ability to change.", "Albert Einstein", "Wisdom", "Adjust your plan if today brings new priorities."),
        DailyQuote(55, "Live as if you were to die tomorrow. Learn as if you were to live forever.", "Mahatma Gandhi", "Growth", "Explore one topic with fresh curiosity."),
        DailyQuote(56, "Everything starts with a sunrise, but it's what we do before it sets that matters.", "K. McGraw", "Purpose", "Decide how you want tonight to feel."),
        DailyQuote(57, "Less, but better.", "Dieter Rams", "Clarity", "Pick fewer tasks and execute them thoughtfully."),
        DailyQuote(58, "Rest is not idleness.", "John Lubbock", "Balance", "Protect real recovery so tomorrow starts strong."),
        DailyQuote(59, "Be the change that you wish to see in the world.", "Mahatma Gandhi", "Purpose", "Lead by quiet example today."),
        DailyQuote(60, "Start where you are. Use what you have. Do what you can.", "Arthur Ashe", "Action", "Momentum begins with one honest minute."),
    )

    fun quoteForDate(dateKey: String): DailyQuote {
        val parts = dateKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
        val day = parts.getOrNull(2)?.toIntOrNull() ?: 1
        val cal = Calendar.getInstance().apply { set(year, month, day) }
        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
        val index = Math.floorMod(year * 366 + dayOfYear, quotes.size)
        return quotes[index]
    }

    fun nextQuoteAfter(currentId: Int): DailyQuote {
        val idx = quotes.indexOfFirst { it.id == currentId }
        return if (idx == -1) quotes.first() else quotes[(idx + 1) % quotes.size]
    }

    fun findById(id: Int): DailyQuote? = quotes.firstOrNull { it.id == id }

    fun todayDateKey(nowMs: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))

    fun todayDisplayDate(nowMs: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(nowMs))
}

class DailyQuoteStore(context: Context, userId: String) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "dtd_daily_quotes_$userId",
        Context.MODE_PRIVATE,
    )

    fun isEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, true)

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun lastShownDateKey(): String? = prefs.getString(KEY_LAST_SHOWN_DATE, null)

    fun shouldShowToday(todayKey: String = DailyQuoteCatalog.todayDateKey()): Boolean =
        isEnabled() && lastShownDateKey() != todayKey

    fun markShownToday(todayKey: String = DailyQuoteCatalog.todayDateKey()) {
        prefs.edit().putString(KEY_LAST_SHOWN_DATE, todayKey).apply()
    }

    fun loadFavoriteIds(): Set<Int> {
        val raw = prefs.getString(KEY_FAVORITES, null) ?: return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.getInt(it) }.toSet()
        }.getOrDefault(emptySet())
    }

    fun toggleFavorite(quoteId: Int): Set<Int> {
        val current = loadFavoriteIds().toMutableSet()
        if (!current.add(quoteId)) current.remove(quoteId)
        val arr = JSONArray()
        current.sorted().forEach { arr.put(it) }
        prefs.edit().putString(KEY_FAVORITES, arr.toString()).apply()
        return current
    }

    companion object {
        private const val KEY_ENABLED = "daily_quote_enabled"
        private const val KEY_LAST_SHOWN_DATE = "last_shown_date"
        private const val KEY_FAVORITES = "favorite_quote_ids"
    }
}
