package interview;

import main.FamilyGraph;
import main.InMemoryDrawHistory;
import main.NoImmediateFamilyRule;
import main.SecretSantaMatcher;
import main.pojo.Participant;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static interview.Part1Tests.*;
import static org.junit.jupiter.api.Assertions.*;

public class Part3Tests {

    @Test
    void immediateFamilyIsNeverDrawn(){
        var family = new FamilyGraph();
        family.addRelation(ALICE, BOB);
        family.addRelation(CAROL, DAVE);
        List<Participant> people = List.of(ALICE, BOB, CAROL, DAVE);

        for(int seed=0; seed<SEEDS; seed++){
            SecretSantaMatcher matcher = new SecretSantaMatcher(new InMemoryDrawHistory(), family, new Random(seed));
            var draw = matcher.draw(2026, people);
            assertValidDraw(people,draw);
            draw.forEach((giver, reciever)-> assertFalse(family.areImmediateFamily(giver, reciever)));
        }
    }
    @Test
    void grandparentsAreAllowedAndRelationsGoBothWays(){
        Participant grandma = new Participant("grandma");
        Participant mom = new Participant("mom");
        Participant kid = new Participant("kid");
        var family = new FamilyGraph();
        family.addRelation(grandma, mom);
        family.addRelation(mom, kid);
        var rule = new NoImmediateFamilyRule(family);

        assertTrue(rule.allows(grandma, kid));
        assertFalse(rule.allows(mom, kid));
        assertFalse(rule.allows(kid, mom));
    }

    @Test
    void oneHouseholdHasNoValidDraw(){
        var family = new FamilyGraph();
        family.addRelation(ALICE, BOB);
        family.addRelation(BOB, CAROL);
        family.addRelation(ALICE, CAROL);
        var matcher = new SecretSantaMatcher(new InMemoryDrawHistory(), family, new Random(0));
        assertThrows(IllegalStateException.class, ()-> matcher.draw(2026, List.of(ALICE, BOB, CAROL)));
    }
}
