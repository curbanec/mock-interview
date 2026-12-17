package main;

import main.pojo.Participant;
import java.util.*;

public class Main {
     public static void main(String[] args) {

        Participant chris = new Participant("chris");
        Participant kat = new Participant("kat");
        Participant melissa = new Participant("melissa");
        Participant mom = new Participant("mom");
        Participant dad = new Participant("dad");
        Participant rueben = new Participant("rueben");

        List<Participant> participants = List.of(chris, kat, melissa, mom, rueben, dad);
        FamilyGraph familyGraph = new FamilyGraph();
        familyGraph.addRelation(chris, melissa);

        SecretSantaMatcher secretSantaMatcher = new SecretSantaMatcher(new InMemoryDrawHistory(), familyGraph, new Random());

        for(int year = 2024; year <= 2026; year++){
            System.out.println("Year " + year + " Matches:");
            Map<Participant,Participant> draw = secretSantaMatcher.draw(year, participants);
            draw.forEach((giver, receiver)->System.out.println("  "+giver+" gives to "+receiver));
        }
    }
}