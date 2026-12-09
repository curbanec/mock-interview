package main;

import main.pojo.Participant;

import java.sql.Array;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

//TIP To <b>Run</b> code, press <shortcut actionId="Run"/> or
// click the <icon src="AllIcons.Actions.Execute"/> icon in the gutter.
public class Main {
    public static void main(String[] args) {
        //TIP Press <shortcut actionId="ShowIntentionActions"/> with your caret at the highlighted text
        // to see how IntelliJ IDEA suggests fixing it.
        System.out.printf("Hello and welcome!");

        // validations - you need at least 3 people for secret santa

        Participant chris = new Participant("chris");
        Participant kat = new Participant("kat");
        Participant melissa = new Participant("melissa");
        Participant mom = new Participant("mom");
        Participant dad = new Participant("dad");
        Participant rueben = new Participant("rueben");

        // many people could be using this application at the same time.
        // for every person participating, they need to get matched with someone else
        // no person can choose themselves
        // many users at the same time means concurrent requests. So any shared, mutable state has to be safe to touch from multiple threads.
        // a matcher that stores participants or results in instance fields and mutates them per call. if its a singleton or shared, two requests can corrupt the other's data.

        List<Participant> participants = new ArrayList<>();
        participants.add(chris);
        participants.add(kat);
        participants.add(mom);
        participants.add(melissa);
        participants.add(dad);
        participants.add(rueben);

        ConcurrentHashMap<Participant, HashSet<Participant>> relations = new ConcurrentHashMap<>();
        relations.put(chris, new HashSet<>(List.of(melissa)));
        relations.put(melissa, new HashSet<>(List.of(chris)));


        // 1 matcher per family design
        SecretSantaMatcher secretSantaMatcher = new SecretSantaMatcher(relations);
        Map<Participant, Participant> matches1 = secretSantaMatcher.doMatches(participants);
        System.out.println("Year 1 matches!");
        for(Map.Entry<Participant, Participant> e: matches1.entrySet()){
            System.out.println(e.getKey().toString() + " is matched with : " + e.getValue().toString());
        }
        System.out.println("Year 2 matches!");
        Map<Participant, Participant> matches2 = secretSantaMatcher.doMatches(participants);
        for(Map.Entry<Participant, Participant> e: matches2.entrySet()){
            System.out.println(e.getKey().toString() + " is matched with : " + e.getValue().toString());
        }

        System.out.println("Year 3 matches!");
        Map<Participant, Participant> matches3 = secretSantaMatcher.doMatches(participants);
        for(Map.Entry<Participant, Participant> e: matches3.entrySet()){
            System.out.println(e.getKey().toString() + " is matched with : " + e.getValue().toString());
        }
        System.out.println("complete");
    }
}