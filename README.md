<div align="center">

# SpearAndShield

**Charge at full sprint with a spear in your main hand and a raised, blocking shield in your offhand — built natively for Minecraft 26.3 & NeoForge.**

[![CI](https://img.shields.io/github/actions/workflow/status/Speechlessmanbilibili/SpearAndShield/ci.yml?branch=main&style=flat-square&label=CI)](https://github.com/Speechlessmanbilibili/SpearAndShield/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/Speechlessmanbilibili/SpearAndShield?style=flat-square&color=3fb950)](https://github.com/Speechlessmanbilibili/SpearAndShield/releases)
[![License](https://img.shields.io/github/license/Speechlessmanbilibili/SpearAndShield?style=flat-square&color=2f81f7)](LICENSE)
[![Minecraft](https://img.shields.io/badge/Minecraft-26.3-orange?style=flat-square)](https://github.com/Speechlessmanbilibili/SpearAndShield/releases)
[![Loader](https://img.shields.io/badge/Loader-NeoForge%2026.3-blueviolet?style=flat-square)](https://github.com/Speechlessmanbilibili/SpearAndShield/releases)

**English** | [简体中文](README.zh-CN.md)

<br>

![In-game preview: charging on horseback with a mainhand Netherite Spear and raised offhand Shield using vanilla textures](docs/images/spear-and-shield-preview.png)

*In-game preview (vanilla textures): mainhand Netherite Spear charging at full speed while the offhand Shield rises seamlessly into blocking stance.*

</div>

---

## Why SpearAndShield?

In vanilla **Minecraft 26.3**, Spears (`DataComponents.KINETIC_WEAPON`) are built for momentum-based charges and cavalry jousts — holding right-click lets you sprint at full speed. However, because Minecraft only allows one active `useItem` at a time, **holding a shield in your offhand does nothing while charging a spear**, leaving you completely exposed to arrows, creepers, and frontal retaliation. Raising a shield alone slows you to 20% movement speed and cancels your sprint.

**SpearAndShield** bridges that gap cleanly, turning you into a true **full-speed lance-and-shield lancer** without breaking vanilla balance or introducing invasive Mixin hacks:

| Combat Action | Movement & Sprinting | Offhand Shield Blocking | Raise Animation Sync | Mount Protection | Shield-Disable Behavior |
| --- | --- | --- | --- | --- | --- |
| **Vanilla Spear Only** | Full speed + Sprinting | None | Spear raises smoothly | None | N/A |
| **Vanilla Shield Only** | 20% speed, sprint canceled | Blocks frontal attacks | Instant snap | **Protected while blocking** *(optional)* | Interrupts use + shield cooldown |
| **SpearAndShield (Mainhand Spear + Offhand Shield)** | **Full speed + Sprinting (zero penalty)** | **Full offhand shield blocking + projectile deflection** | **Shield smoothly rises to finish in exact sync with your spear** | **All mounts invulnerable while blocking** | **Only puts offhand shield on cooldown — spear charge keeps going!** |

## Key Features

### 1. Full-Speed Sprinting With Zero Movement Hacks
Instead of switching `useItem` to the shield and patching `LocalPlayer` movement code, **SpearAndShield** keeps the mainhand spear as the active `useItem`. Because vanilla MC 26.3 spears carry `DataComponents.USE_EFFECTS` (`canSprint = true`, `speedMultiplier = 1.0F`), you naturally keep **100% movement speed, uninterrupted sprinting, untouched FOV, and zero server anti-cheat rubberbanding**.
- Also uses NeoForge's `ModifyDefaultComponentsEvent` to automatically grant full-speed `UseEffects` to modded kinetic weapons that forget to declare custom `USE_EFFECTS` (configurable).

### 2. Synchronized First-Person & Third-Person Shield Raising
In vanilla Minecraft, shields snap instantaneously into blocking pose while spears smoothly animate over `KineticWeapon.delayTicks()` (8 ticks for Netherite, 10 for Diamond, 12 for Iron, up to 15 for Wood).
- **First-Person**: Uses NeoForge's `RenderHandEvent` with an exact conjugate 4×4 transform matrix (verified to `< 1.2e-7` float precision against vanilla `ItemTransform` and `PoseStack`) to glide the offhand shield smoothly from `shield.json` into `shield_blocking.json`, finishing on the **exact frame your spear completes its raise** — zero snapping, zero flicker, zero pop. Also supports custom non-`ShieldItem` blocking items!
- **Third-Person & Multiplayer**: Uses NeoForge's `EnumProxy<HumanoidModel.ArmPose>` and `IArmPoseTransformer` (`META-INF/enumextensions.json`) together with `RegisterRenderStateModifiersEvent` so your offhand arm smoothly lifts from `ArmPose.ITEM` into `ArmPose.BLOCK` alongside your spear in F5 view and for other players.

### 3. Decoupled Visual Sync & Actual Blocking Timing
Smoothly matching your spear's raise animation **does not force a nerf** on fast-blocking shields:
- **Visual animation timing** is anchored to your mainhand spear's `KineticWeapon.delayTicks() + syncOffsetTicks`, so both hands finish raising together seamlessly.
- **Actual blocking activation (`blockTimingMode`)** defaults to **`SHIELD_COMPONENT`** — meaning vanilla shields keep their 5-tick delay and custom 0-delay command/modded shields still block instantaneously on tick 0!
- Want hardcore parity where blocking only begins once the spear and shield finish raising? Switch `blockTimingMode` to **`SYNC_WITH_SPEAR`** (or **`FIXED_TICKS`**) right inside the in-game config screen, and fine-tune the rhythm with `syncOffsetTicks` (`-20` to `+20` ticks).

### 4. Full-Mount Invulnerability While Blocking (True Cavalry Charges)
Spear cavalry charges shouldn't end with your mount getting sniped out from under you by skeletons or creepers:
- Whenever a rider is actively blocking — whether via **dual spear-and-shield** or **vanilla shield blocking** — **any ridden mount** (horses, donkeys, mules, skeleton/zombie horses, camels, pigs, striders, happy ghasts, nautiluses, and modded mounts) becomes completely invulnerable to regular damage and automatically deflects incoming arrows and tridents.
- Safely allows `#minecraft:bypasses_invulnerability` damage (void & `/kill`) and respects `playersOnly` so hostile jockey mobs don't become accidentally unkillable. Toggleable via `protectMountWhileBlocking`.

### 5. Idiomatic NeoForge 26.3 Architecture & Broad Compatibility
Designed from the ground up for **modpack stability and minimal Mixin footprint**:
- **Pure NeoForge Event Pipeline**: All server-side blocking runs through `LivingIncomingDamageEvent` (`EventPriority.LOWEST`) and forwards NeoForge's native `LivingShieldBlockEvent` (`CommonHooks.onDamageBlock`) so third-party shield enchantments, parry mods, and damage trackers interoperate cleanly.
- **Faithful Vanilla Mechanics**: Reuses your offhand shield's own `DataComponents.BLOCKS_ATTACKS` rules — directional arc, damage reductions, `bypassedBy` tags, piercing arrows (`getPierceLevel() > 0`), block & disable sounds, durability damage, i-frame protection (`damageCooldownTime` + `lastHurt`), melee attacker recoil & Ravager stun, projectile bounce (`ProjectileDeflection.REVERSE`), stats, and advancements.
- **Uninterrupted Jousting**: By default, axe/spear shield-disabling hits only place your offhand shield on cooldown (with safe empty-stack checks if the shield shatters on the same hit) and **do not interrupt your mainhand spear charge**.
- **Component-Driven Compatibility**: Works out of the box with all 7 vanilla spears, vanilla shields, banner shields, modded spears & shields carrying `KINETIC_WEAPON` / `BLOCKS_ATTACKS`, and custom `/give` component shields (such as 0-delay, unbreakable, un-disableable, or 360° shields).
- **Minimal Mixin Surface**: Only two surgical bridges (`LivingEntityAccessor` for `protected` `lastHurt`/`blockedByItem`, and a 10-line client-only `IsUsingItemMixin` so resource packs & custom shield models keep working without overriding `shield.json`). Strict client/server isolation verified via full bytecode constant-pool scanning.

## Supported Versions & Downloads

Download official prebuilt JARs from [GitHub Releases](https://github.com/Speechlessmanbilibili/SpearAndShield/releases):

| Minecraft Version | Mod Loader | Java Requirement | Dependencies | Side |
| --- | --- | --- | --- | --- |
| 26.3 | NeoForge 26.3.0.119+ | Java 25+ | None | Both (Server & Client) |

> [!NOTE]
> **Multiplayer**: Install on both the server and clients for full blocking + dual-perspective visuals. Config is stored locally at `config/spearandshield-local.toml`; keep server and client settings aligned on dedicated servers.

## Configuration

Open **Mods → SpearAndShield → Config** directly in-game (powered by NeoForge's built-in `ConfigurationScreen` — no extra config-GUI mod needed), or edit `config/spearandshield-local.toml`:

| Key | Default | Range / Values | Description |
| --- | --- | --- | --- |
| `enabled` | `true` | `true` / `false` | Master toggle for simultaneous spear-and-shield blocking and visuals |
| `playersOnly` | `true` | `true` / `false` | Restrict dual blocking to players (`false` also enables it for mobs holding spear + shield) |
| `blockTimingMode` | `SHIELD_COMPONENT` | `SHIELD_COMPONENT`, `SYNC_WITH_SPEAR`, `FIXED_TICKS` | Controls when actual damage blocking activates (`SHIELD_COMPONENT` preserves each shield's own delay; `SYNC_WITH_SPEAR` waits until spear raise finishes; `FIXED_TICKS` uses a fixed tick count) |
| `syncOffsetTicks` | `0` | `-20` to `20` | Fine-tuning offset (in ticks) relative to mainhand spear raise completion; applies to smooth raise animations and `SYNC_WITH_SPEAR` blocking mode (clamped to `>= 0`) |
| `fixedBlockDelayTicks` | `5` | `0` to `40` | Fixed tick delay used only when `blockTimingMode = FIXED_TICKS` (`0` = instant) |
| `smoothVisualRaise` | `true` | `true` / `false` | Smoothly interpolates first-person & third-person shield raising to finish in sync with the spear; disable for instant pose switching |
| `protectMountWhileBlocking` | `true` | `true` / `false` | Makes any ridden mount invulnerable to non-void damage (and deflect projectiles) while its rider is actively blocking (dual spear-and-shield or vanilla shield) |
| `interruptSpearOnShieldDisable` | `false` | `true` / `false` | Whether shield-disabling attacks (e.g. axes) interrupt your mainhand spear charge |
| `interruptSpearOnShieldBreak` | `false` | `true` / `false` | Whether shattering your offhand shield interrupts your mainhand spear charge |
| `ensureSpearNoSlowdown` | `true` | `true` / `false` | Automatically adds full-speed sprintable `UseEffects` to modded kinetic weapons still using `UseEffects.DEFAULT` *(requires game restart)* |

<details>
<summary>Default <code>config/spearandshield-local.toml</code> reference</summary>

```toml
[general]
	enabled = true
	playersOnly = true
	blockTimingMode = "SHIELD_COMPONENT"
	syncOffsetTicks = 0
	fixedBlockDelayTicks = 5
	smoothVisualRaise = true
	protectMountWhileBlocking = true
	interruptSpearOnShieldDisable = false
	interruptSpearOnShieldBreak = false
	ensureSpearNoSlowdown = true
```

</details>

## Building from Source

Requires **Java 25** (for example, Azul Zulu 25):

```powershell
# Windows (PowerShell)
$env:JAVA_HOME = '<path-to-jdk-25>'
.\gradlew.bat test build --no-daemon
```

```bash
# Linux / macOS
JAVA_HOME='<path-to-jdk-25>' ./gradlew test build --no-daemon
```

The built JAR is placed in `build/libs/spearandshield-26.3-<version>-neoforge.jar`.

## Official Downloads & Verification

Official releases are published on [GitHub Releases](https://github.com/Speechlessmanbilibili/SpearAndShield/releases) with `SHA256SUMS.txt` and GitHub Build Provenance Attestations. Verify any downloaded JAR with:

```bash
gh attestation verify spearandshield-26.3-<version>-neoforge.jar --repo Speechlessmanbilibili/SpearAndShield
```

See [SECURITY.md](SECURITY.md) for checksum verification instructions and reporting impersonated builds.

## License & Compliance

- Source code, configuration, localization, and main documentation in this repository are licensed under the [**GNU Lesser General Public License v3.0 or later**](LICENSE) (`LGPL-3.0-or-later`), which incorporates the [**GNU General Public License v3.0**](COPYING.GPL). Both full license texts are bundled in the repository and inside every built JAR (`META-INF/LICENSE` and `META-INF/COPYING.GPL`).
- File-level copyright and license boundaries — including upstream `Apache-2.0` Gradle Wrapper files, `SECURITY.md` (`LGPL-3.0-or-later OR GPL-3.0-or-later` per the REUSE FAQ so `LICENSES/GPL-3.0-or-later.txt` is referenced), and the non-LGPL Mojang-owned vanilla assets depicted in `docs/images/spear-and-shield-preview.png` — are declared in [REUSE.toml](REUSE.toml) and `LICENSES/`.
- Under Section 5(a) of the GNU GPL v3 (as incorporated into the GNU LGPL v3), modified versions must carry prominent notices stating that you modified them along with a relevant date. Separately, this copyright license does not grant trademark, branding, or endorsement rights; modified builds must not misrepresent their origin as official releases from `Speechlessmanbilibili/SpearAndShield`.
