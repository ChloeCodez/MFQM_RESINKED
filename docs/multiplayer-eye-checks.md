# Multiplayer eye coating checks

Use two isolated clients and a loopback server with the same MFQM build. Repeat with Female Gender Mod installed on all three instances and with it absent. Use a test skin with opaque outer pixels at both eyes. The default skins can have a completely transparent front hat layer.

1. Have the first player enter quicksand until submerged, then emerge with full face residue. Stand two blocks in front of the second player. Keep both still.
2. Open **K** on the first client. Select two pixels on the left of the Base grid and save. Reopen the editor, select two different pixels on the right of the Outer grid and save.
3. On the second client, check detailed coatings up close, then disable 3D coatings and repeat with flat rendering. Toggle Hat under Skin Customization on the first client. Check the result after each change reaches the observer.
4. Clear only Base and save. Toggle Hat off and on again. Reopen the editor to verify the saved Outer selection.

| Selections | Hat | Expected visible skin at the four sample points |
| --- | --- | --- |
| Empty | On | None |
| Base left only | On | None where opaque outer pixels cover Base |
| Base left and Outer right | On | Right pair |
| Base left and Outer right | Off | Left pair |
| Outer right only | On | Right pair |
| Outer right only | Off | None |

Base and Outer follow separate surfaces. Check the centre of each selected pixel because the hat projects beyond the head. The observer should see changes without reconnecting. While eyes are immersed all four points can be coated again.

## Optional test controls

Only use these in disposable instances. They change local settings and save selections. Start both clients with `-Dmfqm.eyeChecks=true -Dmfqm.eyeVisualChecks=true`. The first flag logs synchronized masks, hat visibility and coating state. The second enables commands from `eye-check.txt` in each client's game directory.

Write one step per file replacement and wait for `MFQM_EYE_STEP` in the client log. Give each step a new numeric prefix. On the editor client, `1-base` clicks columns 2 and 3 of row 5, `2-save` presses Done, `3-outer` clicks columns 6 and 7 of row 5 and `4-save` saves again. `5-off` and `6-on` change Hat. `7-clear` clears Base in a new editor and requires another save. On the observer, use `8-detail` or `9-flat`, then `10-shot` after synchronization. Wait for `MFQM_EYE_SHOT` before inspecting the screenshot.

