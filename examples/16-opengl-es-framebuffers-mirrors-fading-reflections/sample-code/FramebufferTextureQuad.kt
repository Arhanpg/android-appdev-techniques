package com.example.framebuffereffects

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer

/**
 * Draws a captured framebuffer colour texture on a rectangular plane.
 *
 * flipVertically selects the mirror UV mapping. fadeEnabled reproduces the
 * lecture's gl_FragCoord exponential dimming function. The shader can also
 * discard near-black pixels for the lecture's colour-key demonstration, but
 * alpha is preferable for general transparency.
 *
 * Construct, draw and release only on the GL thread.
 */
class FramebufferTextureQuad {

    private val positions = floatBuffer(
        floatArrayOf(
            -1f, -1f, 1f,
             1f, -1f, 1f,
             1f,  1f, 1f,
            -1f,  1f, 1f
        )
    )

    private val normalUv = floatBuffer(
        floatArrayOf(
            0f, 0f,
            1f, 0f,
            1f, 1f,
            0f, 1f
        )
    )

    private val flippedUv = floatBuffer(
        floatArrayOf(
            0f, 1f,
            1f, 1f,
            1f, 0f,
            0f, 0f
        )
    )

    private val indices = shortBuffer(
        shortArrayOf(0, 1, 2, 0, 2, 3)
    )

    private val vertexShader = """
        attribute vec3 aPosition;
        attribute vec2 aTextureCoordinate;

        uniform mat4 uMvpMatrix;

        varying vec2 vTextureCoordinate;

        void main() {
            gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
            vTextureCoordinate = aTextureCoordinate;
        }
    """.trimIndent()

    private val fragmentShader = """
        precision mediump float;

        uniform sampler2D uTextureSampler;
        uniform vec3 uBrightness;
        uniform float uFadeEnabled;
        uniform float uHeight;
        uniform float uFactor;
        uniform float uBlackKeyEnabled;

        varying vec2 vTextureCoordinate;

        void main() {
            vec4 texel = texture2D(
                uTextureSampler,
                vTextureCoordinate
            );

            // Optional lecture-style colour key. This intentionally removes
            // real near-black pixels too; prefer alpha for general use.
            if (
                uBlackKeyEnabled > 0.5 &&
                texel.r < 0.01 &&
                texel.g < 0.01 &&
                texel.b < 0.01
            ) {
                discard;
            }

            float dimFactor = 1.0;

            if (uFadeEnabled > 0.5) {
                float yPos =
                    gl_FragCoord.y / max(uHeight, 1.0) + uFactor;

                dimFactor = max(
                    0.0,
                    1.0 - 2.0 * exp(-6.0 * yPos * yPos)
                );
            }

            gl_FragColor = vec4(
                texel.rgb * uBrightness * dimFactor,
                texel.a
            );
        }
    """.trimIndent()

    private val program: Int
    private val positionHandle: Int
    private val uvHandle: Int
    private val mvpHandle: Int
    private val samplerHandle: Int
    private val brightnessHandle: Int
    private val fadeEnabledHandle: Int
    private val heightHandle: Int
    private val factorHandle: Int
    private val blackKeyHandle: Int

    init {
        program = createProgram(vertexShader, fragmentShader)

        positionHandle = requiredAttrib(program, "aPosition")
        uvHandle = requiredAttrib(program, "aTextureCoordinate")

        mvpHandle = requiredUniform(program, "uMvpMatrix")
        samplerHandle = requiredUniform(program, "uTextureSampler")
        brightnessHandle = requiredUniform(program, "uBrightness")
        fadeEnabledHandle = requiredUniform(program, "uFadeEnabled")
        heightHandle = requiredUniform(program, "uHeight")
        factorHandle = requiredUniform(program, "uFactor")
        blackKeyHandle = requiredUniform(program, "uBlackKeyEnabled")
    }

    /**
     * Draw the captured texture onto this quad.
     *
     * @param textureId FBO colour attachment texture ID.
     * @param mvpMatrix transform taking the plane into clip space.
     * @param flipVertically true for the lecture's mirror reflection.
     * @param brightness RGB multiplier; 1 is unchanged, 0.8 is dimmer.
     * @param fadeEnabled apply the exponential vertical reflection fade.
     * @param fadeHeight height of the active display viewport in pixels.
     * @param fadeOffset shifts the fade curve toward/away from the object.
     * @param discardNearBlack enables the lecture's near-black colour key.
     */
    fun draw(
        textureId: Int,
        mvpMatrix: FloatArray,
        flipVertically: Boolean = false,
        brightness: Float = 1f,
        fadeEnabled: Boolean = false,
        fadeHeight: Float = 1f,
        fadeOffset: Float = 0f,
        discardNearBlack: Boolean = false
    ) {
        require(textureId != 0) { "A valid framebuffer texture is required." }
        require(mvpMatrix.size >= 16)
        require(brightness.isFinite() && brightness >= 0f)
        require(fadeHeight.isFinite() && fadeHeight > 0f)
        require(fadeOffset.isFinite())

        GLES20.glUseProgram(program)

        GLES20.glUniformMatrix4fv(
            mvpHandle,
            1,
            false,
            mvpMatrix,
            0
        )
        GLES20.glUniform3f(
            brightnessHandle,
            brightness,
            brightness,
            brightness
        )
        GLES20.glUniform1f(
            fadeEnabledHandle,
            if (fadeEnabled) 1f else 0f
        )
        GLES20.glUniform1f(heightHandle, fadeHeight)
        GLES20.glUniform1f(factorHandle, fadeOffset)
        GLES20.glUniform1f(
            blackKeyHandle,
            if (discardNearBlack) 1f else 0f
        )

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glUniform1i(samplerHandle, 0)

        positions.position(0)
        normalUv.position(0)
        flippedUv.position(0)
        indices.position(0)

        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glVertexAttribPointer(
            positionHandle,
            3,
            GLES20.GL_FLOAT,
            false,
            3 * Float.SIZE_BYTES,
            positions
        )

        GLES20.glEnableVertexAttribArray(uvHandle)
        GLES20.glVertexAttribPointer(
            uvHandle,
            2,
            GLES20.GL_FLOAT,
            false,
            2 * Float.SIZE_BYTES,
            if (flipVertically) flippedUv else normalUv
        )

        GLES20.glDrawElements(
            GLES20.GL_TRIANGLES,
            6,
            GLES20.GL_UNSIGNED_SHORT,
            indices
        )

        GLES20.glDisableVertexAttribArray(positionHandle)
        GLES20.glDisableVertexAttribArray(uvHandle)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
    }

    fun release() {
        GLES20.glDeleteProgram(program)
    }

    private fun requiredAttrib(programId: Int, name: String): Int {
        val location = GLES20.glGetAttribLocation(programId, name)
        check(location >= 0) { "Required shader attribute missing: " + name }
        return location
    }

    private fun requiredUniform(programId: Int, name: String): Int {
        val location = GLES20.glGetUniformLocation(programId, name)
        check(location >= 0) { "Required shader uniform missing: " + name }
        return location
    }

    private fun createProgram(vertexSource: String, fragmentSource: String): Int {
        val vertex = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
        val fragment = try {
            compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        } catch (error: RuntimeException) {
            GLES20.glDeleteShader(vertex)
            throw error
        }

        val candidate = GLES20.glCreateProgram()
        check(candidate != 0) { "glCreateProgram returned 0." }

        GLES20.glAttachShader(candidate, vertex)
        GLES20.glAttachShader(candidate, fragment)
        GLES20.glLinkProgram(candidate)

        val status = IntArray(1)
        GLES20.glGetProgramiv(
            candidate,
            GLES20.GL_LINK_STATUS,
            status,
            0
        )
        val log = GLES20.glGetProgramInfoLog(candidate)

        GLES20.glDeleteShader(vertex)
        GLES20.glDeleteShader(fragment)

        if (status[0] == 0) {
            GLES20.glDeleteProgram(candidate)
            error("Framebuffer display program link failed: " + log)
        }
        return candidate
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        check(shader != 0) { "glCreateShader returned 0." }

        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)

        val status = IntArray(1)
        GLES20.glGetShaderiv(
            shader,
            GLES20.GL_COMPILE_STATUS,
            status,
            0
        )

        if (status[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            error("Framebuffer display shader compilation failed: " + log)
        }
        return shader
    }

    private fun floatBuffer(values: FloatArray): FloatBuffer {
        val bytes = ByteBuffer
            .allocateDirect(values.size * Float.SIZE_BYTES)
            .order(ByteOrder.nativeOrder())

        return bytes.asFloatBuffer().apply {
            put(values)
            position(0)
        }
    }

    private fun shortBuffer(values: ShortArray): ShortBuffer {
        val bytes = ByteBuffer
            .allocateDirect(values.size * Short.SIZE_BYTES)
            .order(ByteOrder.nativeOrder())

        return bytes.asShortBuffer().apply {
            put(values)
            position(0)
        }
    }
}
