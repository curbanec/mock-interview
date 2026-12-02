package interview;

import static org.junit.jupiter.api.Assertions.assertThrows;

import main.SecretSantaMatcher;
import main.pojo.Participant;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

class Part1Tests {

    @Test
    void failOnNullParticipants() {
        List<Participant> participants = null;
        SecretSantaMatcher secretSantaMatcher = new SecretSantaMatcher();
        assertThrows(RuntimeException.class, () -> secretSantaMatcher.doMatches(participants));
    }
    @Test
    void failOnLessThan2participants() {
        List<Participant> participants = new ArrayList<>(List.of(new Participant("chris", "piano")));
        SecretSantaMatcher secretSantaMatcher = new SecretSantaMatcher();
        assertThrows(RuntimeException.class, () -> secretSantaMatcher.doMatches(participants));
    }
}
