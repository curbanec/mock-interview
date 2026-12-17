package interview;

import main.FamilyGraph;
import main.InMemoryDrawHistory;
import main.SecretSantaMatcher;
import main.pojo.Participant;
import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.*;

class Part1Tests {

    static final Participant ALICE = new Participant("alice");
    static final Participant BOB = new Participant("bob");
    static final Participant CAROL = new Participant("carol");
    static final Participant DAVE = new Participant("dave");
    static final Participant ERIN = new Participant("erin");

    static final int SEEDS = 200;

    /*@Test
    void failOnNullParticipants() {
        List<Participant> participants = null;
        ConcurrentHashMap<Participant, HashSet<Participant>> relations = null;
        SecretSantaMatcher secretSantaMatcher = new SecretSantaMatcher(relations);
        assertThrows(RuntimeException.class, () -> secretSantaMatcher.doMatches(participants));
    }
    @Test
    void failOnLessThan2participants() {
        var participants = new ArrayList<>(List.of(new Participant("chris")));
        ConcurrentHashMap<Participant, HashSet<Participant>> relations = null;
        SecretSantaMatcher secretSantaMatcher = new SecretSantaMatcher(relations);
        assertThrows(RuntimeException.class, () -> secretSantaMatcher.doMatches(participants));
    }*/

    @Test
    void everyDrawFollowsTheBasicRules(){
        List<Participant> people = List.of(ALICE, BOB, CAROL, DAVE, ERIN);
        for(int seed = 0; seed < SEEDS; seed++){
            var draw = newMatcher(seed).draw(2026, people);
        }
    }

    @Test
    void twoPeopleDrawForEachOther(){
        var draw = newMatcher(0).draw(2026, List.of(ALICE, BOB));
        assertEquals(Map.of(ALICE, BOB, BOB, ALICE),draw);
    }

    @Test
    void failOnNullParticipants(){
        var matcher = newMatcher(0);
        List<Participant> withNull = new ArrayList<>();
        withNull.add(ALICE);
        withNull.add(null);
        assertThrows(IllegalArgumentException.class, ()->matcher.draw(2026, null ));
        assertThrows(IllegalArgumentException.class, ()->matcher.draw(2026, withNull));
    }

    @Test
    void failOnLessThan2Participants(){
        var matcher = newMatcher(0);
        assertThrows(IllegalArgumentException.class, ()->matcher.draw(2026, List.of()));
        assertThrows(IllegalArgumentException.class, ()->matcher.draw(2026, List.of(ALICE)));
    }

    @Test
    void failOnDuplicateParticipants(){
        var matcher = newMatcher(0);
        assertThrows(IllegalArgumentException.class, ()->matcher.draw(2026, List.of(ALICE, BOB, ALICE)));
    }

    static SecretSantaMatcher newMatcher (int seed){
        return new SecretSantaMatcher(new InMemoryDrawHistory(), new FamilyGraph(), new Random(seed));
    }
    static void assertValidDraw(List<Participant> people, Map<Participant, Participant> draw){
        assertEquals(new HashSet<>(people), draw.keySet(), "everyone gives exactly once");
        assertEquals(new HashSet<>(people), new HashSet<>(draw.values()), "everyone recieves exactly ones");
        draw.forEach((giver, reciever)->assertNotEquals(giver, reciever, "nobody draws themselves"));
    }
}
