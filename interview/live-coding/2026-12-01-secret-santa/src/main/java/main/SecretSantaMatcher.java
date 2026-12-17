package main;

import main.pojo.Participant;
import java.util.*;

// make secret santa matcher stateless
// static has nothing to do with thread safety!!!
// it only means that the method or field belongs to the class and not the instance
// top level classes cant be static
public class SecretSantaMatcher {

    private final Random random;
    public SecretSantaMatcher(DrawHistory history, FamilyGraph familyGraph, Random random){
        this.random = random;
        this.history = history;
        this.familyGraph = familyGraph;
    }
    private static final int RETRY_ATTEMPTS = 1_000;
    private static final int LOOKBACK_YEARS=2;

    private final DrawHistory history;
    private final FamilyGraph familyGraph;

    /*
    // (i + 1) % size moves one seat forward, and the % wraps the last index back to 0, so the circle closes.
    public synchronized Map<Participant, Participant> doMatches(List<Participant> participants){

        int currentRetry=0;

        if(participants.size()<=SecretSantaHistory.LOOKBACK_YEARS){
            throw new RuntimeException("list too big");
        }

        if(participants == null){
            throw new RuntimeException("participants was null!");
        }
        if(participants.size()<2){
            throw new RuntimeException("the program needs to have more than 1 person to match");
        }

        Map<Participant, Participant> santaMatches = new HashMap<>();

        List<Participant> copy = new ArrayList<>(participants);
        Collections.shuffle(copy);

        outer:
        while (currentRetry <= RETRY_ATTEMPTS) {
            for (int i = 0; i < participants.size(); i++) {
                int j = (i + 1) % copy.size();
                if (secretSantaHistory.canAdd(copy.get(i), copy.get(j), this.relations)) {
                    santaMatches.put(copy.get(i), copy.get(j));
                } else {
                    Collections.shuffle(copy);
                    santaMatches.clear();
                    currentRetry++;
                    continue outer;
                }

            }
            for (var item : santaMatches.entrySet()) {
                secretSantaHistory.addPick(item.getKey(), item.getValue());
            }
            break;
        }

        if(currentRetry>=RETRY_ATTEMPTS){
            throw new RuntimeException("couldnt match :(");
        }

        return santaMatches;
    }
    */
    /*
    Sattolo's algorithm.
    This is a variant of Fisher–Yates that is guaranteed to produce a single cycle.
    It's close to your approach with the shuffle and chain combined into one step, and it's O(n).

    Your chain is the simplest to reason about.
    Its trade-off is that every result is one big loop (A→B→C→...→A), so it never produces something like A↔B plus C↔D.
    If the exercise adds "no mutual swaps" or exclusion rules, backtracking is the natural upgrade.
     */
    public Map<Participant, Participant> draw(int year, List<Participant> participants){
        Optional<Map<Participant, Participant>> existing = history.drawFor(year);
        if(existing.isPresent()) return existing.get();
        List<DrawRule> rules = List.of(
                new NoRecentRepeatRule(history, year, LOOKBACK_YEARS),
                new NoImmediateFamilyRule(familyGraph));
        Map<Participant, Participant> draw = match(participants, rules)
                .orElseThrow(()->new IllegalStateException("couldn't find a valid draw for " + year));
        history.saveIfAbsent(year, draw);
        return history.drawFor(year).orElseThrow();
    }
    public Optional<Map<Participant, Participant>> match(List<Participant> participants, List<DrawRule> rules) {
        if(participants == null){
            throw new IllegalArgumentException("participants is null");
        }
        if(participants.stream().anyMatch((Objects::isNull))){
            throw new IllegalArgumentException("participants contains nulls");
        }
        if(participants.size() < 2){
            throw new IllegalArgumentException("need at least two participants, got " + participants.size());
        }
        if(new HashSet<>(participants).size() != participants.size()){
            throw new IllegalArgumentException("participants contains duplicates");
        }
        for(int attempt = 0; attempt < RETRY_ATTEMPTS; attempt++){
            Optional<Map<Participant, Participant>> draw = tryOnce(participants, rules);
                if(draw.isPresent()) return draw;
        }
        return Optional.empty();
    }
    private Optional<Map<Participant,Participant>> tryOnce(List<Participant> givers, List<DrawRule> rules) {
        List<Participant> receivers = new ArrayList<>(givers);
        Collections.shuffle(receivers, random);
        Map<Participant, Participant> draw = new HashMap<>();
        for(int i=0; i< givers.size(); i++) {
            Participant giver = givers.get(i);
            Participant receiver = receivers.get(i);
            if(giver.equals(receiver) || !allowed(rules, giver, receiver)) return Optional.empty();
            draw.put(giver, receiver);
        }
        return Optional.of(draw);
    }
    private static boolean allowed(List<DrawRule> rules, Participant giver, Participant reciever){
        return rules.stream().allMatch(rule -> rule.allows(giver, reciever));
    }
}
