package com.permguard.security

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val BgDark = Color(0xFF0F141C)
val SurfaceCard = Color(0xFF18202F)
val SurfaceCardAlt = Color(0xFF202A3C)
val AccentTeal = Color(0xFF00E5FF)
val AccentGreen = Color(0xFF00E676)
val AccentRed = Color(0xFFFF5252)
val AccentOrange = Color(0xFFFFAB40)
val TextMuted = Color(0xFF90A4AE)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermGuardScreen(viewModel: PermGuardViewModel) {
    val state by viewModel.state.collectAsState()
    var selectedTab by remember { mutableStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var showOnlyDangerous by remember { mutableStateOf(true) }

    Scaffold(
        containerColor = BgDark,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🛡️", fontSize = 24.sp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                "PermGuard",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                            Text(
                                "Auditoría de Tráfico, Permisos y Datos Falsos",
                                color = AccentTeal,
                                fontSize = 11.sp
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.scanApps() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Escanear", tint = AccentTeal)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = SurfaceCard)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // ── BANNER DE ESTADO PRIVILEGIADO (SHIZUKU / ADB) ──
            ShizukuStatusBanner(
                status = state.shizukuStatus,
                onRequestPermission = { viewModel.requestShizukuPermission() },
                onRefresh = { viewModel.checkShizukuState() }
            )

            // ── TARJETA RESUMEN DE SEGURIDAD Y BOTÓN DE REVOCACIÓN TOTAL ──
            SecuritySummaryCard(
                totalRevoked = state.totalRevocationsCount,
                activeAppsWithPerms = state.apps.count { !it.isWhitelisted && it.activeDangerousCount > 0 },
                onRevokeAllNow = { viewModel.revokeAllBackgroundInactiveApps() },
                isPrivilegedReady = state.shizukuStatus == ShizukuStatus.READY_PRIVILEGED
            )

            // ── BUSCADOR Y FILTROS ──
            SearchBarRow(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                showOnlyDangerous = showOnlyDangerous,
                onToggleFilter = { showOnlyDangerous = !showOnlyDangerous }
            )

            // ── TABS: MONITOREADAS | EXCLUIDAS | ALERTAS | CAMUFLAJE ──
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = SurfaceCard,
                contentColor = AccentTeal
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Apps (${state.apps.count { !it.isWhitelisted }})", fontSize = 11.sp) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Seguras", fontSize = 11.sp) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("🚨 Alertas", fontSize = 11.sp)
                            if (state.recentAlerts.isNotEmpty()) {
                                Spacer(modifier = Modifier.width(3.dp))
                                Surface(
                                    color = AccentRed,
                                    shape = CircleShape
                                ) {
                                    Text(
                                        "${state.recentAlerts.size}",
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("🎭 Camuflaje", fontSize = 11.sp)
                            if (state.isLocationSpoofingActive) {
                                Spacer(modifier = Modifier.width(3.dp))
                                Surface(color = AccentGreen, shape = CircleShape) {
                                    Box(modifier = Modifier.size(6.dp))
                                }
                            }
                        }
                    }
                )
            }

            when (selectedTab) {
                3 -> {
                    // PESTAÑA DE CAMUFLAJE Y DATOS FALSOS
                    SpoofingControlPanel(
                        isSpoofingActive = state.isLocationSpoofingActive,
                        currentPreset = state.activeSpoofPreset,
                        onToggleSpoofing = { preset -> viewModel.toggleLocationSpoofing(preset) }
                    )
                }
                2 -> {
                    // PESTAÑA DE ALERTAS DE ESPIONAJE
                    AlertsHistoryView(recentAlerts = state.recentAlerts)
                }
                else -> {
                    // LISTA DE APLICACIONES MONITOREADAS O EN LISTA BLANCA
                    val filteredApps = state.apps.filter { app ->
                        val matchesTab = if (selectedTab == 0) !app.isWhitelisted else app.isWhitelisted
                        val matchesSearch = app.appName.contains(searchQuery, ignoreCase = true) ||
                                app.packageName.contains(searchQuery, ignoreCase = true)
                        val matchesPerm = if (showOnlyDangerous) app.activeDangerousCount > 0 else true
                        matchesTab && matchesSearch && matchesPerm
                    }

                    if (state.isLoading) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = AccentTeal)
                        }
                    } else if (filteredApps.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("🛡️", fontSize = 48.sp)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = if (selectedTab == 0) "¡Todo limpio! No hay apps con permisos abusivos."
                                    else "No hay aplicaciones en la lista blanca.",
                                    color = TextMuted,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredApps, key = { it.packageName }) { app ->
                                val destinations = state.inspectedAppDestinations[app.packageName]
                                AppSecurityCard(
                                    app = app,
                                    destinations = destinations,
                                    onRevokePermission = { perm -> viewModel.revokePermission(app.packageName, perm) },
                                    onGrantPermission = { perm -> viewModel.grantPermission(app.packageName, perm) },
                                    onRevokeAll = { viewModel.revokeAllFromApp(app.packageName) },
                                    onToggleWhitelist = { viewModel.toggleWhitelist(app.packageName) },
                                    onOpenSettings = { viewModel.openSettings(app.packageName) },
                                    onInspectTraffic = { viewModel.inspectAppTraffic(app.packageName) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SpoofingControlPanel(
    isSpoofingActive: Boolean,
    currentPreset: SpoofPreset,
    onToggleSpoofing: (SpoofPreset) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (isSpoofingActive) Color(0xFF00382B) else SurfaceCard
            ),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isSpoofingActive) "🛰️ Camuflaje Activo" else "🎭 Camuflaje Inactivo", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (isSpoofingActive) AccentGreen else Color.White)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isSpoofingActive) "Las apps que intenten leer tu ubicación (como inDrive o redes sociales) recibirán coordenadas falsas de: ${currentPreset.title}."
                    else "Activa una ubicación señuelo para engañar a los rastreadores y apps de transporte sin que sepan dónde estás.",
                    color = TextMuted,
                    fontSize = 12.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text("Elige una ubicación señuelo (datos falsos):", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Spacer(modifier = Modifier.height(8.dp))

        SpoofPreset.entries.forEach { preset ->
            val isSelected = isSpoofingActive && currentPreset == preset
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clickable { onToggleSpoofing(preset) },
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) AccentTeal.copy(alpha = 0.2f) else SurfaceCard
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(preset.title, color = if (isSelected) AccentTeal else Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(preset.description, color = TextMuted, fontSize = 11.sp)
                    }
                    Button(
                        onClick = { onToggleSpoofing(preset) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSelected) AccentRed else AccentTeal
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(if (isSelected) "APAGAR" else "ACTIVAR", fontSize = 11.sp, color = if (isSelected) Color.White else BgDark, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun AlertsHistoryView(recentAlerts: List<SensorAbuseAlert>) {
    if (recentAlerts.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🛡️", fontSize = 48.sp)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    "No se han detectado intentos de espionaje recientes.",
                    color = TextMuted,
                    fontSize = 14.sp
                )
                Text(
                    "Tu ubicación, micrófono y cámara están protegidos.",
                    color = AccentGreen,
                    fontSize = 12.sp
                )
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(recentAlerts) { alert ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(alert.permission.icon, fontSize = 28.sp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🚨 ${alert.appName}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "Intentó acceder a: ${alert.permission.displayName} en segundo plano",
                                color = AccentOrange,
                                fontSize = 12.sp
                            )
                            Text(
                                text = if (alert.isAutoRevoked) "✅ Neutralizado: Permiso revocado automáticamente"
                                else "⚠️ Requiere revocación manual",
                                color = if (alert.isAutoRevoked) AccentGreen else AccentRed,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ShizukuStatusBanner(
    status: ShizukuStatus,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit
) {
    val (bgColor, textColor, text, actionText, action) = when (status) {
        ShizukuStatus.READY_PRIVILEGED -> Quintuple(
            Color(0xFF00332A),
            AccentGreen,
            "⚡ Modo Privilegiado Activo (Revocación 100% Automática y Silenciosa)",
            null,
            null
        )
        ShizukuStatus.WAITING_PERMISSION -> Quintuple(
            Color(0xFF3E2723),
            AccentOrange,
            "⚠️ Shizuku detectado pero requiere autorización.",
            "AUTORIZAR",
            onRequestPermission
        )
        ShizukuStatus.PERMISSION_DENIED -> Quintuple(
            Color(0xFF311B1B),
            AccentRed,
            "❌ Permiso denegado en Shizuku.",
            "REINTENTAR",
            onRequestPermission
        )
        ShizukuStatus.STOPPED, ShizukuStatus.NOT_INSTALLED -> Quintuple(
            Color(0xFF1E2838),
            TextMuted,
            "💡 Modo Asistente: Para revocación 100% automática, inicia Shizuku en tu teléfono.",
            "VERIFICAR",
            onRefresh
        )
    }

    Surface(
        color = bgColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = text,
                color = textColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            if (actionText != null && action != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = action,
                    colors = ButtonDefaults.buttonColors(containerColor = textColor),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(actionText, color = BgDark, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun SecuritySummaryCard(
    totalRevoked: Int,
    activeAppsWithPerms: Int,
    onRevokeAllNow: () -> Unit,
    isPrivilegedReady: Boolean
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(14.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Apps con Sensores Activos: $activeAppsWithPerms",
                    color = if (activeAppsWithPerms > 0) AccentOrange else AccentGreen,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Total de accesos revocados: $totalRevoked",
                    color = TextMuted,
                    fontSize = 12.sp
                )
            }

            Button(
                onClick = onRevokeAllNow,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isPrivilegedReady) AccentRed else SurfaceCardAlt
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = if (isPrivilegedReady) "🔒 QUITAR A TODAS" else "🛡️ REVISAR AHORA",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun SearchBarRow(
    query: String,
    onQueryChange: (String) -> Unit,
    showOnlyDangerous: Boolean,
    onToggleFilter: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Buscar app (ej. InDrive, Facebook...)", color = TextMuted, fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextMuted) },
            modifier = Modifier.weight(1f),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = SurfaceCard,
                unfocusedContainerColor = SurfaceCard,
                focusedBorderColor = AccentTeal,
                unfocusedBorderColor = Color.Transparent,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            ),
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.width(8.dp))

        FilterChip(
            selected = showOnlyDangerous,
            onClick = onToggleFilter,
            label = { Text("Solo con permisos", fontSize = 11.sp) },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = AccentTeal.copy(alpha = 0.2f),
                selectedLabelColor = AccentTeal
            )
        )
    }
}

@Composable
fun AppSecurityCard(
    app: MonitoredApp,
    destinations: List<TrafficDestination>?,
    onRevokePermission: (DangerousPermission) -> Unit,
    onGrantPermission: (DangerousPermission) -> Unit,
    onRevokeAll: () -> Unit,
    onToggleWhitelist: () -> Unit,
    onOpenSettings: () -> Unit,
    onInspectTraffic: () -> Unit
) {
    var showDestinations by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (app.activeDangerousCount > 0) SurfaceCard else SurfaceCardAlt.copy(alpha = 0.6f)
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // CABECERA DE LA APP
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                // ICONO DE LA APP
                AppIcon(app.icon, modifier = Modifier.size(40.dp))

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = app.appName,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (app.isSystemApp) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                color = Color.Gray.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text("SISTEMA", color = Color.LightGray, fontSize = 9.sp, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                            }
                        }
                    }
                    Text(
                        text = app.packageName,
                        color = TextMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // BOTÓN: ¿A DÓNDE ENVÍA MIS DATOS?
                IconButton(onClick = {
                    showDestinations = !showDestinations
                    if (showDestinations && destinations == null) {
                        onInspectTraffic()
                    }
                }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Language, contentDescription = "Tráfico de red", tint = if (showDestinations) AccentTeal else TextMuted, modifier = Modifier.size(18.dp))
                }

                // BOTONES RÁPIDOS (AJUSTES & LISTA BLANCA)
                IconButton(onClick = onOpenSettings, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Settings, contentDescription = "Ajustes", tint = TextMuted, modifier = Modifier.size(18.dp))
                }

                IconButton(onClick = onToggleWhitelist, modifier = Modifier.size(32.dp)) {
                    Icon(
                        if (app.isWhitelisted) Icons.Default.Shield else Icons.Default.Security,
                        contentDescription = "Lista blanca",
                        tint = if (app.isWhitelisted) AccentGreen else TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // PANEL DESPLEGABLE DE DESTINOS DE DATOS Y RASTREADORES
            AnimatedVisibility(visible = showDestinations) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .background(Color(0xFF101722), RoundedCornerShape(8.dp))
                        .padding(10.dp)
                ) {
                    Text("📡 ¿A dónde envía datos ${app.appName}?", color = AccentTeal, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(4.dp))

                    val list = destinations ?: NetworkTrafficAnalyzer.getKnownDestinationsForApp(app.packageName)
                    list.forEach { dest ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(dest.category.badge, fontSize = 14.sp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(dest.company, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text("${dest.domain} • ${dest.category.label}", color = if (dest.isSensitive) AccentOrange else TextMuted, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // LISTA DE PERMISOS SENSIBLES
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                app.permissions.forEach { permItem ->
                    val isGranted = permItem.isGranted
                    Surface(
                        color = if (isGranted) AccentRed.copy(alpha = 0.12f) else Color(0xFF131922),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(permItem.permission.icon, fontSize = 16.sp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = permItem.permission.displayName,
                                        color = if (isGranted) Color.White else TextMuted,
                                        fontSize = 12.sp,
                                        fontWeight = if (isGranted) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                    Text(
                                        text = if (isGranted) "● Concedido (Puede leer en cualquier momento)" else "○ Revocado y protegido",
                                        color = if (isGranted) AccentRed else AccentGreen,
                                        fontSize = 10.sp
                                    )
                                }
                            }

                            // Botón de acción para el permiso
                            if (isGranted) {
                                Button(
                                    onClick = { onRevokePermission(permItem.permission) },
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentRed),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Text("QUITAR", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { onGrantPermission(permItem.permission) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Text("Permitir", color = AccentTeal, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppIcon(drawable: Drawable?, modifier: Modifier = Modifier) {
    if (drawable == null) {
        Box(
            modifier = modifier
                .clip(CircleShape)
                .background(SurfaceCardAlt),
            contentAlignment = Alignment.Center
        ) {
            Text("📱", fontSize = 18.sp)
        }
        return
    }

    val bitmap = remember(drawable) {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            drawable.bitmap
        } else {
            val bmp = Bitmap.createBitmap(
                maxOf(1, drawable.intrinsicWidth),
                maxOf(1, drawable.intrinsicHeight),
                Bitmap.Config.ARGB_8888
            )
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bmp
        }
    }

    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        modifier = modifier.clip(RoundedCornerShape(8.dp))
    )
}

data class Quintuple<A, B, C, D, E>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E
)
