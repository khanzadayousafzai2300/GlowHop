package com.example.glowhop

import android.app.Activity
import android.content.Context
import android.graphics.*
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import kotlin.math.min
import kotlin.random.Random

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(GameView(this))
    }
}

class GameView(context: Context) : View(context) {
    private enum class State { READY, PLAYING, OVER }
    private class Gate(var x: Float, val gapY: Float, var passed: Boolean = false)

    // World is 800 units tall and scaled to fit any screen
    private val worldH = 800f
    private var worldW = 450f
    private val floorY = 740f
    private val bugX = 120f
    private val radius = 18f
    private val gateW = 70f
    private val gap = 190f
    private val spacing = 260f

    private var state = State.READY
    private var y = 350f
    private var velocity = 0f
    private var score = 0
    private var lastFrame = 0L
    private var overAt = 0L
    private val gates = mutableListOf<Gate>()
    private val prefs = context.getSharedPreferences("game", Context.MODE_PRIVATE)
    private var best = prefs.getInt("best", 0)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stars = List(60) { PointF(Random.nextFloat(), Random.nextFloat() * 700f) }

    private fun reset() {
        y = 350f
        velocity = 0f
        score = 0
        gates.clear()
        state = State.READY
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked != MotionEvent.ACTION_DOWN) return true
        when (state) {
            State.READY -> { state = State.PLAYING; velocity = -420f }
            State.PLAYING -> velocity = -420f
            State.OVER -> if (System.currentTimeMillis() - overAt > 600) reset()
        }
        return true
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        lastFrame = 0L
    }

    private fun update(dt: Float) {
        if (state != State.PLAYING) return
        velocity += 1300f * dt
        y += velocity * dt
        if (y < radius) { y = radius; velocity = 0f }

        val speed = 160f + min(score * 3f, 90f)
        gates.forEach { it.x -= speed * dt }
        gates.removeAll { it.x + gateW < 0 }
        if (gates.isEmpty() || gates.last().x < worldW - spacing) {
            gates.add(Gate(worldW, Random.nextFloat() * 350f + 195f))
        }

        for (g in gates) {
            if (!g.passed && g.x + gateW < bugX) { g.passed = true; score++ }
            val overlapsX = bugX + radius > g.x && bugX - radius < g.x + gateW
            val outsideGap = y - radius < g.gapY - gap / 2 || y + radius > g.gapY + gap / 2
            if (overlapsX && outsideGap) end()
        }
        if (y + radius > floorY) { y = floorY - radius; end() }
    }

    private fun end() {
        if (state == State.OVER) return
        state = State.OVER
        overAt = System.currentTimeMillis()
        if (score > best) {
            best = score
            prefs.edit().putInt("best", best).apply()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val now = System.nanoTime()
        val dt = if (lastFrame == 0L) 0f else min((now - lastFrame) / 1e9f, 0.033f)
        lastFrame = now

        val scale = height / worldH
        worldW = width / scale
        update(dt)

        canvas.scale(scale, scale)
        canvas.drawColor(Color.rgb(16, 20, 48))

        paint.color = Color.argb(180, 255, 255, 255)
        stars.forEach { canvas.drawCircle(it.x * worldW, it.y, 1.5f, paint) }

        paint.color = Color.rgb(150, 90, 220)
        for (g in gates) {
            canvas.drawRoundRect(g.x, -20f, g.x + gateW, g.gapY - gap / 2, 18f, 18f, paint)
            canvas.drawRoundRect(g.x, g.gapY + gap / 2, g.x + gateW, floorY + 20f, 18f, 18f, paint)
        }

        paint.color = Color.rgb(30, 70, 60)
        canvas.drawRect(0f, floorY, worldW, worldH, paint)

        // Firefly: glow, body, wing, eye
        paint.color = Color.argb(70, 255, 230, 90)
        canvas.drawCircle(bugX, y, radius * 2f, paint)
        paint.color = Color.rgb(255, 214, 60)
        canvas.drawCircle(bugX, y, radius, paint)
        paint.color = Color.argb(200, 190, 230, 255)
        val wingY = if (velocity < 0) y - 26f else y - 14f
        canvas.drawOval(bugX - 24f, wingY, bugX + 2f, wingY + 16f, paint)
        paint.color = Color.BLACK
        canvas.drawCircle(bugX + 8f, y - 4f, 4f, paint)

        paint.color = Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 64f
        canvas.drawText("$score", worldW / 2, 110f, paint)
        paint.textSize = 30f
        if (state == State.READY) canvas.drawText("Tap to fly", worldW / 2, 500f, paint)
        if (state == State.OVER) {
            canvas.drawText("Game Over", worldW / 2, 320f, paint)
            canvas.drawText("Best: $best", worldW / 2, 370f, paint)
            canvas.drawText("Tap to restart", worldW / 2, 420f, paint)
        }

        postInvalidateOnAnimation()
    }
}
