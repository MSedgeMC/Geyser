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

package org.geysermc.geyser.translator.protocol.java;

import org.cloudburstmc.protocol.bedrock.data.command.CommandData;
import org.cloudburstmc.protocol.bedrock.data.command.CommandParamData;
import org.cloudburstmc.protocol.bedrock.packet.AvailableCommandsPacket;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;
import org.geysermc.geyser.GeyserImpl;
import org.geysermc.geyser.command.CommandRegistry;
import org.geysermc.geyser.configuration.GeyserConfig;
import org.geysermc.geyser.scoreboard.network.util.GeyserMockContext;
import org.geysermc.geyser.session.GeyserSession;
import org.geysermc.mcprotocollib.protocol.data.game.command.CommandNode;
import org.geysermc.mcprotocollib.protocol.data.game.command.CommandType;
import org.geysermc.mcprotocollib.protocol.packet.ingame.clientbound.ClientboundCommandsPacket;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

public class JavaCommandsTranslatorTest {

    private static CommandNode literal(String name, int... children) {
        return new CommandNode(CommandType.LITERAL, true, false, children, OptionalInt.empty(), name, null, null, null);
    }

    @Test
    public void testOverlappingEnumValuesDoNotShareAName() {
        GeyserMockContext.mockContext(context -> {
            GeyserImpl geyser = context.mockOrSpy(GeyserImpl.class);
            GeyserSession session = context.mock(GeyserSession.class);
            when(session.getGeyser()).thenReturn(geyser);
            when(session.locale()).thenReturn("en_US");

            GeyserConfig config = context.mockOrSpy(GeyserConfig.class);
            GeyserConfig.GameplayConfig gameplay = context.mock(GeyserConfig.GameplayConfig.class);
            when(config.gameplay()).thenReturn(gameplay);
            when(gameplay.commandSuggestions()).thenReturn(true);

            CommandRegistry registry = context.mock(CommandRegistry.class);
            when(registry.description(anyString(), anyString())).thenReturn("");
            when(geyser.commandRegistry()).thenReturn(registry);

            List<BedrockPacket> sentPackets = new ArrayList<>();
            doAnswer(invocation -> {
                sentPackets.add(invocation.getArgument(0));
                return null;
            }).when(session).sendUpstreamPacket(any());

            CommandNode root = new CommandNode(CommandType.ROOT, false, false, new int[]{1, 2}, OptionalInt.empty(), null, null, null, null);
            CommandNode weather = literal("weather", 3, 4);
            CommandNode lp = literal("lp", 5);
            CommandNode clear = literal("clear");
            CommandNode rain = literal("rain");
            CommandNode user = literal("user", 6);
            CommandNode lpClear = literal("clear");

            ClientboundCommandsPacket packet = new ClientboundCommandsPacket(
                new CommandNode[]{root, weather, lp, clear, rain, user, lpClear}, 0);
            new JavaCommandsTranslator().translate(session, packet);

            AvailableCommandsPacket available = (AvailableCommandsPacket) sentPackets.get(0);
            assertNotNull(available);

            Map<String, Set<String>> enumValuesByName = new HashMap<>();
            for (CommandData command : available.getCommands()) {
                for (var overload : command.getOverloads()) {
                    for (CommandParamData param : overload.getOverloads()) {
                        if (param.getEnumData() == null) {
                            continue;
                        }
                        String enumName = param.getEnumData().getName();
                        Set<String> values = new HashSet<>(param.getEnumData().getValues().keySet());
                        Set<String> previous = enumValuesByName.putIfAbsent(enumName, values);
                        if (previous != null) {
                            assertEquals(previous, values, "Enum name " + enumName + " is shared by different value sets");
                        }
                    }
                }
            }

            // The weather command should still offer clear and rain.
            boolean weatherFound = false;
            for (CommandData command : available.getCommands()) {
                if (!command.getName().equals("weather")) {
                    continue;
                }
                for (var overload : command.getOverloads()) {
                    for (CommandParamData param : overload.getOverloads()) {
                        if (param.getEnumData() != null && param.getEnumData().getValues().containsKey("rain")) {
                            weatherFound = true;
                            assertTrue(param.getEnumData().getValues().containsKey("clear"));
                        }
                    }
                }
            }
            assertTrue(weatherFound);
        });
    }
}
