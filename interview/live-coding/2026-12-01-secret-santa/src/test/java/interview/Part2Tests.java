package interview;

import main.InMemoryDrawHistory;
import main.NoRecentRepeatRule;
import main.pojo.Participant;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static interview.Part1Tests.*;
import static org.junit.jupiter.api.Assertions.*;

public class Part2Tests {

    @Test
    void pairIsBlockedForTwoYearsThenAllowed(){
        var history = new InMemoryDrawHistory();
        history.saveIfAbsent(2024, Map.of(ALICE, BOB, BOB, ALICE));
        assertFalse(new NoRecentRepeatRule(history, 2025, 2).allows(ALICE, BOB));
        assertFalse(new NoRecentRepeatRule(history, 2026, 2).allows(ALICE, BOB));
        assertTrue(new NoRecentRepeatRule(history, 2027, 2).allows(ALICE, BOB));
    }

    @Test
    void fourPeopleCanDrawThreeYearsInARowWithoutRepeats(){
        List<Participant> people = List.of(ALICE, BOB, CAROL, DAVE);
        for(int seed =0; seed<SEEDS; seed++){
            var matcher = newMatcher(seed);
            Set<String> pairsSeen = new HashSet<>();
            for(int year = 2024; year <=2026; year++){
                var draw = matcher.draw(year, people);
                assertValidDraw(people, draw);
                draw.forEach((giver, reciever)->
                        assertTrue(pairsSeen.add(giver + "->"+reciever), "pair repeated" + giver +"->"+reciever));
            }
        }
    }
    @Test
    void sameYearReturnsTheSameDraw(){
        var matcher = newMatcher(0);
        List<Participant> people = List.of(ALICE, BOB, CAROL, DAVE, ERIN);
        assertEquals(matcher.draw(2026, people), matcher.draw(2026, people));
    }
}
