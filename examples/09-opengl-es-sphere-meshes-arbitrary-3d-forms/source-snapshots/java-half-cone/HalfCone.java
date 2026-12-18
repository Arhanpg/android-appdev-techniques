package com.bennyplo.designgraphicswithopengl;

import android.opengl.GLES32;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

import static java.lang.Math.PI;
import static java.lang.Math.cos;
import static java.lang.Math.sin;

/** Reformatted source snapshot preserving the uploaded Java HalfCone logic. */
public class HalfCone {
    private final String vertexShaderCode =
        "attribute vec3 vPosition;" +
        "attribute vec4 aVertexColor;" +
        "uniform mat4 uMVPMatrix;" +
        "varying vec4 vColor;" +
        "void main(void) {" +
        "gl_Position = uMVPMatrix * vec4(vPosition,1.0);" +
        "vColor=aVertexColor;" +
        "}";

    private final String fragmentShaderCode =
        "precision mediump float;" +
        "varying vec4 vColor;" +
        "void main(void) {" +
        "gl_FragColor=vec4(vColor.xyz,1);" +
        "}";

    private FloatBuffer vertexBuffer;
    private FloatBuffer colorBuffer;
    private final int mProgram;
    private int mPositionHandle;
    private int mColorHandle;
    private int mMVPMatrixHandle;

    static final int COORDS_PER_VERTEX = 3;
    private final int vertexStride = COORDS_PER_VERTEX * 4;

    private final int MAX_NO_VERTICES = 65536;
    private float circle_radius = 1;
    private final float[] inner_color = {1, 0, 0, 1};
    private final float[] outer_color = {1, 0, 1, 0};
    private float circle_linewidth = 0.3f;
    private float circle_resolution = 5;
    private float[] circle_vertices;
    private float[] circle_color;
    private int vertexCount;
    private final int COLOR_PER_VERTEX = 4;
    private final int ColorStride = COLOR_PER_VERTEX * 4;

    int SetColorBuffer(float[] color_buffer, int curindex, float[] color) {
        color_buffer[curindex++] = color[0];
        color_buffer[curindex++] = color[1];
        color_buffer[curindex++] = color[2];
        color_buffer[curindex++] = color[3];
        return curindex;
    }

    int initBuffer_Circle_Quadrant(
        float vertexbuf[],
        int vertex_index,
        float colorbuf[],
        float radius,
        float angle_index,
        float qx,
        float qy,
        float linewidth,
        float x_offset,
        float y_offset,
        float[] inner_color,
        float[] outer_color,
        float inner_depth,
        float outer_depth
    ) {
        float angle = (float) (angle_index / 180.0 * PI);
        float x = (float) (radius * cos(angle));
        float y = (float) (radius * sin(angle));
        int color_circle_index = vertex_index / 3 * 4;

        vertexbuf[vertex_index++] = x * qx + x_offset;
        vertexbuf[vertex_index++] = y * qy + y_offset;
        vertexbuf[vertex_index++] = outer_depth;
        color_circle_index = SetColorBuffer(colorbuf, color_circle_index, outer_color);

        x = (float) ((radius - linewidth) * cos(angle));
        y = (float) ((radius - linewidth) * sin(angle));
        vertexbuf[vertex_index++] = x * qx + x_offset;
        vertexbuf[vertex_index++] = y * qy + y_offset;
        vertexbuf[vertex_index++] = inner_depth;
        color_circle_index = SetColorBuffer(colorbuf, color_circle_index, inner_color);

        angle = (float) ((angle_index + circle_resolution) / 180.0 * PI);
        x = (float) (radius * cos(angle));
        y = (float) (radius * sin(angle));
        vertexbuf[vertex_index++] = x * qx + x_offset;
        vertexbuf[vertex_index++] = y * qy + y_offset;
        vertexbuf[vertex_index++] = outer_depth;
        color_circle_index = SetColorBuffer(colorbuf, color_circle_index, outer_color);

        // Second triangle to complete the patch.
        vertexbuf[vertex_index++] = x * qx + x_offset;
        vertexbuf[vertex_index++] = y * qy + y_offset;
        vertexbuf[vertex_index++] = outer_depth;
        color_circle_index = SetColorBuffer(colorbuf, color_circle_index, outer_color);

        angle = (float) ((angle_index + circle_resolution) / 180.0 * PI);
        x = (float) ((radius - linewidth) * cos(angle));
        y = (float) ((radius - linewidth) * sin(angle));
        vertexbuf[vertex_index++] = x * qx + x_offset;
        vertexbuf[vertex_index++] = y * qy + y_offset;
        vertexbuf[vertex_index++] = inner_depth;
        color_circle_index = SetColorBuffer(colorbuf, color_circle_index, inner_color);

        angle = (float) (angle_index / 180.0 * PI);
        x = (float) ((radius - linewidth) * cos(angle));
        y = (float) ((radius - linewidth) * sin(angle));
        vertexbuf[vertex_index++] = x * qx + x_offset;
        vertexbuf[vertex_index++] = y * qy + y_offset;
        vertexbuf[vertex_index++] = inner_depth;
        color_circle_index = SetColorBuffer(colorbuf, color_circle_index, inner_color);

        return vertex_index;
    }

    void init_circle_vertices() {
        int circle_index = 0;
        circle_vertices = new float[MAX_NO_VERTICES * COORDS_PER_VERTEX];
        circle_color = new float[MAX_NO_VERTICES * COLOR_PER_VERTEX];

        float inner_depth = 0;
        float outer_depth = 1.0f;
        float x_offset = 0f, y_offset = 0f;

        for (int i = 0; i < 90; i += circle_resolution) {
            circle_index = initBuffer_Circle_Quadrant(
                circle_vertices, circle_index, circle_color, circle_radius, i,
                1, 1, circle_linewidth, x_offset, y_offset,
                inner_color, outer_color, inner_depth, outer_depth
            );
        }
        for (int i = 90; i >= 0; i -= circle_resolution) {
            circle_index = initBuffer_Circle_Quadrant(
                circle_vertices, circle_index, circle_color, circle_radius, i,
                -1, 1, circle_linewidth, x_offset, y_offset,
                inner_color, outer_color, inner_depth, outer_depth
            );
        }
        for (int i = 0; i < 90; i += circle_resolution) {
            circle_index = initBuffer_Circle_Quadrant(
                circle_vertices, circle_index, circle_color, circle_radius, i,
                -1, -1, circle_linewidth, x_offset, y_offset,
                inner_color, outer_color, inner_depth, outer_depth
            );
        }
        for (int i = 90; i >= 0; i -= circle_resolution) {
            circle_index = initBuffer_Circle_Quadrant(
                circle_vertices, circle_index, circle_color, circle_radius, i,
                1, -1, circle_linewidth, x_offset, y_offset,
                inner_color, outer_color, inner_depth, outer_depth
            );
        }

        // Uploaded source does not retain circle_index as the used vertex count.
    }

    void init_circle_buffer() {
        init_circle_vertices();

        ByteBuffer bb = ByteBuffer.allocateDirect(circle_vertices.length * 4);
        bb.order(ByteOrder.nativeOrder());
        vertexBuffer = bb.asFloatBuffer();
        vertexBuffer.put(circle_vertices);
        vertexBuffer.position(0);
        vertexCount = circle_vertices.length / COORDS_PER_VERTEX;

        ByteBuffer cb = ByteBuffer.allocateDirect(circle_color.length * 4);
        cb.order(ByteOrder.nativeOrder());
        colorBuffer = cb.asFloatBuffer();
        colorBuffer.put(circle_color);
        colorBuffer.position(0);
    }

    public HalfCone() {
        init_circle_buffer();

        int vertexShader = MyRenderer.loadShader(
            GLES32.GL_VERTEX_SHADER, vertexShaderCode
        );
        int fragmentShader = MyRenderer.loadShader(
            GLES32.GL_FRAGMENT_SHADER, fragmentShaderCode
        );

        mProgram = GLES32.glCreateProgram();
        GLES32.glAttachShader(mProgram, vertexShader);
        GLES32.glAttachShader(mProgram, fragmentShader);
        GLES32.glLinkProgram(mProgram);

        mPositionHandle = GLES32.glGetAttribLocation(mProgram, "vPosition");
        GLES32.glEnableVertexAttribArray(mPositionHandle);
        mColorHandle = GLES32.glGetAttribLocation(mProgram, "aVertexColor");
        GLES32.glEnableVertexAttribArray(mColorHandle);
        mMVPMatrixHandle = GLES32.glGetUniformLocation(mProgram, "uMVPMatrix");
    }

    public void draw(float[] mvpMatrix) {
        GLES32.glUseProgram(mProgram);
        GLES32.glUniformMatrix4fv(mMVPMatrixHandle, 1, false, mvpMatrix, 0);
        MyRenderer.checkGlError("glUniformMatrix4fv");

        GLES32.glVertexAttribPointer(
            mPositionHandle, COORDS_PER_VERTEX, GLES32.GL_FLOAT,
            false, vertexStride, vertexBuffer
        );
        GLES32.glVertexAttribPointer(
            mColorHandle, COLOR_PER_VERTEX, GLES32.GL_FLOAT,
            false, ColorStride, colorBuffer
        );
        GLES32.glDrawArrays(GLES32.GL_TRIANGLES, 0, vertexCount);
    }
}
