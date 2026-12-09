package interview;

import static org.junit.jupiter.api.Assertions.assertThrows;

import main.SecretSantaMatcher;
import main.pojo.Participant;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

class Part1Tests {

    @Test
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
    }
}
