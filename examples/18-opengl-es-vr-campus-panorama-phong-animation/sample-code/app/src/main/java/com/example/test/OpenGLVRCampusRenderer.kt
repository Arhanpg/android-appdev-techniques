package com.example.test

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class OpenGLVRCampusRenderer(private val context: Context) : GLSurfaceView.Renderer {

    companion object {
        private const val TAG = "OpenGLVRCampusRenderer"
        const val DEFAULT_IOD = 0.08f
    }

    @Volatile var iod = DEFAULT_IOD // Interocular distance suited to -0.8f object depth
    @Volatile var rotY = 0f  // Yaw
    @Volatile var rotX = 0f  // Pitch
    @Volatile var rotZ = 0f  // Roll
    @Volatile var isSensorEnabled = true
    @Volatile var isAnimationRunning = true

    // Updated by java.util.Timer / TimerTask in OpenGLVRCampusSurfaceView
    @Volatile var sphereAngle = 0.0f
    @Volatile var avatarPhase = -0.95f

    private var viewportWidth = 1080
    private var viewportHeight = 1920

    // Left and Right Framebuffers (Step 1a)
    private val leftFBO = IntArray(1)
    private val leftTextureID = IntArray(1)
    private val leftDepthBuffer = IntArray(1)

    private val rightFBO = IntArray(1)
    private val rightTextureID = IntArray(1)
    private val rightDepthBuffer = IntArray(1)

    // Full-screen Quad for FBO texture rendering
    private val quadVertices = floatArrayOf(
        -1.0f, -1.0f, 0.0f, 0.0f,
         1.0f, -1.0f, 1.0f, 0.0f,
         1.0f,  1.0f, 1.0f, 1.0f,
        -1.0f, -1.0f, 0.0f, 0.0f,
         1.0f,  1.0f, 1.0f, 1.0f,
        -1.0f,  1.0f, 0.0f, 1.0f
    )

    private val quadBuffer: FloatBuffer = ByteBuffer.allocateDirect(quadVertices.size * 4).run {
        order(ByteOrder.nativeOrder())
        asFloatBuffer().apply { put(quadVertices); position(0) }
    }

    private val quadVertexShader = """
        attribute vec2 aPosition;
        attribute vec2 aTexCoord;
        varying vec2 vTexCoord;

        void main() {
            gl_Position = vec4(aPosition, 0.0, 1.0);
            vTexCoord = aTexCoord;
        }
    """.trimIndent()

    private val quadFragmentShader = """
        precision mediump float;
        varying vec2 vTexCoord;
        uniform sampler2D uTexture;

        void main() {
            gl_FragColor = texture2D(uTexture, vTexCoord);
        }
    """.trimIndent()

    private var quadProgram = 0
    private var quadPosHandle = 0
    private var quadTexHandle = 0
    private var quadSamplerHandle = 0

    lateinit var background360: SphericalVRBackground
    lateinit var gorillaPlane: GoldenGorillaPlane
    lateinit var redSphere: RedPhongSphere
    lateinit var avatarPlane: WanderingAvatarPlane

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.0f, 0.0f, 0.0f, 1.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)

        background360 = SphericalVRBackground()
        background360.loadTexture(context)

        gorillaPlane = GoldenGorillaPlane()
        gorillaPlane.loadTexture(context)

        redSphere = RedPhongSphere()

        avatarPlane = WanderingAvatarPlane()
        avatarPlane.loadTexture(context)

        val vShader = loadShader(GLES20.GL_VERTEX_SHADER, quadVertexShader)
        val fShader = loadShader(GLES20.GL_FRAGMENT_SHADER, quadFragmentShader)

        quadProgram = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, vShader)
            GLES20.glAttachShader(it, fShader)
            GLES20.glLinkProgram(it)
        }
        quadPosHandle = GLES20.glGetAttribLocation(quadProgram, "aPosition")
        quadTexHandle = GLES20.glGetAttribLocation(quadProgram, "aTexCoord")
        quadSamplerHandle = GLES20.glGetUniformLocation(quadProgram, "uTexture")
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportWidth = width.coerceAtLeast(2)
        viewportHeight = height.coerceAtLeast(1)

        val halfW = (viewportWidth / 2).coerceAtLeast(1)
        // Step 1a: Create Left and Right Framebuffers
        initFBO(halfW, viewportHeight, leftFBO, leftTextureID, leftDepthBuffer)
        initFBO(viewportWidth - halfW, viewportHeight, rightFBO, rightTextureID, rightDepthBuffer)
    }

    private fun initFBO(fboW: Int, fboH: Int, fbo: IntArray, tex: IntArray, depth: IntArray) {
        if (fbo[0] != 0) GLES20.glDeleteFramebuffers(1, fbo, 0)
        if (tex[0] != 0) GLES20.glDeleteTextures(1, tex, 0)
        if (depth[0] != 0) GLES20.glDeleteRenderbuffers(1, depth, 0)

        GLES20.glGenFramebuffers(1, fbo, 0)
        GLES20.glGenTextures(1, tex, 0)
        GLES20.glGenRenderbuffers(1, depth, 0)

        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex[0])
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, fboW, fboH, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, depth[0])
        GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, GLES20.GL_DEPTH_COMPONENT16, fboW, fboH)

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo[0])
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, tex[0], 0)
        GLES20.glFramebufferRenderbuffer(GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT, GLES20.GL_RENDERBUFFER, depth[0])

        val status = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER)
        if (status != GLES20.GL_FRAMEBUFFER_COMPLETE) {
            Log.e(TAG, "Framebuffer incomplete: status=$status")
        }

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
    }

    override fun onDrawFrame(gl: GL10?) {
        val halfW = (viewportWidth / 2).coerceAtLeast(1)
        val rightW = (viewportWidth - halfW).coerceAtLeast(1)
        val aspect = halfW.toFloat() / viewportHeight.coerceAtLeast(1).toFloat()

        // Proper natural VR perspective frustum (~76 deg vertical FOV)
        val nearZ = 0.1f
        val farZ = 100.0f
        val top = nearZ * 0.78f
        val bottom = -top
        val right = top * aspect
        val left = -right

        val screenZ = -1.0f
        val currentIOD = iod
        val frustumShift = (currentIOD / 2.0f) * (nearZ / abs(screenZ))

        val projMatrixLeft = FloatArray(16)
        val projMatrixRight = FloatArray(16)
        val viewMatrixLeft = FloatArray(16)
        val viewMatrixRight = FloatArray(16)

        // Step 1a: Stereoscopic Projection & View Matrices
        Matrix.frustumM(projMatrixLeft, 0, left + frustumShift, right + frustumShift, bottom, top, nearZ, farZ)
        Matrix.setLookAtM(viewMatrixLeft, 0, -currentIOD / 2.0f, 0f, 0.0f, 0f, 0f, screenZ, 0f, 1f, 0f)

        Matrix.frustumM(projMatrixRight, 0, left - frustumShift, right - frustumShift, bottom, top, nearZ, farZ)
        Matrix.setLookAtM(viewMatrixRight, 0, currentIOD / 2.0f, 0f, 0.0f, 0f, 0f, screenZ, 0f, 1f, 0f)

        // Apply 360° Gyro Sensor Rotation Angles
        applySensorRotation(viewMatrixLeft)
        applySensorRotation(viewMatrixRight)

        GLES20.glEnable(GLES20.GL_DEPTH_TEST)

        // Step 2c: Render Left Eye View into Left FBO
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, leftFBO[0])
        GLES20.glViewport(0, 0, halfW, viewportHeight)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        renderSceneObjects(projMatrixLeft, viewMatrixLeft)

        // Step 2c: Render Right Eye View into Right FBO
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, rightFBO[0])
        GLES20.glViewport(0, 0, rightW, viewportHeight)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        renderSceneObjects(projMatrixRight, viewMatrixRight)

        // Step 1b: Render Left and Right FBOs side-by-side on screen
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        // Render Left Eye Viewport (-1, 0, 0 side)
        GLES20.glViewport(0, 0, halfW, viewportHeight)
        drawFBOQuad(leftTextureID[0])

        // Render Right Eye Viewport (+1, 0, 0 side)
        GLES20.glViewport(halfW, 0, rightW, viewportHeight)
        drawFBOQuad(rightTextureID[0])
    }

    private fun applySensorRotation(viewMatrix: FloatArray) {
        Matrix.rotateM(viewMatrix, 0, rotX, 1f, 0f, 0f)
        Matrix.rotateM(viewMatrix, 0, rotY, 0f, 1f, 0f)
        Matrix.rotateM(viewMatrix, 0, rotZ, 0f, 0f, 1f)
    }

    private fun renderSceneObjects(projMatrix: FloatArray, viewMatrix: FloatArray) {
        val modelMatrix = FloatArray(16)
        val tempMatrix = FloatArray(16)
        val mvpMatrix = FloatArray(16)

        // 1. Draw 360° Spherical Imperial College Campus Background
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        background360.draw(mvpMatrix)

        // 2. Draw Spinning Red Phong Sphere (Light source at (0, 0, -10))
        // Positioned clearly beside the gorilla on the right with stereo depth
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0.30f, -0.02f, -0.78f)
        Matrix.rotateM(modelMatrix, 0, sphereAngle, 0f, 1f, 0f)
        Matrix.multiplyMM(tempMatrix, 0, viewMatrix, 0, modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, tempMatrix, 0)
        redSphere.draw(mvpMatrix, modelMatrix)

        // 3. Draw Golden Gorilla Plane at (0, 0, -0.8f) per step 3
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0.0f, -0.04f, 0.0f)
        Matrix.multiplyMM(tempMatrix, 0, viewMatrix, 0, modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, tempMatrix, 0)
        gorillaPlane.draw(mvpMatrix)

        // 4. Draw Wandering Virtual Character along a closed elliptical campus path
        val phase = avatarPhase.toDouble()
        val avatarX = (sin(phase) * 0.56).toFloat()
        val avatarZ = -1.00f + (cos(phase) * 0.38).toFloat()
        val avatarY = -0.09f + (abs(sin(phase * 5.0)) * 0.02).toFloat()
        // Gently face toward the walking direction
        val facingSign = if (cos(phase) >= 0.0) 1.0f else -1.0f

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, avatarX, avatarY, avatarZ)
        Matrix.scaleM(modelMatrix, 0, facingSign, 1.0f, 1.0f)
        Matrix.multiplyMM(tempMatrix, 0, viewMatrix, 0, modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, tempMatrix, 0)
        avatarPlane.draw(mvpMatrix)
    }

    private fun drawFBOQuad(textureID: Int) {
        GLES20.glUseProgram(quadProgram)

        quadBuffer.position(0)
        GLES20.glEnableVertexAttribArray(quadPosHandle)
        GLES20.glVertexAttribPointer(quadPosHandle, 2, GLES20.GL_FLOAT, false, 16, quadBuffer)

        quadBuffer.position(2)
        GLES20.glEnableVertexAttribArray(quadTexHandle)
        GLES20.glVertexAttribPointer(quadTexHandle, 2, GLES20.GL_FLOAT, false, 16, quadBuffer)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureID)
        GLES20.glUniform1i(quadSamplerHandle, 0)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)

        GLES20.glDisableVertexAttribArray(quadPosHandle)
        GLES20.glDisableVertexAttribArray(quadTexHandle)
    }

    private fun loadShader(type: Int, shaderCode: String): Int {
        return GLES20.glCreateShader(type).also { shader ->
            GLES20.glShaderSource(shader, shaderCode)
            GLES20.glCompileShader(shader)
            val status = IntArray(1)
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
            if (status[0] == 0) {
                Log.e(TAG, "Shader compile error: \${GLES20.glGetShaderInfoLog(shader)}")
            }
        }
    }

    fun stepAnimationTimers() {
        if (!isAnimationRunning) return
        sphereAngle = (sphereAngle + 2.4f) % 360.0f
        avatarPhase = (avatarPhase + 0.025f) % (2.0 * PI).toFloat()
    }

    // Step 4e & 4f: Functions to rotate the scene according to sensor angles
    fun setYAngle(yangle: Float) {
        rotY = yangle
    }

    fun setXAngle(xangle: Float) {
        rotX = xangle
    }

    fun setZAngle(zangle: Float) {
        rotZ = zangle
    }

    fun resetView() {
        iod = DEFAULT_IOD
        rotY = 0f
        rotX = 0f
        rotZ = 0f
        isSensorEnabled = true
        isAnimationRunning = true
    }
}
