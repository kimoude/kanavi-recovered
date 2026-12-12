package app.kanavi.recovered

import android.content.Intent
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.delay

private const val PACK = "content/kanavi-v5/bundled/"

private fun JSONArray.strings() = List(length()) { getString(it) }
private fun JSONArray.objects() = List(length()) { getJSONObject(it) }

@Composable
private fun Celebration() {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(650)) }
    val colors = listOf(Color(0xFFFF4081), Color(0xFFFFC107), Color(0xFF00C896))
    Canvas(Modifier.fillMaxWidth().height(56.dp)) {
        repeat(24) { index ->
            val direction = (index - 11.5f) / 12f
            val time = progress.value
            val x = size.width / 2 + direction * size.width * .48f * time
            val y = size.height * (1 - 3.2f * time * (1 - time)) - (index % 5) * 5.dp.toPx()
            drawCircle(colors[index % colors.size].copy(alpha = 1f - time), 3.dp.toPx(), Offset(x, y))
        }
    }
}

class MainActivity : ComponentActivity() {
    private val prefs by lazy { getSharedPreferences("learning", MODE_PRIVATE) }
    private var player: MediaPlayer? = null
    private val uiStrings by lazy {
        JSONObject(resources.openRawResource(R.raw.ui_strings).bufferedReader().use { it.readText() })
    }

    private fun json(name: String) = JSONObject(assets.open(PACK + name + ".json").bufferedReader().use { it.readText() })
    private fun bitmap(path: String) = assets.open(path).use { BitmapFactory.decodeStream(it).asImageBitmap() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val cards = json("cards").getJSONArray("cards").objects().associateBy { it.getString("id") }
        val days = json("curriculum").getJSONArray("days").objects()
        val choices = json("choices").getJSONArray("cards").objects().associateBy { it.getString("cardId") }
        val voices = json("voice-manifest").getJSONArray("entries").objects().filter {
            it.getString("provider") == "typecast" && it.getString("locale") == "ko" &&
                it.getString("track") == "sign" && it.getString("status") == "READY"
        }.associateBy { it.getString("cardId") }
        setContent { MaterialTheme { Course(cards, days, choices, voices) } }
    }

    override fun onStop() {
        super.onStop()
        player?.release()
        player = null
    }

    private fun play(path: String) {
        player?.release()
        player = MediaPlayer().apply {
            assets.openFd(PACK + path).use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            setOnPreparedListener { it.start() }
            prepareAsync()
        }
    }

    @Composable
    private fun Course(cards: Map<String, JSONObject>, days: List<JSONObject>,
                       choices: Map<String, JSONObject>, voices: Map<String, JSONObject>) {
        var day by remember { mutableIntStateOf(prefs.getInt("day", 1)) }
        var lang by remember { mutableStateOf(prefs.getString("language", "en") ?: "en") }
        var sound by remember { mutableStateOf(prefs.getBoolean("sound", true)) }
        var screen by remember { mutableStateOf("home") }
        var reset by remember { mutableStateOf(false) }
        var zoom by remember { mutableStateOf(false) }
        var intro by remember { mutableStateOf(false) }
        var answer by remember { mutableStateOf("") }
        var feedback by remember { mutableStateOf<Boolean?>(null) }
        var complete by remember(day) { mutableIntStateOf(prefs.getInt("count-$day", 0)) }
        var round by remember(day) { mutableStateOf<Round?>(null) }
        val locale = remember(lang) { json("locales/$lang") }
        val localCards = locale.getJSONObject("cards")
        fun label(key: String, vararg arguments: Any): String {
            val fallback = uiStrings.getJSONObject("en").getString(key)
            val pattern = uiStrings.getJSONObject(lang).optString(key, fallback)
            return if (arguments.isEmpty()) pattern else String.format(java.util.Locale.forLanguageTag(lang), pattern, *arguments)
        }
        val level = Level.entries[(complete / 10).coerceAtMost(2)]
        val cardId = round?.current
        val card = cards[cardId]
        val localCard = cardId?.let(localCards::getJSONObject)

        fun enter() {
            val key = "order-$day-${label("v4_" + level.name.lowercase(java.util.Locale.ROOT))}"
            val source = days[day - 1].getJSONArray("cardIds").strings()
            val saved = prefs.getString(key, null)?.split(",")?.takeIf {
                it.size == source.size && it.toSet() == source.toSet()
            }
            val order = saved ?: newRound(source, prefs.getString("last-$day", null)?.split(",")).cards
            prefs.edit().putString(key, order.joinToString(",")).putString("last-$day", order.joinToString(",")).apply()
            round = Round(order, complete % 10)
            intro = complete % 10 == 0
            screen = "learn"
        }

        fun advance() {
            feedback = null
            answer = ""
            complete++
            prefs.edit().putInt("count-$day", complete).apply()
            round = round?.advance()
            if (complete % 10 == 0) screen = "result"
        }

        fun grade(correct: Boolean) {
            if (!intro && feedback == null && card != null) feedback = correct
        }

        LaunchedEffect(intro) { if (intro) { delay(1000); intro = false } }
        LaunchedEffect(feedback) { if (feedback == true) { delay(650); advance() } }
        BackHandler(screen != "home") {
            when {
                zoom -> zoom = false
                feedback == false -> advance()
                else -> { feedback = null; intro = false; answer = ""; screen = "home" }
            }
        }

        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (screen) {
                    "settings" -> {
                        Text(label("v4_settings"), style = MaterialTheme.typography.headlineMedium)
                        for ((id, label) in listOf("en" to "English", "ja" to "日本語", "zh-Hans" to "简体中文",
                            "zh-Hant" to "繁體中文", "vi" to "Tiếng Việt")) {
                            FilterChip(lang == id, { lang = id; prefs.edit().putString("language", id).apply() }, { Text(label) })
                        }
                        Row { Text(label("v4_sign_voice_label")); Switch(sound, { sound = it; prefs.edit().putBoolean("sound", it).apply() }) }
                        OutlinedButton({ reset = true }) { Text(label("v5_reset_day", day)) }
                        TextButton({ screen = "home" }) { Text(label("v4_home")) }
                    }
                    "result" -> {
                        Text("${label("v4_day_number", day)} · $complete / 30")
                        Button({ if (complete < 30) enter() else screen = "home" }) {
                            Text(if (complete < 30) label("v4_next_level") else label("v4_home"))
                        }
                    }
                    "learn" -> if (card != null && localCard != null) {
                        TextButton({ if (feedback == null) { screen = "home"; intro = false; answer = "" } }) { Text(label("v4_back")) }
                        Text("${label("v4_day_number", day)} · ${label("v4_" + level.name.lowercase(java.util.Locale.ROOT))} · ${complete % 10 + 1}/10")
                        val photo = remember(cardId) { bitmap(PACK + card.getString("photo")) }
                        if (intro) {
                            val mascot = remember { bitmap("magpie/body.png") }
                            val wing = remember { bitmap("magpie/wing.png") }
                            val pouch = remember { bitmap("magpie/pouch.png") }
                            val arrival = remember { Animatable(0f) }
                            LaunchedEffect(Unit) { arrival.animateTo(1f, tween(900)) }
                            Box(Modifier.fillMaxWidth().height(360.dp).graphicsLayer {
                                translationY = (1f - arrival.value) * -size.height / 2
                                rotationZ = (1f - arrival.value) * -18
                                alpha = arrival.value
                            }, contentAlignment = Alignment.Center) {
                                Image(mascot, null, Modifier.size(172.dp))
                                Image(wing, null, Modifier.size(172.dp).graphicsLayer {
                                    rotationZ = kotlin.math.sin(arrival.value * 25) * 9
                                })
                                Image(pouch, null, Modifier.size(172.dp).graphicsLayer {
                                    rotationZ = (1f - arrival.value) * 12
                                })
                            }
                        } else {
                            var drag by remember(cardId) { mutableFloatStateOf(0f) }
                            Box(Modifier.fillMaxWidth().height(376.dp)) {
                            val behind = round?.cards?.drop(complete % 10 + 1)?.take(2).orEmpty()
                            behind.asReversed().forEachIndexed { index, id ->
                                val next = remember(id) { bitmap(PACK + cards.getValue(id).getString("photo")) }
                                Image(next, null, Modifier.fillMaxWidth().height(360.dp)
                                    .offset(y = (behind.size - index).dp * 8)
                                    .padding(horizontal = (behind.size - index).dp * 8)
                                    .clip(RoundedCornerShape(18.dp)),
                                    contentScale = ContentScale.Crop, alpha = .65f)
                            }
                            Image(photo, label("v4_photo_label"), Modifier.fillMaxWidth().height(360.dp)
                                .graphicsLayer { translationX = drag; rotationZ = (drag / 32).coerceIn(-12f, 12f) }
                                .pointerInput(cardId, level, feedback) {
                                    if (level == Level.Easy) {
                                        detectHorizontalDragGestures(
                                            onDragStart = { drag = 0f },
                                            onDragCancel = { drag = 0f },
                                            onDragEnd = {
                                                val distance = drag
                                                drag = 0f
                                                if (kotlin.math.abs(distance) > 72.dp.toPx()) grade(distance > 0)
                                            }
                                        ) { change, delta -> change.consume(); drag += delta }
                                    }
                                }.clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                                contentScale = ContentScale.Fit)
                            }
                            TextButton({ zoom = true }) { Text(label("v4_zoom")) }
                            if (feedback == true) { Celebration(); Text(label("v4_known_praise")) }
                            if (feedback == null) when (level) {
                                Level.Easy -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton({ grade(false) }) { Text(label("v4_unknown")) }
                                    Button({ grade(true) }) { Text(label("v4_known")) }
                                }
                                Level.Medium -> {
                                    val labels = remember(lang) {
                                        buildMap {
                                            for (id in cards.keys) {
                                                val local = localCards.getJSONObject(id)
                                                local.getJSONObject("aliasesByMeaning").keys().forEach { putIfAbsent(it, local.getString("meaning")) }
                                            }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        choices.getValue(cardId).getJSONArray("meaningIds").strings().forEach { id ->
                                            OutlinedButton({ grade(id in card.getJSONArray("acceptedMeaningIds").strings()) },
                                                Modifier.weight(1f), contentPadding = PaddingValues(6.dp)) { Text(labels[id] ?: id) }
                                        }
                                    }
                                }
                                Level.Hard -> {
                                    OutlinedTextField(answer, { answer = it }, label = { Text(label("v5_type_question")) })
                                    Button({
                                        val aliases = localCard.getJSONObject("aliasesByMeaning")
                                        grade(accepts(answer, card.getJSONArray("acceptedMeaningIds").strings().flatMap {
                                            aliases.optJSONArray(it)?.strings().orEmpty()
                                        }))
                                    }, enabled = answer.isNotBlank()) { Text(label("v4_submit")) }
                                    TextButton({ grade(false) }) { Text(label("v4_unknown")) }
                                }
                            }
                        }
                        if (zoom) Dialog({ zoom = false }) { Image(photo, "Full street sign", Modifier.fillMaxWidth()) }
                        if (feedback == false) AlertDialog(
                            onDismissRequest = { advance() },
                            title = { Text(card.getString("koreanText")) },
                            text = { Column {
                                Text(localCard.getString("meaning"))
                                Text(localCard.getString("context"))
                                if (sound) voices[cardId]?.let { voice ->
                                    TextButton({ play(voice.getString("path")) }) { Text(label("v4_sign_audio")) }
                                }
                                TextButton({
                                    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(card.getString("imageSearchUrl")))) }
                                }) { Text(label("v5_search_label")) }
                            } },
                            confirmButton = { TextButton({ advance() }) { Text(label("v4_next")) } }
                        )
                    }
                    else -> {
                        Text("kanavi ✦", style = MaterialTheme.typography.headlineLarge)
                        Text(label("v4_greeting"))
                        val total = (1..11).sumOf { if (it == day) complete else prefs.getInt("count-$it", 0) }
                        Text(label("v4_course_progress") + " · $total / 330")
                        LinearProgressIndicator(progress = { total / 330f }, modifier = Modifier.fillMaxWidth())
                        (1..11).chunked(4).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                row.forEach { number -> FilterChip(day == number, {
                                    day = number
                                    prefs.edit().putInt("day", day).apply()
                                }, { Text(number.toString()) }) }
                            }
                        }
                        Text("${label("v4_day_number", day)} · $complete / 30")
                        Button({ if (complete < 30) enter() else screen = "result" }) {
                            Text(if (complete == 0) label("v4_start_day", day) else if (complete < 30) label("v4_resume_day", day) else label("v4_results"))
                        }
                        TextButton({ screen = "settings" }) { Text(label("v4_settings")) }
                    }
                }
            }
        }
        if (reset) AlertDialog({ reset = false }, title = { Text(label("v5_reset_day", day)) },
            text = { Text(label("v5_reset_body", day)) },
            confirmButton = { TextButton({
                val edit = prefs.edit().remove("count-$day")
                Level.entries.forEach { edit.remove("order-$day-${it.name}") }
                edit.apply()
                complete = 0
                round = null
                reset = false
                screen = "home"
            }) { Text(label("v4_confirm")) } },
            dismissButton = { TextButton({ reset = false }) { Text(label("v4_cancel")) } })
    }
}
