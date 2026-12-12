package com.custom.walletlauncher

import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

data class BankPreset(
    val id: String,
    val shortName: String,
    val defaultTitle: String,
    val gradient: List<Color>,
    val accentColor: Color
)

val BankPresets = listOf(
    BankPreset(
        id = "sber",
        shortName = "Сбер",
        defaultTitle = "СберКарта",
        gradient = listOf(Color(0xFF43B02A), Color(0xFF1E9E49), Color(0xFF0F7A3A)),
        accentColor = Color(0xFF7BE858)
    ),
    BankPreset(
        id = "tbank",
        shortName = "Т-Банк",
        defaultTitle = "Black",
        gradient = listOf(Color(0xFF19191B), Color(0xFF2C2C30), Color(0xFF141416)),
        accentColor = Color(0xFFFFDD2D)
    ),
    BankPreset(
        id = "alfa",
        shortName = "Альфа",
        defaultTitle = "Альфа-Карта",
        gradient = listOf(Color(0xFFEF3124), Color(0xFFC81E14), Color(0xFF8C0D07)),
        accentColor = Color(0xFFFFFFFF)
    ),
    BankPreset(
        id = "vtb",
        shortName = "ВТБ",
        defaultTitle = "Карта для жизни",
        gradient = listOf(Color(0xFF0A2896), Color(0xFF0052CC), Color(0xFF0077FF)),
        accentColor = Color(0xFF5AC8FA)
    ),
    BankPreset(
        id = "ozon",
        shortName = "Ozon",
        defaultTitle = "Ozon Карта",
        gradient = listOf(Color(0xFF005BFF), Color(0xFF003EC9), Color(0xFF1A1F71)),
        accentColor = Color(0xFF38EF7D)
    ),
    BankPreset(
        id = "yandex",
        shortName = "Яндекс",
        defaultTitle = "Карта Пэй",
        gradient = listOf(Color(0xFF251A38), Color(0xFF472566), Color(0xFF7B2CBF)),
        accentColor = Color(0xFFFFCC00)
    )
)

data class WalletCard(
    val title: String,
    val last4: String,
    val bankIndex: Int
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        disableWindowTransition()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        triggerHaptic()

        setContent {
            WalletOverlayScreen(
                onDismiss = {
                    finishAndRemoveTask()
                    disableWindowTransition()
                }
            )
        }
    }

    private fun disableWindowTransition() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    private fun triggerHaptic() {
        val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibrator?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(25)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WalletOverlayScreen(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var cards by remember { mutableStateOf(loadCards(context)) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }

    var isVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        isVisible = true
    }

    LaunchedEffect(showAddDialog, editingIndex) {
        if (!showAddDialog && editingIndex == null) {
            delay(25000)
            onDismiss()
        }
    }

    // Физика вылета как в Samsung Wallet (с лёгким поворотом и масштабом)
    val slideProgress by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = 380f
        ),
        label = "samsung_wallet_fly"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "nfc_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val pagerState = rememberPagerState(pageCount = { cards.size })

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onDismiss() }
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (dragAmount > 35f) onDismiss()
                }
            },
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val inv = 1f - slideProgress
                    translationY = inv * 620f
                    translationX = -inv * 70f
                    rotationZ = -inv * 13f
                    scaleX = 0.84f + 0.16f * slideProgress
                    scaleY = 0.84f + 0.16f * slideProgress
                    alpha = slideProgress.coerceIn(0f, 1f)
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
                .padding(bottom = 115.dp, top = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = Color(0xFF1C1C1E).copy(alpha = 0.92f),
                shape = CircleShape,
                shadowElevation = 8.dp,
                modifier = Modifier.padding(bottom = 18.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .scale(pulseScale)
                                .clip(CircleShape)
                                .background(Color(0xFF38EF7D).copy(alpha = 0.35f))
                        )
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF38EF7D))
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Подносите к терминалу",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            HorizontalPager(
                state = pagerState,
                contentPadding = PaddingValues(horizontal = 28.dp),
                pageSpacing = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(215.dp)
            ) { page ->
                if (page < cards.size) {
                    BankCardView(
                        card = cards[page],
                        onEditClick = { editingIndex = page }
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (cards.isNotEmpty()) {
                    Button(
                        onClick = { editingIndex = pagerState.currentPage },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF1C1C1E).copy(alpha = 0.92f)
                        ),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text("Изменить", color = Color.White, fontSize = 12.sp)
                    }
                }

                Button(
                    onClick = { showAddDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1C1C1E).copy(alpha = 0.92f)
                    ),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text("+ Карта", color = Color.White, fontSize = 12.sp)
                }
            }
        }

        if (showAddDialog) {
            CardEditorDialog(
                dialogTitle = "Новая карта",
                initialCard = null,
                canDelete = false,
                onDismiss = { showAddDialog = false },
                onSave = { newCard ->
                    val updated = cards + newCard
                    cards = updated
                    saveCards(context, updated)
                    showAddDialog = false
                },
                onDelete = {}
            )
        }

        editingIndex?.let { idx ->
            if (idx in cards.indices) {
                CardEditorDialog(
                    dialogTitle = "Редактировать карту",
                    initialCard = cards[idx],
                    canDelete = cards.size > 1,
                    onDismiss = { editingIndex = null },
                    onSave = { editedCard ->
                        val updated = cards.toMutableList().apply { set(idx, editedCard) }
                        cards = updated
                        saveCards(context, updated)
                        editingIndex = null
                    },
                    onDelete = {
                        val updated = cards.toMutableList().apply { removeAt(idx) }
                        cards = updated
                        saveCards(context, updated)
                        editingIndex = null
                    }
                )
            }
        }
    }
}

@Composable
fun BankCardView(card: WalletCard, onEditClick: () -> Unit) {
    val preset = BankPresets[card.bankIndex % BankPresets.size]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .shadow(18.dp, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(preset.gradient))
            .clickable { onEditClick() }
    ) {
        if (preset.id == "sber") {
            // Фирменный дизайн Сбера как в Мир Pay (водяной знак СБЕР + капсула номера)
            SberCardDesign(card)
        } else {
            // Фирменный дизайн остальных банков (Т-Банк, Альфа, ВТБ, Ozon, Яндекс)
            StandardBankCardDesign(card, preset)
        }
    }
}

@Composable
fun SberCardDesign(card: WalletCard) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Полупрозрачная галочка Сбера и крупная надпись СБЕР на фоне
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 16.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Canvas(modifier = Modifier.size(56.dp)) {
                val stroke = 7.dp.toPx()
                drawArc(
                    color = Color.White.copy(alpha = 0.22f),
                    startAngle = -35f,
                    sweepAngle = 310f,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.28f),
                    start = Offset(size.width * 0.28f, size.height * 0.50f),
                    end = Offset(size.width * 0.48f, size.height * 0.68f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.28f),
                    start = Offset(size.width * 0.48f, size.height * 0.68f),
                    end = Offset(size.width * 0.85f, size.height * 0.26f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "СБЕР",
                color = Color.White.copy(alpha = 0.24f),
                fontSize = 46.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp
            )
        }

        // Тёмная капсула с последними 4 цифрами слева внизу
        Surface(
            color = Color(0xFF14331C).copy(alpha = 0.78f),
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 20.dp, bottom = 20.dp)
        ) {
            Text(
                text = "••${card.last4}",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
            )
        }

        // Крупный белый логотип МИР справа внизу
        Text(
            text = "МИР",
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.sp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 22.dp, bottom = 18.dp)
        )
    }
}

@Composable
fun StandardBankCardDesign(card: WalletCard, preset: BankPreset) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = preset.accentColor,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = preset.shortName.take(1),
                            color = if (preset.id == "tbank" || preset.id == "yandex") Color.Black else Color(0xFF111111),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = card.title,
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = preset.shortName.uppercase(),
                color = preset.accentColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp
            )
        }

        Box(
            modifier = Modifier
                .width(44.dp)
                .height(32.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFFE5C158).copy(alpha = 0.85f))
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = "••••  ••••  ••••  ${card.last4}",
                color = Color.White,
                fontSize = 18.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "МИР",
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 17.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}

@Composable
fun CardEditorDialog(
    dialogTitle: String,
    initialCard: WalletCard?,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onSave: (WalletCard) -> Unit,
    onDelete: () -> Unit
) {
    var selectedBank by remember { mutableIntStateOf(initialCard?.bankIndex ?: 0) }
    var title by remember { mutableStateOf(initialCard?.title ?: BankPresets[0].defaultTitle) }
    var last4 by remember { mutableStateOf(initialCard?.last4 ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1C1E),
        title = { Text(dialogTitle, color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Выберите банк:", color = Color.LightGray, fontSize = 12.sp)

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(BankPresets) { index, bank ->
                        val isSelected = selectedBank == index
                        Surface(
                            color = if (isSelected) Color(0xFF2C2C2E) else Color(0xFF141416),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) bank.accentColor else Color(0xFF333336),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    selectedBank = index
                                    title = bank.defaultTitle
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(bank.gradient))
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = bank.shortName,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Название карты", color = Color.LightGray) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )
                OutlinedTextField(
                    value = last4,
                    onValueChange = { if (it.length <= 4) last4 = it.filter { c -> c.isDigit() } },
                    label = { Text("Последние 4 цифры", color = Color.LightGray) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    )
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (canDelete) {
                    TextButton(onClick = onDelete) {
                        Text("Удалить", color = Color(0xFFFF5252))
                    }
                }
                TextButton(onClick = {
                    if (title.isNotBlank() && last4.length == 4) {
                        onSave(WalletCard(title.trim(), last4, selectedBank))
                    }
                }) {
                    Text("Сохранить", color = Color(0xFF38EF7D))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = Color.Gray)
            }
        }
    )
}

fun saveCards(context: Context, cards: List<WalletCard>) {
    val array = JSONArray()
    cards.forEach {
        val obj = JSONObject().apply {
            put("title", it.title)
            put("last4", it.last4)
            put("bank", it.bankIndex)
        }
        array.put(obj)
    }
    context.getSharedPreferences("wallet_prefs", Context.MODE_PRIVATE)
        .edit().putString("cards", array.toString()).apply()
}

fun loadCards(context: Context): List<WalletCard> {
    val raw = context.getSharedPreferences("wallet_prefs", Context.MODE_PRIVATE)
        .getString("cards", null)
    if (raw == null) {
        return listOf(WalletCard("СберКарта", "1246", 0))
    }
    val array = JSONArray(raw)
    return List(array.length()) { i ->
        val obj = array.getJSONObject(i)
        WalletCard(
            title = obj.getString("title"),
            last4 = obj.getString("last4"),
            bankIndex = obj.optInt("bank", obj.optInt("color", 0))
        )
    }
}
