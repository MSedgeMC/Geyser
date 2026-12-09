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

package org.geysermc.geyser.level.particle;

import org.cloudburstmc.math.vector.Vector3f;
import org.cloudburstmc.protocol.bedrock.packet.SpawnParticleEffectPacket;
import org.geysermc.geyser.session.GeyserSession;
import org.geysermc.mcprotocollib.protocol.data.game.level.particle.ColorParticleData;
import org.geysermc.mcprotocollib.protocol.data.game.level.particle.ParticleType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class ParticleMappingTest {
    /**
     * The emitter of Bedrock's {@code minecraft:biome_tinted_leaves_particle} is a box with offset
     * {@code (0.5, -0.075, 0.5)} and half dimensions {@code (0.5, 0, 0.5)}
     * (resource_pack/particles/biome_tinted_leaves_particle.json in Mojang/bedrock-samples), so particles are
     * spawned around {@code position + this offset}, not around {@code position} itself.
     */
    private static final Vector3f BEDROCK_EMITTER_OFFSET = Vector3f.from(0.5f, -0.075f, 0.5f);
    private static final float EPSILON = 1e-6f;

    @Test
    void tintedLeavesEmitterIsCentredOnTheJavaPosition() {
        GeyserSession session = mock(GeyserSession.class);
        Vector3f javaPosition = Vector3f.from(10.5f, 64.5f, -3.5f);

        SpawnParticleEffectPacket packet = (SpawnParticleEffectPacket) ParticleMapping
            .builtIn(ParticleType.TINTED_LEAVES)
            .mapParticle(session, new ColorParticleData(0xFF0000))
            .apply(ParticleRandomization.ofStatic(javaPosition));

        assertEquals("minecraft:biome_tinted_leaves_particle", packet.getIdentifier());
        Vector3f emitterOrigin = packet.getPosition().add(BEDROCK_EMITTER_OFFSET);
        assertEquals(javaPosition.getX(), emitterOrigin.getX(), EPSILON, "Emitter is not centred on the Java X position");
        assertEquals(javaPosition.getY(), emitterOrigin.getY(), EPSILON, "Emitter is not centred on the Java Y position");
        assertEquals(javaPosition.getZ(), emitterOrigin.getZ(), EPSILON, "Emitter is not centred on the Java Z position");
    }
}
