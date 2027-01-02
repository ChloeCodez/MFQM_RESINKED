# MFQM 0.9.1-dev · Restoration review build

This build targets Minecraft Java Edition 1.21.11, NeoForge 21.11.45 and Java 21. It is ready for Chloe’s playtest before publication.

## Material colours

Sand, peat, mire, slime, mucus, wax, honey, tar, larvae, flesh, gravel and other materials now leave residue coloured to match their surfaces. Footprints and adhesive strands use the same palette where those effects already occur. Dyed glue and sticky boards retain their dye colours. Coverage heights, eye protection and gameplay are unchanged.

The isolated Minecraft client tests mute music while they run. They leave the normal game profile alone.

## Clay coatings

Sinking Clay leaves warm grey residue and Mineral Clay leaves cool grey residue. Both use the mud mask. Brown Clay keeps its brown colour.

## Coating edge styles

Choose **Simple** for straight edges or **Detailed** for uneven outlines under **HUD → Coating edge style** in the client settings. New installations use Detailed. The previous toggle carries over automatically. Both styles preserve eye protection and anatomical coverage heights.

## Movement while sinking

Hold a movement key to work toward a low bank. You can now cross neighbouring blocks in materials such as Quicksand, Brown Clay and Mire. Movement slows with depth. Tar and Dense Webbing allow only a slow crawl. Sinking Clay keeps its previous steering speed.

This changes horizontal steering only. Moving can still trigger suction, and reaching an edge does not guarantee escape. Glue, rescue pulls and mob movement retain their existing rules.

## Installing the update

Back up your world. Replace the previous MFQM JAR on the server and every client. This fork uses network protocol 10 for multiplayer eye selections. Earlier protocol versions cannot connect. Female Gender Mod (FGM) is optional. For customized torso coatings, use the separate NeoForge 1.21.11 Backport 3.

## Sinking and escape

- Sinking rates, suction and escape forces vary by material. The life jacket provides lift in supported materials. Hold Sneak to suspend it.
- Blobs retain their capture progression, pulls and debuffs. Hold Sneak to struggle free gradually. The regular player HUD stays visible during capture while mount health, the jump bar and the dismount prompt are hidden.
- Tentacles warn before pulling. Moving out of range breaks the hold. Rope and hand rescues can help a trapped player escape.

## Blocks and creative inventory

- Larvae use the original animation strip. Tangleroot Moss displays in the hotbar and both camera views. Dense Web changes height when stacked. These fixes reuse existing assets.
- Sinking Clay breaks under contact. Mire and Morass can disturb nearby blocks, Wax responds to heat and contact, and Wet Peat and the two clay families show surface variations.
- Restored face and texture mappings for Hardened Clay, Soft Gravel, Sandstone Trap, Soft Quicksand, Brown and Mineral Clay, Moor Soil, Tangleroot Moss, Plant Walls and slabs, Meat Walls, wax logs and Moor Grass.
- Four MFQM Mud depths have distinct names and tooltips. The fifth Mud search result belongs to Minecraft. The MFQM tab hides six redundant snow, grass and slab entries. All 181 item IDs remain registered for saves, commands and drops.

## Skin coatings and multiplayer

Press **K** to select eye pixels. Edit Base and Outer separately. Left-drag to select, right-drag to erase and choose Done to save. The selections apply as your eyes leave the material, even while a rescue is in progress. Hiding the hat preserves its selection.

The server shares the two active selections with nearby observers. MFQM stores profiles locally per skin and sends no skin image. The editor works with or without FGM.

## Scope and credits

English, Simplified Chinese and Russian remain available. The [README](README.md) lists installation details and controls. See the [credits and third-party notice](NOTICE.md) and [MIT licence](LICENSE) for attribution and terms.

This build does not include Fabric or newer Minecraft versions. Other mod combinations and shader packs may render differently from the tested configurations.

