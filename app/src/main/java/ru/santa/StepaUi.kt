package ru.santa

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ───────── Дизайн «Степа»: новогодние открытки — бордо, красный, голубой, ромбы/шахматка/полоски/горох ─────────
private val Burgundy = Color(0xFF5B1423)
private val Red = Color(0xFFD4261C)
private val Blue = Color(0xFFB7D7EC)
private val Pink = Color(0xFFF6C9D1)
private val Cream = Color(0xFFFBF4EC)

@OptIn(ExperimentalTextApi::class)
private fun playfair(w: Int) = Font(R.font.playfair, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

private val Playfair = FontFamily(playfair(400), playfair(600), playfair(700), playfair(800))
private val Marck = FontFamily(Font(R.font.marck_script))

@OptIn(ExperimentalTextApi::class)
private fun manrope(w: Int) = Font(R.font.manrope, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

/** Обычный текст — гротеск, чтобы хорошо читался; Playfair только для заголовков, Marck — для надписей. */
private val Manrope = FontFamily(manrope(400), manrope(600), manrope(700), manrope(800))

@Composable
fun FlavorTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Burgundy, onPrimary = Cream, surface = Cream, onSurface = Burgundy,
            background = Cream, onBackground = Burgundy,
            outline = Color(0x885B1423), onSurfaceVariant = Color(0xFF8E3040),
        ),
        typography = MaterialTheme.typography.withFamily(Manrope),
        content = content,
    )
}

@Composable
fun FlavorScreens(vm: SantaViewModel, actions: Actions) {
    AnimatedContent(targetState = vm.screen, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "screen") { s ->
        when (s) {
            Screen.WELCOME -> Welcome(vm)
            Screen.LIST -> ListScreen(vm, actions)
            Screen.CONFIRM -> Confirm(vm, actions)
            Screen.RESULT -> Result(vm)
        }
    }
}

// ───────── Паттерны с открыток ─────────
private enum class Pat { CHECK, HARLEQUIN, STRIPES, DOTS }

private fun Modifier.pattern(p: Pat, a: Color, b: Color, cell: Dp = 28.dp): Modifier = drawBehind {
    drawRect(a)
    val c = cell.toPx()
    when (p) {
        Pat.CHECK -> {
            var row = 0; var y = 0f
            while (y < size.height) {
                var col = 0; var x = 0f
                while (x < size.width) {
                    if ((row + col) % 2 == 0) drawRect(b, Offset(x, y), Size(c, c))
                    x += c; col++
                }
                y += c; row++
            }
        }
        Pat.HARLEQUIN -> {
            val cols = (size.width / c).toInt() + 2
            val rows = (size.height / c).toInt() + 2
            for (r in 0..rows) for (k in 0..cols) if ((r + k) % 2 == 0) {
                val cx = k * c; val cy = r * c
                drawPath(Path().apply { moveTo(cx, cy - c); lineTo(cx + c, cy); lineTo(cx, cy + c); lineTo(cx - c, cy); close() }, b)
            }
        }
        Pat.STRIPES -> {
            var i = 0; var x = 0f
            while (x < size.width) { if (i % 2 == 0) drawRect(b, Offset(x, 0f), Size(c, size.height)); x += c; i++ }
        }
        Pat.DOTS -> {
            var r = 0; var y = c / 2
            while (y < size.height + c) {
                var x = if (r % 2 == 0) c / 2 else c
                while (x < size.width + c) { drawCircle(b, c * 0.17f, Offset(x, y)); x += c }
                y += c * 0.8f; r++
            }
        }
    }
}

/** Открытка: рамка в горошек и кремовое поле внутри. */
@Composable
private fun PostCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Box(modifier.clip(RoundedCornerShape(30.dp)).pattern(Pat.DOTS, Red, Blue, 22.dp).padding(12.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Cream).padding(20.dp), content = content)
    }
}

@Composable
private fun InkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, container: Color = Burgundy, content: Color = Cream, enabled: Boolean = true) {
    Box(
        modifier.alpha(if (enabled) 1f else 0.4f).height(54.dp).clip(RoundedCornerShape(14.dp)).background(container)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = content, fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1) }
}

@Composable
private fun Accent(text: String, size: Int = 26, color: Color = Red, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start) =
    Text(text, modifier, color = color, fontFamily = Marck, fontSize = size.sp, textAlign = align)

// ───────── Экраны ─────────

@Composable
private fun Welcome(vm: SantaViewModel) {
    Box(Modifier.fillMaxSize()) {
        Image(painterResource(R.drawable.bg_card), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        PostCard(Modifier.align(Alignment.Center).safeDrawingPadding().padding(24.dp)) {
            Accent("желаем тебе", 24, Burgundy, Modifier.fillMaxWidth(), TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            Text("Тайный\nСанта", Modifier.fillMaxWidth(), color = Burgundy, fontFamily = Playfair, fontWeight = FontWeight.ExtraBold, fontSize = 52.sp, lineHeight = 54.sp, textAlign = TextAlign.Center)
            Accent("время чудес", 34, Red, Modifier.fillMaxWidth(), TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            Text("Собери друзей, раздай пары случайным образом и разошли тайные ссылки по SMS.", Modifier.fillMaxWidth(), color = Burgundy, fontSize = 14.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(22.dp))
            InkButton("Начать", { vm.next() }, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ListScreen(vm: SantaViewModel, actions: Actions) {
    var name by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    Box(Modifier.fillMaxSize().pattern(Pat.CHECK, Burgundy, Color(0xFF7A2233), 36.dp)) {
        PostCard(Modifier.fillMaxSize().safeDrawingPadding().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).border(1.5.dp, Burgundy, CircleShape).clickable { vm.back() }, contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Burgundy)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Кто играет?", color = Burgundy, fontFamily = Playfair, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp)
                    Accent("участников: ${vm.participants.size}", 20)
                }
            }
            Spacer(Modifier.height(12.dp))
            SantaTextField(name, { name = it; err = null }, "Имя", Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
            Spacer(Modifier.height(8.dp))
            SantaTextField(phone, { phone = it; err = null }, "Телефон", Modifier.fillMaxWidth(), KeyboardType.Phone, RoundedCornerShape(12.dp))
            err?.let { Text(it, color = Red, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp)) }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InkButton("Добавить", {
                    err = vm.add(name, phone)
                    if (err == null) { name = ""; phone = "" }
                }, Modifier.weight(1f))
                InkButton("Контакты",{ actions.pickContacts() }, Modifier.weight(1f), container = Blue, content = Burgundy)
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (vm.participants.isEmpty()) item {
                    Column(Modifier.fillParentMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Image(painterResource(R.drawable.art_cards), null, Modifier.height(150.dp), contentScale = ContentScale.Fit)
                        Accent("пока никого — добавь друзей", 20, Burgundy)
                    }
                }
                items(vm.participants.toList(), key = { it.phone }) { p ->
                    val pat = Pat.values()[(p.name.hashCode().and(0x7fffffff)) % Pat.values().size]
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Pink.copy(alpha = 0.55f)).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).pattern(pat, Burgundy, Blue, 12.dp), contentAlignment = Alignment.Center) {
                            Text(initial(p.name), color = Cream, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.name, color = Burgundy, fontWeight = FontWeight.Bold)
                            Text(p.phone, color = Burgundy.copy(alpha = 0.7f), fontSize = 12.sp)
                        }
                        Box(Modifier.size(36.dp).clip(CircleShape).clickable { vm.remove(p) }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Close, null, tint = Burgundy)
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (!vm.canDraw) Accent("нужно минимум ${Draw.MIN_PARTICIPANTS} участника", 18, Red, Modifier.fillMaxWidth(), TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            InkButton("Далее", { vm.next() }, Modifier.fillMaxWidth(), container = Red, enabled = vm.canDraw)
        }
    }
}

@Composable
private fun Confirm(vm: SantaViewModel, actions: Actions) {
    Box(Modifier.fillMaxSize().pattern(Pat.STRIPES, Burgundy, Blue, 30.dp)) {
        PostCard(Modifier.align(Alignment.Center).safeDrawingPadding().padding(22.dp)) {
            Accent("почти готово", 28, Red, Modifier.fillMaxWidth(), TextAlign.Center)
            Text("Разослать\nSMS?", Modifier.fillMaxWidth(), color = Burgundy, fontFamily = Playfair, fontWeight = FontWeight.ExtraBold, fontSize = 38.sp, lineHeight = 42.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Text(
                "Участников: ${vm.participants.size}. Каждому придёт SMS с секретной ссылкой. Желаем счастья, радости и тёплого Нового года!",
                color = Burgundy, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            SantaTextField(vm.pagesUrl, { vm.updateUrl(it) }, "Адрес страницы на GitHub Pages", Modifier.fillMaxWidth(), KeyboardType.Uri, RoundedCornerShape(12.dp))
            Spacer(Modifier.height(16.dp))
            InkButton("Разослать", { actions.send() }, Modifier.fillMaxWidth(), container = Red)
            Spacer(Modifier.height(8.dp))
            InkButton("Назад", { vm.back() }, Modifier.fillMaxWidth(), container = Blue, content = Burgundy)
        }
    }
}

@Composable
private fun Result(vm: SantaViewModel) {
    Box(Modifier.fillMaxSize().pattern(Pat.DOTS, Burgundy, Cream, 64.dp)) {
        PostCard(Modifier.align(Alignment.Center).safeDrawingPadding().padding(24.dp)) {
            if (vm.sending) {
                Accent("отправляем", 30, Red, Modifier.fillMaxWidth(), TextAlign.Center)
                Text("${vm.progress} из ${vm.total}", Modifier.fillMaxWidth(), color = Burgundy, fontFamily = Playfair, fontWeight = FontWeight.ExtraBold, fontSize = 36.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                LinearProgressIndicator(progress = { if (vm.total == 0) 0f else vm.progress / vm.total.toFloat() }, color = Red, trackColor = Blue, modifier = Modifier.fillMaxWidth().height(10.dp).clip(CircleShape))
            } else if (vm.failed.isEmpty()) {
                Image(painterResource(R.drawable.art_gift), null, Modifier.fillMaxWidth().height(150.dp), contentScale = ContentScale.Fit)
                Text("Всё разослано", Modifier.fillMaxWidth(), color = Burgundy, fontFamily = Playfair, fontWeight = FontWeight.ExtraBold, fontSize = 34.sp, textAlign = TextAlign.Center)
                Accent("счастливых праздников", 28, Red, Modifier.fillMaxWidth(), TextAlign.Center)
                Spacer(Modifier.height(10.dp))
                Text("С Новым годом! Пусть будет много счастья и радости.", Modifier.fillMaxWidth(), color = Burgundy, fontSize = 14.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(20.dp))
                InkButton("Новая игра", { vm.newGame() }, Modifier.fillMaxWidth())
            } else {
                Accent("кое-кому не дошло", 26, Red, Modifier.fillMaxWidth(), TextAlign.Center)
                Text(vm.failed.joinToString(), Modifier.fillMaxWidth(), color = Burgundy, fontWeight = FontWeight.Bold, fontSize = 20.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(20.dp))
                InkButton("Повторить", { vm.retryFailed() }, Modifier.fillMaxWidth(), container = Red)
                Spacer(Modifier.height(8.dp))
                InkButton("К списку", { vm.newGame() }, Modifier.fillMaxWidth(), container = Blue, content = Burgundy)
            }
        }
    }
}
