package com.syes.mcal3

import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.syes.mcal3.domain.calc.CalcKey
import com.syes.mcal3.domain.calc.Symbols
import com.syes.mcal3.ui.McalApp
import com.syes.mcal3.ui.Screen
import com.syes.mcal3.ui.calculator.CalculatorIntent
import com.syes.mcal3.ui.calculator.CalculatorViewModel

class MainActivity : ComponentActivity() {

    private val vm: CalculatorViewModel by viewModels { CalculatorViewModel.factory(appContainer) }

    /** Hardware keys type into the calculator only while it is on screen (not in Tools' text fields). */
    private var calculatorVisible = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { McalApp(vm, onScreenChange = { calculatorVisible = it == Screen.Calculator }) }
        keepSplashUntilLoaded()
    }

    /** Holds the first frame (the system splash stays up) until saved settings are read: no theme flash. */
    private fun keepSplashUntilLoaded() {
        val content = findViewById<View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (!vm.state.value.loaded) return false
                    content.viewTreeObserver.removeOnPreDrawListener(this)
                    return true
                }
            },
        )
    }

    /** Hardware keyboard support (Chromebooks, tablets with keyboards, desktop mode). */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (calculatorVisible && event.action == KeyEvent.ACTION_DOWN) {
            val key = keyFor(event)
            if (key != null) {
                vm.onIntent(CalculatorIntent.Press(key))
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun keyFor(event: KeyEvent): CalcKey? {
        when (event.keyCode) {
            KeyEvent.KEYCODE_DEL -> return CalcKey.Backspace
            KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_CLEAR -> return CalcKey.Clear
            KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_EQUALS, KeyEvent.KEYCODE_NUMPAD_EQUALS ->
                if (!event.isShiftPressed) return CalcKey.Equals
        }
        if (event.isCtrlPressed || event.isAltPressed || event.isMetaPressed) return null
        return when (val c = event.unicodeChar.toChar()) {
            in '0'..'9' -> CalcKey.Digit(c)
            '.', ',' -> CalcKey.Decimal
            '+' -> CalcKey.Operator(Symbols.PLUS)
            '-' -> CalcKey.Operator(Symbols.MINUS)
            '*', 'x', 'X' -> CalcKey.Operator(Symbols.TIMES)
            '/' -> CalcKey.Operator(Symbols.DIVIDE)
            '^' -> CalcKey.Operator(Symbols.POWER)
            '%' -> CalcKey.Percent
            '!' -> CalcKey.Factorial
            '(', ')' -> CalcKey.Parentheses
            '=' -> CalcKey.Equals
            else -> null
        }
    }
}
