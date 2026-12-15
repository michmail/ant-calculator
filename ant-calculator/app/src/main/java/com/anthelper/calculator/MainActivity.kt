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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ceil
import kotlin.math.floor

// Цвета в стиле сайта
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

val tierPower = mapOf(
    1 to 4, 2 to 6, 3 to 8, 4 to 12, 5 to 15, 6 to 20, 7 to 25,
    8 to 33, 9 to 45, 10 to 60, 11 to 80, 12 to 100, 13 to 125
)
val tierMM = mapOf(
    1 to 5, 2 to 10, 3 to 15, 4 to 22, 5 to 30, 6 to 40, 7 to 55,
    8 to 70, 9 to 85, 10 to 110, 11 to 125, 12 to 150, 13 to 160
)

fun eff(t: Int): Double = tierMM[t]!!.toDouble() / tierPower[t]!!
fun effSymbol(t: Int): String {
    val e = eff(t)
    return if (e >= 2.1) "★" else if (e >= 2.0) "✓" else if (e >= 1.8) "!" else "×"
}
fun effColor(t: Int): Color {
    val e = eff(t)
    return if (e >= 2.1) Amber else if (e >= 2.0) Leaf else if (e >= 1.8) Rust else Muted
}
fun clean(v: Double): String {
    val s = String.format("%.2f", v)
    return s.trimEnd('0').trimEnd('.')
}
fun fmt(v: Double): String {
    return if (v >= 1000000) clean(v / 1000000) + "M"
    else if (v >= 1000) clean(v / 1000) + "K"
    else clean(v)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { CalculatorScreen() }
    }
}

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Panel)
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
    ) {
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

            if (mode == "time") {
                Label("Ускорения (часов)")
                Input(hours) { hours = it }
            } else {
                Label("Баф мощи")
                Input(powerBuff) { powerBuff = it }
            }
            Spacer(Modifier.height(10.dp))

            Label("Уровень (Тир)")
            // сетка тиров
            for (row in 0..2) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (col in 0..4) {
                        val t = row * 5 + col + 1
                        if (t <= 13) {
                            TierBtn(t, tier == t) { tier = t }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            Spacer(Modifier.height(4.dp))

            Label("Время строительства (сек/юнит)")
            Input(buildTime) { buildTime = it }
            Spacer(Modifier.height(10.dp))

            Label("Стоимость одного юнита")
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Label("Пища")
                    Input(food) { food = it }
                }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Label("Листья")
                    Input(leaves) { leaves = it }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Label("Вода")
                    Input(water) { water = it }
                }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Label("Грибы")
                    Input(mush) { mush = it }
                }
            }
        }

        CardBox("Результат") {
            Text(
                if (mode == "time") "По времени: ${hours}ч" else "По бафу: ${fmt(powerBuff.toDoubleOrNull() ?: 0.0)}",
                color = Amber, fontWeight = FontWeight.Bold, fontSize = 16.sp
            )
            Spacer(Modifier.height(10.dp))

            Row(Modifier.fillMaxWidth()) {
                Stat("Юнитов", fmt(units), Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Stat("Мощь", fmt(totalPower), Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                Stat("Часов", clean(totalHours), Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Stat("Дней", clean(totalDays), Modifier.weight(1f))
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

@Composable
fun CardBox(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .background(Panel2, RoundedCornerShape(16.dp))
            .border(2.dp, Line, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
fun Label(text: String) {
    Text(text, color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp))
}

@Composable
fun Input(value: String, onChange: (String) -> Unit) {
    TextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Panel3,
            unfocusedContainerColor = Panel3,
            focusedTextColor = Ink,
            unfocusedTextColor = Ink,
            focusedIndicatorColor = Amber,
            unfocusedIndicatorColor = LineStrong
        ),
        shape = RoundedCornerShape(12.dp),
        singleLine = true
    )
}

@Composable
fun Dropdown(items: List<String>, selected: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Panel3, RoundedCornerShape(12.dp))
                .border(2.dp, LineStrong, RoundedCornerShape(12.dp))
                .clickable { expanded = true }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(selected, color = Ink, modifier = Modifier.weight(1f))
            Text("▼", color = Ink2)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            items.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item, color = Ink) },
                    onClick = { onSelect(item); expanded = false }
                )
            }
        }
    }
}

@Composable
fun ModeBtn(id: String, label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .weight(1f)
            .height(44.dp)
            .background(if (active) Amber else Panel3, RoundedCornerShape(12.dp))
            .border(2.dp, if (active) AmberLo else LineStrong, RoundedCornerShape(12.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (active) Panel else Ink2, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
fun RowScope.TierBtn(t: Int, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .weight(1f)
            .height(56.dp)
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
    Column(
        modifier = modifier
            .background(Panel3, RoundedCornerShape(12.dp))
            .border(1.dp, Line, RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Text(label.uppercase(), color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(value, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ResRow(label: String, value: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(color, RoundedCornerShape(4.dp)))
            Spacer(Modifier.width(6.dp))
            Text(label, color = Ink2, fontSize = 14.sp)
        }
        Text(value, color = Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}