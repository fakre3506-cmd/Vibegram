package com.example.data

import org.json.JSONArray
import org.json.JSONObject

enum class StoryAudience(val key: String, val label: String, val description: String) {
    EVERYONE("EVERYONE", "Everyone", "Anyone who can view your account"),
    FOLLOWERS("FOLLOWERS", "Followers", "Only your followers"),
    CLOSE_FRIENDS("CLOSE_FRIENDS", "Close Friends", "Only people on your Close Friends list"),
    ;

    companion object {
        fun fromKey(raw: String): StoryAudience =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: EVERYONE
    }
}

enum class StoryReplyPermission(val key: String, val label: String) {
    EVERYONE("EVERYONE", "Everyone"),
    FOLLOWERS("FOLLOWERS", "Followers"),
    CLOSE_FRIENDS("CLOSE_FRIENDS", "Close Friends"),
    OFF("OFF", "Off"),
    ;

    companion object {
        fun fromKey(raw: String): StoryReplyPermission =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: EVERYONE
    }
}

data class StoryTextOverlay(
    val id: String = SecurityUtils.newId(),
    val text: String,
    val colorHex: String = "#FFFFFF",
    val sizeSp: Float = 24f,
    val xFraction: Float = 0.5f,
    val yFraction: Float = 0.45f,
    val hasBackground: Boolean = false,
)

data class StoryStickerOverlay(
    val id: String = SecurityUtils.newId(),
    val content: String, // emoji or sticker label like "📍 Tokyo"
    val kind: String = "EMOJI", // "EMOJI" or "TAG"
    val colorHex: String = "#FF5733",
    val scale: Float = 1f,
    val xFraction: Float = 0.5f,
    val yFraction: Float = 0.65f,
)

data class StoryDrawPoint(
    val xFraction: Float,
    val yFraction: Float,
)

data class StoryDrawPath(
    val colorHex: String = "#FF5733",
    val strokeWidth: Float = 10f,
    val points: List<StoryDrawPoint> = emptyList(),
)

data class StoryOverlays(
    val texts: List<StoryTextOverlay> = emptyList(),
    val stickers: List<StoryStickerOverlay> = emptyList(),
    val paths: List<StoryDrawPath> = emptyList(),
) {
    val isEmpty: Boolean get() = texts.isEmpty() && stickers.isEmpty() && paths.isEmpty()

    fun extractAllText(): String = buildString {
        texts.forEach { append(it.text).append(" ") }
        stickers.filter { it.kind == "TAG" }.forEach { append(it.content).append(" ") }
    }.trim()

    fun toJson(): String {
        if (isEmpty) return ""
        val root = JSONObject()
        val textArr = JSONArray()
        texts.forEach { t ->
            textArr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("text", t.text)
                    put("colorHex", t.colorHex)
                    put("sizeSp", t.sizeSp.toDouble())
                    put("x", t.xFraction.toDouble())
                    put("y", t.yFraction.toDouble())
                    put("bg", t.hasBackground)
                }
            )
        }
        val stickerArr = JSONArray()
        stickers.forEach { s ->
            stickerArr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("content", s.content)
                    put("kind", s.kind)
                    put("colorHex", s.colorHex)
                    put("scale", s.scale.toDouble())
                    put("x", s.xFraction.toDouble())
                    put("y", s.yFraction.toDouble())
                }
            )
        }
        val pathArr = JSONArray()
        paths.forEach { p ->
            val pts = JSONArray()
            p.points.forEach { pt ->
                pts.put(JSONArray().apply {
                    put(pt.xFraction.toDouble())
                    put(pt.yFraction.toDouble())
                })
            }
            pathArr.put(
                JSONObject().apply {
                    put("colorHex", p.colorHex)
                    put("strokeWidth", p.strokeWidth.toDouble())
                    put("points", pts)
                }
            )
        }
        root.put("texts", textArr)
        root.put("stickers", stickerArr)
        root.put("paths", pathArr)
        return root.toString()
    }

    companion object {
        fun fromJson(raw: String): StoryOverlays {
            if (raw.isBlank()) return StoryOverlays()
            return try {
                val root = JSONObject(raw)
                val texts = mutableListOf<StoryTextOverlay>()
                root.optJSONArray("texts")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        texts.add(
                            StoryTextOverlay(
                                id = o.optString("id", SecurityUtils.newId()),
                                text = o.optString("text"),
                                colorHex = o.optString("colorHex", "#FFFFFF"),
                                sizeSp = o.optDouble("sizeSp", 24.0).toFloat(),
                                xFraction = o.optDouble("x", 0.5).toFloat(),
                                yFraction = o.optDouble("y", 0.45).toFloat(),
                                hasBackground = o.optBoolean("bg", false),
                            )
                        )
                    }
                }
                val stickers = mutableListOf<StoryStickerOverlay>()
                root.optJSONArray("stickers")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        stickers.add(
                            StoryStickerOverlay(
                                id = o.optString("id", SecurityUtils.newId()),
                                content = o.optString("content"),
                                kind = o.optString("kind", "EMOJI"),
                                colorHex = o.optString("colorHex", "#FF5733"),
                                scale = o.optDouble("scale", 1.0).toFloat(),
                                xFraction = o.optDouble("x", 0.5).toFloat(),
                                yFraction = o.optDouble("y", 0.65).toFloat(),
                            )
                        )
                    }
                }
                val paths = mutableListOf<StoryDrawPath>()
                root.optJSONArray("paths")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val ptsArr = o.optJSONArray("points") ?: continue
                        val pts = mutableListOf<StoryDrawPoint>()
                        for (j in 0 until ptsArr.length()) {
                            val pair = ptsArr.optJSONArray(j) ?: continue
                            if (pair.length() >= 2) {
                                pts.add(StoryDrawPoint(pair.optDouble(0).toFloat(), pair.optDouble(1).toFloat()))
                            }
                        }
                        if (pts.isNotEmpty()) {
                            paths.add(
                                StoryDrawPath(
                                    colorHex = o.optString("colorHex", "#FF5733"),
                                    strokeWidth = o.optDouble("strokeWidth", 10.0).toFloat(),
                                    points = pts,
                                )
                            )
                        }
                    }
                }
                StoryOverlays(texts, stickers, paths)
            } catch (_: Exception) {
                StoryOverlays()
            }
        }
    }
}

data class StoryDraft(
    val id: String = SecurityUtils.newId(),
    val mediaUri: String = "",
    val coverUri: String = "",
    val mediaType: String = "TEXT", // "PHOTO", "VIDEO", "TEXT"
    val mimeType: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val fileSizeBytes: Long = 0L,
    val durationMs: Long = 6500L,
    val caption: String = "",
    val backgroundColorHex: String = "#161B26",
    val overlays: StoryOverlays = StoryOverlays(),
    val editParams: PhotoEditParams = PhotoEditParams(),
    val musicTrackId: String = "",
    val musicTitle: String = "",
    val musicArtist: String = "",
    val musicStartMs: Long = 0L,
    val musicVolume: Float = 0.8f,
    val audience: StoryAudience = StoryAudience.EVERYONE,
    val replyPermission: StoryReplyPermission = StoryReplyPermission.EVERYONE,
    val allowSharing: Boolean = true,
)
