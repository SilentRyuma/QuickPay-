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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
        gradient = listOf(Color(0xFF47C83E), Color(0xFF21A038), Color(0xFF148A3B)),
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
    val scope = rememberCoroutineScope()
    var cards by remember { mutableStateOf(loadCards(context)) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }

    val screenHeightPx = with(LocalDensity.current) {
        LocalConfiguration.current.screenHeightDp.dp.toPx()
    }

    val slideAnim = remember { Animatable(0f) }

    fun closeWithAnimation() {
        scope.launch {
            slideAnim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
            )
            onDismiss()
        }
    }

    LaunchedEffect(Unit) {
        slideAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 360, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
        )
    }

    LaunchedEffect(showAddDialog, editingIndex) {
        if (!showAddDialog && editingIndex == null) {
            delay(25000)
            closeWithAnimation()
        }
    }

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
            ) { closeWithAnimation() }
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (dragAmount > 30f) closeWithAnimation()
                }
            },
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationY = (1f - slideAnim.value) * (screenHeightPx * 0.85f)
                    alpha = (slideAnim.value * 1.4f).coerceIn(0f, 1f)
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {}
                .padding(bottom = 380.dp, top = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = Color(0xFF1C1C1E).copy(alpha = 0.92f),
                shape = CircleShape,
                shadowElevation = 8.dp,
                modifier = Modifier.padding(bottom = 16.dp)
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
                contentPadding = PaddingValues(horizontal = 24.dp),
                pageSpacing = 16.dp,
                modifier = Modifier.fillMaxWidth()
            ) { page ->
                if (page < cards.size) {
                    BankCardView(
                        card = cards[page],
                        onEditClick = { editingIndex = page }
                    )
                }
            }
        }

        if (showAddDialog) {
            CardEditorDialog(
                dialogTitle = "Новая карта",
                initialCard = null,
                canDelete = false,
                showAddNewButton = false,
                onDismiss = { showAddDialog = false },
                onOpenAddNew = {},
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
                    dialogTitle = "Настройка карты",
                    initialCard = cards[idx],
                    canDelete = cards.size > 1,
                    showAddNewButton = true,
                    onDismiss = { editingIndex = null },
                    onOpenAddNew = {
                        editingIndex = null
                        showAddDialog = true
                    },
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
            .fillMaxWidth()
            .aspectRatio(1.586f)
            .shadow(20.dp, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(preset.gradient))
            .clickable { onEditClick() }
    ) {
        if (preset.id == "sber") {
            SberCardDesign(card)
        } else {
            StandardBankCardDesign(card, preset)
        }
    }
}

@Composable
fun SberCardDesign(card: WalletCard) {
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFB8F568).copy(alpha = 0.42f),
                            Color.Transparent
                        ),
                        center = Offset(780f, 60f),
                        radius = 520f
                    )
                )
        )

        Canvas(
            modifier = Modifier
                .size(116.dp)
                .offset(x = 6.dp, y = (-16).dp)
        ) {
            val stroke = 14.dp.toPx()
            drawArc(
                color = Color(0xFF136828).copy(alpha = 0.34f),
                startAngle = -32f,
                sweepAngle = 304f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawLine(
                color = Color(0xFF136828).copy(alpha = 0.36f),
                start = Offset(size.width * 0.27f, size.height * 0.50f),
                end = Offset(size.width * 0.48f, size.height * 0.69f),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFF136828).copy(alpha = 0.36f),
                start = Offset(size.width * 0.48f, size.height * 0.69f),
                end = Offset(size.width * 0.88f, size.height * 0.25f),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }

        Text(
            text = "СБЕР",
            color = Color.White.copy(alpha = 0.22f),
            fontSize = 86.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.sp,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 132.dp, top = 6.dp)
        )

        Surface(
            color = Color(0xFF183620).copy(alpha = 0.85f),
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 20.dp, bottom = 20.dp)
        ) {
            Text(
                text = "••${card.last4}",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }

        Text(
            text = "МИР",
            color = Color.White,
            fontSize = 32.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.sp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 22.dp, bottom = 16.dp)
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
    showAddNewButton: Boolean,
    onDismiss: () -> Unit,
    onOpenAddNew: () -> Unit,
    onSave: (WalletCard) -> Unit,
    onDelete: () -> Unit
) {
    var selectedBank by remember { mutableIntStateOf(initialCard?.bankIndex ?: 0) }
    var title by remember { mutableStateOf(initialCard?.title ?: BankPresets[0].defaultTitle) }
    var last4 by remember { mutableStateOf(initialCard?.last4 ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1C1E),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(dialogTitle, color = Color.White, fontSize = 18.sp)
                if (showAddNewButton) {
                    TextButton(
                        onClick = onOpenAddNew,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("+ Новая карта", color = Color(0xFF38EF7D), fontSize = 13.sp)
                    }
                }
            }
        },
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
