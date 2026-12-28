package com.yamraj.real.core.design

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class LottieKey(
    val t: Float,
    val start: FloatArray,
    val end: FloatArray,
    val hold: Boolean,
    val ox: Float,
    val oy: Float,
    val ix: Float,
    val iy: Float
)

data class LottieProp(
    val staticVals: FloatArray?,
    val keys: List<LottieKey>?
) {
    fun eval(frame: Float, fallback: FloatArray): FloatArray {
        val st = staticVals
        if (st != null) return st
        val ks = keys ?: return fallback
        if (ks.isEmpty()) return fallback
        if (frame <= ks.first().t) return ks.first().start
        if (frame >= ks.last().t) {
            val last = ks.last()
            return if (last.end.isNotEmpty()) last.end else last.start
        }
        for (i in 0 until ks.size - 1) {
            val a = ks[i]
            val b = ks[i + 1]
            if (frame in a.t..b.t) {
                if (a.hold || b.t <= a.t) return a.start
                val rawT = ((frame - a.t) / (b.t - a.t)).coerceIn(0f, 1f)
                val eased = solveCubicBezierY(rawT, a.ox, a.oy, a.ix, a.iy)
                val endArr = if (a.end.size == a.start.size) a.end else b.start
                val n = min(a.start.size, endArr.size)
                return FloatArray(n) { idx -> a.start[idx] + (endArr[idx] - a.start[idx]) * eased }
            }
        }
        return ks.last().start
    }

    fun evalScalar(frame: Float, fallback: Float): Float {
        val arr = eval(frame, floatArrayOf(fallback))
        return if (arr.isNotEmpty() && arr[0].isFinite()) arr[0] else fallback
    }
}

sealed class LottieShapeNode {
    data class Group(val items: List<LottieShapeNode>, val transform: LottieTransform) : LottieShapeNode()
    data class Rect(val pos: LottieProp, val size: LottieProp, val roundness: LottieProp) : LottieShapeNode()
    data class Ellipse(val pos: LottieProp, val size: LottieProp) : LottieShapeNode()
    data class PolyStar(val pos: LottieProp, val outerR: LottieProp, val innerR: LottieProp, val points: LottieProp, val rot: LottieProp, val isStar: Boolean) : LottieShapeNode()
    data class FreePath(val staticVerts: List<Offset>, val inTangents: List<Offset>, val outTangents: List<Offset>, val closed: Boolean) : LottieShapeNode()
    data class Fill(val color: LottieProp, val opacity: LottieProp) : LottieShapeNode()
    data class StrokeStyle(val color: LottieProp, val opacity: LottieProp, val width: LottieProp) : LottieShapeNode()
}

data class LottieTransform(
    val anchor: LottieProp,
    val position: LottieProp,
    val scale: LottieProp,
    val rotation: LottieProp,
    val opacity: LottieProp
)

data class LottieLayer(
    val name: String,
    val inFrame: Float,
    val outFrame: Float,
    val transform: LottieTransform,
    val shapes: List<LottieShapeNode>
)

data class LottieComposition(
    val width: Float,
    val height: Float,
    val frameRate: Float,
    val inFrame: Float,
    val outFrame: Float,
    val layers: List<LottieLayer>,
    val totalInputLayers: Int,
    val skippedUnsupported: Int
) {
    val totalFrames: Float get() = max(1f, outFrame - inFrame)
    val durationMs: Int get() = ((totalFrames / max(1f, frameRate)) * 1000f).toInt().coerceIn(300, 60_000)
    val summary: String get() = if (skippedUnsupported == 0) {
        "Native Lottie • ${layers.size} shape layer${if (layers.size == 1) "" else "s"} • ${frameRate.toInt()}fps"
    } else {
        "Native Lottie • ${layers.size}/$totalInputLayers layers ($skippedUnsupported AE-only skipped)"
    }
}

sealed class LottieLoadResult {
    data class Ok(val comp: LottieComposition) : LottieLoadResult()
    data class Error(val message: String) : LottieLoadResult()
}

private fun solveCubicBezierY(x: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
    val cx1 = x1.coerceIn(0f, 1f)
    val cx2 = x2.coerceIn(0f, 1f)
    if (cx1 == y1 && cx2 == y2) return x
    // Fast Newton-Raphson approx for cubic Bezier easing curve
    var u = x
    for (step in 0 until 5) {
        val inv = 1f - u
        val bx = 3f * inv * inv * u * cx1 + 3f * inv * u * u * cx2 + u * u * u
        val dx = 3f * inv * inv * cx1 + 6f * inv * u * (cx2 - cx1) + 3f * u * u * (1f - cx2)
        if (kotlin.math.abs(dx) < 1e-4f) break
        u = (u - (bx - x) / dx).coerceIn(0f, 1f)
    }
    val inv = 1f - u
    return (3f * inv * inv * u * y1 + 3f * inv * u * u * y2 + u * u * u).coerceIn(0f, 1f)
}

object LottieJsonParser {
    private const val MAX_BYTES = 2 * 1024 * 1024L
    private const val MAX_LAYERS = 32
    private const val MAX_SHAPES = 64

    fun loadFromFile(path: String): LottieLoadResult {
        return runCatching {
            val f = File(path)
            if (!f.exists() || !f.isFile) return LottieLoadResult.Error("File not found")
            if (f.length() > MAX_BYTES) return LottieLoadResult.Error("JSON too large for inline player (max 2 MB)")
            parse(f.readText(Charsets.UTF_8))
        }.getOrElse {
            LottieLoadResult.Error("Parse error: ${it.localizedMessage ?: "invalid Lottie"}")
        }
    }

    fun parse(rawJson: String): LottieLoadResult {
        return runCatching {
            val root = JSONObject(rawJson)
            if (!root.has("layers") || !root.has("w") || !root.has("h")) {
                return LottieLoadResult.Error("Missing Lottie w/h/layers keys")
            }
            val w = root.optDouble("w", 200.0).toFloat().coerceAtLeast(1f)
            val h = root.optDouble("h", 200.0).toFloat().coerceAtLeast(1f)
            val fr = root.optDouble("fr", 30.0).toFloat().coerceIn(1f, 120f)
            val ip = root.optDouble("ip", 0.0).toFloat()
            val op = root.optDouble("op", 60.0).toFloat().coerceAtLeast(ip + 1f)
            val arr = root.optJSONArray("layers") ?: JSONArray()

            var skipped = 0
            val layers = ArrayList<LottieLayer>()
            for (i in 0 until min(arr.length(), MAX_LAYERS)) {
                val lo = arr.optJSONObject(i) ?: continue
                val ty = lo.optInt("ty", -1)
                if (ty != 4 || lo.optBoolean("hd", false)) {
                    if (!lo.optBoolean("hd", false)) skipped++
                    continue
                }
                val ks = lo.optJSONObject("ks")
                val transform = parseTransform(ks)
                val shapes = parseShapeList(lo.optJSONArray("shapes"))
                layers.add(
                    LottieLayer(
                        name = lo.optString("nm", "Layer $i"),
                        inFrame = lo.optDouble("ip", ip.toDouble()).toFloat(),
                        outFrame = lo.optDouble("op", op.toDouble()).toFloat(),
                        transform = transform,
                        shapes = shapes
                    )
                )
            }
            if (arr.length() > MAX_LAYERS) skipped += (arr.length() - MAX_LAYERS)
            if (layers.isEmpty()) {
                return LottieLoadResult.Error("No compatible vector shape layers found (AE-only file)")
            }
            LottieLoadResult.Ok(
                LottieComposition(w, h, fr, ip, op, layers.reversed(), arr.length(), skipped)
            )
        }.getOrElse {
            LottieLoadResult.Error("Invalid Lottie JSON: ${it.localizedMessage ?: "error"}")
        }
    }

    private fun parseShapeList(arr: JSONArray?): List<LottieShapeNode> {
        if (arr == null) return emptyList()
        val nodes = ArrayList<LottieShapeNode>()
        for (i in 0 until min(arr.length(), MAX_SHAPES)) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optBoolean("hd", false)) continue
            when (o.optString("ty")) {
                "gr" -> {
                    val itemsArr = o.optJSONArray("it") ?: JSONArray()
                    var groupTr = defaultTransform()
                    val inner = ArrayList<LottieShapeNode>()
                    for (j in 0 until itemsArr.length()) {
                        val sub = itemsArr.optJSONObject(j) ?: continue
                        if (sub.optString("ty") == "tr") {
                            groupTr = parseTransform(sub)
                        }
                    }
                    inner.addAll(parseShapeList(itemsArr))
                    nodes.add(LottieShapeNode.Group(inner, groupTr))
                }
                "rc" -> nodes.add(
                    LottieShapeNode.Rect(
                        pos = parseProp(o.optJSONObject("p"), floatArrayOf(0f, 0f)),
                        size = parseProp(o.optJSONObject("s"), floatArrayOf(100f, 100f)),
                        roundness = parseProp(o.optJSONObject("r"), floatArrayOf(0f))
                    )
                )
                "el" -> nodes.add(
                    LottieShapeNode.Ellipse(
                        pos = parseProp(o.optJSONObject("p"), floatArrayOf(0f, 0f)),
                        size = parseProp(o.optJSONObject("s"), floatArrayOf(100f, 100f))
                    )
                )
                "sr" -> nodes.add(
                    LottieShapeNode.PolyStar(
                        pos = parseProp(o.optJSONObject("p"), floatArrayOf(0f, 0f)),
                        outerR = parseProp(o.optJSONObject("or"), floatArrayOf(50f)),
                        innerR = parseProp(o.optJSONObject("ir"), floatArrayOf(25f)),
                        points = parseProp(o.optJSONObject("pt"), floatArrayOf(5f)),
                        rot = parseProp(o.optJSONObject("r"), floatArrayOf(0f)),
                        isStar = o.optInt("sy", 1) == 1
                    )
                )
                "sh" -> {
                    val ksObj = o.optJSONObject("ks")
                    val kObj = ksObj?.optJSONObject("k") ?: ksObj?.optJSONArray("k")?.optJSONObject(0)?.optJSONArray("s")?.optJSONObject(0)
                    if (kObj != null) {
                        val vArr = kObj.optJSONArray("v")
                        val iArr = kObj.optJSONArray("i")
                        val oArr = kObj.optJSONArray("o")
                        val verts = parseOffsetList(vArr)
                        if (verts.size >= 2) {
                            nodes.add(
                                LottieShapeNode.FreePath(
                                    staticVerts = verts,
                                    inTangents = parseOffsetList(iArr),
                                    outTangents = parseOffsetList(oArr),
                                    closed = kObj.optBoolean("c", false)
                                )
                            )
                        }
                    }
                }
                "fl" -> nodes.add(
                    LottieShapeNode.Fill(
                        color = parseProp(o.optJSONObject("c"), floatArrayOf(1f, 1f, 1f, 1f)),
                        opacity = parseProp(o.optJSONObject("o"), floatArrayOf(100f))
                    )
                )
                "st" -> nodes.add(
                    LottieShapeNode.StrokeStyle(
                        color = parseProp(o.optJSONObject("c"), floatArrayOf(1f, 1f, 1f, 1f)),
                        opacity = parseProp(o.optJSONObject("o"), floatArrayOf(100f)),
                        width = parseProp(o.optJSONObject("w"), floatArrayOf(2f))
                    )
                )
            }
        }
        return nodes
    }

    private fun parseOffsetList(arr: JSONArray?): List<Offset> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val pt = arr.optJSONArray(i) ?: continue
                add(Offset(pt.optDouble(0, 0.0).toFloat(), pt.optDouble(1, 0.0).toFloat()))
            }
        }
    }

    private fun defaultTransform(): LottieTransform = LottieTransform(
        anchor = LottieProp(floatArrayOf(0f, 0f), null),
        position = LottieProp(floatArrayOf(0f, 0f), null),
        scale = LottieProp(floatArrayOf(100f, 100f), null),
        rotation = LottieProp(floatArrayOf(0f), null),
        opacity = LottieProp(floatArrayOf(100f), null)
    )

    private fun parseTransform(obj: JSONObject?): LottieTransform {
        if (obj == null) return defaultTransform()
        val pObj = obj.optJSONObject("p")
        return LottieTransform(
            anchor = parseProp(obj.optJSONObject("a"), floatArrayOf(0f, 0f)),
            position = parseProp(pObj, floatArrayOf(0f, 0f)),
            scale = parseProp(obj.optJSONObject("s"), floatArrayOf(100f, 100f)),
            rotation = parseProp(obj.optJSONObject("r"), floatArrayOf(0f)),
            opacity = parseProp(obj.optJSONObject("o"), floatArrayOf(100f))
        )
    }

    private fun parseProp(obj: JSONObject?, fallback: FloatArray): LottieProp {
        if (obj == null) return LottieProp(fallback, null)
        val animated = obj.optInt("a", 0) == 1
        val kAny = obj.opt("k") ?: return LottieProp(fallback, null)
        if (!animated) {
            return when (kAny) {
                is Number -> LottieProp(floatArrayOf(kAny.toFloat()), null)
                is JSONArray -> LottieProp(toFloatArray(kAny), null)
                else -> LottieProp(fallback, null)
            }
        }
        val kArr = kAny as? JSONArray ?: return LottieProp(fallback, null)
        val keys = ArrayList<LottieKey>(kArr.length())
        for (i in 0 until kArr.length()) {
            val ko = kArr.optJSONObject(i) ?: continue
            val t = ko.optDouble("t", 0.0).toFloat()
            val s = extractVals(ko.opt("s"), fallback)
            val e = extractVals(ko.opt("e"), s)
            val hold = ko.optInt("h", 0) == 1
            val ox = extractEase(ko.optJSONObject("o"), "x", 0.167f)
            val oy = extractEase(ko.optJSONObject("o"), "y", 0.167f)
            val ix = extractEase(ko.optJSONObject("i"), "x", 0.833f)
            val iy = extractEase(ko.optJSONObject("i"), "y", 0.833f)
            keys.add(LottieKey(t, s, e, hold, ox, oy, ix, iy))
        }
        return LottieProp(null, keys)
    }

    private fun extractVals(v: Any?, fallback: FloatArray): FloatArray = when (v) {
        is Number -> floatArrayOf(v.toFloat())
        is JSONArray -> toFloatArray(v)
        else -> fallback
    }

    private fun extractEase(obj: JSONObject?, key: String, fallback: Float): Float {
        if (obj == null) return fallback
        val any = obj.opt(key) ?: return fallback
        return when (any) {
            is Number -> any.toFloat()
            is JSONArray -> any.optDouble(0, fallback.toDouble()).toFloat()
            else -> fallback
        }.takeIf { it.isFinite() } ?: fallback
    }

    private fun toFloatArray(arr: JSONArray): FloatArray = FloatArray(arr.length()) { i ->
        arr.optDouble(i, 0.0).toFloat().takeIf { it.isFinite() } ?: 0f
    }
}

fun DrawScope.drawLottieComposition(comp: LottieComposition, frame: Float) {
    val sx = size.width / comp.width.coerceAtLeast(1f)
    val sy = size.height / comp.height.coerceAtLeast(1f)
    val scaleFactor = min(sx, sy)
    val offsetX = (size.width - comp.width * scaleFactor) * 0.5f
    val offsetY = (size.height - comp.height * scaleFactor) * 0.5f

    withTransform({
        translate(offsetX, offsetY)
        scale(scaleFactor, scaleFactor, Offset.Zero)
    }) {
        for (layer in comp.layers) {
            if (frame < layer.inFrame || frame > layer.outFrame) continue
            drawLayerTransform(layer.transform, frame, 1f) { layerAlpha ->
                drawShapeNodes(layer.shapes, frame, layerAlpha)
            }
        }
    }
}

private fun DrawScope.drawLayerTransform(
    tr: LottieTransform,
    frame: Float,
    parentAlpha: Float,
    block: (Float) -> Unit
) {
    val anchor = tr.anchor.eval(frame, floatArrayOf(0f, 0f))
    val pos = tr.position.eval(frame, floatArrayOf(0f, 0f))
    val sc = tr.scale.eval(frame, floatArrayOf(100f, 100f))
    val rot = tr.rotation.evalScalar(frame, 0f)
    val op = (tr.opacity.evalScalar(frame, 100f) / 100f).coerceIn(0f, 1f) * parentAlpha
    if (op <= 0.005f) return

    val ax = anchor.getOrElse(0) { 0f }
    val ay = anchor.getOrElse(1) { 0f }
    val px = pos.getOrElse(0) { 0f }
    val py = pos.getOrElse(1) { 0f }
    val sx = (sc.getOrElse(0) { 100f } / 100f).coerceIn(-10f, 10f)
    val sy = (sc.getOrElse(1) { 100f } / 100f).coerceIn(-10f, 10f)

    withTransform({
        translate(px, py)
        rotate(rot, pivot = Offset.Zero)
        scale(sx, sy, pivot = Offset.Zero)
        translate(-ax, -ay)
    }) {
        block(op)
    }
}

private fun DrawScope.drawShapeNodes(nodes: List<LottieShapeNode>, frame: Float, parentAlpha: Float) {
    val fills = nodes.filterIsInstance<LottieShapeNode.Fill>()
    val strokes = nodes.filterIsInstance<LottieShapeNode.StrokeStyle>()

    for (node in nodes) {
        when (node) {
            is LottieShapeNode.Group -> {
                drawLayerTransform(node.transform, frame, parentAlpha) { gAlpha ->
                    drawShapeNodes(node.items, frame, gAlpha)
                }
            }
            is LottieShapeNode.Rect -> {
                val p = node.pos.eval(frame, floatArrayOf(0f, 0f))
                val s = node.size.eval(frame, floatArrayOf(0f, 0f))
                val r = node.roundness.evalScalar(frame, 0f).coerceAtLeast(0f)
                val w = s.getOrElse(0) { 0f }.coerceAtLeast(0f)
                val h = s.getOrElse(1) { 0f }.coerceAtLeast(0f)
                val tl = Offset(p.getOrElse(0) { 0f } - w * 0.5f, p.getOrElse(1) { 0f } - h * 0.5f)
                for (fl in fills) {
                    val col = lottieColor(fl.color.eval(frame, floatArrayOf(1f, 1f, 1f)), (fl.opacity.evalScalar(frame, 100f) / 100f) * parentAlpha)
                    drawRoundRect(col, tl, Size(w, h), CornerRadius(r, r))
                }
                for (st in strokes) {
                    val col = lottieColor(st.color.eval(frame, floatArrayOf(1f, 1f, 1f)), (st.opacity.evalScalar(frame, 100f) / 100f) * parentAlpha)
                    val sw = st.width.evalScalar(frame, 2f).coerceAtLeast(0.5f)
                    drawRoundRect(col, tl, Size(w, h), CornerRadius(r, r), style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
            is LottieShapeNode.Ellipse -> {
                val p = node.pos.eval(frame, floatArrayOf(0f, 0f))
                val s = node.size.eval(frame, floatArrayOf(0f, 0f))
                val w = s.getOrElse(0) { 0f }.coerceAtLeast(0f)
                val h = s.getOrElse(1) { 0f }.coerceAtLeast(0f)
                val tl = Offset(p.getOrElse(0) { 0f } - w * 0.5f, p.getOrElse(1) { 0f } - h * 0.5f)
                for (fl in fills) {
                    val col = lottieColor(fl.color.eval(frame, floatArrayOf(1f, 1f, 1f)), (fl.opacity.evalScalar(frame, 100f) / 100f) * parentAlpha)
                    drawOval(col, tl, Size(w, h))
                }
                for (st in strokes) {
                    val col = lottieColor(st.color.eval(frame, floatArrayOf(1f, 1f, 1f)), (st.opacity.evalScalar(frame, 100f) / 100f) * parentAlpha)
                    val sw = st.width.evalScalar(frame, 2f).coerceAtLeast(0.5f)
                    drawOval(col, tl, Size(w, h), style = Stroke(sw))
                }
            }
            is LottieShapeNode.PolyStar -> {
                val path = buildPolyStarPath(node, frame)
                paintPath(path, fills, strokes, frame, parentAlpha)
            }
            is LottieShapeNode.FreePath -> {
                val path = buildFreePath(node)
                paintPath(path, fills, strokes, frame, parentAlpha)
            }
            is LottieShapeNode.Fill, is LottieShapeNode.StrokeStyle -> Unit
        }
    }
}

private fun DrawScope.paintPath(
    path: Path,
    fills: List<LottieShapeNode.Fill>,
    strokes: List<LottieShapeNode.StrokeStyle>,
    frame: Float,
    parentAlpha: Float
) {
    for (fl in fills) {
        val col = lottieColor(fl.color.eval(frame, floatArrayOf(1f, 1f, 1f)), (fl.opacity.evalScalar(frame, 100f) / 100f) * parentAlpha)
        drawPath(path, col)
    }
    for (st in strokes) {
        val col = lottieColor(st.color.eval(frame, floatArrayOf(1f, 1f, 1f)), (st.opacity.evalScalar(frame, 100f) / 100f) * parentAlpha)
        val sw = st.width.evalScalar(frame, 2f).coerceAtLeast(0.5f)
        drawPath(path, col, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private fun buildPolyStarPath(node: LottieShapeNode.PolyStar, frame: Float): Path {
    val p = node.pos.eval(frame, floatArrayOf(0f, 0f))
    val cx = p.getOrElse(0) { 0f }
    val cy = p.getOrElse(1) { 0f }
    val outer = node.outerR.evalScalar(frame, 50f).coerceAtLeast(1f)
    val inner = node.innerR.evalScalar(frame, outer * 0.5f).coerceAtLeast(0.5f)
    val pts = node.points.evalScalar(frame, 5f).toInt().coerceIn(3, 24)
    val rotRad = (node.rot.evalScalar(frame, 0f) - 90f) * (PI / 180.0)
    val totalSteps = if (node.isStar) pts * 2 else pts
    val path = Path()
    for (i in 0 until totalSteps) {
        val r = if (node.isStar && i % 2 == 1) inner else outer
        val ang = rotRad + (2.0 * PI * i) / totalSteps
        val x = cx + (cos(ang) * r).toFloat()
        val y = cy + (sin(ang) * r).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

private fun buildFreePath(node: LottieShapeNode.FreePath): Path {
    val path = Path()
    val v = node.staticVerts
    if (v.isEmpty()) return path
    path.moveTo(v[0].x, v[0].y)
    for (i in 1 until v.size) {
        val p0 = v[i - 1]
        val p1 = v[i]
        val o0 = node.outTangents.getOrElse(i - 1) { Offset.Zero }
        val i1 = node.inTangents.getOrElse(i) { Offset.Zero }
        path.cubicTo(p0.x + o0.x, p0.y + o0.y, p1.x + i1.x, p1.y + i1.y, p1.x, p1.y)
    }
    if (node.closed && v.size >= 2) {
        val p0 = v.last()
        val p1 = v.first()
        val o0 = node.outTangents.getOrElse(v.lastIndex) { Offset.Zero }
        val i1 = node.inTangents.getOrElse(0) { Offset.Zero }
        path.cubicTo(p0.x + o0.x, p0.y + o0.y, p1.x + i1.x, p1.y + i1.y, p1.x, p1.y)
        path.close()
    }
    return path
}

private fun lottieColor(rgb: FloatArray, alpha: Float): Color {
    val r = rgb.getOrElse(0) { 1f }.let { if (it > 1.0f) it / 255f else it }.coerceIn(0f, 1f)
    val g = rgb.getOrElse(1) { 1f }.let { if (it > 1.0f) it / 255f else it }.coerceIn(0f, 1f)
    val b = rgb.getOrElse(2) { 1f }.let { if (it > 1.0f) it / 255f else it }.coerceIn(0f, 1f)
    return Color(r, g, b, alpha.coerceIn(0f, 1f))
}
