/*
 * Copyright (c) 2026 GeyserMC. http://geysermc.org
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 *
 * @author GeyserMC
 * @link https://github.com/GeyserMC/Geyser
 */

package org.geysermc.geyser.entity.type;

import org.cloudburstmc.math.imaginary.Quaternionf;
import org.cloudburstmc.math.matrix.Matrix4f;
import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.math.vector.Vector4f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The primitive-text offset of text displays. A display's text is laid out in its own space and then
 * scaled, so scaling the display must scale the whole offset too.
 */
class TextDisplayEntityTest {

    private static Matrix4f uniformScale(float scale) {
        return Matrix4f.createScaling(Vector4f.from(Vector3f.from(scale, scale, scale), 1));
    }

    @Test
    void textPositionScalesWithTheDisplay() {
        Vector3f fullScale = TextDisplayEntity.textPosition(uniformScale(1), 3, 1, 1);
        for (float scale : new float[]{2f, 0.5f, 0.25f}) {
            Vector3f scaled = TextDisplayEntity.textPosition(uniformScale(scale), 3, scale, scale);
            assertEquals(fullScale.getX() * scale, scaled.getX(), 1e-5f, "x at scale " + scale);
            assertEquals(fullScale.getY() * scale, scaled.getY(), 1e-5f, "y at scale " + scale);
            assertEquals(fullScale.getZ() * scale, scaled.getZ(), 1e-5f, "z at scale " + scale);
        }
    }

    @Test
    void singleLineOnlyMovesToTheAnchor() {
        Vector3f fullScale = TextDisplayEntity.textPosition(uniformScale(1), 1, 1, 1);
        Vector3f halfScale = TextDisplayEntity.textPosition(uniformScale(0.5f), 1, 0.5, 0.5);
        assertEquals(fullScale.getY() * 0.5f, halfScale.getY(), 1e-6f);
    }

    @Test
    void correctionFollowsTheTextUpAxis() {
        Vector3f unrotated = correction(uniformScale(1));
        Vector3f rotated = correction(Matrix4f.createRotation(Quaternionf.fromAngleDegAxis(90, Vector3f.UNIT_Z)));

        assertEquals(unrotated.length(), rotated.length(), 1e-5f);
        assertEquals(0f, rotated.getY(), 1e-5f);
        assertEquals(-unrotated.getY(), rotated.getX(), 1e-5f);
    }

    private static Vector3f correction(Matrix4f matrix) {
        Vector3f oneLine = TextDisplayEntity.textPosition(matrix, 1, 1, 1);
        Vector3f threeLines = TextDisplayEntity.textPosition(matrix, 3, 1, 1);
        return threeLines.sub(oneLine);
    }

    @Test
    void zeroVerticalScaleDoesNotProduceNaN() {
        Vector3f position = TextDisplayEntity.textPosition(uniformScale(1), 3, 1, 0);
        assertTrue(Float.isFinite(position.getX()));
        assertTrue(Float.isFinite(position.getY()));
        assertTrue(Float.isFinite(position.getZ()));
    }
}
