package com.ailauncher.presentation

import com.ailauncher.domain.model.SpaceCandidate
import com.ailauncher.domain.model.SpaceEntry
import com.ailauncher.domain.model.SpaceMaker
import com.ailauncher.presentation.spaces.PhoneSpaceState

/**
 * PHONE_SPACES: example screens for the screenshots and the accessibility check. The class names
 * are made up ("Example…"); what a real phone offers is found on it.
 */
object PhoneSpaceFixture {
    val entry = SpaceEntry("com.vivo.xspace", "com.vivo.xspace.ExampleEntryActivity", "Private space")

    private val found = listOf(
        SpaceCandidate(entry, fromSpaceApp = true, likely = true),
        SpaceCandidate(SpaceEntry("com.vivo.xspace", "com.vivo.xspace.ExampleAboutActivity", "About Private space"), fromSpaceApp = true, likely = false),
        SpaceCandidate(
            SpaceEntry("com.vivo.privacylauncher", "com.vivo.privacylauncher.ExampleSettingsActivity", "Privacy launcher settings"),
            fromSpaceApp = true,
            likely = false,
        ),
        SpaceCandidate(SpaceEntry("com.android.settings", "com.android.settings.ExamplePrivacyActivity", "Security & privacy"), fromSpaceApp = false, likely = false),
    )

    val vivo = PhoneSpaceState(SpaceMaker.VIVO, found, chosen = null)
    val chosen = vivo.copy(chosen = entry)
    val none = PhoneSpaceState(maker = null, candidates = emptyList(), chosen = null)
}
