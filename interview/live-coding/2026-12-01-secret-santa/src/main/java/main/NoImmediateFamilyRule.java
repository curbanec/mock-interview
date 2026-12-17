package main;

import main.pojo.Participant;

public record NoImmediateFamilyRule(FamilyGraph family) implements DrawRule {

    @Override
    public boolean allows(Participant giver, Participant receiver) {
        return !family.areImmediateFamily(giver, receiver);
    }
}
