package main;

import main.pojo.Participant;

import java.sql.Array;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

//TIP To <b>Run</b> code, press <shortcut actionId="Run"/> or
// click the <icon src="AllIcons.Actions.Execute"/> icon in the gutter.
public class Main {
    public static void main(String[] args) {
        //TIP Press <shortcut actionId="ShowIntentionActions"/> with your caret at the highlighted text
        // to see how IntelliJ IDEA suggests fixing it.
        System.out.printf("Hello and welcome!");

        // validations - you need at least 3 people for secret santa

        Participant chris = new Participant("chris", "piano");
        Participant kat = new Participant("kat", "shoe");
        Participant melissa = new Participant("melissa", "hairbrush");
        Participant mom = new Participant("mom", "phone");
        Participant dad = new Participant("dad", "rock");
        Participant rueben = new Participant("rueben", "bowtie");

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

        SecretSantaMatcher secretSantaMatcher = new SecretSantaMatcher();
        Map<Participant, Participant> matches = secretSantaMatcher.doMatches(participants);
        System.out.println();

        for(Map.Entry<Participant, Participant> e: matches.entrySet()){
            System.out.println(e.getKey().toString() + " is matched with : " + e.getValue().toString());
        }

    }


}