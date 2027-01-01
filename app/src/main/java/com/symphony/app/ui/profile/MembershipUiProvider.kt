package com.symphony.app.ui.profile

import androidx.compose.runtime.Composable
import com.symphony.app.BuildConfig

/**
 * Distribution-neutral contract for the profile membership area.
 *
 * The concrete BillingClient implementation exists only in the Play Store source set.
 * The regular GitHub APK never loads or packages that implementation.
 */
internal interface MembershipUiProvider {
    @Composable
    fun Content(isAccountSignedIn: Boolean)
}

internal object MembershipUiProviderFactory {
    fun create(): MembershipUiProvider? {
        if (!BuildConfig.PLAY_STORE_DISTRIBUTION) return null

        return runCatching {
            Class.forName("com.symphony.app.ui.profile.PlayStoreMembershipUiProvider")
                .getDeclaredConstructor()
                .newInstance() as MembershipUiProvider
        }.getOrNull()
    }
}
