@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)

package io.github.takosasidev.boxledger.ui.play

import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.saveable.rememberSaveable
import io.github.takosasidev.boxledger.core.model.Game
import io.github.takosasidev.boxledger.ui.components.GameChoiceRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.Surface
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import io.github.takosasidev.boxledger.ui.components.GameThumb
import io.github.takosasidev.boxledger.ui.components.GroupItem
import io.github.takosasidev.boxledger.ui.components.LeadingIcon
import io.github.takosasidev.boxledger.ui.components.PlayerAvatar
import io.github.takosasidev.boxledger.ui.theme.LocalStatusColors
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.takosasidev.boxledger.core.calc.Format
import io.github.takosasidev.boxledger.core.calc.Ranking
import io.github.takosasidev.boxledger.core.model.GameStatus
import io.github.takosasidev.boxledger.core.model.Library
import io.github.takosasidev.boxledger.core.model.PlayResult
import io.github.takosasidev.boxledger.core.model.PlaySession
import io.github.takosasidev.boxledger.core.model.Player
import io.github.takosasidev.boxledger.core.model.WinCondition
import io.github.takosasidev.boxledger.data.LedgerRepository
import io.github.takosasidev.boxledger.ui.LedgerViewModel
import io.github.takosasidev.boxledger.ui.components.Confetti
import io.github.takosasidev.boxledger.ui.components.ConfirmDialog
import io.github.takosasidev.boxledger.ui.components.DateField
import io.github.takosasidev.boxledger.ui.components.EmptyState
import io.github.takosasidev.boxledger.ui.components.SectionHeader
import io.github.takosasidev.boxledger.ui.components.SubScreen
import io.github.takosasidev.boxledger.ui.game.sessionSummary
import io.github.takosasidev.boxledger.ui.theme.ColorChoices
import kotlinx.coroutines.launch
import java.time.LocalDate

/** プレイ記録のタイムライン(新しい順)。月ごとの見出しで区切る。 */
@Composable
fun PlaysScreen(library: Library, onNew: () -> Unit, onOpen: (String) -> Unit) {
    val sessions = remember(library) { library.playSessions.sortedByDescending { it.playedAt } }
    val byMonth = remember(sessions) { sessions.groupBy { YearMonth.from(it.playedAt) }.toList() }
    val thisYear = LocalDate.now().year
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("プレイ記録") },
                subtitle = { if (sessions.isNotEmpty()) Text("全 ${sessions.size} 回 ・ ${thisYear} 年は ${sessions.count { it.playedAt.year == thisYear }} 回") },
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            // material3 1.5.0-alpha12 の ExtendedFAB は text を読み上げから外すので、名前は icon に持たせる
            ExtendedFloatingActionButton(onClick = onNew, icon = { Icon(Icons.Filled.Add, contentDescription = "プレイを記録") }, text = { Text("プレイを記録") })
        },
    ) { padding ->
        if (sessions.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.EmojiEvents,
                title = "まだプレイの記録がありません",
                body = "遊んだら、右下の ＋ から日付・参加した人・スコアと勝者を書き留めます。",
                modifier = Modifier.padding(padding),
                actionLabel = "プレイを記録",
                onAction = onNew,
            )
        } else {
            LazyColumn(
                Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                byMonth.forEach { (month, list) ->
                    item(key = "m-$month") { SectionHeader("${month.year} 年 ${month.monthValue} 月 ・ ${list.size} 回", Modifier.padding(top = 4.dp)) }
                    itemsIndexed(list, key = { _, s -> s.uuid }) { index, s ->
                        GroupItem(index, list.size, onClick = { onOpen(s.uuid) }) { SessionRow(library, s) }
                    }
                }
            }
        }
    }
}

/** タイムラインの 1 行。左に日付の札、右にゲームと結果。勝った人は文字で書く(色だけに頼らない)。 */
@Composable
private fun SessionRow(library: Library, s: PlaySession) {
    Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.secondaryContainer),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("${s.playedAt.dayOfMonth}", style = MaterialTheme.typography.titleLargeEmphasized, color = MaterialTheme.colorScheme.onSecondaryContainer)
            Text(
                s.playedAt.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.JAPANESE),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        Column(Modifier.weight(1f).padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(library.game(s.gameUuid)?.title ?: "?", style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sessionSummary(library, s), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** 入力の途中の 1 人分。スコアと順位は、打っている途中の文字のまま持つ。画面を回しても残すため Serializable にする。 */
private data class Entry(val playerUuid: String, val score: String = "", val isWinner: Boolean = false, val rank: String = "") : java.io.Serializable

private fun PlayResult.toEntry() = Entry(playerUuid, score?.let(Format::number).orEmpty(), isWinner, rank?.toString().orEmpty())

private fun Entry.toResult() = PlayResult(playerUuid, score.toDoubleOrNull()?.takeIf { it.isFinite() }, isWinner, rank.toIntOrNull()?.takeIf { it >= 1 })

/**
 * プレイ記録の入力(FR-05)。スコアを打つと、ゲームの決め方(高い方 / 低い方が勝ち)に合わせて順位と勝者を埋める。
 * 埋めた後に手で直せる(次にスコアを打つまで保つ)。
 */
@Composable
fun PlayEditScreen(vm: LedgerViewModel, library: Library, uuid: String, initialGameUuid: String, onDone: () -> Unit, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val original = remember(uuid) { library.playSessions.firstOrNull { it.uuid == uuid } }

    /** そのゲームの前回のプレイ。使った拡張と参加した人の初期値にする(少ないタップで記録するため)。 */
    fun previous(gameUuid: String?): PlaySession? = library.playSessions.filter { it.gameUuid == gameUuid }.maxByOrNull { it.playedAt }

    // 入力の途中の値は rememberSaveable で持ち、画面を回しても消さない
    var gameUuid by rememberSaveable { mutableStateOf(original?.gameUuid ?: initialGameUuid.ifEmpty { null }) }
    var playedAt by rememberSaveable { mutableStateOf(original?.playedAt ?: LocalDate.now()) }
    var duration by rememberSaveable { mutableStateOf(original?.durationMinutes?.toString().orEmpty()) }
    var memo by rememberSaveable { mutableStateOf(original?.memo.orEmpty()) }
    var expansions by rememberSaveable { mutableStateOf((original ?: previous(gameUuid))?.expansionUuids.orEmpty().toSet()) }
    var entries by rememberSaveable {
        mutableStateOf(
            original?.results?.map { it.toEntry() }
                ?: previous(gameUuid)?.results?.map { Entry(it.playerUuid) }
                ?: library.players.filter { it.isSelf }.map { Entry(it.uuid) },
        )
    }
    var newPlayer by rememberSaveable { mutableStateOf("") }
    var showGames by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    // 紙吹雪の途中で回したら、もう一度流して閉じる(保存は済んでいるので、残ると 2 度目の保存ができてしまう)
    var celebrating by rememberSaveable { mutableStateOf(false) }

    val game = library.game(gameUuid)
    val condition = game?.winCondition ?: WinCondition.MANUAL
    // 文字を打つたびに全部のゲームをなめ直さないように、ゲームとデータが変わったときだけ数え直す
    val gameExpansions = remember(library, gameUuid) {
        library.games.filter { it.parentUuid != null && it.parentUuid == gameUuid && it.status == GameStatus.OWNED }
    }
    // 保存中は「保存」を受けない(素早く 2 回押すと、同じプレイが 2 件できていた)。
    // ボタンを押せなくするだけでは、描き直しの前に来た 2 回目を止められないので、save の中でも見る
    var saving by remember { mutableStateOf(false) }
    val canSave = game != null && entries.isNotEmpty() && !celebrating && !saving

    /**
     * 順位と勝者を埋め直す。[scoreEdited] は、スコアの欄を打ったとき(スコアを全部消したら、自動で入った順位と勝者も空に戻す)。
     * 参加する人を足し引きしただけのときは、スコアが 1 つも無ければ手で入れた勝者を変えない。
     */
    fun refill(list: List<Entry>, by: WinCondition = condition, scoreEdited: Boolean = false): List<Entry> {
        if (by == WinCondition.MANUAL) return list
        val results = list.map { it.toResult() }
        val filled = if (scoreEdited) Ranking.afterScoreEdit(results, by) else Ranking.autoFill(results, by)
        return list.zip(filled) { e, r -> e.copy(isWinner = r.isWinner, rank = r.rank?.toString().orEmpty()) }
    }

    fun update(playerUuid: String, change: (Entry) -> Entry) {
        entries = entries.map { if (it.playerUuid == playerUuid) change(it) else it }
    }

    val save: () -> Unit = {
        val g = game
        if (g != null && !saving) {
            saving = true
            val session = (original ?: PlaySession(LedgerRepository.newUuid(), g.uuid, playedAt)).copy(
                gameUuid = g.uuid,
                playedAt = playedAt,
                durationMinutes = duration.toIntOrNull()?.takeIf { it >= 1 },
                memo = memo.trim().ifEmpty { null },
                expansionUuids = gameExpansions.map { it.uuid }.filter { it in expansions },
                results = entries.map { it.toResult() },
            )
            scope.launch {
                vm.repo.saveSession(session)
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                // 新しい記録で、勝者が決まっているときだけ紙吹雪を流す(設定で切れる)
                if (original == null && library.settings.celebrationEnabled && session.results.any { it.isWinner }) celebrating = true else onDone()
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        SubScreen(
            title = if (original == null) "プレイを記録" else "プレイ記録を編集",
            onBack = onBack,
            actions = {
                if (original != null) IconButton(onClick = { showDelete = true }) { Icon(Icons.Filled.Delete, contentDescription = "削除") }
                TextButton(enabled = canSave, onClick = save) { Text("保存") }
            },
        ) { padding ->
            Column(
                Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // どのゲームかを、箱の写真と大きな文字で見せる。押すと選び直せる
                    Surface(
                        onClick = { showGames = true },
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "ゲーム: ${game?.title ?: "選ぶ"}" },
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (game != null) GameThumb(game, Modifier.size(56.dp), reqPx = 160) else LeadingIcon(Icons.Filled.EmojiEvents)
                            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                                Text("ゲーム", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(game?.title ?: "選ぶ", style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    // 貸出中でも記録は止めない(もう手元に戻っていることもあるため)
                    if (game != null && library.openLending(game.uuid) != null) {
                        Text("このゲームは貸出中です(記録はこのまま保存できます)", color = LocalStatusColors.current.warn, style = MaterialTheme.typography.bodySmall)
                    }
                    DateField("日付", playedAt, { playedAt = it })
                    OutlinedTextField(
                        value = duration,
                        onValueChange = { duration = it.filter(Char::isDigit).take(4) },
                        label = { Text("プレイ時間(分・任意)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }

                if (gameExpansions.isNotEmpty()) {
                    SectionHeader("使った拡張")
                    FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        gameExpansions.forEach { ex ->
                            val on = ex.uuid in expansions
                            FilterChip(selected = on, onClick = { expansions = if (on) expansions - ex.uuid else expansions + ex.uuid }, label = { Text(ex.title) })
                        }
                    }
                }

                SectionHeader("参加した人")
                FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    library.players.forEach { p ->
                        val on = entries.any { it.playerUuid == p.uuid }
                        FilterChip(
                            selected = on,
                            onClick = { entries = refill(if (on) entries.filter { it.playerUuid != p.uuid } else entries + Entry(p.uuid)) },
                            label = { Text(p.name) },
                        )
                    }
                }
                // 未登録の人が参加していたら、その場で登録して加える
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newPlayer,
                        onValueChange = { newPlayer = it.take(50) },
                        label = { Text("新しい人の名前") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(enabled = newPlayer.isNotBlank(), onClick = onClick@{
                        // 2 度押しの 2 回目は、名前が空になってから来る(名前の無い人ができないように)
                        if (newPlayer.isBlank()) return@onClick
                        val created = Player(LedgerRepository.newUuid(), newPlayer.trim(), ColorChoices[library.players.size % ColorChoices.size].second.toArgb())
                        newPlayer = ""
                        scope.launch {
                            vm.repo.savePlayer(created)
                            entries = entries + Entry(created.uuid)
                        }
                    }) { Text("登録して加える") }
                }

                if (entries.isNotEmpty()) {
                    SectionHeader(
                        when (condition) {
                            WinCondition.HIGH_SCORE -> "スコア(高い方が勝ち。打つと順位と勝者が入ります)"
                            WinCondition.LOW_SCORE -> "スコア(低い方が勝ち。打つと順位と勝者が入ります)"
                            WinCondition.MANUAL -> "スコアと勝者(手で決めます)"
                        },
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                entries.forEachIndexed { index, e ->
                    val player = library.player(e.playerUuid)
                    val name = player?.name ?: "?"
                    // 1 人分を 1 枚にし、細い隙間で並べる(勝った人は「勝ち」の印と文字で示す)
                    GroupItem(index, entries.size, Modifier.padding(horizontal = 12.dp)) {
                    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (player != null) PlayerAvatar(player.name, player.colorArgb, size = 32.dp)
                        Text(name, Modifier.weight(1f), maxLines = 2, style = MaterialTheme.typography.titleSmallEmphasized)
                        OutlinedTextField(
                            value = e.score,
                            onValueChange = { text ->
                                // 数字・小数点・マイナスだけを受ける(「1e99」のような指数の書き方を通すと、バックアップに 100 桁の数が出る)
                                val typed = text.filter { it.isDigit() || it == '.' || it == '-' }.take(10)
                                entries = refill(entries.map { if (it.playerUuid == e.playerUuid) it.copy(score = typed) else it }, scoreEdited = true)
                            },
                            label = { Text("スコア") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = e.rank,
                            onValueChange = { text -> update(e.playerUuid) { it.copy(rank = text.filter(Char::isDigit).take(2)) } },
                            label = { Text("順位") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(0.7f),
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Checkbox(
                                checked = e.isWinner,
                                onCheckedChange = { on -> update(e.playerUuid) { it.copy(isWinner = on) } },
                                modifier = Modifier.semantics { contentDescription = "$name が勝ち" },
                            )
                            Text("勝ち", style = MaterialTheme.typography.labelSmall, color = if (e.isWinner) LocalStatusColors.current.good else Color.Unspecified)
                        }
                    }
                    }
                }
                }

                OutlinedTextField(
                    value = memo,
                    onValueChange = { memo = it },
                    label = { Text("メモ(任意)") },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
            }
        }
        if (celebrating) Confetti(onFinished = onDone)
    }

    if (showGames) {
        GamePickerDialog(
            library,
            onPick = { g ->
                gameUuid = g.uuid
                // 新しい記録なら、選んだゲームの前回のプレイに合わせ直す
                if (original == null) {
                    val before = previous(g.uuid)
                    expansions = before?.expansionUuids.orEmpty().toSet()
                    if (before != null && entries.all { it.score.isEmpty() }) entries = before.results.map { Entry(it.playerUuid) }
                }
                // 決め方の違うゲームに替えたら(高い方が勝ち → 低い方が勝ち など)、打ってあるスコアで順位を付け直す
                if (g.winCondition != condition) entries = refill(entries, g.winCondition)
                showGames = false
            },
            onDismiss = { showGames = false },
        )
    }

    if (showDelete && original != null) {
        ConfirmDialog(
            title = "このプレイ記録を削除しますか",
            text = "${original.playedAt} の記録と、参加した人の結果を削除します。元に戻せません。",
            confirmLabel = "削除する",
            danger = true,
            onConfirm = {
                showDelete = false
                vm.act { deleteSession(original.uuid) }
                onDone()
            },
            onDismiss = { showDelete = false },
        )
    }
}

/** プレイ記録のゲームを選ぶ。記録を付けるのは本体だけ(拡張は「使った拡張」で選ぶ)。所有中でアーカイブしていない物。 */
@Composable
internal fun GamePickerDialog(library: Library, onPick: (Game) -> Unit, onDismiss: () -> Unit) {
    var search by remember { mutableStateOf("") }
    val all = remember(library) {
        library.games.filter { !it.isExpansion && it.status == GameStatus.OWNED && !it.isArchived }.sortedBy { it.title }
    }
    val choices = all.filter { it.title.contains(search.trim(), ignoreCase = true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ゲームを選ぶ") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("検索") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.heightIn(max = 360.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    itemsIndexed(choices, key = { _, g -> g.uuid }) { index, g ->
                        val spec = listOfNotNull(Format.players(g.minPlayers, g.maxPlayers), Format.minutes(g.minPlayTimeMinutes, g.maxPlayTimeMinutes)).joinToString(" ・ ")
                        GameChoiceRow(g, index, choices.size, onClick = { onPick(g) }, supporting = spec)
                    }
                }
                if (choices.isEmpty()) {
                    Text(
                        "当てはまるゲームがありません。先にコレクションへ登録してください。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("閉じる") } },
    )
}
