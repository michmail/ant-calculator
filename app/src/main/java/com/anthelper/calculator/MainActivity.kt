package com.anthelper.calculator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

// ============ ЦВЕТА (как на сайте) ============
val Panel = Color(0xFF16150E)
val Panel2 = Color(0xFF1C1A10)
val Panel3 = Color(0xFF24221A)
val Amber = Color(0xFFC6A259)
val AmberLo = Color(0xFFA8853E)
val Ink = Color(0xFFECE5D3)
val Ink2 = Color(0xFFA39C86)
val Line = Color(0xFF2C2818)
val LineStrong = Color(0xFF3A3520)
val Leaf = Color(0xFF4AA023)
val Rust = Color(0xFFD9822B)
val Muted = Color(0xFF6F6A58)

// ============ ДАННЫЕ КАЛЬКУЛЯТОРА ============
val tierPower = mapOf(1 to 4, 2 to 6, 3 to 8, 4 to 12, 5 to 15, 6 to 20, 7 to 25, 8 to 33, 9 to 45, 10 to 60, 11 to 80, 12 to 100, 13 to 125)
val tierMM = mapOf(1 to 5, 2 to 10, 3 to 15, 4 to 22, 5 to 30, 6 to 40, 7 to 55, 8 to 70, 9 to 85, 10 to 110, 11 to 125, 12 to 150, 13 to 160)

fun eff(t: Int): Double = tierMM[t]!!.toDouble() / tierPower[t]!!
fun effSymbol(t: Int): String { val e = eff(t); return if (e >= 2.1) "★" else if (e >= 2.0) "✓" else if (e >= 1.8) "!" else "×" }
fun effColor(t: Int): Color { val e = eff(t); return if (e >= 2.1) Amber else if (e >= 2.0) Leaf else if (e >= 1.8) Rust else Muted }
fun clean(v: Double): String { val s = String.format("%.2f", v); return s.trimEnd('0').trimEnd('.') }
fun fmt(v: Double): String = if (v >= 1000000) clean(v / 1000000) + "M" else if (v >= 1000) clean(v / 1000) + "K" else clean(v)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AppRoot() }
    }
}

@Composable
fun AppRoot() {
    var tab by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxSize().background(Panel)) {
        Box(Modifier.weight(1f)) {
            if (tab == 0) CalculatorScreen() else TrapScreen()
        }
        BottomBar(tab) { tab = it }
    }
}

@Composable
fun BottomBar(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Panel2).border(1.dp, Line).padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TabBtn("Калькулятор", selected == 0, Modifier.weight(1f)) { onSelect(0) }
        TabBtn("Ловушка", selected == 1, Modifier.weight(1f)) { onSelect(1) }
    }
}

@Composable
fun TabBtn(label: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier.height(46.dp)
            .background(if (active) Amber else Panel3, RoundedCornerShape(12.dp))
            .border(2.dp, if (active) AmberLo else LineStrong, RoundedCornerShape(12.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (active) Panel else Ink2, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

// ============================================================
// ЭКРАН 1: КАЛЬКУЛЯТОР
// ============================================================
@Composable
fun CalculatorScreen() {
    var tier by remember { mutableStateOf(1) }
    var mode by remember { mutableStateOf("time") }
    var troopType by remember { mutableStateOf("Боец") }
    var food by remember { mutableStateOf("100") }
    var leaves by remember { mutableStateOf("50") }
    var water by remember { mutableStateOf("30") }
    var mush by remember { mutableStateOf("20") }
    var buildTime by remember { mutableStateOf("30") }
    var hours by remember { mutableStateOf("24") }
    var powerBuff by remember { mutableStateOf("15000000") }

    val f = food.toDoubleOrNull() ?: 0.0
    val l = leaves.toDoubleOrNull() ?: 0.0
    val w = water.toDoubleOrNull() ?: 0.0
    val m = mush.toDoubleOrNull() ?: 0.0
    val bt = buildTime.toDoubleOrNull() ?: 0.0
    val ppu = tierPower[tier]!!.toDouble()

    val units: Double = if (mode == "time") {
        val sec = (hours.toDoubleOrNull() ?: 0.0) * 3600
        if (bt > 0) floor(sec / bt) else 0.0
    } else {
        val p = powerBuff.toDoubleOrNull() ?: 0.0
        if (p > 0 && ppu > 0) ceil(p / ppu) else 0.0
    }
    val totalSeconds = bt * units
    val totalHours = totalSeconds / 3600
    val totalDays = totalHours / 24
    val totalPower = units * ppu

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
        Text("Калькулятор войск", color = Amber, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))

        CardBox("Параметры") {
            Label("Тип войск")
            Dropdown(listOf("Боец", "Стрелок", "Разведчик", "Носильщик"), troopType) { troopType = it }
            Spacer(Modifier.height(10.dp))

            Label("Режим расчёта")
            Row {
                ModeBtn("time", "По времени", mode == "time") { mode = "time" }
                Spacer(Modifier.width(8.dp))
                ModeBtn("buff", "По бафу", mode == "buff") { mode = "buff" }
            }
            Spacer(Modifier.height(10.dp))

            if (mode == "time") { Label("Ускорения (часов)"); Input(hours) { hours = it } }
            else { Label("Баф мощи"); Input(powerBuff) { powerBuff = it } }
            Spacer(Modifier.height(10.dp))

            Label("Уровень (Тир)")
            for (row in 0..2) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (col in 0..4) {
                        val t = row * 5 + col + 1
                        if (t <= 13) TierBtn(t, tier == t) { tier = t } else Spacer(Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            Spacer(Modifier.height(4.dp))

            Label("Время строительства (сек/юнит)"); Input(buildTime) { buildTime = it }
            Spacer(Modifier.height(10.dp))

            Label("Стоимость одного юнита")
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) { Label("Пища"); Input(food) { food = it } }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) { Label("Листья"); Input(leaves) { leaves = it } }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) { Label("Вода"); Input(water) { water = it } }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) { Label("Грибы"); Input(mush) { mush = it } }
            }
        }

        CardBox("Результат") {
            Text(if (mode == "time") "По времени: ${hours}ч" else "По бафу: ${fmt(powerBuff.toDoubleOrNull() ?: 0.0)}", color = Amber, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                Stat("Юнитов", fmt(units), Modifier.weight(1f)); Spacer(Modifier.width(8.dp)); Stat("Мощь", fmt(totalPower), Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                Stat("Часов", clean(totalHours), Modifier.weight(1f)); Spacer(Modifier.width(8.dp)); Stat("Дней", clean(totalDays), Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            ResRow("Пища", fmt(f * units), Rust)
            ResRow("Листья", fmt(l * units), Leaf)
            ResRow("Вода", fmt(w * units), Color(0xFF2F86C4))
            ResRow("Грибы", fmt(m * units), Color(0xFFA0522D))
            Divider(color = Line, modifier = Modifier.padding(vertical = 6.dp))
            ResRow("Мощь за юнит", clean(ppu), Color(0xFFE0A000))
            ResRow("Эффективность", clean(eff(tier)), Amber)
        }
    }
}

// ============================================================
// ЭКРАН 2: МУРАВЬИ В ЛОВУШКЕ
// ============================================================
data class TrapCell(val row: Int, val col: Int, val type: String, val opened: Boolean)

data class SchemeLine(val type: String, val index: Int)
data class Scheme(val id: Int, val name: String, val lines: List<SchemeLine>, val keyCells: List<Pair<Int, Int>>)

val WINNING_SCHEMES = listOf(
    Scheme(1, "Крест с диагоналями",
        listOf(SchemeLine("horizontal", 0), SchemeLine("horizontal", 4), SchemeLine("vertical", 0), SchemeLine("vertical", 4), SchemeLine("diagonal", 1)),
        listOf(0 to 0, 0 to 4, 4 to 0, 4 to 4, 2 to 2)),
    Scheme(2, "Угловой крест",
        listOf(SchemeLine("horizontal", 2), SchemeLine("vertical", 2), SchemeLine("diagonal", 1), SchemeLine("diagonal", 2), SchemeLine("horizontal", 1)),
        listOf(2 to 2, 0 to 0, 4 to 4, 0 to 4, 4 to 0)),
    Scheme(3, "Буква X с обрамлением",
        listOf(SchemeLine("diagonal", 1), SchemeLine("diagonal", 2), SchemeLine("horizontal", 0), SchemeLine("horizontal", 4), SchemeLine("vertical", 2)),
        listOf(2 to 2, 0 to 0, 4 to 4, 0 to 4, 4 to 0)),
    Scheme(4, "Звезда",
        listOf(SchemeLine("horizontal", 2), SchemeLine("vertical", 2), SchemeLine("diagonal", 1), SchemeLine("diagonal", 2), SchemeLine("horizontal", 1)),
        listOf(2 to 2, 1 to 1, 3 to 3, 1 to 3, 3 to 1)),
    Scheme(5, "Квадрат с диагоналями",
        listOf(SchemeLine("horizontal", 0), SchemeLine("horizontal", 4), SchemeLine("vertical", 0), SchemeLine("vertical", 4), SchemeLine("diagonal", 1)),
        listOf(0 to 0, 0 to 4, 4 to 0, 4 to 4, 2 to 2)),
    Scheme(6, "Треугольные паттерны",
        listOf(SchemeLine("horizontal", 0), SchemeLine("horizontal", 2), SchemeLine("horizontal", 4), SchemeLine("diagonal", 1), SchemeLine("diagonal", 2)),
        listOf(0 to 0, 0 to 4, 4 to 0, 4 to 4, 2 to 2)),
    Scheme(7, "Шахматный порядок",
        listOf(SchemeLine("horizontal", 0), SchemeLine("horizontal", 2), SchemeLine("horizontal", 4), SchemeLine("vertical", 1), SchemeLine("vertical", 3)),
        listOf(0 to 1, 0 to 3, 4 to 1, 4 to 3, 2 to 2)),
    Scheme(8, "Симметричный узор",
        listOf(SchemeLine("horizontal", 0), SchemeLine("horizontal", 4), SchemeLine("vertical", 0), SchemeLine("vertical", 4), SchemeLine("horizontal", 2)),
        listOf(0 to 0, 0 to 4, 4 to 0, 4 to 4, 2 to 2))
)

const val BOARD_SIZE = 5
const val MAX_MOVES = 16

@Composable
fun TrapScreen() {
    var board by remember { mutableStateOf(createNewBoard("avoid")) }
    var mode by remember { mutableStateOf("avoid") }
    var moves by remember { mutableStateOf(0) }
    var gameOver by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var completedLines by remember { mutableStateOf<List<SchemeLine>>(emptyList()) }
    var scheme by remember { mutableStateOf<Scheme?>(null) }
    var showInstr by remember { mutableStateOf(false) }

    fun lines(): List<SchemeLine> {
        val out = mutableListOf<SchemeLine>()
        for (r in 0 until 5) out.add(SchemeLine("horizontal", r))
        for (c in 0 until 5) out.add(SchemeLine("vertical", c))
        out.add(SchemeLine("diagonal", 1)); out.add(SchemeLine("diagonal", 2))
        return out
    }

    fun cellsOf(line: SchemeLine): List<Pair<Int, Int>> = when (line.type) {
        "horizontal" -> (0 until 5).map { line.index to it }
        "vertical" -> (0 until 5).map { it to line.index }
        "diagonal" -> if (line.index == 1) (0 until 5).map { it to it } else (0 until 5).map { it to (4 - it) }
        else -> emptyList()
    }

    fun isOpened(b: List<TrapCell>, r: Int, c: Int) = b[r][c].opened

    fun countOpenedInLine(b: List<TrapCell>, line: SchemeLine) = cellsOf(line).count { isOpened(b, it.first, it.second) }

    fun computeHint(b: List<TrapCell>, m: String, compLines: List<SchemeLine>, curScheme: Scheme?): Pair<Int, Int>? {
        val unopened = mutableListOf<Pair<Int, Int>>()
        for (r in 0 until 5) for (c in 0 until 5) if (!b[r][c].opened) unopened.add(r to c)
        if (unopened.isEmpty()) return null
        var best: Pair<Int, Int>? = null
        var bestScore = Double.NEGATIVE_INFINITY
        for ((r, c) in unopened) {
            var score = 0.0
            val all = lines()
            if (m == "avoid") {
                for (ln in all) {
                    val cs = cellsOf(ln)
                    if (cs.contains(r to c)) {
                        val op = countOpenedInLine(b, ln)
                        if (op >= 2) score += op * 10
                        if (op >= 4) score += 100
                        if (compLines.any { it.type == ln.type && it.index == ln.index }) score += 1000
                    }
                }
                score -= (abs(r - 2) + abs(c - 2)) * 2
                val isCorner = (r == 0 || r == 4) && (c == 0 || c == 4)
                if (isCorner) score -= 15
                val isEdge = (r == 0 || r == 4 || c == 0 || c == 4) && !isCorner
                if (isEdge) score -= 5
            } else {
                for (ln in all) {
                    val cs = cellsOf(ln)
                    if (cs.contains(r to c)) {
                        val op = countOpenedInLine(b, ln)
                        if (op == 4) score += 100000
                        else if (op == 3) score += 10000
                        else if (op == 2) score += 1000
                        else if (op == 1) score += 100
                    }
                }
                if (r == 2 && c == 2) score += 5000
                if (curScheme != null && curScheme.keyCells.contains(r to c)) score += 5000
            }
            if (score > bestScore) { bestScore = score; best = r to c }
        }
        return best
    }

    fun recalc(b: List<TrapCell>): Pair<List<SchemeLine>, List<SchemeLine>> {
        val newLines = mutableListOf<SchemeLine>()
        val all = lines()
        for (ln in all) {
            if (completedLines.any { it.type == ln.type && it.index == ln.index }) continue
            if (countOpenedInLine(b, ln) >= 5) newLines.add(ln)
        }
        val merged = completedLines + newLines
        return merged to newLines
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
        Text("Муравьи в ловушке", color = Amber, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("Ходы: $moves/$MAX_MOVES   Линии: ${completedLines.size}/5", color = Ink2, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))

        // Поле 5x5
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            for (r in 0 until 5) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (c in 0 until 5) {
                        val cell = board[r][c]
                        val isHint = hint == r to c
                        Box(
                            modifier = Modifier.weight(1f).aspectRatio(1f)
                                .background(if (cell.opened) Panel3 else Panel2, RoundedCornerShape(10.dp))
                                .border(
                                    if (isHint) 3.dp else 2.dp,
                                    if (isHint) Amber else LineStrong,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    if (!gameOver && moves < MAX_MOVES) {
                                        if (cell.opened) {
                                            val nb = board.map { it.map { it.copy() } }
                                            nb[r][c] = nb[r][c].copy(opened = false)
                                            board = nb
                                            moves -= 1
                                            completedLines = emptyList()
                                            hint = computeHint(nb, mode, emptyList(), scheme)
                                        } else {
                                            val nb = board.map { it.map { it.copy() } }
                                            nb[r][c] = nb[r][c].copy(opened = true)
                                            board = nb
                                            moves += 1
                                            val (merged, newLines) = recalc(nb)
                                            completedLines = merged
                                            if (mode == "avoid" && newLines.isNotEmpty()) gameOver = true
                                            if (moves >= MAX_MOVES) gameOver = true
                                            hint = computeHint(nb, mode, merged, scheme)
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(if (cell.opened) "✦" else "", color = Amber, fontSize = 22.sp)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }

        Spacer(Modifier.height(14.dp))

        // Режим
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModeBtn("avoid", "Избегать", mode == "avoid") {
                if (moves > 0 && mode != "avoid") { /* подтверждение упрощено */ }
                mode = "avoid"; board = createNewBoard(mode); moves = 0; gameOver = false; completedLines = emptyList(); scheme = null
                hint = computeHint(board, mode, emptyList(), null)
            }
            ModeBtn("create", "Создать", mode == "create") {
                mode = "create"; board = createNewBoard(mode); moves = 0; gameOver = false; completedLines = emptyList()
                scheme = WINNING_SCHEMES.random()
                hint = computeHint(board, mode, emptyList(), scheme)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (mode == "avoid") "Цель: не собрать ни одной линии из 5 клеток."
            else "Цель: собрать 5 линий из 5 клеток по одной из 8 схем. Схема: ${scheme?.name ?: ""}",
            color = Ink2, fontSize = 13.sp
        )
        Spacer(Modifier.height(10.dp))

        // Кнопки
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Новая игра", Amber, Modifier.weight(1f)) {
                board = createNewBoard(mode); moves = 0; gameOver = false; completedLines = emptyList()
                scheme = if (mode == "create") WINNING_SCHEMES.random() else null
                hint = computeHint(board, mode, emptyList(), scheme)
            }
            Btn("Подсказка", Leaf, Modifier.weight(1f)) {
                hint = computeHint(board, mode, completedLines, scheme)
            }
        }
        Spacer(Modifier.height(8.dp))
        Btn("Инструкция", LineStrong, Modifier.fillMaxWidth()) { showInstr = true }

        if (gameOver) {
            Spacer(Modifier.height(10.dp))
            val win = if (mode == "avoid") completedLines.isEmpty() else completedLines.size >= 5
            Text(if (win) "Победа!" else "Игра окончена", color = if (win) Leaf else Rust, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
    }

    if (showInstr) {
        AlertDialog(
            onDismissRequest = { showInstr = false },
            confirmButton = { TextButton(onClick = { showInstr = false }) { Text("Закрыть", color = Amber) } },
            title = { Text("Инструкция", color = Ink) },
            text = {
                Text(
                    "Поле 5×5, 16 ходов.\n\n" +
                    "Режим «Избегать»: не собрать ни одной линии из 5 клеток (по горизонтали, вертикали или диагонали).\n\n" +
                    "Режим «Создать»: собрать 5 линий из 5 клеток по одной из 8 схем.\n\n" +
                    "Подсказка: подсвечивает клетку — безопасную в «Избегать» или приближающую к схеме в «Создать».",
                    color = Ink2
                )
            },
            containerColor = Panel2
        )
    }
}

fun createNewBoard(mode: String): List<List<TrapCell>> {
    val strategic = setOf(
        2 to 2, 1 to 2, 2 to 1, 2 to 3, 3 to 2,
        0 to 0, 0 to 4, 4 to 0, 4 to 4,
        0 to 2, 2 to 0, 2 to 4, 4 to 2
    )
    val b = mutableListOf<List<TrapCell>>()
    for (r in 0 until 5) {
        val row = mutableListOf<TrapCell>()
        for (c in 0 until 5) {
            val rnd = Math.random()
            val type = if (mode == "create") {
                if (strategic.contains(r to c)) { if (rnd < 0.8) "ant" else if (rnd < 0.95) "trap" else "empty" }
                else { if (rnd < 0.5) "ant" else if (rnd < 0.8) "trap" else "empty" }
            } else {
                if (rnd < 0.3) "ant" else if (rnd < 0.5) "trap" else "empty"
            }
            row.add(TrapCell(r, c, type, false))
        }
        b.add(row)
    }
    return b
}

// ============================================================
// ОБЩИЕ ВИДЖЕТЫ
// ============================================================
@Composable
fun CardBox(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(bottom = 12.dp)
            .background(Panel2, RoundedCornerShape(16.dp))
            .border(2.dp, Line, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable fun Label(text: String) { Text(text, color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp)) }

@Composable
fun Input(value: String, onChange: (String) -> Unit) {
    TextField(
        value = value, onValueChange = onChange, modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Panel3, unfocusedContainerColor = Panel3,
            focusedTextColor = Ink, unfocusedTextColor = Ink,
            focusedIndicatorColor = Amber, unfocusedIndicatorColor = LineStrong
        ),
        shape = RoundedCornerShape(12.dp), singleLine = true
    )
}

@Composable
fun Dropdown(items: List<String>, selected: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.fillMaxWidth().background(Panel3, RoundedCornerShape(12.dp))
                .border(2.dp, LineStrong, RoundedCornerShape(12.dp))
                .clickable { expanded = true }.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(selected, color = Ink, modifier = Modifier.weight(1f))
            Text("▼", color = Ink2)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            items.forEach { item ->
                DropdownMenuItem(text = { Text(item, color = Ink) }, onClick = { onSelect(item); expanded = false })
            }
        }
    }
}

@Composable
fun RowScope.ModeBtn(id: String, label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.weight(1f).height(44.dp)
            .background(if (active) Amber else Panel3, RoundedCornerShape(12.dp))
            .border(2.dp, if (active) AmberLo else LineStrong, RoundedCornerShape(12.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (active) Panel else Ink2, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
}

@Composable
fun RowScope.TierBtn(t: Int, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.weight(1f).height(56.dp)
            .background(if (active) Amber else Panel3, RoundedCornerShape(12.dp))
            .border(2.dp, if (active) AmberLo else LineStrong, RoundedCornerShape(12.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Т$t", color = if (active) Panel else Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(effSymbol(t), color = if (active) Panel else effColor(t), fontWeight = FontWeight.Bold, fontSize = 11.sp)
        }
    }
}

@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.background(Panel3, RoundedCornerShape(12.dp)).border(1.dp, Line, RoundedCornerShape(12.dp)).padding(10.dp)) {
        Text(label.uppercase(), color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(value, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ResRow(label: String, value: String, color: Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(color, RoundedCornerShape(4.dp)))
            Spacer(Modifier.width(6.dp))
            Text(label, color = Ink2, fontSize = 14.sp)
        }
        Text(value, color = Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

@Composable
fun Btn(label: String, bg: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier.height(44.dp).background(bg, RoundedCornerShape(12.dp)).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (bg == Amber || bg == Leaf) Panel else Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp, textAlign = TextAlign.Center) }
}
