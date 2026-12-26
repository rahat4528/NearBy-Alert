package com.destinationalarm.app.service

import android.content.Context
import androidx.annotation.StringRes
import com.destinationalarm.app.domain.model.AppLanguage
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.ui.i18n.localizedFor
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Strings in the language chosen inside the app. Services and receivers have no Compose locale,
 * so a plain getString() there follows the phone language instead.
 */
@Singleton
class AppStrings
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        settingsRepository: SettingsRepository,
    ) {
        private val language =
            settingsRepository.settings
                .map { it.language }
                .catch { emit(AppLanguage.ENGLISH) }
                .stateIn(
                    CoroutineScope(SupervisorJob() + Dispatchers.Default),
                    SharingStarted.Eagerly,
                    AppLanguage.ENGLISH,
                )

        fun get(
            @StringRes id: Int,
            vararg args: Any,
        ): String {
            val localized = context.localizedFor(language.value)
            // The vararg overload runs String.format, which rejects a plain "%" in unformatted text.
            return if (args.isEmpty()) localized.getString(id) else localized.getString(id, *args)
        }
    }

@EntryPoint
@InstallIn(SingletonComponent::class)
interface AppStringsEntryPoint {
    fun appStrings(): AppStrings
}

fun Context.appStrings(): AppStrings =
    EntryPointAccessors.fromApplication(applicationContext, AppStringsEntryPoint::class.java).appStrings()
