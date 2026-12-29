![TRMT: Reimagined - terrain wears into paths along the routes you actually walk, and grows back over time when you stop using them. Eighty gradations, half a block deep, no block ever placed](docs/images/03-header-animated.gif)

# TRMT: Reimagined

[![Download on CurseForge](https://img.shields.io/badge/CurseForge-Download-F16436?logo=curseforge&logoColor=white)](https://www.curseforge.com/minecraft/mc-mods/trmt-reimagined)
[![Download on Modrinth](https://img.shields.io/badge/Modrinth-Download-1BD96A?logo=modrinth&logoColor=white)](https://modrinth.com/mod/trmt-reimagined)
[![Join the Discord](https://img.shields.io/badge/Discord-Join-5865F2?logo=discord&logoColor=white)](https://discord.gg/RE85HRwYZZ)

The line between your base and the mine is a path whether you built one or not. This makes it look
like one, and lets it fade again once you stop using it.

This is milkucha's [The Roads More Travelled](https://github.com/milkucha/trmt) rebuilt for a pack
with hundreds of mods in it. The rebuild changed one thing that changes everything else: ordinary wear
writes no block into the world. The server keeps a compact wear record per chunk and your client paints
cosmetic blocks over its own copy of the terrain, so the mod is removable, switchable per player,
switchable per server, and invisible in a world opened without it. What does change real blocks is
named under [Removing the mod](#removing-the-mod): Faithful Mode's trampling of plants and leaves, five
settings, and converting a world made with The Roads More Travelled, which replaces its worn blocks.

| | |
|---|---|
| ![Any block, in any pack: wear is generated from each block's own pixels, so modded ground wears in its own colors](docs/images/04-any-block-any-pack.png) | ![Ruts you walk down into: later stages hollow out, down to half a block](docs/images/06-ruts.png) |
| ![Stop walking it and it comes back: recovery follows the world's clock](docs/images/07-grows-back.png) | ![Every number is yours: the mod's own settings screen in every edition](docs/images/13-settings.png) |

| Minecraft | Loaders | |
|---|---|---|
| 1.7.10 | Forge | release, built against GT: New Horizons 2.8.4 |
| 1.12.2 | Forge | release |
| 1.16.5 | Forge, Fabric | release |
| 1.20.1 | Forge, Fabric | release |
| 1.21.1 | NeoForge, Forge, Fabric | release |
| 26.1.2, 26.2, 26.3 | NeoForge, Forge, Fabric | release |

Every edition has a settings screen of its own, so Cloth Config is optional everywhere. [Install](#install) says which
jar to take and what it needs.

One mod, one version number, eight editions: they do the same thing, by the same numbers, and read
the same settings file, so a pack can move between Minecraft versions and find its edits where it
left them. A hundred and thirty classes are shared between them byte for byte. Where an edition cannot match
the others it is because the Minecraft version took away what the behaviour was built on, and the
section it belongs to says so rather than leaving you to find out. They are collected in
[`docs/COMPATIBILITY.md`](docs/COMPATIBILITY.md) if you would rather see them all at once.

**Source** - here, where bug reports and feature requests belong; a version's own notes are in
[`CHANGELOG.md`](CHANGELOG.md). Derived from milkucha's work and licensed CC BY-NC 4.0. This version by Xep, and
unofficial: not produced, endorsed or supported by milkucha. See [`LICENSE.md`](LICENSE.md) and
[`ATTRIBUTION.md`](ATTRIBUTION.md).

The mod is free and always will be. If you would like to put something in the hat:

[![Support the mod on Ko-fi](https://ko-fi.com/img/githubbutton_sm.svg)](https://ko-fi.com/F6L1285ROA)
[![Support the mod on Patreon](https://img.shields.io/badge/Patreon-Xeptix-F96854?logo=patreon&logoColor=white)](https://www.patreon.com/Xeptix)

---

## Contents

- [What it is](#what-it-is)
- [Install](#install)
- [How a path forms](#how-a-path-forms)
- [What you actually see](#what-you-actually-see)
- [Wear textures built from each block's own pixels](#wear-textures-built-from-each-blocks-own-pixels)
- [Cost curves](#cost-curves)
- [Physical sinking](#physical-sinking)
- [Wearing through into other surfaces](#wearing-through-into-other-surfaces)
- [Slabs, stairs and layered blocks](#slabs-stairs-and-layered-blocks)
- [Healing](#healing)
- [Weather](#weather)
- [Snow cover](#snow-cover)
- [Bone meal](#bone-meal)
- [What a route does to what is standing in it](#what-a-route-does-to-what-is-standing-in-it)
- [Which blocks erode](#which-blocks-erode)
- [Surface families](#surface-families)
- [Made ground](#made-ground)
- [Tampers](#tampers)
- [Reinforcement, warding and path light](#reinforcement-warding-and-path-light)
- [The Golem of Ways](#the-golem-of-ways)
- [Draughts](#draughts)
- [Books, achievements, quests and trophies](#books-achievements-quests-and-trophies)
- [Maps](#maps)
- [Waila and Hwyla](#waila-and-hwyla)
- [Tuning](#tuning)
- [Presets](#presets)
- [Faithful Mode](#faithful-mode)
- [The config screen](#the-config-screen)
- [The wear table](#the-wear-table)
- [Commands](#commands)
- [Pinning a position](#pinning-a-position)
- [Servers](#servers)
- [Wear backups](#wear-backups)
- [Update notice](#update-notice)
- [Performance](#performance)
- [Optional integrations](#optional-integrations)
- [For mod and pack authors](#for-mod-and-pack-authors)
- [How this differs from The Roads More Travelled](#how-this-differs-from-the-roads-more-travelled)
- [Upgrading](#upgrading)
- [Removing the mod](#removing-the-mod)
- [Building](#building)
- [Licence](#licence)

---

## What it is

The rest of this page is the manual, with every number and setting in it. The ground comes first: how a path forms
from what walks on it, how it wears through eighty gradations into a rut half a block deep, what each surface wears
into, and how it heals on the world's clock once it is left alone - the sections after [Install](#install) take those
in turn, then the weather, and what a route does to whatever is standing in it.

Around that core the mod has grown a set of tools for shaping ground deliberately rather than only walking it in: hand
tampers, a chunk tamper, three enchantments that unlock extra modes, and a golem that will hold a stretch of road at a
wear level you choose while you are elsewhere. They follow the ground, from [Tampers](#tampers) on, and the settings,
commands and servers come after them.

To play, [Install](#install) is next and the [Presets](#presets) are the one place worth a look. A pack maker wants
[Which blocks erode](#which-blocks-erode) and [Tuning](#tuning) as well; a server operator, [Servers](#servers).

## Install

Drop the jar for your Minecraft version and loader - `trmtr-1.7.10-<version>-forge.jar`,
`trmtr-1.12.2-<version>-forge.jar`, `trmtr-1.16.5-<version>-forge.jar` / `-fabric.jar`,
`trmtr-1.20.1-<version>-forge.jar` / `-fabric.jar`,
`trmtr-1.21.1-<version>-neoforge.jar` / `-forge.jar` / `-fabric.jar`, or
`trmtr-26.1.2-<version>-neoforge.jar` / `-forge.jar` / `-fabric.jar`, and the same for 26.2 and 26.3 - into
your pack's `mods` folder, on **both** the client and the server. That is the only file you need; the
`-dev` and `-sources` jars are for development.

**Requirements, 1.7.10**

- Minecraft 1.7.10 with Forge 10.13.4.1614 or newer.
- **[UniMixins](https://github.com/LegacyModdingMC/UniMixins)**, or the older
  **[GTNHMixins](https://github.com/GTNH-Museum/GTNHMixins)** that it supersedes - 
  archived at the end of 2024, still working, and still what GT: New Horizons ships, so a pack that
  already has either one needs nothing. The jar's manifest asks for the Mixin tweaker, and six
  of its mixins use MixinExtras, which UniMixins bundles. Nothing in the jar declares this as a
  Forge dependency, so if you are assembling a pack by hand this is the one thing to remember.

**Requirements, 1.12.2**

- Minecraft 1.12.2 with Forge 14.23.5.2847 or newer.
- **[MixinBooter](https://github.com/CleanroomMC/MixinBooter)**, in any pack that does not start Mixin itself. The
  jar's manifest declares its mixin config the way MixinBooter documents, and in a game with no Mixin at all the mod
  asks Forge for MixinBooter, so a pack without it is told at the loading screen rather than left to wonder why. A
  pack that starts its own Mixin 0.8 or newer through its mods' tweakers, as RLCraft does, needs no MixinBooter: the
  mod registers its config under that Mixin itself. A game whose Mixin is older than 0.8 is stopped with a screen
  saying so. **UniMixins** states partial 1.12.2 support, but nobody has run this jar under it, so it is not claimed.
- **With JourneyMap 6 installed** - it brings a Mixin of its own, which starts before MixinBooter, and
  MixinBooter then reads no mod's manifest - a small loading plugin in the jar registers the mixin
  config itself. It transforms nothing and does nothing at all when MixinBooter started Mixin. Without
  it the mod ran with none of its mixins there, and nothing said so; now the log says, at warning, if
  they still did not apply.

**Requirements, 1.16.5**

- Minecraft 1.16.5 with Forge 36.0.42 or newer, **or** Fabric Loader 0.11.1 or newer.
- On Fabric, **[Fabric API](https://github.com/FabricMC/fabric-api)** 0.30.0 or newer, which the Options screen's
  button needs.
- The mod opens a settings screen of its own - from a small button just right of the Options screen's top row, a key
  you bind, `/trmt config` or the mod list - so nothing else is needed for it. **[Cloth Config](https://github.com/shedaniel/cloth-config)** is optional: where it is
  installed, its own screen is one button away. On Fabric, **[Mod Menu](https://github.com/TerraformersMC/ModMenu)** is
  optional too, for a Config button in a mod list Fabric does not have of its own.

**Requirements, 1.20.1**

- Minecraft 1.20.1 with Forge 47.0.34 or newer, **or** Fabric Loader 0.14.22 or newer.
- On Fabric, **[Fabric API](https://github.com/FabricMC/fabric-api)** 0.86.0 or newer - the first with the model
  loading API the client needs, which the jar declares, so an older one is named at startup rather than failing.
- Cloth Config and Mod Menu are optional, as on 1.16.5.
- A world from 1.16.5 opened on 1.20.1 keeps its wear: the game's own upgrade carries each chunk's record, and the
  first sweep heals it on from where it was.
- A world from before 1.18 opened on 1.20.1 keeps its golems. Minecraft's own 1.18 chunk upgrade drops a chunk's whole
  list of creatures when one of them is a mod's; the list is kept and put back, each vanilla creature upgraded by the
  game itself.

**Requirements, 1.21.1**

- Minecraft 1.21.1 with NeoForge 21.1 or newer, Forge 52 or newer, **or** Fabric Loader 0.16.1 or newer, on Java 21,
  which Minecraft 1.21.1 itself requires.
- On Fabric, **[Fabric API](https://github.com/FabricMC/fabric-api)** 0.102.0 or newer.
- Cloth Config and Mod Menu are optional, as on 1.16.5.
- **OptiFine** HD U J1 names Forge 52.0.16, and that is the Forge to run it on: on Forge 52.1 it stops a server the
  moment a chest is filled, in OptiFine's own code.
- A world from 1.20.1 opened on 1.21.1 keeps its wear, and heals on from where it was. A Golem of Ways keeps what it
  carries and the upgrade fitted to it, its stacks put through the game's own item upgrade before they are read. A
  world from before 1.18 keeps its golems, as on 1.20.1.

**Requirements, 26.1.2, 26.2 and 26.3**

- Minecraft 26.1.2, 26.2 or 26.3 with NeoForge 26.1.2.71, 26.2.0.57 or 26.3.0.0-beta or newer, Forge 64 for 26.1.2, 65 for
  26.2 or 66 for 26.3, **or** Fabric Loader 0.19.1 on 26.1.2, 0.19.4 on 26.2 or 0.19.5 on 26.3 or newer, on Java 25,
  which those versions themselves require.
- On Fabric, **[Fabric API](https://github.com/FabricMC/fabric-api)** 0.145.4 or newer on 26.1.2, 0.152.1 on 26.2 and
  0.160.5 on 26.3.
- Cloth Config is optional: on 26.1.2, 26.2 and 26.3 NeoForge and on 26.3 Fabric, where it is installed, its screen is
  one button away from the mod's own. Cloth Config has no Forge build for these versions. Mod Menu is optional on
  Fabric.
- A world opened for the first time on 26.1.2 from 1.21.1, on 26.2 from 26.1.2, or on 26.3 from 26.2 keeps its wear,
  and heals on from where it was. A Golem of Ways keeps what it carries and the upgrade fitted to it.

A world made with milkucha's The Roads More Travelled converts as it loads on 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3:
[`docs/CONVERTED-WORLDS.md`](docs/CONVERTED-WORLDS.md) says how.

Nothing else is required. Every integration listed under
[Optional integrations](#optional-integrations) is behind a mod-loaded check and the whole mod
works with none of them present.

A client with the mod can join a server that does not have it. The other way round is not
possible: a server with the mod has registered its blocks and items, so a server running it needs it
on every client. On the Forge editions that is enforced for you, and the client is refused before it
reaches a world. See [Servers](#servers) for what a visit actually looks like.

## How a path forms

Every couple of ticks the server samples what each player, each mounted player and each
configured mob is standing on. If that block is a surface it recognises, the position picks up
wear. When wear passes a threshold drawn at random for that position - the draw is what keeps a
path's edges ragged rather than geometric - the position advances one step along its family's
**wear chain**.

A chain is the whole run a surface takes from untouched to as worn as it gets, and every step on
it is a family, a visual gradation and a depth:

- **Sixteen gradations on the face as it stands.** This is the part people watch - a track
  appearing in turf - so it gets the detail.
- Then the ground **drops one pixel** and a shorter run of **eight gradations** starts on the
  freshly exposed material.
- That repeats down to **eight pixels, half a block**, which is where most families ship.

**Eighty steps, end to end**, for a family that sinks eight pixels. Dirt's is seventy-nine,
because its first surface gradation is skipped on real dirt - a dirt block already looks like the
first step of its own run. Ice's is forty-eight, because ice only sinks four pixels.

Grass never sinks as grass - it loses its cover first, and the hollowing out happens once the
chain has carried on into the earth underneath, so a grass path runs the full sequence from fresh
turf to a deep rut in bare earth.

A crossing does not only mark the square underfoot. It bleeds a fifth of its wear onto the block
ahead and half of it onto each flanking block, which is what gives a path width and a soft edge
rather than a one-block line.

Sneaking adds no wear, so you can cross a lawn without scarring it. Creatures wear the ground by group - monsters,
other mobs and villagers - each with a switch and a multiplier against a player's step (0.25, 0.25 and 1.0), and a
`mobs` list that names mobs one by one at their own numbers; a new settings file has all of it on. A mob carrying a
player leaves the counting to the rider, and the Golem of Ways never wears the ground. See [Tuning](#tuning).

A blast wears the ground two to five blocks past the blocks it destroys, falling off to a ragged edge, and the floor
and walls of the crater it leaves are worn too, hardest at the middle - so a crater does not read as a hole somebody
cut out of clean terrain. Something landing hard marks the patch it lands on the same way at a much smaller scale.

## What you actually see

The server never changes the block. Instead it tells your client which positions are worn and
how far, and your client writes a **ghost block** over its own copy of the world at each one.

**How many ghosts there are is the largest difference between the editions**, and it is a
consequence of how each Minecraft version decides what a block looks like.

On **1.7.10** a block's appearance is a metadata value and an icon per side, so there are
**sixty-six** ghosts. That is not sixty-six pictures - it is one block class per shape and per
rendering path the covered block might need: a base and a hollowed-out variant per surface family,
stair-shaped variants, three grass variants for the different ways a grass block's sides get shaded,
a solid stand-in for ice, and a see-through "window" twin of every one of those for showing the
layers inside a rut.

On **1.12.2** appearance is a blockstate and a baked model, and the model is handed the position and
works the rest out - so **one** class carries every shape and every gradation.

Either way none of them has an item form; there is no way to obtain or place one, and none is ever
written into the saved world.

A ghost mirrors the block it is covering wherever anything but rendering can tell:

- middle-click gives you the real block;
- mining hardness is the real block's, so nothing breaks early and snaps back;
- Waila, or Hwyla on 1.12.2, names the real block and offers the right tool;
- under **Angelica** on 1.7.10, **OptiFine** on 1.12.2, 1.16.5 Forge and 1.20.1 Forge, **Oculus** on 1.16.5 Forge,
  **Iris** or **Canvas** on 1.16.5 Fabric, **Oculus** with Embeddium on 1.20.1 Forge or **Iris** with Sodium, or
  **OptiFabric**, on 1.20.1 Fabric, **Iris** with Sodium on 1.21.1 NeoForge and Fabric, and **OptiFine** on 1.21.1
  Forge, it inherits the covered block's shader material, so a
  worn granite road is still granite to your shader pack - and becomes the earth it has worn into once
  it is granite no longer;
- it goes on scattering the covered block's ambient particles;
- it goes on doing whatever the covered block does to something standing inside it, so **Chisel**'s
  cloud still breaks a fall when it is worn;
- snow and carpet lying on it come down with it as it sinks;
- on **1.12.2**, every map draws the color of the real block, per position - see [Maps](#maps).

Those are each their own `client` setting and all of them ship on.

**Shader-material inheritance reaches a different mod on each edition.** 1.7.10 calls a pair of
methods Angelica added for exactly this purpose; no Iris and no Oculus has that pair. What it is a
convenience for does exist in all of them, one step further in - the holder a block's resolved shader
id is left on for the shader mod's own vertex writer to read - and that is where the later editions
say a ghost is something else. Oculus is a fork of Iris and kept its packages, so one seam answers
for **Oculus on 1.16.5 Forge** and **Iris on 1.16.5 Fabric** alike - and on 1.20.1, where both keep that holder
under Iris's newer package and are asked there. On **1.21.1**, where no Oculus is published, Iris 1.8 has moved that
holder again and changed it: it takes Iris's own id for a block, so a ghost hands it the covered block's id from Iris's
own map.

**OptiFine is not of that family, and has a holder of its own.** It works out a block's shader id
from the pack's `block.properties` as the block's model starts, and pushes it onto a stack the chunk's
buffer carries; a ghost's entry there is written over, in place, with the block it stands in for - on
**1.12.2**, where no Oculus is published, and on **1.16.5 Forge**. **Canvas** on 1.16.5 Fabric is asked
another way again: a worn square takes the covered block's FREX material in its own pass.
**Under OptiFabric** the claim is made from the other side. OptiFabric defines OptiFine's classes after
every mod's hooks have been prepared, so none can bind to them, and Fabric's own renderer draws a worn
square there, so OptiFine never pushes an entry for it at all: the mod's model pushes the claim onto that
stack itself, around the quads it hands Fabric's renderer, and takes it off again after. Everywhere, `client.inheritShaderMaterial` wants a shader pack loaded as
well, and names itself in the log when it is going to do anything.

**Worn ice is drawn through, as ice is, and how much shows behind it is the renderer's call.** A worn
ice square sinks while the one beside it does not, which leaves standing the faces real ice never
shows - the sides between two squares - and see-through faces only layer properly when a renderer
draws them back to front. Vanilla, OptiFine, Canvas and Angelica do. On 1.16.5, **Sodium 0.2,
Rubidium and Embeddium as installed do not**, and the panes behind the nearest one go missing:
Embeddium's own **Translucency Sorting**, on the Advanced page of its video settings and off by
default, puts them back. **OptiFine on 1.7.10 with a shader pack on** loses the same panes, because
its sort reads each face at the size it had before the pack grew it. Water, glass and real ice in
the same chunk are sorted by the same rule; nothing a block can say about itself changes it.

A solid block placed directly on worn ground stops the ground dipping under it, always: the square
fills its own cube again in its picture and in its collision, on the server and on every client
alike, so nothing is left hollow under the block. Whether the covered square still shows its wear
is yours. With `general.hideWearUnderBlocks` on, as it ships, `general.flattenWearUnderBlocks`,
also on, keeps the texture of the wear it has, so a path that runs under a floor still reads as a
path and only the hollow goes; turn that second one off and the plain block shows through. Either
way the record is untouched, heals on its own clock, and its rut comes straight back when the
block on top is broken - paving over a path is a way to stop tripping in it, not a way to repair
it. Both settings are yours alone despite sitting under `general`; nothing ever sends either of
them to a client, and neither changes the depth.

Writes go into the client world with no neighbour notification and no per-block render update - 
each chunk gets one range invalidation instead - and the queue is drained against a per-tick
budget, because flying into a well-travelled area can queue thousands of positions at once.
Overlays further out than `client.overlayDistanceChunks` (twelve by default) are not painted at
all, independent of render distance.

Rotation is a pure function of the position and how far the block has sunk: four wear patterns,
each turned its own quarter, scattered so that no block shares its turn with the four beside it and
no row repeats another, so a path reads as organic wear rather than a repeating tile. Nothing is
stored and nothing is sent - both sides derive the same answer - and a block's turn changes only
when it sinks another pixel. Only the top of a worn block turns, and only where its face has
no direction: dirt, grass, sand, gravel, snow, stone, cobble, netherrack, end stone and the like.
Whether a face has a direction is read from its own pixels (lines, a grain, straight edges across
it) and its name (brick, plank, tile, log, polished, carved and the rest), so bricks, planks and
tiles keep their way up in a modded pack as in vanilla; a looks file's `turns` key decides for a
block over both. `client.wearTurns` chooses **Turn and vary** (the default), **Turn only** (one
pattern turned four ways, a quarter of the room in the block atlas) or **Vary only** (four
patterns never turned, as earlier releases drew them).

**When worn blocks start turning**, `client.wearTurnStart`, chooses the stage the turn begins at:

- **Match the game, then sink** (the default) - until a block first sinks, its worn top keeps the
  turn the game gives the unworn block: none in 1.7.10, and the game's own random turn of dirt, sand,
  grass tops and the like from 1.12.2. From the first pixel of sinking, each depth takes its own turn.
- **When it first sinks** - the faint stages before the first sink are drawn unturned.
- **From the first stage** - turned from the first, faintest stage of wear.

## Wear textures built from each block's own pixels

Upstream ships one finished texture per stage, drawn against vanilla grass, dirt and sand. That
is exactly right for vanilla and exactly wrong for a pack with a dozen kinds of each.

So the authored art is **decomposed rather than drawn**. The grass art becomes a per-pixel
coverage sequence - which pixel of turf survives longest - that can be cut into any number of
gradations, and that sequence is then re-applied to whatever block is actually being worn.

The result: a Biomes O' Plenty grass wears into Biomes O' Plenty earth, red sand wears red,
GregTech stone wears grey, and a resource pack that retextures dirt changes worn ground for free.

Every other look is fully procedural, worked from the block's own pixels with no art behind it at
all, so all of them are safe on a block nobody ever drew wear for. There are **twenty-two**. The first eleven are
general looks, any of which suits many surfaces:

| Look | What it does |
|---|---|
| `grass` | takes the cover off in patches and lets the face underneath show through |
| `dirt` | rubs a growing patch of the surface away - what a trodden path is |
| `dirt_lite` | a narrower, shallower rub, leaving three fifths of the face untouched |
| `crack` | dulls a surface and splits it along a generated fracture network |
| `crack_lite` | the same run stopped a little over halfway, so a face grimes and hairlines without breaking up |
| `smooth` | flattens the face toward its own average color and darkens it |
| `smooth_heavy` | the same, taking rather more of the relief with it |
| `smooth_crack` | buffed flat, then cracked |
| `smooth_dirt` | buffed flat, then trodden across |
| `crack_dirt` | cracked, then trodden - the fracture network survives under the track |
| `crack_dirt_lite` | that same run stopped early |

The compounds run in the order their ids name, and the order was measured rather than chosen: a
crack run last blurs a track's edge away to a quarter of what it was, while a track worn last
leaves two fifths of the face carrying the fracture network pixel for pixel.

The other eleven were each made for one material, are named for it, and are what that material wears out of the box.
Each still takes every color it uses from the block itself, so any family can be set to any of them:

| Look | Made for | What it does |
|---|---|---|
| `sand_trodden` | sand | packs a firmer line, its grain closed and a little darker, with grains lifted lighter along its edge |
| `gravel_parted` | gravel | roughens and darkens from the first steps, with small dark patches that grow; the gaps between the stones darken and the flint stands out more |
| `cobble_polished` | cobble | roughens and darkens from the first steps, with small dark patches that grow; polishes the stone tops, grinds the joints and opens cracks that widen and darken |
| `snow_packed` | snow | flattens a walked-in track toward the face's average, a little darker and dirtier, with a few glints |
| `ice_scuffed` | ice | a haze and short scratches toward frost, never darker, and cracks only in the last quarter |
| `nether_charred` | nether | flattens, darkens and greys toward ash, with flecks of it |
| `end_bleached` | end | flattens and goes paler in patches, with grit, and from three tenths of the way cracks in the ender dragon's purple |
| `flesh` | flesh | a trodden patch darkens toward a bruise and closes its grain, with wet highlights |
| `taint` | taint | the ground blights darker in blotches that spread to the end of the run, while its own veins swell, widening and brightening over the last third |
| `sculk` | sculk | most of its glints go out one at a time and about a fifth stay lit to the end, while the face goes flat and grey |
| `cloud` | cloud | the whole face packs down, and a denser track opens with its fluff pushed up beside it |

**Classic wear** brings back the look each of those surfaces had before its own was made: `client.classicWear` for
every one, `families.<name>.classicWear` for one, both off as the mod ships, and both the first two rows of the wear
table's look picker. Each surface's look is **Default** as the mod ships, the first choice in the wear table and the
settings screen: the look made for that surface, or its classic look while classic wear is on. A look you chose by
name is kept whichever switch is on. A settings file from an earlier release reads a look still at that release's
default as Default, and keeps any other look as picked.

**Glowing wear.** Worn end stone's purple cracks, the ash on worn nether ground and the glints sculk keeps lit are drawn
a second time at a light of their own - 9 of 15 on the end, 5 on the nether, 7 on sculk - and that light is only ever
raised, never lowered. At night they stay lit while the ground around them goes dark; by day they are a few percent
brighter than the ground at most. `client.glowingWear` is on as the mod ships. Off, the glow is not made at all and
takes no room in the block atlas, which suits a shader pack that handles light itself. It takes effect on the next
resource reload.

Two ids that were looks once are not in that table and are still read: a family set to `sand` or to
`polish` lands on the rub, so an older config file goes on working rather than being refused.

Which look a family uses is config, and [the wear table](#the-wear-table) draws every one of them
on your own blocks before you pick.

How finely the run is drawn is also yours. `client.wearGradations` defaults to **eighty** - 
one distinct picture per step of the chain, so no two consecutive steps look the same - and can
be taken down to sixteen, where consecutive steps share a picture five ways.
`client.wearRotations` defaults to four. The block atlas is measured at every stitch and the wear
textures are planned into the room it actually has. A very large pack, or one drawn at
thirty-two pixels, first lets up to a tenth of the gradations around the middle of the run draw
their neighbour's picture, every step still counted; then gives up patterns, four down to one;
then gets a coarser ramp, never below sixteen gradations; and only past that do the faces last in
registry-name order wear their family's generic art rather than their own, vanilla's ground and every mod's natural
ground the data files name kept ahead of decorative variants. The log says which,
every stitch. A picture that comes out the same as another is stored once.
**Under Angelica on 1.7.10**, which gives every block texture a border so its mipmaps stay clean,
this mod's worn pictures take a border of their own, `client.angelicaWearGutter`: **Automatic**, the
default, tries Angelica's own width and then 8, 4, 2, 1 and no border, keeps the widest at which
everything asked for fits, or none where nothing wider does, and names its choice in the log. Under the client tab's
**Advanced** heading in the settings screen, **Automatic, at least 2 pixels** chooses the same way but gives up
patterns and then wear stages before it goes below 2, and a fixed 1, 2, 4, 8 or 16 pixels forces one; where a border
is kept, patterns give way first and then stages, and only where not every surface fits at it even at one pattern and
one stage is a narrower one taken, which the log says. In GT New Horizons 2.9.0 as it ships it takes 4 pixels, with all four patterns and all eighty wear stages.
On 1.7.10 the room is also held to what the stitcher in use packs: vanilla's never fills more than half of the card's
largest square, so with it (lwjgl3ify's STB stitching off, or no lwjgl3ify) a plan made to that square is priced at
45% of it; with Angelica's border, lwjgl3ify's STB stitcher is held to nine tenths. OptiFine's stitcher fills the whole
square and is held to nine tenths of it; FastCraft packs the atlas itself, worn pictures and all, which are composed before it packs as they are before vanilla's stitcher, can fill as little as half, and is held to 45%. The room is an 8192 square unless `client.largerAtlas` is on, which plans the
wear up to 16384 where your card says it can address one - four times the video memory, and a card that
cannot really hold one draws every block black with nothing in the log, so it is off unless you ask.
`client.maxWearSprites` can only ask for less than that room, and at its
default it never does; set below what the family fallbacks alone come to, several thousand sprites
at the default gradations and rotations, it leaves every face on its family's generic art.

The sprites are generated at the one moment every block's own pixels exist - after the texture
atlas has loaded everything and before it starts throwing pixel data away. Changing stage counts,
looks or texture settings triggers that rebuild for you; there is nothing to press.

**The pictures already made are kept**, so a resource pack switch makes again only the pictures of the blocks the
pack changed, and a second start makes almost none. They are kept in memory, at most 192 MB with the least recently
used let go, and in the `trmtr-cache` folder in the game folder, at most 512 MB with the oldest let go first. Each
picture is filed under everything it is made from - the block's own pixels, its look, the gradation, rotation and
turn, every setting, and this mod's version - so a changed block, look or setting makes its pictures afresh. A
picture with a moving layer behind it is never kept. A file in the folder that is cut short or damaged is passed
over and its picture made again; one game writes the folder at a time, and a second game run from the same folder
keeps its pictures in memory alone. Deleting the folder is always safe, with the game running or not: it costs one
round of making the pictures again. `client.wearPictureCache` is on as the mod ships; off, every picture is made
afresh at every resource reload and the folder is neither read nor written, and what it already holds stays until
it is deleted. It takes effect on the next resource reload.

The tables the wear is filed in are keyed by the block itself rather than by its id, because Forge
renumbers modded blocks when a world is loaded or a server joined and a table filed under the old
numbering would draw one block's wear with another's pictures.

## Cost curves

The price of a gradation is not the same all the way along a run. Each family names a
**cost curve** that decides where along its own chain the traffic is spent:

| Curve | Shape | Families that ship with it |
|---|---|---|
| `flat` | the hundredth scuff costs what the first did | cobble, stone, netherrack, end stone, taint |
| `sod` | turf tears at a touch; the earth beneath does not | grass, dirt |
| `settle` | displaces under the first passes, then settles into a shape it will not give up | sand, gravel |
| `pack` | one footfall in fresh powder is a whole gradation; packed snow is four times dearer | snow, flesh, sculk, cloud |
| `glaze` | climbs in a straight line the whole way and never levels off | ice |

Every curve is **normalised against the family's own gradation count**, so the total a run costs
never moves - only where along the run the cost sits. Snow's first gradation is eight tenths of a
crossing and its last is three and a third; ice's first is four crossings and its last is
forty-eight. Both average out to exactly the figure in the family table.

## Physical sinking

Later stages do not just discolor, they hollow out. `general.physicalDecay` picks how far that
goes:

- **`real`** (default) - ruts you can walk down into. The only mode where the ground you see and
  the ground you stand on are the same thing.
- **`visual`** - ruts you can see but not feel. You stand a little above the deepest of them.
- **`off`** - flat wear only.

`real` is the only place the mod touches collision, and the reason is worth stating plainly.
Everywhere else a worn position is a lie the client tells itself. But the ground you stand on is
the server's business, and at a worn position the server still holds ordinary full-height grass.
So `real` mixes into `Block.addCollisionBoxesToList` to answer for a shape it never placed.

That method is the busiest in the game - collision runs for every moving entity, every tick,
across every block its box sweeps - so the cost of *not* being worn ground is what matters. It
is a static boolean and a flag stamped onto the block instance when surfaces were resolved. Only
a block from a family that can sink ever reaches a position lookup.

Half a block is where most families ship, and it is not an arbitrary number: two engine limits
sit exactly there. A player's step height is 0.5, so climbing out of a rut that deep works with
no margin at all and a ninth pixel cannot be climbed out of; and mob path-following rounds an
entity's height to a node by adding a half and truncating, so one sixteenth deeper and mobs
truncate their path every tick. A family can be set as deep as **fifteen** - the record holds the
depth in four bits and one of the sixteen values is *flat* - but past eight what you are building
is a pit rather than a road, and that should be a decision rather than an accident. Ice ships at
four, because a scuff on ice is not a hole; grass at nought, because it sinks through dirt.

Two consequences of `real`:

- **Every client is shown the ruts and cannot switch the overlay off while connected.** A player
  with it off would be tripping over dips they never drew. Their own preference is left alone
  and comes back the moment they disconnect.
- Both sides work a rut's depth out from the wear stage rather than sending it per block, so
  they have to agree on the numbers behind that. The server sends its own geometry and pricing on
  connect and the client rebuilds against it - see [Servers](#servers).

If the mixin ever fails to apply, the server drops itself to `visual` and says so in the log,
rather than letting clients predict a floor the server disagrees with.

## Wearing through into other surfaces

A family names what it exposes as it sinks, in `families.<name>.wearsThroughTo`. Grass shows the
earth under it; stone shows broken stone, then the grit that comes off it, then the ground it was
laid on; cobble shows gravel and then dirt; gravel shows dirt.

All of that waits on `general.wearThroughToOtherSurfaces`, which ships **off**, so out of the box
every surface but turf hollows out as more of itself and the lists above sit ready rather than in
use. Turf is the exception because it has no choice: it is a face rather than a substance, with no
depth of its own to sink into, so the earth beneath it is the only rut it can have - which is why
it answers to `general.grassWearsThroughToDirt` instead, and why that one ships on. Sculk is the other exception: it
is a skin over the deepslate it grows on, so it answers to its own list alone, which ships as `stone`, and a deep rut
in it shows the rock beneath. Turning the
wholesale switch on costs nothing in steps or in price; a run is the same length either way and
each step costs the same, so it changes what a rut looks like on the way down and nothing else.

The pixels of depth are shared out between the families in that list, earliest first. This
changes only what a rut **looks like** as it deepens - never how many steps it takes to get
there, and never what any of them costs. A family whose chain never leaves home simply wears
deeper into itself.

`general.wearPaceFollowsTheGround` decides whose prices apply once a chain has carried into
another family's material: on by default, which means a stone road is priced as stone the whole
way down rather than getting cheaper as it exposes gravel.

## Slabs, stairs and layered blocks

A **slab** walks the same chain at the same prices, with its rut drawn half as deep. A **stair**
shows every gradation of its wear in its face and none of it underfoot: a stair states its own
shape and never has a height clamped onto it. Both are found by detection and both have their own
per-family switch (`families.<name>.slabs`, `.stairs`).

**A slab or stair takes its full block's ruling.** It wears in the family its full block wears in, and stays unworn
where its full block is left unworn: a sandstone slab wears as sandstone does, a blackstone stair as nether, a Better
End jadestone slab as end stone, and a slab of planks, bricks or stone bricks not at all. Where a mod's slab is named in
a data file, it is named at its full block's family.

With **Chisel** installed, the liquid inside a layered block - the lava and water in lavastone and
waterstone - is painted into the worn texture rather than leaving a grey block full of holes, on 1.7.10
and 1.12.2, and the water is drawn through where the carving is open (`client.seeThroughInnerLayers`, on
wherever Chisel is installed). On 1.7.10 the carved shell is also lifted a hair clear of the liquid, so
the two do not flicker under a renderer that moves one and not the other. 1.12.2's Chisel draws the two
as one model, which does not flicker, and Chisel for 1.16.5 has no lava or water stones.

## Healing

Every record stores the absolute world time it was last walked on, so recovery is a function of
elapsed time rather than of ticks spent loaded. When a chunk loads, whatever recovery it missed
is applied in one pass - a chunk nobody has been near for two in-game months heals exactly as if
it had been loaded the whole time, and costs nothing while it is away. That is what makes
healing affordable on a world where most explored chunks are unloaded at any moment.

The clock is in-game time, so leaving the server switched off for a week repairs nothing. It is
also **held still whenever no player is connected** (`healing.pauseWhenEmpty`, on by
default), so a road does not grow back overnight through hours nobody was there for. Golems are
deliberately exempt from that pause: a golem set to hold a road is doing work, and work should
not be free.

Each family owns its recovery outright - see [the family table](#surface-families) - rather than
deriving it from what the family cost to wear. `healing.healingRate` scales all of them at once.

## Weather

Rain is a **recovery discount**, not a gate. Turf, earth, sand and gravel mend twice as fast
while precipitation is actually falling on them (`families.<name>.wetRecoverySpeed`, 2.0 for
those four and 1.0 for everything made of stone). Anything under 1.0 is read as 1.0, so this can
speed recovery up and never slow it down, and covered ground simply mends at the ordinary rate.

There is also an opt-in gate. `families.<name>.healsOnlyWhenWet` - **off for every family as
shipped** - makes a surface bank its elapsed recovery and pay it out only while it is actually
raining or snowing on that spot, metered at a gradation every few seconds so a downpour catches a
road up rather than repairing it instantly. The `weather` category decides what counts as wet:
whether open sky is required, whether dry biomes ever mend, and whether the Nether and the End - 
where nothing falls at all - are excluded from the rule rather than frozen for ever by it.

The whole feature is off until somebody turns a family's switch on, and every sub-rule has its own
toggle.

## Snow cover

**On by default.** Snow lying on ground takes the traffic first: a layer absorbs the wear and is
trodden away before the ground beneath starts to mark, and a half-trodden track fills back in
after about a day of snowfall.

This is the one part of the weather work that destroys real blocks - a snow layer trodden through
is genuinely removed - so it is listed again under [Removing the mod](#removing-the-mod).

## Bone meal

**Bone meal mends worn ground.** Deliberately unevenly: the patch it reaches is a random size up
to `bonemealRadius`, with the corners dropped as it grows so the mend comes out roughly round,
and each square in it rolls its own repair amount from one gradation up to `bonemealMaxSteps`.
A fixed one-block, one-step repair meant standing on each square in turn and the result was as
square as the effort; a few scattered handfuls tidy a junction without anyone counting blocks.

Mending also **costs a block of each kind of ground it mends** (`general.bonemealCostsABlock`, on
by default) - you are filling a rut in, and the material has to come from somewhere. It is taken
from anywhere in your inventory, once for each kind of ground in the patch: a handful across a
grass verge and a cobble road costs a block for the grass and one for the cobble, and a square
whose ground you are carrying nothing for is left as it was, and chat says so whenever the handful
mended something or was aimed at worn ground.
`families.<name>.repairBlocks` is what lets a grass path or a turf road be paid for with ordinary
dirt rather than demanding the exact block; `healing.repairAnyInFamily` widens that to any block
of the family. Creative mode pays nothing.

The bone meal is only spent on mending if something was actually repaired. A handful that mends
nothing goes on to do whatever it would have done anyway, so it still behaves normally on crops
and saplings standing on worn ground - and on grass it still grows grass, even beside a rut you
had nothing to fill.

## What a route does to what is standing in it

Six separate settings, and they do not all ship the same way:

| Setting | Default | What it does |
|---|---|---|
| `trampling.vegetation` | **off** | crossing the same plant often enough breaks it; the count fades, so only a busy route does |
| `trampling.leaves` | **off** | walking on the same leaf often enough breaks it - a route over a canopy or a leaf bridge thins away |
| `trampling.groundCover` | on | a plant standing on a square comes down with it when the ground drops a level |
| `trampling.groundCoverHolds` | on | except saplings and flowers, which hold their square just short of dropping |
| `trampling.groundCoverOnSink` | on | plants come off a square only when it drops a level, not at every gradation it wears |
| `trampling.groundWearsAway` | on | a square worn a full threshold past the end of its chain is removed, dropping nothing |

Both trampling switches keep a count against each plant or leaf that fades at
`healing.wearDecayPerDay`. A reinforcement or a ward on the block refuses them, a plant in tilled
soil is spared unless `trampling.groundCoverOnTilled` is on, and a slab or a carpet laid on a leaf
takes the traffic.

`groundWearsAway` is the mod's most destructive default. A pin, a reinforcement, a ward or a path
light each refuse it, so anything you have deliberately marked is safe from it.

## Which blocks erode

Naming every erodable block in a config would go stale the moment the pack updated, so the mod
walks the block registry at startup and classifies by what a block **is** - superclass, material,
and a name check to keep the material rule from swallowing near-misses like farmland and sandstone.
The rules alone turn soul sand away too, as they do every block shorter than its cell; it wears as sand because the
mod's own data file names it, beside vanilla mud as dirt from 1.20.1, and mycelium wears as grass; worn, it still slows
what crosses it as soul sand does, and Soul Speed counts it from 1.16.5. From 1.21.1 vanilla's sand and gravel are told apart by name
and another mod's falling block by sound, so a mod that gives gravel sounds of its own does not make it sand. Detection is identical on client and server and touches no client-only API. What a
client concludes for itself is only the starting point, though: a server names the fingerprint of
the table it is actually using, and a client whose own table differs asks for it and uses the
server's for the visit, so two machines that classify a modded block differently do not end up
drawing two different worlds. It is dropped on disconnect like every other server-owned figure - 
see [Servers](#servers).

What it found is written back into `families.<name>.blocks`, so that list doubles as a record of
what is actually being affected rather than a black box. Anything you add by hand is kept. To
freeze the list, turn `surfaces.autoDetect` off and edit by hand - with detection on, deleting an
entry does nothing because it gets put straight back. To drop a single block while leaving
detection running, put it in `surfaces.exclude`, which always wins.

Above detection sit **data files**: small JSON files that name a block's family, shape and look, shipped by this mod
for the blocks detection gets wrong, and by any other mod or pack that wants to (see
[For mod and pack authors](#for-mod-and-pack-authors)). Data beats detection, and your settings beat data, with one
refinement: a line in a family's block list that says only what detection would have said counts as detection's,
because detection wrote it there. So a correction shipped in a later release reaches a world that already ran, and a
line you wrote that disagrees with detection still wins over everything.

Detection and the shipped data have been checked against ten large modpacks and three sets of terrain mods across the
eight editions, and what
each one's natural ground does is in [`docs/MODDED-TERRAIN.md`](docs/MODDED-TERRAIN.md).

**Mycelium and soul sand, in a settings file an older release wrote.** Both used to be in the shipped `surfaces.exclude`,
and a settings file keeps what it was written with, so in an existing world neither wears until
`minecraft:mycelium` and `minecraft:soul_sand` are taken out of that list. A new settings file leaves them out.

`/trmt surfaces` reports what it found, and `/trmt data [block]` says which file, if any, decided a block.

## Surface families

Sixteen families. Fourteen of them wear; leaves and vegetation exist only as trampling targets and are
never staged or priced. Flesh, taint, sculk and cloud are found only where something places them - vanilla's sculk from
1.19 and Et Futurum Requiem's on 1.7.10, and Biomes O' Plenty's flesh, Thaumcraft's taint, Deeper and Darker's sculk and the Twilight Forest's fluffy cloud
where those mods are installed - and the settings screen shows a family's rows only when the pack holds a block of it.

| Family | Look | Curve | Wear per gradation | Crossings per gradation | Crossings, end to end | Sinks to | In-game days to recover fully |
|---|---|---|---|---|---|---|---|
| `cloud` | `cloud` | `pack` | 0.8 - 1.6 | 2.4 | 115 | 4px | **6** |
| `snow` | `snow_packed` | `pack` | 0.8 - 1.6 | 2.4 | 192 | 8px | **6** |
| `sand` | `sand_trodden` | `settle` | 1.2 - 2.4 | 3.6 | 288 | 8px | **30** |
| `flesh` | `flesh` | `pack` | 1.2 - 2.4 | 3.6 | 288 | 8px | **37.5** |
| `sculk` | `sculk` | `pack` | 1.2 - 2.4 | 3.6 | 288 | 8px, into stone | **100** |
| `gravel` | `gravel_parted` | `settle` | 1.4 - 2.8 | 4.2 | 336 | 8px | **45** |
| `ice` | `ice_scuffed` | `glaze` | 10 - 16 | 26 | 1,248 | 4px | **31** |
| `dirt` | `dirt` | `sod` | 8 - 12 | 20 | 1,580 | 8px | **100** |
| `grass` | `grass` | `sod` | 8 - 16 | 24 | 1,920 | via dirt | **125** |
| `cobble` | `cobble_polished` | `flat` | 12.5 - 20 | 32.5 | 2,600 | 8px | **170** |
| `taint` | `taint` | `flat` | 12.5 - 20 | 32.5 | 2,600 | 8px | **125** |
| `stone` | `crack` | `flat` | 25 - 40 | 65 | 5,200 | 8px | **320** |
| `nether` | `nether_charred` | `flat` | 25 - 40 | 65 | 5,200 | 8px | **400** |
| `end` | `end_bleached` | `flat` | 25 - 40 | 65 | 5,200 | 8px | **400** |
| `leaves`, `vegetation` | - | - | - | - | - | - | trampling only |

Flesh, taint, sculk and cloud take no discount from rain.

**Wear per gradation** is the random threshold drawn per position. **Crossings per gradation** is
what that works out to for a player on foot at the shipped multipliers, averaged across the whole
run - a mount halves every one of these, and the cost curve moves where along the run the cost
sits without changing the average. **End to end** is a whole chain, from untouched ground to as
worn as it gets.

An in-game day is twenty real minutes, so 100 in-game days is about thirty-three hours of play.

Two of these numbers are worth reading against each other. Snow at six days and end stone at four
hundred is a sixty-seven-fold spread inside one mod, and it is deliberate: snow is the only
surface in the game that gets **replaced from above**, and ice the only one that **re-forms
itself**, while nothing whatever falls on a road in the Nether or the End. That last is also why
those two recover a quarter slower than stone despite wearing at exactly stone's rate - every
overworld surface is mended by weather and neither of those places has any.

Each family has its own config section: on/off, whether detection may fill it, its block list,
slabs and stairs, gradation count, thresholds, cost curve, healing rate, wet-recovery speed and
wet gate, wear look and strength, sink depth, layers per pixel, what it wears through to, what may
pay to repair it, its resistant blocks and their multiplier, and a ceiling on how far along its run
it may go at all. Where a family starts to sink is not among them: a run lays its gradations on the
face first and every step after them sinks, so the old `sinkStartFraction` had nothing left to move
and is taken out of the file rather than left promising something it cannot do. A `maxSinkPixels`
of nought is what stops a family sinking.

`general.maxWearFraction` and `families.<name>.maxWear` cap that last one - whichever is lower
wins. Set to 0.25 and everything stops about where a path reads as a path and never hollows out.

## Made ground

**Tilled soil never erodes.** A field somebody hoed should stay a field, so farmland is excluded
outright - it is not a full block anyway, which detection already rejects.

**Grass paths do erode, but slowly.** A path is made ground: somebody wore it in on purpose, so
it should stand up to traffic rather than be immune to it. Path blocks sit in the dirt family
with `families.dirt.resistance` applied - eight times the wear before a gradation advances, and
no change at all to how fast they recover. The list is `families.dirt.resistantBlocks`, and the
same mechanism works for any block you want to toughen.

## Tampers

The mod's main item: a hand tool for shaping worn ground directly instead of walking it in.

- **Left-click** wears one gradation in. **Sneak + left-click** mends one. Held down, it is one click until the key
  is let go or the crosshair moves to another block.
- **Right-click** mends a patch out to the tool's reach.
- **Sneak + right-click** pins the square, or lets it go.

Mending fills the rut with what the ground is made of, taken from your inventory once the
gradation has gone back: what the ground drops for the hand tamper (earth for grass, cobble for
stone), or a block of the ground itself or anything the family's `repairBlocks` names for bone
meal and the chunk tamper. A patch or area over mixed ground pays for each kind separately and
leaves alone any kind you are not carrying. Wearing costs nothing but the tool's durability.
Mending that costs material earns a little experience (`healing.xpFromHealing`); mending that
costs nothing - creative, a cost set to 0, the Wayfarer's Tamper - earns none, so wearing a
square in and mending it out again is never a farm.

Tampers come in **grades**, and the grades are read from config
(`general.tamperGrades`) as `name:oreName:uses[:reach]` entries rather than hard-coded - so a pack
can add its own. The shipped list has **forty-three entries**: iron, gold, diamond and netherite at
512, 256, 2048 and 4096 uses, and thirty-nine GregTech and Thermal metals besides, from tin at 300
to neutronium at 32,767. The number rather than the metals is the point, because anything the pack
has no ingot for is simply skipped - and the grade the Wayfarer falls back on where neither
netherite nor diamond can be made is whichever has the most uses written against it, which on the
shipped list means neutronium wherever the pack registers its ingot.
Each is crafted from the ore-dictionary name its entry gives, so any pack's ingot or plate works.

A **Chunk Tamper** does the same to a whole cube of ground at once, with the area and the
gradations per use both adjustable in-world (right-click air to resize, sneak + right-click air
for depth, ctrl + right-click for its settings screen). It is priced per gradation mended, one
block for every `general.chunkTamperGradationsPerBlock` (four by default), each kind of ground
paying its own - so it costs as much as it puts back, about a quarter of what the hand tamper's
single-square mend would charge for the same gradations. A figure set under an
earlier name for that key is carried across as the file is read rather than quietly reset, so a pack
that tuned it keeps its tuning.

The **Wayfarer's Tamper** is the top of the family: works any ground for nothing, and never wears
down. It is built around a chunk tamper with a nether star above it - netherite where
`integration.gtnhEnhanced` is on and a netherite chunk tamper can be made, diamond where one can,
and on a grade list that makes neither, the grade with the most uses written against it - so the
only lists that leave it uncraftable are ones that make no chunk tamper at all - that, or a pack
with nothing registered as `blockDiamond`, which the log says at startup. The choice is made
once, as the game starts.

## Reinforcement, warding and path light

Three enchantments, each of which unlocks a mode on a chunk tamper or a Wayfarer's Tamper. Each
has a single level, and each costs a material to apply to a block and can be taken off again.

- **Reinforce** - three levels, stored on the record itself. A reinforced block resists blasts,
  the third level proof against anything, and the same reinforcement hardens the ground against
  feet: each level adds another whole lifetime of traffic, so a road at the third level takes
  four times the walking to wear through.
- **Spawn ward** - nothing spawns on a warded block. Hostiles and passives are barred separately,
  so a paddock can keep its animals and still refuse everything that comes out of the dark. The
  ward belongs to the block, so it holds exactly where it was put and nowhere else.
- **Path light** - ground that glows, in graded levels and a chosen color, without placing a
  light source in the world.

Waila, or Hwyla, reports all three - reinforcement and wards on any block, worn or not, and light on the worn
ground that carries it - and each of them refuses `trampling.groundWearsAway` on the square it is
applied to.

Each comes as a book: crafted, found in a stronghold library or a dungeon chest, rolled onto a plain
book at an enchanting table, or bought from a librarian. Each feature has its own switch - 
`reinforce.enabled`, `spawnward.enabled` and `pathlight.enabled`. With one off, its enchantment keeps
its id, so a tool already carrying it is not left with a broken one, but the mode does nothing and no
new book of it is handed out: tables and librarians stop at once, and from the next start its recipe,
chest finds, achievements, trophy and quest drop out rather than offering a lesson nobody can use.
Nothing already made is taken back: a book in a chest or a librarian's trade already rolled stays,
and it will not go onto a tool while its switch is off, except in creative mode.

## The Golem of Ways

Built in the world the way an iron golem is. A golem holds a stretch of ground at a wear level
you choose - wearing it in or mending it back - so a road you want kept at half-worn stays there
whether or not anybody walks it.

It has an inventory screen, spends tools and material out of it, and takes **upgrades**: range,
speed, sparing, frugal, deep, green, stout, fierce, settled, and an omni part that carries the
set. Fitted parts change what it can reach and what it costs to run.

That last part is really a pair rather than one. Binding all nine together makes an **Unstable
All Ways**, which carries the whole set and wears three to nine of them at a time, choosing again
every minute - with its storage always among them, so nothing it is carrying can be stranded by the
roll - and a nether star settles that into the plain All Ways afterwards. `golem.unstableOmni`, on
as shipped, is what decides whether the unstable step exists at all; off, the nine craft straight
to the settled part and anything already holding an unstable one goes on working.

Mending costs it **twice what the same work costs you** with a plain tamper or a chunk tamper, as
it comes. It is priced the chunk tamper's way: `golem.blockCost` (2) blocks for every
`general.chunkTamperGradationsPerBlock` (4) gradations of one kind of ground, each kind rounded up
on its own once a stroke. A golem working a chunk tamper or the Wayfarer's therefore spends two
blocks wherever your chunk tamper would spend one - 114 for a fifteen-by-fifteen layer one
gradation deep, where yours spends 57. Every stroke buys at least one whole purchase for each kind
of ground it mends, so a golem working a plain tamper, which puts back one gradation a stroke,
spends two blocks a gradation, twice your single-square mend; and ground any golem keeps up a
gradation or two at a time costs it close to that, whatever tamper it holds. Frugal Ways halves
`golem.blockCost`, rounding down and never below one, which at the defaults is parity. A golem is
never free: the Wayfarer's Tamper, and a chunk tamper with `general.bonemealCostsABlock` off, cost
you nothing and still cost a golem its blocks. What pays is bone meal's rule, not the hand tamper's
drop rule, taken from its own storage and then, with Settled Ways, from the containers round its
anchor. A golem that has asked those stores for a kind of ground they cannot pay for remembers the
refusal rather than walking the whole list again on every stroke; it tries that kind again when the
stores are next looked at - never more than ten seconds - or when its anchor moves or something is
put away. Ground nothing in reach pays for therefore costs it a pause rather than its whole round.

A hopper or a dropper may put in the ground it mends with and nothing else, and never into its last
empty slot, which the golem keeps for a tamper to replace one that breaks and for what its work
turns up. No hopper or hopper minecart can take anything out: tampers and the fitted upgrade come
out by hand, and whatever it has picked up comes out by hand or, with Settled Ways, as surplus it
puts away itself. That is enforced through the sided-inventory checks
vanilla's hoppers honour. A mod that moves items without asking them - taking a stack out directly,
or changing one in place - cannot be refused without also refusing the golem's own screen.

It will also **reinforce** ground: throw a bucket of concrete (or the pack's equivalent) into the
ground it keeps and it eats what its round carries it past, one at a time - chewing each with a
pose of its own and handing the empty bucket straight back - then takes a random block inside its
area up a level. It will not go and fetch a bucket thrown across the field, and it takes no bite
at all while nothing in its round wants reinforcing. It notices thrown material only while it is
picking things up, so `golem.pickUpDrops` off switches this off as well.

The whole golem is behind `golem.enabled`, and its upgrades behind `golem.upgrades`. With either
off, the achievements and quests that would ask for one quietly drop out rather than sitting on
the page unearnable.

## Draughts

- **Draught of Lightness** - you wear no ground at all while it is on you.
- **Draught of the Heavy Foot** - its opposite; you wear ground far faster.

The Lightness draught carries the original mod's own ingredients. Both are **mixed at a bench
rather than brewed in a stand**, and that is a constraint of both versions rather than a choice: there is no
brewing API, vanilla works out what may leave a stand from four bits of a damage value, and only
three of those sixteen patterns are unclaimed across a large pack - with no cheap way to tell
whether another mod has taken one, and no worse failure than quietly handing somebody the wrong
drink. The Heavy Foot is reversed out of the Lightness with a fermented spider eye, the way
vanilla reverses every other potion.

With GregTech present both get harder recipes: the Lightness wants an awkward potion, three
feathers, a ghast tear and the pack's lightest ore.

Both can be switched off individually or as a pair. If the potion ids they claim are ever taken
by something else, the mod strips the orphaned effect rather than letting a client crash on it.

## Books, achievements, quests and trophies

**Four guide books**, each with its own art and reading screen: an overview (Mk I), a technical
one (Mk II), a command reference, and a golem manual. They turn up in generated chests.

**Sixteen of them**: making each of the three tampers, using each enchanted mode and binding each
lesson into a book, standing a golem up and fitting All Ways, reading each book, and a completionist
entry for the whole shelf.

On **1.7.10** they are sixteen achievements on a page of their own. On **1.12.2** they are sixteen
advancements, because 1.12 removed the achievement system - this is the one place that edition
cannot be 1:1, and it is a change of mechanism rather than of content. They read the same translation
keys, so one set of translations serves both. One real consequence: a JSON file cannot be registered
conditionally, so every switch an achievement answered to is read where the advancement is granted
instead.

**BetterQuesting** and **Amazing Trophies** are integrated by writing their own JSON into their
own config folders - the mod links against neither, so both cost exactly nothing when absent. The
quest chapter is written additively into `DefaultQuests` - on 1.12.2, whose BetterQuesting keeps a
pack's whole book in `DefaultQuests.json`, merged into that file, this mod's own chapter alone and the file
copied beside itself as `DefaultQuests.json.trmt-backup` first - and quests whose subject is switched off
are dropped, with anything that depended on them re-parented onto what is left, and the Wayfarer's
Tamper offered as the final prize carries only the enchantments the chapter still teaches. Where the pack has not
got GT New Horizons' loot bags or HarvestCraft's food, the rewards are vanilla stand-ins: a Steam bag is 4 iron
ingots and 8 coal, an LV bag 2 gold ingots and a diamond, the food bread, cooked beef or baked potato, and the
finale's bags 4 diamonds.

**On 1.12.2 both file shapes are unverified.** They are the 1.7.10 edition's, and everything around
them is confirmed - the folders, the fingerprint of what was written, the guards that make each one
do nothing when its mod is absent - but nobody has checked either format against the 1.12.2 versions
of those two mods, and Amazing Trophies may not exist on that version at all. A file written there
is offered rather than accepted; a pack without those mods is unaffected either way.

**World-gen loot**: tools, books, draughts, golem parts and enchanted books can turn up in generated
chests, added additively, in any pack, GregTech or not. `loot.lootFinds` takes all of them out and a
weight of 0 takes out what that weight covers, which for three of them is a group:
`loot.enchantBook` covers all three unlock books, `loot.guideBookRare` the Mk II, Commands and Golem
guides, and `loot.golemUpgrade` every ordinary golem upgrade. A single unlock book goes only by
turning its enchantment off. All of these are read as the game starts.

**They are not as rare as they sound, and the measured figure is worth having**: this mod's
seventeen dungeon entries come to 35 against vanilla's 127 - about a fifth of what a dungeon chest
gives out - and 28 against 71 in a mineshaft. The same holds in every edition, whose chest pools are
the same size. Divide the weights by five if you want this to be a genuine rarity.

Separately, items can be handed to a player on arrival in a world - every one of those ships off.
Not on a fresh spawn but on any login where that player has never had that item *in this save*, so
turning one on reaches people already playing, and turning it off and on again hands out no seconds.

## Maps

**Worn ground is colored per position from the real block underneath**, rather than every modded
dirt collapsing to one flat brown. Every edition does that, by two roads: JourneyMap is handed a
color of its own, and every other map reads the block's own answer.

### JourneyMap, in every edition

JourneyMap is handed an RGB value for each worn square. It starts from JourneyMap's own color for
the block underneath - its average of that block's texture, the distinct dot each modded block
shows - and, where JourneyMap will not answer, from that block's map color and then its family's.
On 1.7.10 a block is asked its color with nothing but a metadata value, so that edition reaches
JourneyMap through three hundred and fifty-seven lines of reflection against its internals; the
later editions answer through the one handler JourneyMap calls for every worn square. Then two
things happen to the color:

- it **travels toward what the ground is becoming**, in step with how far along its chain the
  square has walked, so a turf path leaves green and arrives at earth instead of the map calling a
  bare dirt track a lawn all the way down;
- it **darkens** with wear, so a road reads as a road.

Both of those answer to `surfaces.mapTracksWear`, on as shipped. Off, a map draws every square as
the material it started as. How far a fully worn square darkens is `surfaces.mapWearDarkening`, 0.62
by default, spread evenly over every gradation the ground has - about eight tenths of one per cent a
step on a family with eighty of them.

Optionally - `client.desirePathHighlight`, **off as shipped** - a worn square can also be pulled
toward a color that is not a material at all, so routes stand out on the minimap. At a half the
material is still readable with the traffic laid over it; at one, worn ground is drawn entirely in
the highlight color. The default color is a violet, chosen for being a color no ground in any
dimension is, and it stays separable for the common forms of color blindness. It scales by the
square root of the wear rather than linearly, because the interesting case is a route somebody has
just started using.

All of it is reflective, so a JourneyMap that moves its internals falls back to the generic
coloring rather than crashing. With the highlight on, the log says once when JourneyMap has really
asked for a highlighted square, giving both colors, and warns once if this client holds worn ground
and JourneyMap has asked for nothing.

### Every other map

On **1.12.2 and every later edition** a block is asked its map color with the position in hand, so a worn square
answers for itself: **the material it has worn into** - its family's map color, a lawn's own color while its top
still shows (worn mycelium stays purple), earth once a lawn has worn through or sunk, gravel as stone and end stone as sand, because the game's own answer for
those two names the wrong material. That one answer serves Xaero's Minimap and anything else that
reads the world. On 1.20.1 and 1.21.1 three more maps have been opened over worn ground and draw it in its colors:
**[Xaero's World Map](https://www.curseforge.com/minecraft/mc-mods/xaeros-world-map)** on every loader,
**FTB Chunks** ([Forge and NeoForge](https://www.curseforge.com/minecraft/mc-mods/ftb-chunks-forge),
[Fabric](https://www.curseforge.com/minecraft/mc-mods/ftb-chunks-fabric)) on 1.20.1 and on 1.21.1 NeoForge and Fabric,
and **[VoxelMap Updated](https://modrinth.com/mod/voxelmap-updated)** on Fabric. On 26.1.2, 26.2 and 26.3, JourneyMap
and Xaero's Minimap have been opened over worn ground and draw it in its colors on every jar but 26.1.2 Forge and 26.2
Forge.

Those editions also **darken a worn square**, to one color. The palette such a map draws with
is sixty-four fixed entries, so there is no fraction to dim by - but an entry can be picked for being
darker, and that is what `surfaces.mapWearDarkening` decides there: the nearest entry to the
material's own color darkened by that much. Grass at `#7fb238` is drawn as `#392923`. A square that
shows any wear at all is drawn in it and does not darken further, so **a road is visible on the map
and how worn it is is not**. Where a pack's ground has nothing darker in the palette worth picking it
keeps its color, and the log says so once, by name.

On **1.7.10** **Xaero's Minimap** reads the client's world and asks each block for its tint. Worn
ground answers that question with how far along its run it has come, so a road darkens on the map
as it wears (`client.mapWearThroughTint`). Xaero's asks in its *Accurate* block-color mode, which is
its default, and in *Vanilla* mode only when its own *Biomes in Vanilla Color Mode* is on as well.
With both off it takes the block's map color and hands it back without asking anything about the
position, so a path then shows only where the ground has worn through into a different material.

**Every edition tells Xaero's Minimap when a worn square changes.** This mod never sends a block
packet - wear is painted into the client's own copy of the world - so a map that keeps what it drew
would keep the first square for ever. It is reflective and switches itself off if Xaero's has moved
its internals.

**The vanilla map item never shows wear, in any edition.** It is drawn from the server's own blocks,
and no worn square exists there: this mod paints them into each client's copy of the world and writes
nothing into the save. Minimaps read the client's world, which is why they show the path.

**On 1.12.2 and every later edition, `client.mapWearThroughTint` does nothing.** It withholds a fraction of a tint
from a world-reading map, and those maps read a palette entry, which cannot be dimmed by a fraction.
It is left in the settings file so a pack can move between versions and find its edits where it left
them, and the mod names it, once, as it loads if you have changed it.

`/trmt mapcolor` lists what a map mod makes of every ghost on 1.7.10. On the later editions it tells
you what the square under your feet is drawn as and what the untouched ground beside it is drawn as,
and on 1.16.5 what that ground reports once it is worn and darkened - because a map item and a
minimap are reading two different things.

## Waila and Hwyla

**Waila on 1.7.10; Hwyla on 1.12.2**, which is Waila's successor there. The integration is the same
one: same package, same four interfaces, and the mod id in lower case where it used to be
capitalised. Everything below is true of either.

If it is installed, looking at worn ground adds its gradation, how far it has come toward the next
one, whether it is pinned, when it starts growing back, how deep it has sunk in sixteenths, and its
path-light level and color. Reinforcement and spawn wards show on any block they sit on, worn or not,
so a warded brick floor says so as plainly as a worn road: the level, whether it is blast-proof, and on
ground that wears, how many times over it holds out against traffic. Those lines come from the server a
moment after the crosshair lands, and go within a couple of seconds of being taken off. Nothing about
wear is reported on a block that shows none: a trampled leaf or plant keeps a tally of the crossings
that will break it, and ground walked on short of its first gradation keeps the wear toward it, and
neither is a gradation, so a reinforced or warded leaf shows its protection and nothing more. A glow
shows only on the worn ground that gives it off; ground that heals back to pristine keeps its glow for
when it wears again, and nothing is lit until it does. There is a second provider for the Golem of Ways.

The block itself already reports honestly without either - a ghost hands back the block it is
covering, so Waila, Hwyla, The One Probe, and Jade and WTHIT on 1.16.5 and every later edition name the real block,
and Waila, Hwyla, The One Probe and Jade offer its tool, as WTHIT's harvest line does on 1.20.1 and 1.21.1. On 26.1.2,
26.2 and 26.3, Jade on NeoForge and on 26.3 Fabric, WTHIT on 26.1.2 and 26.2 Fabric, and The One Probe on 26.1.2 and
26.2 NeoForge and on 26.2 Fabric show each square's wear, naming it for the block it covers. Toggle the extra lines under
**TRMT: Reimagined** in Waila's or Hwyla's own settings.

One thing worth knowing if the lines do not appear: Hwyla has a `keybind` setting of its own that
hides every mod's extra lines until a key is held. That is Hwyla's, not this mod's.

## Tuning

Everything lives in `config/trmtgtnh.cfg`, and there is an in-game screen for it - see below.
Three dials matter most, and all read the same way: **higher means faster**.

- `general.globalSpeed` - the whole mod at once. `2.0` forms paths twice as fast *and* recovers
  them twice as fast. Moves the pace without touching the balance, which is usually what you
  want when the mod as a whole feels too eager or too sleepy.
- `general.erosionSpeed` - wearing only. Defaults are about **eight times slower than upstream**,
  so `8.0` restores upstream's pace.
- `healing.healingRate` - recovery only.

Beyond those: who wears the ground (`multipliers` - players at 0.5, mounted at 2.0, anything on
a lead at 1.5, and loose creatures by group: `fromHostileMobs`, `fromPassiveMobs`, `fromVillagers` and `fromCustom`,
the `mobs` list, each group with its own multiplier and a cap per chunk that is off until set; another mod's boss
counts as hostile whatever creature it is built on), which dimensions and
which Y range are tracked, how far wear bleeds to the sides and ahead, bone meal reach and strength,
trampling, weather, snow cover, the golem, the tampers and their grades, loot, and the sweep and
sampling budgets under `performance`.

A line of `Name:0` in `mobs` keeps that mob off the ground while it walks loose, whatever the switches say, because
a named line outranks its group; the Wayfarer's Tamper's *Stop this wearing the ground* button writes it. A settings
file written before the group switches existed is read into them so the ground wears exactly as it did. A mob on a lead still wears while `fromLeashedMobs` is on, because that
counts anything being led.

`/trmt reload` re-reads the file from disk and re-runs detection without a restart.

## Presets

At the top of the config screen, above everything else, sit **five choosers**. Each covers one
axis and each has named rungs plus *custom*:

- **Quality** - client-side only. How much of your video memory the mod may spend on detail:
  gradation count, rotations, sprite budget, how many blocks get wear textures of their own, and
  whether any do. Nothing here changes how ground behaves, so it is safe to move on somebody
  else's server.
- **Wear** - how fast ground marks.
- **Healing** - how fast it comes back.
- **Phases** - how finely the chain is cut.
- **Depth** - how deep ruts go.

They are measured against the shipped defaults rather than against each other, so applying one
twice is applying it once, and each remembers the numbers you had before so going back to
*custom* returns them rather than leaving you on the preset's figures. Moving one axis leaves the
other four exactly where you put them.

Quality moves none of the settings for the layer drawn behind a worn block - the lava and water in
Chisel's lavastone and waterstone, under [layered blocks](#slabs-stairs-and-layered-blocks) - but
the lower rungs change that layer all the same. It is laid into every worn picture made from the
block's own pixels, one for each gradation at each rotation, so *low*, which asks for twenty-four
gradations at two rotations against the default's eighty at four, gives it under a sixth as many
pictures; the liquid's own frames are kept once for each face whatever the rung, so the memory it
holds falls a little less far than that. It does not make the layer cheaper to redraw.
`client.innerLayerUploadsPerTick` caps how many pictures are redrawn each time the liquid moves,
and on a client without a modern chunk builder Chisel's shipped blocks ask for more than the
shipped ceiling at *low* as well as at the default, so a lower rung lets a larger share of the
pictures move rather than redrawing fewer of them. *Low* also lowers the ceiling on how many blocks
get wear textures of their own, and a layered block past that ceiling, or turned away by
`client.maxWearSprites` or by the room in the block atlas, wears its family's generic art, which
has no layer in it. *Potato* turns per-surface textures off, so every worn block wears that generic
art and Chisel's lava and water neither show nor move on worn ground at all. *High* and *ultra*
move only that ceiling, which changes nothing about a layer on a pack with room to spare, and on a
pack without it draws every ramp more coarsely first. To keep the ramp and change only the layer,
the settings to move are `client.animateInnerLayers`, `client.innerLayerAnimationBudgetMb` and
`client.innerLayerUploadsPerTick`.

## Faithful Mode

The first row of the presets, above the five choosers, is **Faithful Mode** (`presets.faithful`, off as the mod ships):
grass, dirt, sand, leaves and plants wear and heal as milkucha's The Roads More Travelled 0.6 has them, by that mod's own
numbers, read from its own jars and its own settings file. Under the row, a fold lists everything it overrides.

- **Stages**: grass in ten, dirt in four, sand in five. Grass and dirt never sink; sand sinks 0, 2, 2, 4 and 6 pixels
  as it goes, and under Faithful Mode is drawn in the original's own worn sand pictures.
- **Wear**: a player's step counts by `faithful.player`, a ridden step by `faithful.mounted` times that, and a step on a
  lead by `faithful.leashed`, on its own square only; other mobs do not wear. A fifth of each step goes to the square
  ahead and half to each side, and nothing fades.
- **Healing**: each stage waits its own count of days (`faithful.grassHealDays`, `dirtHealDays`, `coarseHealDays` and
  `sandHealDays`), the coarse end of a path included, a square on its own heals faster, and rain does not hurry it.
  Covered ground goes back to untouched at the next sweep, under the blocks the original counts as cover: a slab, a
  fence, a snow layer, a carpet or glowstone does, and a door, a sign, a trapdoor, a bed, a pressure plate or iron bars
  does not. Worn ground that began as grass heals into grass, which may sprout short grass as it does, and ground that
  began as plain dirt heals back to dirt; `faithful.plainDirtHealsToGrass`, off as it ships, heals that into grass too,
  and `faithful.coarseFlicker` brings back the original's older heal of about a minute at the coarse end.
- **Extras**: trampled tall grass becomes short grass; bone meal mends one stage of grass or dirt on the square aimed
  at and its four sides, gives no experience, and is refused on sand; leaves are trampled by the original's numbers,
  and plants only where they are on `faithful.vegetation.blocks`, the original's eighteen as it ships; and from 1.20.1
  a brush mends worn sand on the same five squares, one stage every second stroke, passing over a square a creature
  stands on.
- **Switching keeps what was earned**: a square is placed at the same fraction of the other run whichever way the switch
  is turned. On a server the server's switch decides, and the client wears by it.

Every figure has a setting of its own under the `faithful` heading, in folds for walking and healing and for each
surface. Forge's settings screen and Cloth Config's show that heading straight after the presets, with a folder for
each of grass, dirt, sand, leaves and plants, and the plant list with each plant's picture.

**Use your TRMT settings.** Put the original's settings file, `trmt.json`, in this mod's config folder and the presets
tab offers a row that turns Faithful Mode on with that file's figures, as one step that can be undone. Its detail says
what it changed and what could not be matched: a key with no counterpart here, among them any option of the original's
0.6 changed from its default, a plant the edition has not got, a value out of range. `/trmt reload` looks for the file again. A world made with the original is a separate matter, covered in
[`docs/CONVERTED-WORLDS.md`](docs/CONVERTED-WORLDS.md).

## The config screen

Every edition opens a settings screen of this mod's own: from the mods list, from a small button just right of the
Options screen's top row (`client.optionsButton` hides it), from a key you bind - none is bound until you do - and
with `/trmt config`. Presets come first, then the client category - the part a player on someone else's server can
actually change - then everything else, each a tab, with the surface families under one Surfaces tab, the original
mod's world conversion on a Conversion tab on the editions that convert, and a search across them all.

Numbers are sliders, drawn as wearing ground, and fields that show their range and refuse what is outside it; every
chooser opens a dropdown with a line on each choice and a picture where one helps; a color opens a picker whose
preview uses the game's own color math. Block, item, mob, fluid and dimension lists are edited with pickers that show
each entry's picture, and a name nothing in the game answers to is shown red with the reason - a warning, never a
refusal. What a server's rules hold reads *set by this server*. Each hover ends with the setting's range and default,
and Shift shows the rest of a long one. Undo and reset sit on every row.

A button on the screen opens the other one - Forge's own on 1.7.10 and 1.12.2, Cloth Config's where it is installed -
and back, and the choice is remembered (`client.settingsScreen`). Both list every category, Cloth Config's choosers
name each value in the same words as this screen, and a change on one of Forge's heading pages is kept until Done
saves it.

Two icons in its header are worth knowing about:

- **Wear table** - see below.
- **Push to server** - offers your client's copy of the server-owned settings to a live server.
  The server checks that you are an operator, on its own thread, and writes only keys that already
  exist. So on a server you administer the non-client categories are editable in game, not merely
  shown for reference; in single-player all of it is.

Two settings as personal as the client category's sit under `general` instead - `hideWearUnderBlocks` and
`flattenWearUnderBlocks`, which are yours alone and are never sent to anybody - and the config's own category comment
says so where a reader will meet it.

## The wear table

An in-game screen that draws **all twenty-two looks on your own blocks**, at your own resolution,
before you pick one - because a look is a picture and no argument about one predicts what it will
do to snow. The look picker scrolls, and its first two rows are the classic wear switches: every surface, or the one
on screen.

Alongside the pictures it draws each family's numbers: what a gradation costs, what a whole run
costs, how long it takes to come back, and a bar showing where along the run the cost sits under
that family's curve.

The editor half stages changes and publishes them in one go, so you can move sink depth, phase
count, gradation cap, look, curve and preset together and see the whole result before committing
any of it.

Typing a figure takes its axis off any preset staged there, the way editing the file moves a
chooser to custom, and choosing a preset drops figures typed on its axis. Revert drops everything
staged for the family on screen and leaves the presets.

## Commands

All but `version` require permission level 2; `version` is for any player.

```
/trmt version
/trmt status
/trmt enable | disable
/trmt purge
/trmt reload
/trmt surfaces [family]
/trmt here
/trmt golem
/trmt showcase [radius]
/trmt demonstrate [NxN|NxNxN] [book|snake|radial] [y=<height>] [max=<count>|all]
                  [realdemo[=<w>x<l>]] [nogolems] [frozen] [warded[=h|p|h+p]] [reinforced[=0-3]]
                  [quick=<n>] [quicktp=<n>] [cleararea[=n]] [samearea[=x,z]]
                  [tight|nogap] [overwrite|force] [tp]
/trmt mapcolor
/trmt wear [list | restore <backup> | undo]
/trmt clientrules [list | set <setting> <value> force|suggest | clear <setting> | clearall | copy [force|suggest]]
```

- **`version`** - this jar's build, the newest build for it as the server last found, and each required mod's
  version against what it needs. Any player may run it; every other `/trmt` command stays an operator's.
- **`status`** - enabled, healing, the three speed dials, physical decay mode, how much is
  stored, how many clients are subscribed, and which families are on.
- **`disable`** - stops accumulation and clears every client's overlay without touching a block.
  The data is kept, so `enable` brings it all back exactly as it was. **`purge`** is the one that
  actually discards anything.
- **`here`** - the wear record for the block you are standing on: what it detected as, the
  appearance, the gradation, wear against its threshold, and how many in-game days since it was
  last trodden. The quickest way to check the mod is doing anything.
- **`golem`** - why the golem in front of you is not eating what you have thrown at it: whether
  feeding is switched on at all, whether that golem has orders and a tamper, whether anything in
  its round still wants reinforcing, and what it has in its mouth. Then the item in your hand -
  what it actually is, whether any fluid registry knows it, what each entry of
  `reinforce.materials` resolves to, and the exact line to add when nothing there names it. A
  golem that is refusing and a golem that is working look almost the same from outside, and every
  one of the conditions it refuses on is silent; this is the one that says which.
- **`showcase [radius]`** - stripes every step of the chain across the ground around you, so the
  whole run can be seen side by side without walking a route two hundred times. Nothing is
  special-cased: it writes ordinary wear entries through the path traffic uses, heals away on the
  usual schedule, and `purge` clears it.
- **`demonstrate`** - builds an exhibit in the sky above you instead: one platform per *detected*
  surface, each stepping from untouched ground to fully worn, which is what you want when
  checking a change against every block at once rather than the handful that happen to be
  underfoot. The first square of each platform is left pristine deliberately, because the chain's
  own first step is already visible wear and there would otherwise be nothing to judge it
  against. `frozen` pins every square so it will not move; `warded` and `reinforced` stamp those
  states on for checking them; `tp` puts you up there.
- **`demonstrate ... realdemo`** - adds the two things a grid of platforms cannot show. Behind
  the exhibit, three stretches of road running turf through to stone with a rut that wanders and
  deepens, because whether a road reads as a road only shows over a distance. In front of it, one
  fenced pen per golem upgrade, each with worn ground in four materials, a chest of tools, a chest
  of material, and a golem stood up in it carrying a Wayfarer - so the whole crew can be watched
  working side by side, and the only difference between two pens is the part fitted. Re-running it
  kills the old golems and sweeps up what the old chests dropped rather than standing a second crew
  beside the first. `nogolems` leaves the pens out.
- **`mapcolor`** (`mapcolor` also works) - lists the ghost blocks and what a map mod makes of
  each, which is how the "worn sand draws as flat grey on the minimap" class of bug gets caught.
- **`wear`** - this world's [wear backups](#wear-backups): `list` shows them newest first,
  `restore <backup>` fills the chunks whose wear is missing from one, and `undo` takes the last
  restore back.
- **`clientrules`** - the settings this server sets for its players: `list` shows them, `set` adds or changes one,
  `clear` takes one away and `clearall` all of them, and `copy` makes your own current settings the list, each
  suggested unless you say `copy force`. Every change is written to the server's settings file and sent to everyone
  online. See [Setting your players' settings](#setting-your-players-settings).

## Pinning a position

Any position can be **frozen**: pinned against wear and healing alike, and against bone meal.
It is a single bit on the record, so it costs nothing and survives a save. A tamper's
sneak + right-click is the usual way to set one, `/trmt demonstrate ... frozen` sets them
wholesale, and the tooltip reports it.

## Servers

**Install it on both sides.** This mod's own network check accepts any remote version, but Forge's
check is the one that decides, and the two halves are not symmetrical:

- **Server has it, client does not** - every player on such a server needs the jar. A server
  running this has registered its blocks and items; on Forge the client is refused at the registry
  handshake and never reaches the world. See [Install](#install).
- **Client has it, server does not** - fine. Nothing wears, ever, because wear only accumulates
  server-side, and nothing is sent, so the client simply never sees anything happen.

Three things an operator should know:

- **`general.physicalDecay` ships as `real`.** In that mode the server owns the collision and
  subscribes every client whether it asked or not, because a hollow you can fall into and cannot
  see is worse than one you did not want to look at. Set it to `visual` and the per-player toggle
  becomes free again, at the cost of standing slightly above the deepest ruts.
- **The server pushes its own geometry and pricing to each client for the session** - stage
  counts, sink depths, thresholds, heal days, cost curves. It is applied in memory and dropped on
  disconnect, never written to the client's config, so a player's own settings survive a visit
  intact.
- **A visit is kept in step rather than settled once.** A player's subscription is reconciled
  against the rules for as long as they stay connected, so a setting changed mid-session reaches
  them; what is sent follows the chunks that player is actually watching rather than a radius
  guessed at the join; ground the server writes a real block over is repainted instead of keeping
  whatever the client last drew; and where the two machines classify a modded block differently,
  the server's own surface table is sent and used for the visit. All of it is dropped on
  disconnect.

### Setting your players' settings

A server can set any of its players' own settings: the looks, the glow, the turns, classic wear, the atlas and every
other setting a player would otherwise choose for themselves. They are listed in the server's settings file under
`clientrules.rules`, one a line, each a setting's place in the file, a value, and how strongly it is held:

```
clientrules {
    S:rules <
        client.glowingWear = false force
        client.wearTurns = turn suggest
        families.sand.classicWear = true suggest
     >
}
```

- **`force`** holds the setting at the server's value while a player is connected. Their settings menu shows it
  locked at that value, marked set by this server.
- **`suggest`** applies it when they join and leaves it theirs to change, on this mod's screen or the other one,
  back to their own value or to any other. A change lasts for that visit.
- **Anything not listed stays each player's own.** A player is told in one line at join how many of their settings
  the server sets.
- **What can be listed**: every setting under `client` but `settleOnWornGround`, which the server's own rules carry
  already; `presets.quality`; and each family's `wearPattern`, `classicWear` and `wearStrength`, as
  `families.<name>.<setting>`. A listed `presets.quality` decides the settings it moves, over any of them listed
  beside it. Server settings cannot be listed: they are the server's already. A line naming anything else, or giving
  a value the setting would not take, is refused in the log and not sent.
- **Nothing is written to a player's own file.** Leaving, or the server taking a setting off its list, gives them
  their own value back. A setting that rebuilds the wear pictures is applied with one rebuild at join, and given back
  with one only where it changes.
- **`/trmt clientrules`** changes the list live, for operators: `list`, `set <setting> <value> force|suggest`,
  `clear <setting>`, `clearall`, and `copy`, which asks your own game for its current settings and makes them the
  list, `copy force` to force them. Each change is written to the file and sent to everyone online.
- A player a proxy such as Velocity or BungeeCord moves to another server joins that server afresh: its worn ground
  and its list are sent, and the last server's list is let go.
- A player on a release from before servers could set players' settings keeps their own settings, and a
  single-player or LAN host's own game is never held to its list: the list is what its guests are sent.

`general.enabled` is a master switch that stops accumulation and clears every client's overlay
while leaving the stored data alone. `general.familyEditorOperatorsOnly` defaults **on**,
because editing which blocks wear, and which creatures wear it, writes the server's config file and
reloads it.

## Wear backups

Wear lives inside each chunk's own save data, so a damaged chunk record, a world opened once without
the mod, or a bad update could lose it with nothing to come back from. So the mod keeps copies of its
own, under the world's `trmtgtnh` folder:

- **The mirror.** Every time a chunk saves, its wear is also written to a small file in
  `trmtgtnh/wear`, laid out as the region files are. It is always the newest copy, and covers chunks
  that are not loaded.
- **Backups.** The mirror and the rest of this mod's world data, the heal clock among it, are kept as
  a dated backup in `trmtgtnh/backups`: five minutes after the server or world starts when the newest
  is older than `general.wearBackupHours`, then every `general.wearBackupHours` of play (6), before
  the first load of a world by a different version of this mod, and before a command clears wear in
  bulk: `purge`, `showcase`, `demonstrate` over standing ground, and a `reload` that changes which
  blocks wear. `general.wearBackupsKept` (5) and `general.wearBackupDiskMb` (256) bound them; past
  either the oldest go, never the newest, never the one taken before a mod update, and not the one an
  undo stands on until another restore replaces it or seven days of play have passed.
- **An older world.** A world from a release before wear backups has its mirror built from its region
  files in the background, and a second pre-update backup, with its wear, follows.

**When wear goes missing.** A chunk that loads with its wear missing or damaged, where the mirror
holds the wear of that same save, is put back quietly - up to 16 chunks a session, with one line in
the log. A bigger loss - more chunks than that, wear whose only copy is older than the chunk's last
save (the world was played without the mod), a world last opened by a newer version, or the world's
wear or this mod's world data gone as a whole - is handled by who is playing:

- **In single player** a screen says how many chunks lost their wear and when the newest backup was
  taken, with **Restore**, **Ignore** and **Don't ask again for this world**. **Restore a backup**,
  in the settings screen, lists every backup newest first, with its date, how many chunks it holds
  and what restoring it would change.
- **On a dedicated server** the missing wear is put back by itself as its chunks load and logged,
  and operators are told in chat as they join. `/trmt wear list` shows the backups, `/trmt wear restore <backup>` puts
  another back, and `/trmt wear undo` takes the last restore back.

This mod's own world records, the heal clock and the spawn grants, are put back from the newest
backup as the world opens if they are missing, and the player, or a server's operators, are told.

A restore fills only chunks whose wear is missing or damaged, never overwrites newer wear, and heals
what it puts back by the time since the backup. A backup is taken just before it, which is what
**Undo restore** puts back. `general.wearBackups` turns all of
it off; nothing already written is touched.

## Update notice

**A server asks whether a newer release that changes its own jar is out, and tells whoever can update
this copy** - a short block in their chat: the new version and the one this world is running, then a
line each for a critical fix, what the release does, where to get it, and the Discord, and last, links
to quiet it.

- **What is read.** One small file, `latest.properties`, from this repository, holding a line per
  edition - 1.7.10, 1.12.2, 1.16.5 Forge, 1.16.5 Fabric, 1.20.1 Forge, 1.20.1 Fabric, 1.21.1 NeoForge, 1.21.1 Forge,
  1.21.1 Fabric, 26.1.2 NeoForge, 26.1.2 Forge, 26.1.2 Fabric, 26.2 NeoForge, 26.2 Forge, 26.2 Fabric, 26.3 NeoForge,
  26.3 Forge, 26.3 Fabric - of which each jar acts on only its own. Its
  address is `https://raw.githubusercontent.com/Xeptix/TRMTR/master/latest.properties`. A jar reads the whole file, and
  when that address does not answer it reads the same file attached to the newest release on GitHub. The file keeps
  every line an older jar reads in the part of it that jar reads, so every jar released so far still hears of updates.
- **Only releases that change your jar.** Every edition takes the new number with every release, so the
  file also says, for each jar, the newest release that changed it. You are told only when one of those
  is newer than yours, and pointed at the newest release, which carries it; a release that changes
  nothing in your jar is one line in the server's log. `general.updateNoticeReleases` set to `all` tells
  you of every release instead. Jars from before the version file named, for each jar, the release that
  changed it read only the newest number, and hear of every release.
- **Critical fixes.** A release can mark itself critical for a jar, with a reason - a crash, world data,
  or a broken feature - and anyone still running a version before it is told so, in red, until they
  move past it. A release can also give one short sentence of what it does. Every word shown is this
  mod's own: the file supplies version numbers, one of the three reasons, and a sentence held to fifty
  characters of plain text with no address in it.
- **Required mods.** The file gives UniMixins on 1.7.10, MixinBooter on 1.12.2 and Fabric API on every Fabric edition
  a minimum and a recommended version; the Forge and NeoForge editions from 1.16.5 on require none. Whoever can update
  the game is told when theirs is older, on a beta edition as on a release, which version to get, and where to ask for
  help. The minimums are the oldest run in game with this release - UniMixins 0.1.11, MixinBooter 8.0, and Fabric API
  0.30.0 on 1.16.5, 0.86.0 on 1.20.1, 0.102.0 on 1.21.1, 0.145.4 on 26.1.2, 0.152.1 on 26.2 and 0.160.5 on 26.3 - and
  the recommended versions are those the mod is built against. This is the softer line above the loaders' own floors,
  and it can move without a new release of this mod.
- **What is sent.** Nothing but the request itself, which GitHub sees as it would any page: no player
  names, no world, no settings, no identifier of any kind. The answer is kept in memory and noted in
  the game's log.
- **When.** The first time a server starts in a game - a dedicated server as it starts, single player
  as the first world of the session opens - and then every eight hours while it keeps running, when
  everyone online who can update is told again. Somebody it would tell who joins in between is told
  then. A client joining somebody else's server never asks. An answer that takes more than five
  seconds, or does not read as a version, is let go quietly, and not asked for again for eight hours.
- **Who is told.** Whoever can act on it: you in single player, with cheats or without; the host of a
  LAN game, and not the guests, who cannot update the host's copy; a dedicated server's operators.
- **Quieting it.** The notice's last line has two links: silence this one update, or turn update
  notices off. Each asks you to confirm in the chat first, acts for you alone, and is remembered by the
  server in `config/trmtgtnh-notices.properties`. `/trmtnotice on` turns them back on; any player may
  run it, since it changes nobody else's notice.
- **`/trmt version`**, for any player: this jar's build, the newest build for it as the server last found, and each
  required mod's version against what it needs.
- **`general.updateNotice`** - `operators`, the default, as above; `everyone` to tell every player,
  privately; or `off` to tell nobody, and then the mod never asks at all - and says so, in one line of
  the log, as the server starts.

A development build never asks.

## Reporting a problem

**Every crash report carries a line under this mod's name**, and the first error this mod logs in a
session is followed by the same: if the crash or the error names TRMT or `com.trmtgtnh`, report it at
[the issues page](https://github.com/Xeptix/TRMTR/issues), in the
[Discord](https://discord.gg/RE85HRwYZZ)'s #mc-bug-reports or #mc-help, or as a reply on the mod's
release post there. Attach the crash report or `latest.log`, and say which edition you run.

## Performance

Four things about the shape of it, without inventing benchmarks:

- **Healing costs nothing while a chunk is away.** Every record stores the absolute world time it
  was last walked on, so an unloaded chunk catches up in a single pass on load rather than being
  ticked.
- **The loaded-chunk sweep is bounded regardless of world size** - sixty-four chunks examined
  every two hundred ticks, round-robin - so the cost does not grow with how much world is loaded.
- **Storage is bounded and small.** A sparse per-chunk record holds only the positions that have
  been stepped on, serialised as one byte array at eighteen bytes an entry rather than as an NBT
  compound, hard-capped at 3,072 entries a chunk. The worst case for a completely saturated chunk
  is about 55 KB, and there is no world-level file to grow without bound.
- **Client cost is capped independently of render distance.** Overlays beyond twelve chunks are
  not painted at all, and overlay writes are drained against a 512-position-per-tick budget, so
  flying into a well-travelled area cannot spike a frame.

Movement is sampled every two ticks per entity, and wear is counted per block *entered* rather
than per tick, so standing still costs nothing. Everything above is adjustable under
`performance`, and none of it changes how ground behaves - only how much of it is watched at once.

## Optional integrations

Every one of these is behind a mod-loaded check, and with none of them installed the entire mod
still works: every family, wear, healing, generated textures, items, the golem, the books, the
wear table and the config screen.

| Mod | What it adds |
|---|---|
| **[Waila](https://www.curseforge.com/minecraft/mc-mods/waila)** (1.7.10) / **[Hwyla](https://github.com/TehNut-Mods/HWYLA)** (1.12.2) / **[Jade](https://github.com/Snownee/Jade)** or **[WTHIT](https://github.com/badasintended/wthit)** (1.16.5, 1.20.1, 1.21.1; Jade on 26.1.2, 26.2 and 26.3 NeoForge and 26.3 Fabric, WTHIT on 26.1.2 and 26.2 Fabric) | the wear readout on the tooltip, and a golem provider; on 1.16.5 and every later edition a worn square is named for the block it covers, with that block's mod, as Waila names it on 1.7.10 |
| **[The One Probe](https://github.com/McJtyMods/TheOneProbe)** (1.12.2, 1.16.5 Forge, 1.20.1 Forge, 1.21.1 NeoForge, 26.1.2 and 26.2 NeoForge, 26.2 Fabric) | the same readout in its panel, for worn ground, reinforced and warded blocks, path light and the golem; `client.probeLines` turns it off, and the overlay's hide key hides it too |
| **[JourneyMap](https://www.curseforge.com/minecraft/mc-mods/journeymap)** | per-position map coloring and the desire-path highlight, in every edition (on 26.1.2 and 26.2, its NeoForge and Fabric jars) |
| **[Xaero's Minimap](https://www.curseforge.com/minecraft/mc-mods/xaeros-minimap)** | the map told when a square changes, in every edition (on 26.1.2 and 26.2, its NeoForge and Fabric jars); worn ground drawn darker as it wears through its tint on 1.7.10, through its map color on the later editions |
| **[Angelica](https://github.com/GTNewHorizons/Angelica)** (1.7.10), **OptiFine** (1.12.2, 1.16.5 Forge, 1.20.1 Forge), **[Oculus](https://github.com/Asek3/Oculus)** (1.16.5 Forge, 1.20.1 Forge), **[Iris](https://github.com/IrisShaders/Iris)**, **[Canvas](https://github.com/vram-guild/canvas)** or **[OptiFabric](https://github.com/Chocohead/OptiFabric)** (1.16.5 Fabric), **Iris** or **OptiFabric** (1.20.1 Fabric), **Iris** with Sodium (1.21.1 NeoForge and Fabric) | worn ground inherits the covered block's shader material |
| **[Chisel](https://github.com/Chisel-Team/Chisel)** | the liquid layer painted into worn textures and drawn through the carving's gaps (1.7.10, 1.12.2), and the layered-block shell lift (1.7.10) |
| **[Rechiseled](https://github.com/SuperMartijn642/Rechiseled)**, **[Chisel Reborn](https://www.curseforge.com/minecraft/mc-mods/chisel-reborn)** and **[Chipped](https://github.com/terrarium-earth/Chipped)** (1.20.1, 1.21.1; Chisel Reborn and Chipped have no 1.21.1 Forge build) | their blocks wear with the ground they are made of, and appear in the Wear Table |
| **[GregTech](https://github.com/GTNewHorizons/GT5-Unofficial)** (1.7.10) / **[GregTech CE](https://github.com/GregTechCEu/GregTech)** (1.12.2) / **[GregTech CEu Modern](https://github.com/GregTechCEu/GregTech-Modern)** (1.20.1 Forge, 1.21.1 NeoForge) | pack-tuned recipes, the compressed-block golem build, a Netherite Wayfarer where the pack has netherite, tiered material costs |
| **[Amazing Trophies](https://github.com/GTNewHorizons/Amazing-Trophies)** | seven trophy definitions written into its own config folder |
| **[BetterQuesting](https://github.com/Funwayguy/BetterQuesting)** | a chapter of up to seventeen quests, written additively into `DefaultQuests`, or merged into `DefaultQuests.json` on 1.12.2 |
| **[FTB Quests](https://github.com/FTBTeam/FTB-Quests)** (1.20.1; 1.21.1 NeoForge and Fabric) | the same chapter, written as FTB Quests' own chapter file as the server starts; its rewards paid in vanilla stand-ins where the pack has not got GT New Horizons' loot bags or HarvestCraft's food |
| **[Et Futurum Requiem](https://github.com/Roadhog360/Et-Futurum-Requiem)** | two registry names in default block lists, and nothing more |
| **[Mod Menu](https://github.com/TerraformersMC/ModMenu)** (1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3, Fabric) | a Config button in the mod list; the settings screen is also reached from the Options screen, a key and `/trmt config` |
| **[Cloth Config](https://github.com/shedaniel/cloth-config)** (1.16.5, 1.20.1, 1.21.1; 26.1.2, 26.2 and 26.3 NeoForge; 26.3 Fabric) | Cloth's own settings screen, one button away from this mod's and back, listing every category, each chooser's values named as this mod's screen names them |
| **Distant Horizons** 3.3.3, and 3.3.4 on 26.3 (1.12.2 Forge, 1.16.5 and 1.20.1 Forge and Fabric, 1.21.1, 26.1.2, 26.2 and 26.3 NeoForge and Fabric); Distant Horizons Retro 1.5.0 or GT New Horizons' own upstream-preview8 build (1.7.10) | worn ground drawn on the far terrain in the per-square color this mod works out for map mods (JourneyMap is not needed), fading toward what the ground wears into and darkening as it wears, off with the overlay; Distant Horizons is handed the block each worn square covers, so its saves hold nothing of this mod's. GT New Horizons' alpha20 build gives another mod no way to color a block, so there far terrain keeps its own colors |
| **Voxy** (26.1.2, 26.2 and 26.3 Fabric) | handed the block each worn square covers, so its saved far terrain holds nothing of this mod's and still reads with the mod removed |
| **ScalableLux** (26.1.2, 26.2 and 26.3, Fabric and NeoForge) | its light engines ask each worn square at its place, so sunk worn ground and worn stairs are as bright as the air above them |
| **Presence Footsteps** (1.16.5 to 26.3, Fabric and its Forge and NeoForge ports) | worn ground heard as the ground it is, never gravel |
| **Serene Seasons** (1.7.10, 1.12.2, 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3) | worn snow and ice mended by snow only while it really snows, which a tropical biome's dry season is not; the healing pace does not change with the season |
| **Dynamic Surroundings** (1.21.1 NeoForge and Fabric) | its footprints laid on worn squares, worn stone included, at any particle setting above Minimal |
| **Countered's Terrain Slabs** (1.20.1 Forge and Fabric; 1.21.1, 26.1.2, 26.2 and 26.3 NeoForge and Fabric) | its slab hillsides wear at half depth, and plants on them come down with the slab; Countered's Smooth Steps eases the camera out of a rut with no change here |
| **BetterGrassify**, **LambdaBetterGrass** and the **Fast Better Grass** pack (1.16.5 to 26.3, as each exists) | a worn lawn wall drawn as earth under the grass fringe, never grey |
| **Oh The Biomes We've Gone**, **Regions Unexplored**, **Nature's Spirit**, **Terrestria**, **Grass Overhaul** and **TerraFirmaCraft** (1.20.1 to 26.3, as each exists; TerraFirmaCraft on 1.20.1 Forge and 1.21.1 NeoForge) | their soils, muds, sods, ash and rock named in shipped data files; Grass Overhaul's podzol sods wear as dirt and its nylium sods not at all, and TerraFirmaCraft's worn grass keeps its green |

`integration.gtnhEnhanced` flips on when GregTech is present and switches the mod to pack-tuned
recipes; without it, plain recipes, a golem built from vanilla blocks, a Wayfarer that no longer
prefers netherite and no quest chapter. It is not a switch for every companion mod: trophies answer
to `integration.trophies` and the achievements, and the finds in generated chests, which need nothing
a GregTech pack ships, answer to the `loot` settings, so both carry on with it off. The map coloring
and the tooltip readouts are not reached by it either, because they change no gameplay. Both
`integration.gtnhEnhanced` and `integration.trophies` take their default from what is installed the
first time the config file is written and keep it, so a mod added to a pack that has already run
leaves its switch off until it is turned on.

Two other mods that wear the ground are named once, never switched off. With The Roads More Travelled installed too
(1.20.1, 1.21.1 and 26.1.2), the first operator or host to join is told that its worn blocks are left to it; this mod
never takes one of that mod's blocks into a family either way. With Worn Path installed too (1.21.1, 26.1.2 and 26.2),
they are told that both mods wear grass, and that `families.grass.enabled` set to false leaves grass to Worn Path.

## For mod and pack authors

**trmtr-api 1.1.0** lets another mod, a resource pack or a data pack tell this one about its own blocks, in every
edition.

- **Data files**, format 1, no code: a block's family (or none), how hard it wears, what mends it, whether it is cover
  that breaks or holds and what it wears through to; what its wear looks like, from a look's id and strength to up to
  sixteen hand-drawn stages; the shape it wears in and how far it sinks; and how hard a mob wears the ground. A family
  entry's `resistanceOf` names the family whose resistance setting its blocks follow, and from 1.16.5 a block's states
  may each take a look or family of their own, up to 256 among them. They are read from mod jars, resource packs (looks
  only) and `config/trmtr/` in every edition, and from data packs from 1.16.5; again on `/trmt reload`, and from 1.16.5
  on `/reload`. A pack's files and a mod's own describe the blocks the same way, so a pack maker can correct a mod
  without waiting for it.
- **Wear looks of a pack's own**, `trmtr/patterns/`: a look with its own id, made from a few numbers (how coarse its
  noise is, how soft its edge, where on the face it starts and which way it spreads, how fast it grows and how far it
  reaches) or from a mask picture, and drawn with the worn pixels of any built-in look. A looks file gives a block the
  pattern beside the built-in look an older release draws instead, or the pattern's own file names its blocks; a
  player's own looks file still wins for a block it names. A server sends every pattern it defines to each visitor as
  they join.
- **Where wear spreads**, `trmtr/spreads/`: for a mob or the player, the squares around it a step or a ridden step
  wears, and how far a blast it sets off scours the ground, how fast that fades and whether it is ragged. A server
  whose own spread settings were changed from their defaults keeps them over any file.
- **The Java API**, `com.trmtgtnh:trmtr-api:1.1.0`: one compile-only jar, the same for every edition and loader, never
  shaded. Listeners before and after wear, rules for ground and for wearers, questions about any square, actions on one,
  and a hook for drawing a mod's own worn blocks, lit flat, under Canvas and Embeddium too. A question about a square answers on a
  client as on a server: how far it has worn toward its next step, when it next recovers and was last walked on, the
  reinforcement, ward and path light any block carries, worn or not, and whether a worn square is drawn there. A hook
  that throws is switched off and its mod named in the log. It is also on Modrinth as one version for each of Fabric,
  Forge and NeoForge, as `maven.modrinth:trmtr-api:1.1.0`. Players do not need it: this mod already includes it, and an
  older trmtr-api jar left in the mods folder stops the game at start, naming the file to delete.
- **Its own versioning.** The API is numbered apart from the mod, keeps format 1 and its 1.0 surface under a written
  deprecation policy, and is MIT-licensed, where the mod is CC BY-NC 4.0. An example mod and an example pack for every
  edition show every part of it.

The documents, the example and the Maven repository are at
[Xeptix/TRMTR-API](https://github.com/Xeptix/TRMTR-API).

## How this differs from The Roads More Travelled

Beyond being a port:

- **Nothing is written into the world.** Upstream replaces blocks: `grass_block` becomes
  `eroded_grass_block` s0..s4, then `eroded_dirt`, then `eroded_coarse_dirt`. Here the block in
  the world stays exactly the grass it always was, and the chain lives entirely in data. That is
  what makes the mod removable, per-player switchable, server-switchable, and invisible in a
  world opened without it.
- **Persistence is per-chunk NBT**, not one world-level file. A world played for hundreds of
  hours would grow a single global file without bound and pay for it on every save.
- **Healing runs while chunks are unloaded**, from the world clock, applied in one pass on load - 
  and pauses while nobody is connected.
- **Surfaces are detected, not listed.** Sixteen families - grass, dirt, sand, gravel, stone,
  cobblestone, snow, ice, netherrack, end stone, flesh, taint, sculk and cloud, plus leaves and vegetation as
  trampling targets - against upstream's vanilla grass, dirt and sand. Modded variants are found by what they are.
- **Wear textures are generated per block** from that block's own pixels, in twenty-two looks, at a
  resolution and detail level the player chooses - rather than shipped as finished art drawn on
  vanilla textures.
- **Eighty gradations** from untouched to a rut half a block deep, against upstream's handful of
  block replacements. Defaults are about eight times slower, for a pack played over months.
- **The price of a gradation changes along the run**, per family, on a normalised curve - turf
  tears at a touch, snow packs, ice glazes, dressed stone stays flat.
- **Each family owns its recovery time outright**, from snow at six in-game days to end stone at
  four hundred.
- **Rain speeds recovery**, and a family can optionally be set to mend only in the wet.
- **Snow lying on ground takes the traffic** before the ground beneath begins to mark.
- **Rotation is derived from coordinates** rather than spending four blockstate variants on it.
- **Sinking is derived identically on both sides from the wear stage**, because the server's block
  is still full height. Upstream gets the geometry for free by replacing the block.
- **Surfaces can wear through into other surfaces** - stone shows cobble, then gravel, then earth,
  behind `general.wearThroughToOtherSurfaces`, which ships off; turf's own bald patch ships on.
- **Slabs and stairs wear in their own shapes.**
- **Resistant blocks** - a grass path takes eight times the traffic rather than being immune.
- **Bone meal repair is a blotchy random patch**, not one square at a time, and it costs a block
  of each kind of ground it mends.
- **Per-position pinning, reinforcement, spawn warding and path light**, all stored on the same
  compact record.
- **A whole tool family** - graded hand tampers, a chunk tamper, three enchantments and the
  Wayfarer's Tamper - for shaping ground deliberately. Upstream has no equivalent.
- **The Golem of Ways**, which holds a stretch of road at a level you set while you are elsewhere.
- **Presets, an in-game wear table and a config screen** that draws every look on your own blocks
  before you choose.
- **`/trmt demonstrate`** builds a complete exhibit of every detected surface, every look and
  every golem upgrade in the sky, for judging a change at a glance.
- **Bytecode injection is limited to nineteen mixins on 1.7.10 and eighteen on 1.12.2.** On 1.7.10
  three of them run on a server: the collision hook and the one beside it, both live only under
  `physicalDecay = real` - the first gives worn ground its hollow, the second stops the game deciding
  that something lying in that hollow is buried in the floor and flinging it out - and a hook on a
  librarian's new trades, which keeps an unlock the pack has switched off from being offered for
  sale. The other sixteen are client-side - grass tinting, its side overlay and OptiFine's own grass
  side, sprite generation in the one window where every block's pixels exist, sprite filtering, letting
  a generated sprite declare itself animated, stair metadata, settling on worn ground and aiming at and
  outlining what has settled where it is drawn, lighting a sunk top by its height, shader-material
  inheritance, hearing the blocks a server writes over painted ground, a Chisel shell lift added only
  when Chisel is present, and two on the atlas's stitcher, which time it and spare its search the parts
  of the atlas it already knows are full. On 1.12.2 there are eighteen, two of which run on a server:
  the librarian hook and the one that keeps those unlocks out of vanilla's chest books; and client-side
  the arrival of blocks a server writes over painted ground and the order its clears are kept in,
  settling on worn ground, the snow faces it leaves open, and aiming at and outlining what has settled
  where it is drawn, the corner a stair turns beside a worn one, two seats a ghost claims its shader
  material from - one for an Iris-family loader and one for OptiFine, each applied only where that
  loader is installed - the light a worn square takes from its neighbours, read by the mesher and by the
  world, and the shade a whole worn square gives the corners beside it, in Forge's light pipeline and in
  vanilla's, which also lights a sunk top by its height; the count of what goes to the atlas's stitcher
  and the order the atlas loads its textures in; and the same two on the stitcher. Six of 1.7.10's
  nineteen hook `RenderBlocks`, which 1.8 deleted, and in the later editions a baked model, a block
  override or a Forge event does each of those jobs instead. Every server-side hook upstream mixes in
  for has a Forge event in the Forge editions, and a mixin of its own on Fabric.
- **Brush-based sand recovery is part of [Faithful Mode](#faithful-mode)** from 1.20.1, where the game has a brush, and
  not otherwise. Faithful Mode is how to have the original's own numbers. The
  **Draught of Lightness** is here with the original's own ingredients, mixed at a bench rather
  than brewed in a stand for the reasons under [Draughts](#draughts), and a
  **Draught of the Heavy Foot** is added as its opposite.
- **`DIRT_PATH` and `COARSE_DIRT`** are named for Et Futurum Requiem's equivalents in the default
  block lists - two registry names that are skipped when nothing provides them, not a dependency.

## Upgrading

Dropping a newer jar in over an older one is safe, and the first load of a world by a different
version takes a [wear backup](#wear-backups) before anything touches its wear.

If a release ever retires a block or an item that an older save still names, **1.7.10** lets that
name go as the game starts rather than refusing the world, says which one in the log, and blocks the
id so that nothing registered later can take it and turn an old stack into something else. On
**1.12.2** the question cannot arise: there are no numeric block ids, so there is no id table and
nothing to retire.

Config files carry forward in both. A key that has been renamed is read under its old name and its
figure kept rather than reset, and a retired wear-look id lands on the rub rather than being refused.
The settings file is deliberately the same file every edition reads, so a pack moving between
Minecraft versions keeps its edits, including the few that only one version can act on; the mod names
those in the log.

A world carried up a Minecraft version keeps its wear: from 1.16.5 to 1.20.1, from 1.20.1 to 1.21.1, from 1.21.1 to
26.1.2, from 26.1.2 to 26.2 and from 26.2 to 26.3, and from 1.20.1 on a Golem of Ways also keeps what it carries and
the upgrade fitted to it. A world from before 1.18 keeps its golems when opened in 1.20.1 or 1.21.1, and a golem's
tools from 1.12.2 keep their wear in 1.16.5 and later, read through the game's own upgrade of a stored item, and so do
a golem's block targets and a chunk tamper's. See [Install](#install).

A world made with The Roads More Travelled converts as it loads, on the editions that have the original's games:
[`docs/CONVERTED-WORLDS.md`](docs/CONVERTED-WORLDS.md).

Two things in a settings file from an earlier release are worth knowing. A family's look still at the default that file
was written with reads as Default, which draws that family's new look; classic wear brings the old ones back, as
under [Wear textures](#wear-textures-built-from-each-blocks-own-pixels). And mycelium and soul sand stay in
`surfaces.exclude` until you take them out, as under [Which blocks erode](#which-blocks-erode).

A client and a server of different releases still meet: the rules a server sends carry a version, and whichever side
is older is told so in one line in the chat. **On 1.16.5 Forge, update every client with the server**: a 1.16.5 Forge
server of this release registers two more blocks, and Forge turns away a client without them, saying only that the
connection failed. A client of this release still joins an older server there.

## Removing the mod

Delete the jar and every block is the block it always was. There are no eroded blocks in the save
to go missing, and the wear tag inside each chunk becomes an unrecognised key that Forge ignores.
The world's `trmtgtnh` folder, which holds the [wear backups](#wear-backups), is read by nothing else
and can be deleted with it, and so can the game folder's `trmtr-cache` folder, which holds only the
[worn pictures already made](#wear-textures-built-from-each-blocks-own-pixels).

**Five settings are the exception**, and each says so in its own help text:

| Setting | Ships | What it destroys |
|---|---|---|
| `trampling.vegetation` | off | plants crossed often enough |
| `trampling.leaves` | off | leaf blocks walked on often enough |
| `trampling.groundCover` | **on** | plants standing on a square that drops |
| `trampling.groundWearsAway` | **on** | a block worn the whole way through |
| `weather.snowCovers` | **on** | snow layers trodden through |

Those edit the world, so what they did stays done. The three that ship on do so on the reasoning
that they only ever fire where a route has visibly formed - but if you want the guarantee above to
be unconditional, those are the lines to turn off.

Two more change real blocks. **Faithful Mode** tramples plants and leaves by the original's own
switches, `faithful.vegetation.wears` and `faithful.leaves.wears`, both on, in place of the two
`trampling` lines while it is on. **Converting a world made with The Roads More Travelled** replaces
each of its worn blocks with the grass, dirt, coarse dirt or sand it was worn from, for good; that
world's wear is this mod's data from then on.

One caveat: the ghost blocks are registered, so their names end up in `level.dat`'s Forge id map.
Deleting the jar makes Forge show its *"found ID mismatches / missing blocks"* screen once. Continue
past it and your world is completely intact - no holes, no missing terrain - because none of those
blocks was ever placed in the world. It is a scary-looking screen in front of a harmless situation.

There are sixty-six such names on 1.7.10 and **one** on 1.12.2, for the reason under
[What you actually see](#what-you-actually-see).

Far terrain is left whole too. **Distant Horizons** and **Voxy** save the blocks they draw far away, and both are
handed the block each worn square covers, never one of this mod's, so with the jar gone their saved terrain has no
hole where a path ran. Far terrain either saved under an earlier release keeps what it holds until it is built again.

## Building

```bash
./gradlew build
```

from `versions/1.7.10`, `versions/1.12.2`, `versions/1.16.5`, `versions/1.20.1`, `versions/1.21.1`, `versions/26.1.2`,
`versions/26.2` or `versions/26.3`. Each edition is its own Gradle build;
there is no root build, because they cannot share one - see
[`docs/BUILDING.md`](docs/BUILDING.md), which also covers what each needs.

**1.7.10** needs JDK 25 (the GTNH Gradle plugin requires it) and network access to
`https://nexus.gtnewhorizons.com/repository/public/`. **1.12.2** builds on RetroFuturaGradle with
Gradle 9.7.0, Forge 14.23.5.2847 and MixinBooter 11.13, and needs neither. Both compile to Java 8
bytecode. **1.16.5** is three Gradle modules under Architectury Loom - `common`, `forge`, `fabric` - 
and one `./gradlew build` produces both jars; it compiles to Java 8 bytecode as well, and needs
network access for Cloth Config and the loaders' own repositories. **1.20.1** is laid out the same way, on
Architectury Loom 1.17 and Gradle 9.7.0, and compiles to Java 17 bytecode, as Minecraft 1.20.1 requires. **1.21.1**
is four modules on the same Loom and Gradle - `common`, `neoforge`, `forge`, `fabric` - and one `./gradlew build`
produces all three jars; it compiles to Java 21 bytecode, as Minecraft 1.21.1 requires, and needs NeoForge's own
repository as well. **26.1.2**, **26.2** and **26.3** are each a build of their own on Architectury Loom 1.17 - its
no-remap plugin, since those versions are unobfuscated - with the Architectury plugin 3.5 and Gradle 9.7.0; one
`./gradlew build` in each produces its NeoForge, Forge and Fabric jars, and each compiles to Java 25 bytecode, as those
Minecraft versions require.

On 1.7.10, run `./gradlew spotlessApply` before building, or the build fails on formatting; the other editions do
not check it.

The storage layer, the texture maths, the wear chain, the atlas plan, the config model, the
presets, the server rules, the pricing ledgers and the quest and loot bookkeeping have no Minecraft
types in them. This repository carries what builds the jars.

**A hundred and thirty of those classes are shared between the editions byte for byte**: a change to one is
made in every edition identically.

The built jar is `build/libs/trmtr-<mc version>-<version>.jar`; on 1.16.5 and 1.20.1 there are two, one per
loader, under `forge/build/libs` and `fabric/build/libs`, and on 1.21.1, 26.1.2, 26.2 and 26.3 three, under
`neoforge/build/libs`, `forge/build/libs` and `fabric/build/libs`.

## Licence

**CC BY-NC 4.0.** Free to use, modify, fork and share - including in a modpack - provided
attribution to milkucha travels with it and no extra terms are added that would stop the next
person doing the same.

**Not** for sale, and not for anything whose value depends on including it: no paywalls, paid
download tiers, monetised or ad-gated link shorteners, donation walls that gate access, paid
modpacks, paid servers or paid server perks. That NonCommercial term is inherited from the
original and cannot be waived by this version.

This is Adapted Material of *The Roads More Travelled* by milkucha
([github.com/milkucha/trmt](https://github.com/milkucha/trmt)), used under CC BY-NC 4.0. It is a
modified work and unofficial: not produced, endorsed or supported by milkucha. The licence grants
no trademark rights, so the reused TRMT initialism is a statement of derivation, not affiliation.

Redistribution must ship [`LICENSE.md`](LICENSE.md), `LICENSE_trmt` and
[`ATTRIBUTION.md`](ATTRIBUTION.md), and reproduce the attribution above on the download page.
`LICENSE.md` carries the full statement and the reasoning for why MIT, Apache-2.0, plain CC BY and
all-rights-reserved were each ruled out; `LICENSE_trmt` is the licence text itself;
`ATTRIBUTION.md` is the record of what was modified.

The wear art under `src/main/resources/assets/trmtgtnh/textures/blocks/` is derived from
milkucha's original textures and remains under CC BY-NC 4.0. It is read at runtime and decomposed
into per-pixel sequences rather than drawn on screen directly, but it is still redistributed and
is covered accordingly.

**No warranty.** Provided as-is.
