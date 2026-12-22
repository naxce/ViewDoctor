<p align="center"><img src="banner.png" alt="ViewDoctor"></p>

# ViewDoctor | Health Overhaul for Project Zomboid/Viewpoint

Patching yourself up is no longer a progress bar. Your character lifts the hurt arm or crosses the hurt leg in front of Project Viewpoint's first-person camera, and you do the work with the mouse right on that limb, with 3D tools and a 3D wound sitting on it.

**[Get it on the Steam Workshop](https://steamcommunity.com/sharedfiles/filedetails/?id=3838091936)**

> **Work in progress.** The mod is in early development. Expect bugs, missing content and big changes. Bug reports and ideas are welcome, see [Feedback](#feedback).

<p align="center"><img src="preview.gif" alt="ViewDoctor preview" width="256"></p>

## Previews

| | |
|:-:|:-:|
| ![Disinfecting the right hand](1.jpg) | ![Disinfecting, scrubbing the dirt away](2.jpg) |
| ![Bandaging the right hand](3.jpg) | ![Wrapping the bandage](4.jpg) |
| ![Bandage pass across the hand](5.jpg) | ![Finishing the bandage](6.jpg) |

## The minigames

- **Stitching:** pull the thread through each dot across the wound. Stray off the line or rush it and the thread tears.
- **Removing stitches:** snip each knot right when the closing ring meets it.
- **Bandages and splints:** wrap each pass across the limb at a steady pace. Taking one off is the same, the other way round.
- **Neck bandage:** press on the wound until the ring fills, then a short wrap.
- **Disinfecting, cleaning burns, poultices:** rub away the dirt before it creeps back, slowly over the open wound.
- **Glass:** grab each shard and pull it out slowly along its line.
- **Bullets:** hold the probe still until you find the bullet, then pull.
- **Injections and blood draws:** hit the vein, hold still, then slide slowly to push the plunger.

## How it plays

- In first person the wound, stitches, bandage wraps, shards, dirt and the tool in your free hand are 3D models on the limb. They sit on your character's actual skin, read from the body model, and move with it.
- The limb comes up close and turns its flat side to you. The view drifts a little and moves with your breathing.
- With Project Viewpoint, treating your own arm or leg from isometric or third person switches to first person and goes back afterwards. A sandbox option turns this off.
- For a thigh, shin or foot your character sits on the ground and pulls the leg up first. A sandbox option keeps them standing. For an upper arm a seated character gets up first.
- Screen effects: the edges darken so your eyes stay on the limb, pain throbs at the edges, heavy bleeding turns the view pale, a bite closes your sight in for a moment, splinting a break flashes, and a mistake makes you flinch.
- With that switch off, in a car, and for the head, neck, chest and groin, the game is drawn on a flat limb at the centre of the screen.
- Your character takes off clothing that covers the wound first and puts it back on when you are done or when you stop. A sandbox option turns this off.
- Your hand shakes. Pain, panic, being drunk, exhausted, cold or tired make it worse. First Aid skill steadies it and makes the targets bigger.
- Clean work heals faster, stops bleeding and rarely infects. Sloppy work heals slower, can keep bleeding, often infects, and can leave glass or a bullet behind.
- The wound you are working on does not bleed or lose health while its minigame is open: your hands are on it. Your other wounds keep bleeding.
- Open Viewpoint's inventory on the Health tab and pick a treatment: the screen steps aside for the minigame and comes back on the Health tab when you are done.
- Botch it and the treatment fails: more pain, and the wound can start bleeding again.
- Right-click or Esc stops at any time with no penalty.
- Controllers work: the right stick moves the cursor, A is the mouse button, B stops.
- Treating another player works too. You get the minigame, they get the result.

## Compatibility

- **Extensive Health Rework Evolved:** replaces EHR's stitching minigame and passes your score to EHR. Transfusions, drawing blood, injections, IV and emergency shots are needle minigames.
- **The Only Cure** and **The Only Cure+ (Field Surgery)**: amputation is a sawing minigame, cauterizing is holding the hot metal still, and cleaning the stump is scrubbing. With a hand gone, every minigame is harder.
- **Fancy Handwork / Brutal Handwork:** works with off-hand items and their action changes.
- **The Only Cure x Extensive Health Rework Compatibility**
- **Check Yourself:** a treatment picked during a check is a minigame. The limb stays where the check holds it, and the check carries on afterwards.
- **Corpse Autopsy:** treating a corpse is done by hand in the minigame.
- **Wound Expansion:** its own stitch and splint minigames run as they are, without a second ViewDoctor minigame after them. Everything else is a ViewDoctor minigame.
- **Size Matters:** tall and short characters get the minigame on their own limbs.
- **VSGirlBody** and **Tomb's Player Body:** the minigame sits on the custom body's limbs.
- **Living Hordes:** treatments work with it on, in singleplayer and on a server.

## Requirements

- Project Zomboid Build 42.21 or newer
- [ZombieBuddy](https://steamcommunity.com/sharedfiles/filedetails/?id=3619862853)
- Project Viewpoint is optional. Without it, or outside first person, the minigames work the same on a drawn limb.

Singleplayer and multiplayer. Safe to add to an existing save and safe to remove.

Languages: English, Polski, Deutsch, Français, Español, Português (BR), Русский.

## Multiplayer setup

The server and every player need both ViewDoctor and ZombieBuddy. Add them to what your server ini already has:

```ini
Mods=\ZombieBuddy;\ViewDoctor
WorkshopItems=3619862853;3838091936
```

A server that cannot find a mod still starts, so look for `required mod` in its log. Each player has to allow ViewDoctor in the ZombieBuddy window when the game starts.

## Sandbox options

| Option | What it does |
|---|---|
| `ViewDoctor.Enabled` | Turns the minigames on or off |
| `ViewDoctor.Difficulty` | Easy, Normal or Hard |
| `ViewDoctor.TimeLimit` | Time limit for a minigame |
| `ViewDoctor.QualityEffects` | Whether quality changes healing, bleeding and infection |
| `ViewDoctor.BotchPenalty` | Whether a botched treatment hurts |
| `ViewDoctor.InstantOnServer` | Skips the server-side timer (trusts each player's game) |
| `ViewDoctor.Undress` | Takes off clothing over the treated part |
| `ViewDoctor.Effects` | Strength of the screen effects, 0 turns them off |
| `ViewDoctor.FirstPerson` | Switches to first person to treat your own arm or leg, then back |
| `ViewDoctor.SitForLegs` | Sits down before treating a leg in first person |

## Repository layout

```
Contents/mods/ViewDoctor/
  42/media/lua/client/ViewDoctor/   panel, minigame flow, undressing, 3D scene
  42/media/lua/shared/ViewDoctor/   minigame rules, treatments, effects
  42/media/lua/server/ViewDoctor/   multiplayer commands
  42/media/models_X/ViewDoctor/     prop models (.x)
  42/media/java/client/             ViewDoctor.jar and its ZombieBuddy signature
  source/viewdoctor/                Java source of ViewDoctor.jar
tests/                              Lua and Java tests
tools/models.py                     generates the prop models and textures
build.sh                            builds, signs and tests the jar
gif.py                              uploads preview.gif to the Workshop item
```

## Building

The Java part (poses, 3D props, cursor casting) runs through ZombieBuddy.

```sh
./build.sh
```

Needs JDK 25 (the game's classes are Java 25) and OpenSSL. `GAME` points to the `projectzomboid` folder of your install and `ZB` to `ZombieBuddy.jar`. The script signs the jar for ZombieBuddy with `KEY` and `STEAMID`. If you publish your own build, sign it with your own key and Steam ID.

## Tests

```sh
for t in tests/test_*.lua; do lua5.1 "$t" Contents/mods/ViewDoctor/42/media/lua; done
```

`build.sh` also runs `tests/ReachTest.java` and `tests/SkinTest.java` (reads the game's body meshes) against the built classes.

## Feedback

- **Bugs:** open an [issue](https://github.com/naxce/ViewDoctor/issues/new/choose) with the bug report form. Attach your `console.txt`.
- **Suggestions:** post them in [Discussions → Ideas](https://github.com/naxce/ViewDoctor/discussions/categories/ideas).
- **Code:** pull requests are welcome. Say what you changed and how you tested it.

## License

[CC BY-NC 4.0](LICENSE). You may edit, remix and share ViewDoctor with credit, for non-commercial use only. Project Zomboid and its assets belong to The Indie Stone.
