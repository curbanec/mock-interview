package main;

import main.pojo.Participant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.concurrent.ConcurrentHashMap;

public class SecretSantaHistory {

    public static final int LOOKBACK_YEARS = 2;
    private ConcurrentHashMap<Participant, ArrayList<Participant>> history = new ConcurrentHashMap<>();

    public void addPick(Participant p1, Participant p2){
        var historyList = history.computeIfAbsent(p1, k -> new ArrayList<>());
        if(historyList.isEmpty()) {
            historyList.addFirst(p2);
        }
        if(historyList.size()>=LOOKBACK_YEARS){
            historyList.addFirst(p2);
            historyList.removeLast();
        } else{
            historyList.addFirst(p2);
        }
    }

    public boolean canAdd(Participant p1, Participant p2, ConcurrentHashMap<Participant,HashSet<Participant>> relations){
        if(relations.get(p1)!=null && relations.get(p1).contains(p2))return false;
        if(history.get(p1)==null) return true;
        if(history.get(p1).contains(p2))return false;
        return true;
    }
}
