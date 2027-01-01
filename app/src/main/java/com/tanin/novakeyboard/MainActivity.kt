package com.tanin.novakeyboard

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.content.pm.ActivityInfo
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.view.*
import android.widget.*
import android.graphics.Color
import android.view.Gravity
import android.opengl.Matrix
import java.nio.*
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

class MainActivity : Activity() {
    private lateinit var game: GameView
    private lateinit var status: TextView
    private val ui = Handler(Looper.getMainLooper())
    private val refresh = object : Runnable {
        override fun run() {
            if (::game.isInitialized && ::status.isInitialized) {
                status.text = game.renderer.status
                ui.postDelayed(this, 250)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = 5894 or 1024 or 512 or 4096

        game = GameView()
        val root = FrameLayout(this)
        root.addView(game)

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(14, 7, 14, 7)
            setBackgroundColor(0xd9081115.toInt())
        }
        val title = TextView(this).apply {
            text = "GLOBAL AIR DEFENSE     /     AIRSPACE COMMAND"
            textSize = 13f
            setTextColor(0xffd9e7df.toInt())
            typeface = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
        }
        status = TextView(this).apply {
            text = "RADAR SEARCHING  •  SECTOR 04"
            textSize = 10f
            setTextColor(0xff8bd5c0.toInt())
        }
        header.addView(title)
        header.addView(status)
        root.addView(header, FrameLayout.LayoutParams(-1, 54, Gravity.TOP))

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(8, 4, 8, 4)
            setBackgroundColor(0xe5080d10.toInt())
        }

        fun spinner(items: Array<String>, weight: Float, onSelect: (Int) -> Unit): Spinner {
            val s = Spinner(this)
            s.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, items)
            s.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) {}
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) { onSelect(position) }
            }
            controls.addView(s, LinearLayout.LayoutParams(0, 48, weight))
            return s
        }

        spinner(arrayOf("C-RAM CENTURION", "PHALANX CIWS", "TYPE 1130", "PANTSIR-S1", "IRON DOME"), 1.45f) {
            game.renderer.system = it
            game.renderer.resetAmmo()
        }
        spinner(arrayOf("BATTLEFIELD", "NIGHT BASE", "OPEN SEA", "MOUNTAIN", "DESERT"), 1.05f) {
            game.renderer.environment = it
        }
        spinner(arrayOf("MISSION", "FREE SIMULATION"), .95f) {
            game.renderer.freeMode = it == 1
        }

        val lock = Button(this).apply {
            text = "AUTO TRACK"
            setOnClickListener {
                game.renderer.locked = !game.renderer.locked
                text = if (game.renderer.locked) "TRACKING" else "AUTO TRACK"
            }
        }
        controls.addView(lock)

        val fire = Button(this).apply {
            text = "FIRE OFF"
            setTextColor(Color.WHITE)
            setBackgroundColor(0xff8d3024.toInt())
            setOnClickListener {
                game.renderer.firing = !game.renderer.firing
                text = if (game.renderer.firing) "FIRE ON" else "FIRE OFF"
            }
        }
        controls.addView(fire)
        root.addView(controls, FrameLayout.LayoutParams(-1, 58, Gravity.BOTTOM))

        val hint = TextView(this).apply {
            text = "DRAG LEFT / RIGHT TO TRAVERSE     •     DRAG UP / DOWN TO ELEVATE"
            textSize = 9f
            gravity = Gravity.CENTER
            setTextColor(0xffd8dfd8.toInt())
            setBackgroundColor(0x88070b0c.toInt())
        }
        root.addView(hint, FrameLayout.LayoutParams(-1, 20, Gravity.BOTTOM).apply { bottomMargin = 58 })
        setContentView(root)
        ui.post(refresh)
    }

    override fun onResume() { super.onResume(); if (::game.isInitialized) game.onResume(); ui.post(refresh) }
    override fun onPause() { ui.removeCallbacks(refresh); if (::game.isInitialized) game.onPause(); super.onPause() }

    inner class GameView(context: Activity) : GLSurfaceView(context) {
        val renderer = DefenseRenderer()
        private var lastX = 0f
        private var lastY = 0f
        init {
            setEGLContextClientVersion(2)
            setRenderer(renderer)
            renderMode = RENDERMODE_CONTINUOUSLY
            setOnTouchListener { _, e ->
                when (e.action) {
                    MotionEvent.ACTION_DOWN -> { lastX = e.x; lastY = e.y; true }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = e.x - lastX
                        val dy = e.y - lastY
                        lastX = e.x; lastY = e.y
                        renderer.yaw = (renderer.yaw - dx * .006f).coerceIn(-1.35f, 1.35f)
                        renderer.pitch = (renderer.pitch + dy * .004f).coerceIn(-.18f, .72f)
                        true
                    }
                    else -> false
                }
            }
        }
    }
}

class DefenseRenderer : GLSurfaceView.Renderer {
    @Volatile var yaw = 0f
    @Volatile var pitch = .10f
    @Volatile var firing = false
    @Volatile var locked = false
    @Volatile var system = 0
    @Volatile var environment = 0
    @Volatile var freeMode = false
    @Volatile var status = "RADAR SEARCHING  •  SECTOR 04"
    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val model = FloatArray(16)
    private val temp = FloatArray(16)
    private var program = 0
    private var position = 0
    private var color = 0
    private var time = 0f
    private var lastTime = 0L
    private var barrelSpin = 0f
    private var fireTimer = 0f
    private var spawnTimer = 1.2f
    private var ammo = 450
    private var kills = 0
    private var shots = 0
    private var wave = 1
    private var selectedTarget = -1
    private val targets = mutableListOf<Target>()
    private val vs = "attribute vec3 p; uniform mat4 m; varying float fog; varying float height; void main(){vec4 w=m*vec4(p,1.0); gl_Position=w; fog=clamp((-w.z/w.w-8.0)/70.0,0.0,0.55); height=p.y;}"
    private val fs = "precision mediump float; uniform vec4 col; varying float fog; varying float height; void main(){vec3 lit=col.rgb*(0.88+0.12*max(height,0.0)); vec3 sky=vec3(0.43,0.53,0.58); gl_FragColor=vec4(mix(lit,sky,fog),col.a);}"

    private data class Target(var x: Float, var y: Float, var z: Float, val kind: Int, var hp: Int, var alive: Boolean = true, var phase: Float = 0f)

    fun resetAmmo() { ammo = when (system) { 2 -> 500; 3 -> 150; 4 -> 24; else -> 450 } }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(.48f, .56f, .61f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        val v = shader(35633, vs)
        val f = shader(35632, fs)
        program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, v)
        GLES20.glAttachShader(program, f)
        GLES20.glLinkProgram(program)
        position = GLES20.glGetAttribLocation(program, "p")
        color = GLES20.glGetUniformLocation(program, "col")
        if (targets.isEmpty()) spawnWave()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        Matrix.perspectiveM(projection, 0, 55f, width.toFloat() / height.coerceAtLeast(1), .1f, 140f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = if (lastTime == 0L) .016f else ((now - lastTime) / 1_000_000_000f).coerceIn(.001f, .05f)
        lastTime = now
        time += dt
        updateGame(dt)
        val sky = when (environment) {
            1 -> floatArrayOf(.035f, .055f, .085f)
            2 -> floatArrayOf(.34f, .48f, .58f)
            3 -> floatArrayOf(.52f, .61f, .68f)
            4 -> floatArrayOf(.68f, .52f, .34f)
            else -> floatArrayOf(.43f, .54f, .59f)
        }
        GLES20.glClearColor(sky[0], sky[1], sky[2], 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        Matrix.setLookAtM(view, 0, 0f, 2.65f, 6.4f, 0f, 1f, -10f, 0f, 1f, 0f)
        GLES20.glUseProgram(program)

        drawEnvironment()
        drawTargets()
        drawWeapon()
        status = "WAVE $wave   •   HOSTILES ${targets.count { it.alive }}   •   KILLS $kills   •   AMMO $ammo"
    }

    private fun updateGame(dt: Float) {
        spawnTimer -= dt
        if (spawnTimer <= 0f && targets.count { it.alive } < if (freeMode) 5 else 3) {
            spawnTarget()
            spawnTimer = if (freeMode) 2.8f else 3.6f
        }
        targets.forEach { target ->
            if (target.alive) {
                target.phase += dt
                target.x += (if (target.x < 0) 1f else -1f) * dt * (1.2f + target.kind * .35f)
                target.z += dt * (if (target.kind == 3) 1.4f else .55f)
                target.y += sin(target.phase * 1.3f) * dt * .22f
                if (target.z > 2f) { target.alive = false }
            }
        }
        if (locked) {
            val target = bestTarget()
            if (target != null) {
                val desiredYaw = atan2(-target.x, -target.z)
                val desiredPitch = atan2(target.y - .72f, sqrt(target.x * target.x + target.z * target.z))
                yaw += (desiredYaw - yaw) * (dt * 2.5f).coerceAtMost(1f)
                pitch += (desiredPitch - pitch) * (dt * 2.5f).coerceAtMost(1f)
            }
        }
        if (firing && ammo > 0) {
            fireTimer -= dt
            if (fireTimer <= 0f) {
                fireTimer = when (system) { 2 -> .055f; 0, 1 -> .075f; 3 -> .32f; else -> .55f }
                ammo--
                shots++
                val target = bestTarget()
                if (target != null) {
                    val dy = abs(atan2(-target.x, -target.z) - yaw)
                    val dp = abs(atan2(target.y - .72f, sqrt(target.x * target.x + target.z * target.z)) - pitch)
                    val accuracy = if (system == 4) .10f else .055f
                    if (dy < accuracy && dp < accuracy && target.z < -8f) {
                        target.hp--
                        if (target.hp <= 0) { target.alive = false; kills++ }
                    }
                }
            }
        } else fireTimer = 0f
        if (targets.none { it.alive } && !freeMode && spawnTimer < 0f) { wave++; spawnTimer = 2.5f; spawnWave() }
        if (targets.size > 18) targets.removeAll { !it.alive }
        barrelSpin += if (firing && ammo > 0) dt * if (system == 2) 38f else 25f else -barrelSpin * dt * 3f
    }

    private fun bestTarget(): Target? {
        val alive = targets.filter { it.alive }
        if (alive.isEmpty()) return null
        return alive.minByOrNull { abs(atan2(-it.x, -it.z) - yaw) + abs(atan2(it.y - .72f, sqrt(it.x * it.x + it.z * it.z)) - pitch) }
    }

    private fun spawnWave() {
        repeat(3) { spawnTarget() }
    }

    private fun spawnTarget() {
        val kind = (wave + targets.size + (time * 2).toInt()) % 4
        val side = if ((targets.size + wave) % 2 == 0) -1f else 1f
        targets.add(Target(side * (8f + (targets.size % 3)), 5.0f + (targets.size % 3) * 1.2f, -25f - (targets.size % 4) * 4f, kind, if (kind == 3) 1 else 3))
    }

    private fun drawEnvironment() {
        val ground = when (environment) {
            1 -> floatArrayOf(.10f,.13f,.16f)
            2 -> floatArrayOf(.10f,.25f,.31f)
            3 -> floatArrayOf(.25f,.29f,.25f)
            4 -> floatArrayOf(.58f,.42f,.25f)
            else -> floatArrayOf(.22f,.27f,.23f)
        }
        box(0f, -.5f, -18f, 70f, .45f, 75f, ground[0], ground[1], ground[2])
        when (environment) {
            2 -> {
                for (i in -3..3) box(i * 8f, -.19f, -20f, 7.8f, .04f, 60f, .08f, .22f, .29f)
                box(0f, -.03f, -16f, 8f, .25f, 18f, .20f, .22f, .23f)
            }
            3 -> {
                for (i in -3..3) mountain(i * 9f, -1.1f, -34f - abs(i) * 2f, 6f + abs(i) * .8f, 10f + abs(i) * .8f, .24f, .29f, .25f)
                box(0f, -.20f, -9f, 5f, .08f, 28f, .17f, .19f, .17f)
            }
            4 -> {
                for (i in -4..4) mountain(i * 8f, -1.0f, -33f - (i % 2) * 3f, 8f, 3f + abs(i % 3), .62f, .45f, .28f)
            }
            else -> {
                box(0f, -.25f, -8f, 5f, .12f, 28f, .19f, .22f, .21f)
                for (i in -3..3) {
                    box(i * 7f, 1.3f, -29f, 4.8f, 2.6f, 3f, .29f, .33f, .31f)
                    box(i * 7f, 2.65f, -29f, 4.8f, .1f, 3f, .16f, .19f, .18f)
                }
            }
        }
        if (environment == 1) {
            for (i in -4..4) {
                box(i * 7f, .03f, -13f, .08f, .08f, 3f, .30f, .55f, .28f)
            }
        }
    }

    private fun drawWeapon() {
        val mount = when (system) { 3 -> floatArrayOf(.31f,.34f,.30f); 4 -> floatArrayOf(.38f,.39f,.35f); else -> floatArrayOf(.25f,.29f,.26f) }
        cyl(0f, -.08f, 1.5f, 1.65f, .42f, .20f, .23f, .21f)
        cyl(0f, .20f, 1.5f, 1.42f, .22f, .36f, .39f, .34f)
        cyl(0f, .42f, 1.5f, 1.22f, .20f, .10f, .13f, .12f)
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, 0f, .72f, 1.5f)
        Matrix.rotateM(model, 0, yaw * 57.29578f, 0f, 1f, 0f)
        Matrix.rotateM(model, 0, pitch * 57.29578f, 1f, 0f, 0f)
        part(0f, 0f, 0f, 1.75f, .68f, 1.25f, mount[0], mount[1], mount[2])
        part(0f, .10f, .42f, 1.12f, .48f, .68f, .17f, .20f, .18f)
        part(-.72f, .04f, -.4f, .16f, .22f, .95f, .10f, .13f, .11f)
        part(.72f, .04f, -.4f, .16f, .22f, .95f, .10f, .13f, .11f)
        val barrels = if (system == 4) 1 else if (system == 3) 2 else if (system == 2) 11 else 6
        for (i in 0 until barrels) {
            val ang = i * (2f * PI.toFloat() / barrels) + barrelSpin
            val radius = if (barrels == 1) 0f else if (barrels > 8) .46f else .34f
            val xx = cos(ang) * radius
            val yy = sin(ang) * radius
            val length = if (system == 4) 2.0f else 2.3f
            part(xx, yy, -1.42f, .11f, .11f, length, .09f, .11f, .10f)
            part(xx, yy, -2.58f, .14f, .14f, .18f, .035f, .04f, .035f)
        }
        part(0f, .58f, .12f, .65f, .16f, .38f, .38f, .42f, .38f)
        part(0f, .82f, .1f, .50f, .22f, .32f, .12f, .16f, .14f)
        if (firing && ammo > 0) {
            part(0f, 0f, -3.4f, .22f, .22f, .55f, 1f, .48f, .10f)
        }
    }

    private fun drawTargets() {
        targets.forEach { target ->
            if (!target.alive) return@forEach
            val x = target.x; val y = target.y; val z = target.z
            val scale = when (target.kind) { 0 -> 1.0f; 1 -> 1.2f; 2 -> .72f; else -> .48f }
            val body = if (target.kind == 3) floatArrayOf(.20f,.23f,.24f) else floatArrayOf(.48f,.52f,.54f)
            box(x, y, z, .28f * scale, .22f * scale, 1.9f * scale, body[0], body[1], body[2])
            box(x, y, z - .05f, 2.5f * scale, .08f * scale, .62f * scale, body[0] * .9f, body[1] * .9f, body[2] * .9f)
            box(x, y + .12f * scale, z + .66f * scale, .78f * scale, .08f * scale, .42f * scale, .35f,.39f,.40f)
            box(x, y, z - .78f * scale, .08f * scale, .42f * scale, .35f * scale, .34f,.37f,.38f)
            if (target.kind == 1) {
                box(x, y - .16f, z, 3.0f, .07f, .12f, .42f,.45f,.46f)
            }
            if (target.kind == 2) {
                cyl(x, y + .17f, z, .65f, .035f, .20f,.22f,.23f)
                box(x, y - .12f, z, .20f, .38f, .55f, .35f,.37f,.38f)
            }
        }
    }

    private fun mountain(x: Float, y: Float, z: Float, width: Float, height: Float, r: Float, g: Float, b: Float) {
        val mesh = floatArrayOf(-.5f,0f,-.5f, .5f,0f,-.5f, 0f,1f,0f, .5f,0f,-.5f, .5f,0f,.5f, 0f,1f,0f, .5f,0f,.5f, -.5f,0f,.5f, 0f,1f,0f, -.5f,0f,.5f, -.5f,0f,-.5f, 0f,1f,0f)
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, x, y, z)
        draw(mesh, width, height, width, r, g, b)
    }

    private fun part(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float) {
        val save = model.copyOf()
        Matrix.translateM(model, 0, x, y, z)
        draw(cube, sx, sy, sz, r, g, b)
        System.arraycopy(save, 0, model, 0, 16)
    }

    private fun box(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float) {
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, x, y, z)
        draw(cube, sx, sy, sz, r, g, b)
    }

    private fun cyl(x: Float, y: Float, z: Float, radius: Float, length: Float, r: Float, g: Float, b: Float) {
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, x, y, z)
        Matrix.rotateM(model, 0, 90f, 1f, 0f, 0f)
        draw(cylinder, radius, radius, length, r, g, b)
    }

    private fun draw(mesh: FloatArray, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float) {
        val scaled = model.copyOf()
        Matrix.scaleM(scaled, 0, sx, sy, sz)
        Matrix.multiplyMM(temp, 0, view, 0, scaled, 0)
        val out = FloatArray(16)
        Matrix.multiplyMM(out, 0, projection, 0, temp, 0)
        val buffer = ByteBuffer.allocateDirect(mesh.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        buffer.put(mesh).position(0)
        GLES20.glEnableVertexAttribArray(position)
        GLES20.glVertexAttribPointer(position, 3, GLES20.GL_FLOAT, false, 12, buffer)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "m"), 1, false, out, 0)
        GLES20.glUniform4f(color, r, g, b, 1f)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.size / 3)
        GLES20.glDisableVertexAttribArray(position)
    }

    private fun shader(type: Int, source: String): Int {
        val id = GLES20.glCreateShader(type)
        GLES20.glShaderSource(id, source)
        GLES20.glCompileShader(id)
        return id
    }

    companion object {
        private val cube = floatArrayOf(
            -.5f,-.5f,.5f, .5f,-.5f,.5f, .5f,.5f,.5f, -.5f,-.5f,.5f, .5f,.5f,.5f, -.5f,.5f,.5f,
            -.5f,-.5f,-.5f, -.5f,.5f,-.5f, .5f,.5f,-.5f, -.5f,-.5f,-.5f, .5f,.5f,-.5f, .5f,-.5f,-.5f,
            -.5f,-.5f,.5f, -.5f,.5f,.5f, -.5f,.5f,-.5f, -.5f,-.5f,.5f, -.5f,.5f,-.5f, -.5f,-.5f,-.5f,
            .5f,-.5f,.5f, .5f,-.5f,-.5f, .5f,.5f,-.5f, .5f,-.5f,.5f, .5f,.5f,-.5f, .5f,.5f,.5f,
            -.5f,.5f,.5f, .5f,.5f,.5f, .5f,.5f,-.5f, -.5f,.5f,.5f, .5f,.5f,-.5f, -.5f,.5f,-.5f,
            -.5f,-.5f,.5f, -.5f,-.5f,-.5f, .5f,-.5f,-.5f, -.5f,-.5f,.5f, .5f,-.5f,-.5f, .5f,-.5f,.5f
        )
        private val cylinder = FloatArray(24 * 18).also {
            val list = ArrayList<Float>()
            for (i in 0..23) {
                val p = i * 2 * PI / 24
                val q = (i + 1) * 2 * PI / 24
                val x = cos(p).toFloat() * .5f; val z = sin(p).toFloat() * .5f
                val xx = cos(q).toFloat() * .5f; val zz = sin(q).toFloat() * .5f
                floatArrayOf(x,-.5f,z, xx,-.5f,zz, xx,.5f,zz, x,-.5f,z, xx,.5f,zz, x,.5f,z).forEach { v -> list.add(v) }
            }
            list.toFloatArray()
        }
    }
}
