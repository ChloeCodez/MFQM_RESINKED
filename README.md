# More Fun Quicksand Mod (MFQM)

[Chinese README](README.zh-CN.md) | [Latest supplied release notes](release-notes-0.7.6.en.md) | [Credits](NOTICE.md) | [CI](https://github.com/luochenYukitsune/MFQM_HL/actions/workflows/ci.yml)

This NeoForge port brings More Fun Quicksand Mod 1.1.1 from Minecraft 1.7.10 to 1.21.11. It adds translucent white glue, connected Sticky Boards, residue that follows the skin and 3D strands that stretch as you move.

## AI Disclosure

I use AI only to help me write, debug and maintain the code for this fork. I believe creative work belongs in human hands, and I won’t use AI for art, textures, animations or any other creative work.

I’m responsible for what I release. Before every release, I’ll personally review and test everything that goes into it.

**This isn’t AI slop. This is tool-assisted coding.**

— ChloeCodez

## Project details

| Setting | This source tree |
| --- | --- |
| Minecraft / NeoForge | 1.21.11 / 21.11.45 |
| Java / Gradle | 21 / 9.2.1 |
| Development version | `0.9.1-dev` in [gradle.properties](gradle.properties) |
| Mod ID / network protocol | `mfqm` / `9` |
| License | [MIT](LICENSE) |

The latest supplied release notes describe **0.7.6-inside**, which used protocol 7. Use the same build on both ends of a multiplayer connection. The historical folder label 26.2 has no bearing on Minecraft compatibility.

## Features

### Classic content

The original port documentation lists the following content.

- **Terrain and structures.** 49 classic blocks with their states, 14 source and flowing fluid pairs with container rules, Overworld and Nether terrain, beehives, wax trees, spider nests, slime flowers, waste outlets, temple traps and a fixed 48 x 20 x 27 desert tomb.
- **Equipment and creatures.** Long sticks, ropes, grappling hooks, bare-handed rescues, fluid guns, drinks, splash potions, food, fertilizer and five wearables. The 18 entity roles include four Blob types, bees, tentacles, bubbles, rescue and projectile helpers, strands and abandoned boots. There are also four block entity types.
- **Recipes.** 205 ported recipes plus the glue bucket and Sticky Board make 207 core recipes. Nine optional cross-mod templates activate when the relevant tags exist.
- **Textures.** 100 refreshed textures include 32 x 32 blocks, 64 x 64 animated fluids and 128 x 64 player overlay masks. The port retains 48 original animation cycles and keeps older textures where replacements are unavailable.

### Glue, Sticky Boards and escape

The server tracks sinking, load, buoyancy, air, abandoned boots and adhesion through NeoForge attachments. By default, `creativeGroundPhysics` lets grounded Creative players get stuck while retaining damage immunity. Flying players and spectators are exempt.

Sticky materials constrain actual movement without changing the speed attribute, keeping the field of view steady. You can walk, run and make short jumps within a limited radius. Strands pull you back near the edge. Repeated struggles weaken the bond until you can escape.

Boards sharing an edge at the same height join automatically. The outer wooden frame remains visible. Each tile tracks its own glue, refills, recovery and traps. Older chunks refresh connections when loaded.

Struggling in glue or on a coated board can leave boots behind. Retrieve them with an empty hand, long stick or rope. Boots retain their name, durability and enchantments.

### Coatings, strands and compatibility

Glue, mud, sand, tar, honey and slime coat the body in ten stages based on immersion depth. Contact at the legs leaves the torso clean. Transparent clothing cutouts stay visible. At a distance or with detail disabled, rendering switches to six cached flat faces.

Glue, tar, honey, slime and coated boards form solid, unbranched ribbons. Each root sits below the lowest corner of the fluid surface. The other end projects onto a stable randomized point on the leg model. The documented default is eight strands per contact across up to 64 contacts, or about 512 strands. The client limit can reach 8,192.

**Optional Female Gender Mod support.** Installing FGM NeoForge 1.21.11 Backport 3 alongside MFQM lets mud, glue, slime, honey and tar follow the customized torso and its movement. The coating uses MFQM's height masks and display settings. FGM is a separate download. The normal player renderer still works without it. No extra server configuration is required for this visual integration.

FirstPersonModel uses the current frame's foot positions. 3D Skin Layers uses the injected mesh surface. The port also supports Not Enough Animations, Iris and Sodium. The IterationT and IterationRP pool surface adjustment runs in memory and leaves shader ZIPs and user settings untouched.

## Installation and controls

1. Set up Minecraft 1.21.11 with NeoForge 21.11.45 and Java 21.
2. Build the project below. Place `build/libs/MFQM-neoforge-1.21.11-0.9.1-dev.jar` in your instance's `mods/` directory. Remove older MFQM builds from that directory.
3. Install the same build on the server and every client.

The in-game mod list uses the embedded 256 x 256 icon with `logoBlur=false`. Launchers such as PCL2 may show a default icon until they match a Modrinth or CurseForge listing.

- **Eye pixels.** Press **K** (rebindable) to edit your skin. Drag over the left grid to mark pixels and right-drag to erase. Switch between Base and Outer to mark each independently. The right grid shades unprotected pixels. Choose Done to save locally per skin in `config/mfqm-eyes.properties`. Coatings can cover the eyes while submerged and clear from marked pixels when the eyes emerge. Other clients do not receive your selection. FGM is optional.
- **Struggle.** Move or make short jumps. The dedicated key is off by default to preserve vanilla hand swapping. Enable it in client controls to use **F** or rebind it.
- **Blob escape.** Hold **Sneak** (Left Shift by default) to work your way out. Blobs keep pulling you in and applying their usual effects while you struggle. Start early and keep holding through each pull. You escape when capture depth reaches zero.
- **Rescue rope.** Hold the rope and right-click to attach. Hold right-click to reel in or sneak and right-click to pay out. **R** reels in and **X** releases. Both require the rope in hand and can be rebound.
- **Life jacket.** Sneak while wearing it to suspend buoyancy.
- **Configuration.** Open MFQM in the Mods menu. Server options cover Creative physics, adhesion distance, boot loss, world generation and tool availability. Recipe toggles support `/reload`. Client settings control global and per-material coating opacity, glue surface ripples and strand limits.

## Building and testing

Set `JAVA_HOME` to JDK 21. Use Python 3.11 or newer with Pillow and NumPy for texture, mask and board checks. The repository includes both Gradle wrappers.


```powershell
# Windows (PowerShell)
.\gradlew.bat build
.\gradlew.bat runClient
.\gradlew.bat runServer
```

```bash
# macOS / Linux
sh ./gradlew build
sh ./gradlew runClient
sh ./gradlew runServer
```

Generated JSON in `src/generated/resources/` is a source input, excluding `.cache/`. After changing generator inputs, run the Gradle task `runData` and commit the updated resources.

### Build, static checks and unit tests

The [CI workflow](.github/workflows/ci.yml) runs automated checks. The 0.7.6 release reported 74,834 checks across 13 Java programs covering movement, drag, adhesion, short jumps, coating pixels, skin contact, strand geometry, bubbles, shader behavior and benchmarks.

```powershell
.\gradlew.bat build
python tools/verify_jar.py build/libs/MFQM-neoforge-1.21.11-0.9.1-dev.jar
python tools/verify_port.py build/libs/MFQM-neoforge-1.21.11-0.9.1-dev.jar
python tools/connected_boards.py --verify
python tools/coating_height.py --verify
python tools/refresh_textures.py --verify
python tools/refresh_adhesive_textures.py --verify
python -m unittest discover -s tools -p "test_*.py" -v
```

### Isolated smoke tests

Run these one at a time in the isolated environment under `run/1.21.11/`. The server reload tests also have a manual GitHub Actions workflow.

```powershell
# Dedicated server and reload tests
python tools/smoke_port.py --reload
python tools/smoke_port.py --reload --natural-glue
python tools/smoke_port.py --disable-long-stick --reload --compat-fixture
python tools/smoke_port.py --reload --persistence-phase prepare
python tools/smoke_port.py --reload --persistence-phase recover

# Client and installed JAR tests require a graphical desktop. Run serially.
python tools/smoke_client_port.py
.\gradlew.bat prepareInstalledClient -PmfqmClientChecks -PmfqmTextureChecks
python tools/smoke_installed_client.py
.\gradlew.bat prepareInstalledClient -PmfqmClientChecks
python tools/smoke_viscosity_client.py --creative-ground-traps
python tools/smoke_viscosity_client.py --coating-only --coating-visual
# Optional, with the verified Backport 3 JAR in run/compat/
python tools/smoke_viscosity_client.py --coating-only --coating-visual --fgm
python tools/smoke_viscosity_client.py --coating-only --skin-layers --first-person --animations
python tools/smoke_shader_client.py --instance <path-to-instance> --all
```

Keep third-party compatibility JARs in the ignored `run/compat/` directory or a read-only reference instance. Do not commit or bundle them.

## Documentation and release history

[0.7.6-inside release notes in English](release-notes-0.7.6.en.md) cover rendering improvements and the square icon. The following guides and archives are in Chinese.

- [Glue, Sticky Boards, struggle and rescue](docs/adhesive-gameplay.md)
- [Iris, Sodium and shader compatibility](docs/shader-compatibility.md)
- [Texture generation and verification](docs/texture-refresh/README.md)
- [CI, manual server smoke tests and releases](docs/ci-automation.md)

### Earlier releases

- [0.7.5](release-notes-0.7.5.zh-CN.md)
- [0.7.4](release-notes-0.7.4.zh-CN.md)
- [0.7.3](release-notes-0.7.3.zh-CN.md)
- [0.7.2](release-notes-0.7.2.zh-CN.md)
- [0.7.1](release-notes-0.7.1.zh-CN.md)
- [0.7.0](release-notes-0.7.0.zh-CN.md)
- [0.6.5](release-notes-0.6.5.zh-CN.md)
- [0.6.0](release-notes-0.6.0.zh-CN.md)

### Engineering reports and design records

- [Render optimization](docs/superpowers/2026-10-11-render-optimization/final_report.md)
- [Struggle opt in](docs/superpowers/2026-10-11-struggle-opt-in/final_report.md)
- [Skin film](docs/superpowers/2026-10-10-skin-film/final_report.md)
- [Full audit](docs/superpowers/2026-10-10-full-audit/final_report.md)
- [Leg height shaders](docs/superpowers/2026-10-09-leg-height-shaders/final_report.md)
- [Adhesive visual fix](docs/superpowers/2026-10-09-adhesive-visual-fix/final_report.md)
- [Connected boards](docs/superpowers/2026-10-09-connected-boards/final_report.md)
- [Dense strands](docs/superpowers/2026-10-09-dense-strands/final_report.md)
- [Anchored strands](docs/superpowers/2026-10-08-anchored-strands/final_report.md)
- [Wet adhesive](docs/superpowers/2026-10-08-wet-adhesive/final_report.md)
- [Compact strands](docs/superpowers/2026-10-08-compact-strands/final_report.md)
- [Dynamic adhesion](docs/superpowers/2026-10-08-dynamic-adhesion/final_report.md)
- [Coating height](docs/superpowers/2026-10-08-coating-height/final_report.md)
- [Glue coating 3d](docs/superpowers/2026-10-08-glue-coating-3d/final_report.md)
- [Bounded adhesion](docs/superpowers/2026-10-07-bounded-adhesion/final_report.md)
- [Viscosity](docs/superpowers/2026-10-07-viscosity/final_report.md)
- [Viscosity fix](docs/superpowers/2026-10-07-viscosity-fix.md)
- [Adhesive gameplay design](docs/superpowers/2026-10-06-adhesive-gameplay/design.md)
- [Adhesive gameplay](docs/superpowers/2026-10-06-adhesive-gameplay/final_report.md)
- [Gameplay port](docs/superpowers/2026-10-06-gameplay-port/final_report.md)
- [Review](docs/superpowers/2026-10-06-gameplay-port/review.md)
- [Compat recipes](docs/superpowers/2026-10-06-gameplay-port/compat-recipes.md)
- [Comparison](docs/superpowers/2026-10-05-legacy-content-audit/comparison.md)
- [Mfqm neoforge port plan](docs/superpowers/plans/2026-07-29-mfqm-neoforge-port-plan.md)
- [Minecraft 1.21.11 migration](docs/superpowers/2026-10-05-minecraft-1.21.11-migration/final_report.md)

## Compatibility limits and licensing

The port reimplements physics and rendering for modern Minecraft. Movement, AI, terrain density, vanilla loot pools and some helper entity visuals can differ from 1.7.10. Exact numerical and pixel parity is not guaranteed.

Legacy cross-mod recipes using metadata require explicit tag mappings. Some third-party combinations and two-player multiplayer scenarios remain untested.

See the [MIT License](LICENSE) and [original credits and third-party notice](NOTICE.md).
