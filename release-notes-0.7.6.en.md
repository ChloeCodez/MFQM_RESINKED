# 0.7.6-inside pre-release - Rendering improvements and mod icon

[Original Chinese notes](release-notes-0.7.6.zh-CN.md)

This pre-release targets Minecraft 1.21.11, NeoForge 21.11.45 and Java 21. It builds on 0.7.5-inside and retains the `-inside` suffix for development builds. The results below are those reported by the original port team for this release.

## Rendering and physics

- Adjacent faces of each strand share ring vertices. Each vertex is clipped to the skin once, producing the final geometry without an intermediate mesh.
- Each connection reuses the character's interpolated position. Textured quads submit vertices directly to reduce temporary arrays.
- Individual connection checks reuse force calculations and allocate fewer buffers. The final force calculation, movement radius, connection limit and rescue rules remain unchanged.
- The default remains about 512 strands, configurable up to 8,192. The strands retain their stable randomized placement, continuous unbranched ribbon shape, submerged roots and attachment to the skin surface.

In a Java 21 benchmark with 256 strands, geometry generation took about 9.5% less time for three segments and 20.7% less for six. Thread memory allocation fell by 26.4% and 41.9% respectively. These measurements cover geometry generation alone. Overlapping translucent surfaces still cost rendering time, so the results cannot predict overall FPS.

## Icon and descriptions

The JAR includes a square 256 x 256 pixel art icon featuring a mud block and milky glue. Nearest-neighbor scaling preserves sharp edges. The original banner remains available. This release updated the Chinese mod description, README and changelog and set the version to 0.7.6-inside.

PCL2 displays the icon from a matching Modrinth or CurseForge project and otherwise uses its default icon. The team checked the embedded icon in game and supplied a separate PNG.

## Review and validation

The team reviewed 145 main Java files, tests and all tool scripts. Precomputing skin surfaces increased overhead at low densities, so the team kept the existing foot cache and skin projection.

- The build, 13 Java check programs with 74,834 checks, JAR metadata checks and ported resource checks passed.
- A face-by-face comparison of 1,024 random strands against the old algorithm confirmed identical vertices, normals, colors and face order.
- An isolated client ran FirstPersonModel 2.7.3, 3D Skin Layers 1.11.3 and Not Enough Animations 1.12.6 together. Checks covered skin coating, first-person alignment, dynamic skin dimensions, resource reloads, root cap position and bounded short jumps.
- The test fixture now waits for all connection creation and breakage packets before checking for one film layer per foot and enforcing all geometry constraints.

The client used the same rendering implementation as the release. Only the version changed before the final rebuild and verification. The team did not repeat every shader test or the 8,192-strand stress test. See the [full review in Chinese](docs/superpowers/2026-10-11-render-optimization/final_report.md) for known third-party resource pack metadata errors and compatibility results.

## Installation

For this release, replace the previous MFQM JAR in your instance's `mods` folder with `MFQM-neoforge-1.21.11-0.7.6-inside.jar`. Use matching client and server versions. Compatibility mods are separate. The release lists a source ZIP, standalone PNG and SHA-256 manifest alongside the JAR. The project continues under the MIT license.
