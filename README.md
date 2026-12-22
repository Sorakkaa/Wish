# Wish Mod 🌟

[![Version](https://img.shields.io/badge/version-1.9-ff69b4?style=flat-square)](https://github.com/Sorakkaa/Wish/releases)
[![Minecraft](https://img.shields.io/badge/minecraft-26.3-55ff55?style=flat-square)](https://fabricmc.net/)
[![Loader](https://img.shields.io/badge/loader-Fabric%200.20.1-dbd0b4?style=flat-square)](https://fabricmc.net/)
[![Java](https://img.shields.io/badge/java-25%2B-orange?style=flat-square)](https://adoptium.net/)
[![License](https://img.shields.io/badge/license-CC0--1.0-blue?style=flat-square)](LICENSE)

A client-side **Fabric** mod for **Minecraft 26.3** bringing Hypixel Skyblock quality-of-life utilities, Kuudra & Dungeon tools, 3D weather & sky ambiance, synchronized in-world music lyrics, player cosmetics, and interactive chat commands — all configurable in-game via `/wish`.

---

## ✨ Features

### 🌌 Visual & Atmosphere (`Visual`)

- **Custom Sky** — Replace the vanilla sky with **7 procedural skyboxes** paired with matching horizon fog colors:
  - `Black Sky` • `Lofi Dusk` • `Midnight Breeze` • `Cloudy Pastel` • `Sunset Clouds` • `Ocean Mirage` • `Sakura Twilight`
  - Individual toggles for **Show Stars**, **Show Sun & Moon**, and **Slow Rotation**.
- **3D Weather Simulation** — Client-side `Rain` and `Snow` simulation using custom `64x64` textures across a **60-block** radius:
  - Adjustable **Count** and **Size** sliders.
  - Real `MOTION_BLOCKING` heightmap collisions with ground impact splash particles.
  - Toggleable **Dynamic Wind** with a **Wind Force** slider that shifts wind direction smoothly over time.
- **Time Changer** — Set client world time anywhere along the `0–24000` tick cycle with an optional **Freeze Time** lock.
- **Smol People** — Renders other players at miniature `0.5x` body scale with oversized `1.5x` heads, built with **Essential cosmetics compatibility** and an optional **Include Yourself** toggle.
- **Cat Paw Trails** — Spawns glowing kawaii cat-paw footprints with ground ripples, floating mini hearts, and twinkling stars along your path (works on stained glass too), with customizable **Color**, **Size**, **Duration**, and **All Players**.
- **Word Replacer** — Client-side chat/text replacement rules supporting `&` color and formatting codes with **Whole Word** and **Case Sensitive** toggles.
- **3D In-World Floating Lyrics** — Displays live, beat-synced song lyrics floating across 16 elevated sky & flank sectors (never clipping below the horizon), with animated music notes (`♪ ♫ ✦ ★ ✧ ♩ ♬`) during breaks:
  - Supports **Spotify**, **YouTube Music** (companion API on port `9863` + MPRIS/window detection), and **Deezer** (port `9865` / desktop & browser detection).
  - Multi-source lyrics lookup: local `.lrc` files, YouTube Music timed lyrics, **LRCLIB**, and **NetEase Cloud Music**.
  - Configurable **Word by word** or **Line by line** display, custom hex color, scale, millisecond sync offset, and **Demo Mode**.

---

### 🎨 Cosmetics & Custom Models (`Pseudo`, `Skin`, `Misc Setting`, `/wish model`)

- **Name Spoofer & Formatting** — Replace your name client-side across chat, tab list, scoreboard, and nametags with `Bold`, `Italic`, `Underline`, and `Strikethrough` styles plus custom badges.
- **Color & Animation Studio** — Pick dual hex colors (`Color 1` & `Color 2`) using HSB sliders or hex input with **6 animation modes** (`None`, `Chroma`, `Gradient`, `Wave`, `Breathe`, `Blink`) and adjustable animation speed (`0.1x–3.0x`).
- **Player Transform (`Skin` & `Misc Setting`)** — Independent **Size X / Y / Z** sliders (`-1.0` to `3.0`) and **Spin Speed** (`-3.0` to `3.0`), plus **Cosmetics Visibility** (`Show All`, `Mine Only`, `Hide All`).
- **3D Cosmetics & Cloudflare D1 Sync (`Cosmetics`)** — 30 custom procedural 3D cosmetics (**10 Wings**, **10 Halos**, **10 Particles**) plus dynamic remote cosmetics with automatic Mojang-verified **Cloudflare D1** (14-day retention) and Local/LAN P2P synchronization. Your local `/wish` settings are the single source of truth for your name styling, while `badges.json` manages verified badges only.
- **Custom Item Models, Names & Armor Dyes (`/wish model`)** — Override the visual model, texture, display name, and armor dye color of any held Skyblock item (matched by Skyblock ID).

---

### 🔥 Kuudra (`Kuudra`)

- **Translucent Lava** — Replaces lava in Kuudra's Hollow with smooth translucent water tinted with a customizable color and opacity (default `#000000` at `50%`).
- **Kuudra Radar** — Live minimap displaying teammates (heads or vanilla markers), Kuudra, and supply/fuel crates with smooth frame interpolation.
- **Kuudra Time Lost to Lag** — Tracks lag time lost during Kuudra runs with an optional end-of-run chat summary.
- **Rend Kuudra T5** — Focused P4 suite with:
  - Unified **`Rend P4 HUD & Tips`** toggle (live distance/angle HUD, setup buffs, and timing/positioning improvement tips).
  - **Pull Timer (`0% -> 100%`)** with customizable pull text and ping delay compensation.
  - **Dynamic 3D Bonemerang Aim Spot** — Translucent colored cube with crisp camera-facing outline and center pinpoint on Kuudra's hitbox that turns bright green when your crosshair is aimed inside (customizable color, opacity, and size).

---

### ⚔️ Hypixel Skyblock, Mining & Dungeons (`Slayer`, `Mining`, `Dungeon`)

- **Slayer Carry Helper** — Manage carry runs cleanly with `/wish slayer carry <player> <amount>`:
  - Automatic boss spawn detection via armor-stand tags, **Boss Spawn Notification** HUD + audio alert, and party-chat progress messages.
  - **Auto Send Coords** to `/pc` when your own Slayer boss spawns.
  - Custom hex **Slayer Glow** highlighting for active bosses (default `#FFC6F9`).
- **Automaton Farming & Live Bazaar Tracker** — Real-time Crystal Hollows Automaton overlay tracking kills, kills/hour, drops (7 Precursor parts + 17 tracked Gemstone variants), coins, and profit/hour:
  - Interactive HUD controls for **Session / Total** stats, **Reset**, and live Hypixel Bazaar **Instasell / Sell Offer** pricing.
  - **Crystal Hollows Sack** mode, configurable **Pause Timeout** (`1–20s`), and customizable hex **Automaton Glow** (default `#FFC6F9`).
- **Precursor City Locator** — Scans loaded Crystal Hollows chunks and chat callouts to locate the Precursor City and render a 3D waypoint.
- **Pickaxe Ability HUD** — Tracks mining ability cooldowns with **`Only With Pickaxe / Drill`** and **Ready Sound Alert** toggles.
- **Mineshaft Portal Glow** — Highlights Mineshaft portals with a customizable hex glow (default `#FFC6F9`).
- **Dungeon Lag & Time Lost Tracker** — Monitors client tick lag, server lag, and ping spikes during F7/M7 runs in a movable HUD, with optional end-of-run chat summary.
- **F7/M7 Custom Blocks** — Client-side custom block & **Glass Pad** overlays for F7/M7 phases.

---

### 💬 Chat Commands & Auto Requeue (`Command`)

- **Channel Controls** — Independently enable or disable chat command triggers for **All Chat (`/ac`)**, **Guild Chat (`/gc`)**, and **Party Chat (`/pc`)**.
- **Default Utility Commands** — `!song` (`{title} - {artist}`), `!calcata`, `!calca50`, and `!calm1-7` (enabled by default).
- **Optional Utility & Party Commands** *(disabled by default; party/queue commands strictly restricted to Party chat with username prefix auto-completion and spoofed-name awareness)*:
  - **Info (`!coords`/`!co`, `!ping`, `!tps`, `!fps`, `!time`)** — Real round-trip latency via native Minecraft ping/pong packets (`!ping`, bypassing Hypixel's spoofed `1ms` tab latency) and rolling packet-based TPS (`!tps`).
  - **Party Management**: `!warp`/`!w`, `!allinvite`/`!allinv`/`!ai`, `!kick`/`!k <player>`, `!pt`/`!ptme`/`!transfer [player]` (skips self-transfer), `!reinvite`/`!reinv [player]` (3s kick → invite delay; self-reinvite sends `/p leave` and auto-accepts the incoming invite), `!dt [reason]` (reminds party at run end), `!invite`/`!inv <player>`, `!demote`/`!d [player]`, `!promote`/`!p [player]`, `!ko`/`!kickoffline`.
  - **Instance Queue**: `!f1`–`!f7`, `!m1`–`!m7`, `!t1`–`!t5` → `/joininstance <id>`.
- **Auto Requeue** — Automatically runs `/instancerequeue` after Dungeon or Kuudra runs with a configurable delay (`1.0–10.0s`), auto-canceling on **`!dt`** in party chat or when a player leaves, disconnects, is kicked, or disbands the party.
- **Fun Triggers** — `!meow`, `!wanted`, `!kiss`, `!feed`, `!poke`, `!pat`, `!hug`, `!sus`, `!rizz`, `!jerry`, `!soraka`, `!iq`, `!sleep`, and `!yuri`.

---

## ⌨️ Commands

| Command | Description |
| :--- | :--- |
| `/wish` | Open the main configuration GUI |
| `/wish gui` | Open the interactive HUD editor (drag to reposition and scroll wheel to scale the HUDs) |
| `/wish model` | Open the custom item model, name & armor dye picker for the held Skyblock item |
| `/wish slayer carry <player> <amount>` | Start tracking Slayer carry bosses for `<player>` over `<amount>` kills |
| `/wish slayer stopcarry [player]` | Stop Slayer carry tracking for `[player]` or clear all tracked carries |

---

## 📥 Installation

### Requirements
- **Minecraft** `26.3`
- **Fabric Loader** `0.20.1` (or compatible `>= 0.20.1`)
- **Fabric API** (`0.169.0+26.3`)
- **Java** `25` or newer

### Steps
1. Download `wish-1.9.jar` from the [Releases](https://github.com/Sorakkaa/Wish/releases) page.
2. Place `wish-1.9.jar` and **Fabric API** inside your `.minecraft/mods` folder.
3. Launch Minecraft `26.3` with Fabric and run `/wish` in-game to customize everything.

---

## 🛠️ Building from Source

```bash
git clone https://github.com/Sorakkaa/Wish.git
cd Wish
./gradlew build
```

The compiled mod JAR will be output to `build/libs/wish-1.9.jar`.

---

## ⚙️ Configuration

- Main configuration: `config/wish/config.json`
- Custom item model overrides: `config/wish/models.json`
- Optional update checker (`Check for Updates` in `Misc Setting`) queries GitHub Releases for `Sorakkaa/Wish` on startup and every hour, and can be disabled at any time.

---

## 📄 License

This project is open source under the [CC0 1.0 Universal License](LICENSE).
