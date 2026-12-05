package com.ruplebs.chass.io;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pure Java standard chess rules and state engine.
 * Supports:
 * - Legal moves generation and verification
 * - Castling (kingside and queenside) with through-check validation
 * - En passant captures with 1-turn expiration
 * - Pawn promotion (Queen, Rook, Bishop, Knight)
 * - Check, Checkmate, Stalemate detection
 * - 50-move rule, Threefold repetition, and Insufficient material draws
 * - Full move history recording in SAN and UCI format
 * - Material differential and captured pieces tracking
 * - Undo functionality with full state restoration
 */
public final class ChessGame {
    public static final char EMPTY = '.';

    private static final int[][] KNIGHT = {{-2,-1},{-2,1},{-1,-2},{-1,2},{1,-2},{1,2},{2,-1},{2,1}};
    private static final int[][] KING = {{-1,-1},{-1,0},{-1,1},{0,-1},{0,1},{1,-1},{1,0},{1,1}};
    private static final int[][] BISHOP = {{-1,-1},{-1,1},{1,-1},{1,1}};
    private static final int[][] ROOK = {{-1,0},{1,0},{0,-1},{0,1}};
    private static final char[] PROMO_PIECES = {'Q', 'R', 'B', 'N'};
    private static final int[] INITIAL_PIECE_COUNTS = {1, 2, 2, 2, 8};

    public enum Side {
        WHITE, BLACK;
        public Side opposite() { return this == WHITE ? BLACK : WHITE; }
        public int pawnForward() { return this == WHITE ? -1 : 1; }
    }

    public enum Outcome {
        PLAYING, WHITE_WINS, BLACK_WINS, STALEMATE, FIFTY, REPETITION, INSUFFICIENT
    }

    public enum MoveEvent {
        NORMAL, CAPTURE, CASTLE, PROMOTION, CHECK, CHECKMATE, DRAW
    }

    public static final class MoveRecord {
        public final int from;
        public final int to;
        public final char movingPiece;
        public final char capturedPiece;
        public final char promotion;
        public final boolean isCastle;
        public final boolean isEnPassant;
        public final String uci;
        public final String san;

        public MoveRecord(int from, int to, char movingPiece, char capturedPiece,
                          char promotion, boolean isCastle, boolean isEnPassant,
                          String uci, String san) {
            this.from = from;
            this.to = to;
            this.movingPiece = movingPiece;
            this.capturedPiece = capturedPiece;
            this.promotion = promotion;
            this.isCastle = isCastle;
            this.isEnPassant = isEnPassant;
            this.uci = uci;
            this.san = san;
        }
    }

    private char[] board = new char[64];
    private Side turn;
    private boolean wk, wq, bk, bq;
    private int enPassant, halfMoves, fullMoves;
    private Outcome outcome;
    private Map<String, Integer> positions = new HashMap<>();
    private final Deque<State> undoStack = new ArrayDeque<>();
    private final List<MoveRecord> moveHistory = new ArrayList<>();

    private int lastMoveFrom = -1;
    private int lastMoveTo = -1;

    public ChessGame() {
        reset();
    }

    public void reset() {
        Arrays.fill(board, EMPTY);
        putRow(0, "rnbqkbnr");
        putRow(1, "pppppppp");
        putRow(6, "PPPPPPPP");
        putRow(7, "RNBQKBNR");
        turn = Side.WHITE;
        wk = wq = bk = bq = true;
        enPassant = -1;
        halfMoves = 0;
        fullMoves = 1;
        outcome = Outcome.PLAYING;
        resigned = false;
        resignedSide = null;
        undoStack.clear();
        moveHistory.clear();
        positions = new HashMap<>();
        lastMoveFrom = -1;
        lastMoveTo = -1;
        remember();
    }

    public void setupCustomPosition(char[] customBoard, Side toMove) {
        System.arraycopy(customBoard, 0, board, 0, 64);
        this.turn = toMove;
        this.undoStack.clear();
        this.moveHistory.clear();
        this.outcome = Outcome.PLAYING;
        this.resigned = false;
        this.resignedSide = null;
        this.lastMoveFrom = -1;
        this.lastMoveTo = -1;
    }

    /**
     * Loads a standard FEN (Forsyth-Edwards Notation) position into the game.
     * Resets move history, updates castling/en-passant rights, and evaluates outcome.
     *
     * @param fen Standard FEN string (e.g. "r1bqkb1r/pppp1ppp/2n5/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 0 4")
     * @return true if FEN was parsed and loaded successfully, false if malformed
     */
    public boolean loadFen(String fen) {
        if (fen == null) return false;
        String clean = fen.trim();
        if (clean.isEmpty()) return false;
        String[] parts = clean.split("\\s+");
        if (parts.length < 1) return false;

        String[] ranks = parts[0].split("/");
        if (ranks.length != 8) return false;

        char[] newBoard = new char[64];
        Arrays.fill(newBoard, EMPTY);

        for (int r = 0; r < 8; r++) {
            String rank = ranks[r];
            int c = 0;
            for (int i = 0; i < rank.length(); i++) {
                char ch = rank.charAt(i);
                if (ch >= '1' && ch <= '8') {
                    c += (ch - '0');
                } else if ("prnbqkPRNBQK".indexOf(ch) >= 0) {
                    if (c >= 8) return false;
                    newBoard[i(r, c)] = ch;
                    c++;
                } else {
                    return false;
                }
            }
            if (c != 8) return false;
        }

        Side newTurn = Side.WHITE;
        if (parts.length > 1) {
            newTurn = "b".equalsIgnoreCase(parts[1]) ? Side.BLACK : Side.WHITE;
        }

        boolean newWk = false, newWq = false, newBk = false, newBq = false;
        if (parts.length > 2) {
            String rights = parts[2];
            newWk = rights.contains("K");
            newWq = rights.contains("Q");
            newBk = rights.contains("k");
            newBq = rights.contains("q");
        }

        int newEp = -1;
        if (parts.length > 3 && !"-".equals(parts[3])) {
            try {
                newEp = parse(parts[3]);
            } catch (Exception ignored) {
                newEp = -1;
            }
        }

        int newHalf = 0;
        if (parts.length > 4) {
            try {
                newHalf = Integer.parseInt(parts[4]);
            } catch (Exception ignored) {}
        }

        int newFull = 1;
        if (parts.length > 5) {
            try {
                newFull = Integer.parseInt(parts[5]);
            } catch (Exception ignored) {}
        }

        System.arraycopy(newBoard, 0, this.board, 0, 64);
        this.turn = newTurn;
        this.wk = newWk;
        this.wq = newWq;
        this.bk = newBk;
        this.bq = newBq;
        this.enPassant = newEp;
        this.halfMoves = newHalf;
        this.fullMoves = newFull;
        this.outcome = Outcome.PLAYING;
        this.resigned = false;
        this.resignedSide = null;
        this.undoStack.clear();
        this.moveHistory.clear();
        this.positions = new HashMap<>();
        this.lastMoveFrom = -1;
        this.lastMoveTo = -1;
        remember();
        this.outcome = outcome();
        return true;
    }

    public char pieceAt(int square) {
        return valid(square) ? board[square] : EMPTY;
    }

    public Side sideToMove() { return turn; }
    public boolean isGameOver() { return outcome != Outcome.PLAYING; }
    public Outcome getOutcome() { return outcome; }

    private boolean resigned = false;
    private Side resignedSide = null;

    public void resign(Side side) {
        if (outcome != Outcome.PLAYING) return;
        resigned = true;
        resignedSide = side;
        outcome = (side == Side.WHITE) ? Outcome.BLACK_WINS : Outcome.WHITE_WINS;
    }

    public boolean isResigned() { return resigned; }
    public Side getResignedSide() { return resignedSide; }

    public boolean isCurrentPlayerPiece(int square) {
        return pieceAt(square) != EMPTY && owns(pieceAt(square), turn);
    }

    public int legalMoveCount() {
        return legal(turn).size();
    }

    public boolean hasLegalMoves(Side side) {
        return !legal(side).isEmpty();
    }

    public boolean hasLegalMoves() {
        return !legal(turn).isEmpty();
    }

    public static boolean isWhite(char piece) {
        return piece >= 'A' && piece <= 'Z';
    }

    public int getLastMoveFrom() { return lastMoveFrom; }
    public int getLastMoveTo() { return lastMoveTo; }
    public List<MoveRecord> getHistory() { return Collections.unmodifiableList(moveHistory); }

    public Set<Integer> legalTargetsFrom(int from) {
        Set<Integer> targets = new LinkedHashSet<>();
        for (Move move : legal(turn)) {
            if (move.from == from) targets.add(move.to);
        }
        return targets;
    }

    public List<String> legalMovesUci() {
        List<String> moves = new ArrayList<>();
        for (Move move : legal(turn)) moves.add(move.uci());
        return moves;
    }

    public boolean isCheck() {
        return check(turn);
    }

    public int getKingSquareInCheck() {
        if (!check(turn)) return -1;
        char king = turn == Side.WHITE ? 'K' : 'k';
        for (int i = 0; i < 64; i++) {
            if (board[i] == king) return i;
        }
        return -1;
    }

    public boolean isPromotionMove(int from, int to) {
        if (!valid(from) || !valid(to)) return false;
        char p = board[from];
        if (Character.toUpperCase(p) != 'P') return false;
        int targetRow = row(to);
        return (turn == Side.WHITE && targetRow == 0) || (turn == Side.BLACK && targetRow == 7);
    }

    public char getCapturedPieceForMove(int from, int to) {
        if (!valid(from) || !valid(to)) return EMPTY;
        char moving = board[from];
        if (moving == EMPTY) return EMPTY;
        char target = board[to];
        if (target != EMPTY && isWhite(moving) != isWhite(target)) {
            return target;
        }
        if (Character.toUpperCase(moving) == 'P' && to == enPassant) {
            return isWhite(moving) ? 'p' : 'P';
        }
        return EMPTY;
    }

    public int getCapturedSquareForMove(int from, int to) {
        if (!valid(from) || !valid(to)) return -1;
        char moving = board[from];
        if (moving == EMPTY) return -1;
        char target = board[to];
        if (target != EMPTY && isWhite(moving) != isWhite(target)) {
            return to;
        }
        if (Character.toUpperCase(moving) == 'P' && to == enPassant) {
            return to + (isWhite(moving) ? 8 : -8);
        }
        return -1;
    }

    public MoveEvent tryMove(int from, int to) {
        return tryMoveWithPromotion(from, to, 'Q');
    }

    public MoveEvent tryMoveWithPromotion(int from, int to, char promotionPiece) {
        if (isGameOver() || !valid(from) || !valid(to)) return null;

        Move selected = null;
        char desiredPromo = Character.toUpperCase(promotionPiece);
        for (Move move : legal(turn)) {
            if (move.from == from && move.to == to) {
                if (move.promotion == 0) {
                    selected = move;
                    break;
                } else if (move.promotion == desiredPromo) {
                    selected = move;
                    break;
                }
            }
        }
        if (selected == null) return null;

        char moving = board[from];
        char captured = selected.enPassant ? (isWhite(moving) ? 'p' : 'P') : board[to];
        boolean isCastle = Character.toUpperCase(moving) == 'K' && Math.abs(to - from) == 2;
        String uci = selected.uci();

        // Generate SAN before applying
        String san = computeSan(selected);

        undoStack.push(snapshot());
        apply(selected, true);

        lastMoveFrom = from;
        lastMoveTo = to;

        MoveRecord record = new MoveRecord(from, to, moving, captured,
                selected.promotion, isCastle, selected.enPassant, uci, san);
        moveHistory.add(record);

        // Determine sound event
        if (outcome == Outcome.WHITE_WINS || outcome == Outcome.BLACK_WINS) {
            return MoveEvent.CHECKMATE;
        } else if (outcome != Outcome.PLAYING) {
            return MoveEvent.DRAW;
        } else if (check(turn)) {
            return MoveEvent.CHECK;
        } else if (selected.promotion != 0) {
            return MoveEvent.PROMOTION;
        } else if (isCastle) {
            return MoveEvent.CASTLE;
        } else if (captured != EMPTY) {
            return MoveEvent.CAPTURE;
        } else {
            return MoveEvent.NORMAL;
        }
    }

    public MoveEvent tryUciMove(String uci) {
        if (uci == null || (uci.length() != 4 && uci.length() != 5)) return null;
        int from = parse(uci.substring(0, 2));
        int to = parse(uci.substring(2, 4));
        if (from < 0 || to < 0) return null;
        char promo = uci.length() == 5 ? Character.toUpperCase(uci.charAt(4)) : 'Q';
        return tryMoveWithPromotion(from, to, promo);
    }

    public boolean undo() {
        if (undoStack.isEmpty()) return false;
        restore(undoStack.pop());
        if (!moveHistory.isEmpty()) {
            moveHistory.remove(moveHistory.size() - 1);
        }
        if (!moveHistory.isEmpty()) {
            MoveRecord last = moveHistory.get(moveHistory.size() - 1);
            lastMoveFrom = last.from;
            lastMoveTo = last.to;
        } else {
            lastMoveFrom = -1;
            lastMoveTo = -1;
        }
        return true;
    }

    public String toFen() {
        StringBuilder result = new StringBuilder();
        for (int r = 0; r < 8; r++) {
            int blanks = 0;
            for (int c = 0; c < 8; c++) {
                char p = board[i(r, c)];
                if (p == EMPTY) {
                    blanks++;
                } else {
                    if (blanks > 0) {
                        result.append(blanks);
                        blanks = 0;
                    }
                    result.append(p);
                }
            }
            if (blanks > 0) result.append(blanks);
            if (r < 7) result.append('/');
        }
        String rights = (wk ? "K" : "") + (wq ? "Q" : "") + (bk ? "k" : "") + (bq ? "q" : "");
        return result.toString() + (turn == Side.WHITE ? " w " : " b ") +
                (rights.isEmpty() ? "-" : rights) + " " +
                (enPassant < 0 ? "-" : name(enPassant)) + " " +
                halfMoves + " " + fullMoves;
    }

    public String toPgn() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < moveHistory.size(); i++) {
            if (i % 2 == 0) {
                int moveNum = (i / 2) + 1;
                sb.append(moveNum).append(". ");
            }
            sb.append(moveHistory.get(i).san).append(" ");
        }
        return sb.toString().trim();
    }

    public boolean hasCastlingWk() { return wk; }
    public boolean hasCastlingWq() { return wq; }
    public boolean hasCastlingBk() { return bk; }
    public boolean hasCastlingBq() { return bq; }
    public int getEnPassantSquare() { return enPassant; }
    public int getHalfMoves() { return halfMoves; }
    public int getFullMoves() { return fullMoves; }

    public String describePosition() {
        if (resigned) {
            return (resignedSide == Side.WHITE) ? "White resigned — Black wins!" : "Black resigned — White wins!";
        }
        switch (outcome) {
            case WHITE_WINS: return "Checkmate — White wins!";
            case BLACK_WINS: return "Checkmate — Black wins!";
            case STALEMATE: return "Draw — Stalemate";
            case FIFTY: return "Draw — 50-move rule";
            case REPETITION: return "Draw — Threefold repetition";
            case INSUFFICIENT: return "Draw — Insufficient material";
            default:
                String text = turn == Side.WHITE ? "White to move" : "Black to move";
                return check(turn) ? text + " (Check!)" : text;
        }
    }

    public List<Character> getWhiteCaptured() {
        return getCapturedWhitePieces();
    }

    public List<Character> getBlackCaptured() {
        return getCapturedBlackPieces();
    }

    /**
     * Returns the list of White pieces that have been captured ('Q', 'R', 'B', 'N', 'P').
     * Sorted by piece value descending: Queen -> Rook -> Bishop -> Knight -> Pawn.
     */
    public List<Character> getCapturedWhitePieces() {
        List<Character> list = new ArrayList<>();
        int[] initial = countPieces(true);
        int[] current = currentCount(true);
        char[] pieces = {'Q', 'R', 'B', 'N', 'P'};
        for (int idx = 0; idx < pieces.length; idx++) {
            int diff = initial[idx] - current[idx];
            for (int k = 0; k < diff; k++) {
                list.add(pieces[idx]);
            }
        }
        return list;
    }

    /**
     * Returns the list of Black pieces that have been captured ('q', 'r', 'b', 'n', 'p').
     * Sorted by piece value descending: Queen -> Rook -> Bishop -> Knight -> Pawn.
     */
    public List<Character> getCapturedBlackPieces() {
        List<Character> list = new ArrayList<>();
        int[] initial = countPieces(false);
        int[] current = currentCount(false);
        char[] pieces = {'q', 'r', 'b', 'n', 'p'};
        for (int idx = 0; idx < pieces.length; idx++) {
            int diff = initial[idx] - current[idx];
            for (int k = 0; k < diff; k++) {
                list.add(pieces[idx]);
            }
        }
        return list;
    }

    public int getMaterialScoreDiff() {
        int white = 0, black = 0;
        for (int i = 0; i < 64; i++) {
            char p = board[i];
            if (p == EMPTY) continue;
            int val = pieceValue(Character.toUpperCase(p));
            if (isWhite(p)) white += val;
            else black += val;
        }
        return white - black;
    }

    private static int pieceValue(char p) {
        switch (p) {
            case 'P': return 1;
            case 'N':
            case 'B': return 3;
            case 'R': return 5;
            case 'Q': return 9;
            default: return 0;
        }
    }

    private int[] countPieces(boolean white) {
        // Standard counts: Q:1, R:2, B:2, N:2, P:8
        return INITIAL_PIECE_COUNTS;
    }

    private int[] currentCount(boolean white) {
        int q = 0, r = 0, b = 0, n = 0, p = 0;
        for (int i = 0; i < 64; i++) {
            char piece = board[i];
            if (piece == EMPTY) continue;
            if (isWhite(piece) == white) {
                switch (Character.toUpperCase(piece)) {
                    case 'Q': q++; break;
                    case 'R': r++; break;
                    case 'B': b++; break;
                    case 'N': n++; break;
                    case 'P': p++; break;
                }
            }
        }
        return new int[]{q, r, b, n, p};
    }

    public List<Move> legal(Side side) {
        List<Move> answer = new ArrayList<>();
        FastState before = fastSnapshot();
        for (Move move : pseudo(side)) {
            apply(move, false);
            boolean unsafe = check(side);
            fastRestore(before);
            if (!unsafe) answer.add(move);
        }
        return answer;
    }

    /**
     * केवल वैध कैप्चर और प्रमोशन चालें लौटाता है (क्विएसेंस सर्च के तीव्र निष्पादन हेतु)।
     */
    public List<Move> legalCaptures(Side side) {
        List<Move> answer = new ArrayList<>();
        FastState before = fastSnapshot();
        for (Move move : pseudo(side)) {
            if (board[move.to] != EMPTY || move.enPassant || move.promotion != 0) {
                apply(move, false);
                boolean unsafe = check(side);
                fastRestore(before);
                if (!unsafe) answer.add(move);
            }
        }
        return answer;
    }

    private List<Move> pseudo(Side side) {
        List<Move> moves = new ArrayList<>();
        for (int from = 0; from < 64; from++) {
            char p = board[from];
            if (p == EMPTY || !owns(p, side)) continue;
            switch (Character.toUpperCase(p)) {
                case 'P': pawn(moves, from, side); break;
                case 'N': steps(moves, from, side, KNIGHT); break;
                case 'B': slides(moves, from, side, BISHOP); break;
                case 'R': slides(moves, from, side, ROOK); break;
                case 'Q': slides(moves, from, side, BISHOP); slides(moves, from, side, ROOK); break;
                case 'K': steps(moves, from, side, KING); castle(moves, from, side); break;
            }
        }
        return moves;
    }

    private void pawn(List<Move> moves, int from, Side side) {
        int r = row(from), c = col(from), forward = r + side.pawnForward();
        if (inside(forward, c) && board[i(forward, c)] == EMPTY) {
            pawnMove(moves, from, i(forward, c), side, false);
            int start = side == Side.WHITE ? 6 : 1;
            if (r == start && board[i(r + 2 * side.pawnForward(), c)] == EMPTY) {
                moves.add(new Move(from, i(r + 2 * side.pawnForward(), c), (char)0, false));
            }
        }
        for (int dc = -1; dc <= 1; dc += 2) {
            int tr = r + side.pawnForward(), tc = c + dc;
            if (!inside(tr, tc)) continue;
            int to = i(tr, tc);
            if (board[to] != EMPTY && owns(board[to], side.opposite())) {
                pawnMove(moves, from, to, side, false);
            } else if (to == enPassant) {
                int captured = to + (side == Side.WHITE ? 8 : -8);
                if (valid(captured) && board[captured] == (side == Side.WHITE ? 'p' : 'P')) {
                    moves.add(new Move(from, to, (char)0, true));
                }
            }
        }
    }

    private void pawnMove(List<Move> moves, int from, int to, Side side, boolean ep) {
        if (row(to) == (side == Side.WHITE ? 0 : 7)) {
            for (char p : PROMO_PIECES) {
                moves.add(new Move(from, to, p, ep));
            }
        } else {
            moves.add(new Move(from, to, (char)0, ep));
        }
    }

    private void steps(List<Move> moves, int from, Side side, int[][] deltas) {
        for (int[] d : deltas) {
            int r = row(from) + d[0], c = col(from) + d[1];
            if (inside(r, c)) {
                int to = i(r, c);
                if (board[to] == EMPTY || owns(board[to], side.opposite())) {
                    moves.add(new Move(from, to, (char)0, false));
                }
            }
        }
    }

    private void slides(List<Move> moves, int from, Side side, int[][] directions) {
        for (int[] d : directions) {
            int r = row(from) + d[0], c = col(from) + d[1];
            while (inside(r, c)) {
                int to = i(r, c);
                if (board[to] == EMPTY) {
                    moves.add(new Move(from, to, (char)0, false));
                } else {
                    if (owns(board[to], side.opposite())) {
                        moves.add(new Move(from, to, (char)0, false));
                    }
                    break;
                }
                r += d[0];
                c += d[1];
            }
        }
    }

    private void castle(List<Move> moves, int from, Side side) {
        int r = side == Side.WHITE ? 7 : 0;
        if (from != i(r, 4) || check(side)) return;
        char rook = side == Side.WHITE ? 'R' : 'r';
        Side foe = side.opposite();
        if ((side == Side.WHITE ? wk : bk) &&
                board[i(r, 5)] == EMPTY && board[i(r, 6)] == EMPTY &&
                board[i(r, 7)] == rook &&
                !attacked(i(r, 5), foe) && !attacked(i(r, 6), foe)) {
            moves.add(new Move(from, i(r, 6), (char)0, false));
        }
        if ((side == Side.WHITE ? wq : bq) &&
                board[i(r, 1)] == EMPTY && board[i(r, 2)] == EMPTY && board[i(r, 3)] == EMPTY &&
                board[i(r, 0)] == rook &&
                !attacked(i(r, 3), foe) && !attacked(i(r, 2), foe)) {
            moves.add(new Move(from, i(r, 2), (char)0, false));
        }
    }

    public void apply(Move move, boolean recorded) {
        char moving = board[move.from];
        char captured = board[move.to];
        int capturedAt = move.to;
        board[move.from] = EMPTY;

        if (move.enPassant) {
            capturedAt = move.to + (isWhite(moving) ? 8 : -8);
            captured = board[capturedAt];
            board[capturedAt] = EMPTY;
        }

        board[move.to] = move.promotion == 0 ? moving : (isWhite(moving) ? move.promotion : Character.toLowerCase(move.promotion));

        if (Character.toUpperCase(moving) == 'K' && Math.abs(move.to - move.from) == 2) {
            int rf = move.to > move.from ? move.from + 3 : move.from - 4;
            int rt = move.to > move.from ? move.from + 1 : move.from - 1;
            board[rt] = board[rf];
            board[rf] = EMPTY;
        }

        rights(moving, move.from, captured, capturedAt);
        enPassant = Character.toUpperCase(moving) == 'P' && Math.abs(move.to - move.from) == 16 ?
                (move.to + move.from) / 2 : -1;
        halfMoves = (Character.toUpperCase(moving) == 'P' || captured != EMPTY) ? 0 : halfMoves + 1;
        if (turn == Side.BLACK) fullMoves++;
        turn = turn.opposite();

        if (recorded) {
            remember();
            outcome = outcome();
        }
    }

    private void rights(char moving, int from, char captured, int capturedAt) {
        if (moving == 'K') { wk = false; wq = false; }
        if (moving == 'k') { bk = false; bq = false; }
        if (moving == 'R') { if (from == i(7, 0)) wq = false; if (from == i(7, 7)) wk = false; }
        if (moving == 'r') { if (from == i(0, 0)) bq = false; if (from == i(0, 7)) bk = false; }
        if (captured == 'R') { if (capturedAt == i(7, 0)) wq = false; if (capturedAt == i(7, 7)) wk = false; }
        if (captured == 'r') { if (capturedAt == i(0, 0)) bq = false; if (capturedAt == i(0, 7)) bk = false; }
    }

    private Outcome outcome() {
        List<Move> moves = legal(turn);
        if (moves.isEmpty()) {
            return check(turn) ? (turn == Side.WHITE ? Outcome.BLACK_WINS : Outcome.WHITE_WINS) : Outcome.STALEMATE;
        }
        if (insufficient()) return Outcome.INSUFFICIENT;
        if (halfMoves >= 100) return Outcome.FIFTY;
        Integer seen = positions.get(key());
        return seen != null && seen >= 3 ? Outcome.REPETITION : Outcome.PLAYING;
    }

    private boolean insufficient() {
        int minors = 0, bishops = 0, bishopColour = -1, knights = 0;
        for (int square = 0; square < 64; square++) {
            char p = Character.toUpperCase(board[square]);
            if (p == EMPTY || p == 'K') continue;
            if (p == 'P' || p == 'R' || p == 'Q') return false;
            if (p == 'N') { knights++; minors++; }
            if (p == 'B') {
                bishops++; minors++;
                int shade = (row(square) + col(square)) & 1;
                if (bishopColour < 0) bishopColour = shade;
                else if (bishopColour != shade) return false;
            }
        }
        return minors <= 1 || (knights == 0 && bishops > 0 && bishopColour >= 0);
    }

    public boolean check(Side side) {
        char king = side == Side.WHITE ? 'K' : 'k';
        int where = -1;
        for (int z = 0; z < 64; z++) {
            if (board[z] == king) { where = z; break; }
        }
        return where < 0 || attacked(where, side.opposite());
    }

    private boolean attacked(int target, Side attacker) {
        int r = row(target), c = col(target), pr = r - attacker.pawnForward();
        char pawn = attacker == Side.WHITE ? 'P' : 'p';
        if (inside(pr, c - 1) && board[i(pr, c - 1)] == pawn) return true;
        if (inside(pr, c + 1) && board[i(pr, c + 1)] == pawn) return true;
        char knight = attacker == Side.WHITE ? 'N' : 'n';
        for (int[] d : KNIGHT) {
            int sr = r - d[0], sc = c - d[1];
            if (inside(sr, sc) && board[i(sr, sc)] == knight) return true;
        }
        char king = attacker == Side.WHITE ? 'K' : 'k';
        for (int[] d : KING) {
            int sr = r - d[0], sc = c - d[1];
            if (inside(sr, sc) && board[i(sr, sc)] == king) return true;
        }
        return slider(r, c, attacker, BISHOP, 'B') || slider(r, c, attacker, ROOK, 'R');
    }

    private boolean slider(int r, int c, Side attacker, int[][] dirs, char type) {
        char primary = attacker == Side.WHITE ? type : Character.toLowerCase(type);
        char queen = attacker == Side.WHITE ? 'Q' : 'q';
        for (int[] d : dirs) {
            int sr = r + d[0], sc = c + d[1];
            while (inside(sr, sc)) {
                char p = board[i(sr, sc)];
                if (p != EMPTY) {
                    if (p == primary || p == queen) return true;
                    break;
                }
                sr += d[0]; sc += d[1];
            }
        }
        return false;
    }

    private String computeSan(Move move) {
        char p = Character.toUpperCase(board[move.from]);
        if (p == 'K' && Math.abs(move.to - move.from) == 2) {
            return move.to > move.from ? "O-O" : "O-O-O";
        }
        StringBuilder sb = new StringBuilder();
        if (p != 'P') {
            sb.append(p);
        } else if (col(move.from) != col(move.to)) {
            sb.append((char)('a' + col(move.from))).append('x');
        }
        if (p != 'P' && (board[move.to] != EMPTY || move.enPassant)) {
            sb.append('x');
        }
        sb.append(name(move.to));
        if (move.promotion != 0) {
            sb.append('=').append(Character.toUpperCase(move.promotion));
        }

        // Test if this move leads to check or checkmate
        FastState s = fastSnapshot();
        apply(move, false);
        boolean inCheck = check(turn);
        boolean mate = inCheck && legal(turn).isEmpty();
        fastRestore(s);

        if (mate) sb.append('#');
        else if (inCheck) sb.append('+');
        return sb.toString();
    }

    private void remember() {
        String key = key();
        positions.put(key, positions.containsKey(key) ? positions.get(key) + 1 : 1);
    }

    private String key() {
        return new String(board) + "|" + turn + "|" +
                (wk ? "K" : "") + (wq ? "Q" : "") + (bk ? "k" : "") + (bq ? "q" : "") + "|" +
                enPassant;
    }

    public State snapshot() {
        return new State(board, turn, wk, wq, bk, bq, enPassant, halfMoves, fullMoves, outcome, positions, lastMoveFrom, lastMoveTo);
    }

    public ChessGame copy() {
        ChessGame clone = new ChessGame();
        clone.restore(this.snapshot());
        return clone;
    }

    public void restore(State s) {
        board = s.board.clone();
        turn = s.turn;
        wk = s.wk;
        wq = s.wq;
        bk = s.bk;
        bq = s.bq;
        enPassant = s.ep;
        halfMoves = s.half;
        fullMoves = s.fm;
        outcome = s.outcome;
        positions = new HashMap<>(s.positions);
        lastMoveFrom = s.lastFrom;
        lastMoveTo = s.lastTo;
    }

    public FastState fastSnapshot() {
        FastState s = new FastState();
        System.arraycopy(board, 0, s.board, 0, 64);
        s.turn = turn;
        s.wk = wk; s.wq = wq; s.bk = bk; s.bq = bq;
        s.ep = enPassant;
        s.half = halfMoves;
        s.fm = fullMoves;
        return s;
    }

    public void fastRestore(FastState s) {
        System.arraycopy(s.board, 0, board, 0, 64);
        turn = s.turn;
        wk = s.wk; wq = s.wq; bk = s.bk; bq = s.bq;
        enPassant = s.ep;
        halfMoves = s.half;
        fullMoves = s.fm;
    }

    public void applyNullMove() {
        turn = turn.opposite();
        enPassant = -1;
    }

    private void putRow(int r, String text) {
        for (int c = 0; c < 8; c++) board[i(r, c)] = text.charAt(c);
    }

    private static boolean owns(char p, Side side) {
        return p != EMPTY && isWhite(p) == (side == Side.WHITE);
    }

    public static boolean inside(int r, int c) { return r >= 0 && r < 8 && c >= 0 && c < 8; }
    public static boolean valid(int n) { return n >= 0 && n < 64; }
    public static int i(int r, int c) { return r * 8 + c; }
    public static int row(int n) { return n / 8; }
    public static int col(int n) { return n % 8; }
    public static String name(int n) { return "" + (char)('a' + col(n)) + (char)('8' - row(n)); }

    public static int parse(String s) {
        if (s == null || s.length() != 2 || s.charAt(0) < 'a' || s.charAt(0) > 'h' ||
                s.charAt(1) < '1' || s.charAt(1) > '8') return -1;
        return i('8' - s.charAt(1), s.charAt(0) - 'a');
    }

    public static final class Move {
        public final int from, to;
        public final char promotion;
        public final boolean enPassant;

        public Move(int f, int t, char p, boolean e) {
            from = f; to = t; promotion = p; enPassant = e;
        }

        public String uci() {
            return name(from) + name(to) +
                    (promotion == 0 ? "" : String.valueOf(Character.toLowerCase(promotion)));
        }
    }

    public static final class FastState {
        final char[] board = new char[64];
        Side turn;
        boolean wk, wq, bk, bq;
        int ep, half, fm;
    }

    public static final class State {
        final char[] board;
        final Side turn;
        final boolean wk, wq, bk, bq;
        final int ep, half, fm;
        final Outcome outcome;
        final Map<String, Integer> positions;
        final int lastFrom, lastTo;

        State(char[] a, Side t, boolean ak, boolean aq, boolean bkx, boolean bqx,
              int e, int h, int f, Outcome o, Map<String, Integer> p, int lf, int lt) {
            board = a.clone();
            turn = t;
            wk = ak;
            wq = aq;
            bk = bkx;
            bq = bqx;
            ep = e;
            half = h;
            fm = f;
            outcome = o;
            positions = new HashMap<>(p);
            lastFrom = lf;
            lastTo = lt;
        }
    }
}
