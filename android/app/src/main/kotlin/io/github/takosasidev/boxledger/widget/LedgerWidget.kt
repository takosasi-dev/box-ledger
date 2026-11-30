package io.github.takosasidev.boxledger.widget

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProviders
import androidx.glance.color.DynamicThemeColorProviders
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import io.github.takosasidev.boxledger.MainActivity
import io.github.takosasidev.boxledger.core.calc.Reminders
import io.github.takosasidev.boxledger.core.calc.Suggestions
import io.github.takosasidev.boxledger.core.model.AppSettings
import io.github.takosasidev.boxledger.core.model.DarkModeMode
import io.github.takosasidev.boxledger.core.model.ThemeColorMode
import io.github.takosasidev.boxledger.data.LedgerRepository
import io.github.takosasidev.boxledger.ui.theme.appColorScheme
import java.time.LocalDate
import java.time.ZoneId
import androidx.glance.material3.ColorProviders as materialColorProviders

/** FR-18: ホーム画面のウィジェット。貸出中のゲームの返却予定と、しばらく遊んでいないゲームを並べ、タップでアプリを開く。 */
class LedgerWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LedgerWidget
}

/** 1 行分。right が赤(超過)かどうかを文字でも分かるように、文そのものに「超過」と書く。 */
private data class WidgetLine(val left: String, val right: String, val alert: Boolean = false)

private data class WidgetData(val lent: List<WidgetLine>, val lentMore: Int, val unplayed: List<WidgetLine>)

/** 並べる行の上限。3x2 の大きさに収まる数。 */
private const val MAX_LENT = 3
private const val MAX_UNPLAYED = 2

object LedgerWidget : GlanceAppWidget() {

    /** データが変わるたびに呼ぶ。30 分ごとの更新を待つと、貸し出してもすぐに映らない。 */
    suspend fun refresh(context: Context) {
        runCatching { updateAll(context) }
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        // provideContent は戻ってこないので、DB の読み取りは必ずその前に済ませ、失敗も握る。
        // ここで投げるとホーム画面に「読み込めません」が出る。
        val library = runCatching { LedgerRepository.get(context).libraryOnce() }.getOrNull()
        val data = library?.let { lib ->
            runCatching {
                val today = LocalDate.now()
                val open = Reminders.open(lib)
                WidgetData(
                    lent = open.take(MAX_LENT).map { l ->
                        val label = Reminders.label(l, today)
                        WidgetLine(lib.game(l.gameUuid)?.title.orEmpty(), label ?: "予定日なし", alert = label?.endsWith("超過") == true)
                    },
                    lentMore = (open.size - MAX_LENT).coerceAtLeast(0),
                    unplayed = Suggestions.unplayed(lib, today, lib.settings.unplayedSuggestionThresholdDays, ZoneId.systemDefault())
                        .take(MAX_UNPLAYED).map { WidgetLine(it.game.title, "${it.days} 日") },
                )
            }.getOrNull()
        }
        val colors = widgetColors(context, library?.settings ?: AppSettings())

        provideContent { GlanceTheme(colors) { Body(data) } }
    }
}

/**
 * アプリと同じ配色(設定の色の選び方と、ライト / ダーク)。
 * 壁紙の色でシステムの昼夜に合わせる既定の設定では、壁紙を変えてもすぐ追う Glance の動的な色を使う。
 */
private fun widgetColors(context: Context, s: AppSettings): ColorProviders {
    val dynamic = s.themeColorMode == ThemeColorMode.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    return when (s.darkModeMode) {
        DarkModeMode.SYSTEM -> if (dynamic) {
            DynamicThemeColorProviders
        } else {
            materialColorProviders(light = appColorScheme(context, s, false), dark = appColorScheme(context, s, true))
        }
        DarkModeMode.LIGHT -> materialColorProviders(appColorScheme(context, s, false))
        DarkModeMode.DARK -> materialColorProviders(appColorScheme(context, s, true))
    }
}

/** 角の丸みはホーム画面のほかのウィジェットにそろえる(端末の値。Android 12 より前は角を丸められない)。 */
private fun GlanceModifier.widgetCorner(): GlanceModifier =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) cornerRadius(android.R.dimen.system_app_widget_background_radius) else this

@Composable
private fun Body(data: WidgetData?) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(GlanceTheme.colors.widgetBackground)
            .widgetCorner()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        if (data == null) {
            Title("BoxLedger")
            Note("タップしてアプリを開きます")
        } else {
            Title("貸出中")
            if (data.lent.isEmpty()) Note("貸しているゲームはありません")
            data.lent.forEach { Line(it) }
            if (data.lentMore > 0) Note("ほか ${data.lentMore} 件")
            if (data.unplayed.isNotEmpty()) {
                Spacer(GlanceModifier.height(8.dp))
                Title("そろそろ遊びませんか")
                data.unplayed.forEach { Line(it) }
            }
        }
    }
}

/** まとまりの見出し。アプリの見出し(SectionHeader)と同じく primary の色。 */
@Composable
private fun Title(text: String) {
    Text(
        text = text,
        maxLines = 1,
        style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold),
        modifier = GlanceModifier.padding(bottom = 2.dp),
    )
}

/** 補足の 1 行(空のとき・ほか何件)。 */
@Composable
private fun Note(text: String) {
    Text(
        text = text,
        maxLines = 1,
        style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 13.sp),
        modifier = GlanceModifier.padding(top = 2.dp),
    )
}

@Composable
private fun Line(line: WidgetLine) {
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(top = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = line.left,
            maxLines = 1,
            style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 14.sp),
            modifier = GlanceModifier.defaultWeight().padding(end = 8.dp),
        )
        Text(
            text = line.right,
            maxLines = 1,
            style = TextStyle(
                color = if (line.alert) GlanceTheme.colors.error else GlanceTheme.colors.onSurfaceVariant,
                fontSize = 13.sp,
                fontWeight = if (line.alert) FontWeight.Bold else FontWeight.Medium,
            ),
        )
    }
}
