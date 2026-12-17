package main;

import main.pojo.Participant;

public record NoRecentRepeatRule(DrawHistory drawHistory, int year, int lookbackYears) implements DrawRule {

    @Override
    public boolean allows(Participant giver, Participant receiver){
        for(int past =year-lookbackYears; past<year; past++){
            boolean gaveInPastYear = drawHistory.drawFor(past)
                    .map(draw -> receiver.equals(draw.get(giver)))
                    .orElse(false);
            if (gaveInPastYear) return false;
        }
        return true;
    }
}
