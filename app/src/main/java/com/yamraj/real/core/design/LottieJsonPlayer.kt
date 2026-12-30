package com.yamraj.real.core.design

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Reusable per-stage scratch buffers (P0-02 Fix) so 120Hz Lottie playback avoids
 * allocating new Path / PathMeasure objects on every animation frame.
 */
class LottieRenderCache {
    val scratchPath = Path()
    val trimDstPath = Path()
    val pathMeasure = PathMeasure()
    val parentChain = ArrayList<LottieLayer>(16)
    val visitedIds = HashSet<Int>(16)
}

data class LottieKey(
    val t: Float,
    val start: FloatArray,
    val end: FloatArray?,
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
    /**
     * Evaluates keyframed values supporting BOTH legacy Lottie v4 ("s" + "e")
     * AND modern Lottie v5+ (Bodymovin 5+) where redundant "e" is omitted and
     * interpolation runs from key[i].start -> key[i+1].start (P0-02 Fix!).
     */
    fun eval(frame: Float, fallback: FloatArray): FloatArray {
        val st = staticVals
        if (st != null) return st
        val ks = keys ?: return fallback
        if (ks.isEmpty()) return fallback
        if (ks.size == 1) return ks[0].start
        if (ks.isEmpty()) return FloatArray(0)
        if (frame <= ks.first().t) return ks.first().start
        if (frame >= ks.last().t) {
            val last = ks.last()
            return last.end?.takeIf { it.isNotEmpty() } ?: last.start
        }
        for (i in 0 until ks.size - 1) {
            val a = ks[i]
            val b = ks[i + 1]
            if (frame in a.t..b.t) {
                if (a.hold || b.t <= a.t) return a.start
                val rawT = ((frame - a.t) / (b.t - a.t)).coerceIn(0f, 1f)
                val eased = solveCubicBezierY(rawT, a.ox, a.oy, a.ix, a.iy)
                val endArr = if (a.end != null && a.end.size == a.start.size) a.end else b.start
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

data class LottieShapeData(
    val verts: List<Offset>,
    val inTangents: List<Offset>,
    val outTangents: List<Offset>,
    val closed: Boolean
)

data class LottieShapeKey(
    val t: Float,
    val start: LottieShapeData,
    val end: LottieShapeData?,
    val hold: Boolean,
    val ox: Float,
    val oy: Float,
    val ix: Float,
    val iy: Float
)

data class LottieShapeProp(
    val staticShape: LottieShapeData?,
    val keys: List<LottieShapeKey>?
) {
    fun eval(frame: Float): LottieShapeData? {
        val st = staticShape
        if (st != null) return st
        val ks = keys ?: return null
        if (ks.isEmpty()) return null
        if (ks.isEmpty()) return FloatArray(0)
        if (ks.size == 1 || frame <= ks.first().t) return ks.first().start
        if (frame >= ks.last().t) {
            val last = ks.last()
            return last.end ?: last.start
        }
        for (i in 0 until ks.size - 1) {
            val a = ks[i]
            val b = ks[i + 1]
            if (frame in a.t..b.t) {
                if (a.hold || b.t <= a.t) return a.start
                val rawT = ((frame - a.t) / (b.t - a.t)).coerceIn(0f, 1f)
                val eased = solveCubicBezierY(rawT, a.ox, a.oy, a.ix, a.iy)
                val target = if (a.end != null && a.end.verts.size == a.start.verts.size) a.end else b.start
                if (target.verts.size != a.start.verts.size) return a.start
                val n = a.start.verts.size
                val verts = ArrayList<Offset>(n)
                val inT = ArrayList<Offset>(n)
                val outT = ArrayList<Offset>(n)
                for (j in 0 until n) {
                    val v0 = a.start.verts[j]
                    val v1 = target.verts[j]
                    verts.add(Offset(v0.x + (v1.x - v0.x) * eased, v0.y + (v1.y - v0.y) * eased))
                    val i0 = a.start.inTangents.getOrElse(j) { Offset.Zero }
                    val i1 = target.inTangents.getOrElse(j) { Offset.Zero }
                    inT.add(Offset(i0.x + (i1.x - i0.x) * eased, i0.y + (i1.y - i0.y) * eased))
                    val o0 = a.start.outTangents.getOrElse(j) { Offset.Zero }
                    val o1 = target.outTangents.getOrElse(j) { Offset.Zero }
                    outT.add(Offset(o0.x + (o1.x - o0.x) * eased, o0.y + (o1.y - o0.y) * eased))
                }
                return LottieShapeData(verts, inT, outT, a.start.closed)
            }
        }
        return ks.last().start
    }
}

sealed class LottieShapeNode {
    data class Group(val items: List<LottieShapeNode>, val transform: LottieTransform) : LottieShapeNode()
    data class Rect(val pos: LottieProp, val size: LottieProp, val roundness: LottieProp) : LottieShapeNode()
    data class Ellipse(val pos: LottieProp, val size: LottieProp) : LottieShapeNode()
    data class PolyStar(
        val pos: LottieProp,
        val outerR: LottieProp,
        val innerR: LottieProp,
        val points: LottieProp,
        val rot: LottieProp,
        val isStar: Boolean
    ) : LottieShapeNode()
    data class FreePath(val shapeProp: LottieShapeProp) : LottieShapeNode()
    data class TrimPath(val start: LottieProp, val end: LottieProp, val offset: LottieProp) : LottieShapeNode()
    data class Fill(val color: LottieProp, val opacity: LottieProp) : LottieShapeNode()
    data class StrokeStyle(val color: LottieProp, val opacity: LottieProp, val width: LottieProp) : LottieShapeNode()
}

data class LottieTransform(
    val anchor: LottieProp,
    val position: LottieProp,
    val posX: LottieProp?,
    val posY: LottieProp?,
    val scale: LottieProp,
    val rotation: LottieProp,
    val opacity: LottieProp
)

data class LottieLayer(
    val ind: Int,
    val parentInd: Int,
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
    val layersByInd: Map<Int, LottieLayer>,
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
    var u = x
    for (step in 0 until 5) {
        val inv = 1f - u
        val bx = 3f * inv * inv * u * cx1 + 3f * inv * u * u * cx2 + u * u * u
        val dx = 3f * inv * inv * cx1 + 6f * inv * u * (cx2 - cx1) + 3f * u * u * (1f - cx2)
        if (abs(dx) < 1e-4f) break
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
            val allByInd = HashMap<Int, LottieLayer>()
            for (i in 0 until min(arr.length(), MAX_LAYERS)) {
                val lo = arr.optJSONObject(i) ?: continue
                val ind = lo.optInt("ind", -1)
                val parentInd = lo.optInt("parent", -1)
                val ty = lo.optInt("ty", -1)
                val ks = lo.optJSONObject("ks")
                val transform = parseTransform(ks)

                // Keep null layers (ty == 3) in layersByInd so parenting chains stay intact!
                if (ty == 3) {
                    if (ind >= 0) {
                        allByInd[ind] = LottieLayer(
                            ind, parentInd, lo.optString("nm", "Null $i"),
                            lo.optDouble("ip", ip.toDouble()).toFloat(),
                            lo.optDouble("op", op.toDouble()).toFloat(),
                            transform, emptyList()
                        )
                    }
                    continue
                }
                if (ty != 4 || lo.optBoolean("hd", false)) {
                    if (!lo.optBoolean("hd", false)) skipped++
                    continue
                }
                val shapes = parseShapeList(lo.optJSONArray("shapes"))
                val layer = LottieLayer(
                    ind = ind,
                    parentInd = parentInd,
                    name = lo.optString("nm", "Layer $i"),
                    inFrame = lo.optDouble("ip", ip.toDouble()).toFloat(),
                    outFrame = lo.optDouble("op", op.toDouble()).toFloat(),
                    transform = transform,
                    shapes = shapes
                )
                layers.add(layer)
                if (ind >= 0) allByInd[ind] = layer
            }
            if (arr.length() > MAX_LAYERS) skipped += (arr.length() - MAX_LAYERS)
            if (layers.isEmpty()) {
                return LottieLoadResult.Error("No compatible vector shape layers found (AE-only file)")
            }
            LottieLoadResult.Ok(
                LottieComposition(w, h, fr, ip, op, layers.reversed(), allByInd, arr.length(), skipped)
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
                    for (j in 0 until itemsArr.length()) {
                        val sub = itemsArr.optJSONObject(j) ?: continue
                        if (sub.optString("ty") == "tr") {
                            groupTr = parseTransform(sub)
                        }
                    }
                    nodes.add(LottieShapeNode.Group(parseShapeList(itemsArr), groupTr))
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
                    val prop = parseShapeProp(o.optJSONObject("ks"))
                    if (prop != null) nodes.add(LottieShapeNode.FreePath(prop))
                }
                "tm" -> nodes.add(
                    LottieShapeNode.TrimPath(
                        start = parseProp(o.optJSONObject("s"), floatArrayOf(0f)),
                        end = parseProp(o.optJSONObject("e"), floatArrayOf(100f)),
                        offset = parseProp(o.optJSONObject("o"), floatArrayOf(0f))
                    )
                )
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

    private fun parseShapeData(obj: JSONObject?): LottieShapeData? {
        if (obj == null) return null
        val verts = parseOffsetList(obj.optJSONArray("v"))
        if (verts.size < 2) return null
        return LottieShapeData(
            verts = verts,
            inTangents = parseOffsetList(obj.optJSONArray("i")),
            outTangents = parseOffsetList(obj.optJSONArray("o")),
            closed = obj.optBoolean("c", false)
        )
    }

    private fun parseShapeProp(ksObj: JSONObject?): LottieShapeProp? {
        if (ksObj == null) return null
        val animated = ksObj.optInt("a", 0) == 1
        if (!animated) {
            val data = parseShapeData(ksObj.optJSONObject("k"))
                ?: parseShapeData(ksObj.optJSONArray("k")?.optJSONObject(0)?.optJSONArray("s")?.optJSONObject(0))
            return data?.let { LottieShapeProp(it, null) }
        }
        val kArr = ksObj.optJSONArray("k") ?: return null
        val keys = ArrayList<LottieShapeKey>(kArr.length())
        for (i in 0 until kArr.length()) {
            val ko = kArr.optJSONObject(i) ?: continue
            val startObj = ko.optJSONArray("s")?.optJSONObject(0) ?: ko.optJSONObject("s")
            val endObj = ko.optJSONArray("e")?.optJSONObject(0) ?: ko.optJSONObject("e")
            val startData = parseShapeData(startObj) ?: continue
            val endData = parseShapeData(endObj)
            keys.add(
                LottieShapeKey(
                    t = ko.optDouble("t", 0.0).toFloat(),
                    start = startData,
                    end = endData,
                    hold = ko.optInt("h", 0) == 1,
                    ox = extractEase(ko.optJSONObject("o"), "x", 0.167f),
                    oy = extractEase(ko.optJSONObject("o"), "y", 0.167f),
                    ix = extractEase(ko.optJSONObject("i"), "x", 0.833f),
                    iy = extractEase(ko.optJSONObject("i"), "y", 0.833f)
                )
            )
        }
        return if (keys.isEmpty()) null else LottieShapeProp(null, keys)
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
        posX = null,
        posY = null,
        scale = LottieProp(floatArrayOf(100f, 100f), null),
        rotation = LottieProp(floatArrayOf(0f), null),
        opacity = LottieProp(floatArrayOf(100f), null)
    )

    private fun parseTransform(obj: JSONObject?): LottieTransform {
        if (obj == null) return defaultTransform()
        val pObj = obj.optJSONObject("p")
        val splitPos = pObj?.optBoolean("s", false) == true
        val px = if (splitPos) parseProp(pObj.optJSONObject("x"), floatArrayOf(0f)) else null
        val py = if (splitPos) parseProp(pObj.optJSONObject("y"), floatArrayOf(0f)) else null
        return LottieTransform(
            anchor = parseProp(obj.optJSONObject("a"), floatArrayOf(0f, 0f)),
            position = parseProp(pObj, floatArrayOf(0f, 0f)),
            posX = px,
            posY = py,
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
            // P0-02 FIX: Missing "e" MUST stay null so eval() interpolates a.start -> b.start!
            val e = if (ko.has("e")) extractVals(ko.opt("e"), s) else null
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

fun DrawScope.drawLottieComposition(
    comp: LottieComposition,
    frame: Float,
    cache: LottieRenderCache
) {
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
            // Build ancestor parenting chain with cycle guard
            cache.parentChain.clear()
            cache.visitedIds.clear()
            var pInd = layer.parentInd
            var guard = 0
            while (pInd >= 0 && guard < 16 && cache.visitedIds.add(pInd)) {
                val parent = comp.layersByInd[pInd] ?: break
                cache.parentChain.add(parent)
                pInd = parent.parentInd
                guard++
            }
            applyParentChain(cache.parentChain, cache.parentChain.lastIndex, frame) {
                drawLayerTransform(layer.transform, frame, 1f) { layerAlpha ->
                    drawShapeNodes(layer.shapes, frame, layerAlpha, cache, null)
                }
            }
        }
    }
}

private fun DrawScope.applyParentChain(
    chain: List<LottieLayer>,
    index: Int,
    frame: Float,
    leaf: () -> Unit
) {
    if (index < 0) {
        leaf()
        return
    }
    val tr = chain[index].transform
    // Parent opacity does NOT cascade to child layers in Lottie/AE
    drawLayerTransform(tr, frame, 1f) {
        applyParentChain(chain, index - 1, frame, leaf)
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
    val px = tr.posX?.evalScalar(frame, 0f) ?: pos.getOrElse(0) { 0f }
    val py = tr.posY?.evalScalar(frame, 0f) ?: pos.getOrElse(1) { 0f }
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

private fun DrawScope.drawShapeNodes(
    nodes: List<LottieShapeNode>,
    frame: Float,
    parentAlpha: Float,
    cache: LottieRenderCache,
    inheritedTrim: LottieShapeNode.TrimPath?
) {
    val fills = nodes.filterIsInstance<LottieShapeNode.Fill>()
    val strokes = nodes.filterIsInstance<LottieShapeNode.StrokeStyle>()
    val activeTrim = nodes.filterIsInstance<LottieShapeNode.TrimPath>().lastOrNull() ?: inheritedTrim

    for (node in nodes) {
        when (node) {
            is LottieShapeNode.Group -> {
                drawLayerTransform(node.transform, frame, parentAlpha) { gAlpha ->
                    drawShapeNodes(node.items, frame, gAlpha, cache, activeTrim)
                }
            }
            is LottieShapeNode.Rect -> {
                val p = node.pos.eval(frame, floatArrayOf(0f, 0f))
                val s = node.size.eval(frame, floatArrayOf(0f, 0f))
                val r = node.roundness.evalScalar(frame, 0f).coerceAtLeast(0f)
                val w = s.getOrElse(0) { 0f }.coerceAtLeast(0f)
                val h = s.getOrElse(1) { 0f }.coerceAtLeast(0f)
                val tl = Offset(p.getOrElse(0) { 0f } - w * 0.5f, p.getOrElse(1) { 0f } - h * 0.5f)
                if (activeTrim == null) {
                    for (fl in fills) {
                        val col = lottieColor(fl.color.eval(frame, floatArrayOf(1f, 1f, 1f)), (fl.opacity.evalScalar(frame, 100f) / 100f) * parentAlpha)
                        drawRoundRect(col, tl, Size(w, h), CornerRadius(r, r))
                    }
                    for (st in strokes) {
                        val col = lottieColor(st.color.eval(frame, floatArrayOf(1f, 1f, 1f)), (st.opacity.evalScalar(frame, 100f) / 100f) * parentAlpha)
                        val sw = st.width.evalScalar(frame, 2f).coerceAtLeast(0.5f)
                        drawRoundRect(col, tl, Size(w, h), CornerRadius(r, r), style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                } else {
                    cache.scratchPath.reset()
                    cache.scratchPath.addRoundRect(androidx.compose.ui.geometry.RoundRect(tl.x, tl.y, tl.x + w, tl.y + h, CornerRadius(r, r)))
                    paintPath(cache.scratchPath, fills, strokes, frame, parentAlpha, activeTrim, cache)
                }
            }
            is LottieShapeNode.Ellipse -> {
                val p = node.pos.eval(frame, floatArrayOf(0f, 0f))
                val s = node.size.eval(frame, floatArrayOf(0f, 0f))
                val w = s.getOrElse(0) { 0f }.coerceAtLeast(0f)
                val h = s.getOrElse(1) { 0f }.coerceAtLeast(0f)
                val tl = Offset(p.getOrElse(0) { 0f } - w * 0.5f, p.getOrElse(1) { 0f } - h * 0.5f)
                if (activeTrim == null) {
                    for (fl in fills) {
                        val col = lottieColor(fl.color.eval(frame, floatArrayOf(1f, 1f, 1f)), (fl.opacity.evalScalar(frame, 100f) / 100f) * parentAlpha)
                        drawOval(col, tl, Size(w, h))
                    }
                    for (st in strokes) {
                        val col = lottieColor(st.color.eval(frame, floatArrayOf(1f, 1f, 1f)), (st.opacity.evalScalar(frame, 100f) / 100f) * parentAlpha)
                        val sw = st.width.evalScalar(frame, 2f).coerceAtLeast(0.5f)
                        drawOval(col, tl, Size(w, h), style = Stroke(sw))
                    }
                } else {
                    cache.scratchPath.reset()
                    cache.scratchPath.addOval(androidx.compose.ui.geometry.Rect(tl.x, tl.y, tl.x + w, tl.y + h))
                    paintPath(cache.scratchPath, fills, strokes, frame, parentAlpha, activeTrim, cache)
                }
            }
            is LottieShapeNode.PolyStar -> {
                buildPolyStarPath(node, frame, cache.scratchPath)
                paintPath(cache.scratchPath, fills, strokes, frame, parentAlpha, activeTrim, cache)
            }
            is LottieShapeNode.FreePath -> {
                val shapeData = node.shapeProp.eval(frame) ?: continue
                buildFreePath(shapeData, cache.scratchPath)
                paintPath(cache.scratchPath, fills, strokes, frame, parentAlpha, activeTrim, cache)
            }
            is LottieShapeNode.TrimPath, is LottieShapeNode.Fill, is LottieShapeNode.StrokeStyle -> Unit
        }
    }
}

private fun DrawScope.paintPath(
    path: Path,
    fills: List<LottieShapeNode.Fill>,
    strokes: List<LottieShapeNode.StrokeStyle>,
    frame: Float,
    parentAlpha: Float,
    trim: LottieShapeNode.TrimPath?,
    cache: LottieRenderCache
) {
    for (fl in fills) {
        val col = lottieColor(fl.color.eval(frame, floatArrayOf(1f, 1f, 1f)), (fl.opacity.evalScalar(frame, 100f) / 100f) * parentAlpha)
        drawPath(path, col)
    }
    if (strokes.isEmpty()) return

    val drawTargetPath = if (trim == null) {
        path
    } else {
        cache.pathMeasure.setPath(path, false)
        val totalLen = cache.pathMeasure.length
        if (totalLen <= 0.5f) return
        val offsetFrac = ((trim.offset.evalScalar(frame, 0f) / 360f) % 1f + 1f) % 1f
        val sFrac = (trim.start.evalScalar(frame, 0f) / 100f).coerceIn(0f, 1f)
        val eFrac = (trim.end.evalScalar(frame, 100f) / 100f).coerceIn(0f, 1f)
        val minF = min(sFrac, eFrac)
        val maxF = max(sFrac, eFrac)
        if (maxF - minF <= 0.002f) return
        val startN = (minF + offsetFrac) % 1f
        val endN = (maxF + offsetFrac) % 1f
        cache.trimDstPath.reset()
        if (maxF - minF >= 0.998f) {
            path
        } else if (startN < endN) {
            cache.pathMeasure.getSegment(startN * totalLen, endN * totalLen, cache.trimDstPath, true)
            cache.trimDstPath
        } else {
            cache.pathMeasure.getSegment(startN * totalLen, totalLen, cache.trimDstPath, true)
            cache.pathMeasure.getSegment(0f, endN * totalLen, cache.trimDstPath, true)
            cache.trimDstPath
        }
    }

    for (st in strokes) {
        val col = lottieColor(st.color.eval(frame, floatArrayOf(1f, 1f, 1f)), (st.opacity.evalScalar(frame, 100f) / 100f) * parentAlpha)
        val sw = st.width.evalScalar(frame, 2f).coerceAtLeast(0.5f)
        drawPath(drawTargetPath, col, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private fun buildPolyStarPath(node: LottieShapeNode.PolyStar, frame: Float, outPath: Path) {
    outPath.reset()
    val p = node.pos.eval(frame, floatArrayOf(0f, 0f))
    val cx = p.getOrElse(0) { 0f }
    val cy = p.getOrElse(1) { 0f }
    val outer = node.outerR.evalScalar(frame, 50f).coerceAtLeast(1f)
    val inner = node.innerR.evalScalar(frame, outer * 0.5f).coerceAtLeast(0.5f)
    val pts = node.points.evalScalar(frame, 5f).toInt().coerceIn(3, 24)
    val rotRad = (node.rot.evalScalar(frame, 0f) - 90f) * (PI / 180.0)
    val totalSteps = if (node.isStar) pts * 2 else pts
    for (i in 0 until totalSteps) {
        val r = if (node.isStar && i % 2 == 1) inner else outer
        val ang = rotRad + (2.0 * PI * i) / totalSteps
        val x = cx + (cos(ang) * r).toFloat()
        val y = cy + (sin(ang) * r).toFloat()
        if (i == 0) outPath.moveTo(x, y) else outPath.lineTo(x, y)
    }
    outPath.close()
}

private fun buildFreePath(data: LottieShapeData, outPath: Path) {
    outPath.reset()
    val v = data.verts
    if (v.isEmpty()) return
    outPath.moveTo(v[0].x, v[0].y)
    for (i in 1 until v.size) {
        val p0 = v[i - 1]
        val p1 = v[i]
        val o0 = data.outTangents.getOrElse(i - 1) { Offset.Zero }
        val i1 = data.inTangents.getOrElse(i) { Offset.Zero }
        outPath.cubicTo(p0.x + o0.x, p0.y + o0.y, p1.x + i1.x, p1.y + i1.y, p1.x, p1.y)
    }
    if (data.closed && v.size >= 2) {
        val p0 = v.last()
        val p1 = v.first()
        val o0 = data.outTangents.getOrElse(v.lastIndex) { Offset.Zero }
        val i1 = data.inTangents.getOrElse(0) { Offset.Zero }
        outPath.cubicTo(p0.x + o0.x, p0.y + o0.y, p1.x + i1.x, p1.y + i1.y, p1.x, p1.y)
        outPath.close()
    }
}

private fun lottieColor(rgb: FloatArray, alpha: Float): Color {
    val r = rgb.getOrElse(0) { 1f }.let { if (it > 1.0f) it / 255f else it }.coerceIn(0f, 1f)
    val g = rgb.getOrElse(1) { 1f }.let { if (it > 1.0f) it / 255f else it }.coerceIn(0f, 1f)
    val b = rgb.getOrElse(2) { 1f }.let { if (it > 1.0f) it / 255f else it }.coerceIn(0f, 1f)
    return Color(r, g, b, alpha.coerceIn(0f, 1f))
}
