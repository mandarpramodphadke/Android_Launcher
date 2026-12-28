package com.ailauncher.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class WorkAppRulesTest {

    private val own = "com.ailauncher"

    private fun app(pkg: String, label: String, profile: Long = 10, activity: String = "$pkg.Main") = ProfileApp(pkg, activity, label, profile)

    private fun profile(serial: Long, kind: ProfileKind, paused: Boolean = false, vararg apps: ProfileApp) =
        OtherProfile(serial, kind, paused, apps.toList())

    @Test
    fun noWorkSectionWithoutAWorkProfile() {
        assertThat(WorkAppRules.of(CloneSpaceInfo(), own)).isNull()
        // The clone space lives in Private Space, and the phone's own clones aren't work apps.
        val info = CloneSpaceInfo(
            space = profile(11, ProfileKind.CLONE_SPACE, false, app("com.whatsapp", "WhatsApp", 11)),
            others = listOf(profile(12, ProfileKind.CLONE, false, app("com.instagram.android", "Instagram", 12))),
        )
        assertThat(WorkAppRules.of(info, own)).isNull()
    }

    @Test
    fun listsWorkAppsAToZWithoutAiLauncherItself() {
        val work = profile(
            10, ProfileKind.WORK, false,
            app("com.microsoft.teams", "Teams"),
            app("com.microsoft.office.outlook", "Outlook"),
            app(own, "AI Launcher"),
            app("com.microsoft.windowsintune.companyportal", "company Portal"),
            app("com.microsoft.office.word", "Word"),
        )
        val section = WorkAppRules.of(CloneSpaceInfo(others = listOf(work)), own)!!
        assertThat(section.apps.map { it.label }).containsExactly("company Portal", "Outlook", "Teams", "Word").inOrder()
        assertThat(section.paused).isFalse()
        assertThat(section.serial).isEqualTo(10)
    }

    @Test
    fun anUnnamedProfileCountsAsWork() {
        // Before Android 15 the launcher can't read a profile's type.
        val other = profile(10, ProfileKind.OTHER, false, app("com.microsoft.office.outlook", "Outlook"))
        assertThat(WorkAppRules.isWork(other)).isTrue()
        assertThat(WorkAppRules.of(CloneSpaceInfo(others = listOf(other)), own)!!.apps).hasSize(1)
        assertThat(WorkAppRules.isWork(profile(11, ProfileKind.CLONE))).isFalse()
        assertThat(WorkAppRules.isWork(profile(12, ProfileKind.CLONE_SPACE))).isFalse()
        // Android 15's private space keeps its apps private.
        assertThat(WorkAppRules.isWork(profile(13, ProfileKind.PRIVATE))).isFalse()
    }

    @Test
    fun anEmptyWorkProfileStillShowsTheSection() {
        // Company Portal is still installing the work apps.
        val section = WorkAppRules.of(CloneSpaceInfo(others = listOf(profile(10, ProfileKind.WORK))), own)
        assertThat(section).isNotNull()
        assertThat(section!!.apps).isEmpty()
        assertThat(WorkAppRules.summary(section)).isEqualTo("0 work apps")
    }

    @Test
    fun pausedOnlyWhenEveryWorkProfileIsOff() {
        val off = profile(10, ProfileKind.WORK, true, app("com.microsoft.office.outlook", "Outlook"))
        assertThat(WorkAppRules.of(CloneSpaceInfo(others = listOf(off)), own)!!.paused).isTrue()
        val on = profile(13, ProfileKind.OTHER, false, app("com.slack", "Slack", 13))
        val both = WorkAppRules.of(CloneSpaceInfo(others = listOf(off, on)), own)!!
        assertThat(both.paused).isFalse()
        assertThat(both.apps.map { it.label }).containsExactly("Outlook", "Slack").inOrder()
    }

    @Test
    fun twoIconsOfOneAppAreBothShownButNoDuplicates() {
        val work = profile(
            10, ProfileKind.WORK, false,
            app("com.microsoft.office.officehubrow", "Microsoft 365 (Office)"),
            app("com.microsoft.office.officehubrow", "Microsoft 365 (Office)"),
            app("com.microsoft.office.officehubrow", "Lens", activity = "com.microsoft.office.officehubrow.Lens"),
        )
        val section = WorkAppRules.of(CloneSpaceInfo(others = listOf(work)), own)!!
        assertThat(section.apps.map { it.label }).containsExactly("Lens", "Microsoft 365 (Office)").inOrder()
    }

    @Test
    fun searchFindsWorkAppsByNameAndPackage() {
        val section = WorkAppRules.of(
            CloneSpaceInfo(
                others = listOf(
                    profile(
                        10, ProfileKind.WORK, false,
                        app("com.microsoft.office.outlook", "Outlook"),
                        app("com.microsoft.teams", "Teams"),
                        app("com.microsoft.office.excel", "Excel"),
                    ),
                ),
            ),
            own,
        )
        assertThat(WorkAppRules.search("outl", section).map { it.label }).containsExactly("Outlook")
        assertThat(WorkAppRules.search("teams", section).map { it.label }).containsExactly("Teams")
        assertThat(WorkAppRules.search("excel", section).first().label).isEqualTo("Excel")
        assertThat(WorkAppRules.search("  ", section)).isEmpty()
        assertThat(WorkAppRules.search("outlook", null)).isEmpty()
        assertThat(WorkAppRules.search("zzzzzz", section)).isEmpty()
    }

    @Test
    fun summaries() {
        val one = WorkApps(listOf(app("com.microsoft.office.outlook", "Outlook")), paused = false, serial = 10)
        assertThat(WorkAppRules.summary(one)).isEqualTo("1 work app")
        assertThat(WorkAppRules.summary(one.copy(apps = one.apps + app("com.microsoft.teams", "Teams")))).isEqualTo("2 work apps")
        assertThat(WorkAppRules.summary(one.copy(paused = true))).isEqualTo("Work apps are off")
    }
}
