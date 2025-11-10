package src.pas.othello.heuristics;


// SYSTEM IMPORTS
import edu.bu.pas.othello.traversal.Node;


// JAVA PROJECT IMPORTS



public class Heuristics
    extends Object
{

    public static double calculateHeuristicValue(Node node)
    {
        // TODO: complete me!
        if (node == null)
        {
            return 0.0;
        }

        if (node.isTerminal())
        {
            return node.getTerminalUtility();
        }

        final edu.bu.pas.othello.game.Game.GameView view = node.getGameView();
        final edu.bu.pas.othello.game.PlayerType maxPlayer = node.getMaxPlayerType();
        final edu.bu.pas.othello.game.PlayerType minPlayer =
            (maxPlayer == edu.bu.pas.othello.game.PlayerType.BLACK)
                ? edu.bu.pas.othello.game.PlayerType.WHITE
                : edu.bu.pas.othello.game.PlayerType.BLACK;
        final edu.bu.pas.othello.game.PlayerType[][] cells = view.getCells();

        final int numRows = cells.length;
        final int numCols = (numRows > 0) ? cells[0].length : 0;

        int maxDiscCount = 0;
        int minDiscCount = 0;
        int emptyCount = 0;
        int maxCornerCount = 0;
        int minCornerCount = 0;
        int maxEdgeCount = 0;
        int minEdgeCount = 0;
        int totalEdgeSquares = 0;

        for (int r = 0; r < numRows; r++)
        {
            final edu.bu.pas.othello.game.PlayerType[] row = cells[r];
            for (int c = 0; c < numCols; c++)
            {
                final edu.bu.pas.othello.game.PlayerType cell = row[c];
                final boolean isCorner =
                    (r == 0 || r == numRows - 1) && (c == 0 || c == numCols - 1);
                final boolean isEdge =
                    !isCorner && (r == 0 || r == numRows - 1 || c == 0 || c == numCols - 1);
                if (isEdge)
                {
                    totalEdgeSquares++;
                }

                if (cell == null)
                {
                    emptyCount++;
                    continue;
                }

                if (cell == maxPlayer)
                {
                    maxDiscCount++;
                    if (isCorner)
                    {
                        maxCornerCount++;
                    }
                    else if (isEdge)
                    {
                        maxEdgeCount++;
                    }
                }
                else if (cell == minPlayer)
                {
                    minDiscCount++;
                    if (isCorner)
                    {
                        minCornerCount++;
                    }
                    else if (isEdge)
                    {
                        minEdgeCount++;
                    }
                }
            }
        }

        final java.util.Set<edu.bu.pas.othello.utils.Coordinate> maxFrontier =
            view.getFrontier(maxPlayer);
        final java.util.Set<edu.bu.pas.othello.utils.Coordinate> minFrontier =
            view.getFrontier(minPlayer);

        final int maxMobility = (maxFrontier != null) ? maxFrontier.size() : 0;
        final int minMobility = (minFrontier != null) ? minFrontier.size() : 0;

        final int[][] cornerCoordinates = new int[][] {
            {0, 0},
            {0, numCols - 1},
            {numRows - 1, 0},
            {numRows - 1, numCols - 1}
        };
        final int[][][] cornerAdjacencyOffsets = new int[][][] {
            {{0, 1}, {1, 0}, {1, 1}},
            {{0, -1}, {1, 0}, {1, -1}},
            {{0, 1}, {-1, 0}, {-1, 1}},
            {{0, -1}, {-1, 0}, {-1, -1}}
        };

        int maxCornerAdjacency = 0;
        int minCornerAdjacency = 0;
        int totalAdjacencySquares = 0;

        for (int i = 0; i < cornerCoordinates.length; i++)
        {
            final int cornerRow = cornerCoordinates[i][0];
            final int cornerCol = cornerCoordinates[i][1];
            if (cornerRow < 0 || cornerRow >= numRows ||
                cornerCol < 0 || cornerCol >= numCols)
            {
                continue;
            }

            final edu.bu.pas.othello.game.PlayerType cornerOccupant =
                cells[cornerRow][cornerCol];

            if (cornerOccupant != null)
            {
                continue;
            }

            final int[][] offsets = cornerAdjacencyOffsets[i];
            for (int[] offset : offsets)
            {
                final int adjRow = cornerRow + offset[0];
                final int adjCol = cornerCol + offset[1];

                if (adjRow < 0 || adjRow >= numRows || adjCol < 0 || adjCol >= numCols)
                {
                    continue;
                }

                totalAdjacencySquares++;
                final edu.bu.pas.othello.game.PlayerType adjacentOccupant =
                    cells[adjRow][adjCol];
                if (adjacentOccupant == null)
                {
                    continue;
                }

                if (adjacentOccupant == maxPlayer)
                {
                    maxCornerAdjacency++;
                }
                else if (adjacentOccupant == minPlayer)
                {
                    minCornerAdjacency++;
                }
            }
        }

        final double discHeuristic =
            (maxDiscCount + minDiscCount > 0)
                ? (100.0 * (maxDiscCount - minDiscCount) /
                   (double) (maxDiscCount + minDiscCount))
                : 0.0;

        final double mobilityHeuristic =
            (maxMobility + minMobility > 0)
                ? (100.0 * (maxMobility - minMobility) /
                   (double) (maxMobility + minMobility))
                : 0.0;

        final double cornerHeuristic =
            (numRows > 0 && numCols > 0)
                ? (100.0 * (maxCornerCount - minCornerCount) / 4.0)
                : 0.0;

        final double cornerAdjacencyHeuristic =
            (totalAdjacencySquares > 0)
                ? (-100.0 * (maxCornerAdjacency - minCornerAdjacency) /
                   (double) totalAdjacencySquares)
                : 0.0;

        final double edgeHeuristic =
            (totalEdgeSquares > 0)
                ? (100.0 * (maxEdgeCount - minEdgeCount) /
                   (double) totalEdgeSquares)
                : 0.0;

        final double parityHeuristic = (emptyCount % 2 == 0) ? 10.0 : -10.0;

        return (0.4 * discHeuristic) +
               (0.3 * mobilityHeuristic) +
               (0.2 * cornerHeuristic) +
               (0.15 * cornerAdjacencyHeuristic) +
               (0.1 * edgeHeuristic) +
               (0.05 * parityHeuristic);
    }

}
