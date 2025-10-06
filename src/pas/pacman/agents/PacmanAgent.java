package src.pas.pacman.agents;


// SYSTEM IMPORTS
import java.util.Random;
import java.util.Set;


// JAVA PROJECT IMPORTS
import edu.bu.pas.pacman.agents.Agent;
import edu.bu.pas.pacman.agents.SearchAgent;
import edu.bu.pas.pacman.interfaces.ThriftyPelletEater;
import edu.bu.pas.pacman.game.Action;
import edu.bu.pas.pacman.game.Game.GameView;
import edu.bu.pas.pacman.graph.Path;
import edu.bu.pas.pacman.graph.PelletGraph.PelletVertex;
import edu.bu.pas.pacman.utils.Coordinate;
import edu.bu.pas.pacman.utils.Pair;


public class PacmanAgent
    extends SearchAgent
    implements ThriftyPelletEater
    
{

    private final Random random;
    private GameView edgeWeightGame;

    public PacmanAgent(int myUnitId,
                       int pacmanId,
                       int ghostChaseRadius)
    {
        super(myUnitId, pacmanId, ghostChaseRadius);
        this.random = new Random();
    }

    public final Random getRandom() { return this.random; }

    @Override
    public Set<PelletVertex> getOutoingNeighbors(final PelletVertex vertex,
                                                 final GameView game)
    {
        Set<PelletVertex> neighbors = new java.util.LinkedHashSet<>();
        for (Coordinate pellet : vertex.getRemainingPelletCoordinates()) {
            neighbors.add(vertex.removePellet(pellet));
        }
        return neighbors;
    }

    @Override
    public float getEdgeWeight(final PelletVertex src,
                               final PelletVertex dst)
    {
        Coordinate eaten = null;
        for (Coordinate c : src.getRemainingPelletCoordinates()) {
            if (!dst.getRemainingPelletCoordinates().contains(c)) { eaten = c; break; }
        }
        if (eaten == null) return 0f;

        final Coordinate pac = src.getPacmanCoordinate();
        final Path<Coordinate> p = graphSearch(pac, eaten, this.edgeWeightGame);
       
        return (p != null) ? p.getTrueCost()
                        : (float) edu.bu.pas.pacman.utils.DistanceMetric.manhattanDistance(pac, eaten);
    }

    @Override
    public float getHeuristic(final PelletVertex src,
                              final GameView game)
    {
        final java.util.Set<Coordinate> rem = src.getRemainingPelletCoordinates();
        if (rem.isEmpty()) return 0f;

        final Coordinate pac = src.getPacmanCoordinate();

        
        float nearest = Float.POSITIVE_INFINITY;
        for (Coordinate p : rem) {
            float d = edu.bu.pas.pacman.utils.DistanceMetric.manhattanDistance(pac, p);
            if (d < nearest) nearest = d;
        }

        
        float mst = mstManhattan(rem);

        return nearest + mst;
    }

    @Override
    public Path<PelletVertex> findPathToEatAllPelletsTheFastest(final GameView game)
    {
        this.edgeWeightGame = game;
        PelletVertex start = new PelletVertex(game);

        java.util.PriorityQueue<Pair<PelletVertex, Float>> frontier =
            new java.util.PriorityQueue<>(java.util.Comparator.comparing(Pair::getSecond));

        java.util.Map<PelletVertex, PelletVertex> parent = new java.util.HashMap<>();
        java.util.Map<PelletVertex, Float> gScore = new java.util.HashMap<>();

        gScore.put(start, 0f);
        frontier.add(new Pair<>(start, getHeuristic(start, game)));

        while (!frontier.isEmpty()) {
            PelletVertex current = frontier.poll().getFirst();

            if (current.getRemainingPelletCoordinates().isEmpty()) {
                return buildPelletPath(start, current, parent);
            }

            for (PelletVertex nbr : getOutoingNeighbors(current, game)) {
                float tentative = gScore.get(current) + getEdgeWeight(current, nbr);
                if (!gScore.containsKey(nbr) || tentative < gScore.get(nbr)) {
                    parent.put(nbr, current);
                    gScore.put(nbr, tentative);
                    float f = tentative + getHeuristic(nbr, game);
                    frontier.add(new Pair<>(nbr, f));
                }
            }
        }
        return null;
    }

    @Override
    public Set<Coordinate> getOutgoingNeighbors(final Coordinate src,
                                                final GameView game)
    {
        final java.util.Set<Coordinate> out = new java.util.LinkedHashSet<>();
        final edu.bu.pas.pacman.game.Action[] MOVES = {
            edu.bu.pas.pacman.game.Action.NORTH,
            edu.bu.pas.pacman.game.Action.SOUTH,
            edu.bu.pas.pacman.game.Action.EAST,
            edu.bu.pas.pacman.game.Action.WEST
        };

        for (edu.bu.pas.pacman.game.Action a : MOVES) {
            if (game.isLegalPacmanMove(src, a)) {        
                final Coordinate nbr = a.apply(src);      
                if (game.isInBounds(nbr)) out.add(nbr);   
            }
        }
        return out;
    }

    @Override
    public Path<Coordinate> graphSearch(final Coordinate src,
                                        final Coordinate tgt,
                                        final GameView game)
    {
        if (src.equals(tgt)){

        return new Path<Coordinate>(src, 0f, null);
        }

        java.util.Queue<Coordinate> frontier = new java.util.ArrayDeque<>();
        java.util.Map<Coordinate, Coordinate> parent = new java.util.HashMap<>();
        java.util.Set<Coordinate> visited = new java.util.HashSet<>();

        frontier.add(src);
        visited.add(src);

        while (!frontier.isEmpty()) {
            Coordinate current = frontier.remove();
            for (Coordinate nbr : getOutgoingNeighbors(current, game)) {
                if (!visited.contains(nbr)) {
                    visited.add(nbr);
                    parent.put(nbr, current);
                    if (nbr.equals(tgt)) {
                        return buildPath(src, tgt, parent);
                    }
                    frontier.add(nbr);
                }
            }
        }
        return null;
    }

    @Override
    public void makePlan(final GameView game)
    {
        final Coordinate start = game.getEntity(this.getPacmanId()).getCurrentCoordinate();
        final Coordinate goal  = this.getTargetCoordinate();

        if (goal == null) {
            this.setPlanToGetToTarget(new java.util.Stack<>());
            return;
        }

        final Path<Coordinate> bfsPath = graphSearch(start, goal, game);
        if (bfsPath == null) {
            this.setPlanToGetToTarget(new java.util.Stack<>());
            return;
        }

    
        final java.util.List<Coordinate> buf = new java.util.ArrayList<>();
        for (Path<Coordinate> p = bfsPath; p != null; p = p.getParentPath()) {
            buf.add(p.getDestination());
        }


        java.util.Collections.reverse(buf);

        
        final java.util.Stack<Coordinate> stack = new java.util.Stack<>();
        for (int i = buf.size() - 1; i >= 1; --i) {
            stack.push(buf.get(i));
        }

        this.setPlanToGetToTarget(stack);  
    }

    @Override
    public Action makeMove(final GameView game)
    {
        final Coordinate me = game.getEntity(this.getPacmanId()).getCurrentCoordinate();
        java.util.Stack<Coordinate> plan = this.getPlanToGetToTarget();


        if (plan == null || plan.isEmpty()) {
            this.makePlan(game);
            plan = this.getPlanToGetToTarget();
            if (plan == null || plan.isEmpty()) return Action.NORTH; 
        }

  
        if (me.equals(plan.peek())) {
            plan.pop();
            if (plan.isEmpty()) return Action.NORTH; 
        }


        final Coordinate next = plan.peek();
        try {
            final Action a = Action.inferFromCoordinates(me, next);
            if (a != null && game.isLegalPacmanMove(me, a)) return a;
        } catch (Exception ignore) {}

        
        for (Action b : new Action[]{Action.NORTH, Action.SOUTH, Action.EAST, Action.WEST}) {
            final Coordinate cand = b.apply(me);
            if (game.isInBounds(cand) && game.isLegalPacmanMove(me, b)) {
                float cur = (float) edu.bu.pas.pacman.utils.DistanceMetric.manhattanDistance(me, next);
                float nxt = (float) edu.bu.pas.pacman.utils.DistanceMetric.manhattanDistance(cand, next);
                if (nxt < cur) return b;
            }
        }

        
        return Action.NORTH;
    }

    @Override
    public void afterGameEnds(final GameView game)
    {

    }

    private Path<Coordinate> buildPath(Coordinate src, Coordinate tgt,
                                   java.util.Map<Coordinate, Coordinate> parent) {
        java.util.ArrayDeque<Coordinate> chain = new java.util.ArrayDeque<>();
        for (Coordinate cur = tgt; cur != null; cur = parent.get(cur)) {
            chain.addFirst(cur);                
            if (cur.equals(src)) break;
        }
        Path<Coordinate> path = null;
        Coordinate prev = null;
        for (Coordinate cur : chain) {
            path = (prev == null)
                ? new Path<Coordinate>(cur, 0f, null)   
                : new Path<Coordinate>(cur, 1f, path);  
            prev = cur;
        }
        return path;
    }

    private Path<PelletVertex> buildPelletPath(PelletVertex start,
                                           PelletVertex goal,
                                           java.util.Map<PelletVertex, PelletVertex> parent) {
        java.util.ArrayDeque<PelletVertex> chain = new java.util.ArrayDeque<>();
        for (PelletVertex cur = goal; cur != null; cur = parent.get(cur)) {
            chain.addFirst(cur);
            if (cur.equals(start)) break;
        }
        Path<PelletVertex> path = null;
        PelletVertex prev = null;
        for (PelletVertex cur : chain) {
            path = (prev == null)
                ? new Path<PelletVertex>(cur, 0f, null)
                : new Path<PelletVertex>(cur, getEdgeWeight(prev, cur), path);
            prev = cur;
        }
        return path;
    }


    private float mstManhattan(java.util.Set<Coordinate> points) {
    if (points.isEmpty() || points.size() == 1) return 0f;

    final java.util.List<Coordinate> list = new java.util.ArrayList<>(points);
    final int n = list.size();

    final boolean[] in = new boolean[n];
    final float[] best = new float[n];
    java.util.Arrays.fill(best, Float.POSITIVE_INFINITY);

    
    best[0] = 0f;
    float total = 0f;

    for (int it = 0; it < n; it++) {
        int u = -1;
        float bu = Float.POSITIVE_INFINITY;
        for (int i = 0; i < n; i++) {
            if (!in[i] && best[i] < bu) { bu = best[i]; u = i; }
        }
        in[u] = true;
        total += bu;

        for (int v = 0; v < n; v++) {
            if (!in[v]) {
                float w = edu.bu.pas.pacman.utils.DistanceMetric
                    .manhattanDistance(list.get(u), list.get(v));
                if (w < best[v]) best[v] = w;
            }
        }
    }
    return total;
}
}
