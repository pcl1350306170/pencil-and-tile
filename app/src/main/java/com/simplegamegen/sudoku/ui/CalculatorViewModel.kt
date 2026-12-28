package com.simplegamegen.sudoku.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.simplegamegen.sudoku.calc.CalcState

/** Holds the calculator's keypad state while its screen is open. */
class CalculatorViewModel : ViewModel() {
    var state by mutableStateOf(CalcState())
        private set

    fun update(next: CalcState) { state = next }
}
