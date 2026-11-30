package com.ailauncher.domain.memory

import com.ailauncher.domain.model.Memory
import com.ailauncher.domain.model.MemoryCategory
import com.ailauncher.domain.model.MemoryImportance
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class MemoryRulesTest {

    private val zone = ZoneId.of("Asia/Kolkata")

    /** Monday 23 November 2026, 10:15. */
    private val now = ZonedDateTime.of(2026, 11, 23, 10, 15, 0, 0, zone)
    private var nextId = 1L

    private fun memory(text: String, importance: MemoryImportance = MemoryImportance.NORMAL, expiresAt: Long? = null, at: Long = nextId) =
        Memory(nextId++, text, at, importance = importance, expiresAt = expiresAt, updatedAt = at)

    @Test
    fun guessesWhatAMemoryIsAbout() {
        assertThat(MemoryRules.categorize("I'm vegetarian")).isEqualTo(MemoryCategory.PERSONAL)
        assertThat(MemoryRules.categorize("My boss is called Priya")).isEqualTo(MemoryCategory.WORK)
        assertThat(MemoryRules.categorize("My phone charger is in the blue bag")).isEqualTo(MemoryCategory.DEVICE)
        assertThat(MemoryRules.categorize("I listen to podcasts on Spotify")).isEqualTo(MemoryCategory.APPS)
        assertThat(MemoryRules.categorize("My morning routine starts at 6")).isEqualTo(MemoryCategory.PRODUCTIVITY)
        assertThat(MemoryRules.categorize("I parked on level 3")).isEqualTo(MemoryCategory.TEMPORARY)
        assertThat(MemoryRules.categorize("The spare key is under the mat")).isEqualTo(MemoryCategory.NOTE)
    }

    @Test
    fun temporaryInformationExpires() {
        fun at(text: String) = MemoryRules.expiresAt(text, now)?.let { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDateTime().toString() }
        assertThat(at("The plumber comes today at 4")).isEqualTo("2026-11-24T00:00")
        assertThat(at("I'm out of the office until tomorrow")).isEqualTo("2026-11-25T00:00")
        assertThat(at("We have guests this weekend")).isEqualTo("2026-11-30T00:00")
        assertThat(at("I parked on level 3")).isEqualTo("2026-11-30T00:00")
        assertThat(at("My wife's birthday is 4 March")).isNull()
        val m = Memory(1, "x", 0, expiresAt = 100)
        assertThat(m.expired(99)).isFalse()
        assertThat(m.expired(100)).isTrue()
    }

    @Test
    fun secretsAreNeverKept() {
        listOf(
            "My bank PIN is 4521", "wifi password is hunter2", "Card number 4111 1111 1111 1111",
            "my OTP is 553201", "the CVV is 123", "my seed phrase is apple banana",
        ).forEach { assertThat(MemoryRules.isSecret(it)).isTrue() }
        listOf("My gym locker is number 112", "Pin the recipe to my home screen?", "My flight is AI 302 at 7:40").forEach {
            assertThat(MemoryRules.isSecret(it)).isFalse()
        }
    }

    @Test
    fun findsDuplicatesAndConflicts() {
        val car = memory("My car is on level 3")
        val birthday = memory("My wife's birthday is 4 March")
        val existing = listOf(car, birthday)
        assertThat(MemoryRules.duplicateOf(existing, "my car's on level 3")).isEqualTo(car)
        // Same words, another number: not the same memory, a newer one that replaces it.
        assertThat(MemoryRules.duplicateOf(existing, "My car is on level 5")).isNull()
        assertThat(MemoryRules.conflictWith(existing, "My car is on level 5")).isEqualTo(car)
        assertThat(MemoryRules.conflictWith(existing, "My wife's birthday is 12 March")).isEqualTo(birthday)
        assertThat(MemoryRules.conflictWith(existing, "My gym locker is 42")).isNull()
        assertThat(MemoryRules.conflictWith(existing, "I'm vegetarian")).isNull()
    }

    @Test
    fun selectsOnlyWhatTheRequestIsAbout() {
        val nowMillis = now.toInstant().toEpochMilli()
        val diet = memory("I'm vegetarian")
        val car = memory("My car is parked on level 3", expiresAt = nowMillis + 1_000)
        val old = memory("Parked at the station", expiresAt = nowMillis - 1)
        val always = memory("Call me Sam", importance = MemoryImportance.HIGH)
        val quiet = memory("My salary is paid on the 25th", importance = MemoryImportance.LOW)
        val all = listOf(diet, car, old, always, quiet)

        assertThat(MemoryRules.select(all, "Where did I park?", nowMillis)).containsExactly(always, car).inOrder()
        assertThat(MemoryRules.select(all, "Plan my dinner", nowMillis)).containsExactly(always, diet).inOrder()
        assertThat(MemoryRules.select(all, "Set a timer for 5 minutes", nowMillis)).containsExactly(always)
        // "Only when asked": one word in common is not enough, two are.
        assertThat(MemoryRules.select(all, "When is my salary due?", nowMillis)).doesNotContain(quiet)
        assertThat(MemoryRules.select(all, "When is my salary paid?", nowMillis)).contains(quiet)
        // Bounded in count and length.
        val many = (1..20).map { memory("Dinner idea number $it with pasta and vegetables") }
        assertThat(MemoryRules.select(many, "dinner ideas", nowMillis).size).isAtMost(MemoryRules.MAX_IN_PROMPT)
    }

    @Test
    fun exportsAndImportsMemories() {
        val list = listOf(
            Memory(1, "I'm vegetarian", 1_000, MemoryCategory.PERSONAL, MemoryImportance.HIGH),
            Memory(2, "Parked on level 3", 2_000, MemoryCategory.TEMPORARY, MemoryImportance.NORMAL, expiresAt = 9_000),
        )
        val back = MemoryExport.decode(MemoryExport.encode(list, "2026-11-30 10:00"))!!
        assertThat(back.map { Triple(it.text, it.category, it.importance) }).containsExactly(
            Triple("I'm vegetarian", MemoryCategory.PERSONAL, MemoryImportance.HIGH),
            Triple("Parked on level 3", MemoryCategory.TEMPORARY, MemoryImportance.NORMAL),
        ).inOrder()
        assertThat(back[1].expiresAt).isEqualTo(9_000)
        assertThat(MemoryExport.decode("{\"memories\": []}")).isNull()
        assertThat(MemoryExport.decode("not json")).isNull()
    }
}
