package src.pas.pacman.agents;


// SYSTEM IMPORTS
import java.util.Random;
import java.util.Set;
import java.util.Stack;

// JAVA PROJECT IMPORTS
import edu.bu.pas.pacman.agents.Agent;
import edu.bu.pas.pacman.agents.SearchAgent;
import edu.bu.pas.pacman.interfaces.ThriftyPelletEater;
import edu.bu.pas.pacman.game.Action;
import edu.bu.pas.pacman.game.Game.GameView;
import edu.bu.pas.pacman.graph.Path;
import edu.bu.pas.pacman.graph.PelletGraph.PelletVertex;
import edu.bu.pas.pacman.utils.Coordinate;
import edu.bu.pas.pacman.utils.DistanceMetric;
import edu.bu.pas.pacman.utils.Pair;

import edu.bu.pas.pacman.game.entity.Entity;


public class PacmanAgent
    extends SearchAgent
    implements ThriftyPelletEater
    
{

    private final Random random;
    private GameView edgeWeightGame;
    private Coordinate lastPos = null;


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
        float baseCost = (p != null)
            ? p.getTrueCost()
            : (float) DistanceMetric.manhattanDistance(pac, eaten);

        
        float minGhostDist = Float.POSITIVE_INFINITY;
        for (Integer id : edgeWeightGame.getAllEntityIds()) {
            if (id == edgeWeightGame.getPacmanId()){
                continue; 
            }        
            Entity ent = edgeWeightGame.getEntity(id);
            if (ent == null) continue;
            Coordinate g = ent.getCurrentCoordinate();
            float d = DistanceMetric.manhattanDistance(eaten, g);
            if (d < minGhostDist){
                minGhostDist = d;
            } 
        }
        

        float penalty = 0f;
        if (minGhostDist < 10) {
        penalty = (float) Math.pow((10 - minGhostDist), 2) * 0.5f;
        }


        return baseCost + penalty;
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
        float minGhostDist = Float.POSITIVE_INFINITY;
        for (Integer id : game.getAllEntityIds()) {
            if (id == game.getPacmanId()) continue;
            Entity ent = game.getEntity(id);
            if (ent == null) continue;
            float d = DistanceMetric.manhattanDistance(pac, ent.getCurrentCoordinate());
            if (d < minGhostDist) minGhostDist = d;
        }
        float ghostPenalty = (minGhostDist < 6)
            ? (float) (0.5 * Math.pow((6 - minGhostDist), 2))
            : 0f;
            
        return nearest + mst + 1.2f * ghostPenalty;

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
    Coordinate goal  = this.getTargetCoordinate();

   
    if (goal == null) {
        goal = pickNearestPellet(game, start);
        if (goal == null) { // no pellets left
            this.setPlanToGetToTarget(new java.util.Stack<>());
            return;
        }
    }


    float minGhostDist = Float.POSITIVE_INFINITY;
    for (Integer id : game.getAllEntityIds()) {
        if (id == game.getPacmanId()) continue;
        Entity ent = game.getEntity(id);
        if (ent == null) continue;
        float d = DistanceMetric.manhattanDistance(start, ent.getCurrentCoordinate());
        if (d < minGhostDist) minGhostDist = d;
    }


    boolean shouldFlee = (minGhostDist <= this.getGhostChaseRadius()) || (minGhostDist < 5f);
    if (shouldFlee) {
        Action best = bestFleeAction2Ply(game, start);

        Stack<Coordinate> flee = new Stack<>();
        Coordinate step1 = best.apply(start);
        if (game.isInBounds(step1) && game.isLegalPacmanMove(start, best)) {
            flee.push(step1);

            Action cont = bestFleeAction2Ply(game, step1);
            Coordinate step2 = cont.apply(step1);
            if (game.isInBounds(step2) && game.isLegalPacmanMove(step1, cont)) {
                flee.push(step2);
            }
        }

        this.setPlanToGetToTarget(flee);
        lastPos = null;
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
    
    float nearestGhost = Float.POSITIVE_INFINITY;
    for (Integer id : game.getAllEntityIds()) {
        if (id == game.getPacmanId()) continue;
        Entity e = game.getEntity(id);
        if (e == null) continue;
        float d = DistanceMetric.manhattanDistance(me, e.getCurrentCoordinate());
        if (d < nearestGhost) nearestGhost = d;
    }
    if (nearestGhost <= 2f) {
        Action safest = Action.NORTH;
        float bestDist = -1;
        for (Action b : Action.values()) {
            Coordinate cand = b.apply(me);
            if (game.isInBounds(cand) && game.isLegalPacmanMove(me, b)) {
                float minGhost = Float.POSITIVE_INFINITY;
                for (Integer id : game.getAllEntityIds()) {
                    if (id == game.getPacmanId()) continue;
                    Entity e = game.getEntity(id);
                    if (e == null) continue;
                    float d = DistanceMetric.manhattanDistance(cand, e.getCurrentCoordinate());
                    if (d < minGhost) minGhost = d;
                }
                if (minGhost > bestDist) { bestDist = minGhost; safest = b; }
            }
        }
        lastPos = me;
        return safest;
    }

    Stack<Coordinate> plan = this.getPlanToGetToTarget();


    if (this.getRandom().nextFloat() < 0.15f) {
        this.makePlan(game);
        plan = this.getPlanToGetToTarget();
    }

   
    if (plan == null || plan.isEmpty()) {
        
        Coordinate nearest = pickNearestPellet(game, me);
        if (nearest != null) {
            this.setTargetCoordinate(nearest);   
        }
        this.makePlan(game);
        plan = this.getPlanToGetToTarget();
        
    }


    if (plan != null && !plan.isEmpty() && me.equals(plan.peek())) {
        plan.pop();
    }

   
    Coordinate planTarget = null;
    if (plan != null && !plan.isEmpty()) {
        planTarget = plan.peek();
    }

   
    java.util.Set<Coordinate> pellets = new PelletVertex(game).getRemainingPelletCoordinates();
    Action bestA = Action.NORTH;
    float bestV = -1e9f;

    for (Action b : Action.values()) {
        float v = evaluateAction(game, me, b, planTarget, pellets);
        if (v > bestV) { bestV = v; bestA = b; }
    }

    
    if (bestV <= -1e8f) {
        Action safest = Action.NORTH;
        float bestDist = -1;
        for (Action b : Action.values()) {
            Coordinate cand = b.apply(me);
            if (game.isInBounds(cand) && game.isLegalPacmanMove(me, b)) {
                float minGhost = Float.POSITIVE_INFINITY;
                for (Integer id : game.getAllEntityIds()) {
                    if (id == game.getPacmanId()) continue;
                    Entity e = game.getEntity(id);
                    if (e == null) continue;
                    float d = DistanceMetric.manhattanDistance(cand, e.getCurrentCoordinate());
                    if (d < minGhost) minGhost = d;
                }
                if (minGhost > bestDist) { bestDist = minGhost; safest = b; }
            }
        }
        lastPos = me;
        return safest;
    }

    lastPos = me;
    return bestA;
}

    @Override
    public void afterGameEnds(final GameView game)
    {
        lastPos = null;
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
    private Action bestFleeAction2Ply(final GameView game, final Coordinate start) {
    Action best = Action.NORTH;
    float bestScore = Float.NEGATIVE_INFINITY;

    for (Action a : Action.values()) {
        final Coordinate s1 = a.apply(start);
        if (!game.isInBounds(s1) || !game.isLegalPacmanMove(start, a)) continue;

        
        float d1 = Float.POSITIVE_INFINITY;
        for (Integer id : game.getAllEntityIds()) {
            if (id == game.getPacmanId()) continue;
            Entity e = game.getEntity(id);
            if (e == null) continue;
            d1 = Math.min(d1, DistanceMetric.manhattanDistance(s1, e.getCurrentCoordinate()));
        }

 
        float bestSecond = Float.NEGATIVE_INFINITY;
        for (Action b : Action.values()) {
            final Coordinate s2 = b.apply(s1);
            if (!game.isInBounds(s2) || !game.isLegalPacmanMove(s1, b)) continue;
            float d2 = Float.POSITIVE_INFINITY;
            for (Integer id : game.getAllEntityIds()) {
                if (id == game.getPacmanId()) continue;
                Entity e = game.getEntity(id);
                if (e == null) continue;
                d2 = Math.min(d2, DistanceMetric.manhattanDistance(s2, e.getCurrentCoordinate()));
            }
            bestSecond = Math.max(bestSecond, d2);
        }

        float score = 0.7f * d1 + 0.3f * bestSecond;
        if (score > bestScore) {
            bestScore = score;
            best = a;
        }
    }
    return best;
}
    private Coordinate pickNearestPellet(final GameView game, final Coordinate from) {
        java.util.Set<Coordinate> pellets = new PelletVertex(game).getRemainingPelletCoordinates();
        if (pellets == null || pellets.isEmpty()) return null;
        float best = Float.POSITIVE_INFINITY;
        Coordinate bestC = null;
        for (Coordinate p : pellets) {
            float d = DistanceMetric.manhattanDistance(from, p);
            if (d < best) { best = d; bestC = p; }
        }
        return bestC;
    }

    private float evaluateAction(final GameView game,
                             final Coordinate me,
                             final Action a,
                             final Coordinate planTarget,
                             final java.util.Set<Coordinate> pellets) {

    final Coordinate s = a.apply(me);
    if (!game.isInBounds(s) || !game.isLegalPacmanMove(me, a)) return -1e9f;

   
    float nearestGhost = Float.POSITIVE_INFINITY;
    for (Integer id : game.getAllEntityIds()) {
        if (id == game.getPacmanId()) continue;
        Entity e = game.getEntity(id);
        if (e == null) continue;
        float d = DistanceMetric.manhattanDistance(s, e.getCurrentCoordinate());
        if (d < nearestGhost) nearestGhost = d;
    }
    if (nearestGhost <= 1f) return -1e9f; 

    float curGhost = Float.POSITIVE_INFINITY;
    for (Integer id : game.getAllEntityIds()) {
        if (id == game.getPacmanId()) continue;
        Entity e = game.getEntity(id);
        if (e == null) continue;
        float d = DistanceMetric.manhattanDistance(me, e.getCurrentCoordinate());
        if (d < curGhost) curGhost = d;
    }
    float awayFromGhost = Math.max(0f, (nearestGhost - curGhost));

    
    float nearestPellet = Float.POSITIVE_INFINITY;
    int pelletsHere = 0;
    for (Coordinate p : pellets) {
        float d = DistanceMetric.manhattanDistance(s, p);
        if (d < nearestPellet) nearestPellet = d;
        if (p.equals(s)) pelletsHere++;
    }
    if (nearestPellet == Float.POSITIVE_INFINITY) nearestPellet = 0f;


    float towardPlan = 0f;
    if (planTarget != null) {
        float cur = DistanceMetric.manhattanDistance(me, planTarget);
        float nxt = DistanceMetric.manhattanDistance(s, planTarget);
        towardPlan = (cur - nxt);
    }


    float ghostPenalty = 0f;
    if (nearestGhost < 12f)
        ghostPenalty = (float) Math.pow(14f - nearestGhost, 2) * 2.5f;

    float noUTurnPenalty = 0f;
    if (lastPos != null && s.equals(lastPos)) noUTurnPenalty = 1.0f;


    int legalFromS = 0;
    for (Action nxt : Action.values()) {
        final Coordinate s2 = nxt.apply(s);
        if (game.isInBounds(s2) && game.isLegalPacmanMove(s, nxt)) legalFromS++;
    }
    float mobilityWeight = (nearestGhost < 4f) ? 0.8f
                          : (nearestGhost < 8f) ? 0.4f
                          : 0.1f;
    float mobilityBonus = mobilityWeight * (legalFromS / 4.0f);

    
    int blocked = 0;
    for (Action w : Action.values()) {
        Coordinate nb = w.apply(s);
        if (!game.isInBounds(nb) || !game.isLegalPacmanMove(s, w)) blocked++;
    }
    float wallPenalty = (nearestGhost < 8f) ? (blocked / 4.0f) * 0.8f : 0f;


    float safetyScale = (nearestGhost < 4f) ? 0.3f
                       : (nearestGhost < 8f) ? 0.7f
                       : 1.0f;


 
    if (nearestGhost < 4f) {
        return -1000f;
    }


    return
        2.3f * towardPlan
        + safetyScale * (
            1.5f * pelletsHere
          + 1.0f * (1f / (1f + nearestPellet))
        )
        - 1.2f * ghostPenalty
        + 1.35f * awayFromGhost
        + mobilityBonus
        - 2.0f * noUTurnPenalty
        - wallPenalty;
}


}