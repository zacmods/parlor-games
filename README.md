# Parlor Games

A Forge mod for Minecraft Java 26.1 that adds seven playable parlor games: chess, checkers, Reversi, Go, Five in a Row, Mancala and Four in a Row. Full-size boards sit in the world for two players, every game can be played against the computer, and every game also comes as a one-block mini set that opens a 2D board for a quick game.

## Boards

| Item | Size in the world | Games |
| --- | --- | --- |
| Chess & Checkers Board | 2×2 blocks | Chess, checkers or Reversi |
| Go Board (9×9) | 2×2 blocks | Go or Five in a Row |
| Go Board (13×13) | 3×3 blocks | Go or Five in a Row |
| Go Board (19×19) | 4×4 blocks | Go or Five in a Row |
| Mancala Board | 2×1 blocks | Mancala |
| Four in a Row | 2 wide × 2 tall, standing | Four in a Row |
| Mini Chess Set | 1 block | Chess vs computer |
| Mini Checkers Set | 1 block | Checkers vs computer |
| Mini Go Set | 1 block | Go vs computer (9×9, 13×13 or 19×19) |
| Mini Reversi Set | 1 block | Reversi vs computer |
| Mini Five in a Row Set | 1 block | Five in a Row vs computer (9×9, 13×13 or 19×19) |
| Mini Mancala Set | 1 block (a narrow board) | Mancala vs computer |
| Mini Four in a Row | 1 block (a small upright frame) | Four in a Row vs computer |

Place a board like a bed. The person placing it sits on the near side: White in chess, White in checkers, the near edge in Go, and the near player (who moves first) in Mancala. The Four in a Row frame stands upright and can be played from either side.

## How to play

- **Right-click** to interact. The square or point under your crosshair is highlighted. Pointing at the top of a tall piece counts as clicking that piece.
- **Sneak + right-click with an empty hand** opens the game menu: new game, switch between the games a board can play, and for Go pass, resign and scoring. Buttons that would end the current game ask you to click twice.
- Games are saved with the world and work in multiplayer. Anyone can move for the side whose turn it is.

### Chess
Right-click a piece, then a highlighted square. Green dots mark empty squares and red corners mark captures. When a pawn promotes, a picker appears on that file. All the rules are enforced, including castling, en passant, checkmate, stalemate, the 50-move rule, threefold repetition and insufficient material.

**Piece style:** chess pieces come in three styles, set per player from the board's sneak + right-click menu (**Chess Pieces: …**):

| Style | Looks | Drawing cost (full 32-piece set) |
| --- | --- | --- |
| Classic (default) | The original stacked-box pieces | about 1,000 quads |
| Detailed | Staunton shapes built from boxes: beaded feet, collars, a carved horse head | about 5,500 quads |
| Turned | Smooth, lathe-turned pieces with a sculpted knight | about 18,000 quads |

The choice is saved in `config/parlorgames-client.properties` and only changes what you see, so players on the same server can each pick their own. Boards more than 8 blocks away show Turned pieces as Detailed, and boards more than 24 blocks away show Classic, since the shapes can't be told apart at that distance. Mini sets always use Classic.

### Checkers (American rules)
Pick **New Checkers Game** from the menu on the Chess & Checkers Board. Black moves first. Men move diagonally forward and kings move one square in any diagonal direction. Jumping is required: if a jump is available, the pieces that must jump are marked with orange corners. During a multi-jump the piece stays selected; click each landing square in turn. A man that reaches the far row is crowned, which ends the turn. You win when your opponent has no pieces or no moves. The game is a draw after 40 moves each with no capture and no man moved.

### Go
Black plays first. Right-click an intersection to place a stone. A see-through stone shows where yours would go, and only appears where the move is legal. A red mark shows the last stone played. Captures are automatic. Suicide moves and immediate ko recaptures are not allowed.

- **Pass** from the menu. When both players pass in a row, the game moves to scoring.
- **Scoring:** right-click a group to mark it dead (click it again to undo). Small squares show whose territory each point is, and the running score appears above the hotbar. Then choose **Accept Score**, or **Resume Play** if you disagree.
- The score uses area scoring: your stones plus the empty points you surround. White gets 7.5 points of komi.
- **Resign** from the menu at any time.

### Reversi
Pick **New Reversi Game** on the Chess & Checkers Board. Four discs start in the middle and Black moves first. Place a disc so it traps a line of your opponent's discs between it and another of yours; the trapped discs flip. Green dots show legal moves. A player with no move is skipped automatically. When neither side can move, the most discs wins.

### Five in a Row
Pick **New Five in a Row Game** on any Go board. Black plays first; place stones on empty points. The first unbroken line of five or more (across, down or diagonal) wins and is marked. Nothing is captured. A full board is a draw.

### Mancala (Kalah)
Each player has six pits on their long side and a store on their right; every pit starts with 4 seeds. Right-click one of your pits to sow its seeds counter-clockwise, one per pit, into your own store but not your opponent's. Last seed in your store: go again. Last seed in an empty pit of yours: capture it and the seeds opposite. When one side's pits are empty, the other side banks the rest, and the bigger store wins. Look at a pit to see its seed count above the hotbar. The seeds used to craft the board set the look of the pieces: wheat makes mixed glass beads, beetroot deep red beads, pumpkin pale cream seeds and melon dark stones. The tooltip shows which.

### Four in a Row
The disc colors come from the two dyes used to craft the frame (red and yellow in the classic set, but any two different dyes work); the top dye's color goes first. Right-click a column to drop a disc; it falls to the lowest free space. A see-through disc above the frame shows whose turn it is. Four in a row in any direction wins. A full frame is a draw.

On the 19×19 board you may need to walk around the board to reach the far side, since normal reach is about 4½ blocks.

## Playing against the computer

A fresh mini set shows the starting position (an empty grid for Go). Right-click any mini set to open a top-down board in front of the blurred world. You can also choose **Play vs Computer** from any full-size board's sneak + right-click menu; it opens whichever game is on that board. The board uses the mod's wooden textures in a dark oak frame, beside a classic grey Minecraft panel. It plays the same wooden sounds as the in-world boards. In single-player, the world pauses while the screen is open.

- **Moves:** click a piece, then a square, the same as on the big boards: legal moves, captures, last move and check are all highlighted. In Go, a see-through stone shows where yours would go.
- **Computer level:** five levels, each shown with its pickaxe. You can change the level at any time.

  | Pickaxe | Level | Roughly |
  | --- | --- | --- |
  | Wood | Novice | Makes plenty of mistakes |
  | Iron | Beginner | Looks a move ahead |
  | Gold | Medium | A fair casual opponent |
  | Diamond | Hard | Searches deeper, up to about 2½ s a move |
  | Netherite | Grandmaster | The strongest setting, up to about 6 s a move |

- **Play as:** choose your side (White/Black, your disc color, or First/Second in Mancala, where your pits are always the bottom row). If the computer's side starts, it moves first.
- **Take Back** undoes your last move along with the computer's reply.
- **Go:** **Pass** when you're done. Once both sides pass, the computer guesses which groups are dead; click groups to fix it, then **Accept Score** or **Resume Play**. **Board** switches between 9×9, 13×13 and 19×19, and each size keeps its own game. Five in a Row has the same **Board** button.
- **Saving:** each mini set stores its own game in the world and shows the position on the block, so everyone nearby can see how your game stands. Breaking the set clears its game. Games started from a full-size board's menu are kept in `config/parlorgames-solo.properties` instead.

The chess and checkers computers search ahead with alpha-beta. Grandmaster is the strongest setting, not literally grandmaster strength: a club chess player will still beat it. The Reversi, Mancala and Four in a Row computers also use alpha-beta search; at Grandmaster they look many moves ahead and play strongly. The Five in a Row computer scores every line of five on the board and, at Hard and above, checks your best replies. The Go computer is a heuristic player that also runs quick random-game simulations on 9×9 and 13×13 at Hard and Grandmaster. It's fine for casual games, but an experienced Go player will beat it easily.

## Parlor Games Guide

Every player gets a free **Parlor Games Guide** the first time they're in a world with the mod. It's also craftable from **1 Book + 1 Planks (any wood)** in any arrangement, and that recipe appears in the recipe book once you have a book or any planks.

Right-click the guide to read it. It covers each game and shows each one's recipe as a 3×3 crafting grid using Minecraft's own item pictures. The wood slots cycle through every wood type to show that any wood works. Each game's instructions booklet also ends with that game's recipe, so a game you're given can be copied.

## Crafting

Every game can be made from **any wood**, including oak, spruce, birch, jungle, acacia, dark oak, mangrove, cherry, pale oak, bamboo, crimson, warped and modded woods. The board is drawn with the real planks textures of the woods you used. The item's tooltip shows them, for example "Woods: Cherry & Spruce", and the board keeps them when you break and re-place it.

- **Two-wood games** (chess, checkers, Mini Reversi): every W slot must be one wood and every B slot a different wood. The lighter wood becomes the light squares.
- **One-wood games** (Go, Five in a Row, Mancala, Four in a Row): all the wood slots must be the same wood. The grid lines switch between dark and light to stay visible on the wood.
- **Contrast:** if the two woods are too alike (for example oak and birch, or dark oak and mangrove), the dark squares are darkened and the light squares lightened until they're easy to tell apart.

Key: **Q** = a light stone (Block of Quartz, Calcite, Bone Block, Polished Diorite or End Stone), **D** = a dark stone (Polished Deepslate, Blackstone, Polished Blackstone, Gilded Blackstone or Obsidian), **P** = Paper, **R** = Redstone Dust, **S** = Seeds (wheat, beetroot, pumpkin or melon), **r** / **y** = any two different dyes (they set the Four in a Row disc colors; **r** moves first), **W** / **B** = wood (planks for the big boards, slabs for the mini sets), **·** = empty. Every recipe also works flipped left to right.

**Piece materials:** the light and dark stones become the pieces of chess, checkers, Reversi, Go and Five in a Row, drawn with that block's own texture in the world and on the 2D screen. Any light stone works with any dark one, and the tooltip names both ("Pieces: Calcite & Blackstone"). Sets crafted before this option existed use quartz and polished deepslate. Mancala and Four in a Row take the stones too, but their pieces come from the seeds and dyes.

| Item | Row 1 | Row 2 | Row 3 |
| --- | --- | --- | --- |
| Chess & Checkers Board | W B W | B W B | Q D P |
| Go Board (9×9) | Q D P | W W · | |
| Go Board (13×13) | Q D P | W W · | W W · |
| Go Board (19×19) | Q D P | W W W | W W W |
| Mancala Board | W W W | Q D P | · S · |
| Four in a Row | W r W | W y W | Q D P |
| Mini Chess Set | W B Q | B W D | R P · |
| Mini Checkers Set | Q D R | P W B | · B W |
| Mini Go Set | Q D R | W W P | W W · |
| Mini Reversi Set | R W B | P B W | Q D · |
| Mini Five in a Row Set | Q W D | W W W | R P · |
| Mini Mancala Set | W W W | Q D P | R S · |
| Mini Four in a Row | W r W | Q y D | R · P |

These are custom recipes because they have to read the woods. Minecraft's recipe book can't show custom recipes, so they won't appear there. The Parlor Games Guide shows them instead.

Boards and mini sets are blast-proof, so a creeper can't wreck a game in progress.

Crafting any game also gives you its instructions booklet as a separate item. Right-click the booklet to read it like a book: how to use the board, plus the full rules. You can keep it, store it or throw it away.

| Booklet | Comes with |
| --- | --- |
| Chess, Checkers & Reversi Instructions | Chess & Checkers Board |
| Go & Five in a Row Instructions | Go Board (any size) |
| Mancala Instructions | Mancala Board |
| Four in a Row Instructions | Four in a Row |
| Mini Reversi Set Instructions | Mini Reversi Set |
| Mini Five in a Row Set Instructions | Mini Five in a Row Set |
| Mini Mancala Set Instructions | Mini Mancala Set |
| Mini Four in a Row Instructions | Mini Four in a Row |
| Mini Chess Set Instructions | Mini Chess Set |
| Mini Checkers Set Instructions | Mini Checkers Set |
| Mini Go Set Instructions | Mini Go Set |

All games and booklets are also in the Functional Blocks creative tab. Booklets have no recipe of their own; they only come from crafting a game. A Crafter block doesn't add them.

## Requirements

- Minecraft Java 26.1.2
- Forge 64.1.8 or newer, for Minecraft 26.1.2
- Java 25 (included with the Minecraft launcher)

Install the mod on both the client and the server.

## Building the .jar

**GitHub (no setup):** upload this folder, including the hidden `.github` folder, to a GitHub repository. The **build** workflow under **Actions** runs on every push. Download **Artifacts** from the finished run and use `parlorgames-forge-1.2.0+26.1.jar`, not the `-sources` jar.

**On your computer:** install a Java 25 JDK, then run `gradlew build` on Windows or `./gradlew build` on macOS and Linux. The jar is in `build/libs/`. `./gradlew runClient` starts a test copy of Minecraft with the mod.

## Download

Parlor Games is published on CurseForge by **ZacMods**.

## License

MIT. See `LICENSE`.

## Code layout

The code is the same as the Fabric version's, apart from the Forge setup in `ParlorGames`, `ParlorGamesClient`, `ModBlocks`, `ModItems`, `ModComponents`, `ModRecipes` and `ModNetworking`. Client-only code stays in `src/client` as on Fabric, but here it is compiled into the same jar and only loaded on a client, from the `ParlorGames` constructor. Mod pieces that only exist on the client (renderers, the tooltip lines) are set up in `ParlorGamesClient`.

- `chess/`, `checkers/`, `go/`, `reversi/`, `gomoku/`, `mancala/`, `connectfour/`: rules engines with no Minecraft code.
- `ai/`: the computer opponents. Chess, checkers and Reversi move generation are checked against standard perft counts.
- `session/`: connects each game to clicks, messages and sounds.
- `BoardGeometry.java`: maps cells to world positions and works out what you're pointing at.
- `block/`: the board blocks and the block entity that stores the game.
- `network/` and the client `BoardMenuScreen`: the sneak + right-click menu.
- Client `BoardRenderer`: draws pieces, stones, discs, seeds and highlights.
- Client `solo/SoloGameScreen`: the 2D game against the computer.

## Minecraft versions and loaders

Each jar works with one loader and one Minecraft version. Fabric and NeoForge jars also cover that version's hotfixes (like 26.4.1); each Forge jar is built for one exact Minecraft version, listed under Requirements. The jar name says which.

| Minecraft | Fabric branch | NeoForge branch | Forge branch | Forge jar name |
|---|---|---|---|---|
| 26.4 | `main` | `neoforge-26.4` | `forge-26.4` | `parlorgames-forge-1.2.0+26.4.jar` |
| 26.3 | `26.3` | `neoforge-26.3` | `forge-26.3` | `parlorgames-forge-1.2.0+26.3.jar` |
| 26.2 | `26.2` | `neoforge-26.2` | `forge-26.2` | `parlorgames-forge-1.2.0+26.2.jar` |
| 26.1 | `26.1` | `neoforge-26.1` | `forge-26.1` | `parlorgames-forge-1.2.0+26.1.jar` |

To build another version, run the build on that branch (Actions tab → pick the branch), or check it out and run `./gradlew build`.
