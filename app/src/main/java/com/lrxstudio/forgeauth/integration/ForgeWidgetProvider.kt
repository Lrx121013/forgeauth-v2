package com.lrxstudio.forgeauth.integration

import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/** Receiver 薄壳（Manifest 注册用；updatePeriodMillis 不设——周期刷新不可行，§8）。 */
class ForgeWidgetProvider : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ForgeWidget()
}
