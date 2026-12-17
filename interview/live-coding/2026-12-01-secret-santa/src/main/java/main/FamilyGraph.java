package main;

import main.pojo.Participant;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class FamilyGraph {
    private final Map<Participant, Set<Participant>> adjacent = new HashMap<>();
    public void addRelation(Participant a, Participant b){
        adjacent.computeIfAbsent(a, k->new HashSet<>()).add(b);
        adjacent.computeIfAbsent(b, k -> new HashSet<>()).add(a);
    }
    public boolean areImmediateFamily(Participant a, Participant b){
        return adjacent.getOrDefault(a, Set.of()).contains(b);
    }
}
