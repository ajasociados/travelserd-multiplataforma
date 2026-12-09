package rd.ajasociados.travelserd

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

// ---------- Temas de color ----------

/** Temas de color. Los nombres vienen de cosas dominicanas. */
enum class AppTheme(val accent: Color, val colors: List<Color>) {
    LARIMAR(Color(0xFF1E9BD7), listOf(Color(0xFF0D4C7A), Color(0xFF1C8FC7), Color(0xFF5CC8E8))),
    CARIBE(Color(0xFF00A89C), listOf(Color(0xFF00564F), Color(0xFF00938A), Color(0xFF3DD6C4))),
    ATARDECER(Color(0xFFF0603E), listOf(Color(0xFF5B1F4A), Color(0xFFC2456B), Color(0xFFFF8E5E))),
    TROPICAL(Color(0xFF1FA855), listOf(Color(0xFF0E4A2C), Color(0xFF1E8C4E), Color(0xFF8BD64A))),
    MERENGUE(Color(0xFF9A4FE0), listOf(Color(0xFF2E1260), Color(0xFF6D2EB8), Color(0xFFE05BB5))),
    AMBAR(Color(0xFFE08E00), listOf(Color(0xFF5A2E05), Color(0xFFB86A0A), Color(0xFFF5B83D))),
    BANDERA(Color(0xFFCE1126), listOf(Color(0xFF002D62), Color(0xFF2A3D8F), Color(0xFFCE1126)));

    val title: String get() = when (this) {
        LARIMAR -> "Larimar"; CARIBE -> T("Caribe", "Caribbean"); ATARDECER -> T("Atardecer", "Sunset")
        TROPICAL -> "Tropical"; MERENGUE -> "Merengue"; AMBAR -> T("Ámbar", "Amber"); BANDERA -> T("Bandera", "Flag")
    }

    /** Color principal con buen contraste en modo oscuro. */
    val accentDark: Color get() = lerp(accent, Color.White, 0.25f)
}

private fun lerp(a: Color, b: Color, f: Float) = Color(a.red + (b.red - a.red) * f, a.green + (b.green - a.green) * f, a.blue + (b.blue - a.blue) * f)

/** Apariencia guardada: tema, fondo según el clima y Dock (Beta). */
object Appearance {
    var theme by mutableStateOf(AppTheme.LARIMAR)
        private set
    var weatherBackground by mutableStateOf(true)
        private set
    var floatingDock by mutableStateOf(false)
        private set
    var dockLabels by mutableStateOf(false)
        private set

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("travelserd", Context.MODE_PRIVATE)

    fun load(ctx: Context) {
        val p = prefs(ctx)
        theme = runCatching { AppTheme.valueOf(p.getString("theme", "LARIMAR")!!) }.getOrDefault(AppTheme.LARIMAR)
        weatherBackground = p.getBoolean("weather.background", true)
        floatingDock = p.getBoolean("barra.flotante", false)
        dockLabels = p.getBoolean("barra.titulos", false)
    }

    fun setTheme(ctx: Context, t: AppTheme) { theme = t; prefs(ctx).edit().putString("theme", t.name).apply() }
    fun setWeatherBackground(ctx: Context, v: Boolean) { weatherBackground = v; prefs(ctx).edit().putBoolean("weather.background", v).apply() }
    fun setFloatingDock(ctx: Context, v: Boolean) { floatingDock = v; prefs(ctx).edit().putBoolean("barra.flotante", v).apply() }
    fun setDockLabels(ctx: Context, v: Boolean) { dockLabels = v; prefs(ctx).edit().putBoolean("barra.titulos", v).apply() }
}

/** Esquema de Material con el color del tema. */
@Composable
fun TravelsTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val t = Appearance.theme
    // Los "contenedores" salen del color del tema (sin el lila por defecto de Material).
    val scheme = if (dark) darkColorScheme(primary = t.accentDark, secondary = t.colors[2], tertiary = Brand.sun,
        primaryContainer = lerp(t.accent, Color.Black, 0.55f), secondaryContainer = lerp(t.accent, Color.Black, 0.6f),
        onSecondaryContainer = Color.White, onPrimaryContainer = Color.White,
        surfaceContainer = Color(0xFF1E2230), surfaceContainerHigh = Color(0xFF262B3A),
        // Texto sólido: blanco puro y gris opaco (sin tonos lavados).
        onBackground = Color.White, onSurface = Color.White, onSurfaceVariant = Color.White,
        onPrimary = if (t.accentDark.luminance() > 0.5f) Color.Black else Color.White, onError = Color.White)
    else lightColorScheme(primary = t.accent, secondary = t.colors[1], tertiary = Brand.sun,
        primaryContainer = lerp(t.accent, Color.White, 0.8f), secondaryContainer = lerp(t.accent, Color.White, 0.82f),
        onSecondaryContainer = lerp(t.accent, Color.Black, 0.6f), onPrimaryContainer = lerp(t.accent, Color.Black, 0.6f),
        surfaceContainer = Color(0xFFF7F9FC), surfaceContainerHigh = Color(0xFFF1F4F8),
        onBackground = Color(0xFF111318), onSurface = Color(0xFF111318), onSurfaceVariant = Color(0xFF111318),
        onPrimary = if (t.accent.luminance() > 0.5f) Color.Black else Color.White)
    MaterialTheme(colorScheme = scheme) {
        // Sin Surface de fondo, el texto toma el color del tema (claro sobre el cielo, oscuro sobre fondo claro).
        CompositionLocalProvider(LocalContentColor provides scheme.onBackground, content = content)
    }
}

// ---------- Clima como ambiente ----------

/** El "ánimo" del cielo según el código de Open-Meteo, día o noche y la hora del atardecer. */
enum class WeatherMood(val colors: List<Color>) {
    CLEAR_DAY(listOf(Color(0xFF1565C0), Color(0xFF1E9BE6), Color(0xFF2BC4D8))),
    GOLDEN(listOf(Color(0xFF3B2667), Color(0xFFB84E8F), Color(0xFFF7A26B))),
    CLEAR_NIGHT(listOf(Color(0xFF070B22), Color(0xFF18204F), Color(0xFF352B66))),
    CLOUDY_DAY(listOf(Color(0xFF46627F), Color(0xFF6A88A8), Color(0xFF8FA9C2))),
    CLOUDY_NIGHT(listOf(Color(0xFF111827), Color(0xFF253049), Color(0xFF3A4762))),
    RAIN(listOf(Color(0xFF1F2D3F), Color(0xFF34495F), Color(0xFF50677F))),
    STORM(listOf(Color(0xFF0F0B1F), Color(0xFF271D47), Color(0xFF433466))),
    FOG(listOf(Color(0xFF56626E), Color(0xFF76838F), Color(0xFF96A1AC))),
    SNOW(listOf(Color(0xFF56789B), Color(0xFF7E9EBF), Color(0xFFA4BED6)));

    val feeling: String get() = when (this) {
        CLEAR_DAY -> T("Día soleado", "Sunny day"); GOLDEN -> T("Hora dorada", "Golden hour")
        CLEAR_NIGHT -> T("Noche despejada", "Clear night"); CLOUDY_DAY, CLOUDY_NIGHT -> T("Cielo nublado", "Cloudy sky")
        RAIN -> T("Día de lluvia", "Rainy day"); STORM -> T("Tormenta", "Storm"); FOG -> T("Niebla", "Fog"); SNOW -> T("Nieve", "Snow")
    }

    companion object {
        fun of(code: Int, isDay: Boolean, golden: Boolean = false): WeatherMood = when (code) {
            0, 1, 2 -> if (!isDay) (if (code == 2) CLOUDY_NIGHT else CLEAR_NIGHT) else if (golden) GOLDEN else CLEAR_DAY
            3 -> if (isDay) CLOUDY_DAY else CLOUDY_NIGHT
            45, 48 -> FOG
            in 51..67, in 80..82 -> RAIN
            in 71..77, 85, 86 -> SNOW
            in 95..99 -> STORM
            else -> if (isDay) CLEAR_DAY else CLEAR_NIGHT
        }

        fun of(w: Weather) = of(w.code, w.isDay, goldenHour(w))

        /** Una hora antes y media hora después del amanecer o el atardecer. */
        private fun goldenHour(w: Weather): Boolean {
            val zone = runCatching { ZoneId.of(w.timezone) }.getOrNull() ?: return false
            val now = ZonedDateTime.now(zone)
            return listOfNotNull(w.sunrise, w.sunset).any { s ->
                val d = runCatching { LocalDateTime.parse(s).atZone(zone) }.getOrNull() ?: return@any false
                now.isAfter(d.minusHours(1)) && now.isBefore(d.plusMinutes(30))
            }
        }
    }
}

/** Clima de la ciudad dominicana donde estás (o la elegida si estás fuera). Pinta el fondo del inicio. */
object Sky {
    var weather by mutableStateOf<Weather?>(null)
        private set
    var city by mutableStateOf<City?>(null)
        private set
    val mood: WeatherMood? get() = weather?.let { WeatherMood.of(it) }

    fun inDR(c: City) = c.lat in 17.3..20.1 && c.lon in -72.1..-68.2

    suspend fun load(c: City) {
        runCatching { Net.weather(c) }.onSuccess { weather = it; city = c }
    }
}

// ---------- Fondos ----------

/** Fondo de cada pantalla. En el inicio (`home`) puede ser el cielo animado. */
@Composable
fun Backdrop(home: Boolean, modifier: Modifier = Modifier) {
    val mood = Sky.mood
    if (home && Appearance.weatherBackground && mood != null) SkyBackdrop(mood, modifier)
    else if (home) Glow(Appearance.theme.colors, 1f, MaterialTheme.colorScheme.background, modifier)
    else Glow(Appearance.theme.colors, if (isSystemInDarkTheme()) 0.45f else 0.25f, MaterialTheme.colorScheme.background, modifier)
}

/** Degradado del tema con dos manchas de luz. */
@Composable
fun Glow(colors: List<Color>, strength: Float, base: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val r = max(w, 300f) * 0.8f
                val c2 = Offset(w * 0.85f, h * 0.1f)
                val c1 = Offset(w * 0.1f, h * 0.85f)
                val gradLinear = Brush.linearGradient(colors.map { it.copy(alpha = strength) }, Offset.Zero, Offset(w, h))
                val b2 = Brush.radialGradient(listOf(colors[2].copy(alpha = strength * 0.9f), Color.Transparent), c2, r)
                val b1 = Brush.radialGradient(listOf(colors[1].copy(alpha = strength * 0.8f), Color.Transparent), c1, r)
                onDrawBehind {
                    drawRect(base)
                    drawRect(gradLinear)
                    drawCircle(b2, r, c2)
                    drawCircle(b1, r, c1)
                }
            }
    )
}

/** ¿El usuario pidió menos animaciones? */
@Composable
private fun reduceMotion(): Boolean {
    val ctx = LocalContext.current
    return remember { runCatching { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false) }
}

/** Cielo animado: sol, estrellas, nubes, lluvia, relámpagos o niebla. */
@Composable
fun SkyBackdrop(mood: WeatherMood, modifier: Modifier = Modifier) {
    val still = reduceMotion()
    // Segundos que pasan (se reinicia cada 10 minutos para no perder precisión).
    val t by if (still) remember { mutableFloatStateOf(0f) } else rememberInfiniteTransition(label = "sky").animateFloat(
        0f, 600f, infiniteRepeatable(tween(600_000, easing = LinearEasing)), label = "t")
    Canvas(modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(mood.colors))
        when (mood) {
            WeatherMood.CLEAR_DAY, WeatherMood.GOLDEN -> {
                sun(t, if (mood == WeatherMood.GOLDEN) Color(0xFFFFC37A) else Color(0xFFFFE38A))
                clouds(t, 2, 0.18f)
            }
            WeatherMood.CLEAR_NIGHT -> { stars(t, 90); moon() }
            WeatherMood.CLOUDY_DAY -> clouds(t, 5, 0.30f)
            WeatherMood.CLOUDY_NIGHT -> { stars(t, 30); clouds(t, 5, 0.16f) }
            WeatherMood.RAIN -> { clouds(t, 4, 0.20f); rain(t, 110, 900f) }
            WeatherMood.STORM -> { clouds(t, 4, 0.18f); rain(t, 150, 1200f); lightning(t) }
            WeatherMood.FOG -> fog(t)
            WeatherMood.SNOW -> snow(t)
        }
    }
}

/** Número pseudoaleatorio fijo para la partícula i. */
private fun r(i: Int, k: Float): Float {
    val x = sin(i * 12.9898 + k * 78.233) * 43758.5453
    return (x - floor(x)).toFloat()
}

private fun DrawScope.sun(t: Float, color: Color) {
    val c = Offset(size.width * 0.82f, size.height * 0.08f)
    val rad = minOf(size.width, 1400f) * 0.75f * (1 + 0.06f * sin(t * 0.8f))
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.75f), color.copy(alpha = 0.22f), Color.Transparent), c, rad), rad, c)
    rotate(t * 3f, c) {
        repeat(12) { i ->
            rotate(i * 30f, c) {
                val p = Path().apply { moveTo(c.x, c.y); lineTo(c.x + rad * 1.4f, c.y - 36f); lineTo(c.x + rad * 1.4f, c.y + 36f); close() }
                drawPath(p, Brush.horizontalGradient(listOf(color.copy(alpha = 0.16f), Color.Transparent), c.x, c.x + rad * 1.4f))
            }
        }
    }
}

private fun DrawScope.moon() {
    val c = Offset(size.width * 0.8f, size.height * 0.1f); val rad = 90f
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.18f), Color.Transparent), c, rad * 4), rad * 4, c)
    drawCircle(Color(0xFFF4F1DE), rad, c)
}

private fun DrawScope.stars(t: Float, count: Int) {
    for (i in 0 until count) {
        val tw = 0.35f + 0.6f * (0.5f + 0.5f * sin(t * (0.6f + r(i, 4f) * 2) + r(i, 5f) * 6.28f))
        drawCircle(Color.White.copy(alpha = tw), 1.5f + r(i, 3f) * 3f, Offset(r(i, 1f) * size.width, r(i, 2f) * size.height * 0.75f))
    }
}

/** Nube suave: círculo con degradado radial, aplastado. */
private fun DrawScope.clouds(t: Float, count: Int, alpha: Float) {
    for (i in 0 until count) {
        val w = size.width * (0.7f + r(i, 6f) * 0.6f)
        val speed = 20 + r(i, 7f) * 30
        val span = size.width + w
        val x = (r(i, 8f) * span + t * speed) % span - w / 2
        val y = size.height * (0.06f + r(i, 9f) * 0.45f)
        val c = Offset(x, y)
        scale(1f, 0.4f, c) {
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = alpha), Color.White.copy(alpha = alpha * 0.5f), Color.Transparent), c, w / 2), w / 2, c)
        }
    }
}

private fun DrawScope.rain(t: Float, count: Int, speed: Float) {
    val d = density
    for (i in 0 until count) {
        val near = i % 2 == 0
        val len = (14 + r(i, 10f) * 18) * d
        val v = speed * d * (0.7f + r(i, 11f) * 0.6f) * (if (near) 1f else 0.75f)
        val span = size.height + len
        val y = (r(i, 12f) * span + t * v) % span - len
        val x = r(i, 13f) * (size.width + 60 * d) - 30 * d - y * 0.12f
        drawLine(Color.White.copy(alpha = if (near) 0.38f else 0.2f), Offset(x, y), Offset(x - len * 0.12f, y + len),
            strokeWidth = if (near) 1.4f * d else d, cap = StrokeCap.Round)
    }
}

private fun DrawScope.lightning(t: Float) {
    val phase = t % 7f
    val a = if (phase < 0.08f) 0.35f else if (phase > 0.16f && phase < 0.22f) 0.2f else 0f
    if (a > 0) drawRect(Color.White.copy(alpha = a))
}

private fun DrawScope.fog(t: Float) {
    for (i in 0 until 6) {
        val y = size.height * (0.08f + i * 0.15f)
        val x = sin(t * 0.08f + i) * 160f - 200f
        val h = 300f
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.16f), Color.Transparent), y, y + h),
            Offset(x, y), Size(size.width + 400f, h))
    }
}

private fun DrawScope.snow(t: Float) {
    for (i in 0 until 80) {
        val v = (30 + r(i, 15f) * 40) * density
        val span = size.height + 10
        val y = (r(i, 16f) * span + t * v) % span - 10
        val x = r(i, 17f) * size.width + sin(t + i) * 30f
        drawCircle(Color.White.copy(alpha = 0.75f), (2 + r(i, 18f) * 4) * density / 2, Offset(x, y))
    }
}

// ---------- Tarjetas ----------

private val CardShape = RoundedCornerShape(26.dp)

/** Tarjeta de "vidrio": translúcida, con borde claro. */
@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.3f
    Column(
        modifier.fillMaxWidth()
            .clip(CardShape)
            .background(if (dark) Color(0xFF1B2030).copy(alpha = 0.62f) else Color.White.copy(alpha = 0.72f))
            .border(1.dp, Color.White.copy(alpha = if (dark) 0.14f else 0.6f), CardShape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), content = content,
    )
}

private fun Color.luminance() = 0.2126f * red + 0.7152f * green + 0.0722f * blue

/** Fondo de "vidrio" para filas sueltas (contactos, documentos, E-Tickets). */
@Composable
fun Modifier.glass(shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(20.dp)): Modifier {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.3f
    return this.clip(shape)
        .background(if (dark) Color(0xFF1B2030).copy(alpha = 0.62f) else Color.White.copy(alpha = 0.72f))
        .border(1.dp, Color.White.copy(alpha = if (dark) 0.14f else 0.6f), shape)
}

/** Tarjeta con degradado y texto blanco. */
@Composable
fun GradientCard(colors: List<Color>, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth()
            .shadow(14.dp, CardShape, ambientColor = colors[1], spotColor = colors[1])
            .clip(CardShape)
            .background(Brush.linearGradient(colors))
            .background(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent), Offset(Float.POSITIVE_INFINITY, 0f), 700f))
            .border(1.dp, Color.White.copy(alpha = 0.25f), CardShape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CompositionLocalProvider(LocalContentColor provides Color.White) { content() }
    }
}

/** Tarjeta destacada con los colores del tema. */
@Composable
fun HeroCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    GradientCard(Appearance.theme.colors, modifier, content)

/** Chip translúcido. */
@Composable
fun GlassChip(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.16f)).border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), content = content,
    )
}

// ---------- Selector de tema ----------

@Composable
fun ThemePicker() {
    val ctx = LocalContext.current
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        AppTheme.entries.forEach { t ->
            val on = Appearance.theme == t
            Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable { Appearance.setTheme(ctx, t) }.padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(56.dp).border(3.dp, if (on) t.accent else Color.Transparent, CircleShape).padding(5.dp)
                    .clip(CircleShape).background(Brush.linearGradient(t.colors)), contentAlignment = Alignment.Center) {
                    if (on) Icon(Icons.Filled.Check, t.title, tint = Color.White)
                }
                Spacer(Modifier.height(4.dp))
                Text(t.title, style = MaterialTheme.typography.labelMedium, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}
