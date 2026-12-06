package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.preferences.ThemePolarity
import com.example.domain.engine.AdvisorEngine
import com.example.domain.engine.HouseholdPictureEngine
import com.example.domain.engine.PreferredCurrency
import com.example.domain.engine.PropertyUnderwritingEngine
import com.example.ui.components.DisclosureFooter
import com.example.ui.components.EtchedSectionHeader
import com.example.ui.components.MachinedPlate
import com.example.ui.components.RecessedWell
import com.example.ui.components.SegmentedSelector
import com.example.ui.components.SignalTone
import com.example.ui.components.StatusReadoutPill
import com.example.ui.state.AppDestination
import com.example.ui.state.FiduciaryViewModel
import com.example.ui.theme.LocalAuctumTokens

@Composable
fun PortalScreen(
    viewModel: FiduciaryViewModel,
    onNavigate: (AppDestination) -> Unit
) {
    val tokens = LocalAuctumTokens.current
    val polarity by viewModel.polarity.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val verdictFilter by viewModel.portalVerdictFilter.collectAsStateWithLifecycle()
    val surfaceFilter by viewModel.portalSurfaceFilter.collectAsStateWithLifecycle()

    val filteredCapabilities = AdvisorEngine.CAPABILITIES.filter { item ->
        (verdictFilter == "All" || item.verdict.equals(verdictFilter, ignoreCase = true)) &&
            (surfaceFilter == "All" || item.targets.any { it.equals(surfaceFilter, ignoreCase = true) })
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Machined Board Card
        item {
            MachinedPlate(accentRim = true) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(136.dp)
                        .clip(RoundedCornerShape(10.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_portal_hero_1796264965024),
                        contentDescription = "Machined circuit board substrate banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0x66050D1B),
                                        Color(0xE6050D1B)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(14.dp)
                    ) {
                        Text(
                            text = "FIDUCIARY OS · AUCTUM ECOSYSTEM",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFE0B86B)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "One planning record across four lenses",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color(0xFFEEF4FF)
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "A household plan, an advisor's compliance queue, a property's debt coverage ratio, and deterministic planning math share one transparent record.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.ink2
                )

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "SURFACE FINISH POLARITY",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.muted
                )
                Spacer(Modifier.height(6.dp))
                SegmentedSelector(
                    options = ThemePolarity.entries,
                    selected = polarity,
                    labelOf = { it.label },
                    onSelect = viewModel::setPolarity,
                    tagPrefix = "polarity"
                )

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "PREFERRED CURRENCY",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.muted
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PreferredCurrency.entries.forEach { option ->
                        FilterChip(
                            selected = currency == option,
                            onClick = { viewModel.setCurrency(option) },
                            label = { Text("${option.code} (${option.symbol})") },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("portal_currency_${option.code}")
                        )
                    }
                }
            }
        }

        // Board Summary Wells
        item {
            EtchedSectionHeader(
                index = "01",
                title = "Board & Engine Health",
                subtitle = "On-device deterministic engines; no live bank, carrier, or trading feeds connected."
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RecessedWell(
                    label = "Household Engine",
                    value = "v1.0.0",
                    receipt = HouseholdPictureEngine.ENGINE_VERSION,
                    modifier = Modifier.weight(1f),
                    valueColor = tokens.ok
                )
                RecessedWell(
                    label = "Insights Engine",
                    value = "v1.0.0",
                    receipt = PropertyUnderwritingEngine.ENGINE_VERSION,
                    modifier = Modifier.weight(1f),
                    valueColor = tokens.accent
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusReadoutPill("Offline-First · Current", SignalTone.OK)
                StatusReadoutPill("Illustrative Model", SignalTone.ILLUSTRATIVE)
            }
        }

        // Surfaces Navigation Cards
        item {
            EtchedSectionHeader(
                index = "02",
                title = "Ecosystem Surfaces",
                subtitle = "Open any persona lens directly."
            )
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SurfaceLaunchCard(
                    title = "Financial Goals & Gemini Tips",
                    subtitle = "Define target amounts & dates, track circular/bar progress manually, and get personalized Gemini tips.",
                    tag = "Goal Planner",
                    icon = Icons.Outlined.Flag,
                    testTag = "portal_card_goals",
                    onClick = { onNavigate(AppDestination.GOALS) }
                )
                SurfaceLaunchCard(
                    title = "Household Picture",
                    subtitle = "Net worth, savings rate, 3 movements, tax window, and DataStore-backed inputs.",
                    tag = "B2C Workspace",
                    icon = Icons.Outlined.AccountBalance,
                    testTag = "portal_card_household",
                    onClick = { onNavigate(AppDestination.HOUSEHOLD) }
                )
                SurfaceLaunchCard(
                    title = "AUCTUM.Insights Studio",
                    subtitle = "Property underwriting, 4 seeded deals, renovation levers, 10-yr projection & DSCR grid.",
                    tag = "Property Studio",
                    icon = Icons.Outlined.Apartment,
                    testTag = "portal_card_insights",
                    onClick = { onNavigate(AppDestination.INSIGHTS) }
                )
                SurfaceLaunchCard(
                    title = "Planning Calculators & Next Steps",
                    subtitle = "Horizon, annuity, protection, 2024 federal tax brackets & 6-stage action workflow.",
                    tag = "Tools + Workflow",
                    icon = Icons.Outlined.Calculate,
                    testTag = "portal_card_planning",
                    onClick = { onNavigate(AppDestination.PLANNING) }
                )
                SurfaceLaunchCard(
                    title = "Advisor Command Center",
                    subtitle = "FiduciaryOSGuard PII redaction, 10,000-bps SHAP attribution, CRM book & regime Monte Carlo.",
                    tag = "B2B Command",
                    icon = Icons.Outlined.Shield,
                    testTag = "portal_card_advisor",
                    onClick = { onNavigate(AppDestination.ADVISOR) }
                )
            }
        }

        // Value Map Filter Header
        item {
            EtchedSectionHeader(
                index = "03",
                title = "Capability Value Map",
                subtitle = "${filteredCapabilities.size} of ${AdvisorEngine.CAPABILITIES.size} capabilities shown"
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("All", "Adopt", "Pilot", "Defer").forEach { v ->
                    FilterChip(
                        selected = verdictFilter == v,
                        onClick = { viewModel.setPortalVerdictFilter(v) },
                        label = { Text(v) },
                        modifier = Modifier.testTag("vm_verdict_$v")
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("All", "Household", "Insights", "Advisor", "Portal").forEach { s ->
                    FilterChip(
                        selected = surfaceFilter == s,
                        onClick = { viewModel.setPortalSurfaceFilter(s) },
                        label = { Text(s) },
                        modifier = Modifier.testTag("vm_surface_$s")
                    )
                }
            }
        }

        items(filteredCapabilities, key = { it.id }) { cap ->
            MachinedPlate {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${cap.wave} · ${cap.targets.joinToString(" · ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.gold
                    )
                    StatusReadoutPill(
                        label = if (cap.implemented) "Shipped · ${cap.verdict}" else cap.verdict,
                        tone = if (cap.implemented) SignalTone.OK else SignalTone.WARN
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = cap.capability,
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.ink
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = cap.unlocks,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.ink2
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Source: ${cap.source}",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.muted
                )
            }
        }

        item {
            DisclosureFooter(stringResource(R.string.disclosure_banner))
        }
    }
}

@Composable
private fun SurfaceLaunchCard(
    title: String,
    subtitle: String,
    tag: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    val tokens = LocalAuctumTokens.current
    MachinedPlate(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = tokens.accent,
                modifier = Modifier.padding(4.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tag.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.gold
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.ink
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.muted
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Open $title",
                tint = tokens.accent
            )
        }
    }
}
