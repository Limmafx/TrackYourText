package com.example

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.ui.AppContainer
import com.example.ui.StudioPromptApp
import com.example.ui.screens.PrompterKeyEvent
import kotlinx.coroutines.flow.MutableSharedFlow

class MainActivity : ComponentActivity() {

    private lateinit var appContainer: AppContainer
    private val prompterKeyEvents = MutableSharedFlow<PrompterKeyEvent>(extraBufferCapacity = 16)

    @Volatile
    private var isPrompterActive: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        appContainer = AppContainer.getInstance(applicationContext)

        setContent {
            StudioPromptApp(
                container = appContainer,
                keyEvents = prompterKeyEvents,
                onPrompterActiveChanged = { active -> isPrompterActive = active }
            )
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (isPrompterActive && event != null) {
            val mapped: PrompterKeyEvent? = when (keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> PrompterKeyEvent.VOLUME_UP
                KeyEvent.KEYCODE_VOLUME_DOWN -> PrompterKeyEvent.VOLUME_DOWN
                KeyEvent.KEYCODE_SPACE -> PrompterKeyEvent.SPACE
                KeyEvent.KEYCODE_ESCAPE -> PrompterKeyEvent.ESCAPE
                KeyEvent.KEYCODE_DPAD_UP -> if (event.isCtrlPressed) PrompterKeyEvent.SPEED_UP else PrompterKeyEvent.ARROW_UP
                KeyEvent.KEYCODE_DPAD_DOWN -> if (event.isCtrlPressed) PrompterKeyEvent.SPEED_DOWN else PrompterKeyEvent.ARROW_DOWN
                else -> null
            }
            if (mapped != null) {
                prompterKeyEvents.tryEmit(mapped)
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }
}
