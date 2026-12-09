package main.pojo;
import lombok.AllArgsConstructor;

@AllArgsConstructor
// if we make the participant class immutable, that will help with thread safety because another thread cant go in and change a name mid call,
// and then we don't even know if that will be properly represented.
public class Participant {
    private final String name;


    public String toString(){
        return this.name;
    }

    @Override
    public boolean equals(Object obj){
        return obj instanceof Participant other && this.name.equals(other.name);
    }
    @Override
    public int hashCode(){
        return name.hashCode();
    }
}
