package com.ruplebs.chass.io;

public final class MoveDescriber {

    private MoveDescriber() {}

    public static String describe(ChessGame game, int from, int to, char promo, String san, boolean isPlayer) {
        String actor = isPlayer ? "You" : "Computer";
        if (san == null || san.isEmpty()) {
            return actor + " moved a piece";
        }

        if (san.equals("O-O")) {
            return actor + " castled Kingside (O-O)";
        }
        if (san.equals("O-O-O")) {
            return actor + " castled Queenside (O-O-O)";
        }

        char piece = game != null ? game.pieceAt(to) : ChessGame.EMPTY;
        if (piece == ChessGame.EMPTY && game != null) {
            piece = game.pieceAt(from);
        }

        String pieceName = getPieceName(piece);
        String targetSquare = sqToString(to);
        boolean isCapture = san.contains("x");
        boolean isCheck = san.contains("+");
        boolean isMate = san.contains("#");

        StringBuilder sb = new StringBuilder();
        sb.append(actor).append(" ");

        if (isCapture) {
            sb.append("captured on ").append(targetSquare).append(" with ").append(pieceName);
        } else {
            sb.append("moved ").append(pieceName).append(" to ").append(targetSquare);
        }

        if (promo != 0 && promo != ' ') {
            sb.append(" (Promoted to ").append(getPieceName(promo)).append(")");
        }

        if (isMate) {
            sb.append(" — CHECKMATE! (#)");
        } else if (isCheck) {
            sb.append(" — CHECK! (+)");
        } else {
            sb.append(" (").append(san).append(")");
        }

        return sb.toString();
    }

    public static String getPieceName(char p) {
        switch (Character.toUpperCase(p)) {
            case 'P': return "Pawn";
            case 'N': return "Knight";
            case 'B': return "Bishop";
            case 'R': return "Rook";
            case 'Q': return "Queen";
            case 'K': return "King";
            default:  return "Piece";
        }
    }

    public static String sqToString(int sq) {
        if (sq < 0 || sq >= 64) return "";
        char file = (char) ('a' + (sq % 8));
        int rank = 8 - (sq / 8);
        return "" + file + rank;
    }
}
