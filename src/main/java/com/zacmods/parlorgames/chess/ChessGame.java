package com.zacmods.parlorgames.chess;

import com.zacmods.parlorgames.SaveCheck;

import java.util.ArrayList;
import java.util.List;

/**
 * Complete chess rules with no Minecraft dependencies.
 *
 * Squares are numbered 0..63 as rank * 8 + file. Rank 0 is white's back rank, file 0 is the a-file.
 * Pieces are signed ints: positive for white, negative for black, 0 for empty.
 */
public final class ChessGame {
	public static final int EMPTY = 0, PAWN = 1, KNIGHT = 2, BISHOP = 3, ROOK = 4, QUEEN = 5, KING = 6;

	public static final String START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

	private static final int WK = 1, WQ = 2, BK = 4, BQ = 8;

	public enum Status {
		ONGOING, CHECKMATE, STALEMATE, DRAW_FIFTY_MOVES, DRAW_REPETITION, DRAW_MATERIAL;

		public boolean isOver() {
			return this != ONGOING;
		}
	}

	/** A move. {@code promotion} is a piece type (KNIGHT..QUEEN) or 0. */
	public record Move(int from, int to, int promotion) {
	}

	private final int[] board = new int[64];
	private boolean whiteToMove = true;
	private int castling = WK | WQ | BK | BQ;
	private int epSquare = -1;
	private int halfmoveClock = 0;
	private int fullmoveNumber = 1;
	private int lastFrom = -1;
	private int lastTo = -1;
	private Status status = Status.ONGOING;
	/** Position keys since the last irreversible move, for threefold repetition. */
	private final List<String> history = new ArrayList<>();

	public ChessGame() {
		loadFen(START_FEN);
	}

	// ---------------------------------------------------------------- accessors

	public int pieceAt(int square) {
		return board[square];
	}

	public boolean isWhiteToMove() {
		return whiteToMove;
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

	public static int type(int piece) {
		return Math.abs(piece);
	}

	public static boolean isWhite(int piece) {
		return piece > 0;
	}

	public static int square(int file, int rank) {
		return rank * 8 + file;
	}

	public static int file(int square) {
		return square & 7;
	}

	public static int rank(int square) {
		return square >> 3;
	}

	public static String squareName(int square) {
		return "" + (char) ('a' + file(square)) + (rank(square) + 1);
	}

	/** Square of the king of the given colour, or -1. */
	public int kingSquare(boolean white) {
		int king = white ? KING : -KING;
		for (int i = 0; i < 64; i++) {
			if (board[i] == king) return i;
		}
		return -1;
	}

	public boolean isInCheck(boolean white) {
		int k = kingSquare(white);
		return k >= 0 && isAttacked(k, !white);
	}

	/** True if a pawn moving from -> to would promote. */
	public boolean isPromotionMove(int from, int to) {
		int p = board[from];
		if (type(p) != PAWN) return false;
		int r = rank(to);
		return (p > 0 && r == 7) || (p < 0 && r == 0);
	}

	// ---------------------------------------------------------------- move generation

	private static final int[][] KNIGHT_FR = {{-1, -2}, {1, -2}, {-2, -1}, {2, -1}, {-2, 1}, {2, 1}, {-1, 2}, {1, 2}};
	private static final int[][] KING_FR = {{-1, -1}, {0, -1}, {1, -1}, {-1, 0}, {1, 0}, {-1, 1}, {0, 1}, {1, 1}};
	private static final int[][] ROOK_DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
	private static final int[][] BISHOP_DIRS = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

	/** Whether {@code square} is attacked by the given side. */
	public boolean isAttacked(int square, boolean byWhite) {
		int f = file(square), r = rank(square);
		int sign = byWhite ? 1 : -1;

		// Pawns: a white pawn attacks upward, so it sits one rank below.
		int pr = r - sign;
		if (pr >= 0 && pr < 8) {
			for (int df = -1; df <= 1; df += 2) {
				int pf = f + df;
				if (pf >= 0 && pf < 8 && board[square(pf, pr)] == sign * PAWN) return true;
			}
		}
		for (int[] d : KNIGHT_FR) {
			int nf = f + d[0], nr = r + d[1];
			if (nf >= 0 && nf < 8 && nr >= 0 && nr < 8 && board[square(nf, nr)] == sign * KNIGHT) return true;
		}
		for (int[] d : KING_FR) {
			int nf = f + d[0], nr = r + d[1];
			if (nf >= 0 && nf < 8 && nr >= 0 && nr < 8 && board[square(nf, nr)] == sign * KING) return true;
		}
		if (slidingAttack(f, r, ROOK_DIRS, sign * ROOK, sign * QUEEN)) return true;
		return slidingAttack(f, r, BISHOP_DIRS, sign * BISHOP, sign * QUEEN);
	}

	private boolean slidingAttack(int f, int r, int[][] dirs, int piece1, int piece2) {
		for (int[] d : dirs) {
			int nf = f + d[0], nr = r + d[1];
			while (nf >= 0 && nf < 8 && nr >= 0 && nr < 8) {
				int p = board[square(nf, nr)];
				if (p != EMPTY) {
					if (p == piece1 || p == piece2) return true;
					break;
				}
				nf += d[0];
				nr += d[1];
			}
		}
		return false;
	}

	private void pseudoMoves(int from, List<Move> out) {
		int p = board[from];
		if (p == EMPTY || (p > 0) != whiteToMove) return;
		int f = file(from), r = rank(from);
		int sign = p > 0 ? 1 : -1;

		switch (type(p)) {
			case PAWN -> {
				int nr = r + sign;
				if (nr < 0 || nr > 7) return;
				int one = square(f, nr);
				if (board[one] == EMPTY) {
					addPawnMove(from, one, out);
					int startRank = sign > 0 ? 1 : 6;
					int two = square(f, r + 2 * sign);
					if (r == startRank && board[two] == EMPTY) out.add(new Move(from, two, 0));
				}
				for (int df = -1; df <= 1; df += 2) {
					int nf = f + df;
					if (nf < 0 || nf > 7) continue;
					int to = square(nf, nr);
					int target = board[to];
					if ((target != EMPTY && (target > 0) != (p > 0)) || to == epSquare) addPawnMove(from, to, out);
				}
			}
			case KNIGHT -> steps(from, f, r, KNIGHT_FR, p, out);
			case KING -> {
				steps(from, f, r, KING_FR, p, out);
				addCastling(from, p > 0, out);
			}
			case BISHOP -> slides(from, f, r, BISHOP_DIRS, p, out);
			case ROOK -> slides(from, f, r, ROOK_DIRS, p, out);
			case QUEEN -> {
				slides(from, f, r, BISHOP_DIRS, p, out);
				slides(from, f, r, ROOK_DIRS, p, out);
			}
			default -> {
			}
		}
	}

	private void addPawnMove(int from, int to, List<Move> out) {
		int r = rank(to);
		if (r == 0 || r == 7) {
			out.add(new Move(from, to, QUEEN));
			out.add(new Move(from, to, ROOK));
			out.add(new Move(from, to, BISHOP));
			out.add(new Move(from, to, KNIGHT));
		} else {
			out.add(new Move(from, to, 0));
		}
	}

	private void steps(int from, int f, int r, int[][] deltas, int p, List<Move> out) {
		for (int[] d : deltas) {
			int nf = f + d[0], nr = r + d[1];
			if (nf < 0 || nf > 7 || nr < 0 || nr > 7) continue;
			int to = square(nf, nr);
			int target = board[to];
			if (target == EMPTY || (target > 0) != (p > 0)) out.add(new Move(from, to, 0));
		}
	}

	private void slides(int from, int f, int r, int[][] dirs, int p, List<Move> out) {
		for (int[] d : dirs) {
			int nf = f + d[0], nr = r + d[1];
			while (nf >= 0 && nf < 8 && nr >= 0 && nr < 8) {
				int to = square(nf, nr);
				int target = board[to];
				if (target == EMPTY) {
					out.add(new Move(from, to, 0));
				} else {
					if ((target > 0) != (p > 0)) out.add(new Move(from, to, 0));
					break;
				}
				nf += d[0];
				nr += d[1];
			}
		}
	}

	private void addCastling(int from, boolean white, List<Move> out) {
		int home = white ? 4 : 60;
		if (from != home) return;
		boolean enemy = !white;
		if (isAttacked(home, enemy)) return;
		int kingSide = white ? WK : BK;
		int queenSide = white ? WQ : BQ;
		int rook = white ? ROOK : -ROOK;
		if ((castling & kingSide) != 0 && board[home + 3] == rook
				&& board[home + 1] == EMPTY && board[home + 2] == EMPTY
				&& !isAttacked(home + 1, enemy) && !isAttacked(home + 2, enemy)) {
			out.add(new Move(home, home + 2, 0));
		}
		if ((castling & queenSide) != 0 && board[home - 4] == rook
				&& board[home - 1] == EMPTY && board[home - 2] == EMPTY && board[home - 3] == EMPTY
				&& !isAttacked(home - 1, enemy) && !isAttacked(home - 2, enemy)) {
			out.add(new Move(home, home - 2, 0));
		}
	}

	/** All legal moves for the side to move. Empty once the game is over. */
	public List<Move> legalMoves() {
		List<Move> result = new ArrayList<>();
		if (status.isOver()) return result;
		for (int sq = 0; sq < 64; sq++) collectLegal(sq, result);
		return result;
	}

	/** Legal moves starting from one square. */
	public List<Move> legalMovesFrom(int from) {
		List<Move> result = new ArrayList<>();
		if (status.isOver()) return result;
		collectLegal(from, result);
		return result;
	}

	private void collectLegal(int from, List<Move> result) {
		List<Move> pseudo = new ArrayList<>();
		pseudoMoves(from, pseudo);
		boolean white = whiteToMove;
		for (Move m : pseudo) {
			ChessGame copy = copyForSearch();
			copy.makeRaw(m);
			if (!copy.isInCheck(white)) result.add(m);
		}
	}

	/** Finds the legal move matching from/to/promotion, or null. Promotion 0 matches a queen promotion. */
	public Move findLegal(int from, int to, int promotion) {
		for (Move m : legalMovesFrom(from)) {
			if (m.to() != to) continue;
			if (m.promotion() == 0 || m.promotion() == promotion || (promotion == 0 && m.promotion() == QUEEN)) return m;
		}
		return null;
	}

	// ---------------------------------------------------------------- making moves

	/** Whether playing this move would recreate a position that has already occurred in this game. */
	public boolean wouldRepeat(Move m) {
		ChessGame c = copyForSearch();
		boolean irreversible = c.makeRaw(m);
		if (irreversible) return false;
		String key = c.positionKey();
		return history.contains(key);
	}

	/** A copy of the position (without history) for searching. */
	public ChessGame searchCopy() {
		return copyForSearch();
	}

	/** Applies a legal move to a search copy: no history or end-of-game bookkeeping. */
	public void applyFast(Move m) {
		makeRaw(m);
	}

	private ChessGame copyForSearch() {
		ChessGame c = new ChessGame(true);
		System.arraycopy(board, 0, c.board, 0, 64);
		c.whiteToMove = whiteToMove;
		c.castling = castling;
		c.epSquare = epSquare;
		c.halfmoveClock = halfmoveClock;
		c.fullmoveNumber = fullmoveNumber;
		return c;
	}

	private ChessGame(boolean blank) {
	}

	/** Applies a move without legality checks or end-of-game detection. Returns true if irreversible. */
	private boolean makeRaw(Move m) {
		int from = m.from(), to = m.to();
		int p = board[from];
		int captured = board[to];
		boolean white = p > 0;
		boolean irreversible = captured != EMPTY || type(p) == PAWN;

		// En passant capture
		if (type(p) == PAWN && to == epSquare && captured == EMPTY) {
			board[to - (white ? 8 : -8)] = EMPTY;
		}
		// Castling: move the rook too
		if (type(p) == KING && Math.abs(to - from) == 2) {
			if (to > from) {
				board[from + 1] = board[from + 3];
				board[from + 3] = EMPTY;
			} else {
				board[from - 1] = board[from - 4];
				board[from - 4] = EMPTY;
			}
		}

		board[to] = m.promotion() != 0 ? (white ? m.promotion() : -m.promotion()) : p;
		board[from] = EMPTY;

		epSquare = (type(p) == PAWN && Math.abs(to - from) == 16) ? (from + to) / 2 : -1;

		int before = castling;
		castling &= rightsMask(from) & rightsMask(to);
		if (castling != before) irreversible = true;

		halfmoveClock = irreversible ? 0 : halfmoveClock + 1;
		if (!white) fullmoveNumber++;
		whiteToMove = !whiteToMove;
		return irreversible;
	}

	private static int rightsMask(int sq) {
		return switch (sq) {
			case 0 -> ~WQ;
			case 7 -> ~WK;
			case 4 -> ~(WK | WQ);
			case 56 -> ~BQ;
			case 63 -> ~BK;
			case 60 -> ~(BK | BQ);
			default -> ~0;
		};
	}

	/** Plays a legal move and updates the game status. */
	public void play(Move m) {
		boolean irreversible = makeRaw(m);
		lastFrom = m.from();
		lastTo = m.to();
		if (irreversible) history.clear();
		history.add(positionKey());
		updateStatus();
	}

	private void updateStatus() {
		boolean hasMove = false;
		for (int sq = 0; sq < 64 && !hasMove; sq++) {
			List<Move> moves = new ArrayList<>();
			collectLegal(sq, moves);
			hasMove = !moves.isEmpty();
		}
		if (!hasMove) {
			status = isInCheck(whiteToMove) ? Status.CHECKMATE : Status.STALEMATE;
		} else if (halfmoveClock >= 100) {
			status = Status.DRAW_FIFTY_MOVES;
		} else if (countRepetitions() >= 3) {
			status = Status.DRAW_REPETITION;
		} else if (insufficientMaterial()) {
			status = Status.DRAW_MATERIAL;
		} else {
			status = Status.ONGOING;
		}
	}

	private int countRepetitions() {
		if (history.isEmpty()) return 0;
		String current = history.get(history.size() - 1);
		int n = 0;
		for (String h : history) if (h.equals(current)) n++;
		return n;
	}

	private boolean insufficientMaterial() {
		int minors = 0;
		int bishopColorMask = 0; // bit 1 = bishop on light square, bit 2 = on dark square
		boolean onlyBishops = true;
		for (int sq = 0; sq < 64; sq++) {
			int t = type(board[sq]);
			switch (t) {
				case EMPTY, KING -> {
				}
				case BISHOP -> {
					minors++;
					bishopColorMask |= ((file(sq) + rank(sq)) % 2 == 0) ? 2 : 1;
				}
				case KNIGHT -> {
					minors++;
					onlyBishops = false;
				}
				default -> {
					return false;
				}
			}
		}
		if (minors <= 1) return true;
		// Any number of bishops all on the same colour cannot mate.
		return onlyBishops && (bishopColorMask == 1 || bishopColorMask == 2);
	}

	/** Position key for repetition: placement, side, castling and en passant (only if capturable). */
	private String positionKey() {
		String fen = toFen();
		String[] parts = fen.split(" ");
		String ep = parts[3];
		if (!ep.equals("-") && !epCapturePossible()) ep = "-";
		return parts[0] + " " + parts[1] + " " + parts[2] + " " + ep;
	}

	private boolean epCapturePossible() {
		if (epSquare < 0) return false;
		for (Move m : legalMoves()) {
			if (m.to() == epSquare && type(board[m.from()]) == PAWN) return true;
		}
		return false;
	}

	// ---------------------------------------------------------------- FEN + save format

	public String toFen() {
		StringBuilder sb = new StringBuilder();
		for (int r = 7; r >= 0; r--) {
			int empty = 0;
			for (int f = 0; f < 8; f++) {
				int p = board[square(f, r)];
				if (p == EMPTY) {
					empty++;
				} else {
					if (empty > 0) sb.append(empty);
					empty = 0;
					sb.append(pieceChar(p));
				}
			}
			if (empty > 0) sb.append(empty);
			if (r > 0) sb.append('/');
		}
		sb.append(whiteToMove ? " w " : " b ");
		String c = ((castling & WK) != 0 ? "K" : "") + ((castling & WQ) != 0 ? "Q" : "")
				+ ((castling & BK) != 0 ? "k" : "") + ((castling & BQ) != 0 ? "q" : "");
		sb.append(c.isEmpty() ? "-" : c);
		sb.append(' ').append(epSquare < 0 ? "-" : squareName(epSquare));
		sb.append(' ').append(halfmoveClock).append(' ').append(fullmoveNumber);
		return sb.toString();
	}

	private static char pieceChar(int p) {
		char c = " pnbrqk".charAt(type(p));
		return p > 0 ? Character.toUpperCase(c) : c;
	}

	public void loadFen(String fen) {
		String[] parts = fen.trim().split("\\s+");
		java.util.Arrays.fill(board, EMPTY);
		int r = 7, f = 0;
		for (char ch : parts[0].toCharArray()) {
			if (ch == '/') {
				r--;
				f = 0;
			} else if (Character.isDigit(ch)) {
				f += ch - '0';
			} else {
				int t = " pnbrqk".indexOf(Character.toLowerCase(ch));
				if (t > 0 && f < 8 && r >= 0) board[square(f, r)] = Character.isUpperCase(ch) ? t : -t;
				f++;
			}
		}
		whiteToMove = parts.length < 2 || parts[1].equals("w");
		castling = 0;
		if (parts.length > 2) {
			if (parts[2].contains("K")) castling |= WK;
			if (parts[2].contains("Q")) castling |= WQ;
			if (parts[2].contains("k")) castling |= BK;
			if (parts[2].contains("q")) castling |= BQ;
		}
		epSquare = -1;
		if (parts.length > 3 && !parts[3].equals("-") && parts[3].length() == 2) {
			epSquare = square(parts[3].charAt(0) - 'a', parts[3].charAt(1) - '1');
		}
		halfmoveClock = parts.length > 4 ? Integer.parseInt(parts[4]) : 0;
		fullmoveNumber = parts.length > 5 ? Integer.parseInt(parts[5]) : 1;
		lastFrom = -1;
		lastTo = -1;
		status = Status.ONGOING;
		history.clear();
		history.add(positionKey());
		updateStatus();
	}

	/** Compact save string: FEN | lastFrom | lastTo | history (comma separated) | status. */
	public String serialize() {
		return toFen() + "|" + lastFrom + "|" + lastTo + "|" + String.join(",", history) + "|" + status.name();
	}

	public static ChessGame deserialize(String s) {
		ChessGame g = new ChessGame();
		if (s == null || s.isEmpty()) return g;
		try {
			String[] parts = s.split("\\|", -1);
			g.loadFen(parts[0]);
			g.lastFrom = Integer.parseInt(parts[1]);
			g.lastTo = Integer.parseInt(parts[2]);
			g.history.clear();
			if (!parts[3].isEmpty()) {
				for (String h : parts[3].split(",")) g.history.add(h);
			}
			g.status = Status.valueOf(parts[4]);
		} catch (RuntimeException e) {
			return new ChessGame();
		}
		return g.sane() ? g : new ChessGame();
	}

	/** One king each, no pawn on the first or last rank, squares in range, and no king left capturable. */
	private boolean sane() {
		if (!SaveCheck.cellOrNone(lastFrom, 64) || !SaveCheck.cellOrNone(lastTo, 64)) return false;
		if (!SaveCheck.allBetween(board, -KING, KING)) return false;
		int whiteKings = 0, blackKings = 0;
		for (int sq = 0; sq < 64; sq++) {
			if (board[sq] == KING) whiteKings++;
			if (board[sq] == -KING) blackKings++;
			if (type(board[sq]) == PAWN && (rank(sq) == 0 || rank(sq) == 7)) return false;
		}
		if (whiteKings != 1 || blackKings != 1) return false;
		if (epSquare != -1 && (epSquare < 0 || epSquare >= 64 || (rank(epSquare) != 2 && rank(epSquare) != 5))) return false;
		return !isInCheck(!whiteToMove);
	}

	// ---------------------------------------------------------------- testing

	/** Counts leaf nodes of the legal move tree (used to verify move generation). */
	public long perft(int depth) {
		if (depth == 0) return 1;
		long n = 0;
		for (int sq = 0; sq < 64; sq++) {
			List<Move> moves = new ArrayList<>();
			collectLegal(sq, moves);
			for (Move m : moves) {
				if (depth == 1) {
					n++;
				} else {
					ChessGame c = copyForSearch();
					c.makeRaw(m);
					n += c.perft(depth - 1);
				}
			}
		}
		return n;
	}
}
