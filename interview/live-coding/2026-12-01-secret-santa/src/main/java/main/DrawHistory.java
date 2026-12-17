package main;

import main.pojo.Participant;

import java.util.Map;
import java.util.Optional;

public interface DrawHistory {
    Optional<Map<Participant,Participant>> drawFor(int year);
    boolean saveIfAbsent(int year, Map<Participant,Participant> draw);
}
