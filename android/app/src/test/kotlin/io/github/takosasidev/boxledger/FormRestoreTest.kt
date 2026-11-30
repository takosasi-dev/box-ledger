package io.github.takosasidev.boxledger

import android.app.Application
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import io.github.takosasidev.boxledger.core.model.AppSettings
import io.github.takosasidev.boxledger.core.model.Game
import io.github.takosasidev.boxledger.core.model.Library
import io.github.takosasidev.boxledger.core.model.Player
import io.github.takosasidev.boxledger.data.LedgerRepository
import io.github.takosasidev.boxledger.ui.LedgerViewModel
import io.github.takosasidev.boxledger.ui.game.GameEditScreen
import io.github.takosasidev.boxledger.ui.play.PlayEditScreen
import io.github.takosasidev.boxledger.ui.theme.BoxLedgerTheme
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * 画面を回す(Activity が作り直される)と、入力の途中のフォームが残るか。
 * StateRestorationTester で、保存 → 作り直し → 復元を行う。保存できない型を入れると、ここで例外になる。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-420dpi")
class FormRestoreTest {

    @get:Rule(order = 0)
    val registerActivity = object : TestWatcher() {
        override fun starting(description: Description?) {
            val app = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(app.packageManager)
                .addActivityIfNotPresent(ComponentName(app.packageName, ComponentActivity::class.java.name))
        }
    }

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val library = Library(
        players = listOf(Player("p1", "たかし", 0xFF3F51B5.toInt(), isSelf = true), Player("p2", "さくら", 0xFFB3325B.toInt())),
        games = listOf(Game(uuid = "g1", title = "港町の交易王")),
    )

    private fun vm() = LedgerViewModel(LedgerRepository.get(ApplicationProvider.getApplicationContext<Application>()))

    @Test
    fun ゲームの登録は回しても残る() {
        val vm = vm()
        val tester = StateRestorationTester(compose)
        tester.setContent { BoxLedgerTheme(AppSettings()) { GameEditScreen(vm, library, "", "4900000000012", "", false, {}, {}) } }
        compose.onNodeWithText("タイトル", substring = true).performTextInput("霧の港の灯台守")

        tester.emulateSavedInstanceStateRestore()

        compose.onNodeWithText("霧の港の灯台守").assertExists()
    }

    @Test
    fun プレイの記録は回しても残る() {
        val vm = vm()
        val tester = StateRestorationTester(compose)
        tester.setContent { BoxLedgerTheme(AppSettings()) { PlayEditScreen(vm, library, "", "g1", {}, {}) } }
        // 最初は「自分」だけ。もう 1 人を足して、自分のスコアを打つ
        compose.onNodeWithText("さくら").performClick()
        compose.onAllNodesWithText("スコア")[0].performTextInput("42")

        tester.emulateSavedInstanceStateRestore()

        compose.onAllNodesWithText("スコア").assertCountEquals(2)
        compose.onNodeWithText("42").assertExists()
    }
}
