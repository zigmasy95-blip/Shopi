package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.StoreSource
import com.example.ui.StoreInsight
import com.example.ui.StoreRankingMode
import com.example.ui.theme.AmberHighlight
import com.example.ui.theme.DeepPetrol
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StoreGoogle
import java.util.Locale

/**
 * تبويب المواقع الأكثر استخداماً وتوفيراً:
 * يعرض تصنيفاً ذكياً للمتاجر العالمية ومقارنة Google Shopping
 * بناءً على متوسط نسبة التوفير الفعلية، الأسعار الابتدائية، إجمالي الطلبات، وزيارات المستخدم.
 */
@Composable
fun TopStoresView(
    insights: List<StoreInsight>,
    rankingMode: StoreRankingMode,
    onRankingModeChanged: (StoreRankingMode) -> Unit,
    onBrowseStoreProducts: (StoreSource) -> Unit,
    onVisitStoreWebsite: (StoreSource) -> Unit,
    onOpenGoogleShopping: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 920.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "top_stores_banner") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = DeepPetrol,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        StoreGoogle.copy(alpha = 0.85f),
                                        DeepPetrol,
                                    )
                                )
                            )
                            .padding(16.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TravelExplore,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = "المواقع الأكثر استخداماً وتوفيراً",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                )
                            }
                            Text(
                                text = "مقارنة حية لأفضل منصات التسوق حسب نسبة الخصم المتوسطة، أقل الأسعار، وحجم الطلبات، مع ربط مباشر بمحرك Google Shopping.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f),
                            )
                            Button(
                                onClick = onOpenGoogleShopping,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = StoreGoogle,
                                ),
                                modifier = Modifier.testTag("top_stores_google_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TravelExplore,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "افتح Google Shopping للمقارنة الشاملة",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "ranking_mode_toggle") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StoreRankingMode.entries.forEach { mode ->
                        FilterChip(
                            selected = rankingMode == mode,
                            onClick = { onRankingModeChanged(mode) },
                            label = { Text(mode.label) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (mode == StoreRankingMode.MOST_SAVING) {
                                        Icons.Rounded.Savings
                                    } else {
                                        Icons.Rounded.TrendingUp
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp),
                                )
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("ranking_chip_${mode.name.lowercase()}"),
                        )
                    }
                }
            }

            itemsIndexed(insights, key = { _, item -> item.store.name }) { index, insight ->
                StoreInsightCard(
                    rank = index + 1,
                    insight = insight,
                    rankingMode = rankingMode,
                    onBrowseProducts = { onBrowseStoreProducts(insight.store) },
                    onVisitWebsite = { onVisitStoreWebsite(insight.store) },
                )
            }
        }
    }
}

@Composable
private fun StoreInsightCard(
    rank: Int,
    insight: StoreInsight,
    rankingMode: StoreRankingMode,
    onBrowseProducts: () -> Unit,
    onVisitWebsite: () -> Unit,
) {
    val store = insight.store
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("store_insight_card_${store.name.lowercase()}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (rank == 1) 1.5.dp else 1.dp,
            color = if (rank == 1) store.brandColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (rank == 1) 2.dp else 1.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(store.brandColor),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "#$rank",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Column {
                        Text(
                            text = store.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${insight.productCount} منتج فريد متاح",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Surface(
                    color = if (rankingMode == StoreRankingMode.MOST_SAVING) {
                        EmeraldSuccess.copy(alpha = 0.14f)
                    } else {
                        store.brandColor.copy(alpha = 0.14f)
                    },
                    shape = RoundedCornerShape(50),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalOffer,
                            contentDescription = null,
                            tint = if (rankingMode == StoreRankingMode.MOST_SAVING) EmeraldSuccess else store.brandColor,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (rankingMode == StoreRankingMode.MOST_SAVING) {
                                "توفير حتى ${insight.avgSavingsPercent}%"
                            } else {
                                formatSalesCount(insight.totalSales)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (rankingMode == StoreRankingMode.MOST_SAVING) EmeraldSuccess else store.brandColor,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Text(
                text = store.summaryArabic,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricPill(
                    label = "متوسط التوفير",
                    value = "${insight.avgSavingsPercent}%",
                    modifier = Modifier.weight(1f),
                )
                MetricPill(
                    label = "يبدأ من",
                    value = formatPrice(insight.lowestPrice, "USD"),
                    modifier = Modifier.weight(1f),
                )
                MetricPill(
                    label = "التقييم",
                    value = "${String.format(Locale.US, "%.1f", insight.avgRating)} ★",
                    valueColor = AmberHighlight,
                    modifier = Modifier.weight(1f),
                )
            }

            if (insight.userVisits > 0) {
                Text(
                    text = "عدد زياراتك لهذا الموقع: ${insight.userVisits}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onBrowseProducts,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Storefront,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("عرض المنتجات", maxLines = 1)
                }

                Button(
                    onClick = onVisitWebsite,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = store.brandColor),
                ) {
                    Text("فتح الموقع", color = Color.White, maxLines = 1)
                    Spacer(modifier = Modifier.width(5.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = valueColor,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
