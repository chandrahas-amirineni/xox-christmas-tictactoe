package com.devscreations.tictactoe

import android.app.Activity
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private val Gold = Color(0xFFFFD166)
private val GoldCore = Color(0xFFFFF5D6)
private val Crimson = Color(0xFFFF3B5C)
private val CrimsonCore = Color(0xFFFFE3E8)
private val Frost = Color(0xFF38F2FF)
private val FrostCore = Color(0xFFE6FCFF)
private val PineGlow = Color(0xFF2EE59D)

private enum class Screen { MENU, SETTINGS, GAME }
private enum class Mode { FRIEND, BOT }
private enum class FirstMove { PLAYER, BOT }
private enum class Difficulty { EASY, NORMAL, HARD }
private enum class ThemeStyle { WINTERLANDS, PLAIN_DARK }
private enum class BoardStyle { GLOW, PLAIN }
private enum class Playstyle { STANDARD, DEFENSIVE, AGGRESSIVE }
private enum class IconKind {
    MEN, ROBO, GEAR, RESTART, EXIT, UNDO, NEXT, HOME,
    MUSIC, SOUND_FX, VIBRATION, HELP, EYE
}

private data class GameResult(val winner: String, val line: List<Int>)

private data class FlakeSpec(
    val xFrac: Float,
    val yFrac: Float,
    val speedPerSec: Float,
    val radiusPx: Float,
    val swayPx: Float,
    val phase: Float,
    val alpha: Float,
    val isFrost: Boolean
)

private data class IceBlastBurst(
    val id: Long,
    val offset: Offset,
    val startNanos: Long
)

private data class FallingGift(
    val x: Float,
    val y: Float,
    val speedY: Float,
    val rotSpeed: Float,
    val boxColor: Color,
    val ribbonColor: Color,
    val size: Float
)

private data class Prefs(
    val boardSize: Int = 3,
    val botDifficulty: Difficulty = Difficulty.NORMAL,
    val firstMove: FirstMove = FirstMove.PLAYER,
    val musicEnabled: Boolean = true,
    val soundFxEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val themeStyle: ThemeStyle = ThemeStyle.WINTERLANDS,
    val boardStyle: BoardStyle = BoardStyle.GLOW,
    val playstyle: Playstyle = Playstyle.STANDARD,
    val moveTimerSec: Int = 5,
    val player1Name: String = "PLAYER 1",
    val player2Name: String = "PLAYER 2"
)

private const val PREFS_NAME = "xox_christmas_prefs_v20"

private fun loadPrefs(context: Context): Prefs {
    val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val size = sp.getInt("boardSize", 3).let { if (it in listOf(3, 4, 5)) it else 3 }
    val diff = runCatching { Difficulty.valueOf(sp.getString("botDifficulty", "NORMAL")!!) }.getOrDefault(Difficulty.NORMAL)
    val firstMove = runCatching { FirstMove.valueOf(sp.getString("firstMove", "PLAYER")!!) }.getOrDefault(FirstMove.PLAYER)
    val theme = runCatching { ThemeStyle.valueOf(sp.getString("themeStyle", "WINTERLANDS")!!) }.getOrDefault(ThemeStyle.WINTERLANDS)
    val board = runCatching { BoardStyle.valueOf(sp.getString("boardStyle", "GLOW")!!) }.getOrDefault(BoardStyle.GLOW)
    val style = runCatching { Playstyle.valueOf(sp.getString("playstyle", "STANDARD")!!) }.getOrDefault(Playstyle.STANDARD)
    val timer = sp.getInt("moveTimerSec", 5).let { if (it in listOf(5, 10, 15)) it else 5 }
    val p1 = sp.getString("player1Name", "PLAYER 1")?.trim().orEmpty().ifEmpty { "PLAYER 1" }
    val p2 = sp.getString("player2Name", "PLAYER 2")?.trim().orEmpty().ifEmpty { "PLAYER 2" }
    return Prefs(
        boardSize = size,
        botDifficulty = diff,
        firstMove = firstMove,
        musicEnabled = sp.getBoolean("musicEnabled", true),
        soundFxEnabled = sp.getBoolean("soundFxEnabled", true),
        vibrationEnabled = sp.getBoolean("vibrationEnabled", true),
        themeStyle = theme,
        boardStyle = board,
        playstyle = style,
        moveTimerSec = timer,
        player1Name = p1,
        player2Name = p2
    )
}

private fun savePrefs(context: Context, prefs: Prefs) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        .putInt("boardSize", prefs.boardSize)
        .putString("botDifficulty", prefs.botDifficulty.name)
        .putString("firstMove", prefs.firstMove.name)
        .putBoolean("musicEnabled", prefs.musicEnabled)
        .putBoolean("soundFxEnabled", prefs.soundFxEnabled)
        .putBoolean("vibrationEnabled", prefs.vibrationEnabled)
        .putString("themeStyle", prefs.themeStyle.name)
        .putString("boardStyle", prefs.boardStyle.name)
        .putString("playstyle", prefs.playstyle.name)
        .putInt("moveTimerSec", prefs.moveTimerSec)
        .putString("player1Name", prefs.player1Name)
        .putString("player2Name", prefs.player2Name)
        .apply()
}

private class AudioEngine(private val scope: CoroutineScope) {
    private val sampleRate = 22050
    private val popBuf = buildPop()
    private val winBuf = buildWin()
    private val loseBuf = buildLose()
    private val loopBuf = buildWinterlandLoop()
    private var musicJob: Job? = null
    private var musicTrack: AudioTrack? = null
    private var musicSettingEnabled: Boolean = false
    private var isInForeground: Boolean = true

    fun playPop(enabled: Boolean) {
        if (enabled) scope.launch(Dispatchers.Default) { playStatic(popBuf) }
    }

    fun playWin(enabled: Boolean) {
        if (enabled) scope.launch(Dispatchers.Default) { playStatic(winBuf) }
    }

    fun playLose(enabled: Boolean) {
        if (enabled) scope.launch(Dispatchers.Default) { playStatic(loseBuf) }
    }

    fun setMusicEnabled(enabled: Boolean) {
        musicSettingEnabled = enabled
        syncPlayback()
    }

    fun setForeground(foreground: Boolean) {
        isInForeground = foreground
        syncPlayback()
    }

    private fun syncPlayback() {
        val shouldPlay = musicSettingEnabled && isInForeground
        if (!shouldPlay) {
            pauseOrStopMusic()
            return
        }
        val existingTrack = musicTrack
        if (existingTrack != null && musicJob?.isActive == true) {
            runCatching {
                if (existingTrack.playState != AudioTrack.PLAYSTATE_PLAYING) {
                    existingTrack.play()
                }
            }
            return
        }
        musicJob?.cancel()
        musicJob = scope.launch(Dispatchers.Default) {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(loopBuf.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            musicTrack = track
            track.write(loopBuf, 0, loopBuf.size)
            track.setLoopPoints(0, loopBuf.size, -1)
            while (isActive && musicSettingEnabled && isInForeground) {
                if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                    track.play()
                }
                delay(1500)
            }
        }
    }

    private fun pauseOrStopMusic() {
        musicTrack?.runCatching {
            if (playState == AudioTrack.PLAYSTATE_PLAYING) {
                pause()
            }
        }
        if (!musicSettingEnabled) {
            releaseMusic()
        }
    }

    fun releaseMusic() {
        musicJob?.cancel()
        musicJob = null
        musicTrack?.runCatching {
            pause()
            flush()
            stop()
            release()
        }
        musicTrack = null
    }

    private fun playStatic(pcm: ShortArray) {
        runCatching {
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
        }
    }

    private fun buildPop(): ShortArray {
        val dur = 0.065
        val n = (sampleRate * dur).toInt()
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            val freq = 340.0 + 760.0 * (t / dur)
            val env = exp(-t * 45.0)
            (sin(2.0 * PI * freq * t) * env * Short.MAX_VALUE * 0.5).toInt().toShort()
        }
    }

    private fun buildWin(): ShortArray {
        val notes = listOf(523.25, 659.25, 783.99, 1046.50)
        val per = (sampleRate * 0.12).toInt()
        val out = ShortArray(notes.size * per)
        notes.forEachIndexed { idx, f ->
            val base = idx * per
            for (i in 0 until per) {
                val t = i.toDouble() / sampleRate
                val env = exp(-t * 13.0)
                out[base + i] = (sin(2.0 * PI * f * t) * env * Short.MAX_VALUE * 0.45).toInt().toShort()
            }
        }
        return out
    }

    private fun buildLose(): ShortArray {
        val notes = listOf(392.00, 349.23, 311.13, 261.63)
        val per = (sampleRate * 0.15).toInt()
        val out = ShortArray(notes.size * per)
        notes.forEachIndexed { idx, f ->
            val base = idx * per
            for (i in 0 until per) {
                val t = i.toDouble() / sampleRate
                val env = exp(-t * 10.0)
                out[base + i] = (sin(2.0 * PI * f * t) * env * Short.MAX_VALUE * 0.45).toInt().toShort()
            }
        }
        return out
    }

    private fun buildWinterlandLoop(): ShortArray {
        val melody = listOf(
            659.25, 783.99, 1046.50, 987.77,
            783.99, 659.25, 587.33, 659.25
        )
        val stepSamples = (sampleRate * 0.45).toInt()
        val out = ShortArray(melody.size * stepSamples)
        melody.forEachIndexed { idx, freq ->
            val start = idx * stepSamples
            for (i in 0 until stepSamples) {
                val t = i.toDouble() / sampleRate
                val env = exp(-t * 5.2)
                val v = (sin(2.0 * PI * freq * t) * 0.75 + sin(2.0 * PI * freq * 2.0 * t) * 0.25) * env
                out[start + i] = (v * Short.MAX_VALUE * 0.16).toInt().toShort()
            }
        }
        return out
    }
}

private fun getWinningLines(size: Int): List<List<Int>> {
    val winLen = if (size == 3) 3 else 4
    val lines = mutableListOf<List<Int>>()
    for (r in 0 until size) {
        for (c in 0 until size) {
            if (c + winLen <= size) lines.add(List(winLen) { k -> r * size + (c + k) })
            if (r + winLen <= size) lines.add(List(winLen) { k -> (r + k) * size + c })
            if (r + winLen <= size && c + winLen <= size) lines.add(List(winLen) { k -> (r + k) * size + (c + k) })
            if (r + winLen <= size && c - (winLen - 1) >= 0) lines.add(List(winLen) { k -> (r + k) * size + (c - k) })
        }
    }
    return lines
}

private fun checkWinner(board: List<String?>, size: Int): GameResult? {
    for (line in getWinningLines(size)) {
        val first = board[line[0]]
        if (first != null && line.all { board[it] == first }) {
            return GameResult(first, line)
        }
    }
    if (board.all { it != null }) return GameResult("draw", emptyList())
    return null
}

private fun minimax3x3(
    board: MutableList<String?>,
    depth: Int,
    isMaximizing: Boolean,
    aiPlayer: String,
    humanPlayer: String,
    alphaInit: Int,
    betaInit: Int
): Int {
    val outcome = checkWinner(board, 3)
    if (outcome?.winner == aiPlayer) return 100 - depth
    if (outcome?.winner == humanPlayer) return depth - 100
    if (outcome?.winner == "draw") return 0

    var alpha = alphaInit
    var beta = betaInit
    val empty = board.indices.filter { board[it] == null }

    if (isMaximizing) {
        var best = Int.MIN_VALUE
        for (idx in empty) {
            board[idx] = aiPlayer
            val score = minimax3x3(board, depth + 1, false, aiPlayer, humanPlayer, alpha, beta)
            board[idx] = null
            if (score > best) best = score
            if (best > alpha) alpha = best
            if (beta <= alpha) break
        }
        return best
    } else {
        var best = Int.MAX_VALUE
        for (idx in empty) {
            board[idx] = humanPlayer
            val score = minimax3x3(board, depth + 1, true, aiPlayer, humanPlayer, alpha, beta)
            board[idx] = null
            if (score < best) best = score
            if (best < beta) beta = best
            if (beta <= alpha) break
        }
        return best
    }
}

private fun chooseBotMove(
    board: List<String?>,
    size: Int,
    difficulty: Difficulty,
    playstyle: Playstyle,
    aiPlayer: String = "O"
): Int? {
    val empty = board.indices.filter { board[it] == null }
    if (empty.isEmpty()) return null
    val humanPlayer = if (aiPlayer == "O") "X" else "O"

    if (difficulty == Difficulty.EASY && playstyle == Playstyle.STANDARD) {
        if (Random.nextFloat() < 0.25f) {
            for (idx in empty) {
                val copy = board.toMutableList().apply { this[idx] = aiPlayer }
                if (checkWinner(copy, size)?.winner == aiPlayer) return idx
            }
        }
        return empty.random()
    }

    val winCandidates = empty.filter { idx ->
        val copy = board.toMutableList().apply { this[idx] = aiPlayer }
        checkWinner(copy, size)?.winner == aiPlayer
    }
    val blockCandidates = empty.filter { idx ->
        val copy = board.toMutableList().apply { this[idx] = humanPlayer }
        checkWinner(copy, size)?.winner == humanPlayer
    }

    when (playstyle) {
        Playstyle.AGGRESSIVE -> {
            if (winCandidates.isNotEmpty()) return winCandidates.random()
            if (blockCandidates.isNotEmpty() && difficulty == Difficulty.HARD) return blockCandidates.first()
        }
        Playstyle.DEFENSIVE -> {
            if (blockCandidates.isNotEmpty()) return blockCandidates.random()
            if (winCandidates.isNotEmpty()) return winCandidates.first()
        }
        Playstyle.STANDARD -> {
            if (winCandidates.isNotEmpty()) return winCandidates.first()
            if (blockCandidates.isNotEmpty()) return blockCandidates.first()
        }
    }

    if (difficulty == Difficulty.HARD && size == 3) {
        var bestScore = Int.MIN_VALUE
        var bestMove = empty[0]
        for (idx in empty) {
            val copy = board.toMutableList().apply { this[idx] = aiPlayer }
            var score = minimax3x3(copy, 0, false, aiPlayer, humanPlayer, Int.MIN_VALUE, Int.MAX_VALUE)
            if (playstyle == Playstyle.AGGRESSIVE && score > 0) score += 15
            if (playstyle == Playstyle.DEFENSIVE && score < 0) score -= 15
            if (score > bestScore) {
                bestScore = score
                bestMove = idx
            }
        }
        return bestMove
    }

    val center = (size * size) / 2
    if (board[center] == null) return center

    val corners = listOf(0, size - 1, size * (size - 1), size * size - 1).filter { board[it] == null }
    if (corners.isNotEmpty()) return corners.random()
    return empty.random()
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
                XoxChristmasApp()
            }
        }
    }
}

@Composable
fun XoxChristmasApp() {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = remember { CoroutineScope(Dispatchers.Main) }
    val audio = remember { AudioEngine(scope) }

    var prefs by remember { mutableStateOf(loadPrefs(context)) }
    var screen by remember { mutableStateOf(Screen.MENU) }
    var launchDialogMode by remember { mutableStateOf<Mode?>(null) }
    var selectedGrid by remember { mutableIntStateOf(prefs.boardSize) }
    var selectedDiff by remember { mutableStateOf(prefs.botDifficulty) }
    var selectedFirstMove by remember { mutableStateOf(prefs.firstMove) }
    var selectedStyle by remember { mutableStateOf(prefs.playstyle) }
    var selectedTimer by remember { mutableIntStateOf(prefs.moveTimerSec) }
    var p1Input by remember { mutableStateOf(prefs.player1Name) }
    var p2Input by remember { mutableStateOf(prefs.player2Name) }
    var showHowToPlay by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }

    var mode by remember { mutableStateOf(Mode.FRIEND) }
    var botSymbol by remember { mutableStateOf("O") }
    var humanSymbol by remember { mutableStateOf("X") }
    var board by remember { mutableStateOf<List<String?>>(List(prefs.boardSize * prefs.boardSize) { null }) }
    var history by remember { mutableStateOf<List<List<String?>>>(emptyList()) }
    var turn by remember { mutableStateOf("X") }
    var result by remember { mutableStateOf<GameResult?>(null) }
    var lastMove by remember { mutableStateOf<Int?>(null) }
    var scoreX by remember { mutableIntStateOf(0) }
    var scoreO by remember { mutableIntStateOf(0) }
    var secondsLeft by remember { mutableIntStateOf(prefs.moveTimerSec) }

    val bursts = remember { mutableStateListOf<IceBlastBurst>() }
    var frameNanos by remember { mutableStateOf(System.nanoTime()) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { frameNanos = it }
            bursts.removeAll { (frameNanos - it.startNanos) > 520_000_000L }
        }
    }

    LaunchedEffect(prefs.musicEnabled) {
        audio.setMusicEnabled(prefs.musicEnabled)
    }
    DisposableEffect(lifecycleOwner) {
        val observer = object : DefaultLifecycleObserver {
            override fun onResume(owner: LifecycleOwner) {
                audio.setForeground(true)
            }

            override fun onPause(owner: LifecycleOwner) {
                audio.setForeground(false)
            }

            override fun onDestroy(owner: LifecycleOwner) {
                audio.releaseMusic()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            audio.releaseMusic()
        }
    }

    fun updatePrefs(newPrefs: Prefs) {
        prefs = newPrefs
        savePrefs(context, newPrefs)
    }

    fun triggerClickFx(playPop: Boolean = true) {
        if (prefs.vibrationEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
        if (playPop) {
            audio.playPop(prefs.soundFxEnabled)
        }
    }

    fun spawnIceBlast(offset: Offset) {
        bursts.add(IceBlastBurst(System.nanoTime(), offset, frameNanos))
    }

    fun startMatch(
        selectedMode: Mode,
        gridSize: Int,
        difficulty: Difficulty,
        firstMove: FirstMove,
        playstyle: Playstyle,
        timerSec: Int,
        player1: String = prefs.player1Name,
        player2: String = prefs.player2Name,
        resetScores: Boolean = true
    ) {
        val cleanP1 = player1.trim().ifEmpty { "PLAYER 1" }
        val cleanP2 = player2.trim().ifEmpty { "PLAYER 2" }
        updatePrefs(
            prefs.copy(
                boardSize = gridSize,
                botDifficulty = difficulty,
                firstMove = firstMove,
                playstyle = playstyle,
                moveTimerSec = timerSec,
                player1Name = cleanP1,
                player2Name = cleanP2
            )
        )
        launchDialogMode = null
        mode = selectedMode
        if (selectedMode == Mode.BOT && firstMove == FirstMove.BOT) {
            botSymbol = "X"
            humanSymbol = "O"
        } else {
            botSymbol = "O"
            humanSymbol = "X"
        }
        board = List(gridSize * gridSize) { null }
        history = emptyList()
        turn = "X"
        result = null
        lastMove = null
        secondsLeft = timerSec
        if (resetScores) {
            scoreX = 0
            scoreO = 0
        }
        screen = Screen.GAME
    }

    fun nextRound() {
        if (mode == Mode.BOT && prefs.firstMove == FirstMove.BOT) {
            botSymbol = "X"
            humanSymbol = "O"
        } else {
            botSymbol = "O"
            humanSymbol = "X"
        }
        board = List(prefs.boardSize * prefs.boardSize) { null }
        history = emptyList()
        turn = "X"
        result = null
        lastMove = null
        secondsLeft = prefs.moveTimerSec
    }

    val cellPop = remember { Animatable(1f) }
    LaunchedEffect(lastMove) {
        if (lastMove != null) {
            cellPop.snapTo(0.76f)
            cellPop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
        }
    }

    val winLineProgress = remember { Animatable(0f) }
    LaunchedEffect(result) {
        if (result != null && result!!.winner != "draw" && result!!.line.isNotEmpty()) {
            winLineProgress.snapTo(0f)
            winLineProgress.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
        } else {
            winLineProgress.snapTo(0f)
        }
    }

    fun applyMove(index: Int, player: String) {
        if (board[index] != null || result != null) return
        history = history + listOf(board)
        val updated = board.toMutableList().apply { this[index] = player }
        board = updated
        lastMove = index
        triggerClickFx(playPop = false)

        val outcome = checkWinner(updated, prefs.boardSize)
        if (outcome != null) {
            result = outcome
            when (outcome.winner) {
                "X" -> {
                    scoreX++
                    if (mode == Mode.BOT && botSymbol == "X") {
                        audio.playLose(prefs.soundFxEnabled)
                    } else {
                        audio.playWin(prefs.soundFxEnabled)
                    }
                }
                "O" -> {
                    scoreO++
                    if (mode == Mode.BOT && botSymbol == "O") {
                        audio.playLose(prefs.soundFxEnabled)
                    } else {
                        audio.playWin(prefs.soundFxEnabled)
                    }
                }
            }
        } else {
            audio.playPop(prefs.soundFxEnabled)
            turn = if (player == "X") "O" else "X"
            secondsLeft = prefs.moveTimerSec
        }
    }

    fun handleUndo() {
        if (history.isEmpty()) return
        if (mode == Mode.BOT) {
            val targetIdx = if (turn == humanSymbol) max(0, history.size - 2) else history.size - 1
            board = history[targetIdx]
            history = history.take(targetIdx)
            turn = humanSymbol
        } else {
            board = history.last()
            history = history.dropLast(1)
            turn = if (turn == "X") "O" else "X"
        }
        result = null
        lastMove = null
        secondsLeft = prefs.moveTimerSec
        triggerClickFx()
    }

    LaunchedEffect(screen, turn, result, prefs.moveTimerSec, board) {
        if (screen == Screen.GAME && result == null && prefs.moveTimerSec > 0) {
            secondsLeft = prefs.moveTimerSec
            while (secondsLeft > 0) {
                delay(1000)
                secondsLeft--
            }
            if (result == null) {
                val activeSymbol = turn
                val autoIdx = chooseBotMove(
                    board = board,
                    size = prefs.boardSize,
                    difficulty = prefs.botDifficulty,
                    playstyle = prefs.playstyle,
                    aiPlayer = activeSymbol
                )
                if (autoIdx != null) {
                    applyMove(autoIdx, activeSymbol)
                }
            }
        }
    }

    LaunchedEffect(screen, mode, botSymbol, turn, result, board) {
        if (screen == Screen.GAME && mode == Mode.BOT && turn == botSymbol && result == null) {
            delay(420)
            chooseBotMove(board, prefs.boardSize, prefs.botDifficulty, prefs.playstyle, botSymbol)?.let {
                applyMove(it, botSymbol)
            }
        }
    }

    val inf = rememberInfiniteTransition(label = "xmas")
    val glowPulse by inf.animateFloat(
        0.55f, 1f,
        infiniteRepeatable(tween(1200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glow"
    )
    val discoAngle by inf.animateFloat(
        -26f, 26f,
        infiniteRepeatable(tween(2800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "disco"
    )
    val iceShimmer by inf.animateFloat(
        0.22f, 0.78f,
        infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "ice"
    )

    var glitchOffset by remember { mutableStateOf(0f) }
    LaunchedEffect(screen) {
        if (screen == Screen.GAME && prefs.themeStyle == ThemeStyle.WINTERLANDS) {
            while (true) {
                delay(4000)
                glitchOffset = -3f; delay(40)
                glitchOffset = 3f; delay(40)
                glitchOffset = 0f
            }
        } else {
            glitchOffset = 0f
        }
    }

    val isWinter = prefs.themeStyle == ThemeStyle.WINTERLANDS
    val isGlowBoard = prefs.boardStyle == BoardStyle.GLOW
    val panelBg = if (isWinter) Color(0xB8071817) else Color(0xFF101218)
    val textColor = Color.White
    val mutedColor = if (isWinter) Color(0xFFFFE08A) else Color(0xFF9AA3B2)
    val p1Label = if (mode == Mode.BOT && botSymbol == "X") "BOT" else prefs.player1Name
    val p2Label = if (mode == Mode.BOT && botSymbol == "O") "BOT" else prefs.player2Name

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        event.changes.forEach { change ->
                            if (change.pressed && !change.previousPressed) {
                                spawnIceBlast(change.position)
                            }
                        }
                    }
                }
            }
    ) {
        AnimatedContent(
            targetState = screen,
            transitionSpec = { ContentTransform(fadeIn(tween(220)), fadeOut(tween(220))) },
            label = "screen"
        ) { current ->
            when (current) {
                Screen.MENU -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        BackdropLayer(isWinter, glowPulse, discoAngle, iceShimmer, showHeroTree = true)
                        if (isWinter) {
                            SnowfallLayer(enabled = true)
                            ChristmasCharactersLayer(enabled = true, nowNanos = frameNanos)
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .safeDrawingPadding()
                                .padding(horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                ChristmasMark("X", 84.dp, highlighted = isGlowBoard)
                                ChristmasMark("O", 84.dp, highlighted = isGlowBoard)
                                ChristmasMark("X", 84.dp, highlighted = isGlowBoard)
                            }
                            Text(
                                text = "X-MAS EDITION",
                                color = mutedColor,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 6.sp,
                                modifier = Modifier.padding(top = 8.dp, bottom = 38.dp)
                            )

                            Column(
                                modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                FestiveMenuBtn(Frost, FrostCore, panelBg, glowPulse, isGlowBoard, IconKind.MEN, "2 PLAYER", "${prefs.boardSize}×${prefs.boardSize} • ${prefs.playstyle.name}", mutedColor) {
                                    triggerClickFx()
                                    selectedGrid = prefs.boardSize
                                    selectedStyle = prefs.playstyle
                                    selectedTimer = prefs.moveTimerSec
                                    p1Input = prefs.player1Name
                                    p2Input = prefs.player2Name
                                    launchDialogMode = Mode.FRIEND
                                }
                                FestiveMenuBtn(Crimson, CrimsonCore, panelBg, glowPulse, isGlowBoard, IconKind.ROBO, "AGAINST BOT", "${prefs.botDifficulty.name} • ${if (prefs.firstMove == FirstMove.BOT) "BOT 1ST" else "YOU 1ST"}", mutedColor) {
                                    triggerClickFx()
                                    selectedGrid = prefs.boardSize
                                    selectedDiff = prefs.botDifficulty
                                    selectedFirstMove = prefs.firstMove
                                    selectedStyle = prefs.playstyle
                                    selectedTimer = prefs.moveTimerSec
                                    launchDialogMode = Mode.BOT
                                }
                                FestiveMenuBtn(Gold, GoldCore, panelBg, glowPulse, isGlowBoard, IconKind.GEAR, "OPTIONS", "SOUND • LOOK • HOW TO PLAY", mutedColor) {
                                    triggerClickFx()
                                    screen = Screen.SETTINGS
                                }
                            }
                        }

                        if (launchDialogMode != null) {
                            val isBot = launchDialogMode == Mode.BOT
                            Dialog(onDismissRequest = { launchDialogMode = null }) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(Color(0xF5081C1A))
                                        .border(2.dp, if (isBot) Crimson else Frost, RoundedCornerShape(18.dp))
                                        .padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ActionSymbol(if (isBot) IconKind.ROBO else IconKind.MEN, if (isBot) CrimsonCore else FrostCore, 24.dp)
                                        Text(if (isBot) "AGAINST BOT" else "2 PLAYER", color = if (isBot) CrimsonCore else FrostCore, fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                                    }

                                    if (!isBot) {
                                        OutlinedTextField(
                                            value = p1Input,
                                            onValueChange = { p1Input = it.take(14) },
                                            singleLine = true,
                                            label = { Text("Player 1 (X)", color = FrostCore) },
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedTextColor = Color.White,
                                                unfocusedTextColor = Color.White,
                                                focusedBorderColor = Frost,
                                                unfocusedBorderColor = Frost.copy(alpha = 0.5f)
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = p2Input,
                                            onValueChange = { p2Input = it.take(14) },
                                            singleLine = true,
                                            label = { Text("Player 2 (O)", color = CrimsonCore) },
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedTextColor = Color.White,
                                                unfocusedTextColor = Color.White,
                                                focusedBorderColor = Crimson,
                                                unfocusedBorderColor = Crimson.copy(alpha = 0.5f)
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }

                                    Text("GRID SIZE", color = mutedColor, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(3, 4, 5).forEach { sz ->
                                            ChoiceChip("${sz}×$sz", selectedGrid == sz, GoldCore, textColor, Modifier.weight(1f)) {
                                                triggerClickFx()
                                                selectedGrid = sz
                                            }
                                        }
                                    }

                                    if (isBot) {
                                        Text("FIRST MOVE", color = mutedColor, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            ChoiceChip("PLAYER", selectedFirstMove == FirstMove.PLAYER, FrostCore, textColor, Modifier.weight(1f)) {
                                                triggerClickFx()
                                                selectedFirstMove = FirstMove.PLAYER
                                            }
                                            ChoiceChip("BOT", selectedFirstMove == FirstMove.BOT, CrimsonCore, textColor, Modifier.weight(1f)) {
                                                triggerClickFx()
                                                selectedFirstMove = FirstMove.BOT
                                            }
                                        }

                                        Text("BOT LEVEL", color = mutedColor, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Difficulty.entries.forEach { lvl ->
                                                ChoiceChip(lvl.name, selectedDiff == lvl, CrimsonCore, textColor, Modifier.weight(1f)) {
                                                    triggerClickFx()
                                                    selectedDiff = lvl
                                                }
                                            }
                                        }
                                    }

                                    Text("PLAYSTYLE", color = mutedColor, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Playstyle.entries.forEach { st ->
                                            ChoiceChip(st.name, selectedStyle == st, FrostCore, textColor, Modifier.weight(1f)) {
                                                triggerClickFx()
                                                selectedStyle = st
                                            }
                                        }
                                    }

                                    Text("MOVE TIMER", color = mutedColor, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(5 to "5 SEC", 10 to "10 SEC", 15 to "15 SEC").forEach { (sec, label) ->
                                            ChoiceChip(label, selectedTimer == sec, PineGlow, textColor, Modifier.weight(1f)) {
                                                triggerClickFx()
                                                selectedTimer = sec
                                            }
                                        }
                                    }

                                    ActionBtn(IconKind.NEXT, "START ${selectedGrid}×${selectedGrid}", if (isBot) Crimson else Frost, if (isBot) CrimsonCore else FrostCore) {
                                        triggerClickFx()
                                        startMatch(
                                            selectedMode = launchDialogMode!!,
                                            gridSize = selectedGrid,
                                            difficulty = selectedDiff,
                                            firstMove = selectedFirstMove,
                                            playstyle = selectedStyle,
                                            timerSec = selectedTimer,
                                            player1 = p1Input,
                                            player2 = p2Input,
                                            resetScores = true
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.clickable {
                                            triggerClickFx()
                                            launchDialogMode = null
                                        }.padding(top = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        ActionSymbol(IconKind.EXIT, GoldCore, 16.dp)
                                        Text("CANCEL", color = GoldCore, fontSize = 14.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                Screen.SETTINGS -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        BackdropLayer(isWinter, glowPulse, discoAngle, iceShimmer, showHeroTree = false)
                        if (isWinter) SnowfallLayer(enabled = true)

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .safeDrawingPadding()
                                .verticalScroll(rememberScrollState())
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("OPTIONS", color = GoldCore, fontSize = 36.sp, fontWeight = FontWeight.Black, letterSpacing = 6.sp)

                            OptionsCard(panelBg, Gold) {
                                Text("SOUND & HAPTICS", color = mutedColor, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.5.sp)
                                ToggleRow(IconKind.MUSIC, "MUSIC", if (prefs.musicEnabled) "ON" else "OFF", prefs.musicEnabled, Gold) {
                                    val next = !prefs.musicEnabled
                                    updatePrefs(prefs.copy(musicEnabled = next))
                                    triggerClickFx()
                                }
                                ToggleRow(IconKind.SOUND_FX, "SOUND FX", if (prefs.soundFxEnabled) "ON" else "OFF", prefs.soundFxEnabled, Frost) {
                                    val next = !prefs.soundFxEnabled
                                    updatePrefs(prefs.copy(soundFxEnabled = next))
                                    triggerClickFx()
                                }
                                ToggleRow(IconKind.VIBRATION, "VIBRATION", if (prefs.vibrationEnabled) "VIBRATION ON" else "VIBRATION OFF", prefs.vibrationEnabled, PineGlow) {
                                    val next = !prefs.vibrationEnabled
                                    updatePrefs(prefs.copy(vibrationEnabled = next))
                                    triggerClickFx()
                                }
                            }

                            OptionsCard(panelBg, Crimson) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ActionSymbol(IconKind.EYE, mutedColor, 15.dp)
                                    Text("LOOK", color = mutedColor, fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 2.5.sp)
                                }
                                Text("THEME", color = textColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ChoiceChip("WINTERLANDS", prefs.themeStyle == ThemeStyle.WINTERLANDS, FrostCore, textColor, Modifier.weight(1f)) {
                                        triggerClickFx()
                                        updatePrefs(prefs.copy(themeStyle = ThemeStyle.WINTERLANDS))
                                    }
                                    ChoiceChip("PLAIN DARK", prefs.themeStyle == ThemeStyle.PLAIN_DARK, GoldCore, textColor, Modifier.weight(1f)) {
                                        triggerClickFx()
                                        updatePrefs(prefs.copy(themeStyle = ThemeStyle.PLAIN_DARK))
                                    }
                                }
                                Text("BOARD", color = textColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ChoiceChip("GLOW", prefs.boardStyle == BoardStyle.GLOW, CrimsonCore, textColor, Modifier.weight(1f)) {
                                        triggerClickFx()
                                        updatePrefs(prefs.copy(boardStyle = BoardStyle.GLOW))
                                    }
                                    ChoiceChip("PLAIN", prefs.boardStyle == BoardStyle.PLAIN, PineGlow, textColor, Modifier.weight(1f)) {
                                        triggerClickFx()
                                        updatePrefs(prefs.copy(boardStyle = BoardStyle.PLAIN))
                                    }
                                }
                            }

                            ActionBtn(IconKind.HELP, "HOW TO PLAY", Gold, GoldCore) {
                                triggerClickFx()
                                showHowToPlay = true
                            }

                            ActionBtn(IconKind.RESTART, "DEFAULTS", Frost, FrostCore) {
                                triggerClickFx()
                                updatePrefs(Prefs())
                            }
                            ActionBtn(IconKind.EXIT, "EXIT", Crimson, CrimsonCore) {
                                triggerClickFx()
                                showExitDialog = true
                            }

                            Row(
                                modifier = Modifier.clickable {
                                    triggerClickFx()
                                    screen = Screen.MENU
                                }.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ActionSymbol(IconKind.HOME, mutedColor, 18.dp)
                                Text("MENU", color = mutedColor, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                            }
                        }

                        if (showHowToPlay) {
                            Dialog(onDismissRequest = { showHowToPlay = false }) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(Color(0xF8081C1A))
                                        .border(2.dp, Gold, RoundedCornerShape(18.dp))
                                        .padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("HOW TO PLAY", color = GoldCore, fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                                    MiniPreviewBoard(winPlayer = "X")
                                    Text(
                                        text = "1. Tap any empty cell to place X or O before the timer ends.\n" +
                                                "2. If the timer runs out, a spot is auto-selected for that symbol.\n" +
                                                "3. Match 3 in a row on 3×3 (or 4 in a row on 4×4 / 5×5).\n" +
                                                "4. Pick Player or Bot first move, level & playstyle before start.",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        lineHeight = 18.sp
                                    )
                                    TextButton(onClick = {
                                        triggerClickFx()
                                        showHowToPlay = false
                                    }) {
                                        Text("GOT IT", color = FrostCore, fontWeight = FontWeight.Black)
                                    }
                                }
                            }
                        }

                        if (showExitDialog) {
                            AlertDialog(
                                onDismissRequest = { showExitDialog = false },
                                title = { Text("Exit") },
                                text = { Text("Close XOX?") },
                                confirmButton = {
                                    TextButton(onClick = {
                                        triggerClickFx()
                                        (context as? Activity)?.finish()
                                    }) { Text("Exit", color = Crimson) }
                                },
                                dismissButton = {
                                    TextButton(onClick = {
                                        triggerClickFx()
                                        showExitDialog = false
                                    }) { Text("Cancel") }
                                }
                            )
                        }
                    }
                }

                Screen.GAME -> {
                    val activeName = if (turn == "X") p1Label else p2Label
                    val winnerName = if (result?.winner == "X") p1Label else p2Label
                    val statusText = when {
                        result?.winner == "draw" -> "DRAW"
                        result?.winner != null -> "$winnerName WINS"
                        else -> "$activeName TURN • ${secondsLeft}s"
                    }
                    val statusAccent = when {
                        result?.winner == "draw" -> Gold
                        result?.winner == "X" -> Frost
                        result?.winner == "O" -> Crimson
                        turn == "X" -> Frost
                        else -> Crimson
                    }
                    val statusCore = when {
                        result?.winner == "draw" -> GoldCore
                        result?.winner == "X" -> FrostCore
                        result?.winner == "O" -> CrimsonCore
                        turn == "X" -> FrostCore
                        else -> CrimsonCore
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        BackdropLayer(isWinter, glowPulse, discoAngle, iceShimmer, showHeroTree = true)
                        if (isWinter) {
                            SnowfallLayer(enabled = true)
                            ChristmasCharactersLayer(enabled = true, nowNanos = frameNanos)
                        }

                        Column(
                            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp, vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(panelBg)
                                    .border(2.dp, if (isGlowBoard) Gold else Color(0xFF2D3340), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ChristmasMark("X", 22.dp, highlighted = isGlowBoard)
                                    Text(p1Label, color = FrostCore, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("$scoreX", color = FrostCore, fontSize = 20.sp, fontWeight = FontWeight.Black)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("$scoreO", color = CrimsonCore, fontSize = 20.sp, fontWeight = FontWeight.Black)
                                    Text(p2Label, color = CrimsonCore, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    ChristmasMark("O", 22.dp, highlighted = isGlowBoard)
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(glitchOffset.roundToInt(), 0) }
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color(0xEB081E1B))
                                    .border(2.5.dp, statusAccent, RoundedCornerShape(999.dp))
                                    .padding(horizontal = 24.dp, vertical = 9.dp)
                            ) {
                                Text(statusText, color = statusCore, fontSize = 19.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }

                            val size = prefs.boardSize
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(panelBg)
                                        .border(
                                            2.5.dp,
                                            if (isGlowBoard) GoldCore.copy(alpha = 0.8f + 0.2f * glowPulse) else Color(0xFF394152),
                                            RoundedCornerShape(16.dp)
                                        )
                                ) {
                                    Column {
                                        for (r in 0 until size) {
                                            Row(modifier = Modifier.fillMaxWidth()) {
                                                for (c in 0 until size) {
                                                    val idx = r * size + c
                                                    val cell = board.getOrNull(idx)
                                                    val isWin = result?.line?.contains(idx) == true
                                                    val isRecent = lastMove == idx && result == null
                                                    val cellBg = when {
                                                        isWin && cell == "O" -> Crimson.copy(alpha = 0.24f)
                                                        isWin && cell == "X" -> Frost.copy(alpha = 0.24f)
                                                        else -> Color.Transparent
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(when (size) { 3 -> 112.dp; 4 -> 84.dp; else -> 68.dp })
                                                            .background(cellBg)
                                                            .border(1.dp, if (isGlowBoard) Gold.copy(alpha = 0.45f) else Color(0xFF282E3B))
                                                            .clickable {
                                                                if (cell == null && result == null && !(mode == Mode.BOT && turn == botSymbol)) {
                                                                    applyMove(idx, turn)
                                                                }
                                                            },
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        if (cell != null) {
                                                            Box(modifier = Modifier.scale(if (isRecent) cellPop.value else 1f)) {
                                                                ChristmasMark(cell, when (size) { 3 -> 82.dp; 4 -> 60.dp; else -> 46.dp }, isWin && isGlowBoard)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    val winInfo = result
                                    if (winInfo != null && winInfo.winner != "draw" && winInfo.line.size >= 2) {
                                        val strikeColor = if (winInfo.winner == "X") Frost else Crimson
                                        val progress = winLineProgress.value
                                        Canvas(modifier = Modifier.matchParentSize()) {
                                            val first = winInfo.line.first()
                                            val last = winInfo.line.last()
                                            val cellW = this.size.width / size
                                            val cellH = this.size.height / size
                                            val start = Offset(
                                                (first % size + 0.5f) * cellW,
                                                (first / size + 0.5f) * cellH
                                            )
                                            val end = Offset(
                                                (last % size + 0.5f) * cellW,
                                                (last / size + 0.5f) * cellH
                                            )
                                            val currentEnd = Offset(
                                                start.x + (end.x - start.x) * progress,
                                                start.y + (end.y - start.y) * progress
                                            )
                                            drawLine(
                                                color = strikeColor.copy(alpha = 0.35f),
                                                start = start,
                                                end = currentEnd,
                                                strokeWidth = 22f,
                                                cap = StrokeCap.Round
                                            )
                                            drawLine(
                                                color = strikeColor,
                                                start = start,
                                                end = currentEnd,
                                                strokeWidth = 9f,
                                                cap = StrokeCap.Round
                                            )
                                        }
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (result != null) {
                                    FooterBtn(IconKind.NEXT, "NEXT", Frost, FrostCore) {
                                        triggerClickFx()
                                        nextRound()
                                    }
                                } else {
                                    FooterBtn(IconKind.UNDO, "UNDO", if (history.isNotEmpty()) Frost else Gold.copy(alpha = 0.35f), FrostCore, enabled = history.isNotEmpty()) {
                                        handleUndo()
                                    }
                                }
                                FooterBtn(IconKind.RESTART, "RESTART", Gold, GoldCore) {
                                    triggerClickFx()
                                    startMatch(mode, prefs.boardSize, prefs.botDifficulty, prefs.firstMove, prefs.playstyle, prefs.moveTimerSec, resetScores = true)
                                }
                                FooterBtn(IconKind.HOME, "MENU", GoldCore.copy(alpha = 0.6f), textColor) {
                                    triggerClickFx()
                                    screen = Screen.MENU
                                }
                            }
                        }
                    }
                }
            }
        }

        IceBlastOverlay(bursts = bursts, nowNanos = frameNanos)
    }
}

@Composable
private fun IceBlastOverlay(
    bursts: List<IceBlastBurst>,
    nowNanos: Long
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        bursts.forEach { burst ->
            val t = ((nowNanos - burst.startNanos) / 480_000_000f).coerceIn(0f, 1.2f)
            if (t >= 1f) return@forEach

            val alpha = (1f - t).coerceIn(0f, 1f)
            val radius = 12f + t * 96f

            drawCircle(
                color = Frost.copy(alpha = alpha * 0.45f),
                radius = radius,
                center = burst.offset,
                style = Stroke(width = 7f * (1f - t * 0.6f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = alpha), Frost.copy(alpha = alpha * 0.6f), Color.Transparent),
                    center = burst.offset,
                    radius = radius * 0.55f
                ),
                radius = radius * 0.55f,
                center = burst.offset
            )
            val shards = 8
            for (i in 0 until shards) {
                val angle = (i * 2.0 * PI / shards) + t * 0.6
                val dist = 16f + t * 84f
                val p = Offset(
                    x = burst.offset.x + (cos(angle) * dist).toFloat(),
                    y = burst.offset.y + (sin(angle) * dist).toFloat()
                )
                drawCircle(
                    color = FrostCore.copy(alpha = alpha),
                    radius = (6f * (1f - t * 0.5f)).coerceAtLeast(1.5f),
                    center = p
                )
            }
        }
    }
}

@Composable
private fun ChristmasCharactersLayer(
    enabled: Boolean,
    nowNanos: Long
) {
    if (!enabled) return
    val sec = nowNanos / 1_000_000_000f

    val gifts = remember { mutableStateListOf<FallingGift>() }
    var lastSpawnSec by remember { mutableStateOf(0f) }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        fun drawSantaSleigh(cx: Float, cy: Float, dir: Float, scale: Float = 1f) {
            drawLine(
                color = Gold.copy(alpha = 0.85f),
                start = Offset(cx + dir * 20f * scale, cy + 8f * scale),
                end = Offset(cx + dir * 56f * scale, cy + 8f * scale),
                strokeWidth = 2f * scale,
                cap = StrokeCap.Round
            )
            drawRoundRect(
                color = Crimson,
                topLeft = Offset(cx - 44f * scale, cy),
                size = Size(68f * scale, 22f * scale),
                cornerRadius = CornerRadius(10f * scale, 10f * scale)
            )
            drawLine(
                color = Gold,
                start = Offset(cx - 50f * scale, cy + 26f * scale),
                end = Offset(cx + 34f * scale, cy + 26f * scale),
                strokeWidth = 4f * scale,
                cap = StrokeCap.Round
            )
            drawCircle(Color(0xFF9C1B33), radius = 12f * scale, center = Offset(cx - dir * 24f * scale, cy - 4f * scale))
            drawCircle(Gold, radius = 4f * scale, center = Offset(cx - dir * 24f * scale, cy - 15f * scale))
            val santaHeadX = cx - dir * 6f * scale
            drawCircle(Color(0xFFFFDBAC), radius = 10.5f * scale, center = Offset(santaHeadX, cy - 10f * scale))
            drawPath(
                Path().apply {
                    moveTo(santaHeadX - 11f * scale, cy - 14f * scale)
                    lineTo(santaHeadX + 2f * scale, cy - 33f * scale)
                    lineTo(santaHeadX + 11f * scale, cy - 14f * scale)
                    close()
                },
                color = Crimson
            )
            drawCircle(Color.White, radius = 4.5f * scale, center = Offset(santaHeadX + 2f * scale, cy - 34f * scale))
            drawCircle(Color.White, radius = 6.5f * scale, center = Offset(santaHeadX, cy - 2f * scale))
            val deerX = cx + dir * 62f * scale
            drawCircle(Color(0xFF8D5524), radius = 9.5f * scale, center = Offset(deerX, cy + 8f * scale))
            drawCircle(Crimson, radius = 3.2f * scale, center = Offset(deerX + dir * 8.5f * scale, cy + 9f * scale))
            drawLine(Gold, Offset(deerX - 3f * scale, cy), Offset(deerX - 9f * scale, cy - 12f * scale), 2.5f * scale)
            drawLine(Gold, Offset(deerX + 3f * scale, cy), Offset(deerX + 9f * scale, cy - 12f * scale), 2.5f * scale)
        }

        fun drawGiftBox(cx: Float, cy: Float, boxSize: Float, boxCol: Color, ribCol: Color, angleDeg: Float) {
            rotate(degrees = angleDeg, pivot = Offset(cx, cy)) {
                drawRoundRect(
                    color = boxCol,
                    topLeft = Offset(cx - boxSize / 2f, cy - boxSize / 2f),
                    size = Size(boxSize, boxSize),
                    cornerRadius = CornerRadius(4f, 4f)
                )
                drawLine(ribCol, Offset(cx, cy - boxSize / 2f), Offset(cx, cy + boxSize / 2f), boxSize * 0.22f)
                drawLine(ribCol, Offset(cx - boxSize / 2f, cy), Offset(cx + boxSize / 2f, cy), boxSize * 0.22f)
                drawCircle(ribCol, radius = boxSize * 0.16f, center = Offset(cx - boxSize * 0.16f, cy - boxSize * 0.56f))
                drawCircle(ribCol, radius = boxSize * 0.16f, center = Offset(cx + boxSize * 0.16f, cy - boxSize * 0.56f))
            }
        }

        val topSantaX = ((sec * 58f) % (w + 260f)) - 130f
        val topSantaY = h * 0.14f + sin(sec * 2.5f) * 10f
        drawSantaSleigh(topSantaX, topSantaY, dir = 1f, scale = 0.92f)

        if (sec - lastSpawnSec > 1.2f && topSantaX in 30f..(w - 30f)) {
            lastSpawnSec = sec
            val boxPalette = listOf(Crimson to Gold, Frost to Color.White, PineGlow to Gold, Gold to Crimson)
            val (bCol, rCol) = boxPalette.random()
            gifts.add(
                FallingGift(
                    x = topSantaX - 18f,
                    y = topSantaY + 26f,
                    speedY = 95f + Random.nextFloat() * 55f,
                    rotSpeed = (Random.nextFloat() - 0.5f) * 90f,
                    boxColor = bCol,
                    ribbonColor = rCol,
                    size = 20f + Random.nextFloat() * 8f
                )
            )
        }

        val iterator = gifts.iterator()
        while (iterator.hasNext()) {
            val g = iterator.next()
            val newY = g.y + g.speedY * 0.016f
            if (newY > h + 40f) {
                iterator.remove()
            } else {
                val idx = gifts.indexOf(g)
                if (idx >= 0) gifts[idx] = g.copy(y = newY)
                drawGiftBox(g.x, newY, g.size, g.boxColor, g.ribbonColor, sec * g.rotSpeed)
            }
        }

        val botSantaX = w - (((sec * 46f) % (w + 260f)) - 130f)
        val botSantaY = h * 0.89f + sin(sec * 2.4f + 1.5f) * 8f
        drawSantaSleigh(botSantaX, botSantaY, dir = -1f, scale = 0.88f)

        val ornamentXs = listOf(0.10f, 0.24f, 0.76f, 0.90f)
        val ornamentColors = listOf(Crimson, Gold, Frost, PineGlow)
        ornamentXs.forEachIndexed { i, fx ->
            val ox = w * fx
            val stringLen = if (i % 2 == 0) 64f else 92f
            val swing = sin(sec * 2.2f + i) * 6f
            drawLine(Gold.copy(alpha = 0.7f), Offset(ox, 0f), Offset(ox + swing, stringLen), 2f)
            drawCircle(ornamentColors[i].copy(alpha = 0.3f), 18f, Offset(ox + swing, stringLen + 10f))
            drawCircle(ornamentColors[i], 11f, Offset(ox + swing, stringLen + 10f))
            drawCircle(Color.White.copy(alpha = 0.75f), 3f, Offset(ox + swing - 3.5f, stringLen + 6.5f))
        }

        val swayLeft = sin(sec * 2.8f) * 7f
        val swayRight = sin(sec * 2.8f + PI.toFloat()) * 7f

        fun drawDoll(cx: Float, baseY: Float, sway: Float, coatColor: Color) {
            val headY = baseY - 46f
            drawRoundRect(
                color = coatColor,
                topLeft = Offset(cx + sway - 14f, baseY - 34f),
                size = Size(28f, 34f),
                cornerRadius = CornerRadius(12f, 12f)
            )
            drawLine(Color.White, Offset(cx + sway - 13f, baseY - 4f), Offset(cx + sway + 13f, baseY - 4f), 5f, StrokeCap.Round)
            drawCircle(Color(0xFFFFE0BD), radius = 12f, center = Offset(cx + sway, headY))
            drawCircle(Crimson.copy(alpha = 0.55f), radius = 3f, center = Offset(cx + sway - 6f, headY + 2f))
            drawCircle(Crimson.copy(alpha = 0.55f), radius = 3f, center = Offset(cx + sway + 6f, headY + 2f))
            drawPath(
                Path().apply {
                    moveTo(cx + sway - 12f, headY - 6f)
                    lineTo(cx + sway + sway * 0.4f, headY - 28f)
                    lineTo(cx + sway + 12f, headY - 6f)
                    close()
                },
                color = Gold
            )
        }

        drawDoll(w * 0.14f, h * 0.96f, swayLeft, Crimson)
        drawDoll(w * 0.86f, h * 0.96f, swayRight, PineGlow)
    }
}

@Composable
private fun ToggleRow(
    icon: IconKind,
    title: String,
    stateLabel: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.04f))
            .border(1.5.dp, if (active) accent else Color.White.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionSymbol(icon, if (active) accent else Color.Gray, 20.dp)
            Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
        }
        Text(stateLabel, color = if (active) accent else Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun MiniPreviewBoard(winPlayer: String) {
    val cells = listOf(winPlayer, "O", null, null, winPlayer, "O", null, null, winPlayer)
    Column(
        modifier = Modifier
            .size(120.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0A1416))
            .border(1.5.dp, Gold.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
    ) {
        for (r in 0 until 3) {
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                for (c in 0 until 3) {
                    val idx = r * 3 + c
                    val valMark = cells[idx]
                    Box(
                        modifier = Modifier.weight(1f).fillMaxSize().border(0.5.dp, Color.White.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (valMark != null) {
                            ChristmasMark(valMark, 24.dp, highlighted = idx % 4 == 0)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FestiveMenuBtn(
    accent: Color,
    core: Color,
    surface: Color,
    pulse: Float,
    glow: Boolean,
    icon: IconKind,
    title: String,
    subtitle: String,
    muted: Color,
    onPress: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (glow) Modifier.shadow((16f * pulse).dp, RoundedCornerShape(16.dp), ambientColor = accent, spotColor = accent)
                else Modifier
            )
            .clip(RoundedCornerShape(16.dp))
            .background(surface)
            .border(2.dp, if (glow) core else Color(0xFF394152), RoundedCornerShape(16.dp))
            .clickable(onClick = onPress)
            .padding(vertical = 18.dp, horizontal = 22.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionSymbol(icon, core, 28.dp)
                Text(title, color = core, fontSize = 26.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
            }
            Text(subtitle, color = muted, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun OptionsCard(bg: Color, border: Color, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.5.dp, border, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        content()
    }
}

@Composable
private fun ChoiceChip(label: String, active: Boolean, accent: Color, textColor: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) accent.copy(alpha = 0.24f) else Color.Transparent)
            .border(1.5.dp, if (active) accent else accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (active) Color.White else textColor, fontSize = 10.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ActionBtn(icon: IconKind, label: String, border: Color, core: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xEB081E1B))
            .border(2.dp, border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ActionSymbol(icon, core, 18.dp)
        Spacer(Modifier.width(8.dp))
        Text(label, color = core, fontSize = 16.sp, fontWeight = FontWeight.Black, letterSpacing = 2.5.sp)
    }
}

@Composable
private fun FooterBtn(icon: IconKind, label: String, border: Color, core: Color, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.4f)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xEB081E1B))
            .border(2.dp, border, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ActionSymbol(icon, core, 16.dp)
        Text(label, color = core, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
    }
}

@Composable
private fun ChristmasMark(mark: String, size: Dp, highlighted: Boolean = false) {
    val isO = mark == "O"
    val outer = if (isO) Crimson else Frost
    val core = if (isO) CrimsonCore else FrostCore

    Canvas(modifier = Modifier.size(size)) {
        val s = this.size.minDimension
        val strokeW = max(7f, s * 0.14f)
        val haloW = strokeW * if (highlighted) 2.2f else 1.85f
        val pad = s * 0.21f
        val dash = PathEffect.dashPathEffect(floatArrayOf(s * 0.14f, s * 0.10f), 0f)

        if (highlighted) {
            drawCircle(
                brush = Brush.radialGradient(listOf(outer.copy(alpha = 0.45f), Color.Transparent)),
                radius = s * 0.5f,
                center = Offset(s / 2f, s / 2f)
            )
        }

        if (isO) {
            drawRoundRect(
                color = Gold,
                topLeft = Offset(s * 0.43f, s * 0.06f),
                size = Size(s * 0.14f, s * 0.11f),
                cornerRadius = CornerRadius(6f, 6f)
            )
            val center = Offset(s / 2f, s * 0.54f)
            val r = s * 0.31f
            if (highlighted) drawCircle(outer.copy(alpha = 0.36f), r, center, style = Stroke(haloW))
            drawCircle(outer, r, center, style = Stroke(strokeW))
            drawCircle(core, r, center, style = Stroke(strokeW * 0.32f, pathEffect = dash))
        } else {
            if (highlighted) {
                drawLine(outer.copy(alpha = 0.36f), Offset(pad, pad), Offset(s - pad, s - pad), haloW, StrokeCap.Round)
                drawLine(outer.copy(alpha = 0.36f), Offset(s - pad, pad), Offset(pad, s - pad), haloW, StrokeCap.Round)
            }
            drawLine(outer, Offset(pad, pad), Offset(s - pad, s - pad), strokeW, StrokeCap.Round)
            drawLine(outer, Offset(s - pad, pad), Offset(pad, s - pad), strokeW, StrokeCap.Round)
            drawLine(core, Offset(pad, pad), Offset(s - pad, s - pad), strokeW * 0.34f, StrokeCap.Round, pathEffect = dash)
            drawLine(core, Offset(s - pad, pad), Offset(pad, s - pad), strokeW * 0.34f, StrokeCap.Round, pathEffect = dash)
        }
    }
}

@Composable
private fun ActionSymbol(kind: IconKind, color: Color, size: Dp) {
    Canvas(modifier = Modifier.size(size)) {
        val sx = this.size.width / 28f
        val stroke = Stroke(width = 2.2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (kind) {
            IconKind.MEN -> {
                drawCircle(color, 3.4f * sx, Offset(9.5f * sx, 8.5f * sx), style = stroke)
                drawCircle(color, 2.9f * sx, Offset(19.5f * sx, 9.5f * sx), style = stroke)
                drawPath(Path().apply {
                    moveTo(3.5f * sx, 22.5f * sx)
                    cubicTo(3.5f * sx, 16.5f * sx, 15.5f * sx, 16.5f * sx, 15.5f * sx, 22.5f * sx)
                }, color, style = stroke)
            }
            IconKind.ROBO -> {
                drawLine(color, Offset(14f * sx, 2.5f * sx), Offset(14f * sx, 6.5f * sx), 2.1f * sx, StrokeCap.Round)
                drawCircle(color, 1.4f * sx, Offset(14f * sx, 2.5f * sx))
                drawRoundRect(color, Offset(5.5f * sx, 7f * sx), Size(17f * sx, 14.5f * sx), CornerRadius(4f * sx, 4f * sx), style = stroke)
                drawCircle(color, 1.7f * sx, Offset(10.5f * sx, 13.5f * sx))
                drawCircle(color, 1.7f * sx, Offset(17.5f * sx, 13.5f * sx))
                drawLine(color, Offset(10f * sx, 18f * sx), Offset(18f * sx, 18f * sx), 2.1f * sx, StrokeCap.Round)
            }
            IconKind.GEAR -> {
                drawCircle(color, 4.2f * sx, Offset(14f * sx, 14f * sx), style = stroke)
                drawLine(color, Offset(14f * sx, 3.5f * sx), Offset(14f * sx, 6.5f * sx), 2.2f * sx, StrokeCap.Round)
                drawLine(color, Offset(14f * sx, 21.5f * sx), Offset(14f * sx, 24.5f * sx), 2.2f * sx, StrokeCap.Round)
                drawLine(color, Offset(3.5f * sx, 14f * sx), Offset(6.5f * sx, 14f * sx), 2.2f * sx, StrokeCap.Round)
                drawLine(color, Offset(21.5f * sx, 14f * sx), Offset(24.5f * sx, 14f * sx), 2.2f * sx, StrokeCap.Round)
            }
            IconKind.RESTART -> drawArc(color, -35f, 300f, false, Offset(5.5f * sx, 5.5f * sx), Size(17f * sx, 17f * sx), style = stroke)
            IconKind.EXIT -> {
                drawLine(color, Offset(6.5f * sx, 6.5f * sx), Offset(21.5f * sx, 21.5f * sx), 2.6f * sx, StrokeCap.Round)
                drawLine(color, Offset(21.5f * sx, 6.5f * sx), Offset(6.5f * sx, 21.5f * sx), 2.6f * sx, StrokeCap.Round)
            }
            IconKind.UNDO -> drawPath(Path().apply {
                moveTo(8.5f * sx, 8.5f * sx); lineTo(4.5f * sx, 12.5f * sx); lineTo(8.5f * sx, 16.5f * sx)
                moveTo(5.5f * sx, 12.5f * sx); lineTo(16.5f * sx, 12.5f * sx)
            }, color, style = stroke)
            IconKind.NEXT -> drawPath(Path().apply {
                moveTo(5.5f * sx, 14f * sx); lineTo(21.5f * sx, 14f * sx)
                moveTo(15.5f * sx, 8f * sx); lineTo(21.5f * sx, 14f * sx); lineTo(15.5f * sx, 20f * sx)
            }, color, style = stroke)
            IconKind.HOME -> drawPath(Path().apply {
                moveTo(4.5f * sx, 12.5f * sx); lineTo(14f * sx, 4.5f * sx); lineTo(23.5f * sx, 12.5f * sx)
                moveTo(8f * sx, 11f * sx); lineTo(8f * sx, 22.5f * sx); lineTo(20f * sx, 22.5f * sx); lineTo(20f * sx, 11f * sx)
            }, color, style = stroke)
            IconKind.MUSIC -> {
                drawCircle(color, 3f * sx, Offset(8.5f * sx, 20.5f * sx), style = stroke)
                drawCircle(color, 3f * sx, Offset(19.5f * sx, 18.5f * sx), style = stroke)
                drawPath(Path().apply {
                    moveTo(11.5f * sx, 20.5f * sx); lineTo(11.5f * sx, 7f * sx); lineTo(22.5f * sx, 5f * sx); lineTo(22.5f * sx, 18.5f * sx)
                }, color, style = stroke)
            }
            IconKind.SOUND_FX -> {
                drawPath(Path().apply {
                    moveTo(5f * sx, 11f * sx); lineTo(10f * sx, 11f * sx); lineTo(15.5f * sx, 6.5f * sx)
                    lineTo(15.5f * sx, 21.5f * sx); lineTo(10f * sx, 17f * sx); lineTo(5f * sx, 17f * sx); close()
                }, color, style = stroke)
                drawArc(color, -45f, 90f, false, Offset(14f * sx, 8f * sx), Size(12f * sx, 12f * sx), style = stroke)
            }
            IconKind.VIBRATION -> {
                drawRoundRect(color, Offset(10f * sx, 5f * sx), Size(8f * sx, 18f * sx), CornerRadius(2f * sx, 2f * sx), style = stroke)
                drawLine(color, Offset(5f * sx, 9f * sx), Offset(5f * sx, 19f * sx), 2.1f * sx, StrokeCap.Round)
                drawLine(color, Offset(23f * sx, 9f * sx), Offset(23f * sx, 19f * sx), 2.1f * sx, StrokeCap.Round)
            }
            IconKind.HELP -> {
                drawCircle(color, 10.5f * sx, Offset(14f * sx, 14f * sx), style = stroke)
                drawArc(color, 180f, 220f, false, Offset(10.5f * sx, 8f * sx), Size(7f * sx, 7f * sx), style = stroke)
                drawCircle(color, 1.4f * sx, Offset(14f * sx, 20.5f * sx))
            }
            IconKind.EYE -> {
                drawPath(Path().apply {
                    moveTo(3f * sx, 14f * sx)
                    quadraticTo(14f * sx, 5.5f * sx, 25f * sx, 14f * sx)
                    quadraticTo(14f * sx, 22.5f * sx, 3f * sx, 14f * sx)
                }, color, style = stroke)
                drawCircle(color, 3f * sx, Offset(14f * sx, 14f * sx))
            }
        }
    }
}

@Composable
private fun BackdropLayer(
    isWinter: Boolean,
    lightPhase: Float,
    discoAngle: Float,
    iceShimmer: Float,
    showHeroTree: Boolean
) {
    if (!isWinter) {
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFF07090E)))
        return
    }
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF06151D), Color(0xFF0B2522), Color(0xFF130D24))
            )
        )

        val treeBack = Color(0xFF0B2922)
        listOf(0.06f, 0.2f, 0.36f, 0.52f, 0.68f, 0.84f, 0.96f).forEachIndexed { i, pos ->
            val cx = w * pos
            val baseY = h * 0.94f
            val th = (110f + (i % 3) * 34f) * (h / 800f)
            val tw = (50f + (i % 2) * 16f) * (w / 400f)
            drawPath(
                Path().apply {
                    moveTo(cx, baseY - th); lineTo(cx - tw, baseY); lineTo(cx + tw, baseY); close()
                },
                color = treeBack,
                alpha = 0.72f
            )
        }

        rotate(degrees = discoAngle, pivot = Offset(w * 0.5f, h * 0.12f)) {
            val len = max(w, h) * 1.1f
            val cx = w * 0.5f
            val cy = h * 0.12f
            listOf(
                Triple(Color(0xFFFF2A6D), cx - len * 0.34f, cx - len * 0.08f),
                Triple(Color(0xFF00F5D4), cx - len * 0.06f, cx + len * 0.14f),
                Triple(Color(0xFFFFD166), cx + len * 0.16f, cx + len * 0.36f),
                Triple(Color(0xFFC77DFF), cx + len * 0.38f, cx + len * 0.56f)
            ).forEach { (col, x1, x2) ->
                drawPath(
                    Path().apply { moveTo(cx, cy); lineTo(x1, h); lineTo(x2, h); close() },
                    brush = Brush.verticalGradient(listOf(col.copy(alpha = 0.18f), Color.Transparent))
                )
            }
        }

        if (showHeroTree) {
            val cx = w * 0.5f
            val baseY = h * 0.90f
            val sc = min(w / 380f, h / 820f)
            drawRoundRect(Color(0xFF4A2C18), Offset(cx - 14f * sc, baseY - 16f * sc), Size(28f * sc, 36f * sc), CornerRadius(4f * sc, 4f * sc))
            listOf(Triple(225f, 126f, 56f), Triple(172f, 66f, 86f), Triple(118f, 10f, 118f)).forEach { (top, bot, halfW) ->
                val p = Path().apply {
                    moveTo(cx, baseY - top * sc); lineTo(cx - halfW * sc, baseY - bot * sc); lineTo(cx + halfW * sc, baseY - bot * sc); close()
                }
                drawPath(p, Color(0xFF0D3B2E).copy(alpha = 0.82f))
                drawPath(p, PineGlow.copy(alpha = 0.85f), style = Stroke(2f))
            }
            drawCircle(Gold.copy(alpha = 0.35f * lightPhase), 22f * sc, Offset(cx, baseY - 232f * sc))
            drawCircle(GoldCore, 9f * sc, Offset(cx, baseY - 232f * sc))
        }

        listOf(
            Triple(0.14f, 0.22f, 12f), Triple(0.86f, 0.27f, 14f),
            Triple(0.10f, 0.62f, 10f), Triple(0.90f, 0.68f, 13f)
        ).forEach { (fx, fy, r) ->
            val x = w * fx; val y = h * fy
            drawLine(FrostCore.copy(alpha = iceShimmer), Offset(x - r, y), Offset(x + r, y), 2f, StrokeCap.Round)
            drawLine(FrostCore.copy(alpha = iceShimmer), Offset(x, y - r), Offset(x, y + r), 2f, StrokeCap.Round)
        }

        listOf(
            0.08f to Crimson, 0.20f to Gold, 0.32f to Frost, 0.44f to PineGlow,
            0.56f to Crimson, 0.68f to Gold, 0.80f to Frost, 0.92f to PineGlow
        ).forEachIndexed { i, (fx, col) ->
            val bx = w * fx; val by = if (i % 2 == 0) 58f else 72f
            drawCircle(col.copy(alpha = 0.28f * lightPhase), 20f, Offset(bx, by))
            drawCircle(col.copy(alpha = 0.55f + 0.45f * lightPhase), 9f, Offset(bx, by))
        }
    }
}

@Composable
private fun SnowfallLayer(enabled: Boolean = true) {
    if (!enabled) return
    val flakes = remember {
        val rng = Random(20261225)
        List(36) { idx ->
            FlakeSpec(
                xFrac = rng.nextFloat(),
                yFrac = rng.nextFloat(),
                speedPerSec = 0.12f + rng.nextFloat() * 0.16f,
                radiusPx = 4f + rng.nextFloat() * 6f,
                swayPx = 12f + rng.nextFloat() * 22f,
                phase = rng.nextFloat() * (2f * PI).toFloat(),
                alpha = 0.55f + rng.nextFloat() * 0.45f,
                isFrost = idx % 3 == 0
            )
        }
    }
    val startNanos = remember { System.nanoTime() }
    var nowNanos by remember { mutableStateOf(startNanos) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { nowNanos = it }
        }
    }
    Canvas(modifier = Modifier.fillMaxSize()) {
        val elapsedSec = (nowNanos - startNanos) / 1_000_000_000f
        flakes.forEach { f ->
            val y = ((f.yFrac + elapsedSec * f.speedPerSec) % 1f) * size.height
            val sway = sin((elapsedSec * 1.6f + f.phase).toDouble()).toFloat() * f.swayPx
            val x = (f.xFrac * size.width + sway).mod(size.width)
            val color = if (f.isFrost) FrostCore else Color.White
            drawCircle(color.copy(alpha = f.alpha * 0.25f), f.radiusPx * 1.8f, Offset(x, y))
            drawCircle(color.copy(alpha = f.alpha), f.radiusPx, Offset(x, y))
        }
    }
}