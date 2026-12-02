package main;

import main.pojo.Participant;
import java.util.*;

// make secret santa matcher stateless
// static has nothing to do with thread safety!!!
// it only means that the method or field belongs to the class and not the instance
// top level classes cant be static
public class SecretSantaMatcher {

    // (i + 1) % size moves one seat forward, and the % wraps the last index back to 0, so the circle closes.
    public Map<Participant, Participant> doMatches(List<Participant> participants){

        if(participants == null){
            throw new RuntimeException("participants was null!");
        }
        if(participants.size()<2){
            throw new RuntimeException("the program needs to have more than 1 person to match");
        }

        Map<Participant, Participant> santaMatches = new HashMap<>();

        List<Participant> copy = new ArrayList<>(participants);
        Collections.shuffle(copy);

        for(int i=0; i<participants.size(); i++){
            int j = (i+1) % copy.size();
            santaMatches.put(copy.get(i), copy.get(j));
        }

        return santaMatches;
    }

    /*
    Sattolo's algorithm.
    This is a variant of Fisher–Yates that is guaranteed to produce a single cycle.
    It's close to your approach with the shuffle and chain combined into one step, and it's O(n).

    Your chain is the simplest to reason about.
    Its trade-off is that every result is one big loop (A→B→C→...→A), so it never produces something like A↔B plus C↔D.
    If the exercise adds "no mutual swaps" or exclusion rules, backtracking is the natural upgrade.
     */

}
