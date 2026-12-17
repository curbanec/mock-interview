package main;

import main.pojo.Participant;

@FunctionalInterface
public interface DrawRule {
    boolean allows(Participant p1, Participant p2);
}
