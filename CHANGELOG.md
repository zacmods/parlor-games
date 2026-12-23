# Changelog

## 1.2.0 for Forge (Minecraft 26.1.2)

- First Forge version, with the same games and features as the Fabric and NeoForge 1.2.0 versions. Built for Forge 64.1.8 (Minecraft 26.1.2).
- Only the loader setup changed. Registration uses Forge's registry events, the board menu and mini sets use a Forge network channel, and the woods/pieces tooltip lines appear just under the item name.
- Small changes for older Minecraft code (the GUI and block APIs, and the guide's recipe-unlock advancement), the same as in the NeoForge version for this Minecraft version.

## 1.2.0 for NeoForge (Minecraft 26.1)

- First NeoForge version, with the same games and features as Fabric 1.2.0. Built for NeoForge 26.1.2.124.
- Only the loader setup changed. Registration uses NeoForge's registry events, the board menu and mini sets use NeoForge networking, and the woods/pieces tooltip lines appear just under the item name.
- Minecraft 26.1 had no Fabric version before, so this is the first build for 26.1. Small changes for older Minecraft code: the GUI and block APIs, and the guide's recipe-unlock advancement.

## 1.2.0 (Minecraft 26.3 and 26.4)

### New: chess piece styles
- Chess pieces on the full-size boards now come in three styles: **Classic** (the original pieces, still the default), **Detailed** (Staunton shapes built from boxes) and **Turned** (smooth, lathe-turned pieces).
- Pick one with the new **Chess Pieces** button in the Chess & Checkers Board's menu (sneak + right-click). It's a setting for each player, saved in `config/parlorgames-client.properties`, so everyone on a server can choose their own.
- To keep frame rates up, boards more than 8 blocks away show Turned pieces as Detailed, and boards more than 24 blocks away show Classic. Mini sets always use Classic.
- Every style is the same height as before, so clicking pieces works the same way in all three.

## 1.1.0 (Minecraft 26.3 and 26.4)

The first version for Minecraft 26.4, and an update for 26.3.

### New: piece materials
- The light pieces can now be made from **Block of Quartz, Calcite, Bone Block, Polished Diorite or End Stone**, and the dark pieces from **Polished Deepslate, Blackstone, Polished Blackstone, Gilded Blackstone or Obsidian**. Use any light stone with any dark one.
- Pieces look like the stone they're made from: chess pieces, checkers, Reversi discs, and Go and Five in a Row stones all use the block's own texture, on the board and on the vs-computer screen.
- Gilded Blackstone pieces carry a few gold flecks, and Obsidian chess pieces have a soft purple sheen so their shape stands out.
- The item tooltip shows the pair, for example "Pieces: Calcite & Blackstone".
- The recipes stay the same shape: the slot that held the Block of Quartz takes any light stone, and the Polished Deepslate slot takes any dark stone. Mancala and Four in a Row accept them too (their pieces still come from the seeds and dyes).
- The Parlor Games Guide, the booklets and the recipe pages list every option.

### Notes
- Sets made before this update keep their games and use Quartz and Polished Deepslate pieces, which now show those blocks' textures.

## 1.0.0 (Minecraft 26.3)
- First release.
