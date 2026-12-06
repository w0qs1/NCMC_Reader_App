package com.w0qs1.ncmcreader.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.w0qs1.ncmcreader.data.NcmcCard
import com.w0qs1.ncmcreader.data.NcmcDatabaseHelper
import com.w0qs1.ncmcreader.ui.theme.NCMCReaderTheme
import java.util.Locale

class WidgetConfigureActivity : ComponentActivity() {

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setResult(RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val dbHelper = NcmcDatabaseHelper(this)
        val cards = dbHelper.getAllCards()

        // Load existing saved preferences if re-configuring an existing widget
        val prefs = getSharedPreferences("com.w0qs1.ncmcreader.widget.NcmcCardWidgetProvider",
            MODE_PRIVATE
        )
        val initialPan = prefs.getString("card_pan_$appWidgetId", cards.firstOrNull()?.pan ?: "") ?: (cards.firstOrNull()?.pan ?: "")
        val initialColorInt = prefs.getInt("bg_color_$appWidgetId", android.graphics.Color.parseColor("#2D3142"))

        val initialColor = Color(initialColorInt)
        val initialAlpha = if (initialColorInt == 0 || initialColor == Color.Transparent) 0f else initialColor.alpha
        val initialBaseColor = if (initialColorInt == 0 || initialColor == Color.Transparent) Color.Transparent else initialColor.copy(alpha = 1.0f)

        setContent {
            NCMCReaderTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    WidgetConfigureScreen(
                        cards = cards,
                        initialPan = initialPan,
                        initialBaseColor = initialBaseColor,
                        initialAlpha = initialAlpha,
                        onConfigureFinished = { selectedPan, bgColorArgb ->
                            NcmcCardWidgetProvider.saveWidgetPrefs(
                                this,
                                appWidgetId,
                                selectedPan,
                                bgColorArgb
                            )

                            val appWidgetManager = AppWidgetManager.getInstance(this)
                            NcmcCardWidgetProvider.updateWidget(
                                this,
                                appWidgetManager,
                                appWidgetId
                            )

                            val resultValue = Intent().apply {
                                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                            }
                            setResult(RESULT_OK, resultValue)
                            finish()
                        },
                        onCancel = {
                            finish()
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetConfigureScreen(
    cards: List<NcmcCard>,
    initialPan: String,
    initialBaseColor: Color,
    initialAlpha: Float,
    onConfigureFinished: (String, Int) -> Unit,
    onCancel: () -> Unit
) {
    var selectedPan by remember { mutableStateOf(initialPan.ifEmpty { cards.firstOrNull()?.pan ?: "" }) }
    var selectedBaseColor by remember { mutableStateOf(initialBaseColor) }
    var alpha by remember { mutableStateOf(initialAlpha) }

    val presetColors = listOf(
        Color(0xFF2D3142) to "Default Dark",
        Color(0xFF1E293B) to "Slate Dark",
        Color(0xFF0F172A) to "Navy Dark",
        Color(0xFF1E3A8A) to "Blue",
        Color(0xFF4C1D95) to "Purple",
        Color(0xFF0F766E) to "Teal",
        Color(0xFF991B1B) to "Red",
        Color(0xFF14532D) to "Green",
        Color(0xFFFFFFFF) to "White",
        Color(0xFF000000) to "Black",
        Color.Transparent to "Fully Transparent"
    )

    val finalColor = if (selectedBaseColor == Color.Transparent) {
        Color.Transparent
    } else {
        selectedBaseColor.copy(alpha = alpha)
    }

    val selectedCard = cards.find { it.pan == selectedPan }

    val luminance = 0.299f * selectedBaseColor.red + 0.587f * selectedBaseColor.green + 0.114f * selectedBaseColor.blue

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Configure NCMC Widget") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Live Preview",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            // Live Preview Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(finalColor)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(24.dp))
                    .padding(16.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = selectedCard?.cardTitle?.ifEmpty { "RuPay NCMC Card" } ?: "RuPay NCMC Card",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (alpha > 0.5f && luminance < 0.5f) Color(0xFFB0B0B0) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val last4 = if ((selectedCard?.pan?.length ?: 0) >= 4) selectedCard!!.pan.takeLast(4) else (selectedCard?.pan ?: "1234")
                    Text(
                        text = "•••• $last4",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (luminance < 0.5f) Color.White else Color.Black
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "BALANCE",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (luminance < 0.5f) Color(0xFF909090) else Color.DarkGray
                        )
                        Text(
                            text = if (selectedCard != null) String.format(Locale.ROOT, "₹ %.2f", selectedCard.currentBalance) else "₹ 0.00",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF4CAF50)
                        )
                    }
                }
            }

            Text(
                text = "Select Card",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            if (cards.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Text(
                        text = "No saved cards found. Please scan an NCMC card in the app first.",
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(cards) { card ->
                        val isSelected = card.pan == selectedPan
                        val cardLast4 = if (card.pan.length >= 4) card.pan.takeLast(4) else card.pan
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedPan = card.pan },
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .padding(12.dp)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = card.cardTitle.ifEmpty { "RuPay NCMC Card" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "•••• $cardLast4",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Text(
                                    text = String.format(Locale.ROOT, "₹ %.2f", card.currentBalance),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = "Background Color",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            // Preset Colors Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presetColors.take(6).forEach { (color, _) ->
                    val isSelected = selectedBaseColor == color
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(if (color == Color.Transparent) Color.LightGray else color)
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Gray,
                                shape = CircleShape
                            )
                            .clickable {
                                selectedBaseColor = color
                                if (color == Color.Transparent) alpha = 0f
                                else if (alpha == 0f) alpha = 1.0f
                            }
                    )
                }
            }

            // Opacity Slider
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Opacity / Transparency", style = MaterialTheme.typography.bodySmall)
                    Text("${(alpha * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = alpha,
                    onValueChange = { alpha = it },
                    valueRange = 0f..1f,
                    enabled = selectedBaseColor != Color.Transparent
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(onClick = onCancel) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        onConfigureFinished(selectedPan, finalColor.toArgb())
                    },
                    enabled = cards.isNotEmpty() && selectedPan.isNotEmpty()
                ) {
                    Text("Save Widget")
                }
            }
        }
    }
}
