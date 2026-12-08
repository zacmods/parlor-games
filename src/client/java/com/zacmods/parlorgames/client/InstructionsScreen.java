package com.zacmods.parlorgames.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import com.zacmods.parlorgames.ParlorGames;
import com.zacmods.parlorgames.wood.PieceMaterials;
import com.zacmods.parlorgames.recipe.WoodBoardRecipe;
import com.zacmods.parlorgames.wood.Woods;

/**
 * Reads a booklet or the Parlor Games Guide like a book: a parchment page, page turning and a Done
 * button. The text comes from the language file ("parlorgames.book.<id>.text"):
 * lines starting with "# " are headings, and a line "@recipe <layout>" becomes a page showing that
 * game's crafting recipe as a 3x3 grid. Text is split into pages automatically.
 */
public class InstructionsScreen extends Screen {
	private static final Identifier PAGE = ParlorGames.id("textures/gui/instructions.png");
	private static final int PAGE_W = 192, PAGE_H = 192;
	private static final int TEXT_X = 34, TEXT_Y = 30, TEXT_W = 124;
	private static final int LINES_PER_PAGE = 14;
	private static final int LINE_H = 9;

	private static final int INK = 0xFF3A2614;
	private static final int HEADING = 0xFF8B2A12;

	/** Woods the recipe grid cycles through, one step per second. */
	private static final String[] WOODS = {
			"minecraft:oak", "minecraft:spruce", "minecraft:birch", "minecraft:jungle", "minecraft:acacia", "minecraft:dark_oak",
			"minecraft:mangrove", "minecraft:cherry", "minecraft:pale_oak", "minecraft:bamboo", "minecraft:crimson", "minecraft:warped"};

	/** The light and dark slots take any piece material; the page cycles through them like the woods. */
	private static Identifier material(String[] materials, int i) {
		return Identifier.withDefaultNamespace("textures/" + PieceMaterials.texture(materials[Math.floorMod(i, materials.length)]) + ".png");
	}
	private static final Identifier PAPER = Identifier.withDefaultNamespace("textures/item/paper.png");
	private static final Identifier REDSTONE = Identifier.withDefaultNamespace("textures/item/redstone.png");
	/** Any of these seeds works in Mancala recipes; the page cycles through them like the woods. */
	private static final Identifier[] SEEDS = {
			Identifier.withDefaultNamespace("textures/item/wheat_seeds.png"),
			Identifier.withDefaultNamespace("textures/item/beetroot_seeds.png"),
			Identifier.withDefaultNamespace("textures/item/pumpkin_seeds.png"),
			Identifier.withDefaultNamespace("textures/item/melon_seeds.png")};
	/** Any two different dyes work for Four in a Row; the page cycles through pairs. */
	private static final String[] DYES = com.zacmods.parlorgames.connectfour.DiscColors.DYES;

	private static Identifier dye(int i) {
		return Identifier.withDefaultNamespace("textures/item/" + DYES[Math.floorMod(i, DYES.length)] + "_dye.png");
	}

	private record Line(String text, boolean heading) {
	}

	/** A page of text, or (if {@code recipe} is set) a recipe page. */
	private record Page(List<Line> lines, WoodBoardRecipe.Layout recipe) {
	}

	private final String bookId;
	private final List<Page> pages = new ArrayList<>();
	private int page = 0;
	private Button prev, next;

	public InstructionsScreen(String bookId) {
		super(Component.translatable("parlorgames.book." + bookId + ".title"));
		this.bookId = bookId;
	}

	public static void open(String bookId) {
		net.minecraft.client.Minecraft.getInstance().gui.setScreen(new InstructionsScreen(bookId));
	}

	private int left() {
		return (this.width - PAGE_W) / 2;
	}

	private int top() {
		return Math.max(2, (this.height - PAGE_H - 28) / 2);
	}

	@Override
	protected void init() {
		paginate();
		page = Math.min(page, pages.size() - 1);
		int y = top() + PAGE_H + 4;
		prev = addRenderableWidget(Button.builder(Component.literal("<"), b -> turn(-1)).bounds(left() + 10, y, 24, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("parlorgames.solo.done"), b -> onClose())
				.bounds(left() + (PAGE_W - 98) / 2, y, 98, 20).build());
		next = addRenderableWidget(Button.builder(Component.literal(">"), b -> turn(1)).bounds(left() + PAGE_W - 34, y, 24, 20).build());
		updateButtons();
	}

	private void turn(int delta) {
		page = Math.max(0, Math.min(pages.size() - 1, page + delta));
		updateButtons();
	}

	private void updateButtons() {
		if (prev != null) prev.active = page > 0;
		if (next != null) next.active = page < pages.size() - 1;
	}

	// ================================================================ pagination

	private void paginate() {
		pages.clear();
		List<Line> lines = new ArrayList<>();
		String text = Component.translatable("parlorgames.book." + bookId + ".text").getString();
		for (String paragraph : text.split("\n")) {
			if (paragraph.startsWith("@recipe ")) {
				flush(lines);
				lines = new ArrayList<>();
				WoodBoardRecipe.Layout layout = layoutNamed(paragraph.substring(8).trim());
				if (layout != null) pages.add(new Page(List.of(), layout));
				continue;
			}
			boolean heading = paragraph.startsWith("# ");
			String body = heading ? paragraph.substring(2) : paragraph;
			if (heading && !lines.isEmpty()) lines.add(new Line("", false));
			if (body.isEmpty()) {
				lines.add(new Line("", false));
				continue;
			}
			for (String wrapped : wrap(body, TEXT_W)) lines.add(new Line(wrapped, heading));
		}
		flush(lines);
		if (pages.isEmpty()) pages.add(new Page(List.of(), null));
	}

	private static WoodBoardRecipe.Layout layoutNamed(String name) {
		try {
			return WoodBoardRecipe.Layout.valueOf(name.toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	/** Splits text lines into pages. Headings never end a page. */
	private void flush(List<Line> lines) {
		List<Line> current = new ArrayList<>();
		for (Line line : lines) {
			if (current.isEmpty() && line.text().isEmpty()) continue;
			if (current.size() == LINES_PER_PAGE - 1 && line.heading()) {
				pages.add(new Page(current, null));
				current = new ArrayList<>();
			}
			current.add(line);
			if (current.size() >= LINES_PER_PAGE) {
				pages.add(new Page(current, null));
				current = new ArrayList<>();
			}
		}
		if (!current.isEmpty()) pages.add(new Page(current, null));
	}

	private List<String> wrap(String text, int maxWidth) {
		List<String> out = new ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (String word : text.split(" ")) {
			String candidate = line.length() == 0 ? word : line + " " + word;
			if (this.font.width(candidate) > maxWidth && line.length() > 0) {
				out.add(line.toString());
				line = new StringBuilder(word);
			} else {
				line = new StringBuilder(candidate);
			}
		}
		if (line.length() > 0) out.add(line.toString());
		return out;
	}

	// ================================================================ drawing

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractBackground(g, mouseX, mouseY, delta);
		g.blit(RenderPipelines.GUI_TEXTURED, PAGE, left(), top(), 0, 0, PAGE_W, PAGE_H, 256, 256);
		Page p = pages.get(page);
		if (p.recipe() != null) drawRecipeGrid(g, p.recipe());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		super.extractRenderState(g, mouseX, mouseY, delta);
		Page p = pages.get(page);
		if (page == 0 && p.recipe() == null) {
			String title = this.title.getString();
			g.text(this.font, title, left() + (PAGE_W - this.font.width(title)) / 2, top() + 14, HEADING, false);
		}
		String pageText = (page + 1) + " / " + pages.size();
		g.text(this.font, pageText, left() + PAGE_W - 30 - this.font.width(pageText), top() + PAGE_H - 22, 0xFF8A7458, false);

		if (p.recipe() != null) {
			drawRecipeText(g, p.recipe());
			return;
		}
		int x = left() + TEXT_X;
		int y = top() + TEXT_Y;
		for (Line line : p.lines()) {
			g.text(this.font, line.text(), x, y, line.heading() ? HEADING : INK, false);
			y += LINE_H;
		}
	}

	// ---------------------------------------------------------------- recipe pages

	private static final int SLOT = 18;

	private int gridX() {
		return left() + 36;
	}

	private int gridY() {
		return top() + 30;
	}

	private static String key(WoodBoardRecipe.Layout layout) {
		return layout.name().toLowerCase(Locale.ROOT);
	}

	private void drawRecipeText(GuiGraphicsExtractor g, WoodBoardRecipe.Layout layout) {
		String name = Component.translatable("parlorgames.recipe." + key(layout) + ".name").getString();
		g.text(this.font, name, left() + (PAGE_W - this.font.width(name)) / 2, top() + 16, HEADING, false);
		g.text(this.font, "→", gridX() + 3 * SLOT + 7, gridY() + SLOT + 5, INK, false);
		int y = gridY() + 3 * SLOT + 6;
		// The notes list the ingredients one per line, then a tip; each line wraps on its own.
		for (String paragraph : Component.translatable("parlorgames.recipe." + key(layout) + ".notes").getString().split("\n")) {
			for (String line : wrap(paragraph, TEXT_W)) {
				g.text(this.font, line, left() + TEXT_X, y, INK, false);
				y += LINE_H;
			}
		}
	}

	/** Draws a slot like Minecraft's inventory slots. */
	private static void slot(GuiGraphicsExtractor g, int x, int y) {
		g.fill(x, y, x + SLOT, y + SLOT, 0xFF8B8B8B);
		g.fill(x, y, x + SLOT - 1, y + 1, 0xFF373737);
		g.fill(x, y, x + 1, y + SLOT - 1, 0xFF373737);
		g.fill(x + 1, y + SLOT - 1, x + SLOT, y + SLOT, 0xFFFFFFFF);
		g.fill(x + SLOT - 1, y + 1, x + SLOT, y + SLOT, 0xFFFFFFFF);
	}

	private static Identifier planks(String wood) {
		Identifier block = Woods.planksTexture(wood);
		return Identifier.fromNamespaceAndPath(block.getNamespace(), "textures/" + block.getPath() + ".png");
	}

	private void icon(GuiGraphicsExtractor g, Identifier texture, int x, int y) {
		g.blit(RenderPipelines.GUI_TEXTURED, texture, x + 1, y + 1, 0, 0, 16, 16, 16, 16);
	}

	/** A slab: the bottom half of the planks texture. */
	private void slabIcon(GuiGraphicsExtractor g, Identifier texture, int x, int y) {
		g.blit(RenderPipelines.GUI_TEXTURED, texture, x + 1, y + 9, 0, 8, 16, 8, 16, 8, 16, 16);
	}

	private void drawRecipeGrid(GuiGraphicsExtractor g, WoodBoardRecipe.Layout layout) {
		int step = (int) (System.currentTimeMillis() / 1000 % WOODS.length);
		// The two woods are always different, as the recipe requires.
		Identifier woodA = planks(WOODS[step]);
		Identifier woodB = planks(WOODS[(step + 5) % WOODS.length]);
		String[] pattern = layout.pattern();
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 3; col++) {
				int x = gridX() + col * SLOT, y = gridY() + row * SLOT;
				slot(g, x, y);
				char c = row < pattern.length && col < pattern[row].length() ? pattern[row].charAt(col) : ' ';
				switch (c) {
					case 'Q' -> icon(g, material(PieceMaterials.LIGHT, step), x, y);
					case 'D' -> icon(g, material(PieceMaterials.DARK, step + 2), x, y);
					case 'P' -> icon(g, PAPER, x, y);
					case 'R' -> icon(g, REDSTONE, x, y);
					case 'E' -> icon(g, SEEDS[step % SEEDS.length], x, y);
					case 'r' -> icon(g, dye(5 + step * 3), x, y);
					case 'y' -> icon(g, dye(7 + step * 3), x, y);
					case 'W', 'B' -> {
						Identifier tex = c == 'W' ? woodA : woodB;
						if (layout.usesSlabs()) slabIcon(g, tex, x, y);
						else icon(g, tex, x, y);
					}
					default -> {
					}
				}
			}
		}
		// Result slot, a little larger like the crafting table's output.
		int rx = gridX() + 3 * SLOT + 20, ry = gridY() + SLOT - 4;
		g.fill(rx - 1, ry - 1, rx + 27, ry + 27, 0xFF373737);
		g.fill(rx, ry, rx + 26, ry + 26, 0xFF8B8B8B);
		g.blit(RenderPipelines.GUI_TEXTURED, ParlorGames.id("textures/gui/icons/" + key(layout) + ".png"), rx + 5, ry + 5, 0, 0, 16, 16, 16, 16);
	}
}
