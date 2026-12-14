# Sign Edit

Sign Edit is a client-side Fabric mod that expands Minecraft's sign editor with rich text formatting, color controls, and additional editing options. It supports Minecraft 26.3.

## Features

### Custom sign edit screen

![](https://i.imgur.com/hPBsoe2.png "Custom Edit Screen")

- Format all or selected text as **bold**, *italic*, underlined, strikethrough, or obfuscated. Formatting is preserved while editing text.
- Choose from Minecraft's sign color palette or pick a custom color. Enter a color as a hex value, apply it to the current selection or typing style, and reset to the sign's default color.
- Edit both the front and back of a sign.
- Switch between regular and hanging sign previews and choose the sign's wood type.

### Additional editing features

- Open the editor without placing a sign: point at an existing sign to edit it, or open a blank sign editor when not targeting one.
- Configure automatic line breaks: turn them off, move to the next line when the current one fills, or wrap the last word onto the next line.
- Optionally loop from the last line back to the first when line wrapping reaches the end.
- On a Paper server with the optional companion plugin, right-click an unwaxed sign to edit it directly in the world. The server validates edits and no inventory copy is created.
- Settings are available through Mod Menu and saved in `config/signedit.json`.
- [BigSignWriter](https://modrinth.com/mod/bigsignwriter) custom-font characters use the selected color, but not other typing styles, on every affected line; deleting them removes their formatting.
- Tested compatibility with [symbolchat](https://modrinth.com/mod/symbol-chat).

## How to use

1. Install the mod and its requirements listed below, then launch Minecraft.
2. Look at a sign and press **I** (the default **Open Sign Editor** key) to edit it. Change the key in **Options → Controls → Key Binds**. If you are not looking at a sign, the key opens a blank editor.
3. Type in the sign fields as usual. Select text and use the formatting buttons or color controls; these also set the style for text typed next. Use the **Front/Back** button to edit either side.
4. Use the wood and sign-type controls to preview a different sign appearance. Finish with Minecraft's usual Done control to save and close.
5. Open Sign Edit's settings from Mod Menu to adjust automatic line breaks and looping to the first line.

### Editing signs on Paper

Install the companion jar from `server/build/libs` in the Paper 26.3 server's `plugins` folder and restart the server. Install the Fabric mod on the client as usual. Players need the `signedit.edit` permission (operators have it by default). Right-click an unwaxed sign to edit its text and color on either side. Using dye, ink, or honeycomb retains the normal sign interaction. Sneaking opens the editor only when both hands are empty, leaving held items available for normal interactions. World edits keep the existing sign type and wood; those controls remain available when creating an inventory sign. Protection plugins can veto edits through the normal interaction and sign-change events.

The server rejects expired edits, edits made too far away, edits without permission, and edits to signs that have changed since the editor opened. Without the companion plugin, right-click behavior is unchanged.

The companion also protects sign sides containing per-character color or text formatting from ordinary sign submissions, including submissions that make no text changes. Players without the mod can still edit unformatted sides; formatted sides require the mod and the `signedit.edit` permission. This safeguard does not prevent breaking signs or changes by other plugins.

## Requirements and compatibility

- Minecraft **26.3**
- Fabric Loader **0.19.3** or newer
- Fabric API
- Mod Menu is optional and provides an in-game settings entry

Sign Edit runs on the client. BigSignWriter integration was tested with version **3.1.1+26.3**; install BigSignWriter and symbolchat separately if desired.

## Building

Build the Minecraft 26.3 version:

```powershell
.\gradlew build
```

The build produces the client jar `build/libs/sign-edit-mc26.3-<mod version>.jar` and the Paper plugin `server/build/libs/sign-edit-paper-mc26.3-<mod version>.jar`.

## License

This project is available under the CC0-1.0 license.
