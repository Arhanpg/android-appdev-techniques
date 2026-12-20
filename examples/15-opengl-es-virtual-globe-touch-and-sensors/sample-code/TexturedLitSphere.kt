package com.example.virtualglobe

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLUtils
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer

/**
 * UV sphere with a world texture and ambient/diffuse/specular lighting.
 *
 * Construct and draw only on the GLSurfaceView GL thread. The sample decodes
 * the resource during creation for clarity; production apps can decode on a
 * worker thread, then queue only the GL upload on the GL thread.
 */
class TexturedLitSphere(
    context: Context,
    textureResourceId: Int,
    latitudeSegments: Int = 40,
    longitudeSegments: Int = 64
) {
    private val positions: FloatArray
    private val normals: FloatArray
    private val uvs: FloatArray
    private val indices: ShortArray

    private val positionBuffer: FloatBuffer
    private val normalBuffer: FloatBuffer
    private val uvBuffer: FloatBuffer
    private val indexBuffer: ShortBuffer

    private val program: Int
    private val positionHandle: Int
    private val normalHandle: Int
    private val uvHandle: Int
    private val mvpHandle: Int
    private val modelViewHandle: Int
    private val samplerHandle: Int
    private val lightPositionHandle: Int
    private val ambientHandle: Int
    private val diffuseHandle: Int
    private val specularHandle: Int
    private val shininessHandle: Int

    private var textureId = 0

    private val vertexShader = """
        uniform mat4 uMvpMatrix;
        uniform mat4 uModelViewMatrix;

        attribute vec3 aPosition;
        attribute vec3 aNormal;
        attribute vec2 aUv;

        varying vec3 vEyePosition;
        varying vec3 vNormal;
        varying vec2 vUv;

        void main() {
            vec4 eyePosition =
                uModelViewMatrix * vec4(aPosition, 1.0);

            vEyePosition = eyePosition.xyz;

            // The globe only rotates/translates. For non-uniform scale,
            // supply an inverse-transpose normal matrix instead.
            vNormal = normalize(mat3(uModelViewMatrix) * aNormal);
            vUv = aUv;

            gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
        }
    """.trimIndent()

    private val fragmentShader = """
        precision mediump float;

        uniform sampler2D uWorldTexture;
        uniform vec3 uLightPosition;
        uniform vec3 uAmbientColor;
        uniform vec3 uDiffuseColor;
        uniform vec3 uSpecularColor;
        uniform float uShininess;

        varying vec3 vEyePosition;
        varying vec3 vNormal;
        varying vec2 vUv;

        void main() {
            vec4 texel = texture2D(uWorldTexture, vUv);

            vec3 N = normalize(vNormal);
            vec3 L = normalize(uLightPosition - vEyePosition);
            vec3 V = normalize(-vEyePosition);
            vec3 R = reflect(-L, N);

            float diffuseWeight = max(dot(N, L), 0.0);
            float specularWeight = 0.0;

            if (diffuseWeight > 0.0) {
                specularWeight = pow(
                    max(dot(R, V), 0.0),
                    uShininess
                );
            }

            vec3 litColour =
                texel.rgb * (uAmbientColor + uDiffuseColor * diffuseWeight)
                + uSpecularColor * specularWeight;

            gl_FragColor = vec4(litColour, texel.a);
        }
    """.trimIndent()

    init {
        require(latitudeSegments >= 3)
        require(longitudeSegments >= 3)

        val mesh = buildSphere(latitudeSegments, longitudeSegments)
        positions = mesh.positions
        normals = mesh.normals
        uvs = mesh.uvs
        indices = mesh.indices

        require(positions.size / 3 == normals.size / 3)
        require(positions.size / 3 == uvs.size / 2)
        require(indices.isNotEmpty())

        positionBuffer = floatBuffer(positions)
        normalBuffer = floatBuffer(normals)
        uvBuffer = floatBuffer(uvs)
        indexBuffer = shortBuffer(indices)

        val vertex = compileShader(GLES20.GL_VERTEX_SHADER, vertexShader)
        val fragment = try {
            compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentShader)
        } catch (error: RuntimeException) {
            GLES20.glDeleteShader(vertex)
            throw error
        }

        val linkedProgram = GLES20.glCreateProgram()
        check(linkedProgram != 0) { "glCreateProgram returned 0." }

        GLES20.glAttachShader(linkedProgram, vertex)
        GLES20.glAttachShader(linkedProgram, fragment)
        GLES20.glLinkProgram(linkedProgram)

        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(
            linkedProgram,
            GLES20.GL_LINK_STATUS,
            linkStatus,
            0
        )
        val linkLog = GLES20.glGetProgramInfoLog(linkedProgram)

        GLES20.glDeleteShader(vertex)
        GLES20.glDeleteShader(fragment)

        if (linkStatus[0] == 0) {
            GLES20.glDeleteProgram(linkedProgram)
            error("Globe shader link failed: $linkLog")
        }

        program = linkedProgram

        positionHandle = requiredAttrib(program, "aPosition")
        normalHandle = requiredAttrib(program, "aNormal")
        uvHandle = requiredAttrib(program, "aUv")

        mvpHandle = requiredUniform(program, "uMvpMatrix")
        modelViewHandle = requiredUniform(program, "uModelViewMatrix")
        samplerHandle = requiredUniform(program, "uWorldTexture")
        lightPositionHandle = requiredUniform(program, "uLightPosition")
        ambientHandle = requiredUniform(program, "uAmbientColor")
        diffuseHandle = requiredUniform(program, "uDiffuseColor")
        specularHandle = requiredUniform(program, "uSpecularColor")
        shininessHandle = requiredUniform(program, "uShininess")

        textureId = loadWorldTexture(context, textureResourceId)
    }

    fun draw(mvpMatrix: FloatArray, modelViewMatrix: FloatArray) {
        require(mvpMatrix.size >= 16 && modelViewMatrix.size >= 16)

        GLES20.glUseProgram(program)

        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(
            modelViewHandle, 1, false, modelViewMatrix, 0
        )

        GLES20.glUniform3f(lightPositionHandle, 3.5f, 4.0f, 5.0f)
        GLES20.glUniform3f(ambientHandle, 0.22f, 0.22f, 0.22f)
        GLES20.glUniform3f(diffuseHandle, 0.75f, 0.75f, 0.75f)
        GLES20.glUniform3f(specularHandle, 0.25f, 0.25f, 0.25f)
        GLES20.glUniform1f(shininessHandle, 24f)

        bindAttribute(positionHandle, 3, positionBuffer)
        bindAttribute(normalHandle, 3, normalBuffer)
        bindAttribute(uvHandle, 2, uvBuffer)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureId)
        GLES20.glUniform1i(samplerHandle, 0)

        indexBuffer.position(0)
        GLES20.glDrawElements(
            GLES20.GL_TRIANGLES,
            indices.size,
            GLES20.GL_UNSIGNED_SHORT,
            indexBuffer
        )

        GLES20.glDisableVertexAttribArray(positionHandle)
        GLES20.glDisableVertexAttribArray(normalHandle)
        GLES20.glDisableVertexAttribArray(uvHandle)
    }

    fun release() {
        if (textureId != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(textureId), 0)
            textureId = 0
        }
        GLES20.glDeleteProgram(program)
    }

    private fun bindAttribute(
        handle: Int,
        componentCount: Int,
        buffer: FloatBuffer
    ) {
        buffer.position(0)
        GLES20.glEnableVertexAttribArray(handle)
        GLES20.glVertexAttribPointer(
            handle,
            componentCount,
            GLES20.GL_FLOAT,
            false,
            componentCount * Float.SIZE_BYTES,
            buffer
        )
    }

    private fun loadWorldTexture(context: Context, resourceId: Int): Int {
        val options = BitmapFactory.Options().apply {
            inScaled = false
            inSampleSize = 4
        }

        val bitmap: Bitmap = BitmapFactory.decodeResource(
            context.resources,
            resourceId,
            options
        ) ?: error("Could not decode R.drawable.world.")

        val texture = IntArray(1)
        GLES20.glGenTextures(1, texture, 0)

        if (texture[0] == 0) {
            bitmap.recycle()
            error("glGenTextures returned 0.")
        }

        var uploaded = false
        try {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture[0])

            GLES20.glTexParameteri(
                GLES20.GL_TEXTURE_2D,
                GLES20.GL_TEXTURE_MIN_FILTER,
                GLES20.GL_LINEAR
            )
            GLES20.glTexParameteri(
                GLES20.GL_TEXTURE_2D,
                GLES20.GL_TEXTURE_MAG_FILTER,
                GLES20.GL_LINEAR
            )
            // The source image is non-power-of-two. GLES 2.0 requires
            // clamp-to-edge and a non-mipmapped minification filter.
            GLES20.glTexParameteri(
                GLES20.GL_TEXTURE_2D,
                GLES20.GL_TEXTURE_WRAP_S,
                GLES20.GL_CLAMP_TO_EDGE
            )
            GLES20.glTexParameteri(
                GLES20.GL_TEXTURE_2D,
                GLES20.GL_TEXTURE_WRAP_T,
                GLES20.GL_CLAMP_TO_EDGE
            )

            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
            uploaded = true
        } finally {
            bitmap.recycle()
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
            if (!uploaded) {
                GLES20.glDeleteTextures(1, texture, 0)
            }
        }

        return texture[0]
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        check(shader != 0) { "glCreateShader returned 0." }

        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)

        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)

        if (status[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            error("Globe shader compilation failed: $log")
        }
        return shader
    }

    private fun requiredAttrib(program: Int, name: String): Int {
        val location = GLES20.glGetAttribLocation(program, name)
        check(location >= 0) { "Missing shader attribute: $name" }
        return location
    }

    private fun requiredUniform(program: Int, name: String): Int {
        val location = GLES20.glGetUniformLocation(program, name)
        check(location >= 0) { "Missing shader uniform: $name" }
        return location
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

    private data class SphereData(
        val positions: FloatArray,
        val normals: FloatArray,
        val uvs: FloatArray,
        val indices: ShortArray
    )

    private fun buildSphere(latitudes: Int, longitudes: Int): SphereData {
        val vertexCount = (latitudes + 1) * (longitudes + 1)
        require(vertexCount <= 65535) {
            "This GLES20 sample uses 16-bit element indices."
        }

        val positions = FloatArray(vertexCount * 3)
        val normals = FloatArray(vertexCount * 3)
        val uvs = FloatArray(vertexCount * 2)

        var p = 0
        var n = 0
        var uv = 0

        for (row in 0..latitudes) {
            val theta = row * Math.PI / latitudes
            val sinTheta = kotlin.math.sin(theta)
            val cosTheta = kotlin.math.cos(theta)

            for (column in 0..longitudes) {
                val phi = column * 2.0 * Math.PI / longitudes
                val x = kotlin.math.cos(phi) * sinTheta
                val y = cosTheta
                val z = kotlin.math.sin(phi) * sinTheta

                positions[p++] = x.toFloat()
                positions[p++] = y.toFloat()
                positions[p++] = z.toFloat()

                normals[n++] = x.toFloat()
                normals[n++] = y.toFloat()
                normals[n++] = z.toFloat()

                uvs[uv++] = column.toFloat() / longitudes
                uvs[uv++] = row.toFloat() / latitudes
            }
        }

        val indices = ShortArray(latitudes * longitudes * 6)
        var index = 0

        for (row in 0 until latitudes) {
            for (column in 0 until longitudes) {
                val a = row * (longitudes + 1) + column
                val b = a + longitudes + 1
                val c = a + 1
                val d = b + 1

                // Outward-facing winding for this generated sphere.
                indices[index++] = a.toShort()
                indices[index++] = c.toShort()
                indices[index++] = b.toShort()

                indices[index++] = c.toShort()
                indices[index++] = d.toShort()
                indices[index++] = b.toShort()
            }
        }

        return SphereData(positions, normals, uvs, indices)
    }
}
