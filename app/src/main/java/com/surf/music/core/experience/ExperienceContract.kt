package com.surf.music.core.experience

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import com.surf.music.SurfApp
import com.surf.music.core.audio.SurfPlayerController
import com.surf.music.core.data.SurfDataContainer
import com.surf.music.core.model.AppSettings
import com.surf.music.core.model.ExperienceDescriptor
import com.surf.music.core.model.PlayerExperience

/**
 * Shared runtime context passed into every [ExperienceModule].
 * Ensures ALL 7 experiences reuse the single [SurfPlayerController] and [SurfDataContainer]
 * with zero duplicate audio services or ExoPlayer instances.
 */
@Stable
data class ExperienceContext(
    val app: SurfApp,
    val data: SurfDataContainer,
    val player: SurfPlayerController,
    val settings: AppSettings,
    val pendingDeepLink: Uri? = null,
    val onConsumeDeepLink: () -> Unit = {},
    val onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    val onOpenExperienceSettings: () -> Unit,
    val onSwitchExperience: (PlayerExperience) -> Unit
)

/**
 * Plug-in contract implemented by each of the 7 Surf player experiences:
 * ECHO_MUSIC, SIMPMUSIC, MEETUBE, RECHORD, WAVR, BITCHORD, AURIS.
 */
interface ExperienceModule {
    val descriptor: ExperienceDescriptor

    @Composable
    fun Content(context: ExperienceContext)
}
