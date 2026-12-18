# Sign Edit

Sign Edit is a client-side Fabric mod with a rich text sign editor for Minecraft 26.4.

## Features

### Custom sign edit screen

![](https://i.imgur.com/hPBsoe2.png "Custom Edit Screen")

- Toggle **bold**, *italic*, underlined, strikethrough, and obfuscated formatting for the selection and subsequent typing.
- Choose from Minecraft's 16 text colors or pick a custom HSV color. Color changes apply immediately to selected text and subsequent typing. Moving the cursor or deleting text updates the typing color to match the character before the cursor. Use **Pick** to sample a character's color without moving the cursor, or **Reset** to restore the sign's default color.
- Edit both the front and back of a sign.
- Choose a regular or hanging sign and its wood type when creating a sign item.
- Click to position the cursor or drag to select text, including across lines.

### Additional editing features

- Press **I** to create a sign item from a blank sign or a copy of the sign being targeted.
- Configure automatic line breaks: turn them off, move to the next line when the current one fills, or wrap the last word onto the next line.
- Optionally loop from the last line back to the first when line wrapping reaches the end.
- With Big Sign Writer 3.1.2 for Minecraft 26.4 installed, use its font selector and symbol picker in the editor. Generated characters use the selected color; existing text keeps its formatting.
- On a Paper server with the optional companion plugin, right-click an unwaxed sign to edit it directly in the world. The server validates edits and no inventory copy is created.
- Settings are available through Mod Menu and saved in `config/signedit.json`.

## How to use

1. Install the mod and its requirements listed below, then launch Minecraft.
2. Press **I** (the default **Open Sign Editor** key). Looking at a sign loads a copy; otherwise the editor starts blank. Change the key in **Options → Controls → Key Binds**.
3. Click or drag over the sign text to move the cursor or select text. Formatting and color choices affect the selection and subsequent typing. To copy a color, press **Pick** and click just after a character; the selection and cursor stay in place. Press **Pick** again or Escape to cancel, or **Reset** to remove color.
4. Use **Front/Back**, the wood selector, and the sign-type button. If anything changed, **Done** creates a sign item in an empty inventory slot; this requires creative mode. **Cancel** discards the edit. The hotkey does not modify the targeted world sign.
5. Open Sign Edit's settings from Mod Menu or the editor's settings button to adjust automatic line breaks and looping to the first line.

### Editing signs on Paper

Install the companion jar from `server/build/libs` in the Paper 26.3 server's `plugins` folder and restart the server. Install the Fabric mod on the client as usual. Players need the `signedit.edit` permission (operators have it by default). Right-click an unwaxed sign to edit its text and color on either side. Using dye, ink, or honeycomb retains the normal sign interaction. Sneaking opens the editor only when both hands are empty, leaving held items available for normal interactions. World edits keep the existing sign type and wood; those controls remain available when creating an inventory sign. Protection plugins can veto edits through the normal interaction and sign-change events.

The server rejects expired edits, edits made too far away, edits without permission, and edits to signs that have changed since the editor opened. Without the companion plugin, right-click behavior is unchanged.

The companion also protects sign sides containing per-character color or text formatting from ordinary sign submissions, including submissions that make no text changes. Players without the mod can still edit unformatted sides; formatted sides require the mod and the `signedit.edit` permission. This safeguard does not prevent breaking signs or changes by other plugins.

## Requirements and compatibility

- Minecraft **26.4**
- Fabric Loader **0.19.3** or newer
- Fabric API
- Mod Menu is optional and provides an in-game settings entry
- Big Sign Writer **3.1.2+26.4** is optional and enables big fonts and symbols in the editor

The optional companion plugin is built against the Paper 26.3 API; verify plugin compatibility with the server version before installing it.

## Building

Build the Minecraft 26.4 client and Paper companion:

```powershell
.\gradlew build
```

The build produces the client jar `build/libs/sign-edit-mc26.4-<mod version>.jar` and the Paper plugin `server/build/libs/sign-edit-paper-mc26.3-<mod version>.jar`.
To include Big Sign Writer in the development client, run `.\gradlew runClient -PwithBigSignWriter`.

## License

This project is available under the CC0-1.0 license.
