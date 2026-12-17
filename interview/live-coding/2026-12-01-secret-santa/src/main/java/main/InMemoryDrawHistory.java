package main;

import main.pojo.Participant;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryDrawHistory implements DrawHistory{

    private final ConcurrentHashMap<Integer, Map<Participant, Participant>> draws = new ConcurrentHashMap<>();

    @Override
    public Optional<Map<Participant, Participant>> drawFor(int year) {
        return Optional.ofNullable(draws.get(year));
    }

    @Override
    public boolean saveIfAbsent(int year, Map<Participant, Participant> draw) {
        //TODO - why use copyOf here?
        return draws.putIfAbsent(year, Map.copyOf(draw))==null;
    }
}
