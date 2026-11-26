package com.toolbox.utilities.tools.calc

import com.toolbox.utilities.util.rememberHaptic
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toolbox.utilities.ui.components.GreenHeader
import com.toolbox.utilities.ui.theme.Gold
import kotlin.math.pow
import kotlin.math.sqrt

/** Recursive-descent expression evaluator: + - × ÷ ^ % √ ( ) */
object Calc {
    private class Parser(private val s: String) {
        var i = 0
        fun peek() = if (i < s.length) s[i] else '\u0000'
        fun number(): Double {
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            return s.substring(start, i).toDoubleOrNull() ?: throw IllegalArgumentException("Bad number")
        }
        fun factor(): Double {
            var r = when {
                peek() == '(' -> { i++; val v = expression(); if (peek() != ')') throw IllegalArgumentException("Missing )"); i++; v }
                peek() == '-' -> { i++; -factor() }
                peek() == '√' -> { i++; sqrt(factor()) }
                else -> number()
            }
            while (peek() == '%') { i++; r /= 100 }
            if (peek() == '^') { i++; r = r.pow(factor()) }
            return r
        }
        fun term(): Double {
            var r = factor()
            while (peek() == '*' || peek() == '/') {
                val op = s[i++]; val f = factor()
                r = if (op == '*') r * f else { if (f == 0.0) throw ArithmeticException("Division by zero"); r / f }
            }
            return r
        }
        fun expression(): Double {
            var r = term()
            while (peek() == '+' || peek() == '-') { val op = s[i++]; val t = term(); r = if (op == '+') r + t else r - t }
            return r
        }
    }

    fun eval(expr: String): Double {
        val s = expr.replace("×", "*").replace("÷", "/").replace("−", "-").replace(" ", "")
        if (s.isEmpty()) return 0.0
        val p = Parser(s)
        val v = p.expression()
        if (p.i != s.length) throw IllegalArgumentException("Unexpected '${s[p.i]}'")
        return v
    }

    fun format(d: Double): String = if (d.isNaN() || d.isInfinite()) "Error" else if (d == d.toLong().toDouble() && kotlin.math.abs(d) < 1e15) d.toLong().toString() else String.format("%.10g", d).trimEnd('0').trimEnd('.').replace(Regex("e\\+?0*"), "e")
}

@Composable
fun CalculatorScreen(onBack: () -> Unit) {
    var expr by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("0") }
    var justEvaluated by remember { mutableStateOf(false) }
    val history = remember { mutableStateListOf<String>() }
    val haptic = rememberHaptic()

    fun press(k: String) {
        haptic(HapticFeedbackType.TextHandleMove)
        when (k) {
            "C" -> { expr = ""; result = "0" }
            "⌫" -> expr = expr.dropLast(1)
            "=" -> runCatching { Calc.eval(expr) }.onSuccess { history.add(0, "$expr = ${Calc.format(it)}"); result = Calc.format(it); expr = result; justEvaluated = true }.onFailure { result = "Error" }
            else -> { if (justEvaluated && k.first().isDigit()) expr = ""; justEvaluated = false; expr += k }
        }
        if (k != "=") result = runCatching { Calc.format(Calc.eval(expr)) }.getOrDefault(if (expr.isEmpty()) "0" else result)
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        GreenHeader(title = "Calculator", onBack = onBack) {
            Column(Modifier.fillMaxWidth().padding(top = 8.dp).animateContentSize(), horizontalAlignment = Alignment.End) {
                if (history.isNotEmpty()) Text(history.first(), color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall)
                Text(expr.ifEmpty { "0" }, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.End, maxLines = 2)
                Text(result, color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, maxLines = 1)
            }
        }
        val keys = listOf(
            listOf("C", "(", ")", "÷"), listOf("7", "8", "9", "×"), listOf("4", "5", "6", "−"),
            listOf("1", "2", "3", "+"), listOf("√", "0", ".", "="), listOf("%", "^", "⌫"),
        )
        Column(Modifier.weight(1f).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            keys.forEach { row ->
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { k ->
                        val isOp = k in listOf("÷", "×", "−", "+", "^", "%", "√")
                        val colors = when {
                            k == "=" -> ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color(0xFF3B2A00))
                            k == "C" || k == "⌫" -> ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.error)
                            isOp -> ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.primary)
                            else -> ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface)
                        }
                        Button(onClick = { press(k) }, Modifier.weight(if (row.size == 3 && k == "⌫") 2f else 1f).fillMaxHeight(), shape = RoundedCornerShape(18.dp), colors = colors, elevation = ButtonDefaults.buttonElevation(1.dp)) {
                            Text(k, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
