package app.samvedna

import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import app.samvedna.ui.App
import app.samvedna.ui.SamvednaTheme

class MainActivity : AppCompatActivity() {
    private var onAnswerKey: ((Long) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val light = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(light, light)
        setContent {
            SamvednaTheme {
                App(onAnswerKey = { onAnswerKey = it })
            }
        }
    }

    /** During a test, a press on wired earphones or a camera remote is an answer. A key that is held counts once. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val answer = onAnswerKey
        if (answer == null || event.keyCode !in ANSWER_KEYS) return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) answer(event.eventTime)
        return true
    }

    private companion object {
        val ANSWER_KEYS = setOf(
            KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_HEADSETHOOK,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_CAMERA, KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_DPAD_CENTER,
        )
    }
}
