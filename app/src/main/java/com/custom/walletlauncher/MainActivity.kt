package com.custom.walletlauncher

import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
    val colorIndex: Int,
    val targetPackage: String = "ru.nspk.mirpay"
)

val CardGradients = listOf(
    listOf(Color(0xFF141E30), Color(0xFF243B55)),
    listOf(Color(0xFF0F2027), Color(0xFF203A43), Color(0xFF2C5364)),
    listOf(Color(0xFF1D4350), Color(0xFFA43931)),
    listOf(Color(0xFF11998E), Color(0xFF38EF7D))
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        triggerHaptic()

        setContent {
            WalletOverlayScreen(
                onDismiss = { finishAndRemoveTask() }
            )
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
    var autoLaunchEnabled by remember { mutableStateOf(getAutoLaunchPref(context)) }

    var isVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        isVisible = true
    }

    val slideProgress by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "wallet_slide"
    )

    val pagerState = rememberPagerState(pageCount = { cards.size })
    LaunchedEffect(isVisible, autoLaunchEnabled, showAddDialog) {
        if (isVisible && autoLaunchEnabled && !showAddDialog && cards.isNotEmpty()) {
            delay(1400)
            launchPaymentApp(context, cards[pagerState.currentPage].targetPackage)
            onDismiss()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f * slideProgress))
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
                .padding(bottom = 48.dp, top = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = Color(0xFF1E1E1E).copy(alpha = 0.9f),
                shape = CircleShape,
                modifier = Modifier.padding(bottom = 24.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF38EF7D))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (autoLaunchEnabled) "Переход в Мир Pay..." else "Нажмите на карту для оплаты",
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
                val card = cards[page]
                BankCardView(
                    card = card,
                    onClick = {
                        launchPaymentApp(context, card.targetPackage)
                        onDismiss()
                    }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = autoLaunchEnabled,
                    onClick = {
                        autoLaunchEnabled = !autoLaunchEnabled
                        saveAutoLaunchPref(context, autoLaunchEnabled)
                    },
                    label = {
                        Text(
                            text = if (autoLaunchEnabled) "Авто-переход: ВКЛ" else "Авто-переход: ВЫКЛ",
                            color = Color.White,
                            fontSize = 12.sp
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color(0xFF252525),
                        selectedContainerColor = Color(0xFF11998E)
                    )
                )

                Button(
                    onClick = { showAddDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2C2C2E)),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text("+ Карта", color = Color.White, fontSize = 12.sp)
                }
            }
        }

        if (showAddDialog) {
            AddCardDialog(
                onDismiss = { showAddDialog = false },
                onAdd = { newCard ->
                    val updated = cards + newCard
                    cards = updated
                    saveCards(context, updated)
                    showAddDialog = false
                }
            )
        }
    }
}

@Composable
fun BankCardView(card: WalletCard, onClick: () -> Unit) {
    val colors = CardGradients[card.colorIndex % CardGradients.size]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .shadow(16.dp, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(colors))
            .clickable { onClick() }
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
                    text = "MIR PAY",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp,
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
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun AddCardDialog(onDismiss: () -> Unit, onAdd: (WalletCard) -> Unit) {
    var title by remember { mutableStateOf("") }
    var last4 by remember { mutableStateOf("") }
    var selectedColor by remember { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1C1E),
        title = { Text("Добавить карту", color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Название (напр. Сбер / Т-Банк)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = last4,
                    onValueChange = { if (it.length <= 4) last4 = it.filter { c -> c.isDigit() } },
                    label = { Text("Последние 4 цифры") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CardGradients.forEachIndexed { index, grad ->
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(grad))
                                .clickable { selectedColor = index }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (title.isNotBlank() && last4.length == 4) {
                    onAdd(WalletCard(title.trim(), last4, selectedColor))
                }
            }) {
                Text("Сохранить", color = Color(0xFF38EF7D))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = Color.Gray)
            }
        }
    )
}

fun launchPaymentApp(context: Context, packageName: String) {
    val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
    if (launchIntent != null) {
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
    } else {
        Toast.makeText(context, "Приложение $packageName не установлено", Toast.LENGTH_SHORT).show()
    }
}

fun saveCards(context: Context, cards: List<WalletCard>) {
    val array = JSONArray()
    cards.forEach {
        val obj = JSONObject().apply {
            put("title", it.title)
            put("last4", it.last4)
            put("color", it.colorIndex)
            put("pkg", it.targetPackage)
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
            colorIndex = obj.getInt("color"),
            targetPackage = obj.optString("pkg", "ru.nspk.mirpay")
        )
    }
}

fun saveAutoLaunchPref(context: Context, enabled: Boolean) {
    context.getSharedPreferences("wallet_prefs", Context.MODE_PRIVATE)
        .edit().putBoolean("auto_launch", enabled).apply()
}

fun getAutoLaunchPref(context: Context): Boolean {
    return context.getSharedPreferences("wallet_prefs", Context.MODE_PRIVATE)
        .getBoolean("auto_launch", false)
}
