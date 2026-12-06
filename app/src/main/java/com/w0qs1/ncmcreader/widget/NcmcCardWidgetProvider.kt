package com.w0qs1.ncmcreader.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import com.w0qs1.ncmcreader.MainActivity
import com.w0qs1.ncmcreader.R
import com.w0qs1.ncmcreader.data.NcmcDatabaseHelper
import com.w0qs1.ncmcreader.data.NcmcOperatorDatabaseHelper
import java.util.Locale

class NcmcCardWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        Log.d("NcmcWidget", "onUpdate called with ${appWidgetIds.size} widgets")
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        Log.d("NcmcWidget", "onAppWidgetOptionsChanged called for widget $appWidgetId, options: $newOptions")
        updateWidget(context, appWidgetManager, appWidgetId)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        Log.d("NcmcWidget", "onDeleted called for ${appWidgetIds.size} widgets")
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            for (appWidgetId in appWidgetIds) {
                remove(PREF_PREFIX_KEY + appWidgetId)
                remove(PREF_BG_PREFIX_KEY + appWidgetId)
            }
            apply()
        }
    }

    companion object {
        private const val PREFS_NAME = "com.w0qs1.ncmcreader.widget.NcmcCardWidgetProvider"
        private const val PREF_PREFIX_KEY = "card_pan_"
        private const val PREF_BG_PREFIX_KEY = "bg_color_"

        fun saveWidgetPrefs(context: Context, appWidgetId: Int, pan: String, backgroundColor: Int) {
            Log.d("NcmcWidget", "saveWidgetPrefs: widgetId=$appWidgetId, pan=$pan, bgColor=$backgroundColor")
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().apply {
                putString(PREF_PREFIX_KEY + appWidgetId, pan)
                putInt(PREF_BG_PREFIX_KEY + appWidgetId, backgroundColor)
                apply()
            }
        }

        fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            try {
                Log.d("NcmcWidget", "updateWidget called for appWidgetId: $appWidgetId")
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val pan = prefs.getString(PREF_PREFIX_KEY + appWidgetId, null)
                val bgColor = prefs.getInt(PREF_BG_PREFIX_KEY + appWidgetId, Color.parseColor("#2D3142"))
                Log.d("NcmcWidget", "Loaded prefs for widget $appWidgetId: pan=$pan, bgColor=$bgColor")

                val dbHelper = NcmcDatabaseHelper(context)
                val card = if (pan != null) {
                    dbHelper.getCardByPan(pan)
                } else {
                    dbHelper.getAllCards().firstOrNull()
                }
                Log.d("NcmcWidget", "Card loaded for widget $appWidgetId: pan=${card?.pan}, balance=${card?.currentBalance}, historySize=${card?.ticketHistory?.size}")

                val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
                val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 140)
                Log.d("NcmcWidget", "Widget options minWidth: $minWidth")

                val is2x4 = minWidth >= 240
                Log.d("NcmcWidget", "Is 2x4 mode: $is2x4")

                // Use single unified layout widget_ncmc_card for both 2x2 and 2x4 to prevent host inflation/binding failures
                val views = RemoteViews(context.packageName, R.layout.widget_ncmc_card)
                views.setInt(R.id.widget_root, "setBackgroundColor", bgColor)

                if (is2x4) {
                    views.setViewVisibility(R.id.recent_trips_layout, View.VISIBLE)
                } else {
                    views.setViewVisibility(R.id.recent_trips_layout, View.GONE)
                }

                if (card != null) {
                    val last4 = if (card.pan.length >= 4) card.pan.takeLast(4) else card.pan
                    views.setTextViewText(R.id.widget_card_title, card.cardTitle.ifEmpty { "RuPay NCMC Card" })
                    views.setTextViewText(R.id.widget_card_number, "•••• $last4")
                    views.setTextViewText(R.id.widget_card_balance, String.format(Locale.ROOT, "₹ %.2f", card.currentBalance))

                    if (is2x4) {
                        val opDbHelper = NcmcOperatorDatabaseHelper(context)
                        val recentTrips = card.ticketHistory.take(4) // Newest trips first (index 0 = newest)
                        val tripViewIds = intArrayOf(R.id.trip_1, R.id.trip_2, R.id.trip_3, R.id.trip_4)

                        for (i in tripViewIds.indices) {
                            if (i < recentTrips.size) {
                                val trip = recentTrips[i]
                                val resolved = opDbHelper.resolveStation(trip.acquirerId, trip.operatorId, trip.terminalId)
                                    ?: opDbHelper.resolveStationByName(trip.stationOrLocation)

                                val stationName = resolved?.stationName?.takeIf { it.isNotBlank() }
                                    ?: trip.stationOrLocation.takeIf { it.isNotBlank() }
                                    ?: trip.ticketType

                                val operatorName = resolved?.operatorName ?: "Transit"

                                views.setTextViewText(tripViewIds[i], "$stationName | $operatorName")
                                views.setViewVisibility(tripViewIds[i], View.VISIBLE)
                            } else {
                                views.setTextViewText(tripViewIds[i], "-- | --")
                                views.setViewVisibility(tripViewIds[i], View.VISIBLE)
                            }
                        }
                    }
                } else {
                    views.setTextViewText(R.id.widget_card_title, "NCMC Reader")
                    views.setTextViewText(R.id.widget_card_number, "No Card Selected")
                    views.setTextViewText(R.id.widget_card_balance, "Tap to configure")
                    views.setViewVisibility(R.id.recent_trips_layout, View.GONE)
                }

                val intent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    if (pan != null) {
                        putExtra("OPEN_CARD_PAN", pan)
                    }
                }
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    appWidgetId,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

                appWidgetManager.updateAppWidget(appWidgetId, views)
                Log.d("NcmcWidget", "Successfully updated widget $appWidgetId")
            } catch (e: Exception) {
                Log.e("NcmcWidget", "Error updating widget $appWidgetId: ${e.message}", e)
            }
        }

        fun updateAllWidgets(context: Context) {
            Log.d("NcmcWidget", "updateAllWidgets called")
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val componentName = ComponentName(context, NcmcCardWidgetProvider::class.java)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(componentName)
            for (appWidgetId in appWidgetIds) {
                updateWidget(context, appWidgetManager, appWidgetId)
            }
        }
    }
}
