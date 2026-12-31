# Wish Remote Cosmetics Catalog Template

This folder is a ready-to-use template for hosting dynamic Wish cosmetics without updating the mod `.jar`.

## Quick Start (Local Testing)
1. Copy `catalog.json`, `models/`, and add your `textures/star_crown.png` (32x32) into:
   `<minecraft>/config/wish/local_cosmetics/`
2. Launch Minecraft (or click **Reload Catalog** in the Wish Cosmetics tab).
3. Your cosmetic appears immediately under **Hats** or **Back**.

## Publishing Online
The live catalog now lives directly in `Sorakkaa/Wish/cosmetics/` and is loaded by default from:
`https://raw.githubusercontent.com/Sorakkaa/Wish/main/cosmetics/catalog.json`

1. Add your files to `cosmetics/`:
   - `catalog.json`
   - `models/*.geo.json` (exported from Blockbench as **Bedrock Geometry**)
   - `textures/*.png` (and optional `*_glow.png` for emissive parts)
2. Commit and `git push` to `main` on `Sorakkaa/Wish`.
3. Optionally connect Cloudflare Pages with root directory `cosmetics` and set `cosmeticCatalogUrl` in `config/wish/wish.json`.
4. Every time you `git push` a new model + entry in `catalog.json`, all Wish players get it automatically without updating the mod.

## Supported `catalog.json` Fields
- `id`: lowercase identifier (`a-z`, `0-9`, `_`, `-`, max 48 chars)
- `name`: display name in the Cosmetics menu
- `slot`: `"hat"` or `"back"`
- `anchor`: `"head"`, `"body"`, `"left_arm"`, `"right_arm"`, `"left_leg"`, `"right_leg"`
- `color`: `"#RRGGBB"` accent dot color in the menu
- `modelUrl` / `textureUrl` / `glowTextureUrl` (optional): relative or `https://` URLs
- `modelSha256` / `textureSha256` / `glowTextureSha256` (optional): 64-char hex SHA-256 for cache integrity
- `scale`: float (`0.05` .. `4.0`)
- `offset`: `[x, y, z]` in blocks
- `animation`: `{ "type": "none" | "float" | "spin" | "wing_flap" | "bob_spin", "speed": 1.0, "amplitude": 0.05 }`
  - For `wing_flap`, name your Blockbench bones with `left` / `right` (e.g. `left_wing`, `right_wing`) so they flap symmetrically.
