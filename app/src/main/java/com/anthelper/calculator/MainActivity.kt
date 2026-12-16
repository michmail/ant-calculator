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

// ============ ЦВЕТА ============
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
            when (tab) {
                0 -> CalculatorScreen()
                1 -> TrapScreen()
                else -> FlowerScreen()
            }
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
        TabBtn("Цветы", selected == 2, Modifier.weight(1f)) { onSelect(2) }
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
        Text(label, color = if (active) Panel else Ink2, fontWeight = FontWeight.Bold, fontSize = 13.sp)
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
    Scheme(1, "Крест с диагоналями", listOf(SchemeLine("horizontal", 0), SchemeLine("horizontal", 4), SchemeLine("vertical", 0), SchemeLine("vertical", 4), SchemeLine("diagonal", 1)), listOf(0 to 0, 0 to 4, 4 to 0, 4 to 4, 2 to 2)),
    Scheme(2, "Угловой крест", listOf(SchemeLine("horizontal", 2), SchemeLine("vertical", 2), SchemeLine("diagonal", 1), SchemeLine("diagonal", 2), SchemeLine("horizontal", 1)), listOf(2 to 2, 0 to 0, 4 to 4, 0 to 4, 4 to 0)),
    Scheme(3, "Буква X с обрамлением", listOf(SchemeLine("diagonal", 1), SchemeLine("diagonal", 2), SchemeLine("horizontal", 0), SchemeLine("horizontal", 4), SchemeLine("vertical", 2)), listOf(2 to 2, 0 to 0, 4 to 4, 0 to 4, 4 to 0)),
    Scheme(4, "Звезда", listOf(SchemeLine("horizontal", 2), SchemeLine("vertical", 2), SchemeLine("diagonal", 1), SchemeLine("diagonal", 2), SchemeLine("horizontal", 1)), listOf(2 to 2, 1 to 1, 3 to 3, 1 to 3, 3 to 1)),
    Scheme(5, "Квадрат с диагоналями", listOf(SchemeLine("horizontal", 0), SchemeLine("horizontal", 4), SchemeLine("vertical", 0), SchemeLine("vertical", 4), SchemeLine("diagonal", 1)), listOf(0 to 0, 0 to 4, 4 to 0, 4 to 4, 2 to 2)),
    Scheme(6, "Треугольные паттерны", listOf(SchemeLine("horizontal", 0), SchemeLine("horizontal", 2), SchemeLine("horizontal", 4), SchemeLine("diagonal", 1), SchemeLine("diagonal", 2)), listOf(0 to 0, 0 to 4, 4 to 0, 4 to 4, 2 to 2)),
    Scheme(7, "Шахматный порядок", listOf(SchemeLine("horizontal", 0), SchemeLine("horizontal", 2), SchemeLine("horizontal", 4), SchemeLine("vertical", 1), SchemeLine("vertical", 3)), listOf(0 to 1, 0 to 3, 4 to 1, 4 to 3, 2 to 2)),
    Scheme(8, "Симметричный узор", listOf(SchemeLine("horizontal", 0), SchemeLine("horizontal", 4), SchemeLine("vertical", 0), SchemeLine("vertical", 4), SchemeLine("horizontal", 2)), listOf(0 to 0, 0 to 4, 4 to 0, 4 to 4, 2 to 2))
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

    fun recalc(b: List<TrapCell>): List<SchemeLine> {
        val newLines = mutableListOf<SchemeLine>()
        val all = lines()
        for (ln in all) {
            if (completedLines.any { it.type == ln.type && it.index == ln.index }) continue
            if (countOpenedInLine(b, ln) >= 5) newLines.add(ln)
        }
        return completedLines + newLines
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
        Text("Муравьи в ловушке", color = Amber, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("Ходы: $moves/$MAX_MOVES   Линии: ${completedLines.size}/5", color = Ink2, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))

        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            for (r in 0 until 5) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (c in 0 until 5) {
                        val cell = board[r][c]
                        val isHint = hint == (r to c)
                        Box(
                            modifier = Modifier.weight(1f).aspectRatio(1f)
                                .background(if (cell.opened) Panel3 else Panel2, RoundedCornerShape(10.dp))
                                .border(if (isHint) 3.dp else 2.dp, if (isHint) Amber else LineStrong, RoundedCornerShape(10.dp))
                                .clickable {
                                    if (!gameOver && moves < MAX_MOVES) {
                                        if (cell.opened) {
                                            val nb = board.map { it.map { it.copy() } }
                                            nb[r][c] = nb[r][c].copy(opened = false)
                                            board = nb; moves -= 1; completedLines = emptyList()
                                            hint = computeHint(nb, mode, emptyList(), scheme)
                                        } else {
                                            val nb = board.map { it.map { it.copy() } }
                                            nb[r][c] = nb[r][c].copy(opened = true)
                                            board = nb; moves += 1
                                            val merged = recalc(nb)
                                            val newLines = merged.size > completedLines.size
                                            completedLines = merged
                                            if (mode == "avoid" && newLines) gameOver = true
                                            if (moves >= MAX_MOVES) gameOver = true
                                            hint = computeHint(nb, mode, merged, scheme)
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) { Text(if (cell.opened) "✦" else "", color = Amber, fontSize = 22.sp) }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModeBtn("avoid", "Избегать", mode == "avoid") {
                mode = "avoid"; board = createNewBoard(mode); moves = 0; gameOver = false; completedLines = emptyList(); scheme = null
                hint = computeHint(board, mode, emptyList(), null)
            }
            ModeBtn("create", "Создать", mode == "create") {
                mode = "create"; board = createNewBoard(mode); moves = 0; gameOver = false; completedLines = emptyList()
                scheme = WINNING_SCHEMES.random(); hint = computeHint(board, mode, emptyList(), scheme)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(if (mode == "avoid") "Цель: не собрать ни одной линии из 5 клеток." else "Цель: собрать 5 линий. Схема: ${scheme?.name ?: ""}", color = Ink2, fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Новая игра", Amber, Modifier.weight(1f)) {
                board = createNewBoard(mode); moves = 0; gameOver = false; completedLines = emptyList()
                scheme = if (mode == "create") WINNING_SCHEMES.random() else null
                hint = computeHint(board, mode, emptyList(), scheme)
            }
            Btn("Подсказка", Leaf, Modifier.weight(1f)) { hint = computeHint(board, mode, completedLines, scheme) }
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
            text = { Text("Поле 5×5, 16 ходов.\n\nРежим «Избегать»: не собрать линию из 5 клеток.\n\nРежим «Создать»: собрать 5 линий по схеме.\n\nПодсказка: подсвечивает клетку.", color = Ink2) },
            containerColor = Panel2
        )
    }
}

fun createNewBoard(mode: String): List<List<TrapCell>> {
    val strategic = setOf(2 to 2, 1 to 2, 2 to 1, 2 to 3, 3 to 2, 0 to 0, 0 to 4, 4 to 0, 4 to 4, 0 to 2, 2 to 0, 2 to 4, 4 to 2)
    val b = mutableListOf<List<TrapCell>>()
    for (r in 0 until 5) {
        val row = mutableListOf<TrapCell>()
        for (c in 0 until 5) {
            val rnd = Math.random()
            val type = if (mode == "create") {
                if (strategic.contains(r to c)) { if (rnd < 0.8) "ant" else if (rnd < 0.95) "trap" else "empty" }
                else { if (rnd < 0.5) "ant" else if (rnd < 0.8) "trap" else "empty" }
            } else { if (rnd < 0.3) "ant" else if (rnd < 0.5) "trap" else "empty" }
            row.add(TrapCell(r, c, type, false))
        }
        b.add(row)
    }
    return b
}

// ============================================================
// ЭКРАН 3: ЦВЕТОЧНАЯ ДОСКА (без ИИ — перебор/эвристика)
// ============================================================
data class FlowerCombo(
    val id: Int, val type: String, val colors: List<String>, val length: Int,
    val unit: String, val bonusType: String, val rarity: String,
    val name: String, val description: String, val power: Int
)

val flowerColors = listOf(
    Triple("white", "Б", Color(0xFFF5F5F5)),
    Triple("blue", "С", Color(0xFF3B82F6)),
    Triple("purple", "Ф", Color(0xFF8B5CF6)),
    Triple("yellow", "Ж", Color(0xFFF59E0B)),
    Triple("red", "К", Color(0xFFEF4444))
)

val flowerCombinations = listOf(
    FlowerCombo(1, "horizontal", listOf("red","yellow","purple"), 3, "shooter", "health", "common", "Г - К Ж Ф", "Здоровье стрелка +10%", 2000),
    FlowerCombo(2, "horizontal", listOf("white","yellow","purple"), 3, "fighter", "health", "common", "Г - Б Ж Ф", "Здоровье бойца +10%", 2000),
    FlowerCombo(3, "horizontal", listOf("blue","yellow","purple"), 3, "scout", "health", "common", "Г - С Ж Ф", "Здоровье разведчика +10%", 2000),
    FlowerCombo(4, "horizontal", listOf("red","white","blue"), 3, "army", "defense", "common", "Г - К Б С", "Защита армии +5%", 2000),
    FlowerCombo(5, "horizontal", listOf("blue","white","red"), 3, "army", "health", "common", "Г - С Б К", "Здоровье армии +5%", 2000),
    FlowerCombo(6, "vertical", listOf("red","yellow","purple"), 3, "shooter", "defense", "common", "В - К Ж Ф", "Защита стрелка +10%", 2000),
    FlowerCombo(7, "vertical", listOf("white","yellow","purple"), 3, "fighter", "defense", "common", "В - Б Ж Ф", "Защита бойца +10%", 2000),
    FlowerCombo(8, "vertical", listOf("blue","yellow","purple"), 3, "scout", "defense", "common", "В - С Ж Ф", "Защита разведчика +10%", 2000),
    FlowerCombo(9, "vertical", listOf("red","white","blue"), 3, "army", "defense", "common", "В - К Б С", "Защита армии +5%", 2000),
    FlowerCombo(10, "vertical", listOf("blue","white","red"), 3, "army", "health", "common", "В - С Б К", "Здоровье армии +5%", 2000),
    FlowerCombo(11, "horizontal", listOf("red","red","red","red"), 4, "shooter", "attack", "rare", "Г - К К К К", "Атака стрелка +20%", 5000),
    FlowerCombo(12, "horizontal", listOf("white","white","white","white"), 4, "fighter", "attack", "rare", "Г - Б Б Б Б", "Атака бойца +20%", 5000),
    FlowerCombo(13, "horizontal", listOf("blue","blue","blue","blue"), 4, "scout", "attack", "rare", "Г - С С С С", "Атака разведчика +20%", 5000),
    FlowerCombo(14, "horizontal", listOf("purple","purple","purple","purple"), 4, "army", "defense", "rare", "Г - Ф Ф Ф Ф", "Защита армии +20%", 5000),
    FlowerCombo(15, "horizontal", listOf("yellow","yellow","yellow","yellow"), 4, "army", "health", "rare", "Г - Ж Ж Ж Ж", "Здоровье армии +20%", 5000),
    FlowerCombo(16, "vertical", listOf("red","red","red","red"), 4, "shooter", "attack", "rare", "В - К К К К", "Атака стрелка +20%", 5000),
    FlowerCombo(17, "vertical", listOf("white","white","white","white"), 4, "fighter", "attack", "rare", "В - Б Б Б Б", "Атака бойца +20%", 5000),
    FlowerCombo(18, "vertical", listOf("blue","blue","blue","blue"), 4, "scout", "attack", "rare", "В - С С С С", "Атака разведчика +20%", 5000),
    FlowerCombo(19, "vertical", listOf("purple","purple","purple","purple"), 4, "army", "defense", "rare", "В - Ф Ф Ф Ф", "Защита армии +20%", 5000),
    FlowerCombo(20, "vertical", listOf("yellow","yellow","yellow","yellow"), 4, "army", "health", "rare", "В - Ж Ж Ж Ж", "Здоровье армии +20%", 5000)
)

val presetBoards = mapOf(
    "shooter" to listOf(
        listOf("red","red","red","red","blue","white","red"),
        listOf("red","yellow","yellow","yellow","yellow","purple","white"),
        listOf("red","yellow","purple","purple","purple","purple","blue"),
        listOf("red","yellow","red","white","blue","purple","white"),
        listOf("blue","yellow","purple","white","yellow","purple","red")
    ),
    "scout" to listOf(
        listOf("blue","blue","blue","blue","yellow","purple","blue"),
        listOf("blue","yellow","yellow","yellow","yellow","purple","white"),
        listOf("blue","white","red","purple","yellow","purple","red"),
        listOf("blue","yellow","yellow","white","yellow","purple","white"),
        listOf("purple","purple","purple","purple","red","white","blue")
    ),
    "fighter" to listOf(
        listOf("white","white","white","white","red","white","blue"),
        listOf("white","yellow","yellow","yellow","yellow","purple","white"),
        listOf("white","yellow","purple","purple","purple","purple","red"),
        listOf("white","yellow","blue","white","red","purple","white"),
        listOf("red","yellow","purple","blue","yellow","purple","blue")
    )
)

@Composable
fun FlowerScreen() {
    var board by remember { mutableStateOf(List(35) { null as String? }) }
    var soldierType by remember { mutableStateOf("scout") }
    var mode by remember { mutableStateOf("combos") }
    var counts by remember { mutableStateOf(mapOf("white" to 0, "blue" to 0, "purple" to 0, "yellow" to 0, "red" to 0)) }

    fun colorOf(id: String) = flowerColors.find { it.first == id } ?: flowerColors[0]

    // Поиск комбинаций на доске (без ИИ)
    fun findCombos(b: List<String?>): List<Pair<FlowerCombo, List<Int>>> {
        val found = mutableListOf<Pair<FlowerCombo, List<Int>>>()
        val lengths = flowerCombinations.map { it.length }.distinct().sortedDescending()
        for (row in 0 until 5) for (sc in 0 until 7) for (len in lengths) {
            if (sc + len > 7) continue
            val pat = (0 until len).map { row * 7 + sc + it }
            val cols = pat.map { b[it] }
            if (cols.all { it != null }) {
                val combo = flowerCombinations.find { it.type == "horizontal" && it.length == len && it.colors == cols }
                if (combo != null) found.add(combo to pat)
            }
        }
        for (col in 0 until 7) for (sr in 0 until 5) for (len in lengths) {
            if (sr + len > 5) continue
            val pat = (0 until len).map { (sr + it) * 7 + col }
            val cols = pat.map { b[it] }
            if (cols.all { it != null }) {
                val combo = flowerCombinations.find { it.type == "vertical" && it.length == len && it.colors == cols }
                if (combo != null) found.add(combo to pat)
            }
        }
        return found
    }

    val foundCombos = remember(board) { findCombos(board) }
    val uniqueIds = foundCombos.map { it.first.id }.distinct()
    val totalPower = uniqueIds.sumOf { id -> flowerCombinations.find { it.id == id }?.power ?: 0 }
    val placed = board.count { it != null }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
        Text("Цветочная доска", color = Amber, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Цветов: $placed/35", color = Ink2, fontSize = 13.sp)
            Text("Мощь: +$totalPower", color = Amber, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))

        // Поле 5x7
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            for (r in 0 until 5) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (c in 0 until 7) {
                        val idx = r * 7 + c
                        val col = board[idx]
                        val info = if (col != null) colorOf(col) else null
                        Box(
                            modifier = Modifier.weight(1f).aspectRatio(1f)
                                .background(if (col != null) info!!.third else Panel3, RoundedCornerShape(8.dp))
                                .border(2.dp, if (col != null) Amber else LineStrong, RoundedCornerShape(8.dp))
                                .clickable {
                                    val nb = board.toMutableList()
                                    nb[idx] = if (col == null) "white" else null
                                    board = nb
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(if (info != null) info.second else "+", color = if (col == "white") Panel else Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        }

        Spacer(Modifier.height(12.dp))

        // Тип войск
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (t in listOf("scout", "fighter", "shooter")) {
                val label = when (t) { "scout" -> "Разведчик"; "fighter" -> "Боец"; else -> "Стрелок" }
                ModeBtn(t, label, soldierType == t, Modifier.weight(1f)) { soldierType = t }
            }
        }
        Spacer(Modifier.height(8.dp))

        // Кнопки действий
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Найти", Amber, Modifier.weight(1f)) {
                // Простой перебор: ставим пресет для выбранного типа как лучшую эвристику
                val p = presetBoards[soldierType] ?: presetBoards["scout"]!!
                board = p.flatten()
            }
            Btn("Лучшая", Leaf, Modifier.weight(1f)) {
                val p = presetBoards[soldierType] ?: presetBoards["scout"]!!
                board = p.flatten()
            }
        }
        Spacer(Modifier.height(8.dp))
        Btn("Сбросить", LineStrong, Modifier.fillMaxWidth()) { board = List(35) { null } }

        Spacer(Modifier.height(12.dp))

        // Найденные комбинации
        CardBox("Найденные комбинации (${uniqueIds.size})") {
            if (uniqueIds.isEmpty()) {
                Text("Пока пусто. Ставьте цветы или нажмите «Найти».", color = Muted, fontSize = 13.sp)
            } else {
                for (id in uniqueIds) {
                    val combo = flowerCombinations.find { it.id == id } ?: continue
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(combo.name, color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(combo.description, color = Ink2, fontSize = 12.sp)
                        }
                        Text("+${combo.power}", color = Amber, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

// ============================================================
// ОБЩИЕ ВИДЖЕТЫ
// ============================================================
@Composable
fun CardBox(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).background(Panel2, RoundedCornerShape(16.dp)).border(2.dp, Line, RoundedCornerShape(16.dp)).padding(16.dp)) {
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
            Modifier.fillMaxWidth().background(Panel3, RoundedCornerShape(12.dp)).border(2.dp, LineStrong, RoundedCornerShape(12.dp)).clickable { expanded = true }.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(selected, color = Ink, modifier = Modifier.weight(1f))
            Text("▼", color = Ink2)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            items.forEach { item -> DropdownMenuItem(text = { Text(item, color = Ink) }, onClick = { onSelect(item); expanded = false }) }
        }
    }
}

@Composable
fun RowScope.ModeBtn(id: String, label: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier.weight(1f).height(44.dp).background(if (active) Amber else Panel3, RoundedCornerShape(12.dp)).border(2.dp, if (active) AmberLo else LineStrong, RoundedCornerShape(12.dp)).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (active) Panel else Ink2, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
}

@Composable
fun RowScope.TierBtn(t: Int, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier.weight(1f).height(56.dp).background(if (active) Amber else Panel3, RoundedCornerShape(12.dp)).border(2.dp, if (active) AmberLo else LineStrong, RoundedCornerShape(12.dp)).clickable { onClick() },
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
