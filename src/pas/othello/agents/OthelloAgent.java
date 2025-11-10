package src.pas.othello.agents;


// SYSTEM IMPORTS
import java.util.ArrayList;
import java.util.List;
import java.util.Random;


// JAVA PROJECT IMPORTS
import edu.bu.pas.othello.agents.Agent;
import edu.bu.pas.othello.agents.TimedTreeSearchAgent;
import edu.bu.pas.othello.game.Game.GameView;
import edu.bu.pas.othello.game.PlayerType;
import edu.bu.pas.othello.traversal.Node;
import edu.bu.pas.othello.utils.Coordinate;


public class OthelloAgent
    extends TimedTreeSearchAgent
{

    public static class OthelloNode
        extends Node
    {
        public OthelloNode(final PlayerType maxPlayerType,  // who is MAX (me)
                           final GameView gameView,         // current state of the game
                           final int depth)                 // the depth of this node
        {
            super(maxPlayerType, gameView, depth);
        }
       
        @Override
        public double getTerminalUtility()
        {
            final GameView view = this.getGameView();
            final PlayerType maxPlayer = this.getMaxPlayerType();
            final PlayerType minPlayer = (maxPlayer == PlayerType.BLACK)
                                        ? PlayerType.WHITE : PlayerType.BLACK;

            final PlayerType[][] cells = view.getCells();
            final int numRows = cells.length;
            final int numCols = (numRows > 0) ? cells[0].length : 0;
            final int boardCapacity = Math.max(1, numRows * numCols);
            final double C = 100.0; 

  
            final boolean maxTimedOut =
                (maxPlayer == PlayerType.BLACK)
                    ? view.getNumBlackPlayerTimeoutsBeforeAutoLoss() <= 0
                    : view.getNumWhitePlayerTimeoutsBeforeAutoLoss() <= 0;
            final boolean minTimedOut =
                (minPlayer == PlayerType.BLACK)
                    ? view.getNumBlackPlayerTimeoutsBeforeAutoLoss() <= 0
                    : view.getNumWhitePlayerTimeoutsBeforeAutoLoss() <= 0;

            if (maxTimedOut && !minTimedOut) return -C;
            if (!maxTimedOut && minTimedOut) return  C;

            int maxCount = 0, minCount = 0;
            for (final PlayerType[] row : cells)
                for (final PlayerType cell : row) {
                    if (cell == maxPlayer) maxCount++;
                    else if (cell == minPlayer) minCount++;
                }

            
            final double diff = (double)(maxCount - minCount);
            return C * (diff / boardCapacity);
        }

        

        @Override
        public List<Node> getChildren()
        {
            final List<Node> children = new ArrayList<>();

            final GameView view = this.getGameView();
            final PlayerType currentPlayer = this.getCurrentPlayerType();
            final PlayerType nextPlayer =
                edu.bu.pas.othello.game.Game.getOtherPlayerType(currentPlayer);


            final java.util.Set<Coordinate> legalMoves = view.getFrontier(currentPlayer);


            if (legalMoves == null || legalMoves.isEmpty()) {
                final edu.bu.pas.othello.game.Game passGame =
                    new edu.bu.pas.othello.game.Game(view);
                passGame.setCurrentPlayerType(nextPlayer);
                passGame.setTurnNumber(view.getTurnNumber() + 1);
                passGame.calculateFrontiers();

                final OthelloNode passChild =
                    new OthelloNode(this.getMaxPlayerType(),
                                    passGame.getView(),
                                    this.getDepth() + 1);
                passChild.setLastMove(null); // null = pass
                children.add(passChild);
                return children;
            }
            for (final Coordinate move : legalMoves) {
                final edu.bu.pas.othello.game.Game nextGame =
                    new edu.bu.pas.othello.game.Game(view);
                nextGame.applyMove(move);
                nextGame.setCurrentPlayerType(nextPlayer);
                nextGame.setTurnNumber(view.getTurnNumber() + 1);
                nextGame.calculateFrontiers();

                final OthelloNode child =
                    new OthelloNode(this.getMaxPlayerType(),
                                    nextGame.getView(),
                                    this.getDepth() + 1);
                child.setLastMove(move);
                children.add(child);
            }

            return children;
        }

    }


    private final Random random;

    public OthelloAgent(final PlayerType myPlayerType,
                        final long maxMoveThinkingTimeInMS)
    {
        super(myPlayerType,
              maxMoveThinkingTimeInMS);
        this.random = new Random();
    }

    public final Random getRandom() { return this.random; }

    @Override
    public OthelloNode makeRootNode(final GameView game)
    {
        // if you change OthelloNode's constructor, you will want to change this!
        // Note: I am starting the initial depth at 0 (because I like to count up)
        //       change this if you want to count depth differently
        return new OthelloNode(this.getMyPlayerType(), game, 0);
    }

    @Override
    public Node treeSearch(Node n)
    {
        // TODO: complete me!
        if (n == null)
        {
            return null;
        }

        final class SearchResult
        {
            final double value;
            final Node bestChild;

            SearchResult(final double value, final Node bestChild)
            {
                this.value = value;
                this.bestChild = bestChild;
            }
        }

        final class AlphaBeta
        {
            private static final int MAX_DEPTH = 4;

            SearchResult evaluate(final Node node,
                                  final int depthRemaining,
                                  final boolean maximizingPlayer,
                                  double alpha,
                                  double beta)
            {
                if (depthRemaining == 0) {
                    final double hv = src.pas.othello.heuristics.Heuristics.calculateHeuristicValue(node);
                    node.setUtilityValue(hv);
                    return new SearchResult(hv, null);
                }

           
            final java.util.List<Node> children = node.getChildren();
            if (children.isEmpty()) {
        
                final double tv = node.getTerminalUtility();
                node.setUtilityValue(tv);
                return new SearchResult(tv, null);
            }

            final java.util.List<Node> orderedChildren =
                src.pas.othello.ordering.MoveOrderer.orderChildren(children);

                Node bestChild = null;
                double bestValue = maximizingPlayer
                                   ? Double.NEGATIVE_INFINITY
                                   : Double.POSITIVE_INFINITY;

                for (final Node child : orderedChildren)
                {
                    final SearchResult childResult =
                        this.evaluate(child,
                                      depthRemaining - 1,
                                      !maximizingPlayer,
                                      alpha,
                                      beta);

                    final double childValue = childResult.value;
                    child.setUtilityValue(childValue);

                    if (maximizingPlayer)
                    {
                        if (childValue > bestValue)
                        {
                            bestValue = childValue;
                            bestChild = child;
                        }
                        alpha = Math.max(alpha, bestValue);
                    }
                    else
                    {
                        if (childValue < bestValue)
                        {
                            bestValue = childValue;
                            bestChild = child;
                        }
                        beta = Math.min(beta, bestValue);
                    }

                    if (beta <= alpha)
                    {
                        break;
                    }
                }

                if (bestChild == null) {
                    bestChild = orderedChildren.get(0);
                }
                final double backedUp = bestChild.getUtilityValue();
                node.setUtilityValue(backedUp);
                return new SearchResult(backedUp, bestChild);
            }
        }

        final AlphaBeta alphaBeta = new AlphaBeta();
        final boolean rootMaximizing =
            n.getCurrentPlayerType() == n.getMaxPlayerType();

        final SearchResult result =
            alphaBeta.evaluate(n,
                               AlphaBeta.MAX_DEPTH,
                               rootMaximizing,
                               Double.NEGATIVE_INFINITY,
                               Double.POSITIVE_INFINITY);

        Node bestChild = result.bestChild;

        if (bestChild == null)
        {
            final java.util.List<Node> children = n.getChildren();
            if (children.isEmpty())
            {
                return n;
            }

            bestChild = children.get(0);
            final double heuristicValue =
                src.pas.othello.heuristics.Heuristics
                    .calculateHeuristicValue(bestChild);
            bestChild.setUtilityValue(heuristicValue);
        }

        return bestChild;
    }

    @Override
    public Coordinate chooseCoordinateToPlaceTile(final GameView game)
    {
        // TODO: this move will be called once per turn
        //       you may want to use this method to add to data structures and whatnot
        //       that your algorithm finds useful

        // make the root node
        Node node = this.makeRootNode(game);

        // call tree search
        Node moveNode = this.treeSearch(node);

        // return the move inside that node
        return moveNode.getLastMove();
    }

    @Override
    public void afterGameEnds(final GameView game) {}
}
