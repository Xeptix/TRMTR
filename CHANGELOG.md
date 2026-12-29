# TRMT: Reimagined - changelog

One version number across every edition. 1.0.3 is the same release on Minecraft 1.7.10, 1.12.2,
1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3, and later releases will carry whatever editions exist then. A change in one edition
moves the number for all of them, so an edition's entry saying nothing changed is saying something true.

## 1.0.3 - 2026-12-27

**No more missing block sides beside worn stairs.** A block next to a worn stair could lose the face that should show
in the stair's open half, so the sky or the void showed through the ground. The game keeps each answer about whether a
face is hidden by a pair of block kinds, and every worn stair is one kind to it whatever stair it covers, so the first
worn stair's answer was reused for every other one. A face beside a worn stair is now worked out for that stair, with
the game's own test for each version and loader, and every other face is left to the game as before.

*Changes: 1.16.5, 1.20.1 and 1.21.1.*

**The update notice links to the mod's new Modrinth address.** The project's Modrinth page moved to
`modrinth.com/mod/trmt-reimagined`, and the link the notice offers now goes there.

*Changes: every edition.*

**The golem's window fits the screen.** A golem with four storage rows or more drew a window taller than a 1080p
screen at the automatic GUI scale, its top and bottom cut off and a hovered item's name drawn above the screen. The
window now shows the storage rows that fit and pages through the rest with arrows on its status line, as the orders
list does. A window that already fits is unchanged.

*Changes: every edition.*

**Probe lines off hides this mod's lines in every probe mod.** The One Probe hid them, but WTHIT and Jade still
showed the worn, frozen and overall lines, and on 1.7.10 the setting did nothing in Waila. It now hides them in Waila,
Hwyla, WTHIT, Jade and The One Probe, wherever each exists, and the setting says "probe mods".

*Changes: every edition.*

**The golem's face is drawn lit on 26.x.** Its eyes drew dim orange and its face cross dark brown, where every other
edition draws them lit. The glow is now added to the face as it is on the energy swirl.

*Changes: 26.1.2, 26.2 and 26.3.*

**The golem's eyes glow at full strength on 1.7.10 and 1.12.2.** They were drawn shaded and at half their glow, so
they read a dull orange where 1.16.5 and later show them lit yellow. They are now drawn the way those editions draw
them.

*Changes: 1.7.10 and 1.12.2.*

**A worn grass side is no brighter than the plain side.** 26.x stores the grass side picture as a grey image, which
was read a third too bright, so a worn grass side stood out lighter than the plain side beside it. A grey picture is
now read as it is stored, which also reads a resource pack's grey pictures right on 1.16.5 to 1.21.1.

*Changes: 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**Each mob keeps its own icon on 26.x Forge.** In the settings list and the mob picker every row showed the last
row's mob. Each row now draws its own.

*Changes: 26.1.2 Forge, 26.2 Forge and 26.3 Forge.*

**The color picker's square is the same true gradient in every edition.** The saturation square drew as a diagonal
blend on 1.7.10, 1.12.2, 1.16.5, 1.20.1 and 1.21.1, and on 1.20.1 and 1.21.1 the caption under the strip was cut to
one line. The square now runs from white to the hue across and darkens downward in every edition, and the caption
wraps.

*Changes: 1.7.10, 1.12.2, 1.16.5, 1.20.1 and 1.21.1.*

**The settings screen's worn lawn wears to bare earth in every edition.** From 1.16.5 on, the lawn behind the
settings screen was drawn from the worn ground's own pictures, which keep some grass at every wear, so the header's
path never faded to bare dirt. The lawn is now composed from the game's own grass and dirt as 1.7.10 composes it: all
grass at no wear, a quarter more of the grass gone at each step, and bare dirt at the most worn.

*Changes: 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**The settings headers wear from grass at the ends to dirt in the middle.** The lawn band across the top of the
settings screens was worn along a path running below it, so its wear barely changed from end to end and the mob
picker's taller header was worn unevenly down its height. The band now runs from untouched grass at both ends to bare
dirt in the middle, through every wear between, and is worn the same from its top to its bottom.

*Changes: every edition.*

**1.12.2's texture picker offers block pictures only.** A search for lava also offered the lava bucket, because
1.12.2 keeps item pictures beside block pictures. Item pictures are left out.

*Changes: 1.12.2.*

**No settings row shows under Done in 1.12.2's Forge settings screen.** The bottom of the screen showed category rows
again under the Done row. The list now keeps the screen's height, so its cover reaches the bottom.

*Changes: 1.12.2.*

**Carrots read "Has no item of its own" in the Blocks list.** The carrots crop showed the carrot item's icon on 1.20.1
and later; the crop block has no item of its own, as the other editions already said.

*Changes: 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

## 1.0.2 - 2026-12-07

**A chunk the client holds before its sky light is ready no longer crashes the game.** With ScalableLux, which
replaces the game's light engine, a chunk could reach the client without the game's record of where the sky light
falls, and re-lighting a worn square in it stopped the game with a NullPointerException. Such a chunk is now passed
over, and the light around the worn square is still updated.

*Changes: 1.21.1 NeoForge, 1.21.1 Fabric, 26.1.2 NeoForge, 26.1.2 Fabric, 26.2 NeoForge, 26.2 Fabric, 26.3 NeoForge and 26.3 Fabric.*

**trmtr-api 1.1.0: what a tooltip needs beyond the record, on a client as on a server.** A mod can now ask TRMT:
Reimagined about any square for the figures only the server keeps - how far it has worn toward its next step, when it
next recovers and when it was last walked on - and for the reinforcement, spawn ward and path light any block may
carry, worn or not, and whether a worn square is drawn there at all. Before, a tooltip mod reading the API on a client
could say none of these, and nothing at all about reinforced or warded ground nobody had worn. A square still drawn
worn for the one tick after its record has left the client is answered as it is drawn, in every edition: from 1.12.2
the client keeps that record for the tick, as 1.7.10's worn square always kept its look.

*Changes: every edition.*

**A data file's resistance can follow a family's own setting.** A `families/` entry's new `resistanceOf` names the
family whose resistance setting its blocks take, so a pack's resistant road follows `families.dirt.resistance` as the
player or a server changes it, where a copied number stayed what it was.

*Changes: every edition.*

**An older trmtr-api jar beside TRMT: Reimagined stops the game, naming the file to delete.** trmtr-api's own jar is
for mod developers, and players do not need it; where one older than the API TRMT: Reimagined includes sits in the
mods folder, its classes could load in place of the mod's own. The game now stops at start on every loader and says
which file to delete: on Forge and NeoForge on the loader's error screen, on 1.7.10 and 1.12.2 on a screen of its own,
on a server in the crash it stops on, and in the log. On Fabric, Fabric Loader refuses it first, naming the file.

*Changes: every edition.*

**Data files can define wear looks of their own.** A new kind of data file, `trmtr/patterns/`, gives a wear look its
own id, made from a few numbers - how coarse its noise is, how soft its edge, where on the face it starts and which
way it spreads, how fast it grows and how far it reaches - or from a mask picture for full control, and drawn with
the worn pixels of any built-in look. A looks file gives a block the pattern by its id beside the built-in look an
older TRMT: Reimagined draws instead, or the pattern's own file names the blocks it is for, so a server's data pack
or config folder can give its visitors a look of its own; a player's own looks file still wins for a block it names.
A server sends every pattern it defines to each visitor as they join, so a visitor draws the server's patterns even
without the file. Part of trmtr-api 1.1.0; `FORMAT.md` has every key.

*Changes: every edition.*

**Data files can say where wear spreads.** A new kind of data file, `trmtr/spreads/`, gives a mob or the player its
own spread: the squares around it that a step or a ridden step wears, and how far a blast it sets off scours the
ground, how fast that fades and whether it is ragged. A server whose own spread settings were changed from their
defaults keeps them over any file. Part of trmtr-api 1.1.0.

*Changes: every edition.*

**Faithful Mode heals covered ground under the same blocks the original did.** Worn grass, dirt and sand with a block
standing on it heals at once under Faithful Mode, and which blocks count is now the original mod's own answer, block
for block: a slab, a fence, a snow layer, a carpet or glowstone covers the ground, and a door, a sign, a trapdoor, a
bed, a pressure plate or iron bars does not. In 1.7.10 and 1.12.2 a door, a sign and a pressure plate covered it and a
snow layer and a carpet did not.

*Changes: 1.7.10 and 1.12.2.*

**Faithful Mode tramples only the plants of its own list.** `faithful.vegetation.blocks`, the original's eighteen plants
out of the box (sixteen on 1.7.10 and 1.12.2, which have no cornflower or lily of the valley), is now what Faithful
Mode tramples: a plant added to it is trampled, and a fern, a dead bush or another mod's plant left off it is not. Until now the list was kept and nothing read it.

*Changes: 1.7.10, 1.12.2, 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**Faithful Mode's numbers are on the other settings screen.** Forge's settings screen, and Cloth Config's where it is
installed, show a Faithful Mode heading straight after the presets, with a folder for each of grass, dirt, sand,
leaves and plants, as the mod's own screen shows them under its Presets tab.

*Changes: 1.7.10, 1.12.2, 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**Worn soul sand still slows you, and Soul Speed still works on it.** A worn square of soul sand let a player cross it
at full speed while mobs on it stayed slow, and the server could pull the player back; from 1.16.5, Soul Speed did not
count it as soul sand. Worn soul sand now slows as soul sand does, from 1.16.5 Soul Speed counts it, and worn ground
never stands higher than its own block, so worn soul sand keeps its sunken top until wear cuts below it.

*Changes: 1.7.10, 1.12.2, 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**A modpack's natural ground keeps its own worn look when the atlas is full.** When a large modpack has more worn
faces than the atlas can hold, the places go first to vanilla's ground and now also to every other mod's natural
ground this mod's data files name, ahead of decorative variants, so a mod's grass, rock or moon turf keeps its own worn
pictures rather than its family's plain ones.

*Changes: 1.7.10, 1.12.2, 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**Galacticraft's Moon and Mars, Thaumcraft's taint and Biomes O' Plenty's flesh wear on more versions.** On 1.12.2 the
Moon's dirt, rock and turf and Mars's rock wear as stone with Galacticraft Legacy, and Thaumcraft 6's crusted taint wears
as taint, as on 1.7.10; on 1.21.1 Biomes O' Plenty's flesh and porous flesh wear as flesh, as on 1.20.1 and 26.x.

*Changes: 1.12.2 and 1.21.1.*

**Worn ground the heal sweep clears stays cleared after the world is reloaded.** When a worn square's ground stopped
being the surface it had worn, the record was dropped in memory but the chunk was not marked for saving, so leaving
the world could keep the old record on disk and bring its wear back on reopening.

*Changes: every edition.*

**Worn ground shows on the next server after a proxy moves you there.** Moved between servers behind Velocity,
BungeeCord or a transfer, the client did not introduce itself to the new server, which then sent no worn ground until
you reconnected. A move is now handled as leaving one server and joining the next.

*Changes: every edition.*

**1.7.10: the game starts beside a mod that also changes how stairs read their facing.** Worn stairs keep their own
shape and selection there. In a game without MixinExtras, an unworn stair right beside a worn one may join it as a
corner while it is worn.

*Changes: 1.7.10.*

**1.7.10: a mod block whose texture lookup fails can no longer stop the game loading.** Its worn picture is read from
its texture file instead.

*Changes: 1.7.10.*

**1.12.2: the game starts with StellarCore's parallel texture loading switched on.**

*Changes: 1.12.2.*

**1.16.5: a data file that names blocks by a tag now applies to them.** The first look at the blocks, before a world
has loaded its tags, no longer writes an answer into the settings that would then outrank the data file.

*Changes: 1.16.5.*

**With Serene Seasons, a tropical biome's dry season no longer counts as snow.** Worn snow and ice recover while snow
falls on them, and with Serene Seasons loaded the mod took "not raining" for snow, so a tropical biome in its dry
season, where nothing falls at all, counted as snowing. The season's own temperature now tells the two apart: winter
snow over a plains still counts, a dry season does not.

*Changes: every edition.*

**Worn mycelium is purple on a map, as mycelium is.** A worn square of mycelium, podzol or any other block that wears
as a lawn now paints on a map in the block's own color while its top still shows, where it painted as grass. Worn
through to earth it paints as earth, as before. On 1.7.10 mycelium and podzol are grass's color in the game itself, and
nothing changes there.

*Changes: 1.12.2, 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**A face beside a worn stair is lit as it is beside the real stair on 26.x.** With smooth lighting, the light at the
middle of a face set back inside its block was read from the face's own square when a worn stair stood beside it, where
the real stair lets it read the stair's square. The game's lighting and Fabric API's now read past a worn stair as they
read past the stair it covers.

*Changes: 26.1.2, 26.2 and 26.3.*

**Wear pictures kept from an earlier session load faster.** At startup and at a resource pack switch, pictures found in
the `trmtr-cache` folder are now read from disk a stretch at a time rather than one at a time. In a development run
with 44,318 pictures on disk, reading them took 0.2 s where it took 1.8 s, and switching a resource pack took 2.5 s
where it took 4.0 s. The pictures are the same, byte for byte.

*Changes: every edition.*

**A resource pack switch no longer waits on a busy drive.** The pictures that wear looks are drawn from were read
through a temporary file each, so with the drive busy, or a virus scanner reading every new file, a pack switch could
stall for seconds before any wear picture was made: in a development run on a busy machine, up to 18 seconds of one
switch. They are now read in memory, and in the same development run that part of a switch took a tenth of a second.

*Changes: every edition.*

**For mods drawing their own blocks: Canvas on 1.16.5 lights a drawn block flat.** A block drawn by a trmtr-api render
hook is drawn with no smooth lighting, so a cut is lit as the ground beside it is. Under Canvas on 1.16.5 the block kept
smooth lighting, so a cut's corners drew darker than its middle; it now draws flat there too.

*Changes: 1.16.5 Fabric.*

**1.7.10 with OptiFine: the chunks at the far edge of the view now arrive.** At a render distance over ten, OptiFine's
server ticks only the ten chunks around a player, so a chunk farther out that missed its one tick was never sent, and
left a hole at the edge of the world while you stood still. The mod now ticks such a chunk for OptiFine, and it is sent
as the others are.

*Changes: 1.7.10.*

**A setting a server suggests can be set back to your own value on Forge's or Cloth's settings screen.** That screen
now shows the value in use during the visit; changing it, to your own value or any other, is your choice for the visit,
and your settings file is left as it is.

*Changes: every edition.*

**26.x: a mod drawing more than sixteen colors on one worn block gets the nearest of the colors it already has for the
rest.** Before, every color past the sixteenth took the sixteenth's.

*Changes: 26.1.2, 26.2 and 26.3.*

**Sunk worn ground and worn stairs are lit with ScalableLux on 26.x.** ScalableLux replaces the game's light engines
with its own, which asked a worn square how much light it stops, and a worn stair which faces it turns to the light,
without asking where it is, so each answered as a whole block of earth: a sunk square and a worn stair held no light and
drew dark. Its light engines now ask each worn square at its place, as the game's own engines do, and both are as bright
as the air above them.

*Changes: 26.1.2 Fabric, 26.1.2 NeoForge, 26.2 Fabric, 26.2 NeoForge, 26.3 Fabric and 26.3 NeoForge.*

**For mods drawing their own blocks: Embeddium on 1.16.5 lights a drawn block flat.** A block drawn by a trmtr-api
render hook is drawn with no smooth lighting, so a cut is lit as the ground beside it is. Under Embeddium on 1.16.5 the
block kept smooth lighting, so a cut's corners drew darker than its middle; it now draws flat there too, once its
section has been built again after the hook starts drawing it, and where the server runs this release.

*Changes: 1.16.5 Forge.*

**A block's states can wear more than sixteen different looks.** From 1.16.5 a data file can give some states of a
block a look or family of their own, and one block showed at most sixteen of them: a stair given a look for each
facing and shape, twenty in all, drew its last four as the block itself. A block now keeps up to 256 different looks
and families among its states.

*Changes: 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**A look you pick for a surface stays picked, the classic one included.** Each surface's look in the settings file is
now Default out of the box, the first choice in the wear table and the settings screen. Default draws the look made for
the surface, or its classic look while classic wear is on. Any look picked by name is drawn whatever classic wear says.
Before, with classic wear on, a surface set back by hand to the look made for it still drew the classic one. A settings
file from an earlier version draws as it did: a look it holds at that version's default reads as Default, and any other
look stays picked.

*Changes: every edition.*

**A held tamper is one press, as on 1.7.10.** Holding the attack key with a tamper sent the server a new click every
tick it was held, so a mod listening for left-clicks heard forty-one in two seconds, and a tamper in any mode but
reinforce did its work again on the same square at the end of each cooldown. A held tamper is now one click until the
key is let go or the crosshair leaves the block, and dragging it onto another block clicks that block once.

*Changes: 1.12.2, 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**Distant Horizons draws worn paths in far terrain on 1.7.10.** With Distant Horizons Retro 1.5.0, or GT New Horizons'
own Distant Horizons upstream-preview8 build, worn ground beyond your view distance shows in its worn map color on the
far terrain, as it does from 1.12.2 on, and turns off with the overlay. GT New Horizons' alpha20 build lets no mod color
its far terrain, so with it the far terrain keeps its own colors, as before.

*Changes: 1.7.10.*

**A boss from another mod counts as a hostile mob.** A mob a mod marks as a boss now wears the ground with the hostile
mobs, whatever kind of creature it is built on, as on 1.7.10 and 1.12.2. Before, a modded boss that was not also a
monster wore as a passive mob. From 1.20.1 a boss is any mob in the loaders' boss tag, `c:bosses`, or on Forge 1.20.1
and 1.21.1 `forge:bosses`; on 1.16.5, which has no such tag, it is a mob that may not travel between dimensions, the
game's own boss mark there.

*Changes: 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**Faithful Mode's plant list shows each plant's picture on Cloth Config's screen.** Each line of Faithful Mode's
vegetation list now has the block's picture beside it on the settings screen Cloth Config draws, as the block lists
already had, and as on 1.7.10 and 1.12.2.

*Changes: 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**1.7.10: a stair beside a worn stair joins it as it should beside a mod that also changes how stairs read their
facing.** Where MixinExtras is in the game, as it is in GT New Horizons and wherever UniMixins is installed, 1.7.10 now
wraps a stair's reads of its neighbours instead of redirecting them, as the newer editions do. The other mod's change
still applies, and an unworn stair beside a worn one joins it as it would join the real stair. Nothing new is required:
without MixinExtras, stairs work as before.

*Changes: 1.7.10.*

**1.16.5 Forge: a block that keeps a tile entity in only some of its states wears in the rest.** A Forge mod's block may
hold a tile entity in some of its states and not in others. Such a block now wears in the states that hold none, and
only the states that hold one are left alone, as on 1.7.10. Before, one such state kept the whole block from wearing.

*Changes: 1.16.5 Forge.*

**Far terrain draws each worn square in its own color.** With Distant Horizons, a worn path beyond your view distance
is now shaded square by square as this mod shades it for map mods, and JourneyMap is not needed: the map color of the
block under it, fading toward what that ground wears into and darkening as it wears, so a lightly worn path is lighter
than a deep one and a path across different blocks keeps each block's own color. Before, every worn square of one
material was the same darker color from the game's map palette, which on 1.7.10 drew worn earth black. The desire-path
highlight color stays on JourneyMap's map alone.

*Changes: 1.7.10 Forge, 1.12.2 Forge, 1.16.5 Forge, 1.16.5 Fabric, 1.20.1 Forge, 1.20.1 Fabric, 1.21.1 NeoForge, 1.21.1 Fabric, 26.1.2 NeoForge, 26.1.2 Fabric, 26.2 NeoForge, 26.2 Fabric, 26.3 NeoForge and 26.3 Fabric.*

**More natural slabs and stairs wear like their full blocks.** More modded stone, earth, ice and other natural
shapes now wear, and more worked variants such as roof tiles stay unworn. Mangrove roots and muddy mangrove roots
wear like dirt from 1.20.1. In 1.12.2, Thaumcraft's taint soil and rock wear as taint, its block of flesh wears as
flesh, and both purpur slabs are now unworn. Grass Overhaul's dirt-sod slab and stairs wear as grass in 1.20.1.

*Changes: every edition.*

**Faithful Mode follows the original TRMT 0.6.** A path's coarse end waits for its own healing time, and worn ground
that began as plain dirt heals back to dirt. On update, `faithful.plainDirtHealsToGrass` replaces
`faithful.dirtHealsToGrass` and starts off. Turn it on to restore 0.5.1's plain-dirt healing into grass.
`faithful.coarseFlicker` restores 0.5.1's roughly one-minute heal at the coarse end.

Bone meal heals one stage of eligible worn grass and dirt on the aimed square and its four sides. The corners take
two applications. From 1.20.1, brushing eligible worn sand recovers the same area and skips squares occupied by a
living creature.

*Changes: every edition.*

**World conversion preserves snowy grass and plain dirt from the original TRMT 0.6.** Converted grass keeps its
snowy appearance. Converted dirt and coarse dirt marked as having started as plain dirt go on the plain-dirt wear
chain. Conversion continues to read 0.5.1 worlds using their original state format and the dirt conversion option.

*Changes: 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**Settings import reports customized TRMT 0.6 options without an equivalent.** The import lists new 0.6 options that
were changed from their defaults and have no matching setting. The notice about unused coarse-dirt thresholds applies
to the original's 0.5.1 settings.

*Changes: every edition.*

**1.7.10 and 1.12.2: a change on a heading's page of Forge's settings screen is kept until Done.** In a world, going
back from a heading's page to the top of the screen threw away every change made on that page, so Done on the top
saved nothing from it. The changes are now kept, and Done saves them.

*Changes: 1.7.10, 1.12.2.*

**1.12.2: Done on Forge's settings screen saves the changes made on its pages.** Every setting on that screen sits on
a heading's page, and opening a page let go of the settings the screen was editing, so Done on the top saved nothing
made on any page, in a world or out of one. The screen now keeps them while its pages are open, and Escape still
leaves without saving.

*Changes: 1.12.2.*

**1.16.5 Forge: update every client with the server.** A 1.16.5 Forge server of this release registers two new blocks
for worn ground lit flat under Embeddium, and Forge refuses a client that lacks a block the server names, so a player
with an older release of this mod cannot join it and is told only that the connection failed. A client of this release
still joins an older server.

*Changes: 1.16.5 Forge.*

**Joining a server no longer rewrites your own settings file.** At the join, the settings a visit uses were saved into
the player's own file: lists filled in with the blocks found in that game, a few settings changed and the mob
multipliers dropped, though the file says a server never writes it. A visit's settings are now kept apart, and the file
stays as it was, byte for byte.

*Changes: 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**Removing TRMT: Reimagined no longer leaves dips in Distant Horizons' far terrain.** Distant Horizons saves every
block it draws far away, and it was handed this mod's own worn-ground block for each worn square, which it reads as
air once the mod is removed, so each worn square became a one-block hole in the far view until Distant Horizons built
that ground again up close. It is now handed the block the worn square covers, and worn paths still draw worn in far
terrain. Far terrain saved before keeps its old squares until Distant Horizons builds them again nearby.

*Changes: 1.7.10 Forge, 1.12.2 Forge, 1.16.5 Forge, 1.16.5 Fabric, 1.20.1 Forge, 1.20.1 Fabric, 1.21.1 NeoForge, 1.21.1 Fabric, 26.1.2 NeoForge, 26.1.2 Fabric, 26.2 NeoForge, 26.2 Fabric, 26.3 NeoForge and 26.3 Fabric.*

**Removing TRMT: Reimagined no longer breaks Voxy's saved far terrain.** Voxy saved this mod's worn-ground block for
every worn square it took in, and could not read that save back once the mod was removed. It is now handed the block
each worn square covers, and saves nothing of this mod's. A Voxy save made before keeps what it already holds until it
is deleted for that world.

*Changes: 26.1.2 Fabric, 26.2 Fabric and 26.3 Fabric.*

**Gravel wears as gravel beside a mod that changes its sounds.** From 1.21.1 this mod tells vanilla's sand and gravel
apart by their sound, so with Wilder Wild, which gives gravel sounds of its own, gravel wore as sand. Vanilla gravel,
sand and red sand are now known by name before their sound is asked, and another mod's falling block whose sound is
neither sand's nor gravel's no longer counts as sand by default; a data file still gives it a family.

*Changes: 1.21.1, 26.1.2, 26.2 and 26.3.*

**Cloth Config's settings screen names each choice in words.** A chooser on the settings screen Cloth Config draws now
shows each value's title, such as "Default", "Vary only" or "Turn and vary", as the mod's own screen does, where it
showed the value as the settings file holds it. The file holds the same values as before.

*Changes: 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**The wear table's look picker draws every look's name in grey.** On 1.20.1 and 1.21.1 every name below the first was
drawn in the block's tint, green for grass, because the tint set for a row's pictures was put back only after the last
row. It is now put back after each row, as in every other edition.

*Changes: 1.20.1 and 1.21.1.*

## 1.0.1 - 2026-11-23

**A resource pack switch no longer stops the game for minutes.** The worn ground's pictures are made once at a switch,
where 1.0.0 made them twice and showed two loading screens; they are made in the game's loading work rather than on
the thread that draws the window, so the loading screen keeps moving; and each picture is written out with one
compressor a thread, where every picture had made and freed its own, which a large modpack's memory had made several
times slower after a reload than at startup. In the Prominence II modpack on 1.20.1 Fabric a switch is back in play in
30 to 40 seconds, where 1.0.0 took 388 to 499.

*Changes: 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**Worn pictures already made are kept, so a pack switch or a second start makes only what changed.** They are kept in
memory and in the `trmtr-cache` folder in the game folder, at most 512 MB with the oldest let go first, each filed
under everything it is made from and this mod's version, so a changed block, look or setting makes its pictures
afresh. A damaged file in the folder is passed over, deleting the folder is always safe, and `client.wearPictureCache`
turns it off.

*Changes: 1.7.10, 1.12.2, 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**Sunk worn grass no longer shows see-through walls.** With a resource pack or mod whose grass side is clear below its
green edge, the walls of a path sunk through grass were drawn as nothing under the green fringe, and the sky or black
showed through them, with shaders or without. Each see-through pixel of the walls this mod draws there is now filled
from that block's own dirt, or from plain dirt where it has none, from the top of the wall to the bottom, and the
pack's own green edge on those walls is earth too, with the dark band of a worn grass wall,
under the mod's fringe colored for the biome. An unworn grass block's own side, a snowed side and a wall the block
atlas had no room for are drawn from the pack as before, and a pack whose grass side has no clear pixel is drawn
exactly as before.

*Changes: 1.7.10, 1.12.2, 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**No see-through band under a worn block.** Worn ground with a block on top is drawn and stood on at full height,
but where that block was itself worn ground whose top had worn down, the ground under it kept its own depth. That
left an open slot under the block, which showed at the top of the wall as a see-through band. Ground with any solid
block on top, worn or not, now stands full, and its rut comes back when the block is taken away.

*Changes: every edition.*

**On Fabric the mod's items are in the creative menu.** No Fabric jar from 1.20.1 put any of them there. The
tampers, the dev and snapshot tools and the guide books are now in Tools & Utilities, the golem's egg in Spawn Eggs,
the draughts in Food & Drinks and the golem's upgrades in Ingredients, where the Forge and NeoForge jars already put
them.

*Changes: 1.20.1 Fabric, 1.21.1 Fabric, 26.1.2 Fabric, 26.2 Fabric and 26.3 Fabric.*

**Copper tampers on 1.20.1 Fabric.** The Fabric jar names vanilla's metals for the mod's material lists itself, and
copper was left out, so the copper tamper and the copper chunk tamper had no recipe and no place in the creative menu.
They have both now, as on Forge.

*Changes: 1.20.1 Fabric.*

**The Wear Table dims the world behind it on 1.21.1, 26.1.2, 26.2 and 26.3.** Over a world it now draws the same dark
gradient as the mod's other screens and as every other edition, where it drew the game's blur and a light veil that
left the world showing through the table.

*Changes: 1.21.1, 26.1.2, 26.2 and 26.3.*

**Opening a world The Roads More Travelled made no longer fills the log.** The conversion's line for every chunk it
converts, every block state it rewrites and every chunk's records placed is a debug line now, so `latest.log` keeps the
one line that says the world was converted and not a line per chunk.

*Changes: 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**trmtr-api's own jar is named as itself in the log.** With trmtr-api's jar beside this mod, the log said the file
carried its own copy of trmtr-api and asked for it to be reported to that mod. It now says the file is trmtr-api's own
jar, for mod developers, and can be removed, since this mod already includes the API. A mod that copies the API into
its own jar is still named, and still to be reported.

*Changes: 1.7.10, 1.12.2, 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**On 1.7.10 and 1.12.2 the log no longer names this mod's own jar as a mod that copied trmtr-api.** Every start gave
a warning that this mod's jar carried its own copy of trmtr-api and asked for it to be reported to that mod: the check
could not tell where its own classes came from under the game's class loader, so it did not know its own jar. It now
knows its jar by its mod id, as every later edition does, and reads where its classes came from.

*Changes: 1.7.10 and 1.12.2.*

**trmtr-api 1.0.1.** Every jar carries trmtr-api 1.0.1, a patch that changes nothing a mod can see. Beside its GitHub
Maven, the API goes to Modrinth as one version for each of Fabric, Forge and NeoForge, so
`maven.modrinth:trmtr-api:1.0.1` resolves. Players do not need it: this mod already includes it.

*Changes: every edition.*

## 1.0.0 - 2026-11-20

**Every edition is a release.** The nine 26.1.2, 26.2 and 26.3 jars and store files carry no stage from this
release, where they carried `-beta`; every other edition's already carried none.

*Changes: 26.1.2, 26.2 and 26.3.*

**Detection checked against ten modpacks and three sets of terrain mods, and corrected where it was wrong.** Each edition was run in real packs
and the ground they generate was read back: GT New Horizons 2.8.4 and FTB Infinity Evolved 3.1.0 on 1.7.10, RLCraft
2.9.3 and Enigmatica 2 Expert 1.93a on 1.12.2, All the Mods 6 and All of Fabric 3 on 1.16.5, All the Mods 9 and
Prominence II on 1.20.1, All the Mods 10 and Cobblemon Official on 1.21.1, and a set of the larger terrain mods on each
of 26.1.2, 26.2 and 26.3, with a plain game of every edition beside them. In every one, each block found as natural
ground now wears in the family it belongs to or is left unworn on purpose. Every correction is a data file the mod
ships, never a change to the rules, so nothing a pack did not hold moves: GalaxySpace's planets and moons wear as
stone, Quark's basalt as nether, Enigmatica 2 Expert's dried sand as sand, Biomes O' Plenty's nether grass as nether, EvilCraft's
infested nether soul sand as sand, and Ice and Fire's charred grass as grass, among several hundred more. Deeper and
Darker's sculk jaw is never worn in any edition.

*Changes: every edition.*

**Slabs and stairs follow their full block.** A slab or stair now wears as the block it was cut from wears, or stays
unworn where that block does: a sandstone slab wears as stone, as sandstone does, a blackstone stair as nether, a
Better End jadestone slab as end stone. It replaces the old rule that left every slab or stair of anything but
stone and cobblestone unworn.

*Changes: every edition.*

**Four new families: flesh, taint, sculk and cloud.** Sixteen families now, fourteen of which wear. Flesh (Biomes O'
Plenty's flesh, RLCraft's parasite stain, Tinkers' congealed slime) wears at sand's prices on snow's curve and comes back
in 37.5 in-game days. Taint (Thaumcraft's crusted taint) wears at cobblestone's prices and comes back in 125 days. Both
sink as themselves to half a block. Sculk, vanilla's from 1.19 and Deeper and Darker's, wears through to the stone
below it, so a deep rut shows deepslate; it comes back in 100 days. Cloud (the Twilight Forest's fluffy cloud) packs
down four pixels and comes back in 6 days. None of them takes rain's discount. A settings file from an earlier release
gains the new sections with these figures and keeps everything else. Wear already on fluffy cloud in a 1.7.10 or 1.16.5
world was recorded as ice, and is lost once.

*Changes: every edition.*

**Mycelium wears as grass and soul sand as sand.** Nether wart keeps its square, so a path through a wart bed does not
break the crop. Vanilla mud wears as dirt from 1.20.1 on. **A settings file from an earlier release still lists
mycelium and soul sand in `surfaces.exclude`**, and that line wins, so in an existing world both go on not wearing until
`minecraft:mycelium` and `minecraft:soul_sand` are taken out of it. A new settings file leaves them out. A worn soul sand
or mud square is walked on at its worn height and at full speed, while mobs on the real block below stay slowed, and
Soul Speed does not apply on it.

*Changes: every edition.*

**A line in your block lists that agrees with detection now counts as detection's.** Detection writes what it finds
into `families.<name>.blocks`, so every settings file holds lines nobody chose. Such a line no longer outranks the data
files the mod and other mods ship, so a correction reaches a world that already ran. A line that disagrees with
detection was written by somebody, and still wins over everything.

*Changes: every edition.*

**New looks for eleven surfaces, and classic wear.** Every look is still made from the block's own pixels. Seven new
ones were drawn for the older surfaces and are now their defaults: `sand_trodden` packs a firmer line, `gravel_parted`
opens dark gaps between the stones, `cobble_polished` polishes the stone tops while the joints grind and crack,
`snow_packed` flattens a walked-in track, `ice_scuffed` hazes and scratches toward frost and cracks late in the run,
`nether_charred` flattens and darkens toward ash, and `end_bleached` goes paler with grit, its cracks opening from three
tenths of the way in the ender dragon's purple (#AF00DD), shaded by the stone's own pixels. Gravel and cobble are rough
and darker from their first steps, with small dark patches that grow into the end look, so early wear does not look
like untouched ground. Four more were drawn for the new families: `flesh` bruises and goes wet, `taint` blights in
blotches that keep spreading to the end of its run while its veins widen and brighten over the last third, `sculk`
goes dull and grey while most of its glints go out one by one and about a fifth stay lit to the end, and `cloud` packs
down with a rim of pushed-up fluff. Twenty-two looks in all; grass, dirt and stone
keep theirs. **Classic wear** brings back the look a surface had before: `client.classicWear` for every surface and
`families.<name>.classicWear` for one, both off, and both the first two rows of the wear table's look picker, which now
scrolls. A settings file whose look is still the old default it was written with moves to the new look once, and says
so in the log; a look you chose stays chosen.

*Changes: every edition.*

**Glowing wear.** Worn end stone's purple cracks, the ash on worn nether ground and the glints sculk keeps lit glow in
the dark. Each of those pixels is drawn a second time at a light of its own, 9 of 15 on the end, 5 on the nether and 7
on sculk, and that light is only ever raised, never lowered: at night they stay lit while the ground around them goes
dark, and by day they are a few percent brighter than the ground at most. `client.glowingWear` is on by default. Off,
the glow is not made at all and takes no room in the block atlas, which suits a shader pack that handles light itself.
It takes effect on the next resource reload.

*Changes: every edition.*

**Worn blocks turn.** The top of a worn block is now turned a quarter at a time as well as given its own wear pattern,
so a worn path no longer reads as one tile repeated. No block shares its turn with the four beside it, and no row
repeats another. Only faces with no direction turn: dirt, grass, sand, gravel, snow, stone, cobble, netherrack, end
stone and the like. Whether a face has a direction is read from its own pixels and its name, so bricks, planks, tiles,
logs and polished or carved blocks keep their way up, in modded packs as in vanilla, and a looks file's new `turns`
key decides for a block over both. `client.wearTurns` chooses Turn and vary (the default), Turn only (one pattern
turned four ways, a quarter of the room in the block atlas) or Vary only (as before). A block's turn is fixed by its
position and how far it has sunk, so it changes only when the block sinks another pixel. **When worn blocks start
turning**, `client.wearTurnStart`, chooses Match the game, then sink (the default: until a block first sinks it keeps
the turn the game gives the unworn block, which is none in 1.7.10 and the game's own random turn of dirt, sand, grass
tops and the like from 1.12.2, and from the first sink each depth takes its own turn), When it first sinks (unturned
until the first sink) or From the first stage (turned from the first, faintest stage, as the first builds of this
update drew it). A worn block already in a world may show a different pattern once after the update; its wear does not
change.

*Changes: every edition.*

**The world's wear is backed up.** As each chunk saves, its wear is also written to a small mirror in the world's
`trmtgtnh/wear` folder, and the mirror and the rest of this mod's world data, the heal clock among it, are kept as
dated backups in `trmtgtnh/backups`: one five minutes after a start when the newest is older than
`general.wearBackupHours` (6), then one every 6 hours of play, one before the first load of a world by a different
version of this mod, and one before a `/trmt` command that clears or rewrites wear in bulk: purge, showcase,
demonstrate over standing ground, and a reload that changes which blocks wear. A world from an earlier release has its
mirror built from its region files in the background, and a second pre-update backup with its wear follows. A chunk
that loads with its wear missing or damaged, where the mirror holds the wear of that same save, is put back quietly,
up to 16 chunks a session, with one line in the log. A bigger loss - more chunks than that, wear whose only copy is
older than the chunk's last save (the world was played without this mod), a world last opened by a newer version, or
the world's wear or this mod's world data gone as a whole - asks in single player, with Restore, Ignore and Don't ask
again for this world; a dedicated server puts the missing wear back by itself, says so in its log and tells its
operators as they join, with `/trmt wear restore <backup>` to pick another and `/trmt wear undo` to take it back. This
mod's own world records, the heal clock and spawn grants, are put back from the newest backup as the world opens when
they are missing. A restore fills only chunks whose wear is missing or damaged, never overwrites newer wear, and heals
what it puts back by the time since the backup; a backup is taken just before it, so Undo restore puts things as they
were. The settings screen's Restore a backup lists every backup, newest first, with its date, how many chunks it holds
and what restoring it would change. `general.wearBackups` (on), `general.wearBackupsKept` (5) and
`general.wearBackupDiskMb` (256) are its other settings; past either limit the oldest go, never the newest, the one
taken before a mod update, or, for seven days of play, the one an undo stands on. Undo restore pressed while a
restore is still being read waits, and runs as soon as the restore starts.

*Changes: every edition.*

**Faithful Mode.** One switch at the top of the presets, `presets.faithful`, wears and heals grass, dirt, sand, leaves
and plants as milkucha's The Roads More Travelled does, by its own numbers read from its own jars: grass in ten stages,
dirt in four, sand in five, grass and dirt never sinking and sand sinking to six pixels; a player's step, a ridden step
and a step on a lead each with its own weight, and a share of each step spread to the squares ahead and beside; each
stage healing on its own count of days, faster for a square on its own, with worn dirt healing into grass. Trampled tall
grass becomes short grass, bone meal mends one stage of grass or dirt, and from 1.20.1 a brush mends worn sand. Earned
wear is kept, at the same fraction of the other run, when the switch is turned either way. On a server the server's
switch decides. Every figure it uses has a setting of its own under `faithful`.

*Changes: every edition.*

**Use your TRMT settings.** Where The Roads More Travelled's own `trmt.json` is in this mod's config folder, the presets
tab offers a row that turns Faithful Mode on with that file's numbers, as one step that can be undone, and lists anything
it could not match. `/trmt reload` looks for the file again.

*Changes: every edition.*

**Worlds made with The Roads More Travelled convert as they load.** Open a world made with the original mod's 0.5.1,
without the original installed, and each of its worn blocks becomes the plain grass, dirt, coarse dirt or sand it was
worn from, keeping its wear at the matching gradation, a part of the world at a time as it loads. Sunk sand is drawn
sunk. Worn dirt becomes worn grass unless `conversion.dirtBecomesGrass` is off, and `conversion.enabled` turns the whole
of it off; both are on a new Conversion tab and are the server's. The first operator or host to join is told once in
chat, with a reminder to keep a copy of the world from before, and `/trmt status` gives the count. The original's
lightness effect and its two potions are not carried: the effect is dropped and the potions load with no potion in
them.
With the original installed, nothing converts. The guide is
[`docs/CONVERTED-WORLDS.md`](https://github.com/Xeptix/TRMTR/blob/master/docs/CONVERTED-WORLDS.md).

*Changes: 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**Another wear mod installed alongside is named once.** This mod never takes a block of The Roads More Travelled's own
into any family. With the original installed too, on 1.20.1, 1.21.1 and 26.1.2, the first operator or host is told once
that its worn blocks are left to it; with Worn Path installed, on 1.21.1, 26.1.2 and 26.2, that both mods wear grass and
how to leave grass to Worn Path. Nothing is switched off.

*Changes: 1.20.1, 1.21.1, 26.1.2 and 26.2.*

**A developer API, trmtr-api 1.0.0.** A mod, a resource pack or a data pack can now tell this mod which family a block
belongs to, how hard it wears and what mends it, what a block's wear looks like, up to sixteen hand-drawn stages of it,
which shape it wears in and whether it sinks, and how hard a mob wears the ground, in data files of format 1 that need no
code. They are read from mod jars, resource packs and `config/trmtr/` in every edition, and from data packs from 1.16.5.
A Java API, `com.trmtgtnh:trmtr-api`, a compile-only jar the same in every edition, adds listeners before and after
wear, rules for ground and wearers, questions about any square, actions on it and a hook for drawing a mod's own worn
blocks. `/trmt data` says where a block's data came from. The API is MIT-licensed, documented with its deprecation
policy, and comes with an example mod and an example pack for every edition. A plugin is loaded after the data files
are read and before the mod first works out which block is in which family, on every loader, so what it registers in
code is in the first block atlas.

*Changes: every edition.*

**A pushed or pulled block takes its wear with it.** A piston moving worn ground carries its wear, reinforcement,
ward, pin and path light to where the block lands, and leaves nothing behind.

*Changes: every edition.*

**A player rejoining a world no longer wears the ground under them** when the world takes long to load. The square an
arrival is spared from now waits for the client to answer where it was put.

*Changes: every edition.*

**A covered rut stands full height.** A worn square with a solid block on it is now drawn and stood on at full height,
on the server and on every client alike, where its collision could stay sunk under the block and leave a hidden
half-block hollow. Its rut comes back when the block is taken away, and its wear and its healing are untouched.
`general.hideWearUnderBlocks` now decides only whether a covered block shows its worn texture, never its depth.

*Changes: every edition.*

**A line between worn blocks is gone on 1.12.2.** A row of worn blocks could show a line one texel wide where a block
edge fell on a row of pixel centres and drew the neighbouring picture in the atlas. Worn faces in every edition now keep
their texture a thirty-second of a texel inside their own picture.

*Changes: every edition.*

**Sunk see-through worn blocks no longer show dark sides over their neighbours on 1.12.2.** A row of worn blocks drawn
see-through, as worn Chisel waterstone is, could show the hidden sides of its sunk blocks dark over the tops in front of
them, after the camera had moved and then stood still. The see-through faces near the camera are now sorted again for
where it stands.

*Changes: 1.12.2.*

**GT New Horizons 2.9.0 no longer stops after the main menu** (issue #3). Its Angelica gives every block texture a
16-pixel border, which made the worn textures push the block atlas to 32768 pixels square, and JourneyMap stops when it
copies an atlas that large. Under Angelica this mod's worn pictures now take a border of their own, set by
`client.angelicaWearGutter`: Automatic, the default, takes the widest border at which every surface, pattern and wear
stage still fits inside the block atlas, or none where nothing wider fits, and says in the log which it chose and why.
The settings screen offers it as a dropdown under the client tab's new Advanced heading: Automatic; Automatic, at
least 2 pixels, which chooses the same way but gives up wear patterns and then stages before it goes below 2 pixels;
or a fixed 1, 2, 4, 8 or 16 pixels. Where a border is kept, patterns give way first and then stages, and only where
not every surface fits at it even at one pattern and one stage is a narrower border taken, which the log says. Every
edition shows the setting, and only 1.7.10 under Angelica uses it. In GT New Horizons 2.9.0 as it ships, Automatic takes 4 pixels and keeps all
four patterns and all eighty wear stages; the border is what keeps a worn picture's edges clean at a distance. Packs
without Angelica's border, earlier GT New Horizons among them, are unchanged.

*Changes: 1.7.10.*

**A large pack no longer stops at loading with "Unable to fit" on 1.7.10's own stitcher.** Vanilla 1.7.10's texture
stitcher fills at most half of the largest square the graphics card allows, and the worn pictures were planned as if
it filled nearly all of it. They are now planned to what it packs, so GT New Horizons 2.9.0 with lwjgl3ify's STB
stitching off, a large pack with `client.largerAtlas` on, and a large pack on a card whose largest texture is 8192
pixels all load, giving up patterns first where the room is short. OptiFine's stitcher, which fills the whole square,
and FastCraft's own packer, which can fill as little as half of it, are held to what each was measured to pack, and
under OptiFine the atlas is now measured rather than taken as half full.

*Changes: 1.7.10.*

**Under FastCraft, worn ground shows its wear.** FastCraft packs the block atlas with a packer of its own in place of
the game's stitcher, and the worn pictures were composed only on the way to the game's stitcher, so with FastCraft
installed none was composed and no ground showed any wear however far it was walked. They are now composed before
FastCraft packs, as they are before the game's own stitcher.

*Changes: 1.7.10.*

**A very large pack keeps its wear stages.** Where the block atlas cannot hold every worn picture, a pack now gives up
patterns first, then stages, never a surface's own look, and a family's one shared look only as the last resort. Up to
a tenth of the stages may draw their neighbour's picture around the middle of the run first, so all four patterns stay
and every stage still counts. A picture that is the same as another is stored once in every edition, which leaves more
room.

*Changes: every edition.*

**A mod that answers block questions with its own sounds no longer stops the game at startup** (issue #2). Sorting
blocks into families asked every block what sound it makes while the block textures were first built, before such a
mod was ready; Dungeon's Delight was one. That sorting now waits until the game has finished starting, and the worn
textures are built once more straight after.

*Changes: 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**A recipe viewer's search no longer reaches for the font** (issue #1). A tooltip of this mod's asked for from a
background thread, as EMI's search index does, now keeps its text whole, where it logged errors.

*Changes: 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**Natural ground first, and a higher ceiling for textured surfaces.** When a pack has more faces than the atlas has room
for, vanilla's own ground now takes its places first. `surfaces.maxTexturedSurfaces` defaults to 2048 from 1024, and a
settings file still at the old default moves once and says so.

*Changes: every edition.*

**Fixes for crashes beside other mods.** On 26.1.2 and 26.2 Forge, 0.9.228 stopped at startup beside any mod that adds
blocks; that is fixed there and on 26.3 Forge. On 1.12.2 the mod no longer requires MixinBooter where a pack starts Mixin
0.8 or newer itself, as RLCraft does, so RLCraft starts with it; a game whose Mixin is older than 0.8 is stopped with a
screen saying so. Beside Alfheim, as in Enigmatica 2 Expert, 1.12.2 no longer crashes at startup, and models that
VintageFix or StellarCore leave unlinkable are passed over. On Fabric from 1.16.5, beside Biome Makeover, the game no
longer crashes, and no other mod changing how a block's friction, a snow layer, a stair, a cactus or sugar cane is read
can stop the game.

*Changes: 1.12.2, 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**Holding a chunk tamper no longer strips reinforcement.** It now acts once for each press, however long the button is
held and however the client stalls.

*Changes: 1.12.2, 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**A half-typed pair in a list setting is no longer written.** A pair left as `grass=,80` or `dirt=` broke restoring a
preset partway through; only whole entries are written now, and a half one already in a file is passed over with one
warning.

*Changes: every edition.*

**Golem targets and chunk tamper targets from 1.12.2 worlds are kept** when the world is opened on 1.16.5 or later,
read under their new names.

*Changes: 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**Leaf blocks are leaves again.** Detection had run before tags were bound and written tagged leaf blocks into the
vegetation list; it now waits for them, and those lines are taken out once.

*Changes: 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**Lighting on worn slabs and stairs.** A worn slab is lit by the sky light of the slab it covers, where it had kept the
dark it started with. On Fabric, smooth lighting no longer darkens the front of a worn stair's nearest step from its
first gradation. Under Sodium and its forks, the side faces next to a sunk square are drawn, where the sky could show
through them: a redraw now reaches the block across a chunk edge, as the game's own does. Under Sodium 0.5 and later,
from 1.20.1, worn ground painted while its section was still having its first build is drawn once that build is done,
where it stayed plain until something else rebuilt the section, as could happen on joining a world. A worn stair is
lit and shaded as the real stair it covers is, on Fabric, Forge and NeoForge, with Sodium or without: on Fabric its
riser and lower step had drawn without shading, and on 26.1.2, 26.2 and 26.3 black under Sodium on Fabric and darker
than the real stair's under Sodium on NeoForge.

*Changes: 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**Other fixes.** A resource reload during a wear rebuild finishes. Steps while wading or under a carpet or snow layer,
and the sniffer digging, sound like the worn ground on Fabric rather than gravel. Shift-crafting a tamper on Fabric
gives its advancement. The lesson quests of the FTB Quests chapter on 1.21.1 and 26.x take only the right book. Water
shows as water in the fluid picker on 26.x. On 1.20.1 and 1.21.1 the wear table editor's look picker hides the card
beneath it, where the card's words showed through its rows. On 1.21.1 and 26.x the Cloth Config settings screen draws
its dark dirt behind every setting, and the guide, the tamper, the snapshot screen, the wear editor and the settings
screen's questions dim the world behind them, where the world showed through. On 1.21.1 and 26.x the game's "Saving
world" no longer shows over the settings screen's Done button when the settings are opened from play.

*Changes: 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**The Wear Table's legend is shown whole.** The line under the table explaining the bar was cut short, and the column
key and the green/red line sat between Back and Edit at the screen's bottom edge, where the chat and the hotbar draw.
They now have a band of their own at the foot of the table, each sentence wrapped to its width, and the table scrolls
for the rows the band takes.

*Changes: every edition.*

**The quick demonstrations lay every block the mod rules on.** `/trmt demonstrate quick=` left out the vanilla blocks
this mod's own families files place, among them stairs, clay, obsidian and soul sand, and said "Left out N
surfaces a data file or a plugin brought" in a game with no data file. They are laid now; only another mod's files, a
pack or the config folder leave a block out of them.

*Changes: every edition.*

**Canvas draws every block from its own place in the atlas.** With more sprites in the block atlas than the card's
largest texture is tall, 32768 on most cards, Canvas could not upload the texture it finds each sprite by and drew every
block as smeared stripes. With Canvas installed the worn pictures are now held to what Canvas can index, and give way as
they do when the atlas is full: a tenth of the wear stages share pictures first, then a pattern rotation goes, then
stages, and a block's own colors last. The log says what was held back and why.

*Changes: 1.16.5 Fabric.*

**Canvas on 1.20.1 draws blocks right after the wear pictures are rebuilt.** Canvas remembered where each picture sat
in the block atlas from before the rebuild, so a world opened after one, or a setting changed that rebuilds them, drew
blocks black or with another block's picture, and could stop the game. Under Canvas the pictures are now rebuilt with
a full resource reload, as under OptiFine, and Canvas is handed the atlas's new layout each time.

*Changes: 1.20.1 Fabric.*

**A golem pen's chests always stand in pairs**, the second empty when the first holds everything, and each pair faces
out onto its own apron: the tool pair towards the sign, the healing pair away from it.

*Changes: every edition.*

**A worn block takes the tint of the block it covers.** Where the covered block's model colors its top at a tint slot
other than the first, as TerraFirmaCraft's grass does, the worn square is now colored at that slot, where it showed the
grey of the block's stored picture.

*Changes: 1.12.2, 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**Distant Horizons draws worn paths in far terrain.** Beyond your own view distance, worn ground shows in its worn
color on Distant Horizons' far terrain, and turns off with the overlay. Tested with Distant Horizons 3.3.3, and 3.3.4 on
26.3.

*Changes: 1.12.2, 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**Footsteps, seasons and other mods' ground.** Presence Footsteps hears worn ground as the ground it is, never gravel.
With Serene Seasons, worn snow and ice are mended by snow only while it is really snowing. Dynamic Surroundings lays its
footprints on worn squares on 1.21.1. Countered's Terrain Slabs' worn slab hillsides wear at half depth, with the plants
on them coming down with the slab. A worn lawn wall under the Better Grass family's look no longer draws grey. Oh The
Biomes We've Gone, Regions Unexplored, Nature's Spirit, Terrestria, Grass Overhaul and TerraFirmaCraft each have their
ground named in shipped data files, and TerraFirmaCraft's worn grass keeps its green.

*Changes: every edition.*

**Covered faces are hidden under vanilla's renderer.** From 1.16.5, a block face a worn square covers is no longer
drawn when the game draws with its own renderer: a tenth fewer faces. Sodium, Embeddium, Canvas and OptiFine are
unchanged.

*Changes: 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**The settings screen's Advanced fold shows only the families your pack holds.**

*Changes: every edition.*

**A family's hover in the settings screen lies over the Surfaces icons beside it**, where on 1.7.10 and 1.12.2 those
icons were drawn over it.

*Changes: 1.7.10 and 1.12.2.*

**Every Surfaces icon in the settings screen shows its family.** Flesh, taint, cloud and, before 1.19, sculk show the
first block of them your pack holds, and otherwise rotten flesh, mycelium, white wool and obsidian, where they showed
an empty square. Leaves and vegetation show oak leaves and a poppy, where they showed dirt. A family's wear look
pictures and its page's band are painted on the same block, so flesh, taint and cloud show their looks on the block
your pack holds.

*Changes: every edition.*

**A server can set its players' own settings.** A new `clientrules.rules` list in the server's settings file names
any client setting with a value and `force` or `suggest`: `client.glowingWear = false force`. A forced setting is held
at the server's value while a player is connected and shows locked in their settings menu, marked set by this server;
a suggested one is applied when they join and stays theirs to change, for that visit. Every setting under `client`
can be listed, as can `presets.quality` and each family's `wearPattern`, `classicWear` and `wearStrength`. A player
is told in one line at join how many of their settings the server sets. Nothing is written to a player's own file,
and leaving gives every setting back; a setting that rebuilds the wear pictures is applied with one rebuild at join.
`/trmt clientrules list`, `set`, `clear`, `clearall` and `copy` change the list while the server runs and send it to
everyone online; `copy` makes an operator's own current settings the server's list in one step. A player on an older
release keeps their own settings, and nothing is set on a single-player or LAN host's own game.

*Changes: every edition.*

**The server's rules carry a new version, 3.** A client of this release on an older server, or an older client on a
server of this release, is told so in one line in the chat.

*Changes: every edition.*

## 0.9.228 - 2026-10-27

**1.21.1 is a release, and 26.1.2, 26.2 and 26.3 are betas.** The 1.21.1 jars and store files carry no stage from this
release, and the nine 26.x ones `-beta` where they carried `-alpha`. 1.20.1 stays a release.

*Changes: 1.21.1, 26.1.2, 26.2 and 26.3.*

**A settings screen of this mod's own in every edition, and Cloth Config optional everywhere.** Every jar opens its own
screen by default: tabs and sub-tabs, a search, sliders drawn as wearing ground, number fields that show their range
and refuse what is out of it, dropdowns for every chooser with a line on each choice and a picture where one helps,
undo and reset, and the presets saying what they change. Block, item, mob, fluid and dimension lists are edited with
pickers that show each one's picture - a fluid in its own color, a dimension by its ground - and a name nothing in the
game answers to is shown red, with the reason, as a warning only. A long hover shows the rest while Shift is held. A color opens a picker whose preview uses the game's own color math. A setting the server's
rules hold reads "set by this server". Each hover ends with one line giving its range and default, and a decimal reads
as written (0.2, where it showed 0.20000000298023224); long figures already in a settings file are tidied on its next
save. A button on the screen switches to the other one - Forge's own on 1.7.10 and 1.12.2, Cloth's where Cloth Config
is installed - and back, and the choice is remembered; both list every category. The screen opens from a small button
just right of the Options screen's top row (`client.optionsButton`, on), from a key (unbound until you set one), with
`/trmt config`, and from the mod list. No jar requires Cloth Config any more. On 1.7.10 the settings file and Forge's
own screen list each page in the order the settings were written, as every other edition does.

*Changes: every edition.*

**Which creatures wear the ground, by group.** Four switches under `multipliers` - `fromHostileMobs`,
`fromPassiveMobs`, `fromVillagers` and `fromCustom`, the mobs list - each group with its own multiplier (0.25, 0.25 and
1.0 of a player's step), and a cap per chunk for players and for each group, off until set, at 8 once on. A mob the
list names counts at its own number in place of its group's, and a mob named at 0 never wears, whatever the switches
say. A settings file from an earlier release is read into the switches so the ground wears exactly as it did; a new
file, or a reset to default, has all four on and the list empty. A mob carrying a player does not wear by itself - the
rider's mounted step is what counts - and the Golem of Ways never wears the ground, on a lead or loose. The magic
tamper's add button says when the line it writes counts only once `fromCustom` is on, and a settings file set aside as
broken is reported with where the old mob list is kept.

*Changes: every edition.*

**Blast wear reaches further, and the crater is worn.** A blast now wears the ground 2 to 5 blocks past the blocks it
destroys, falling off along a curve with a ragged edge, and the ground it lays bare - the crater's floor and walls - is
worn too, hardest at the middle. The blast's own destruction is unchanged. `explosionStrength` defaults to 168 in a new
settings file; a file that already holds 140 keeps it. Every edition reads a blast's strength through its own game's
accessor, and 1.7.10, which read it doubled, reads it as the others do.

*Changes: every edition.*

**The square a player arrives on is not worn by arriving.** Joining a world, a teleport or a change of dimension put the
player's first step down on the square they appeared on, so a player who logged out on a path wore it again each visit.
The arrival ends at the first step off that square, or after 2 seconds, so a jump on the spot later still counts.

*Changes: every edition.*

**Deep snow, as on 1.7.10.** A full snow drift no longer shelters the ground beneath it from wear on 1.16.5 and later, as
it never did on 1.7.10 and 1.12.2. `weather.fullSnowDriftsSolid` (off) makes a full drift shelter it in every edition.

*Changes: every edition.*

**A snow layer or a carpet on a worn stair keeps the stair from settling**, where it could sink into it.

*Changes: every edition.*

**The harder Golem guide asks for dirt where Extra Utilities' compressed cobblestone is missing**, where the recipe lost
its earth and came out cheaper than the plain one.

*Changes: every edition.*

**A newer client on an older server is told so**, in one line in the chat, as an older client already was.

*Changes: every edition.*

**The update check asks for this game's own file first**, read from the game that is running, with the whole file
behind it. A version file may mark a fix critical from the build that carried it, so a jar that already has the fix is
not told of it again.

*Changes: every edition.*

**The snapshot tool opens its screen only when asked**, not after every capture or apply, and says "up to half a
minute" where some editions said "a moment".

*Changes: every edition.*

**`fluid:` payments pay on Forge from 1.21.1.** Forge from 1.21.1 answers no fluid for any item through the call this
mod asked, so every `fluid:` repair or reinforcement entry paid nothing on those jars. It now asks the item itself, and
Forge's own bucket wrapper for a bucket.

*Changes: 1.21.1 Forge, 26.1.2 Forge, 26.2 Forge and 26.3 Forge.*

**On 1.21.1 Forge before 52.0.20 this mod's recipes are made.** Those Forge builds - the one OptiFine for 1.21.1 needs
among them - ship no `c:` material tags, which this jar waited for before building any recipe, so no tamper, guide or
draught could be crafted there. It now reads Forge's own `forge:` tags where the `c:` ones are missing.

*Changes: 1.21.1 Forge.*

**On Fabric a `fluid:` payment reads Fabric's fluid storage**, so a mod's tank or bucket that holds a bucket's worth
pays, as on Forge, where only a vanilla bucket paid.

*Changes: 1.16.5 Fabric, 1.20.1 Fabric, 1.21.1 Fabric, 26.1.2 Fabric, 26.2 Fabric and 26.3 Fabric.*

**On 1.7.10 a water bottle no longer pays a bucket of water.** Forge 1.7.10 registers it as holding 1000 mB, so a
`fluid:` payment took one bottle for a bucket; a container whose empty form is a glass bottle now pays nothing, as in
every other edition.

*Changes: 1.7.10.*

**Older loaders start the game.** The 1.16.5, 1.20.1 and 1.21.1 Fabric jars crashed at startup on the Fabric Loader
builds before 0.19.5 whose bundled MixinExtras could not read how this mod's jar was compiled - 0.17.2 to 0.19.4 among
those played, and 0.16.3 too on 1.16.5 - and so did 26.1.2 NeoForge on NeoForge before 26.1.2.114. 1.21.1 NeoForge
never reached a world on NeoForge 21.1.68 to 21.1.180. Each was this mod's own fault, and is fixed in the jar. Each
jar's declared loader range is now the oldest build it was played on: Forge 36.0.42 on 1.16.5, 47.0.34 on 1.20.1 and
52.0.0 on 1.21.1; NeoForge 21.1.1, 26.1.2.71, 26.2.0.57 and 26.3.0.76; Fabric Loader 0.11.1, 0.14.22, 0.16.1, 0.19.1
and 0.19.4 from 1.16.5 to 26.2, and 0.19.5 on 26.3. The oldest Fabric API each Fabric jar takes is the oldest played:
0.30.0 on 1.16.5, which the Options screen's button needs, 0.86.0 on 1.20.1, 0.102.0 on 1.21.1, 0.145.4 on 26.1.2,
0.152.1 on 26.2 and 0.160.5 on 26.3.

*Changes: 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**The 26.x Fabric jars warn of an old Fabric API**, as every other Fabric jar does. Fabric API answers to `fabric-api`
alone on these games, and the jars asked for it as `fabric`, so they never found it.

*Changes: 26.1.2 Fabric, 26.2 Fabric and 26.3 Fabric.*

**Advancements follow the switches.** With achievements off, or the golem or its upgrades turned off, the advancements
for them are not loaded, as 1.7.10 leaves them off its page, rather than standing with nothing to earn.

*Changes: 1.12.2, 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**A switch written as anything but true or false reads as its default**, and the file is written back with it, where it
read as off.

*Changes: 1.12.2, 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**On NeoForge a plant asks the block a worn square covers whether it can grow there**, as on Forge and Fabric.

*Changes: 1.21.1 NeoForge, 26.1.2 NeoForge, 26.2 NeoForge and 26.3 NeoForge.*

**An invisible Golem of Ways draws faint, as on 1.7.10**, where it drew solid.

*Changes: 1.16.5, 1.20.1 and 1.21.1.*

**The wear editor's look picker draws a whole face below sixteen pixels**, smaller, where it drew a corner of it.

*Changes: 1.16.5, 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3.*

**On 1.21.1 a book trade from a data pack never offers this mod's enchantments while they are switched off**, on
whichever villager rolls it, as the librarian's own trades already did.

*Changes: 1.21.1.*

**On 26.3 this mod's recipes reach a recipe viewer on Fabric**, and `/recipe` offers them again.

*Changes: 26.3.*

**Snow and carpet over a rut settle under every renderer on 26.x**, lowered in the block's model.

*Changes: 26.1.2, 26.2 and 26.3.*

**On 26.x Fabric, sunk ground under Fabric's own renderer is lit by its height**, where a sunk top drew nearly black.

*Changes: 26.1.2 Fabric, 26.2 Fabric and 26.3 Fabric.*

**A crater's walls draw at the brightness every other renderer gives them** under
Canvas on 1.16.5 and 1.20.1, and under Fabric's own renderer and NeoForge's on 26.3. Those renderers took a worn square
as open to light when they shaded the corners beside it, so the walls of a crater drew at about half the brightness of
the same pit's walls under any other renderer.

*Changes: 1.16.5 Fabric, 1.20.1 Fabric, 26.3 Fabric and 26.3 NeoForge.*

**On 1.7.10, worn ground keeps its own block when the server resends part of a chunk** - after an explosion, or any
sixty-odd changes in one chunk. Worn grass could come back as another mod's block: in a pack with Chisel, the rim of a
crater turned into Chisel's pink valentines blocks. A worn square is drawn with blocks of this mod's numbered above
255, and the game kept their high bits under the grass the server sent.

*Changes: 1.7.10.*

**Via Romana**: where it is installed, a worn path becomes a road it can chart once its squares draw as bare path
(`integration.viaRomanaRoadGradation`, the server's value deciding on a server), a charted road heals at half speed
(`viaRomanaRoadHealing`, 0 never), and a fast trip may wear the road it travels by one step a square
(`viaRomanaTripWear`, off). A worn cobbled road still counts as a road. Via Romana charts a road from the squares around
it, so a walked path charts once about two squares of its width show as path; its own quality threshold is the setting
for narrower ones.

*Changes: 1.20.1 and 1.21.1.*

## 0.9.227 - 2026-10-20

**Minecraft 26.1.2, 26.2 and 26.3, on NeoForge, Forge and Fabric, as alphas.** The same mod as the other editions,
held to the 1.7.10 edition rule for rule, in nine new jars. Cloth Config is optional on all of them: without it the mod
shows a settings screen of its own, laid out as Cloth's is. A world brought up from the game before keeps its wear, and
a Golem of Ways what it carries and the upgrade fitted to it. It draws under Sodium with Iris on 26.1.2 and 26.2
NeoForge and on every Fabric jar; Jade, WTHIT and The One Probe show each square's wear where each has a build, The One
Probe on Fabric too from 26.2; and JourneyMap and Xaero's Minimap draw it. They are alphas because they are the first
builds for these versions.

*Changes: 26.1.2, 26.2 and 26.3.*

**1.20.1 is a release and 1.21.1 a beta.** Their jars and store files carry no stage and `-beta` from this release.

*Changes: 1.20.1 and 1.21.1.*

**A world from before 1.18 keeps its golems when opened in 1.20.1 or 1.21.1.** Minecraft's own 1.18 chunk upgrade
drops a chunk's whole list of creatures when one of them is a mod's, so a Golem of Ways - and everything beside it -
was lost the first time a newer game opened the world. The list is kept and put back, each vanilla creature upgraded by
the game itself. And a golem's tools from 1.12.2 keep their wear in 1.16.5 and later, read through the game's own
upgrade of a stored item.

*Changes: 1.16.5, 1.20.1 and 1.21.1.*

**On 1.21.1 NeoForge a client works out worn ground under its server's block numbering.** Joining a server with a
different list of mods left the client reading wear under its own numbers, so it could wear and draw the wrong modded
ground.

*Changes: 1.21.1 NeoForge.*

**On 1.20.1 and 1.21.1 Forge, worn ice slides and a worn square's dust is the ground's own**, as on every other loader;
Forge from 1.20.1 asks a block's friction and dust under names this mod did not answer.

*Changes: 1.20.1 Forge and 1.21.1 Forge.*

**`/trmt version`, for any player.** This jar's build, the newest build for it as the server last found, and each
required mod's version against what it needs. Every other `/trmt` command stays an operator's, and the Commands guide
says so.

*Changes: every edition.*

**The update check reads further, and has a second address.** From this release a jar reads the whole version file
and, when the usual address does not answer, the file attached to the newest release on GitHub. The file now keeps every
line an older jar reads in the part it reads, so every jar released so far still hears of updates. A player of a beta
or alpha edition is now told when a required mod is too old, as a release edition's is.

*Changes: every edition.*

**The tooltip mods' settings name this mod's switch "Worn ground"**, where they showed a raw key.

*Changes: 1.12.2, 1.16.5, 1.20.1 and 1.21.1.*

**On 1.16.5, Jade and WTHIT name a worn square for the block it covers**, with that block's mod, as Waila does on
1.7.10. And on 1.20.1 and 1.21.1 WTHIT's harvest line names the covered block's tool.

*Changes: 1.16.5, 1.20.1 and 1.21.1.*

**The tamper screen no longer stacks a new set of buttons each time its mode is cycled**, so "Wear as" sets the family
shown and the Wayfarer's level button works in every mode. Back from the Wear Table returns to the settings screen with
its edits, and the one setting that needs a restart says so.

*Changes: 1.16.5, 1.20.1 and 1.21.1.*

**Wear reaches every chunk a player can see**, out to 32; it stopped at 21 after `/trmt enable`, a reload or wear
switched back on. And leaving a world no longer applies the old server's last wear to the next one.

*Changes: 1.12.2, 1.16.5, 1.20.1 and 1.21.1.*

**The advancements come in 1.7.10's order**: reading a guide or building a golem no longer awards Ground Underfoot,
and The Whole Shelf needs all four books. On 1.21.1 the tampers take Unbreaking and Mending.

*Changes: 1.12.2, 1.16.5, 1.20.1 and 1.21.1.*

**A worn block on worn ground covers it again**, the guide books are held as books, the golem's screen dims the world
behind it and names the stack under the pointer, and the golem keeps its surplus out of smokers, blast furnaces and the
crafter.

*Changes: 1.12.2, 1.16.5, 1.20.1 and 1.21.1.*

**Smaller fixes.** 1.20.1's jars name 1.20.1's resource pack format; 1.20.1 and 1.21.1 Fabric send a tamper's
left-click once, where a stray click on reinforced ground took a level; a 1.16.5 Fabric dedicated server sends this
mod's lines in words; `/trmt golem` and the server log name players and items in words; a second `/trmt reload` of a
damaged settings file no longer resets what it could not read; `/trmt version` on a Forge server no longer asks for
Cloth Config; `/trmt demonstrate` clears to the world's top on 1.20.1 and 1.21.1; and 1.12.2 no longer reports its
quest chapter missing after loading it.

*Changes: 1.12.2, 1.16.5, 1.20.1 and 1.21.1.*

**The test rig** carries one worn world from 1.12.2 to 26.3, every square, golem and tamper read back at each step, on
every loader of each newer game, and plays four new areas in every edition: a multiplayer walk, every setting saved and read back, wear healed over thirty
days against the engine's own arithmetic, and the golem and every screen photographed. And every jar released so far is
kept and asked to read each new version file before a release goes out.

*Changes: no edition - the test rig.*

## 0.9.226 - 2026-10-14

**Minecraft 1.21.1, on NeoForge, Forge and Fabric, as an alpha.** The same mod as the other editions, held to the 1.7.10
edition rule for rule, in three new jars: NeoForge 21.1 and Forge 52 with Cloth Config, and Fabric with Fabric API and
Cloth Config. A world brought up from 1.20.1 keeps its wear, and a Golem of Ways what it carries and the upgrade fitted
to it. It draws under Sodium with Iris and under Embeddium on NeoForge, under OptiFine on Forge, and under Sodium with
Iris on Fabric, and under a shader pack worn ground keeps the covered block's shader material through Iris; Jade, WTHIT
and The One Probe show each square's wear, JourneyMap, Xaero's Minimap and World Map, FTB Chunks and VoxelMap Updated
draw it, the blocks Rechiseled adds on all three loaders, and Chisel Reborn and Chipped on NeoForge and Fabric, wear
with the ground they are made of, and GregTech CEu Modern turns on `integration.gtnhEnhanced` on NeoForge. The quest
chapter is written for FTB Quests on NeoForge and Fabric, its rewards paid in
vanilla stand-ins. It is an alpha because it is the first build for this version.

*Changes: 1.21.1.*

**1.20.1 is a beta.** Its jars and store files carry `-beta` from this release.

*Changes: 1.20.1.*

**The stout upgrade doubles a golem's health** on 1.16.5 and 1.20.1, sixty to a hundred and twenty, as the guide says
and 1.7.10 and 1.12.2 do; those editions carried the modifier as one point added. A golem already fitted is fitted
again the next time it is asked.

*Changes: 1.16.5 and 1.20.1.*

**Jade and WTHIT name a worn square for the block it covers** on 1.20.1, with that block's mod, as Waila does on 1.7.10;
they had named it "Worn Ground", from this mod. WTHIT shows each square's wear on Forge and Jade on Fabric, as each
already did on the other loader.

*Changes: 1.20.1.*

**Under OptiFine, two worn windows side by side hide the face between them** on 1.16.5 and 1.20.1, as they do under
every other renderer; it drew as a blue sheet. And on 1.20.1 a settled snow layer's step is kept under OptiFine again:
the fix written for 1.16.5's OptiFine stood down under 1.20.1's.

*Changes: 1.16.5 and 1.20.1.*

**A machine no longer wears ground as a player would on 1.20.1 Fabric.** A Create deployer, a turtle or anything else
acting through Fabric API's fake player is now treated as the machine it is, as on Forge. And the Fabric jar's start
line names Minecraft 1.20.1; it said 1.16.5.

*Changes: 1.20.1 Fabric.*

**The log says when the culling hooks never ran** on 1.16.5 and 1.20.1, as 1.7.10's does: every hook that keeps a
settled block's step face is bound without a requirement, so one that fails to bind would otherwise say nothing.

*Changes: 1.16.5 and 1.20.1.*

**The 1.7.10 quest chapter is written again whenever it changes**, not only when the version or a setting does: the
book's stamp carries the chapter itself, as the other editions' do.

*Changes: 1.7.10.*

## 0.9.225 - 2026-10-14

**Minecraft 1.20.1, on Forge and Fabric, as an alpha.** The same mod as the other editions, held to the 1.7.10 edition
rule for rule, in two new jars: Forge 47 with Cloth Config, and Fabric with Fabric API 0.86.0 or newer and Cloth Config.
A world brought up from 1.16.5 keeps its wear. It draws under Embeddium with Oculus and under OptiFine on Forge, and under Sodium with Indium and Iris,
under Canvas and under OptiFine through OptiFabric on Fabric, and under a shader pack worn ground keeps the covered
block's shader material through Oculus, Iris and OptiFine; Jade on Forge and WTHIT on Fabric show each square's wear, JourneyMap and
Xaero's Minimap draw it, the blocks Rechiseled, Chisel Reborn and Chipped add wear with the ground they are made of, and
GregTech CEu Modern turns on `integration.gtnhEnhanced`. The quest chapter is written for FTB Quests on both loaders,
its rewards paid in vanilla stand-ins, since GT New Horizons' loot bags and HarvestCraft's food have no 1.20.1
build. It is an alpha because it is the first build for this version.

*Changes: 1.20.1.*

**A worn world opens again on 1.16.5 Fabric.** From 0.9.222 a chunk arriving with wear saved in it is caught up on the
healing it was owed while it was away, and on Fabric that catch-up asked the level for the very chunk that was still
arriving - so opening a world with worn ground near where you stand hung at "Preparing spawn area". The catch-up now
works on the chunk it is handed. Forge was not caught by it, and has the same change.

*Changes: 1.16.5 Fabric and 1.16.5 Forge.*

**The Golem of Ways and the two tampers have their plain names** on 1.12.2 and 1.16.5, the ones 1.7.10 gives them,
where the game asks for a name with no item in hand: the statistics screen, and the chunk tamper with graded icons off.

*Changes: 1.12.2 and 1.16.5.*

**The quest chapter pays in vanilla items where a pack has not got GT New Horizons' own.** Written into a pack with
`integration.gtnhEnhanced` on, the chapter's rewards are GT New Horizons' loot bags and HarvestCraft's food, and a
pack without them went unpaid until the finale. Now a Steam bag is paid as 4 iron ingots and 8 coal and an LV bag as
2 gold ingots and a diamond, each times the bags it was; a food choice offers bread, cooked beef or baked potato; and
the finale's bags become 4 diamonds. A chapter already written is written again.

*Changes: 1.12.2 and 1.20.1.*

## 0.9.224 - 2026-10-13

**A tamper's left-click works on 1.16.5 Fabric.** Fabric API for 1.16 kept the click on the client, so wearing a square
in and sneak-clicking to mend one did nothing on Fabric in any earlier release. The click is now sent on to the server,
where a claim mod that refuses it, Flan among them, is still asked first.

*Changes: 1.16.5 Fabric.*

**Worn ground follows what the texture sheet draws** on 1.16.5. The worn pictures were built from texture files read
before the sheet was stitched, so a block texture another mod makes in memory drew its family's vanilla art when worn, a
runtime texture larger than sixteen pixels drew at sixteen, and a texture rewritten after loading showed its plain file.
Each worn picture is now checked against the finished sheet and built again from it where they differ. And the second
rebuild of the wear pictures in a session draws worn ground: in 0.9.223 it drew none until the game was restarted.

*Changes: 1.16.5.*

**The One Probe's lines follow your own settings** on 1.12.2 and 1.16.5 Forge: a client setting of their own,
`client.probeLines`, turns this mod's lines off, and the overlay's hide key hides them too. The client tells the server
what it wants shown in its hello, after everything an older server reads, so 0.9.224 and 0.9.223 still play together.

*Changes: 1.12.2 and 1.16.5 Forge.*

**Matched to 1.7.10** on 1.12.2 and 1.16.5: the Golem of Ways holds its tool as 1.7.10 does, at its size and its angle, and JourneyMap is handed
this mod's colors back every five seconds, as 1.7.10 does. Where JourneyMap had put its own back meanwhile, the ground
around you is mapped again, because worn ground it drew in between kept its stand-in's plain grey for good - worn
Botania dry grass and nether wart block among it. On 1.16.5 Fabric, Canvas lights sunk ground by its height, as the
other renderers do. And each Wear Table row starts on its family's plain block - grass on the grass row, sand on the
sand row - where it had started on whichever block the game listed first: dried kelp, or concrete powder.

*Changes: 1.12.2 and 1.16.5.*

**The quest chapter reaches 1.12.2's BetterQuesting.** That version keeps a pack's whole default book in
`config/betterquesting/DefaultQuests.json` and never read the chapter, written only in the shape GT New Horizons uses.
Where a pack has that file, the chapter is now merged into it - this mod's own chapter alone, numbered after the pack's
quests, the file copied beside itself as `DefaultQuests.json.trmt-backup` first - and its rewards name only items the
pack has.

*Changes: 1.12.2.*

**The Wear Table's stripes show** on every edition: the row stripes and the wear editor's cell boxes were drawn on 1.7.10
and 1.12.2 just under the transparency the screen throws away, and the setting that shows stripes everywhere now reaches
the cost bar, the plot and the tamper's bands as well.

*Changes: every edition.*

**Settings.** A reinforcement list still exactly at the old default gains this edition's concrete, as a new settings
file has it: GregTech's and the game's on 1.12.2, every item tagged `forge:concrete` and the sixteen colors on 1.16.5,
and on Fabric also every item tagged `c:concrete`. A list you have edited is left alone.

*Changes: 1.12.2 and 1.16.5.*

## 0.9.223 - 2026-10-11

**Snow or carpet lying in a worn rut can be aimed at and broken.** When the ground under a snow layer or a carpet wears
and sinks, the cover settles with it, and its outline and the shape the crosshair hits now come down with it too, so
what you see is what you click. The outline is only lowered together with the shape it surrounds, so it never sits
below something the crosshair still finds above it.

*Changes: every edition.*

**Worn ground takes the color of the block it covers** on 1.12.2 and 1.16.5, as on 1.7.10: on its top, its fringe and
its sides, so worn sand, stone or a modded turf no longer picks up the biome's grass green. The dust from breaking,
hitting and running across a worn square is the worn ground's own picture.

*Changes: 1.12.2 and 1.16.5.*

**Worn stairs behave as stairs** on 1.12.2 and 1.16.5: an unworn stair beside a worn one turns its corner and two worn
stairs join, and on 1.16.5 light passes a worn stair's open half as it does a stair's.

*Changes: 1.12.2 and 1.16.5.*

**The One Probe shows what the block tooltips show** on 1.12.2 and 1.16.5 Forge: a worn square, a reinforced or warded
block, a path light and the Golem of Ways. Jade's harvest line on 1.16.5 names the tool the block a worn square covers
needs.

*Changes: 1.12.2 and 1.16.5 Forge.*

**1.16.5's settings screen matches 1.7.10's.** Done saves on the server's thread and says once a visit when the server
has overridden your edit; the headings are 1.7.10's, in its order; gradations and rotations slide; and the block and
mob lists draw their icons. The snapshot screen asks the server before it opens.

*Changes: 1.16.5.*

**Small ghost differences matched to 1.7.10** on 1.12.2 and 1.16.5: a worn square's faces are as solid as the covered
block's, so torches and supported blocks stand on them as they would; a neighbour hides its face against a worn square
as 1.7.10 decides; a mend that does not fit on the texture sheet draws the grass side; and two worn grass windows of
one kind share their pane. On 1.16.5, worn blue ice is as slippery as blue ice, and bamboo, chorus and saplings stand on
worn ground wherever they would on the block beneath.

*Changes: 1.12.2 and 1.16.5.*

**On 1.7.10, grass that stood short keeps its lawn** while its square has not sunk, as the ports draw it, and two whole
grass windows of one kind share the face between them.

*Changes: 1.7.10.*

**Servers and clients speak a newer protocol.** A doubled slab now wears with its family whatever that family's slabs
switch says, as on 1.7.10, which needed the surface table to say so; a server on this version tells a player on an
older one, in chat, to update. The server also decides whether covers settle on worn ground and how far a chunk tamper
reaches, so a server's rules hold for everyone on it. The magic tamper on 1.12.2 stops a mob by its registry name, so
stopping a skeleton stops it alone.

*Changes: every edition.*

**Settings.** On 1.12.2 and 1.16.5 a settings file that will not read is set aside as `.errored` and the game starts on
fresh settings, as 1.7.10 does. Each edition's own concrete pays for reinforcing out of the box: GregTech's and the
game's on 1.12.2, every item tagged `forge:concrete` and the sixteen colors on 1.16.5, with an existing settings file
keeping its own list. Settings that do nothing on an edition say so in their own descriptions, and on 1.16.5 the
dimension list takes a dimension's name, so a modded dimension can be listed.

*Changes: 1.12.2 and 1.16.5.*

**Changing your wear look on 1.16.5** rebuilds the block pictures and models only, not every sound, language and
texture, except under OptiFine, which keeps the whole reload.

*Changes: 1.16.5.*

**Changing your wear look on 1.12.2 in a large pack** no longer draws water, lava and items with other
blocks' pictures until resources were reloaded: the rebuild now refreshes the item and fluid pictures as well as the blocks'.

*Changes: 1.12.2.*

**Turf with no earth of its own shows its wear from the first step.** A worn lawn shows the earth under it through
its top, and a block that draws its top's own colors underneath - in GT New Horizons, Natura's topiary grass, Et
Futurum's nether wart block and target and GalaxySpace's Barnarda C dirt among them, the game's own nether wart
block on 1.12.2 and 1.16.5, and on 1.16.5 its warped wart block, target and dried kelp - showed nothing until the
ground sank. It now shows its own earth wearing through from its first gradation, and keeps its own colors as the
ground sinks. Every lawn with earth of its own is unchanged.

*Changes: every edition.*

**Worn grass wears into its own earth.** Lawns shared worn pictures whenever they drew the same top, so where a
modded grass drew vanilla's grass top on an earth of its own - Biomes O' Plenty's loamy grass, in GT New Horizons -
worn vanilla grass sank into that earth, darker and greyer than dirt, from 0.9.216 on; on 1.12.2 beside Biomes O'
Plenty it showed no wear at all until it sank. Lawns now share them only over the same earth, so each wears into
its own.

*Changes: every edition.*

**Sunk ground is lit by its depth.** Where the game's own lighting draws worn ground - on 1.7.10, on 1.16.5 Forge
without Rubidium or Embeddium, and with OptiFine on any Forge edition - a worn square that had sunk was shaded as
though it lay at the bottom of its block, so a shallow rut drew as dark as the deepest and a path one block wide
looked like a trench. It is now lit by how far it has sunk, as Forge's light pipeline and the Sodium-family
renderers already lit it: a shallow rut stands in nearly the light of the ground beside it, and a deep one darkens
by degrees.

*Changes: 1.7.10, 1.12.2 and 1.16.5 Forge.*

**A snapshot build says so.** Once a session, on joining a world, a player running a snapshot is told it is one,
asked to report problems on the Discord, and thanked for being an early access member. Releases say nothing.

*Changes: every edition.*

**The demonstrate yard's lower courses** are laid as what a turf becomes when covered, so no square of them turns to
dirt at random and a platform's side looks the same every time.

*Changes: every edition.*

**The Wear Table shows each block as it is.** Its rows drew every detected block as that block's first variant, so in a
pack with Chisel the cobble, nether and ice rows showed the missing-texture square, and a cobblestone slab showed as a
smooth stone one. Each block is now drawn as its own first variant that wears as that row's surface.

*Changes: 1.7.10 and 1.12.2.*

## 0.9.222 - 2026-10-10

**The 1.12.2 golem no longer crashes the server when it has no tool.** An unarmed golem - one just built, or set down
from an egg, or whose last tamper broke - handed the game an empty hand the wrong way every tick, and the server threw.
Shift-clicking a golem's storage could throw on both later editions too. A golem keeps its free slots and hands the
game what it expects.

*Changes: 1.12.2 and 1.16.5.*

**Wear survives saving on 1.16.5 Fabric.** The mod let go of the world's wear as the server began to stop, before its
last save, so every chunk that final save wrote went out without its wear. It now lets go once the world is saved,
as Forge and the older editions always did.

*Changes: 1.16.5 Fabric.*

**A golem can be built on 1.16.5.** Its body is named in the settings the way 1.7.10 names it, and 1.16.5 had renamed
stone bricks, so no golem could be built without a mod that supplied the old name. A 1.7.10 block name in the
settings now reads as the block it became. A head hung on a wall builds one too, as it does on 1.7.10, and the golem
defends a villager from a monster round a corner rather than only one in sight.

*Changes: 1.16.5.*

**Villagers wear paths on 1.16.5 out of the box.** The mob list ships as `Villager` in every edition, and 1.16.5 asked
for mobs by their registry name, so nothing in the list ever matched. A mob written the 1.7.10 way is now read as the
mob it became - every kind of it where later versions split one, so `Skeleton` counts wither skeletons and
`EntityHorse` every horse - on 1.12.2 as well.

*Changes: 1.12.2 and 1.16.5.*

**Bone meal mends worn ground on 1.12.2 and 1.16.5**, as it always has on 1.7.10: a scattered patch, a block of the
ground a handful while the cost is on, spent only when something was mended.

*Changes: 1.12.2 and 1.16.5.*

**Ground under a carpet wears, snowed lawns look right, and worn sides draw their own picture** on the later editions:
a carpet stands a sixteenth high from 1.8 on, so steps on it were never counted; a worn lawn's underside under snow,
grass that has sunk, and a modded turf with its own snowy side now draw as on 1.7.10, and a side slides only where it
is the block's own side picture.

*Changes: 1.12.2 and 1.16.5.*

**A chunk's wear is forgotten when it leaves.** The client kept a chunk's worn squares and lights after the chunk
unloaded, and kept every dimension's after a change of dimension, so a road healed while you were away came back
painted, and one dimension's roads appeared on another's ground at the same coordinates.

*Changes: 1.12.2 and 1.16.5.*

**1.16.5 catches a chunk up when it loads**, healing what it was owed while it was away, as the older editions do;
until now it healed only when the sweep reached it, and a step on it first threw that healing away. A machine block
from a Forge mod is never treated as ground, and vanilla's plants are vegetation again.

*Changes: 1.16.5.*

**Tampers on a dedicated server's clients show their real grade on 1.16.5**, rather than all reading as iron; on Fabric
the hand tamper lasts as its grade says; an enchanting table offers the three unlocks on a chunk tamper, and on Fabric
no longer on a pickaxe.

*Changes: 1.16.5.*

**Blasts, landings and the golem wear nothing in a dimension the list rules out**, as walking and the tamper never
did. With the mod switched off a chunk that loads is no longer healed. A placement is heard after every other mod, so
a protection mod that refuses it leaves a worn square's record - and a golem's blocks - where they were. The chunk
tamper's pin answers to `tamperCanPin`, its steps to `chunkTamperMaxSteps`, and one broken mid-use leaves the hand.
The magic tamper's "wear as" now holds when it moves a block to an earlier family. `/trmtnotice` typed alone answers
instead of failing.

*Changes: every edition.*

**Settings read as Forge reads them.** On the later editions a number typed outside its range is held to the range,
as 1.7.10's Forge holds it; the file keeps what you typed.

*Changes: 1.12.2 and 1.16.5.*

**Finds and costs.** On 1.12.2 all three unlock books turn up in chests again, not only the reinforcing one, and
vanilla's dungeon, mineshaft, desert and mansion chests no longer hand them out. A loot category written twice doubles
the Wayfarer's odds there, as the setting says. A worn block with no item form is never priced as Air. On 1.16.5
vanilla's chests no longer hand out an unlock book either, trodden turf sheds a seed as often as it should, and a
machine's tamper earns no experience to mend itself with; on Fabric a ward keeps every mob off, the ocelot included.

*Changes: 1.12.2 and 1.16.5.*

**`/trmt` answers only you on 1.16.5**, rather than copying every reply to every operator online, and it answers you
whatever the command-feedback rule says. The demonstrate pens hand out turf rather than tufts of grass, their signs
face the row, their fences join and their chests are one double chest.

*Changes: 1.16.5.*

**A placed block takes its record back only as the same block on 1.16.5**: a top slab where a worn bottom slab stood,
or a log laid on its side, no longer takes the old wear.

*Changes: 1.16.5.*

**An advancement comes with what it hangs from**, as 1.7.10's achievements do - crafting a Reinforcing book also
gives the three before it - and none is awarded with `general.achievements` off.

*Changes: 1.12.2 and 1.16.5.*

**The mod list says whose work this is built on**, with the licence and the notice, on 1.12.2 and both 1.16.5 loaders
as on 1.7.10; and the mod logs under its name on every edition.

*Changes: 1.12.2 and 1.16.5.*

**Words.** Two setting descriptions said what the mod does not do: path light keeps no mob from spawning, and a wear
drop is rolled once per wearing. Every long dash in the source is a plain hyphen.

*Changes: every edition.*

**A worn square sounds, slides and breaks like its ground** on 1.12.2 and 1.16.5, as on 1.7.10: worn sand crunches
and worn ice still slides; it breaks as fast as the block it covers, with that block's hardness; a sapling, cactus or
reed stays planted on worn ground; and its dust is the ground's color, not a lawn's.

*Changes: 1.12.2 and 1.16.5.*

**Worn ground keeps up with what the server sends.** A chunk arriving is painted as soon as its blocks are in, and the
block you dig or build against keeps its wear rather than flashing back to plain ground until the next look; a square
the server clears tells a minimap too. A square with no wear picture of its own draws its own ground, not dirt. On
1.16.5 a worn window's top hides under a window above it, worn lava keeps its pace, and the stairs, fences, walls and
panes beside worn ground keep their shape. A chunk tamper held in the off hand opens its settings without also mending
or pinning.

*Changes: 1.12.2 and 1.16.5.*

**Worn stairs and worn ice look as they do on 1.7.10.** On 1.12.2 and 1.16.5 a worn stair keeps the faces a stair
keeps, its sides no longer show earth or a lawn's fringe, it takes its block's own color, and it is lit like 1.7.10's,
from the brightest light around it; on 1.12.2 the water under worn clear ice is no brighter than under the ice beside
it.

*Changes: 1.12.2 and 1.16.5.*

**Maps show what worn ground has become.** On 1.12.2 and 1.16.5 a minimap or a map item now draws a worn square as the
material it has worn into - a lawn worn through reads as earth - still darkened so a road shows. JourneyMap draws a
square it cannot color from the block beneath it rather than plain grey, fades worn ground toward the ground it is
becoming, and says in the log whether the desire-path highlight is working. On 1.7.10 that last line now prints, and
the warning it answers no longer fires while JourneyMap is asking.

*Changes: every edition.*

**Worn ground survives a change of dimension, and bone meal stays in one hand.** On 1.12.2 and 1.16.5 the paths around
where you arrive in another dimension no longer vanish now and then until you walk away and back, and no old
dimension's square turns up in the new one. Bone meal on a worn path no longer also uses whatever is in your off hand -
a torch or a block was placed against the path on every click. Raising the Wayfarer's loot weight from nought takes
effect without a restart, and a golem's storage slot holding an item from a removed mod is free again.

*Changes: 1.12.2 and 1.16.5.*

**A path light goes out on every screen when its ground goes.** A light lost with its worn square - healed over by the
sweep, broken, or trampled away - stayed glowing on every client that had seen it until the chunk unloaded; now it goes
out at once, and comes back with the block if the same block is put back in time.

*Changes: every edition.*

**Settings and tools say what they did.** The snapshot tool no longer announces a side as loaded when putting it back
failed. `/trmt enable` and `/trmt disable` keep the master switch's help text in the file. A config pushed by an
operator into a LAN game leaves the host's own wear looks and its hiding of wear under blocks alone, as it already left
the client settings. The Wayfarer's Tamper says which mode it is set to, as the chunk tamper does. The Commands guide's
pages say what the commands do. On 1.16.5 `/trmtnotice` answers any words with its usage line rather than the game's
error, and offers no words as you type, as on the other editions.

*Changes: every edition.*

**Development.** The spec checklist - every rule 1.7.10 keeps, cited to its line and marked for each edition - is
written, twenty files of it, and is how the next ports will be held to this one.

*Changes: no edition - the development tree.*

## 0.9.221 - 2026-10-09

**The update notice speaks only of releases that change your own jar.** Every edition takes the new number with
every release, so until now a 1.7.10 player was told to update for a release that changed only 1.16.5. From this
release the version file says, for each jar, the newest release that changed it, and you are told only when one of
those is newer than yours - pointed at the newest release, which carries it. A release that changes nothing in your
jar is one line in the server's log; `general.updateNoticeReleases` set to `all` tells you of every release instead.
A release can mark itself critical for a jar, with a reason - a crash, world data, a broken feature - and anyone
skipping past it is told so ("It includes a critical fix (a crash) from 0.9.218"). A release can also give the chat
one short sentence of what it does. Every word shown is this mod's own: the version file supplies version numbers,
one of three reasons, and a sentence held to fifty characters of plain text with no address in it. Jars from before
this release read the file as they always did, and hear of every release.

*Changes: every edition.*

**The update notice reads easily, and can be quieted.** A headline with the new version in gold and yours in gray,
and under it one thing to a line - the critical fix, what is new, where to get it, the Discord with its invite on a
line of its own, and last, links to silence that one update or turn update notices off. Each asks you to confirm in
the chat, acts for you alone, and is remembered by the server; `/trmtnotice on` turns them back on. A server that
stays up tells everyone who can update again every eight hours, reading the version file afresh each time. Every
line fits the chat's width, so none breaks in the middle of a link.

*Changes: every edition.*

**A required mod older than this one wants is warned about.** UniMixins on 1.7.10, MixinBooter on 1.12.2, Cloth
Config and Fabric API on 1.16.5: the version file gives each a minimum and a recommended version, and whoever can
update the game is told when theirs is older - which version to get, and where to ask for help. The minimums are the
oldest that were run in game with this release, up to five years back: UniMixins 0.1.11, MixinBooter 8.0, Cloth
Config 4.11.26 on Forge and 4.14.54 on Fabric, and Fabric API 0.29.4. MixinBooter 7.0 and older carry a Mixin too old
for any of this mod's mixins to apply. What the mod is built against is what it recommends. This is the softer line
above the loaders' own floors, and it can move without a new release of this mod.

*Changes: every edition.*

**Older Cloth Config is enough on 1.16.5.** The Fabric jar asked for 4.17.132, which Modrinth does not carry - its
newest for 1.16.5 is 4.17.101 - so a player who took Cloth Config from there could not start the game, and the Forge
jar asked for 4.17. They now take 4.14.54 on Fabric, the oldest for 1.16.5 there, and 4.11.26 on Forge, the most
downloaded. Every class and method this mod uses from Cloth Config is in both, checked one by one, and the whole
in-game test ran on each.

*Changes: 1.16.5.*

**Crash reports and errors say where to take them.** Every crash report carries a line under this mod's name: if
the crash names TRMT or com.trmtgtnh, report it at the GitHub issues page, in the Discord's #mc-bug-reports or
#mc-help, or as a reply on the mod's release post. The first error this mod logs in a session is followed by the
same. Read in a crash made on purpose in every edition.

*Changes: every edition.*

**Worn Chisel liquid moves wherever you can see it.** A worn lavastone or waterstone picture carries its own copy of
the lava or water, so every one that moves is an upload of its own, and until now the atlas asked all of them every
tick and let the same 256 move - so worn liquid in view could stand still. A worn picture now moves while it is on
the ground near you, every one, in step with the unworn block beside it, and nothing else on the atlas is redrawn:
on GT New Horizons with Chisel, 212 pictures in view moved ten frames a second each for about six milliseconds a
second, where 5,440 had been asking.

*Changes: 1.7.10 and 1.12.2.*

**Under OptiFine on 1.16.5, a snow layer's side at a rut's step is drawn.** OptiFine decides which faces to draw
from what the two blocks are, not where they stand, so the step between two snow layers at different heights was
left open and a line of the ground showed. Its face test now keeps that step, on the OptiFine it was written for;
another OptiFine draws as OptiFine does and the log says so.

*Changes: 1.16.5.*

**The name is TRMT: Reimagined**, with its colon, in the mod list, the achievement page, the settings and every
document.

*Changes: every edition.*

**Test rig.** The harness can crash a game on purpose to read its crash report, the update notice is photographed
in five more variants, and each second of a run says what the moving layers cost.

*Changes: no edition - the test rig.*

## 0.9.220 - 2026-10-08

**Chisel on 1.12.2 wears as it does on 1.7.10.**

- **Worn lavastone and waterstone show their lava and water**, with the water drawn through the carving's
  open gaps: each gap is left genuinely open, the carved stone stays solid, and the faces behind a worn
  square are drawn so there is something to see through it.
- **Every Chisel carving wears its own pixels**, and so do most 1.12.2 mods' blocks: the mod now reads a
  block's texture from the model Forge built for it, where it had fallen back to the family's stock
  texture, and the liquid is only ever painted into a block's own pixels. Chisel's waterstone and ice wear
  as ground at all, where they had been passed over.
- **All six of Chisel's lava and water stones** are named in `client.innerLayerTextures` by default; a list
  an earlier release wrote, holding the two names it shipped, is given the other four once.
- **All of their lava and water can move.** `client.innerLayerAnimationBudgetMb` is 128 megabytes by
  default on 1.12.2: Chisel's sixty-four lava and water faces hold about 79 at the shipped settings and 101
  with the larger atlas below, and 64, the default everywhere else, kept eight of them still. A config from
  an earlier release that still holds 64 is raised once; a figure you chose is kept.
- **No shell lift on 1.12.2.** On 1.7.10 the carved stone is lifted a hair clear of the liquid, because a
  renderer there makes the two flicker against each other. Photographed close up, worn and unworn, 1.12.2
  shows no flicker - Chisel draws the two as one model - so its two lift settings say they do nothing on
  that edition, and on 1.16.5, whose Chisel has no lava or water stones.

**The block atlas stitches in under a second where it took minutes.** The game's own stitcher places each
texture by searching every filled part of the atlas from the top, and never remembers which parts are
full, so it slows with the square of the number of textures - unnoticeable while they are all one size,
not once they are not. Wearing Chisel's carvings at their own size put four sizes of texture into the
1.12.2 atlas, and the stitch took nearly three minutes. The stitcher now skips any part of the atlas that
has already turned away a texture at least as large, in every edition and on both 1.16.5 loaders; that
pack loads its textures in about eleven seconds, and GT: New Horizons with Chisel on 1.7.10 stitches
111,486 textures in under two. Every texture lands where the game would have put it, short of one the game
would have laid over others, which goes somewhere free instead. The end of every stitch says in the log
what it took.

**Worn ground under OptiFabric keeps the shader material of the block it covers**, on 1.16.5 Fabric, as it
already did under OptiFine, Oculus, Iris and Canvas. 0.9.219 said this was out of reach; it was not.

**1.16.5:**

- **Snow lies on worn ground, and ground wears under snow, carpets and slabs.** Every snow layer, carpet,
  slab and fence counted as a solid cube, so the ground under them was taken as covered and never wore,
  and snow could not stay on a worn square: it found nothing there to rest on. Under Canvas, snow and
  carpet on a rut now come down with it as under every other renderer: Canvas asks whether a block has an
  offset before it asks where to draw it, and snow and carpet said they had none, so they had stood at the
  road's height since 0.9.219 brought them down everywhere else.
- **Worn ground with something see-through behind it is drawn through**, as on 1.7.10: a block given a
  see-through layer in `client.innerLayerTextures` shows it through its gaps once worn, lit from the
  brightest light around it. On Forge a modded block's worn ground is drawn in the block's own render
  pass, where it was always drawn as solid.
- **The wear textures load faster.** The game reads its textures on six threads, and every one of them ran
  the mod's texture pass at once, building most textures twice; it runs once now, on up to eight threads
  as on 1.7.10, and writes each picture in memory rather than through a temporary file - 22,407 pictures
  in about five seconds instead of nineteen. Under OptiFabric the mod loads in half the time.
- **The atlas is measured** before the wear is planned into it, as on 1.7.10, rather than assumed half
  full, and the end of every stitch says what went into it.

**1.12.2:** the end of every stitch says what went to the stitcher against what was planned, as on
1.7.10 - it had been carried over and never called.

**Worn shapes on 1.12.2 and 1.16.5 follow 1.7.10 exactly:** how deep a rut is drawn, the outline you see
when you look at worn ground, which blocks wear as slabs, and how snow rests on a worn block.

**Every edition:**

- **An early build is told when its release is out.** A build handed out before its release - named like
  `0.9.220-snapshot.4`, or `-early.2` - is told, like a release, when the release it was made for is out,
  and never about an older one. Builds held at a stage - an alpha, a beta, a nightly - are read the same
  way. A build marked bad tells its players so, and names the build to use instead.
- **A larger block atlas, if you ask for it.** `client.largerAtlas`, off by default, lets the wear use an
  atlas up to 16384 pixels square where your graphics card says it can address one, for a pack whose
  faces will not all fit an 8192 square at full detail - Chisel on 1.12.2 drew every ramp at 62 of its 80
  gradations without it. A 16384 atlas takes four times the video memory, and the game builds it without
  checking the card accepted it, so a card that cannot hold one draws every block black; the setting's
  description says so.
- **Worn ground keyed on what is behind it.** Two blocks with the same face and different layers behind
  them had shared one set of worn pictures, so one wore the other's liquid. Found by Chisel on 1.12.2, and
  fixed in every edition.
- **"Color", never "colour".** `/trmt mapcolour` is now `/trmt mapcolor`, and the desire-path color you set
  is carried over to the setting's new name, `client.desirePathColor`.

## 0.9.219 - 2026-10-07

**You are told when a newer release is out.** Whoever can update a copy of the mod - the owner of a
single-player world, the host of a LAN game, a server's operators - is told as they join, in one chat
line with links to the CurseForge and Modrinth pages. It reads one small file from this repository once
per launch, sends nothing but the request itself, and is never shown to anybody who could not act on it.
`general.updateNotice` is `operators` by default; `everyone` tells every player, privately, and `off`
tells nobody and never asks. A server that does not ask says why, in one line of its log. Every edition,
both 1.16.5 loaders.

**1.12.2 and 1.16.5 were checked under OptiFine, Oculus, Iris, Canvas and OptiFabric, and fixed where
they fell short.** Each pack loader was photographed under Complementary Reimagined and Sildurs Vibrant,
beside the same renderer without a pack, and again after the pack was turned off mid-session - which
is where 1.12.2 under OptiFine once crashed. Canvas draws through its own pipeline and was photographed
under that.

- **Worn ground keeps its shader material under OptiFine** on 1.12.2 and on 1.16.5 Forge, as it already
  did under Oculus and Iris, and under **Canvas** on 1.16.5 Fabric as the covered block's FREX material.
  A worn path keeps the shine, sway or reflection the pack gives the block it covers while it still shows
  that block, and takes the earth's once it has worn through. Under **OptiFabric** that one thing is out
  of reach: OptiFabric defines OptiFine's classes after every mod's hooks have been prepared, so none can
  bind to them, and a worn square draws with the pack's default material rather than its block's.
  Nothing else about it differs.
- **Embeddium** with Oculus on 1.16.5 Forge, Canvas, and OptiFabric on 1.16.5 Fabric are now all
  photographed with every release. None of them, and no shader loader at all, is ever required.
- **Turning the pack off mid-session under OptiFabric could crash the game**, in Fabric's own renderer,
  which copied each worn square at a size OptiFine had changed while the pack was on. Under OptiFabric
  each corner is handed over on its own now, read at whatever size OptiFine gives it.

**A 1.16.5 Fabric dedicated server with the mod crashed on its first tick**, from 0.9.217 on. Building
its recipes called a method Fabric keeps on the client only - a dedicated server's copy of the game does
not have it - and single player and every client have it, so nothing but a real Fabric server could
show it. It runs now, and every call the mod makes is checked against the game's own client-only marks:
two more were found and moved, one of them in how config snapshots are saved on a Fabric server.

**1.16.5 lit worn ground wrongly in three ways.**

- **Under Rubidium, Embeddium and Canvas the second demonstration yard drew darker the deeper it was
  worn.** The server sends light in packets of its own, and each one replaced the client's light for its
  sections with the server's - which lights the real block standing there, not the hollow the client
  draws. Sunk squares are now lit again when the server's light lands, and when a column is painted
  ahead of its light.
- **A worn stair drew its riser black on Forge**, and **worn ice stopped all light**, so a path worn
  across a frozen lake darkened the water under it. A worn square that has not sunk now stops light
  exactly as the block it covers does, not as a whole block of earth.

**Worn ground that has not sunk shades the corners beside it, on both ports, as the block it covers
does** - so the edge of a rut is shaded toward the step, as on 1.7.10. Both had answered that worn ground
shades nothing at all, and sunk ground beside an unsunken square drew evenly lit. Vanilla's renderer and
OptiFine draw that shade as 1.7.10 does. Forge's own light pipeline on 1.12.2, and Rubidium, Embeddium,
Sodium and Fabric's Indigo on 1.16.5, blend a shallow face's shade by its depth, so there the edge is
softer - as it is for a vanilla path beside a full block.

**With JourneyMap 6 on 1.12.2, none of the mod's mixins loaded.** JourneyMap 6 brings a Mixin of its own,
which starts before MixinBooter, and MixinBooter then reads no other mod's list of mixins. Snow and carpet
stayed up off worn ground, a chunk the server rewrote was not repainted at once, librarians sold no wear
books, OptiFine's shader material went unclaimed - and nothing said so. A small loading plugin now
registers them itself when that happens, and the log says if they still did not apply.

**1.12.2's worn ice hid what was behind it.** A worn ice square let the real ice under it and the worn
squares beside it leave off every face they shared with it, so ice read as one thin pane with whatever
stood beyond showing through. It is drawn through as ice is now, and stops only the light ice stops.

**The two ports caught up with 1.7.10 in the places nobody had looked.**

- **Golems of Ways are built from their blocks and a head again** on both: the builder had been ported
  and was never called.
- **Leaving a server hands everything back.** A server's own rules - its decay mode, switches and family
  numbers - stayed in force into the next world you opened on 1.16.5, because leaving never read your own
  settings back. Joining now carries a server's rules out in full, and leaving undoes them, on both.
- **Snow and carpet on a rut are drawn down with it**, where only the footing had come down.
- **A client with the mod can join a server without it**, on both, as on 1.7.10.
- **Frosted ice is not ground.** Frost Walker lays it and the game melts it; counted as ice, it laid a
  demonstration platform that melted and poured off the yard.
- **Messages the mod speaks from the client reach you on 1.16.5** - every one was being dropped - and the
  in-game guide no longer tells a Fabric player the mod runs on Forge alone.
- **On 1.16.5 the demonstration's roads, its golem pens and JourneyMap's color for worn grass used the
  grass plant and the snow layer** where they meant the grass block and the snow block.
- **Moved block ids rebuild the surface table** on both, and the moving layers behind worn Chisel stone
  move again on 1.12.2.
- **The demonstration lays its stairs rising east**, as 1.7.10's does, on both.

**On 1.7.10 nothing else changed.** The update notice is this edition's whole difference from 0.9.218.

## 0.9.218 - 2026-10-07

**Worn grass draws correctly under OptiFine, on 1.7.10.** With OptiFine installed, the side of a worn
grass block came out an even olive green, with none of the thin green fringe along its top edge,
where plain 1.7.10 and [Angelica](https://github.com/GTNewHorizons/Angelica) draw brown earth with
that strip laid over it. OptiFine is the renderer most people on that version run, and the fault had
been in every release. It was two faults, one hidden under the other.

A grass block's sides are drawn untinted with a separately tinted fringe laid over them, and both
halves of that are decided inside the renderer, not by the block. Vanilla recognises grass by name -
the name of its top texture for the tint, the name of the side texture for the fringe. OptiFine
compares against vanilla's own block and vanilla's own texture instead, object for object. This mod
was answering the first comparison in one of the three methods a block is drawn through, so with
smooth lighting on, which is the default, the tint landed on the earth; and it was not answering the
second at all, so the earth wall of worn grass was never given its fringe. Both are answered now,
wherever OptiFine asks them - and never where Better Grass asks whether to paint a side over with
grass, so with Better Grass on a worn wall still shows its earth.

The top of a worn square keeps its wear and its biome tint, and nothing changes on any other renderer.

**Nothing else changed.** 1.12.2 and 1.16.5 draw through baked models, never reach the renderer
either fault lived in, and differ from 0.9.217 only in the version they report.

## 0.9.217 - 2026-10-06

**A third edition: Minecraft 1.16.5, on Forge and on Fabric.** One codebase, two jars, and the same
mod as the other two - the same behaviour, the same numbers, the same settings file. Everything the
1.7.10 edition does, this one does, except where the game itself has changed underneath it; every one
of those is named in [`docs/COMPATIBILITY.md`](docs/COMPATIBILITY.md).

It needs [Cloth Config](https://github.com/shedaniel/cloth-config) on both loaders, [Fabric API](https://github.com/FabricMC/fabric-api) on Fabric, and
[Mod Menu](https://github.com/TerraformersMC/ModMenu) if you want to reach the settings screen there. Nothing else.

**Worn ground is drawn under Rubidium, on 1.16.5 Forge.** The 1.16.5 edition told its ghost block
which square it was drawing through one door only, and [Rubidium](https://github.com/Asek3/Rubidium)
meshes chunks itself without ever opening that door - so with it installed every worn square drew
nothing at all. Because a ghost *replaces* the ground in your client's copy of the world rather than
covering it, nothing is not a missing path: it is a rectangular pit with the sky visible through one
edge. It now answers Forge's own per-block model-data hook, which Rubidium does ask, and **no renderer
can make a hole again**: told nothing, both loaders draw the plain block, which is what the 1.12.2
edition has always done. Found by driving the game with Rubidium and Oculus installed, which no
development run has.

**Three settings show their names on 1.16.5.** `showErosion`, `overlayDistanceChunks` and
`perSurfaceTextures` carry human names, the translations shipped with the edition, and its settings
screen - which is Cloth's rather than Forge's - never looked them up. They read "Show erosion" where
the other two editions read "Show worn paths".

**A log line can no longer grow without limit.** Three lines in every edition handed a whole
collection to the log, which on a large pack is a string long enough to exhaust the heap building it;
the 1.16.5 edition died that way at startup. Each now prints a sample and says how many it stood for.

**A road is visible on a map again, on 1.12.2 and 1.16.5.** Both of those read one vanilla answer for
a block's map color, out of sixty-four fixed palette entries, so there is no fraction to darken by -
and both had therefore given the darkening up, which left a path showing on a minimap only once it
had worn through into another material. A palette entry can be picked for being darker even though a
color cannot be dimmed, so a worn square now reports the nearest entry to its own color darkened by
`surfaces.mapWearDarkening`. Grass is drawn as dark earth. The road is there; how worn it is cannot be
read off the map, and the setting, the log and the manual all say so.

**Worn ground inherits its shader material on 1.12.2 too.** Under a shader pack a ghost was in
nobody's block-material table, so a worn stone road did not merely lose its polish - it lost every
property the unworn block had and fell back on whatever the pack does with a stranger. It now claims
the block it is covering while it still shows that block's surface, and the earth it has worn into
once it does not, so the shine leaves as the road breaks up rather than the moment somebody walks on
it. It needs a shader loader of the Iris family - **[Angelica](https://github.com/GTNewHorizons/Angelica)** on 1.7.10,
**[Oculus](https://github.com/Asek3/Oculus)** on 1.16.5 Forge, **[Iris](https://github.com/IrisShaders/Iris)** itself on 1.16.5 Fabric - and does nothing without
one or without a shader pack loaded. **On 1.12.2 there is no such loader published**: the seam is
there, no Oculus is released for that version, and Optifine is a different lineage with nothing to
claim. It adds nothing to what any edition requires.

**Fourteen lines of text on 1.12.2 were showing their own keys.** Twelve of them are the whole of a
golem's block tooltip, so looking at one through Hwyla read `trmtgtnh.golem.waila.idle` where it
should have said "Nothing to do here". One was the chunk tamper's settings screen, and one was the
name of a worn square itself. A missing translation is not an error and nothing logs it, so this had
been true for as long as the golem has existed on that version. A test in each edition now reads the
source for every key it asks for and insists the language file has it.

**Worn ground drew as garbage on 1.12.2 under any shader pack, and crashed the game when shaders were
switched off.** It built its quads through Forge's `UnpackedBakedQuad`, which measures its packed
array from the vertex format when it is created and fills it from that same format later - and that
format is shared and can grow. OptiFine grows it when a shader pack loads, so the array was written
past its end: the hollow drew as enormous stretched blades, and toggling shaders mid-session ended in
an `ArrayIndexOutOfBoundsException` while tesselating a worn square. Shaders off was always correct,
which is why it survived this long. The quads are now packed by hand in the layout vanilla's own
blocks use, as the 1.16.5 edition has always done, and a test holds that shape. Found by installing
OptiFine and looking.

The 1.7.10 jar is unchanged in this release. The number moves because a release is one number across
every edition.

---

### On Minecraft 1.16.5, which is new

- **Both loaders from one codebase.** A shared module holds the mod; a Forge module and a Fabric
  module hold an entry point each. The two jars are built from the same source and behave the same.
- Everything the other editions have: eighty gradations of wear, physical sinking with real
  collision, healing by elapsed world time, weather, snow, bone meal, wearing through into other
  surfaces, all three tampers, reinforcement, warding, path light, the Golem of Ways and its eleven
  upgrades, both draughts, all four guide books, the sixteen advancements, world-gen loot, every
  command, the wear table and its editor, presets and snapshots.
- **Wear textures are generated from each block's own pixels**, as everywhere else: 12,800 of them
  composed as the game loads, into a resource pack of the mod's own.
- The settings screen is built on Cloth Config, because Forge's own was removed after 1.12.2 and
  vanilla has never had one. On Fabric it is reached through Mod Menu.
- Materials are read from item tags rather than the ore dictionary, which no longer exists. The
  settings keep their ore-dictionary spelling and are translated to tags; the Fabric jar ships the
  vanilla tags itself, because nothing on that loader does.
- Advancements rather than achievements, as on 1.12.2: the same sixteen, the same translation keys.

## 0.9.216 - 2026-10-03

**First public release, on Minecraft 1.7.10 and 1.12.2.**

Ground wears into paths along the routes that are actually walked, and grows back once they are not.

Wear is kept as server-side data and painted on the client as ghost blocks. No block is ever written
into the world, so the mod can be switched off for one player, disabled across a server, or deleted
outright without a single square of terrain having changed. That decision is the oldest one here and
everything else is built on it.

Neither edition has been published anywhere before, so there is no list of changes since a previous
release to give. What follows instead is what each of them is, by area. Releases after this one will
be listed above it, as changes since 0.9.216.

Where the two editions cannot behave identically, every case is named in
[`docs/COMPATIBILITY.md`](docs/COMPATIBILITY.md) and in the manual section it belongs to.

Downloads: https://www.curseforge.com/minecraft/mc-mods/trmt-reimagined or https://modrinth.com/mod/trmtr
Source: https://github.com/Xeptix/TRMTR

---

### On Minecraft 1.7.10

#### The ground underfoot

- Worn ground is a hollow rather than a picture: it sinks as it wears, down to half a block, with
  real collision behind a mixin, so the dip that is drawn is the dip that is walked in.
  An item dropped into a rut lies in it, rather than being flung back out by the game's own
  escape from a block it was never inside - which is what made drops hop and skitter on a worn road.
- Eighty gradations of wear per square, each with its own picture, so a road darkens and deepens by
  degrees rather than in jumps. A position keeps its
  depth separately from how worn it looks, so sinking never restarts the wear that earned it.
- A long walk arrives evenly rather than nearly all at once at the end of it, and a long run never
  replays the same eight pictures.
- Ground worn the whole way through gives way, and the rut may then go deeper into what was underneath
 - but never where a sapling or a flower is holding the square, and never at a wear ceiling set
  below the whole run, neither of which touches a flat, barely-worn path.
- Explosions scour the ground they do not destroy, scaled to the blast's force, and a hard landing
  marks what it lands on.
- Snow lying on a path takes the traffic first, layer by layer, and only then does the ground beneath it
  begin to mark.
- Worn stone breaks at the speed the server agrees to. A ghost delegated its hardness to the block beneath
  but answered the harvest question for itself, so ground a pack gates behind a better pickaxe broke three
  times too fast on the client and was put straight back by the server.

#### Surfaces, and the ground beneath them

- Grass, dirt and sand were joined by gravel, stone, cobblestone, snow, ice, netherrack and end stone, each
  a family with its own pace.
- Surfaces are detected across a whole pack by block class, material and name rather than listed by hand,
  and what was detected is written into the config so it can be argued with. Blocks that keep
  state of their own are left alone.
- A road can wear through into what is under it rather than into more of itself, so stone shows cobble,
  then gravel, then the earth it was laid on. Grass losing its cover into the earth
  beneath is how it ships and it takes that earth gradually rather than all at the end, with the
  grass side fringe receding with the top; the longer chain for stone, cobble and gravel
  waits on `general.wearThroughToOtherSurfaces`, which ships off, so out of the box a stone road hollows
  out as stone.
- Slabs, stairs and Chisel's layered blocks are ground too, and wear in their own shapes - a slab half as
  deep for exactly as much traffic, a stair blocking light and collision as the stair it stands in for.
- A block's metadata wears what that metadata is made of, rather than what its neighbour is.
- Worn ground keeps what the block had: its glow, its particles, its footing, its transparency, whatever
  showed through its holes, and its shader material until it has worn through.

#### How worn ground looks

- Every wear texture is generated from the block's own pixels, taken out of the running game's atlas, so a
  modded surface wears in its own colors instead of vanilla's. The authored art was
  decomposed into a reusable per-pixel coverage sequence to make that possible.
- Eleven wear looks, each worked entirely from the block's own pixels, for the surfaces nobody drew art
  for - rubbed, cracked, cracked-and-rubbed and the rest. A picker
  draws each of them on the player's own blocks before a choice is made.
- Textures are composed on every core the machine has, and rebuilt when a wear setting moves
  rather than on the next restart.
- The atlas is planned into the room it actually measured, with each sprite priced at the size it is
  stitched at rather than assumed, and every stitch checked against that plan. Each sprite is
  composed once, at the edge its plan priced, with the border anisotropic filtering wraps round a face
  cropped away instead of drawn into the block.
- Wear pictures are filed by the block itself rather than by the id it happened to carry. Forge moves every
  modded block's id when a world loads and when a client joins a server, so on any world that has outlived
  a change to its mod list a modded block goes on wearing its own pictures.
- A moving inner layer - Chisel's lavastone and waterstone - is budgeted for everything it keeps, not for
  its frames alone, and leaves mipmapping on for the rest of the block atlas while it moves.

#### Recovery

- Healing is lazy: it is worked out from the absolute world clock when a chunk loads, so unloaded ground
  recovers too, and it holds still while nobody is connected - an empty server is not a server whose roads
  grow back.
- Every family has its own recovery time outright, from snow at six in-game days to end stone at four
  hundred, rather than having it derived from what the family cost to wear.
- Rain is a discount on recovery for the earthy families, and there is an opt-in gate that makes a surface
  mend only while precipitation is actually falling on it.
- The heal sweep loses no time to rounding, and never refuses a gradation that is owed
  exactly. It also stopped deleting spawn wards, lights and reinforcement it happened to sweep
  past.

#### Tools

- The hand tamper shapes ground deliberately, with its grades read from config rather than hard-coded.
  The chunk tamper works an area, carrying its grade in the stack. The magic tamper
  edits the rules themselves.
- The Wayfarer's Tamper is the end of the line: its own metal, its own silhouette, a reinforce dial, a flat
  one-material cost, a tiered recipe, and a place in world-gen loot a pack can move - so it is
  findable, earnable and craftable even in a pack that cannot make a diamond chunk tamper.
- Mending costs what it should. Each kind of ground inside a patch pays for itself from material that
  square would take, rather than the whole patch being priced by the block that was clicked; the chunk
  tamper charges by the gradation rather than by the square, so a deep mend costs eight times a shallow
  one; and mending that costs nothing earns no experience, which closed an experience farm.
- Four per-material tampers were retired in favour of three items, each carrying its grade in its own data.
- What a reinforcement costs is named per pack rather than built in, and a container named that way
  hands its empty back through its own rule whether a fluid registry knows about it or not - which is
  what GT New Horizons' two concrete buckets need, and they are named in the default list.

#### The three tamper modes

- **Reinforcement** blast-proofs a block and holds it against feet. It did not, in
  fact, withstand a blast until: the rule, the ceilings and the tooltip all existed and nothing
  asked.
- **Spawn ward** bars hostile or passive mobs from a square.
- **Path light** lights it.
- Each stores its state on the same compact per-position record, each explains itself where somebody is
  asking, each has an achievement and a craftable unlock book rather than a gamble, and each switches off cleanly - including its book, its quest and its achievement.

#### The Golem of Ways

- A keeper that holds a stretch of ground at the level it is set to, rebuilt from the iron golem
  so it reads as one, with per-block orders, a screen that tells the truth, and a home of its own.
- Eleven upgrades - nine that change one thing each, among them Far Ways, Deep, Frugal, Stout, Fierce and
  Settled, and two that carry the whole set: the Unstable All Ways, which is every upgrade and holds none
  of them reliably, and the settled All Ways at Once, which does.
- It carries its tamper rather than merely swinging it, works that tamper by the same rules a player does,
  walks to work it cannot reach, keeps a list of jobs nearest home first, and will not work ground it
  cannot show you.
- It eats what roads are made of, one mouthful at a time, handing the empty container straight back, and
  lays reinforcing material where it is wanted rather than spitting it on the floor. It eats with both arms up and its head dipping to meet them. A dead
  golem gives its contents back whatever the loot rules say.
- Automation may feed it the ground it mends with and nothing else, and take nothing out - a hopper
  gives back its tamper and its fitted upgrade. Its price follows the chunk tamper's in the
  same version, and it remembers ground its stores cannot pay for instead of walking every container again
  each stroke.

#### Plants, cover and trampling

- The plants standing in a route go down with the route, stalks and all, when the ground drops a level
 - but a plant's roots hold the square it stands on, and that square is drawn and walked
  at full height on both sides.
- Trampling wears leaves where they are actually walked on, keeps a tally against a plant that fades at
  healing's own rate rather than being wiped by every sweep, and scales its threshold once instead of twice.
  Both trampling switches ship off, because both destroy real blocks.
- A plant or leaf carrying reinforcement or a spawn ward is never trampled, and keeps what was paid for it.

#### Two draughts

- The Potion of Lightness was carried across with its ingredients intact, made at a bench rather than
  brewed, because 1.7.10 has no brewing API. The Draught of the Heavy Foot is its opposite,
  invented on vanilla's own terms in the same version.
- The two cancel rather than one winning outright, and neither is removed when they overlap.
- A disagreement about an effect id is survivable: the client is told, and carries on.

#### Maps and other mods

- JourneyMap is handed a color that travels toward what the ground is becoming rather than saying it has
  become something else, with an optional desire-path highlight and a depth the player sets.
- Xaero's Minimap shows worn ground, and is told when it changes - it caches every tile it writes and
  nothing here sends a block packet to mark one dirty.
- A path through modded turf stopped reading as a bright green stripe, which it did because that turf's map
  color is green before the biome's tint is applied to it. Gravel and end stone stopped reporting
  the map color of the wrong material.
- Waila reads worn ground and unworn ground alike, showing reinforcement and wards on a square that
  has not yet been stepped on.
- Every integration - Waila, JourneyMap, Xaero's, Angelica/Iris, Chisel, GregTech, Amazing Trophies,
  BetterQuesting - sits behind a check that the other mod is present, and none of their code is linked
  against.

#### Multiplayer and dedicated servers

- A player's subscription follows the rules for as long as they stay connected: `/trmt enable`, a
  reload, or a switch to real ruts reaches everybody already online rather than waiting for them to
  reconnect.
- A client uses its server's surface table, rather than each side building its own out of its own config and
  nothing compared the two, so a client could draw ground the server was not wearing and collide with a
  floor the server did not have. The table travels compressed, is used for the visit only, and is handed
  back on disconnect.
- Geometry and pricing travel with the rules - the depth of a gradation, each family's ceiling, the
  successor lists that decide what a road wears through into, and the switches that gate them.
- Updates go to exactly the players the server has sent that chunk to, ground the server writes over is
  repainted rather than left as it was drawn, and a square a plant is holding is flat on both sides.
- A dedicated server with Chisel starts, `/trmt demonstrate` runs on one, and a `/trmt` command arriving
  from a chat bridge, a web panel or RCon is run on the server thread.

#### Books, achievements, quests and finding the tools

- Four guide books with a reading screen of their own, rebuilt to read as books.
- Sixteen achievements, none of them offered where the feature behind it is switched off.
- Quest and trophy definitions written as BetterQuesting's and Amazing Trophies' own data files rather than
  linked against either, landing where the reader reads and leaving no litter in somebody else's tree.
  The quest chapter follows the feature switches.
- The tools and books turn up while exploring, and optional first-join items go to anyone who has never had
  one rather than only to a fresh spawn.

#### Settings, and the screens that edit them

- Config changes apply without a restart, reach ground that already exists, and show each block's icon
  beside its entry.
- A read-only Wear Table became an editable one, in plain language, with editable header figures, a preview
  of the run it is about to publish, and a hold for the block cycle.
- Per-family cost curves let the price of a gradation change along a run - turf tears at a touch, snow
  packs, ice glazes, dressed stone stays flat - normalised so a run's total never moves. The
  editor quotes a price with the curve it was worked out under, solves against it, and draws all five
  against one datum.
- Five preset choosers give ready-made answers that can still be argued with, and a two-slot
  snapshot tool commits and undoes a whole config. A snapshot survives the server stopping: it is a
  whole config file, a few hundred kilobytes of it, so it is stored as bytes rather than as an NBT
  string - which cannot carry more than 65535 of them.
- An operator can push block lists and settings to a server, cap how worn a world is
  allowed to get, and keep the family and mobs editors to operators.
- The magic tamper's "stop this wearing the ground" writes the mob down at nought rather than deleting its
  name, which no wildcard line overrides.

#### Commands and demonstrations

- `/trmt` reloads, reports, enables, disables, purges and pins.
- `golem` says why the golem in front of you is not eating what you have thrown at it, down to what the
  item actually is, what each entry of the material list resolves to, and the line that would join them.
- `showcase` and `demonstrate` build a complete exhibit of every detected surface, look and golem upgrade,
  laid out like a page, clearing their own space and always standing in the same one, within walking
  distance and with the ground loaded first.

#### Old worlds, and removing the mod

- A worn path survives its own rules being changed, and a block broken by accident keeps its
  record for fifteen minutes in case it comes back.
- A save that names the four retired per-material tampers opens again. Forge was being asked to register
  one item under two names and declared the whole world corrupted; the retired names are let go instead,
  and their ids blocked so nothing later can claim them.
- Deleting the jar leaves every block as it always was. The mod registers sixty-six cosmetic ghost blocks,
  so their names are in `level.dat`'s id map and Forge shows its mismatch screen once; nothing was ever
  placed, and continuing past it is safe.

---

### On Minecraft 1.12.2

#### How a worn square is drawn here

- **One ghost block carries every appearance.** On 1.7.10 a block's appearance is a metadata value
  and an icon per side, which takes sixty-six block classes to cover sixty-six shapes; here it is a
  blockstate and a baked model handed the position, so one class covers all of them at eighty
  gradations each - far more than blockstate variants could reasonably enumerate. Sprites are
  generated into the block atlas at stitch time, the model chooses one per position, painting into
  the client's own copy of the world survives threaded chunk rebuilds, and the sunken collision
  needs no mixin at all.
- **Three of the 1.7.10 wear pipeline's mixins were not needed** - the atlas, the collision and the
  grass tint - because Forge 1.12.2 lets a sprite declare dependencies, posts a collision event with
  the boxes about to be returned, and takes an `IBlockColor` per position.

#### The ground underfoot

- Wear kept per chunk, surviving a restart, and the detection that decides which blocks are
  ground at all. Ground that wears as time passes and as it is walked on.
- Wear reaching a client, and then a worn path that can be seen and stood in - the
  point at which the two halves met.
- Worn ground drawn in each block's own pixels, every wear pattern,
  the sides of a rut, and a ghost the shape of whatever it covers.
- **One ghost block, where the other edition has sixty-six**, because appearance is a blockstate and a
  model here rather than a class per shape.
- A worn square repainted the instant the server writes its own block over it, rather than within two
  seconds. This edition's second mixin, and the rescan behind it stays for the case no packet
  announces.

#### Tools and the things they do

- The hand tamper and the cube tool. Reinforcement and the spawn ward, the
  path light, and the Wayfarer's tamper that ends the line.
- What a tamper costs, asked of the ore dictionary rather than of whether GregTech is installed.
  The two draughts, the three enchanted books that unlock the modes.
- The two tools for tuning: a config snapshot and a wear comparison.

#### The Golem of Ways

- The creature as the server knows it and as it is drawn. Its screen. Its
  eleven upgrades have recipes, and the whole-set tier binds in two steps.
- 1.12.2 has no render passes, so what was an extra pass is a `LayerRenderer` handed the posed model.

#### Screens

- The tamper's settings, the in-game config screen, the Wear Table, the wear
  editor, and the guide books with their reading screens.
- A setting that takes effect when you change it, which on 1.12.2 means a resource reload for
  anything that lives in the atlas.

#### Books, advancements, quests and trophies

- **The sixteen achievements became sixteen advancements**, which is the one place this
  edition cannot be 1:1: 1.12 removed the achievement system. Same sixteen, same lang keys, described
  as JSON. A JSON file cannot be registered conditionally, so every switch an achievement answered to
  is read where the advancement is granted instead.
- The quest chapter and the trophy definitions, written as the other mods' own JSON and linking neither.
  Both file shapes are the other edition's and unverified on 1.12.2; both do nothing when
  their mod is absent.
- The chest finds, rebuilt rather than carried, because 1.12.2 replaced Forge's chest categories with
  loot tables. The other edition needs a special entry to hand over a particular enchanted
  book; a loot entry here carries the NBT and needs none.
- The starting items a packmaker can ask for, handed out on any login where that player has never had
  that item in this save.

#### Reading the world

- The inspection, and the last two of the twenty-one packets. The block tooltip, which is
  Hwyla here and Waila there.
- **The two minimap integrations are gone and nothing replaced them**. The other edition
  carries three hundred and fifty-seven lines of reflection against JourneyMap and a hundred and
  nineteen against Xaero's, because there a block is asked its color with nothing but a metadata.
  1.12.2 hands the position in, so one override answers for every map at once. It found a real gap on
  the way: the ghost had no `getMapColor` at all, so every worn square painted dirt brown whatever it
  was made of.
- A librarian never sells a book for a switched-off unlock. This edition's first mixin.

#### Commands

- The `/trmt` family: status, enable, disable, purge, reload, surfaces, here, golem and mapcolor,
  then showcase and demonstrate with the yard of pens behind them.
- `/trmt mapcolor` answers a different question here, because the grey-map bug it was written to find
  cannot happen: it reports whether the square under your feet draws the same color as the ground
  beside it.

#### Settings

- **`TrmtConfig` is the other edition's file, not a translation of it**. Three thousand lines
  of settings, carried by a script that makes only the renames that are pure renames between the two
  Forge versions, so a packmaker's edits move between the two editions unchanged.
- Four of its map settings describe a color 1.12.2 cannot produce, and the mod names them in the log
  as it loads rather than ignoring them quietly.
- **The mod reads and writes its own settings file**, in Forge's format with none of Forge's
  code. `ConfigFile` is a reader and writer of the same `.cfg` the other edition uses - the same
  categories, the same `B:`/`I:`/`D:`/`S:` prefixes, the same nesting, the same CRLF - so one settings
  file is shared by both editions and will be shared by the ones after them. Proved in the running
  game by a verdict that writes a file with this reader and reads it back with Forge's, which is the
  one direction no unit test can cover: Forge's `Configuration` reaches for FML's logging in its
  constructor and throws outside a game. The other direction has fourteen tests against bytes Forge
  actually wrote, two of them sliced from a real 326 KB config.
- **The in-game config screen is still Forge's**, behind an adapter. Opening it builds a throwaway
  Forge config from the real settings; Forge's `GuiConfig` edits that; pressing Done copies the
  differences back. Forge's screen brings the category navigation, an editor per type, the array
  editor with its icons per row, the comment tooltips, the two sliders, per-setting and whole-screen
  reset and the restart warning, and none of that was worth reimplementing on an edition that
  already works. One file, and the one file a later edition deletes rather than ports.

#### Kept honest

- **Twenty-eight classes are shared with the 1.7.10 edition byte for byte**, and a test in each
  repository compares both copies and fails the build on any difference.
- A client-only reference scan, so no client class is ever reached from a server path; a two-process
  probe that joins a real dedicated server and reports a verdict per feature; and 347 unit tests that
  run with no Minecraft on the classpath.
- **A second fence beside that one**, drawn where a port to another loader would cut: fifty-seven
  files across seven packages may name Minecraft and may not name Forge, and the twelve files that
  sit outside it each say what they need Forge for. It fails both ways, so neither the fence nor the
  list of exceptions can rot. What those twelve need reduces to five things, which is the number
  worth knowing: a world by dimension id, chunk persistence, the collision hook and the event bus,
  asking whether a block is a plant, and asking whether another mod is present.

