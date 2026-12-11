package cz.opicebot.akvarko.ui.glass

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import cz.opicebot.akvarko.ui.aquarium.FishLook
import cz.opicebot.akvarko.ui.aquarium.GOLDEN_LOOK
import cz.opicebot.akvarko.ui.aquarium.drawFish
import cz.opicebot.akvarko.ui.aquarium.lookFor
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Hravé pozadí: rybky plavou za sklem.
 *  - ťuknutí do vody → rybky se leknou a uplavou,
 *  - podržení prstu → nasype se krmení, rybky připlavou a nad nimi vyskočí srdíčko,
 *  - občas proplave zlatá rybka – kdo ji chytí, dostane ⭐.
 * Souřadnice jsou poměrné (0..1) k velikosti obrazovky.
 */
class OceanLife {
    internal class Fish(
        val look: FishLook,
        val layer: String,
        val lenDp: Float,
        val depth: Float,      // 0.55 = daleko (menší, mlhavější) … 1 = blízko
        var x: Float,
        var baseY: Float,
        var vx: Float,
        var tvx: Float,
        val phase: Float,
        val golden: Boolean = false,
    ) {
        var y = baseY
        var dir = if (vx >= 0) 1f else -1f
        var fear = 0f
    }

    internal class Flake(var x: Float, var y: Float, val vy: Float, var life: Float, val seed: Float)

    /** kind: 0 bublina, 1 srdíčko, 2 hvězdička, 3 kruh na vodě */
    internal class Fx(var x: Float, var y: Float, val vx: Float, val vy: Float, var life: Float, val maxLife: Float, val kind: Int, val r: Float)

    internal val fish = mutableListOf<Fish>()
    internal val flakes = mutableListOf<Flake>()
    internal val fx = mutableListOf<Fx>()
    private var golden: Fish? = null
    private var goldenTimer = 25f + Random.nextFloat() * 30f
    private var t = 0f
    private var key = ""
    private val rnd = Random(7)

    /** Velikost plátna v px (doplní se při kreslení) a hustota pro přepočet dp. */
    internal var size = Size(1080f, 2400f)
    internal var density = 3f

    /** Mění se každý vykreslený snímek – čtení v Canvasu zajistí překreslení. */
    var frame by mutableLongStateOf(0L)

    /** Nastaví druhy podle osádky uživatele (id + počty). Prázdné = ukázková sestava. */
    fun setStock(stock: List<Pair<String, Int>>) {
        val use = stock.filter { it.second > 0 }.ifEmpty { DEFAULT_STOCK }
        val k = use.joinToString { "${it.first}:${it.second}" }
        if (k == key) return
        key = k
        fish.clear()
        val total = use.sumOf { it.second }
        val scale = if (total > 13) 13f / total else 1f
        use.forEach { (id, count) ->
            val n = (count * scale).toInt().coerceIn(1, 6)
            val info = SPECIES_INFO[id]
            repeat(n) {
                val layer = info?.first ?: "M"
                val band = band(layer)
                val depth = 0.55f + rnd.nextFloat() * 0.45f
                val speed = (0.025f + rnd.nextFloat() * 0.035f) * depth
                val v = if (rnd.nextBoolean()) speed else -speed
                fish += Fish(
                    look = lookFor(id), layer = layer,
                    lenDp = ((info?.second ?: 5f).let { 24f + sqrt(it) * 9f }).coerceIn(30f, 70f) * depth,
                    depth = depth,
                    x = 0.05f + rnd.nextFloat() * 0.9f,
                    baseY = band.start + rnd.nextFloat() * (band.endInclusive - band.start),
                    vx = v, tvx = v, phase = rnd.nextFloat() * 6.28f,
                )
            }
        }
        fish.sortBy { it.depth }
    }

    private fun band(layer: String) = when (layer) {
        "H" -> 0.12f..0.36f
        "D" -> 0.58f..0.84f
        else -> 0.28f..0.66f
    }

    private fun aspect() = size.height / size.width

    /** Ťuknutí. Vrací true, když se chytila zlatá rybka. */
    fun tap(x: Float, y: Float): Boolean {
        val g = golden
        if (g != null) {
            val dx = (g.x - x)
            val dy = (g.y - y) * aspect()
            val reach = (g.lenDp * density * 0.9f + 28f * density) / size.width
            if (hypot(dx, dy) < reach) {
                repeat(14) {
                    val a = it / 14f * 6.283f
                    fx += Fx(g.x, g.y, cos(a) * 0.12f, sin(a) * 0.12f / aspect(), 1.1f, 1.1f, 2, 5f + rnd.nextFloat() * 4f)
                }
                golden = null
                fish.remove(g)
                goldenTimer = 40f + rnd.nextFloat() * 50f
                return true
            }
        }
        fx += Fx(x, y, 0f, 0f, 0.8f, 0.8f, 3, 0f)
        repeat(5) { fx += Fx(x + (rnd.nextFloat() - 0.5f) * 0.03f, y, 0f, -(0.06f + rnd.nextFloat() * 0.06f), 2.5f, 2.5f, 0, 3f + rnd.nextFloat() * 4f) }
        fish.forEach { f ->
            if (f.golden) return@forEach
            val dx = f.x - x
            val dy = (f.y - y) * aspect()
            val d = hypot(dx, dy)
            if (d < 0.38f) {
                val away = if (dx >= 0) 1f else -1f
                val power = 1f - d / 0.38f
                f.vx = away * (0.5f + power * 0.7f)
                f.tvx = away * (0.06f + rnd.nextFloat() * 0.05f)
                f.baseY = (f.baseY + (if (dy >= 0) 1f else -1f) * 0.06f * power).coerceIn(0.1f, 0.86f)
                f.fear = 1.5f
            }
        }
        return false
    }

    /** Podržení prstu – nasypat krmení. */
    fun feed(x: Float, y: Float) {
        repeat(12) {
            flakes += Flake(
                (x + (rnd.nextFloat() - 0.5f) * 0.14f).coerceIn(0.04f, 0.96f),
                (y - 0.02f + (rnd.nextFloat() - 0.5f) * 0.04f).coerceIn(0.05f, 0.85f),
                0.025f + rnd.nextFloat() * 0.025f, 16f, rnd.nextFloat() * 6f,
            )
        }
        fish.forEach { it.fear = 0f }
    }

    fun step(dt: Float) {
        t += dt
        // zlatá rybka
        if (golden == null) {
            goldenTimer -= dt
            if (goldenTimer <= 0f) {
                val fromLeft = rnd.nextBoolean()
                val v = if (fromLeft) 0.16f else -0.16f
                val g = Fish(GOLDEN_LOOK, "M", 52f, 1f, if (fromLeft) -0.12f else 1.12f, 0.22f + rnd.nextFloat() * 0.45f, v, v, 0f, golden = true)
                golden = g
                fish += g
            }
        }
        // krmení klesá
        val fit = flakes.iterator()
        while (fit.hasNext()) {
            val f = fit.next()
            f.y = min(0.9f, f.y + f.vy * dt)
            f.x += sin(t * 2f + f.seed) * 0.003f * dt
            f.life -= dt
            if (f.life <= 0f) fit.remove()
        }
        // efekty
        val eit = fx.iterator()
        while (eit.hasNext()) {
            val e = eit.next()
            e.x += e.vx * dt
            e.y += e.vy * dt
            if (e.kind == 0) e.x += sin(t * 3f + e.r) * 0.01f * dt
            e.life -= dt
            if (e.life <= 0f || e.y < 0.02f) eit.remove()
        }
        // tu a tam bublinka
        if (rnd.nextFloat() < dt * 0.8f) fx += Fx(0.05f + rnd.nextFloat() * 0.9f, 0.9f, 0f, -(0.04f + rnd.nextFloat() * 0.04f), 14f, 14f, 0, 2f + rnd.nextFloat() * 4f)

        val asp = aspect()
        val it = fish.iterator()
        while (it.hasNext()) {
            val f = it.next()
            if (f.golden) {
                f.x += f.vx * dt
                f.y = f.baseY + sin(t * 2.2f) * 0.03f
                f.dir = if (f.vx >= 0) 1f else -1f
                if (rnd.nextFloat() < dt * 6f) fx += Fx(f.x - f.dir * 0.04f, f.y, 0f, 0f, 0.6f, 0.6f, 2, 3f)
                if (f.x < -0.2f || f.x > 1.2f) { it.remove(); golden = null; goldenTimer = 40f + rnd.nextFloat() * 50f }
                continue
            }
            val band = band(f.layer)
            f.fear = (f.fear - dt).coerceAtLeast(0f)
            val food = if (f.fear <= 0f) flakes.minByOrNull { hypot(it.x - f.x, (it.y - f.y) * asp) } else null
            if (food != null) {
                val dx = food.x - f.x
                f.tvx = (dx * 1.4f).coerceIn(-0.2f, 0.2f) * (0.6f + f.depth * 0.4f)
                f.baseY = (f.baseY + (food.y - f.baseY) * (dt * 1.4f)).coerceIn(0.08f, 0.88f)
                if (hypot(dx, (food.y - f.y) * asp) < 0.035f) {
                    flakes.remove(food)
                    fx += Fx(f.x, f.y - 0.02f, 0f, -0.05f, 1.4f, 1.4f, 1, 9f)
                }
            } else {
                if (f.baseY < band.start) f.baseY += dt * 0.05f
                if (f.baseY > band.endInclusive) f.baseY -= dt * 0.05f
                if (f.fear <= 0f && rnd.nextFloat() < dt * 0.22f) {
                    val speed = (0.025f + rnd.nextFloat() * 0.035f) * f.depth
                    f.tvx = if (rnd.nextFloat() < 0.35f) -f.dir * speed else f.dir * speed
                    f.baseY = (f.baseY + (rnd.nextFloat() - 0.5f) * 0.06f).coerceIn(band.start, band.endInclusive)
                }
            }
            f.vx += (f.tvx - f.vx) * (dt * (if (f.fear > 0f) 0.9f else 1.4f)).coerceAtMost(1f)
            f.x += f.vx * dt
            // za okrajem se otočí (kousek může vyplavat ven – působí to přirozeně)
            if (f.x < -0.06f) { f.x = -0.06f; f.tvx = abs(f.tvx); f.vx = abs(f.vx) * 0.5f }
            if (f.x > 1.06f) { f.x = 1.06f; f.tvx = -abs(f.tvx); f.vx = -abs(f.vx) * 0.5f }
            if (abs(f.vx) > 0.002f) f.dir = if (f.vx >= 0) 1f else -1f
            f.y = f.baseY + sin(t * 1.3f + f.phase) * 0.008f
        }
    }

    internal fun time() = t

    companion object {
        private val DEFAULT_STOCK = listOf(
            "paracheirodon-innesi" to 5, "poecilia-reticulata" to 2, "pterophyllum-scalare" to 1,
            "mikrogeophagus-ramirezi" to 2, "corydoras-panda" to 2, "xiphophorus-maculatus" to 1,
        )
        /** vrstva + velikost v cm – doplní se z databáze druhů v AppNav */
        internal val SPECIES_INFO = mutableMapOf<String, Pair<String, Float>>()
    }
}

/** Vykreslí rybky a efekty (pod sklem, nad statickou scénou). */
@Composable
fun OceanLifeLayer(life: OceanLife, enabled: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        life.frame
        life.size = size
        life.density = density
        if (!enabled) return@Canvas
        val t = life.time()
        life.flakes.forEach { f ->
            drawCircle(Color(0xFFE0A85E), 3.2.dp.toPx(), Offset(f.x * size.width, f.y * size.height))
        }
        life.fish.forEach { f ->
            val c = Offset(f.x * size.width, f.y * size.height)
            val far = 1f - f.depth  // 0..0.45
            val look = if (far > 0.05f) FishLook(mix(f.look.body, FAR_TINT, far * 0.9f), mix(f.look.accent, FAR_TINT, far * 0.9f), f.look.pattern, f.look.shape) else f.look
            val wag = sin(t * (if (f.fear > 0f) 16f else 7f) + f.phase)
            if (f.golden) drawGlow(c, f.lenDp.dp.toPx(), t)
            drawFish(c, f.lenDp.dp.toPx(), look, f.dir, wag)
        }
        life.fx.forEach { e -> drawFx(e) }
    }
}

private val FAR_TINT = Color(0xFF2E7F99)

private fun mix(a: Color, b: Color, f: Float) = Color(
    a.red + (b.red - a.red) * f, a.green + (b.green - a.green) * f, a.blue + (b.blue - a.blue) * f, a.alpha,
)

private fun DrawScope.drawGlow(c: Offset, len: Float, t: Float) {
    drawCircle(Color(0x55FFE082), len * (0.75f + sin(t * 5f) * 0.08f), c)
    for (i in 0..3) {
        val a = t * 2f + i * 1.57f
        val p = c + Offset(cos(a) * len * 0.8f, sin(a) * len * 0.5f)
        drawStar(p, 4.dp.toPx(), Color(0xEEFFF8E1))
    }
}

private fun DrawScope.drawFx(e: OceanLife.Fx) {
    val p = Offset(e.x * size.width, e.y * size.height)
    val k = (e.life / e.maxLife).coerceIn(0f, 1f)
    when (e.kind) {
        0 -> drawCircle(Color.White.copy(alpha = 0.45f * min(1f, k * 3f)), e.r.dp.toPx(), p, style = Stroke(1.2.dp.toPx()))
        1 -> drawHeart(p, e.r.dp.toPx() * (1.2f - k * 0.2f), Color(0xFFFF5C8A).copy(alpha = k))
        2 -> drawStar(p, e.r.dp.toPx(), Color(0xFFFFE082).copy(alpha = k))
        3 -> drawCircle(Color.White.copy(alpha = 0.5f * k), (1f - k) * 70.dp.toPx() + 6.dp.toPx(), p, style = Stroke(2.dp.toPx()))
    }
}

private fun DrawScope.drawHeart(c: Offset, s: Float, color: Color) {
    val p = Path().apply {
        moveTo(c.x, c.y + s * 0.9f)
        cubicTo(c.x - s * 1.4f, c.y - s * 0.1f, c.x - s * 0.6f, c.y - s * 1.1f, c.x, c.y - s * 0.35f)
        cubicTo(c.x + s * 0.6f, c.y - s * 1.1f, c.x + s * 1.4f, c.y - s * 0.1f, c.x, c.y + s * 0.9f)
        close()
    }
    drawPath(p, color)
}

private fun DrawScope.drawStar(c: Offset, r: Float, color: Color) {
    val p = Path()
    for (i in 0 until 8) {
        val a = i * 0.785f - 1.571f
        val rr = if (i % 2 == 0) r else r * 0.38f
        val x = c.x + cos(a) * rr
        val y = c.y + sin(a) * rr
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    withTransform({ rotate(0f, c) }) { drawPath(p, color) }
}
