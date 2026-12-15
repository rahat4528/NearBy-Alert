package com.destinationalarm.app.quickaccess

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.destinationalarm.app.MainActivity
import com.destinationalarm.app.R
import com.destinationalarm.app.data.trip.LauncherShortcutManager
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.domain.tracking.TrackingStatus
import com.destinationalarm.app.domain.trip.GlanceWidgetStateMapper
import com.destinationalarm.app.domain.trip.StartTripResult
import com.destinationalarm.app.domain.trip.TripControlUseCase
import com.destinationalarm.app.domain.trip.WidgetDisplayMode
import com.destinationalarm.app.domain.trip.WidgetSizeBucket
import com.destinationalarm.app.domain.trip.WidgetUiModel
import com.destinationalarm.app.ui.i18n.localizedFor
import com.destinationalarm.app.ui.theme.DarkColorScheme
import com.destinationalarm.app.ui.theme.LightColorScheme
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first

@EntryPoint
@InstallIn(SingletonComponent::class)
interface GlanceWidgetEntryPoint {
    fun tripControlUseCase(): TripControlUseCase

    fun settingsRepository(): SettingsRepository
}

class NearByGlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NearByGlanceWidget()
}

class NearByGlanceWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(SMALL_SIZE, MEDIUM_SIZE))

    override suspend fun provideGlance(
        context: Context,
        id: GlanceId,
    ) {
        val entryPoint =
            EntryPointAccessors.fromApplication(
                context.applicationContext,
                GlanceWidgetEntryPoint::class.java,
            )
        val snapshot = entryPoint.tripControlUseCase().getTripState()
        val settings = entryPoint.settingsRepository().settings.first()
        val localized = context.localizedFor(settings.language)

        provideContent {
            GlanceTheme(
                colors = ColorProviders(light = LightColorScheme, dark = DarkColorScheme),
            ) {
                val currentSize = LocalSize.current
                val bucket =
                    if (currentSize.width < 200.dp && currentSize.height < 120.dp) {
                        WidgetSizeBucket.SMALL
                    } else {
                        WidgetSizeBucket.MEDIUM
                    }
                val model = GlanceWidgetStateMapper.map(snapshot, bucket)
                WidgetContent(
                    localizedContext = localized,
                    model = model,
                )
            }
        }
    }

    companion object {
        private val SMALL_SIZE = DpSize(120.dp, 60.dp)
        private val MEDIUM_SIZE = DpSize(240.dp, 120.dp)
        val PARAM_DEST_ID = ActionParameters.Key<Long>("dest_id")
        const val EXTRA_OPEN_ROUTE = "extra_quick_open_route"
        const val ROUTE_ONBOARDING = "onboarding"
        const val ROUTE_ACTIVE_TRACKING = "tracking"
        const val ROUTE_PICKER = "picker"
    }
}

@Composable
private fun WidgetContent(
    localizedContext: Context,
    model: WidgetUiModel,
) {
    val openAppIntent =
        Intent(localizedContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            when (model.mode) {
                WidgetDisplayMode.PERMISSIONS_MISSING ->
                    putExtra(NearByGlanceWidget.EXTRA_OPEN_ROUTE, NearByGlanceWidget.ROUTE_ONBOARDING)
                WidgetDisplayMode.ACTIVE_TRACKING ->
                    putExtra(NearByGlanceWidget.EXTRA_OPEN_ROUTE, NearByGlanceWidget.ROUTE_ACTIVE_TRACKING)
                WidgetDisplayMode.IDLE_EMPTY ->
                    putExtra(NearByGlanceWidget.EXTRA_OPEN_ROUTE, NearByGlanceWidget.ROUTE_PICKER)
                else -> Unit
            }
        }

    Column(
        modifier =
            GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.surface)
                .cornerRadius(18.dp)
                .padding(12.dp)
                .clickable(actionStartActivity(openAppIntent)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (model.mode) {
            WidgetDisplayMode.PERMISSIONS_MISSING -> {
                Text(
                    text = localizedContext.getString(R.string.app_name),
                    style =
                        TextStyle(
                            color = GlanceTheme.colors.primary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                )
                Spacer(modifier = GlanceModifier.height(4.dp))
                Text(
                    text = localizedContext.getString(R.string.widget_permissions_needed),
                    style = TextStyle(color = GlanceTheme.colors.error, fontSize = 13.sp),
                )
            }

            WidgetDisplayMode.GPS_DISABLED -> {
                Text(
                    text = localizedContext.getString(R.string.app_name),
                    style =
                        TextStyle(
                            color = GlanceTheme.colors.primary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                )
                Spacer(modifier = GlanceModifier.height(4.dp))
                Text(
                    text = localizedContext.getString(R.string.widget_gps_disabled),
                    style = TextStyle(color = GlanceTheme.colors.error, fontSize = 13.sp),
                )
            }

            WidgetDisplayMode.ACTIVE_TRACKING -> {
                val statusLabel =
                    when (model.status) {
                        TrackingStatus.APPROACHING ->
                            localizedContext.getString(R.string.tracking_status_approaching)
                        TrackingStatus.ALARM_TRIGGERED ->
                            localizedContext.getString(R.string.tracking_status_triggered)
                        TrackingStatus.SIGNAL_WEAK ->
                            localizedContext.getString(R.string.tracking_status_weak)
                        else -> localizedContext.getString(R.string.app_name)
                    }
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = statusLabel,
                            style =
                                TextStyle(
                                    color = GlanceTheme.colors.primary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                            maxLines = 1,
                        )
                        Text(
                            text = model.primaryTitle,
                            style =
                                TextStyle(
                                    color = GlanceTheme.colors.onSurface,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                            maxLines = 1,
                        )
                        Text(
                            text =
                                model.distanceText
                                    ?: localizedContext.getString(R.string.tracking_waiting_gps),
                            style =
                                TextStyle(
                                    color = GlanceTheme.colors.secondary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                            maxLines = 1,
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    Button(
                        text = localizedContext.getString(R.string.widget_cancel),
                        onClick = actionRunCallback<CancelTripWidgetAction>(),
                        colors =
                            ButtonDefaults.buttonColors(
                                backgroundColor = GlanceTheme.colors.errorContainer,
                                contentColor = GlanceTheme.colors.onErrorContainer,
                            ),
                    )
                }
            }

            WidgetDisplayMode.STALE_STOPPED_TRIP -> {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = localizedContext.getString(R.string.widget_paused_title, model.primaryTitle),
                            style =
                                TextStyle(
                                    color = GlanceTheme.colors.error,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                            maxLines = 1,
                        )
                        Text(
                            text = localizedContext.getString(R.string.widget_paused_tap),
                            style =
                                TextStyle(
                                    color = GlanceTheme.colors.onSurfaceVariant,
                                    fontSize = 12.sp,
                                ),
                            maxLines = 1,
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Button(
                        text = localizedContext.getString(R.string.widget_resume),
                        onClick =
                            actionRunCallback<StartFavoriteWidgetAction>(
                                actionParametersOf(
                                    NearByGlanceWidget.PARAM_DEST_ID to (model.activeDestinationId ?: -1L),
                                ),
                            ),
                    )
                }
            }

            WidgetDisplayMode.IDLE_FAVORITES -> {
                Text(
                    text = localizedContext.getString(R.string.app_name),
                    style =
                        TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.Start,
                ) {
                    model.favorites.forEachIndexed { idx, fav ->
                        if (idx > 0) Spacer(modifier = GlanceModifier.width(6.dp))
                        Button(
                            text = fav.label.take(12),
                            onClick =
                                actionRunCallback<StartFavoriteWidgetAction>(
                                    actionParametersOf(
                                        NearByGlanceWidget.PARAM_DEST_ID to fav.destinationId,
                                    ),
                                ),
                            modifier = GlanceModifier.defaultWeight(),
                            maxLines = 1,
                        )
                    }
                }
            }

            WidgetDisplayMode.IDLE_EMPTY -> {
                Text(
                    text = localizedContext.getString(R.string.app_name),
                    style =
                        TextStyle(
                            color = GlanceTheme.colors.primary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                )
                Spacer(modifier = GlanceModifier.height(4.dp))
                Text(
                    text = localizedContext.getString(R.string.widget_empty_favorites),
                    style =
                        TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 13.sp,
                        ),
                )
            }
        }
    }
}

class StartFavoriteWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val destId = parameters[NearByGlanceWidget.PARAM_DEST_ID]
        val entryPoint =
            EntryPointAccessors.fromApplication(
                context.applicationContext,
                GlanceWidgetEntryPoint::class.java,
            )
        when (val result = entryPoint.tripControlUseCase().startTrip(destId, useLastUsedRadius = true)) {
            is StartTripResult.Started -> Unit
            is StartTripResult.RequiresForegroundUiRoute -> {
                context.startActivity(
                    Intent(context, MainActivity::class.java).apply {
                        action = LauncherShortcutManager.ACTION_SHORTCUT_START_TRIP
                        putExtra(LauncherShortcutManager.EXTRA_DESTINATION_ID, result.destinationId)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                )
            }
            StartTripResult.PermissionsMissing -> {
                context.startActivity(
                    Intent(context, MainActivity::class.java).apply {
                        putExtra(NearByGlanceWidget.EXTRA_OPEN_ROUTE, NearByGlanceWidget.ROUTE_ONBOARDING)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                )
            }
            StartTripResult.GpsDisabled,
            StartTripResult.DestinationNotFound,
            -> {
                context.startActivity(
                    Intent(context, MainActivity::class.java).apply {
                        putExtra(NearByGlanceWidget.EXTRA_OPEN_ROUTE, NearByGlanceWidget.ROUTE_PICKER)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                )
            }
        }
    }
}

class CancelTripWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val entryPoint =
            EntryPointAccessors.fromApplication(
                context.applicationContext,
                GlanceWidgetEntryPoint::class.java,
            )
        entryPoint.tripControlUseCase().cancelTrip()
    }
}
