package src.pas.othello.ordering;


// SYSTEM IMPORTS
import edu.bu.pas.othello.traversal.Node;

import java.util.List;


// JAVA PROJECT IMPORTS
import src.pas.othello.heuristics.Heuristics;

import java.util.ArrayList;
import java.util.Comparator;

public class MoveOrderer
    extends Object
{

    public static List<Node> orderChildren(List<Node> children)
    {
        if (children == null || children.size() <= 1) {
            return children;
        }

        final List<Node> ordered = new ArrayList<>(children.size());
        final java.util.Map<Node, Double> heuristicCache = new java.util.HashMap<>();

        for (final Node child : children) {
            ordered.add(child);
            heuristicCache.put(child, Heuristics.calculateHeuristicValue(child));
        }

        final Node sampleChild = ordered.get(0);
        final boolean parentMaximizing =
            sampleChild.getCurrentPlayerType() != sampleChild.getMaxPlayerType();

        ordered.sort((a, b) -> {
            final double aScore = heuristicCache.getOrDefault(a, 0.0);
            final double bScore = heuristicCache.getOrDefault(b, 0.0);
            return parentMaximizing
                ? Double.compare(bScore, aScore)  
                : Double.compare(aScore, bScore);
        });

  
        return ordered;
    }

}
