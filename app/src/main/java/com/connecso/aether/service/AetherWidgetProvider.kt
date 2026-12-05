package com.connecso.aether.service

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.view.View
import androidx.core.content.ContextCompat
import com.connecso.aether.R
import com.connecso.aether.WidgetActionActivity
import com.connecso.aether.core.AppLocale
import com.connecso.aether.data.SubscriptionUsageStore

/**
 * Connect and disconnect from the home screen.
 *
 * The same argument as the quick settings tile: for a user who has the app set
 * up, opening it to press one button is the only step left, and this removes
 * it. The widget is the version of that for people who do not use the shade.
 */
class AetherWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        manager: AppWidgetManager,
        widgetIds: IntArray,
    ) {
        val stage = EngineStatusStore.status.value.stage
        widgetIds.forEach { manager.updateAppWidget(it, draw(context, stage, manager.getAppWidgetOptions(it))) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: android.os.Bundle) {
        manager.updateAppWidget(appWidgetId, draw(context, EngineStatusStore.status.value.stage, newOptions))
    }

    companion object {
        /**
         * Redraws every widget on the home screen.
         *
         * Called when the engine's stage moves, which is the only time this has
         * anything new to say. The provider's own update period is zero for
         * that reason: the platform's schedule is half-hourly at best and would
         * wake the device to redraw something unchanged.
         */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = runCatching {
                manager.getAppWidgetIds(
                    ComponentName(context, AetherWidgetProvider::class.java),
                )
            }.getOrNull() ?: return
            if (ids.isEmpty()) return
            ids.forEach { id ->
                manager.updateAppWidget(id, draw(context, EngineStatusStore.status.value.stage, manager.getAppWidgetOptions(id)))
            }
        }

        private fun draw(context: Context, stage: EngineStage, options: android.os.Bundle): RemoteViews {
            val width = maxOf(
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0),
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0),
            )
            val height = maxOf(
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0),
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0),
            )
            val layout = when {
                width < 110 || height < 70 -> R.layout.widget_aether_small
                height < 110 || width < 170 -> R.layout.widget_aether_medium
                width >= 240 && height >= 150 -> R.layout.widget_aether_expanded
                else -> R.layout.widget_aether
            }
            if (layout == R.layout.widget_aether_small) return drawSmall(context, stage)
            if (layout == R.layout.widget_aether_medium) return drawMedium(context, stage)
            if (layout == R.layout.widget_aether_expanded) return drawExpanded(context, stage)
            val face = WidgetFaces.of(stage)
            // Resolved per draw, not once: a provider is not kept alive between
            // updates, and the language the user chose in the app is not the
            // launcher's. Reading it here is what stops a Persian user seeing
            // an English widget beside a Persian app.
            val words = AppLocale.wrap(context.applicationContext)
            return RemoteViews(context.packageName, R.layout.widget_aether).apply {
                setTextViewText(R.id.widget_state, words.getString(face.state))
                setImageViewResource(R.id.widget_logo, R.mipmap.ic_launcher)
                val country = if (stage == EngineStage.CONNECTED) {
                    SubscriptionUsageStore.country(context)
                } else ""
                setTextViewText(
                    R.id.widget_detail,
                    country.ifBlank { words.getString(R.string.app_name) },
                )
                val usage = SubscriptionUsageStore.current(context)
                val usedBytes = usage?.usedBytes
                val usageText = when {
                    usage == null -> words.getString(R.string.widget_usage_no_subscription)
                    usage.unlimited && usedBytes != null -> words.getString(
                        R.string.widget_usage_unlimited,
                        formatBytes(usedBytes),
                    )
                    usedBytes != null && usage.totalBytes != null -> words.getString(
                        R.string.widget_usage_values,
                        formatBytes(usedBytes),
                        formatBytes(usage.totalBytes),
                        usage.remainingBytes?.let(::formatBytes) ?: "—",
                    )
                    else -> words.getString(R.string.widget_usage_unavailable)
                }
                setTextViewText(R.id.widget_usage, usageText)
                setViewVisibility(R.id.widget_usage, View.VISIBLE)
                val quota = usage?.totalBytes?.takeIf { it > 0 }?.let { total ->
                    usedBytes?.let { (it.toDouble() / total).coerceIn(0.0, 1.0) }
                }
                setViewVisibility(R.id.widget_quota, if (quota == null) View.GONE else View.VISIBLE)
                if (quota != null) setProgressBar(R.id.widget_quota, 100, (quota * 100).toInt(), false)
                setTextViewText(R.id.widget_action, words.getString(face.action))
                setInt(
                    R.id.widget_dot,
                    "setColorFilter",
                    ContextCompat.getColor(context, face.dot),
                )
                setInt(R.id.widget_action, "setBackgroundResource", face.actionBackground)
                setTextColor(
                    R.id.widget_action,
                    ContextCompat.getColor(context, face.actionText),
                )
                setOnClickPendingIntent(R.id.widget_action, tap(context, face.tap))
                val connected = stage == EngineStage.CONNECTED
                setViewVisibility(R.id.widget_ping, if (connected) View.VISIBLE else View.GONE)
                if (connected) {
                    setOnClickPendingIntent(R.id.widget_ping, ping(context))
                }
                // The card behind the button always opens the app, whatever the
                // button is doing. A widget with one target and no way back to
                // the app is a worse trade than a second tap target.
                setOnClickPendingIntent(R.id.widget_root, tap(context, null))
            }
        }

        private fun drawSmall(context: Context, stage: EngineStage): RemoteViews {
            val face = WidgetFaces.of(stage)
            val icon = when (stage) {
                EngineStage.CONNECTED -> R.drawable.ic_widget_power_connected
                EngineStage.PREPARING, EngineStage.CONNECTING, EngineStage.STOPPING -> R.drawable.ic_widget_power_working
                EngineStage.ERROR -> R.drawable.ic_widget_power_failed
                EngineStage.IDLE -> R.drawable.ic_widget_power_disconnected
            }
            return RemoteViews(context.packageName, R.layout.widget_aether_small).apply {
                setImageViewResource(R.id.widget_small_power, icon)
                setContentDescription(R.id.widget_small_power, context.getString(face.state))
                setOnClickPendingIntent(R.id.widget_small_root, tap(context, face.tap))
            }
        }

        private fun drawMedium(context: Context, stage: EngineStage): RemoteViews {
            val words = AppLocale.wrap(context.applicationContext)
            val face = WidgetFaces.of(stage)
            val usage = SubscriptionUsageStore.current(context)
            val used = usage?.usedBytes
            val usageText = when {
                usage == null -> words.getString(R.string.widget_usage_no_subscription)
                usage.unlimited && used != null -> words.getString(R.string.widget_usage_unlimited, formatBytes(used))
                used != null && usage.totalBytes != null -> words.getString(R.string.widget_usage_values,
                    formatBytes(used), formatBytes(usage.totalBytes), usage.remainingBytes?.let(::formatBytes) ?: "—")
                else -> words.getString(R.string.widget_usage_unavailable)
            }
            val quota = usage?.totalBytes?.takeIf { it > 0 }?.let { total -> used?.let { (it.toDouble() / total).coerceIn(0.0, 1.0) } }
            return RemoteViews(context.packageName, R.layout.widget_aether_medium).apply {
                setImageViewResource(R.id.widget_medium_logo, R.mipmap.ic_launcher)
                setTextViewText(R.id.widget_medium_state, words.getString(face.state))
                val country = if (stage == EngineStage.CONNECTED) SubscriptionUsageStore.country(context) else ""
                setTextViewText(R.id.widget_medium_detail, country.ifBlank { words.getString(R.string.app_name) })
                setTextViewText(R.id.widget_medium_usage, usageText)
                setViewVisibility(R.id.widget_medium_quota, if (quota == null) View.GONE else View.VISIBLE)
                if (quota != null) setProgressBar(R.id.widget_medium_quota, 100, (quota * 100).toInt(), false)
                setTextViewText(R.id.widget_medium_action, words.getString(face.action))
                setInt(R.id.widget_medium_dot, "setColorFilter", ContextCompat.getColor(context, face.dot))
                setInt(R.id.widget_medium_action, "setBackgroundResource", face.actionBackground)
                setTextColor(R.id.widget_medium_action, ContextCompat.getColor(context, face.actionText))
                setOnClickPendingIntent(R.id.widget_medium_action, tap(context, face.tap))
                setOnClickPendingIntent(R.id.widget_medium_root, tap(context, null))
            }
        }

        private fun drawExpanded(context: Context, stage: EngineStage): RemoteViews {
            val words = AppLocale.wrap(context.applicationContext)
            val face = WidgetFaces.of(stage)
            val usage = SubscriptionUsageStore.current(context)
            val used = usage?.usedBytes
            val usageText = when {
                usage == null -> words.getString(R.string.widget_usage_no_subscription)
                usage.unlimited && used != null -> words.getString(R.string.widget_usage_unlimited, formatBytes(used))
                used != null && usage.totalBytes != null -> words.getString(R.string.widget_usage_values,
                    formatBytes(used), formatBytes(usage.totalBytes), usage.remainingBytes?.let(::formatBytes) ?: "—")
                else -> words.getString(R.string.widget_usage_unavailable)
            }
            val quota = usage?.totalBytes?.takeIf { it > 0 }?.let { total -> used?.let { (it.toDouble() / total).coerceIn(0.0, 1.0) } }
            val country = if (stage == EngineStage.CONNECTED) SubscriptionUsageStore.country(context) else ""
            return RemoteViews(context.packageName, R.layout.widget_aether_expanded).apply {
                setImageViewResource(R.id.widget_expanded_logo, R.mipmap.ic_launcher)
                setTextViewText(R.id.widget_expanded_state, words.getString(face.state))
                setTextViewText(R.id.widget_expanded_detail, country.ifBlank { words.getString(R.string.app_name) })
                setTextViewText(R.id.widget_expanded_usage, usageText)
                setViewVisibility(R.id.widget_expanded_quota, if (quota == null) View.GONE else View.VISIBLE)
                if (quota != null) setProgressBar(R.id.widget_expanded_quota, 100, (quota * 100).toInt(), false)
                setTextViewText(R.id.widget_expanded_action, words.getString(face.action))
                setInt(R.id.widget_expanded_dot, "setColorFilter", ContextCompat.getColor(context, face.dot))
                setInt(R.id.widget_expanded_action, "setBackgroundResource", face.actionBackground)
                setTextColor(R.id.widget_expanded_action, ContextCompat.getColor(context, face.actionText))
                setOnClickPendingIntent(R.id.widget_expanded_action, tap(context, face.tap))
                setViewVisibility(R.id.widget_expanded_ping, if (stage == EngineStage.CONNECTED) View.VISIBLE else View.GONE)
                if (stage == EngineStage.CONNECTED) setOnClickPendingIntent(R.id.widget_expanded_ping, ping(context))
                setOnClickPendingIntent(R.id.widget_expanded_root, tap(context, null))
            }
        }

        /**
         * What a tap runs.
         *
         * Through an activity rather than straight to the service: starting a
         * foreground service from a broadcast is refused on recent Android, and
         * the first connection needs `VpnService.prepare`, whose consent dialog
         * only an activity can show. The activity is invisible and finishes at
         * once.
         */
        private fun tap(context: Context, action: WidgetAction?): PendingIntent? {
            if (action == WidgetAction.NONE) return null
            val intent = Intent(context, WidgetActionActivity::class.java)
                .setAction(
                    when (action) {
                        WidgetAction.CONNECT -> WidgetActionActivity.ACTION_CONNECT
                        WidgetAction.STOP -> WidgetActionActivity.ACTION_STOP
                        else -> WidgetActionActivity.ACTION_OPEN
                    },
                )
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return PendingIntent.getActivity(
                context,
                // One per action, or the second would silently reuse the
                // first's intent and every button would do the same thing.
                (action?.ordinal ?: -1) + 1,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun ping(context: Context): PendingIntent {
            val intent = AetherVpnService.pingIntent(context)
            return PendingIntent.getService(
                context,
                100,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
