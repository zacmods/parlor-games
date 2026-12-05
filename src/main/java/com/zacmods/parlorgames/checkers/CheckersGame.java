package com.zacmods.parlorgames.checkers;

import com.zacmods.parlorgames.SaveCheck;

import java.util.ArrayList;
import java.util.List;

/**
 * American checkers (English draughts) with no Minecraft dependencies.
 *
 * <p>Squares use the chess numbering (rank * 8 + file). Play happens on the dark squares, where
 * (file + rank) is even. White (light) pieces start on ranks 0-2, Black (dark) on ranks 5-7, and
 * Black moves first. Men move and capture diagonally forward; kings move one square in any
 * diagonal direction. Captures are mandatory and multi-jumps must be completed. A man that is
 * crowned during a jump ends the turn there.
 *
 * <p>Pieces: +1 white man, +2 white king, -1 black man, -2 black king, 0 empty.
 */
public final class CheckersGame {
	public static final int MAN = 1, KING = 2;
	/** Draw after this many half-moves with no capture and no man moving. */
	private static final int QUIET_LIMIT = 80;

	public enum Status {
		ONGOING, WHITE_WINS, BLACK_WINS, DRAW;

		public boolean isOver() {
			return this != ONGOING;
		}
	}

	private final int[] board = new int[64];
	private boolean whiteToMove = false;
	/** Square of the piece that must keep jumping, or -1. */
	private int jumping = -1;
	private int turnStart = -1;
	private boolean turnProgress = false;
	private int quietPlies = 0;
	private int lastFrom = -1, lastTo = -1;
	private Status status = Status.ONGOING;

	public CheckersGame() {
		for (int sq = 0; sq < 64; sq++) {
			if (!isPlayable(sq)) continue;
			int rank = sq >> 3;
			if (rank <= 2) board[sq] = MAN;
			else if (rank >= 5) board[sq] = -MAN;
		}
	}

	public CheckersGame copy() {
		CheckersGame c = new CheckersGame();
		System.arraycopy(board, 0, c.board, 0, 64);
		c.whiteToMove = whiteToMove;
		c.jumping = jumping;
		c.turnStart = turnStart;
		c.turnProgress = turnProgress;
		c.quietPlies = quietPlies;
		c.lastFrom = lastFrom;
		c.lastTo = lastTo;
		c.status = status;
		return c;
	}

	public static boolean isPlayable(int sq) {
		return ((sq & 7) + (sq >> 3)) % 2 == 0;
	}

	public int pieceAt(int sq) {
		return board[sq];
	}

	public boolean isWhiteToMove() {
		return whiteToMove;
	}

	public int jumpingPiece() {
		return jumping;
	}

	public int lastFrom() {
		return lastFrom;
	}

	public int lastTo() {
		return lastTo;
	}

	public Status status() {
		return status;
	}

	private boolean own(int piece) {
		return piece != 0 && (piece > 0) == whiteToMove;
	}

	private static final int[][] DIAGONALS = {{1, 1}, {-1, 1}, {1, -1}, {-1, -1}};

	private List<int[]> directions(int piece) {
		List<int[]> dirs = new ArrayList<>();
		for (int[] d : DIAGONALS) {
			boolean forward = piece > 0 ? d[1] > 0 : d[1] < 0;
			if (Math.abs(piece) == KING || forward) dirs.add(d);
		}
		return dirs;
	}

	private static int offset(int sq, int df, int dr) {
		int f = (sq & 7) + df, r = (sq >> 3) + dr;
		if (f < 0 || f > 7 || r < 0 || r > 7) return -1;
		return r * 8 + f;
	}

	/** Landing squares of jumps available to the piece on {@code sq}. */
	private List<Integer> jumpsFrom(int sq) {
		List<Integer> out = new ArrayList<>();
		int piece = board[sq];
		if (piece == 0) return out;
		for (int[] d : directions(piece)) {
			int mid = offset(sq, d[0], d[1]);
			int land = offset(sq, 2 * d[0], 2 * d[1]);
			if (mid < 0 || land < 0) continue;
			int victim = board[mid];
			if (victim != 0 && (victim > 0) != (piece > 0) && board[land] == 0) out.add(land);
		}
		return out;
	}

	private List<Integer> simpleMovesFrom(int sq) {
		List<Integer> out = new ArrayList<>();
		int piece = board[sq];
		if (piece == 0) return out;
		for (int[] d : directions(piece)) {
			int to = offset(sq, d[0], d[1]);
			if (to >= 0 && board[to] == 0) out.add(to);
		}
		return out;
	}

	/** Whether the side to move has any capture available (so captures are compulsory). */
	public boolean captureAvailable() {
		if (jumping >= 0) return true;
		for (int sq = 0; sq < 64; sq++) {
			if (own(board[sq]) && !jumpsFrom(sq).isEmpty()) return true;
		}
		return false;
	}

	/** Legal single steps (a move or one hop of a jump) for the piece on {@code sq}. */
	public List<Integer> targetsFrom(int sq) {
		if (status.isOver() || sq < 0 || !own(board[sq])) return new ArrayList<>();
		if (jumping >= 0) return sq == jumping ? jumpsFrom(sq) : new ArrayList<>();
		return captureAvailable() ? jumpsFrom(sq) : simpleMovesFrom(sq);
	}

	private boolean anyLegalMove() {
		for (int sq = 0; sq < 64; sq++) {
			if (!targetsFrom(sq).isEmpty()) return true;
		}
		return false;
	}

	/**
	 * Plays one step. Returns false if it is not legal. After a jump the same piece may have to
	 * continue; check {@link #jumpingPiece()}.
	 */
	public boolean step(int from, int to) {
		if (!targetsFrom(from).contains(to)) return false;
		if (jumping < 0) {
			turnStart = from;
			turnProgress = false;
		}
		int piece = board[from];
		boolean jump = Math.abs((to >> 3) - (from >> 3)) == 2;
		board[to] = piece;
		board[from] = 0;
		if (jump) {
			int mid = ((from >> 3) + (to >> 3)) / 2 * 8 + ((from & 7) + (to & 7)) / 2;
			board[mid] = 0;
			turnProgress = true;
		}
		if (Math.abs(piece) == MAN) turnProgress = true;

		boolean crowned = false;
		int rank = to >> 3;
		if (Math.abs(piece) == MAN && ((piece > 0 && rank == 7) || (piece < 0 && rank == 0))) {
			board[to] = piece > 0 ? KING : -KING;
			crowned = true;
		}

		lastFrom = turnStart;
		lastTo = to;
		if (jump && !crowned && !jumpsFrom(to).isEmpty()) {
			jumping = to;
			return true;
		}

		// Turn over.
		jumping = -1;
		quietPlies = turnProgress ? 0 : quietPlies + 1;
		whiteToMove = !whiteToMove;
		if (!anyLegalMove()) {
			status = whiteToMove ? Status.BLACK_WINS : Status.WHITE_WINS;
		} else if (quietPlies >= QUIET_LIMIT) {
			status = Status.DRAW;
		}
		return true;
	}

	// ---------------------------------------------------------------- saving

	public String serialize() {
		StringBuilder sb = new StringBuilder();
		for (int sq = 0; sq < 64; sq++) {
			sb.append(switch (board[sq]) {
				case MAN -> 'w';
				case KING -> 'W';
				case -MAN -> 'b';
				case -KING -> 'B';
				default -> '.';
			});
		}
		return sb + "|" + (whiteToMove ? 1 : 0) + "|" + jumping + "|" + turnStart + "|" + (turnProgress ? 1 : 0)
				+ "|" + quietPlies + "|" + lastFrom + "|" + lastTo + "|" + status.name();
	}

	public static CheckersGame deserialize(String s) {
		CheckersGame g = new CheckersGame();
		if (s == null || s.isEmpty()) return g;
		try {
			String[] p = s.split("\\|", -1);
			for (int sq = 0; sq < 64; sq++) {
				g.board[sq] = switch (p[0].charAt(sq)) {
					case 'w' -> MAN;
					case 'W' -> KING;
					case 'b' -> -MAN;
					case 'B' -> -KING;
					default -> 0;
				};
			}
			g.whiteToMove = p[1].equals("1");
			g.jumping = Integer.parseInt(p[2]);
			g.turnStart = Integer.parseInt(p[3]);
			g.turnProgress = p[4].equals("1");
			g.quietPlies = Integer.parseInt(p[5]);
			g.lastFrom = Integer.parseInt(p[6]);
			g.lastTo = Integer.parseInt(p[7]);
			g.status = Status.valueOf(p[8]);
		} catch (RuntimeException e) {
			return new CheckersGame();
		}
		boolean sane = SaveCheck.cellOrNone(g.jumping, 64) && SaveCheck.cellOrNone(g.turnStart, 64)
				&& SaveCheck.cellOrNone(g.lastFrom, 64) && SaveCheck.cellOrNone(g.lastTo, 64) && g.quietPlies >= 0;
		return sane ? g : new CheckersGame();
	}

	/** For tests: sets up an arbitrary position. */
	public void setPosition(int[] pieces, boolean whiteToMove) {
		System.arraycopy(pieces, 0, board, 0, 64);
		this.whiteToMove = whiteToMove;
		this.jumping = -1;
		this.status = Status.ONGOING;
		this.status = anyLegalMove() ? Status.ONGOING : (whiteToMove ? Status.BLACK_WINS : Status.WHITE_WINS);
	}
}
