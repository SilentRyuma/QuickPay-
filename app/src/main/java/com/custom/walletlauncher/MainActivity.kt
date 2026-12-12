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
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

data class WalletCard(
    val title: String,
    val last4: String,
    val colorIndex: Int
)

val CardGradients = listOf(
    listOf(Color(0xFF141E30), Color(0xFF243B55)),
    listOf(Color(0xFF0F2027), Color(0xFF203A43), Color(0xFF2C5364)),
    listOf(Color(0xFF1D4350), Color(0xFFA43931)),
    listOf(Color(0xFF11998E), Color(0xFF38EF7D)),
    listOf(Color(0xFF232526), Color(0xFF414345)),
    listOf(Color(0xFF373B44), Color(0xFF4286f4))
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

    val slideProgress by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.8f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "wallet_slide"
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
                    translationY = (1f - slideProgress) * 900f
                    alpha = slideProgress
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
    val colors = CardGradients[card.colorIndex % CardGradients.size]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .shadow(18.dp, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(colors))
            .clickable { onEditClick() }
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = card.title,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "MIR",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.5.sp
                )
            }

            Box(
                modifier = Modifier
                    .width(44.dp)
                    .height(32.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFFFFD700).copy(alpha = 0.75f))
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
                    text = "NFC",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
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
    var title by remember { mutableStateOf(initialCard?.title ?: "") }
    var last4 by remember { mutableStateOf(initialCard?.last4 ?: "") }
    var selectedColor by remember { mutableIntStateOf(initialCard?.colorIndex ?: 0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1C1E),
        title = { Text(dialogTitle, color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Название (напр. Сбер / Т-Банк)", color = Color.LightGray) },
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
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CardGradients.forEachIndexed { index, grad ->
                        val isSelected = selectedColor == index
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(grad))
                                .then(
                                    if (isSelected) Modifier.border(2.dp, Color.White, CircleShape)
                                    else Modifier
                                )
                                .clickable { selectedColor = index }
                        )
                    }
                }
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
                        onSave(WalletCard(title.trim(), last4, selectedColor))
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
            put("color", it.colorIndex)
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
        return listOf(WalletCard("Основная Мир", "4821", 3))
    }
    val array = JSONArray(raw)
    return List(array.length()) { i ->
        val obj = array.getJSONObject(i)
        WalletCard(
            title = obj.getString("title"),
            last4 = obj.getString("last4"),
            colorIndex = obj.getInt("color")
        )
    }
}
