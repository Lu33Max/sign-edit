package de.lumax.signedit.gui;

import com.mojang.blaze3d.platform.TextInputManager;
import de.lumax.signedit.text.SignDocument;
import de.lumax.signedit.item.SignItemFactory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.InputType;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;
import org.mockito.ArgumentCaptor;
import org.joml.Matrix3x2fStack;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class RichSignScreenTest {
    @Test
    void typingColorFollowsTheCharacterBeforeTheCursor(@TempDir Path directory) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Minecraft client = mock(Minecraft.class);
        Font font = mock(Font.class);
        when(client.textInputManager()).thenReturn(mock(TextInputManager.class));
        when(client.getLastInputType()).thenReturn(InputType.MOUSE);
        when(client.getSoundManager()).thenReturn(mock(SoundManager.class));
        when(font.width(any(Component.class))).thenAnswer(call -> call.<Component>getArgument(0).getString().length() * 5);
        when(font.width(any(String.class))).thenAnswer(call -> call.<String>getArgument(0).length() * 5);
        when(font.plainSubstrByWidth(anyString(), anyInt())).thenAnswer(call -> call.getArgument(0));
        when(font.plainSubstrByWidth(anyString(), anyInt(), anyBoolean())).thenAnswer(call -> call.getArgument(0));
        var fontField = Minecraft.class.getDeclaredField("font");
        fontField.setAccessible(true);
        fontField.set(client, font);
        var directoryField = Minecraft.class.getDeclaredField("gameDirectory");
        directoryField.setAccessible(true);
        directoryField.set(client, directory.toFile());

        try (MockedStatic<Minecraft> minecraft = mockStatic(Minecraft.class)) {
            minecraft.when(Minecraft::getInstance).thenReturn(client);
            SignBlockEntity sign = mock(SignBlockEntity.class);
            when(sign.getBlockState()).thenReturn(Blocks.OAK_SIGN.defaultBlockState());
            when(sign.getText(any())).thenReturn(SignText.EMPTY);
            RichSignScreen screen = new RichSignScreen(sign, true, null);
            screen.width = 400;
            screen.height = 280;
            screen.init();
            var documentsField = RichSignScreen.class.getDeclaredField("documents");
            documentsField.setAccessible(true);
            SignDocument doc = ((SignDocument[]) documentsField.get(screen))[0];
            HexColorField hex = (HexColorField) screen.children().stream()
                    .filter(HexColorField.class::isInstance).findFirst().orElseThrow();

            click(screen, 76, 215);
            click(screen, 146, 62);
            screen.charTyped(new CharacterEvent('a'));
            click(screen, 174, 62);
            screen.charTyped(new CharacterEvent('b'));
            screen.keyPressed(new KeyEvent(42, 8, 0, false));
            assertEquals("#FF5555", hex.getValue());
            screen.charTyped(new CharacterEvent('c'));
            assertEquals(0xff5555, doc.styleAtCursor().color());
            assertTrue(doc.styleAtCursor().bold());

            click(screen, 174, 62);
            screen.keyPressed(new KeyEvent(77, 0, 0, false));
            screen.charTyped(new CharacterEvent('d'));
            assertEquals(0xffff55, doc.styleAtCursor().color());
            screen.keyPressed(new KeyEvent(80, 0, 0, false));
            assertEquals("#FF5555", hex.getValue());
            screen.charTyped(new CharacterEvent('e'));
            assertEquals(0xff5555, doc.styleAtCursor().color());

            click(screen, 126, 190);
            screen.charTyped(new CharacterEvent('u'));
            click(screen, 174, 62);
            screen.charTyped(new CharacterEvent('v'));
            screen.keyPressed(new KeyEvent(42, 8, 0, false));
            assertEquals("#000000", hex.getValue());
            screen.charTyped(new CharacterEvent('z'));
            assertNull(doc.styleAtCursor().color());
            assertTrue(doc.styleAtCursor().bold());

            click(screen, 76, 190);
            hex.setValue("#123456");
            click(screen, 270, 95);
            screen.charTyped(new CharacterEvent('q'));
            assertEquals(0x123456, doc.styleAtCursor().color());

            doc.moveTo(0, 2, false);
            doc.moveTo(0, 1, true);
            click(screen, 126, 190);
            assertEquals("#000000", hex.getValue());
            screen.charTyped(new CharacterEvent('r'));
            assertNull(doc.styleAtCursor().color());
            assertTrue(doc.styleAtCursor().bold());
        }
    }

    @Test
    void choosesTypingColorsAndSamplesWithoutMovingTheSelection(@TempDir Path directory) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Minecraft client = mock(Minecraft.class);
        Font font = mock(Font.class);
        when(client.textInputManager()).thenReturn(mock(TextInputManager.class));
        when(client.getLastInputType()).thenReturn(InputType.MOUSE);
        when(client.getSoundManager()).thenReturn(mock(SoundManager.class));
        when(font.width(any(Component.class))).thenAnswer(call -> call.<Component>getArgument(0).getString().length() * 5);
        when(font.width(any(String.class))).thenAnswer(call -> call.<String>getArgument(0).length() * 5);
        when(font.plainSubstrByWidth(anyString(), anyInt())).thenAnswer(call -> call.getArgument(0));
        when(font.plainSubstrByWidth(anyString(), anyInt(), anyBoolean())).thenAnswer(call -> call.getArgument(0));
        var fontField = Minecraft.class.getDeclaredField("font");
        fontField.setAccessible(true);
        fontField.set(client, font);
        var directoryField = Minecraft.class.getDeclaredField("gameDirectory");
        directoryField.setAccessible(true);
        directoryField.set(client, directory.toFile());

        try (MockedStatic<Minecraft> minecraft = mockStatic(Minecraft.class)) {
            minecraft.when(Minecraft::getInstance).thenReturn(client);
            SignBlockEntity sign = mock(SignBlockEntity.class);
            when(sign.getBlockState()).thenReturn(Blocks.OAK_SIGN.defaultBlockState());
            when(sign.getText(any())).thenReturn(SignText.EMPTY);
            RichSignScreen screen = new RichSignScreen(sign, true, null);
            screen.width = 400;
            screen.height = 280;
            screen.init();
            var documentsField = RichSignScreen.class.getDeclaredField("documents");
            documentsField.setAccessible(true);
            SignDocument doc = ((SignDocument[]) documentsField.get(screen))[0];
            SignColorPicker picker = (SignColorPicker) screen.children().stream()
                    .filter(SignColorPicker.class::isInstance).findFirst().orElseThrow();
            HexColorField hex = (HexColorField) screen.children().stream()
                    .filter(HexColorField.class::isInstance).findFirst().orElseThrow();
            Button sample = (Button) screen.children().stream()
                    .filter(child -> child instanceof Button button && button.getX() == 155 && button.getY() == 189)
                    .findFirst().orElseThrow();

            click(screen, 174, 62);
            screen.charTyped(new CharacterEvent('a'));
            assertEquals(0xffff55, doc.styleBefore(new SignDocument.Position(0, 1)).color());
            click(screen, 150, 115);
            int squareColor = picker.getColor();
            screen.charTyped(new CharacterEvent('b'));
            assertEquals(squareColor, doc.styleBefore(new SignDocument.Position(0, 2)).color());
            click(screen, 175, 150);
            int hueColor = picker.getColor();
            screen.charTyped(new CharacterEvent('c'));
            assertEquals(hueColor, doc.styleBefore(new SignDocument.Position(0, 3)).color());
            click(screen, 76, 190);
            hex.setValue("#123");
            click(screen, 270, 95);
            screen.charTyped(new CharacterEvent('x'));
            assertEquals(hueColor, doc.styleBefore(new SignDocument.Position(0, 4)).color());
            click(screen, 76, 190);
            hex.setValue("#123456");
            click(screen, 270, 95);
            screen.charTyped(new CharacterEvent('d'));
            assertEquals(0x123456, doc.styleBefore(new SignDocument.Position(0, 5)).color());
            click(screen, 126, 190);
            screen.charTyped(new CharacterEvent('e'));
            assertNull(doc.styleBefore(new SignDocument.Position(0, 6)).color());

            doc.moveTo(0, 0, false);
            doc.moveTo(0, 2, true);
            SignDocument.Position cursor = doc.cursor();
            SignDocument.Position anchor = doc.anchor();
            click(screen, 156, 190);
            assertEquals(Component.translatable("signedit.color.sample.active").getString(), sample.getMessage().getString());
            MouseButtonInfo left = new MouseButtonInfo(1, 0);
            assertTrue(screen.mouseClicked(new MouseButtonEvent(270, 95, left), false));
            screen.mouseDragged(new MouseButtonEvent(250, 95, left), -20, 0);
            screen.mouseReleased(new MouseButtonEvent(250, 95, left));
            assertEquals(cursor, doc.cursor());
            assertEquals(anchor, doc.anchor());
            assertEquals("ab", doc.selectedText());
            assertEquals(0x123456, doc.styleBefore(new SignDocument.Position(0, 1)).color());
            assertEquals(0x123456, doc.styleBefore(new SignDocument.Position(0, 2)).color());
            assertEquals("#123456", hex.getValue());
            assertEquals(Component.translatable("signedit.color.sample").getString(), sample.getMessage().getString());

            doc.moveTo(0, 0, false);
            click(screen, 156, 190);
            click(screen, 270, 95);
            assertEquals(new SignDocument.Position(0, 0), doc.cursor());
            screen.charTyped(new CharacterEvent('z'));
            assertEquals(0x123456, doc.styleBefore(new SignDocument.Position(0, 1)).color());

            click(screen, 156, 190);
            click(screen, 278, 95);
            assertEquals(new SignDocument.Position(0, 1), doc.cursor());
            assertEquals("#000000", hex.getValue());
            screen.charTyped(new CharacterEvent('q'));
            assertNull(doc.styleBefore(new SignDocument.Position(0, 2)).color());

            doc.moveTo(0, 2, false);
            doc.moveTo(0, 4, true);
            cursor = doc.cursor();
            anchor = doc.anchor();
            click(screen, 156, 190);
            click(screen, 210, 95);
            assertEquals(cursor, doc.cursor());
            assertEquals(anchor, doc.anchor());
            assertEquals(Component.translatable("signedit.color.sample.active").getString(), sample.getMessage().getString());
            click(screen, 280, 95);
            assertEquals(cursor, doc.cursor());
            assertEquals(anchor, doc.anchor());
            assertNull(doc.styleBefore(new SignDocument.Position(0, 3)).color());
            assertNull(doc.styleBefore(new SignDocument.Position(0, 4)).color());
            click(screen, 240, 95);
            assertEquals(new SignDocument.Position(0, 0), doc.cursor());
            assertFalse(doc.hasSelection());

            click(screen, 156, 190);
            click(screen, 156, 190);
            click(screen, 280, 95);
            assertEquals(new SignDocument.Position(0, 8), doc.cursor());
            click(screen, 156, 190);
            assertTrue(screen.keyPressed(new KeyEvent(41, 27, 0, false)));
            click(screen, 240, 95);
            assertEquals(new SignDocument.Position(0, 0), doc.cursor());

            click(screen, 261, 193);
            click(screen, 156, 190);
            click(screen, 280, 116);
            assertEquals(new SignDocument.Position(0, 0), doc.cursor());
            assertNull(doc.styleBefore(new SignDocument.Position(0, 8)).color());
            assertEquals("#000000", hex.getValue());
        }
    }

    private static void click(RichSignScreen screen, double x, double y) {
        MouseButtonEvent event = new MouseButtonEvent(x, y, new MouseButtonInfo(1, 0));
        screen.mouseClicked(event, false);
        screen.mouseReleased(event);
    }

    @Test
    void typesAndDragsAcrossLinesWithoutLosingSelectionOnFormattingClick(@TempDir Path directory) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Minecraft client = mock(Minecraft.class);
        Font font = mock(Font.class);
        TextInputManager input = mock(TextInputManager.class);
        when(client.textInputManager()).thenReturn(input);
        when(client.getLastInputType()).thenReturn(InputType.MOUSE);
        when(client.getSoundManager()).thenReturn(mock(SoundManager.class));
        when(font.width(any(Component.class))).thenAnswer(call -> call.<Component>getArgument(0).getString().length() * 5);
        when(font.width(any(String.class))).thenAnswer(call -> call.<String>getArgument(0).length() * 5);
        when(font.plainSubstrByWidth(anyString(), anyInt())).thenAnswer(call -> call.getArgument(0));
        when(font.plainSubstrByWidth(anyString(), anyInt(), anyBoolean())).thenAnswer(call -> call.getArgument(0));
        KeyboardHandler keyboard = mock(KeyboardHandler.class);
        String[] clipboard = {""};
        doAnswer(call -> {
            clipboard[0] = call.getArgument(0);
            return null;
        }).when(keyboard).setClipboard(anyString());
        when(keyboard.getClipboard()).thenAnswer(call -> clipboard[0]);
        var fontField = Minecraft.class.getDeclaredField("font");
        fontField.setAccessible(true);
        fontField.set(client, font);
        var directoryField = Minecraft.class.getDeclaredField("gameDirectory");
        directoryField.setAccessible(true);
        directoryField.set(client, directory.toFile());
        var keyboardField = Minecraft.class.getDeclaredField("keyboardHandler");
        keyboardField.setAccessible(true);
        keyboardField.set(client, keyboard);

        try (MockedStatic<Minecraft> minecraft = mockStatic(Minecraft.class)) {
            minecraft.when(Minecraft::getInstance).thenReturn(client);
            SignBlockEntity sign = mock(SignBlockEntity.class);
            when(sign.getBlockState()).thenReturn(Blocks.OAK_SIGN.defaultBlockState());
            when(sign.getText(any())).thenReturn(SignText.EMPTY);
            RichSignScreen screen = new RichSignScreen(sign, true, null);
            screen.width = 400;
            screen.height = 280;
            screen.init();
            GuiGraphicsExtractor graphics = mock(GuiGraphicsExtractor.class);
            when(graphics.pose()).thenReturn(new Matrix3x2fStack(10));
            when(graphics.textRendererForWidget(any(), any())).thenReturn(mock(ActiveTextCollector.class));
            screen.extractRenderState(graphics);
            verify(graphics, atLeast(4)).text(eq(font), any(Component.class), anyInt(), anyInt(), anyInt(), eq(false));
            var save = RichSignScreen.class.getDeclaredMethod("save");
            save.setAccessible(true);
            assertEquals(true, save.invoke(screen));
            screen.keyPressed(new KeyEvent(43, 9, 0, false));
            assertNotNull(screen.getFocused());
            assertFalse(screen.charTyped(new CharacterEvent('x')));
            MouseButtonInfo left = new MouseButtonInfo(1, 0);
            screen.mouseClicked(new MouseButtonEvent(260, 95, left), false);
            screen.mouseReleased(new MouseButtonEvent(260, 95, left));
            screen.charTyped(new CharacterEvent('a'));
            screen.charTyped(new CharacterEvent('b'));
            screen.charTyped(new CharacterEvent('c'));
            screen.keyPressed(new KeyEvent(40, 13, 0, false));
            screen.charTyped(new CharacterEvent('d'));
            screen.charTyped(new CharacterEvent('e'));

            var documentsField = RichSignScreen.class.getDeclaredField("documents");
            documentsField.setAccessible(true);
            SignDocument doc = ((SignDocument[]) documentsField.get(screen))[0];
            assertEquals("abc", doc.text(0));
            assertEquals("de", doc.text(1));
            assertNull(doc.component(0, 0, 1).getSiblings().getFirst().getStyle().getColor());

            assertTrue(screen.mouseClicked(new MouseButtonEvent(257, 95, left), false));
            assertTrue(screen.mouseDragged(new MouseButtonEvent(265, 105, left), 8, 10));
            screen.mouseReleased(new MouseButtonEvent(265, 105, left));
            assertEquals("bc\nde", doc.selectedText());
            screen.keyPressed(new KeyEvent(80, 0, 0, false));
            assertEquals(new SignDocument.Position(0, 1), doc.cursor());
            assertFalse(doc.hasSelection());
            doc.moveTo(1, 2, true);

            assertTrue(screen.mouseClicked(new MouseButtonEvent(76, 215, left), false));
            screen.mouseReleased(new MouseButtonEvent(76, 215, left));
            assertEquals("bc\nde", doc.selectedText());
            assertTrue(doc.component(0, 1, 2).getSiblings().getFirst().getStyle().isBold());
            assertTrue(doc.component(1, 0, 1).getSiblings().getFirst().getStyle().isBold());

            screen.mouseClicked(new MouseButtonEvent(174, 62, left), false);
            screen.mouseReleased(new MouseButtonEvent(174, 62, left));
            assertEquals(0xffff55, doc.component(0, 1, 2).getSiblings().getFirst().getStyle().getColor().getValue());
            assertEquals(0xffff55, doc.component(1, 0, 1).getSiblings().getFirst().getStyle().getColor().getValue());
            screen.mouseClicked(new MouseButtonEvent(150, 115, left), false);
            screen.mouseDragged(new MouseButtonEvent(155, 125, left), 5, 10);
            screen.mouseReleased(new MouseButtonEvent(155, 125, left));
            SignColorPicker picker = (SignColorPicker) screen.children().stream()
                    .filter(SignColorPicker.class::isInstance).findFirst().orElseThrow();
            assertEquals(picker.getColor(), doc.component(0, 1, 2).getSiblings().getFirst().getStyle().getColor().getValue());
            assertEquals(picker.getColor(), doc.component(1, 0, 1).getSiblings().getFirst().getStyle().getColor().getValue());
            screen.mouseClicked(new MouseButtonEvent(175, 120, left), false);
            screen.mouseDragged(new MouseButtonEvent(175, 150, left), 0, 30);
            screen.mouseReleased(new MouseButtonEvent(175, 150, left));
            assertEquals(picker.getColor(), doc.component(0, 1, 2).getSiblings().getFirst().getStyle().getColor().getValue());
            assertEquals(picker.getColor(), doc.component(1, 0, 1).getSiblings().getFirst().getStyle().getColor().getValue());
            screen.mouseClicked(new MouseButtonEvent(126, 190, left), false);
            screen.mouseReleased(new MouseButtonEvent(126, 190, left));
            assertNull(doc.component(0, 1, 2).getSiblings().getFirst().getStyle().getColor());
            assertTrue(doc.component(0, 1, 2).getSiblings().getFirst().getStyle().isBold());

            screen.mouseClicked(new MouseButtonEvent(76, 190, left), false);
            HexColorField hex = (HexColorField) screen.children().stream()
                    .filter(HexColorField.class::isInstance).findFirst().orElseThrow();
            hex.setValue("#123");
            screen.mouseReleased(new MouseButtonEvent(76, 190, left));
            assertNull(doc.component(0, 1, 2).getSiblings().getFirst().getStyle().getColor());
            screen.mouseClicked(new MouseButtonEvent(76, 190, left), false);
            hex.setValue("#123456");
            screen.mouseReleased(new MouseButtonEvent(76, 190, left));
            assertEquals(0x123456, doc.component(0, 1, 2).getSiblings().getFirst().getStyle().getColor().getValue());
            assertEquals(0x123456, doc.component(0, 1, 2).getSiblings().getFirst().getStyle().getColor().getValue());

            screen.mouseClicked(new MouseButtonEvent(258, 95, left), false);
            screen.mouseReleased(new MouseButtonEvent(258, 95, left));
            assertEquals("#000000", hex.getValue());
            screen.keyPressed(new KeyEvent(79, 0, 0, false));
            assertEquals("#123456", hex.getValue());
            screen.keyPressed(new KeyEvent(80, 0, 0, false));
            assertEquals("#000000", hex.getValue());
            screen.mouseClicked(new MouseButtonEvent(258, 95, left), false);
            screen.mouseDragged(new MouseButtonEvent(265, 105, left), 7, 10);
            screen.mouseReleased(new MouseButtonEvent(265, 105, left));
            assertEquals("#123456", hex.getValue());
            assertEquals("bc\nde", doc.selectedText());

            screen.mouseClicked(new MouseButtonEvent(76, 190, left), false);
            screen.mouseReleased(new MouseButtonEvent(76, 190, left));
            screen.keyPressed(new KeyEvent(4, 'a', 192, false));
            screen.keyPressed(new KeyEvent(6, 'c', 192, false));
            assertEquals("#123456", clipboard[0]);
            screen.mouseClicked(new MouseButtonEvent(253, 95, left), false);
            screen.mouseDragged(new MouseButtonEvent(258, 95, left), 5, 0);
            screen.mouseReleased(new MouseButtonEvent(258, 95, left));
            assertEquals("#000000", hex.getValue());
            screen.mouseClicked(new MouseButtonEvent(76, 190, left), false);
            screen.mouseReleased(new MouseButtonEvent(76, 190, left));
            screen.keyPressed(new KeyEvent(4, 'a', 192, false));
            screen.keyPressed(new KeyEvent(25, 'v', 192, false));
            assertEquals(0x123456, doc.component(0, 0, 1).getSiblings().getFirst().getStyle().getColor().getValue());
            screen.mouseClicked(new MouseButtonEvent(258, 95, left), false);
            screen.mouseDragged(new MouseButtonEvent(265, 105, left), 7, 10);
            screen.mouseReleased(new MouseButtonEvent(265, 105, left));
            assertEquals("bc\nde", doc.selectedText());

            screen.mouseClicked(new MouseButtonEvent(206, 193, left), false);
            screen.mouseReleased(new MouseButtonEvent(206, 193, left));
            screen.charTyped(new CharacterEvent('Z'));
            SignDocument back = ((SignDocument[]) documentsField.get(screen))[1];
            assertEquals("Z", back.text(0));
            assertEquals("abc", doc.text(0));

            screen.mouseClicked(new MouseButtonEvent(98, 215, left), false);
            screen.mouseReleased(new MouseButtonEvent(98, 215, left));
            screen.charTyped(new CharacterEvent('Q'));
            assertEquals("ZQ", back.text(0));
            assertEquals(0x123456, back.component(0, 1, 2).getSiblings().getFirst().getStyle().getColor().getValue());
            assertTrue(back.component(0, 1, 2).getSiblings().getFirst().getStyle().isItalic());
            screen.mouseClicked(new MouseButtonEvent(126, 190, left), false);
            screen.mouseReleased(new MouseButtonEvent(126, 190, left));
            screen.keyPressed(new KeyEvent(40, 13, 0, false));
            screen.charTyped(new CharacterEvent('R'));
            assertNull(back.component(1, 0, 1).getSiblings().getFirst().getStyle().getColor());
            assertTrue(back.component(1, 0, 1).getSiblings().getFirst().getStyle().isItalic());
            assertEquals("#000000", hex.getValue());
            screen.mouseClicked(new MouseButtonEvent(206, 193, left), false);
            screen.mouseReleased(new MouseButtonEvent(206, 193, left));
            assertEquals("#123456", hex.getValue());
            screen.mouseClicked(new MouseButtonEvent(206, 193, left), false);
            screen.mouseReleased(new MouseButtonEvent(206, 193, left));
            assertEquals("#000000", hex.getValue());

            screen.mouseClicked(new MouseButtonEvent(261, 193, left), false);
            screen.mouseReleased(new MouseButtonEvent(261, 193, left));
            var hangingField = RichSignScreen.class.getDeclaredField("hanging");
            hangingField.setAccessible(true);
            assertEquals(true, hangingField.get(screen));
            float[] signY = new float[1];
            doAnswer(call -> {
                signY[0] = graphics.pose().m21();
                return null;
            }).when(graphics).blit(eq(GuiPipeline.TEXTURED), any(Identifier.class),
                    anyInt(), anyInt(), anyFloat(), anyFloat(), anyInt(), anyInt(), anyInt(), anyInt());
            screen.extractRenderState(graphics);
            assertEquals(156.0f, signY[0]);
            assertTrue(signY[0] - 16 * 4.5f > (screen.height / 2 - 75) + 9);
            screen.mouseClicked(new MouseButtonEvent(260, 116, left), false);
            screen.mouseReleased(new MouseButtonEvent(260, 116, left));
            assertEquals(new SignDocument.Position(0, 1), back.cursor());
            var woodField = RichSignScreen.class.getDeclaredField("wood");
            woodField.setAccessible(true);
            Object initialWood = woodField.get(screen);
            screen.mouseClicked(new MouseButtonEvent(296, 11, left), false);
            screen.mouseReleased(new MouseButtonEvent(296, 11, left));
            assertNotEquals(initialWood, woodField.get(screen));

            LocalPlayer player = mock(LocalPlayer.class);
            Inventory inventory = mock(Inventory.class);
            ClientPacketListener connection = mock(ClientPacketListener.class);
            Abilities abilities = new Abilities();
            abilities.instabuild = true;
            client.player = player;
            when(client.getConnection()).thenReturn(connection);
            when(player.getAbilities()).thenReturn(abilities);
            when(player.getInventory()).thenReturn(inventory);
            when(inventory.getItem(anyInt())).thenReturn(ItemStack.EMPTY);
            ItemStack occupied = mock(ItemStack.class);
            when(occupied.isEmpty()).thenReturn(false);
            when(inventory.getItem(0)).thenReturn(occupied);
            SignItemFactory.getSignBlock((WoodType) woodField.get(screen), true).asItem()
                    .builtInRegistryHolder().bindComponents(DataComponentMap.EMPTY);
            assertEquals(true, save.invoke(screen));
            ArgumentCaptor<ItemStack> item = ArgumentCaptor.forClass(ItemStack.class);
            verify(inventory).setItem(eq(1), item.capture());
            assertEquals("abc", item.getValue().get(DataComponents.SIGN_TEXT_FRONT).getMessages(false).getFirst().getString());
            assertEquals("ZQ", item.getValue().get(DataComponents.SIGN_TEXT_BACK).getMessages(false).getFirst().getString());
            assertEquals("R", item.getValue().get(DataComponents.SIGN_TEXT_BACK).getMessages(false).get(1).getString());
            verify(connection).send(any(ServerboundSetCreativeModeSlotPacket.class));

            screen.mouseClicked(new MouseButtonEvent(164, 215, left), false);
            screen.mouseReleased(new MouseButtonEvent(164, 215, left));
            Button obfuscated = (Button) screen.children().stream()
                    .filter(child -> child instanceof Button button && button.getX() == 163 && button.getY() == 214)
                    .findFirst().orElseThrow();
            assertEquals("[O]", obfuscated.getMessage().getString());
            assertFalse(obfuscated.getMessage().getSiblings().getFirst().getStyle().isObfuscated());
            assertTrue(obfuscated.getMessage().getSiblings().get(1).getStyle().isObfuscated());

            screen.removed();
            screen.added();
            screen.resize(450, 300);
            assertEquals("bc\nde", doc.selectedText());
            verify(input, atLeastOnce()).startTextInput(screen);
            Gui gui = mock(Gui.class);
            var guiField = Minecraft.class.getDeclaredField("gui");
            guiField.setAccessible(true);
            guiField.set(client, gui);
            doAnswer(call -> {
                screen.removed();
                return null;
            }).when(gui).setScreen(any());
            clearInvocations(input);
            screen.mouseClicked(new MouseButtonEvent(5, 5, left), false);
            verify(input, never()).startTextInput(screen);
        }
    }
}
